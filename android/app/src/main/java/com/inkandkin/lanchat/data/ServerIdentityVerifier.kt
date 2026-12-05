package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.MobilePingDto
import com.inkandkin.lanchat.model.ServerProbe
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException

internal class IdentityResponseException(message: String) : IOException(message)

/** 无凭据探测；只重试网络故障与暂时性 HTTP 故障，不重试业务请求。 */
internal class ServerIdentityProbe(private val client: OkHttpClient, private val attempts: Int = 2) {
    private val json = Json { ignoreUnknownKeys = true }

    fun probe(base: String): ServerProbe {
        val started = System.nanoTime()
        repeat(attempts) { attempt ->
            val call = client.newCall(Request.Builder().url("$base/api/mobile/ping")
                .header("Accept", "application/json").header("Cache-Control", "no-cache").get().build())
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val transient = response.code == 408 || response.code == 429 || response.code in 500..599
                        val message = "服务器连接检查返回 HTTP ${response.code}，请稍后重试。"
                        if (transient) throw IOException(message)
                        throw IdentityResponseException(message)
                    }
                    val payload = try {
                        json.decodeFromString<MobilePingDto>(response.peekBody(16_384L).string())
                    } catch (error: kotlinx.serialization.SerializationException) {
                        throw IdentityResponseException("该地址未返回有效的服务标识，请检查连接网址或转发配置。")
                    }
                    val kind = MobileProtocol.recognizePing(payload)
                        ?: throw IdentityResponseException("该地址返回的服务类型或协议版本不受支持，请检查连接网址。")
                    return ServerProbe(kind, ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L))
                }
            } catch (error: IOException) {
                val timedOut = error is SocketTimeoutException ||
                    (error is InterruptedIOException && error.message == "timeout")
                if ((call.isCanceled() && !timedOut) || Thread.currentThread().isInterrupted || error is SSLException ||
                    error is IdentityResponseException ||
                    (error is InterruptedIOException && error !is SocketTimeoutException && error.message != "timeout")
                ) throw error
                if (attempt == attempts - 1) {
                    val message = when (error) {
                        is InterruptedIOException -> "连接服务器超时，请确认手机与电脑的网络可达，然后重试。"
                        else -> if (error.message?.startsWith("服务器连接检查返回 HTTP") == true) error.message!!
                            else "暂时无法连接服务器，请确认电脑服务已启动、手机与电脑的网络可达。"
                    }
                    throw IOException(message, error)
                }
            }
        }
        throw IOException("服务器连接检查未完成。")
    }
}

/** 同一会话的并发请求共享核验；换网络、换会话或到期必须重新核验。 */
internal class ServerIdentityVerifier(
    private val isCurrent: (MobileSession) -> Boolean,
    private val probe: (String) -> ServerProbe,
    private val nowNanos: () -> Long = System::nanoTime,
    private val ttlNanos: Long = 120_000_000_000L
) {
    private val networkGeneration = AtomicLong()
    private class Check(val session: MobileSession, val generation: Long, val at: Long, val error: IOException? = null)
    private var lastCheck: Check? = null

    fun invalidate() { networkGeneration.incrementAndGet() }

    @Synchronized
    fun verify(session: MobileSession) {
        fun requireCurrent() {
            if (!isCurrent(session)) throw IOException("当前会话已切换，请重新打开页面。")
        }
        requireCurrent()
        val generation = networkGeneration.get()
        val check = lastCheck
        val cached = check?.session
        val matches = cached != null && cached.baseUrl == session.baseUrl && cached.kind == session.kind &&
            cached.token == session.token && cached.activation == session.activation
        // 失败只共用一秒错误结果，避免并发排队重复等待；绝不据此放行请求。
        val lifetime = if (check?.error == null) ttlNanos else 1_000_000_000L
        if (matches && check != null && generation == check.generation && nowNanos() - check.at in 0 until lifetime) {
            check.error?.let { throw it }
        } else {
            lastCheck = null
            try {
                val result = probe(session.baseUrl)
                requireCurrent()
                if (generation != networkGeneration.get()) throw IOException("网络已切换，请重试连接。")
                if (result.kind != session.kind) {
                    throw IdentityResponseException("当前地址的服务类型与已保存连接不符，请核对地址后重新配对。")
                }
                lastCheck = Check(session, generation, nowNanos())
            } catch (error: IOException) {
                if (isCurrent(session) && generation == networkGeneration.get()) {
                    lastCheck = Check(session, generation, nowNanos(), error)
                }
                throw error
            }
        }
        requireCurrent()
        if (generation != networkGeneration.get()) throw IOException("网络已切换，请重试连接。")
    }
}
