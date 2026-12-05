package com.inkandkin.lanchat.data

import android.net.Uri
import com.inkandkin.lanchat.model.AuthExchangeResponseDto
import com.inkandkin.lanchat.model.MessagesPageResponseDto
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.MobileServerKind
import com.inkandkin.lanchat.model.MobileSettingsDto
import com.inkandkin.lanchat.model.MobileVersionDto
import com.inkandkin.lanchat.model.PairExchangeRequestDto
import com.inkandkin.lanchat.model.PasswordLoginRequestDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.PersonasResponseDto
import com.inkandkin.lanchat.model.ScenesResponseDto
import com.inkandkin.lanchat.model.SendImageRequestDto
import com.inkandkin.lanchat.model.SendTextRequestDto
import com.inkandkin.lanchat.model.SendVoiceRequestDto
import com.inkandkin.lanchat.model.ServerProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AuthExpiredException(message: String = "登录凭证已过期，请重新配对") : IOException(message)
open class ApiRequestException(val statusCode: Int, message: String) : IOException(message)

class InkAndKinApiClient(private val sessionStore: SessionStore) {

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
    }

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val sharedConnectionPool = ConnectionPool(5, 4, TimeUnit.SECONDS)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(sharedConnectionPool)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    val mediaHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = 6 })
        .addInterceptor { chain ->
            val media = chain.request()
            val builder = media.newBuilder().removeHeader("Authorization")
            val session = sessionStore.snapshot()
            val origin = session?.baseUrl?.toHttpUrlOrNull()
            if (session != null && origin != null && UrlResolver.hasSameOrigin(origin, media.url) &&
                media.url.encodedPath.startsWith("/uploads/")
            ) {
                verifyCurrentSessionOrigin(session)
                builder.header("Authorization", "Bearer ${session.token}")
            }
            chain.proceed(builder.build())
        }
        .build()

    private val pingClient: OkHttpClient = okHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .connectTimeout(1600, TimeUnit.MILLISECONDS)
        .readTimeout(1800, TimeUnit.MILLISECONDS)
        .callTimeout(2500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val probeJson = Json { ignoreUnknownKeys = true }

    // 快速发现与已配置连接分开：Wi-Fi 唤醒、短时拥塞不再受 2.5 秒发现预算限制，且使用独立零复用连接池避免撞上陈旧僵尸套接字。
    private val identityProbe = ServerIdentityProbe(okHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build())
    private val discoveryProbe = ServerIdentityProbe(pingClient, attempts = 1)
    private val identityVerifier = ServerIdentityVerifier(sessionStore::isCurrent, identityProbe::probe)

    private val authenticationClient: OkHttpClient = okHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .retryOnConnectionFailure(false)
        .build()

    // 发送消息使用独立零复用连接池并携带 Connection: close，彻底避免复用 Node/中继已静默关闭的 Keep-Alive 连接造成“首次发送必失败”
    internal val turnClient: OkHttpClient = okHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .addNetworkInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("Connection", "close")
                .build()
            chain.proceed(req)
        }
        .build()

    /** 探测不携带任何会话数据，返回可识别的服务身份与延迟。 */
    suspend fun probe(serverUrl: String): ServerProbe? = withContext(Dispatchers.IO) { probeBlocking(serverUrl) }

    internal fun probeBlocking(serverUrl: String): ServerProbe? {
        val base = UrlResolver.normalizeBaseUrl(serverUrl)
        if (base.isEmpty()) return null
        return try {
            discoveryProbe.probe(base)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    suspend fun ping(serverUrl: String): Long? = probe(serverUrl)?.latencyMs

    private fun requirePairingOrigin(serverUrl: String, expectedKind: MobileServerKind?): String {
        val base = UrlResolver.normalizeBaseUrl(serverUrl)
        val actual = probeBlocking(base)?.kind ?: throw IOException("该地址未返回受支持的书中人或 Mirrai 服务。")
        if (expectedKind != null && actual != expectedKind) {
            throw IOException("服务器类型与选择或配对链接不符，请核对地址后重试。")
        }
        return base
    }

    /**
     * POST /api/mobile/pair/exchange
     */
    suspend fun pairExchange(
        serverUrl: String, code: String, deviceName: String, expectedKind: MobileServerKind? = null
    ): AuthExchangeResponseDto =
        withContext(Dispatchers.IO) {
            val base = requirePairingOrigin(serverUrl, expectedKind)
            val bodyStr = json.encodeToString(
                PairExchangeRequestDto(code = code.trim(), deviceName = deviceName)
            )
            val raw = executeJson(
                url = "$base/api/mobile/pair/exchange",
                method = "POST",
                bodyJson = bodyStr,
                includeAuth = false,
                client = authenticationClient
            )
            val parsed = json.decodeFromString<AuthExchangeResponseDto>(raw)
            if (!parsed.ok || parsed.token.isBlank()) {
                throw IOException(parsed.error ?: parsed.message ?: "配对码无效或已过期")
            }
            parsed
        }

    /**
     * POST /api/mobile/auth/login
     */
    suspend fun loginWithPassword(
        serverUrl: String,
        username: String,
        password: String,
        deviceName: String,
        expectedKind: MobileServerKind? = null
    ): AuthExchangeResponseDto = withContext(Dispatchers.IO) {
        val base = requirePairingOrigin(serverUrl, expectedKind)
        val bodyStr = json.encodeToString(
            PasswordLoginRequestDto(
                username = username.trim(),
                password = password,
                deviceName = deviceName
            )
        )
        val raw = executeJson(
            url = "$base/api/mobile/auth/login",
            method = "POST",
            bodyJson = bodyStr,
            includeAuth = false,
            client = authenticationClient
        )
        val parsed = json.decodeFromString<AuthExchangeResponseDto>(raw)
        if (!parsed.ok || parsed.token.isBlank()) {
            throw IOException(parsed.error ?: parsed.message ?: "用户名或密码错误")
        }
        parsed
    }

    /**
     * GET /api/mobile/personas
     */
    suspend fun getPersonas(): List<PersonaSummaryDto> = withContext(Dispatchers.IO) {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/personas", "GET")
        val el = json.parseToJsonElement(raw)
        when (el) {
            is JsonArray -> json.decodeFromJsonElement<List<PersonaSummaryDto>>(el)
            is JsonObject -> json.decodeFromJsonElement<PersonasResponseDto>(el).personas
            else -> emptyList()
        }
    }

    /**
     * GET /api/mobile/personas/{id}/messages?limit=50&beforeId=...&afterId=...&scope=current
     */
    suspend fun getMessages(
        personaId: Int,
        limit: Int = 50,
        beforeId: Long? = null,
        afterId: Long? = null,
        scope: String = "current"
    ): MessagesPageResponseDto = withContext(Dispatchers.IO) {
        val uriBuilder = Uri.parse("${requireBaseUrl()}/api/mobile/personas/$personaId/messages")
            .buildUpon()
            .appendQueryParameter("limit", limit.toString())
            .appendQueryParameter("scope", scope)
        if (beforeId != null && beforeId > 0L) {
            uriBuilder.appendQueryParameter("beforeId", beforeId.toString())
        }
        if (afterId != null && afterId > 0L) {
            uriBuilder.appendQueryParameter("afterId", afterId.toString())
        }
        val raw = executeJson(uriBuilder.build().toString(), "GET")
        json.decodeFromString<MessagesPageResponseDto>(raw)
    }

    /**
     * POST /api/mobile/personas/{id}/messages/text
     * 返回响应中可能包含的服务端消息列表（兼容单条 message / userMessage / messages 数组）
     */
    suspend fun sendTextMessage(
        personaId: Int,
        text: String,
        clientMsgId: String?,
        replyToMessageId: Long?
    ): SendMessageReceipt = withContext(Dispatchers.IO) {
        val bodyStr = json.encodeToString(
            SendTextRequestDto(
                text = text,
                clientMsgId = clientMsgId,
                replyToMessageId = replyToMessageId?.takeIf { it > 0L }
            )
        )
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/messages/text",
            method = "POST",
            bodyJson = bodyStr,
            client = turnClient
        )
        decodeSendMessageReceipt(json, raw, extractMessagesFromSendResponse(raw))
    }

    /**
     * POST /api/mobile/personas/{id}/messages/voice
     */
    suspend fun sendVoiceMessage(
        personaId: Int,
        audioBase64: String,
        durationSeconds: Int,
        clientMsgId: String,
        replyToMessageId: Long?
    ): SendMessageReceipt = withContext(Dispatchers.IO) {
        val bodyStr = json.encodeToString(
            SendVoiceRequestDto(
                audioBase64 = audioBase64,
                mimeType = "audio/mp4",
                fileName = "voice.m4a",
                durationSeconds = durationSeconds.coerceAtLeast(1),
                clientMsgId = clientMsgId,
                replyToMessageId = replyToMessageId?.takeIf { it > 0L }
            )
        )
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/messages/voice",
            method = "POST",
            bodyJson = bodyStr,
            client = turnClient
        )
        decodeSendMessageReceipt(json, raw, extractMessagesFromSendResponse(raw))
    }

    /**
     * POST /api/mobile/personas/{id}/messages/image
     */
    suspend fun sendImageMessage(
        personaId: Int,
        imageBase64: String,
        mimeType: String = "image/jpeg",
        fileName: String = "photo.jpg",
        caption: String? = null,
        clientMsgId: String,
        replyToMessageId: Long?
    ): SendMessageReceipt = withContext(Dispatchers.IO) {
        val bodyStr = json.encodeToString(
            SendImageRequestDto(
                imageBase64 = imageBase64,
                mimeType = mimeType,
                fileName = fileName,
                caption = caption?.takeIf { it.isNotBlank() },
                clientMsgId = clientMsgId,
                replyToMessageId = replyToMessageId?.takeIf { it > 0L }
            )
        )
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/messages/image",
            method = "POST",
            bodyJson = bodyStr,
            client = turnClient
        )
        decodeSendMessageReceipt(json, raw, extractMessagesFromSendResponse(raw))
    }

    /**
     * GET /api/mobile/personas/{id}/scenes
     */
    suspend fun getScenes(personaId: Int): ScenesResponseDto = withContext(Dispatchers.IO) {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/scenes", "GET")
        json.decodeFromString<ScenesResponseDto>(raw)
    }

    /**
     * POST /api/mobile/personas/{id}/scene
     */
    suspend fun updateScene(
        personaId: Int,
        sceneId: Int?
    ): JsonObject = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            if (sceneId == null) put("sceneId", JsonNull) else put("sceneId", sceneId)
        }
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/scene",
            method = "POST",
            bodyJson = payload.toString()
        )
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: buildJsonObject {}
    }

    /**
     * POST /api/mobile/personas/{id}/reset-segment
     */
    suspend fun resetSegment(personaId: Int) = withContext(Dispatchers.IO) {
        executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/reset-segment",
            method = "POST",
            bodyJson = "{}"
        )
    }

    /**
     * GET /api/mobile/settings
     */
    suspend fun getSettings(): MobileSettingsDto = withContext(Dispatchers.IO) {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/settings", "GET")
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        val nested = obj?.get("settings") as? JsonObject
        if (nested != null) {
            json.decodeFromJsonElement<MobileSettingsDto>(nested)
        } else {
            json.decodeFromString<MobileSettingsDto>(raw)
        }
    }

    /**
     * PUT /api/mobile/settings
     */
    suspend fun updateSettings(proactiveTargetMode: String): MobileSettingsDto =
        withContext(Dispatchers.IO) {
            val bodyStr = json.encodeToString(MobileSettingsDto(proactiveTargetMode = proactiveTargetMode))
            val raw = executeJson(
                url = "${requireBaseUrl()}/api/mobile/settings",
                method = "PUT",
                bodyJson = bodyStr
            )
            val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            val nested = obj?.get("settings") as? JsonObject
            if (nested != null) {
                json.decodeFromJsonElement<MobileSettingsDto>(nested)
            } else {
                runCatching { json.decodeFromString<MobileSettingsDto>(raw) }
                    .getOrDefault(MobileSettingsDto(proactiveTargetMode = proactiveTargetMode))
            }
        }

    /**
     * GET /api/mobile/version（同时支持书中人与 Mirrai 服务端更新检测）
     */
    suspend fun getVersion(kind: MobileServerKind = MobileServerKind.INK_AND_KIN): MobileVersionDto = withContext(Dispatchers.IO) {
        val base = requireBaseUrl()
        val session = sessionStore.snapshot() ?: throw IOException("请先连接服务器再检查更新。")
        if (session.kind != kind) {
            return@withContext MobileVersionDto(available = false)
        }
        verifyCurrentSessionOrigin(session)
        val raw = executeJson(
            url = "$base/api/mobile/version",
            method = "GET",
            includeAuth = false
        )
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        val nested = obj?.get("version") as? JsonObject
        if (nested != null) {
            json.decodeFromJsonElement<MobileVersionDto>(nested)
        } else {
            json.decodeFromString<MobileVersionDto>(raw)
        }
    }

    private fun extractMessagesFromSendResponse(raw: String): List<MobileMessageDto> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<MobileMessageDto>()
        runCatching {
            val root = json.parseToJsonElement(raw)
            if (root is JsonObject) {
                listOf("userMessage", "assistantMessage", "message").forEach { key ->
                    val el = root[key]
                    if (el is JsonObject && el["id"] != null) {
                        runCatching { json.decodeFromJsonElement<MobileMessageDto>(el) }
                            .getOrNull()
                            ?.takeIf { it.id > 0L }
                            ?.let { result.add(it) }
                    }
                }
                val arr = root["messages"] as? JsonArray
                arr?.forEach { item ->
                    runCatching { json.decodeFromJsonElement<MobileMessageDto>(item) }
                        .getOrNull()
                        ?.takeIf { it.id > 0L }
                        ?.let { result.add(it) }
                }
                if (result.isEmpty() && root["id"] != null && root["role"] != null) {
                    runCatching { json.decodeFromJsonElement<MobileMessageDto>(root) }
                        .getOrNull()
                        ?.takeIf { it.id > 0L }
                        ?.let { result.add(it) }
                }
            }
        }
        return result.distinctBy { it.id }
    }

    internal fun requireBaseUrl(): String {
        val base = UrlResolver.normalizeBaseUrl(sessionStore.baseUrl)
        if (base.isBlank()) throw IOException("尚未配置局域网服务端地址")
        return base
    }

    internal fun executeJson(
        url: String,
        method: String,
        bodyJson: String? = null,
        includeAuth: Boolean = true,
        client: OkHttpClient = okHttpClient,
        expectedSession: MobileSession? = null
    ): String {
        val target = url.toHttpUrlOrNull() ?: throw IOException("服务端地址无效")
        val reqBuilder = Request.Builder().url(target)
        if (includeAuth) {
            val session = expectedSession ?: requireSessionSnapshot()
            if (!sessionStore.isCurrent(session)) throw IOException("连接已切换，请重新打开当前页面。")
            val origin = session.baseUrl.toHttpUrlOrNull() ?: throw IOException("已登录地址无效")
            if (!UrlResolver.hasSameOrigin(origin, target)) throw IOException("服务器已切换，请重新登录")
            verifyCurrentSessionOrigin(session)
            reqBuilder.header("Authorization", "Bearer ${session.token}")
        }
        reqBuilder.header("Accept", "application/json")
        when (method.uppercase()) {
            "GET" -> reqBuilder.get()
            "POST" -> reqBuilder.post((bodyJson ?: "{}").toRequestBody(JSON_MEDIA))
            "PUT" -> reqBuilder.put((bodyJson ?: "{}").toRequestBody(JSON_MEDIA))
            "DELETE" -> {
                if (bodyJson != null) reqBuilder.delete(bodyJson.toRequestBody(JSON_MEDIA))
                else reqBuilder.delete()
            }
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }

        if (expectedSession != null && !sessionStore.isCurrent(expectedSession)) throw IOException("连接已切换，请重新打开当前页面。")
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (expectedSession != null && !sessionStore.isCurrent(expectedSession)) throw IOException("连接已切换，请重新打开当前页面。")
            if (resp.code == 401) {
                throw AuthExpiredException(extractErrorMessage(text) ?: "配对状态已失效，请重新连接")
            }
            if (!resp.isSuccessful) {
                val msg = extractErrorMessage(text) ?: "请求失败 (HTTP ${resp.code})"
                throw ApiRequestException(resp.code, msg)
            }
            return text
        }
    }

    internal fun verifyCurrentSessionOrigin(session: MobileSession) = identityVerifier.verify(session)

    internal fun requireSessionSnapshot(): MobileSession = sessionStore.snapshot() ?: throw IOException("请先配对或登录")
    internal fun currentSessionSnapshot(): MobileSession? = sessionStore.snapshot()

    internal fun invalidateServerIdentity() = identityVerifier.invalidate()

    internal suspend fun revokeDeviceSession(
        session: MobileSession, kind: MobileServerKind, deviceId: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (session.kind != kind || probeBlocking(session.baseUrl)?.kind != kind) return@withContext false
        val origin = UrlResolver.normalizeBaseUrl(session.baseUrl).toHttpUrlOrNull() ?: return@withContext false
        val path = when (kind) {
            MobileServerKind.INK_AND_KIN -> "/api/mobile/auth/logout"
            MobileServerKind.MIRRAI -> "/api/trpc/mobile.revokeDevice"
        }
        if (kind == MobileServerKind.MIRRAI && deviceId.isBlank()) return@withContext false
        val body = when (kind) {
            MobileServerKind.INK_AND_KIN -> "{}"
            MobileServerKind.MIRRAI -> buildJsonObject {
                put("json", buildJsonObject { put("deviceId", deviceId.trim()) })
            }.toString()
        }
        val endpoint = origin.newBuilder().encodedPath(path).build()
        val request = Request.Builder().url(endpoint)
            .header("Authorization", "Bearer ${session.token}")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        val call = authenticationClient.newCall(request)
        call.timeout().timeout(5, TimeUnit.SECONDS)
        try {
            call.execute().use { response ->
                if (response.code == 401) return@use true
                if (!response.isSuccessful) return@use false
                if (kind == MobileServerKind.INK_AND_KIN) return@use true
                val root = probeJson.parseToJsonElement(response.peekBody(16_384L).string()) as? JsonObject
                val result = root?.get("result") as? JsonObject
                val data = result?.get("data") as? JsonObject
                val jsonData = data?.get("json") as? JsonObject
                val revoked = jsonData?.get("revoked") as? JsonPrimitive
                revoked?.takeUnless { it.isString }?.booleanOrNull == true
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }

    internal fun evictIdleConnections() {
        runCatching { sharedConnectionPool.evictAll() }
    }

    fun cancelPendingRequests() {
        invalidateServerIdentity()
        evictIdleConnections()
        okHttpClient.dispatcher.cancelAll()
        mediaHttpClient.dispatcher.cancelAll()
        turnClient.dispatcher.cancelAll()
    }

    private fun extractErrorMessage(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            val el: JsonElement = json.parseToJsonElement(raw)
            if (el is JsonObject) {
                (el["error"] as? JsonPrimitive)?.contentOrNull
                    ?: (el["message"] as? JsonPrimitive)?.contentOrNull
            } else {
                null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
