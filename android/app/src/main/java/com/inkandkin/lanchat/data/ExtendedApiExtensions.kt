package com.inkandkin.lanchat.data

import android.net.Uri
import com.inkandkin.lanchat.model.AccountOverviewResponseDto
import com.inkandkin.lanchat.model.AiConfigOverviewDto
import com.inkandkin.lanchat.model.AiRelayServiceTier
import com.inkandkin.lanchat.model.AnalyticsResponseDto
import com.inkandkin.lanchat.model.ContextMessagesResponseDto
import com.inkandkin.lanchat.model.DiaryListResponseDto
import com.inkandkin.lanchat.model.FullSceneDto
import com.inkandkin.lanchat.model.FullScenesListResponseDto
import com.inkandkin.lanchat.model.LobbyOverviewDto
import com.inkandkin.lanchat.model.MemoriesListResponseDto
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.PersonaDetailResponseDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.PersonasResponseDto
import com.inkandkin.lanchat.model.QqOverviewResponseDto
import com.inkandkin.lanchat.model.RoleplayChannelDetailResponseDto
import com.inkandkin.lanchat.model.RoleplayChannelsResponseDto
import com.inkandkin.lanchat.model.RoleplayTickResponseDto
import com.inkandkin.lanchat.model.supportsAiRelayServiceTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

class FeatureUnavailableException(
    message: String = "当前连接的服务器暂未开放此扩展模块，请先升级服务端。"
) : ApiRequestException(404, message)

private inline fun <T> wrapExtendedCall(block: () -> T): T {
    try {
        return block()
    } catch (e: ApiRequestException) {
        if (e.statusCode == 404) {
            throw FeatureUnavailableException()
        }
        throw e
    }
}

// ── 1. 分身大厅、创建、六分区编辑、素材上传解析、告别信 ────────────────────────

suspend fun InkAndKinApiClient.getAllPersonas(): List<PersonaSummaryDto> = withContext(Dispatchers.IO) {
    val raw = executeJson("${requireBaseUrl()}/api/mobile/personas?includeAll=1", "GET")
    val el = json.parseToJsonElement(raw)
    when (el) {
        is JsonArray -> json.decodeFromJsonElement<List<PersonaSummaryDto>>(el)
        is JsonObject -> json.decodeFromJsonElement<PersonasResponseDto>(el).personas
        else -> emptyList()
    }
}

suspend fun InkAndKinApiClient.getLobbyOverview(): LobbyOverviewDto? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/lobby-overview", "GET")
        json.decodeFromString<LobbyOverviewDto>(raw)
    }.getOrNull()
}

suspend fun InkAndKinApiClient.createPersonaMobile(
    name: String,
    relationshipDesc: String?,
    togetherFrom: String?,
    personality: String?,
    speakingStyle: String?,
    nickname: String?,
    memories: String?,
    quickReady: Boolean = true
): Int = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("name", name.trim())
            relationshipDesc?.takeIf { it.isNotBlank() }?.let { put("relationshipDesc", it.trim()) }
            togetherFrom?.takeIf { it.isNotBlank() }?.let { put("togetherFrom", it.trim()) }
            personality?.takeIf { it.isNotBlank() }?.let { put("personality", it.trim()) }
            speakingStyle?.takeIf { it.isNotBlank() }?.let { put("speakingStyle", it.trim()) }
            nickname?.takeIf { it.isNotBlank() }?.let { put("nickname", it.trim()) }
            memories?.takeIf { it.isNotBlank() }?.let { put("memories", it.trim()) }
            put("quickReady", quickReady)
        }
        val raw = executeJson("${requireBaseUrl()}/api/mobile/personas", "POST", body.toString())
        val obj = json.parseToJsonElement(raw) as? JsonObject
        (obj?.get("id") as? JsonPrimitive)?.intOrNull ?: 0
    }
}

suspend fun InkAndKinApiClient.getPersonaDetail(personaId: Int): PersonaDetailResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/detail", "GET")
            json.decodeFromString<PersonaDetailResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.updatePersonaDetail(
    personaId: Int,
    name: String? = null,
    relationshipDesc: String? = null,
    togetherFrom: String? = null,
    togetherTo: String? = null,
    emotionalState: String? = null,
    llmProvider: String? = null,
    profileSections: JsonObject? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it.trim()) }
            if (relationshipDesc != null) put("relationshipDesc", relationshipDesc.trim())
            if (togetherFrom != null) put("togetherFrom", togetherFrom.trim())
            if (togetherTo != null) put("togetherTo", togetherTo.trim())
            emotionalState?.takeIf { it.isNotBlank() }?.let { put("emotionalState", it) }
            if (llmProvider != null) {
                if (llmProvider.isBlank() || llmProvider == "default") put("llmProvider", JsonNull)
                else put("llmProvider", llmProvider)
            }
            if (profileSections != null) put("profileSections", profileSections)
        }
        executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId", "PUT", body.toString())
    }
}

suspend fun InkAndKinApiClient.deletePersonaMobile(personaId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.uploadPersonaMaterial(
    personaId: Int,
    fileName: String,
    fileType: String,
    fileContentBase64: String,
    mimeType: String
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("fileName", fileName)
            put("fileType", fileType)
            put("fileContent", fileContentBase64)
            put("mimeType", mimeType)
        }
        executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/files",
            method = "POST",
            bodyJson = body.toString(),
            client = turnClient
        )
    }
}

suspend fun InkAndKinApiClient.triggerPersonaAnalysis(personaId: Int, useSkillEngine: Boolean = false) =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val body = buildJsonObject {
                put("mode", if (useSkillEngine) "skill_engine" else "quick")
            }
            executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/analyze", "POST", body.toString())
        }
    }

suspend fun InkAndKinApiClient.performGraduationAction(personaId: Int, action: String): String? =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val body = buildJsonObject { put("action", action) }
            val raw = executeJson(
                url = "${requireBaseUrl()}/api/mobile/personas/$personaId/graduation",
                method = "POST",
                bodyJson = body.toString(),
                client = turnClient
            )
            val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            (obj?.get("farewellLetter") as? JsonPrimitive)?.contentOrNull
        }
    }

// ── 2. 聊天陪伴工作台：记忆、资料库、上下文管理、搜索、诊断 ────────────────────

suspend fun InkAndKinApiClient.getPersonaMemories(personaId: Int): MemoriesListResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/memories", "GET")
            json.decodeFromString<MemoriesListResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.createPersonaMemory(
    personaId: Int,
    title: String,
    description: String?,
    category: String = "memory",
    memoryType: String = "relationship_event",
    importance: Int = 4,
    sceneId: Int? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("title", title.trim())
            description?.takeIf { it.isNotBlank() }?.let { put("description", it.trim()) }
            put("category", category)
            put("memoryType", memoryType)
            put("importance", importance.coerceIn(1, 5))
            if (sceneId != null && sceneId > 0) put("sceneId", sceneId) else put("sceneId", JsonNull)
        }
        executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/memories", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.updatePersonaMemory(
    memoryId: Int,
    title: String? = null,
    description: String? = null,
    importance: Int? = null,
    status: String? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            title?.takeIf { it.isNotBlank() }?.let { put("title", it.trim()) }
            if (description != null) put("description", description.trim())
            if (importance != null) put("importance", importance.coerceIn(1, 5))
            if (status != null) put("status", status)
        }
        executeJson("${requireBaseUrl()}/api/mobile/memories/$memoryId", "PUT", body.toString())
    }
}

suspend fun InkAndKinApiClient.deletePersonaMemory(memoryId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/memories/$memoryId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.autoExtractMemories(personaId: Int, sceneId: Int?): Int =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val body = buildJsonObject {
                if (sceneId != null && sceneId > 0) put("sceneId", sceneId) else put("sceneId", JsonNull)
            }
            val raw = executeJson(
                url = "${requireBaseUrl()}/api/mobile/personas/$personaId/memories/extract",
                method = "POST",
                bodyJson = body.toString(),
                client = turnClient
            )
            val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            (obj?.get("extracted") as? JsonArray)?.size ?: 0
        }
    }

suspend fun InkAndKinApiClient.getSourceOverview(personaId: Int, query: String = ""): JsonObject =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val url = Uri.parse("${requireBaseUrl()}/api/mobile/personas/$personaId/sources")
                .buildUpon()
                .apply { if (query.isNotBlank()) appendQueryParameter("q", query.trim()) }
                .build()
                .toString()
            val raw = executeJson(url, "GET")
            val root = json.parseToJsonElement(raw) as? JsonObject
            (root?.get("overview") as? JsonObject) ?: buildJsonObject {}
        }
    }

suspend fun InkAndKinApiClient.getContextMessages(
    personaId: Int,
    sceneId: Int?,
    limit: Int = 150
): ContextMessagesResponseDto = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val url = Uri.parse("${requireBaseUrl()}/api/mobile/personas/$personaId/context-messages")
            .buildUpon()
            .appendQueryParameter("limit", limit.toString())
            .apply { if (sceneId != null && sceneId > 0) appendQueryParameter("sceneId", sceneId.toString()) }
            .build()
            .toString()
        val raw = executeJson(url, "GET")
        json.decodeFromString<ContextMessagesResponseDto>(raw)
    }
}

internal suspend fun InkAndKinApiClient.setContextInclusion(
    personaId: Int,
    sceneId: Int?,
    messageIds: List<Int> = emptyList(),
    included: Boolean? = null,
    restoreAll: Boolean = false,
    expectedSession: MobileSession? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            if (sceneId != null && sceneId > 0) put("sceneId", sceneId) else put("sceneId", JsonNull)
            put("restoreAll", restoreAll)
            if (included == null) put("included", JsonNull) else put("included", included)
            if (messageIds.isNotEmpty()) {
                put("messageIds", buildJsonArray { messageIds.forEach { add(JsonPrimitive(it)) } })
            }
        }
        executeJson(
            url = "${expectedSession?.baseUrl ?: requireBaseUrl()}/api/mobile/personas/$personaId/context-messages/inclusion",
            method = "POST",
            bodyJson = body.toString(),
            expectedSession = expectedSession
        )
    }
}

suspend fun InkAndKinApiClient.deleteChatMessagesMobile(
    personaId: Int,
    sceneId: Int?,
    messageIds: List<Int> = emptyList(),
    clearAll: Boolean = false
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            if (sceneId != null && sceneId > 0) put("sceneId", sceneId) else put("sceneId", JsonNull)
            put("clearAll", clearAll)
            if (messageIds.isNotEmpty()) {
                put("messageIds", buildJsonArray { messageIds.forEach { add(JsonPrimitive(it)) } })
            }
        }
        executeJson(
            url = "${requireBaseUrl()}/api/mobile/personas/$personaId/context-messages/delete",
            method = "POST",
            bodyJson = body.toString()
        )
    }
}

suspend fun InkAndKinApiClient.searchPersonaMessages(
    personaId: Int,
    query: String
): List<MobileMessageDto> = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val url = Uri.parse("${requireBaseUrl()}/api/mobile/personas/$personaId/messages/search")
            .buildUpon()
            .appendQueryParameter("q", query.trim())
            .build()
            .toString()
        val raw = executeJson(url, "GET")
        val root = json.parseToJsonElement(raw) as? JsonObject
        val arr = root?.get("messages") as? JsonArray ?: return@wrapExtendedCall emptyList()
        json.decodeFromJsonElement<List<MobileMessageDto>>(arr)
    }
}

suspend fun InkAndKinApiClient.getPersonaDiagnostics(personaId: Int): JsonObject =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/personas/$personaId/diagnostics", "GET")
            val root = json.parseToJsonElement(raw) as? JsonObject
            (root?.get("diagnostics") as? JsonObject) ?: buildJsonObject {}
        }
    }

// ── 3. 剧场场景完整管理（Scenes CRUD） ───────────────────────────────────────

suspend fun InkAndKinApiClient.getFullScenes(): List<FullSceneDto> = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/scenes", "GET")
        json.decodeFromString<FullScenesListResponseDto>(raw).scenes
    }
}

suspend fun InkAndKinApiClient.saveCustomScene(
    sceneId: Int? = null,
    name: String,
    icon: String,
    description: String?,
    systemPromptOverlay: String?,
    personaIdentityOverride: String?,
    userIdentityOverride: String?,
    contextSeed: String?,
    continuationEnabled: Boolean = true
): FullSceneDto? = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("name", name.trim())
            put("icon", icon.ifBlank { "🎭" })
            put("description", description?.trim().orEmpty())
            put("systemPromptOverlay", systemPromptOverlay?.trim().orEmpty())
            put("personaIdentityOverride", personaIdentityOverride?.trim().orEmpty())
            put("userIdentityOverride", userIdentityOverride?.trim().orEmpty())
            put("contextSeed", contextSeed?.trim().orEmpty())
            put("continuationEnabled", continuationEnabled)
        }
        val raw = if (sceneId != null && sceneId > 0) {
            executeJson("${requireBaseUrl()}/api/mobile/scenes/$sceneId", "PUT", body.toString())
        } else {
            executeJson("${requireBaseUrl()}/api/mobile/scenes", "POST", body.toString())
        }
        val root = json.parseToJsonElement(raw) as? JsonObject
        val sceneObj = root?.get("scene")
        if (sceneObj is JsonObject) json.decodeFromJsonElement<FullSceneDto>(sceneObj) else null
    }
}

suspend fun InkAndKinApiClient.deleteCustomScene(sceneId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/scenes/$sceneId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.copySceneToMine(sceneId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/scenes/$sceneId/copy", "POST", "{}")
    }
}

suspend fun InkAndKinApiClient.generateSceneOverlayDraft(
    personaId: Int,
    sceneName: String,
    hint: String?
): String = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("personaId", personaId)
            put("sceneName", sceneName)
            hint?.takeIf { it.isNotBlank() }?.let { put("hint", it) }
        }
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/scenes/generate-overlay",
            method = "POST",
            bodyJson = body.toString(),
            client = turnClient
        )
        val root = json.parseToJsonElement(raw) as? JsonObject
        (root?.get("draft") as? JsonPrimitive)?.contentOrNull.orEmpty()
    }
}

// ── 4. 角色生活频道（Roleplay） ──────────────────────────────────────────────

suspend fun InkAndKinApiClient.getRoleplayChannels(): RoleplayChannelsResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels", "GET")
            json.decodeFromString<RoleplayChannelsResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.createRoleplayChannelMobile(
    name: String,
    description: String?,
    scenePrompt: String?,
    memberPersonaIds: List<Int>
): Int = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("name", name.trim())
            description?.takeIf { it.isNotBlank() }?.let { put("description", it.trim()) }
            scenePrompt?.takeIf { it.isNotBlank() }?.let { put("scenePrompt", it.trim()) }
            put("memberPersonaIds", buildJsonArray { memberPersonaIds.forEach { add(JsonPrimitive(it)) } })
        }
        val raw = executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels", "POST", body.toString())
        val root = json.parseToJsonElement(raw) as? JsonObject
        (root?.get("id") as? JsonPrimitive)?.intOrNull ?: 0
    }
}

suspend fun InkAndKinApiClient.updateRoleplayChannelMobile(
    channelId: Int,
    name: String? = null,
    description: String? = null,
    scenePrompt: String? = null,
    memberPersonaIds: List<Int>? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it.trim()) }
            if (description != null) put("description", description.trim())
            if (scenePrompt != null) put("scenePrompt", scenePrompt.trim())
            if (memberPersonaIds != null) {
                put("memberPersonaIds", buildJsonArray { memberPersonaIds.forEach { add(JsonPrimitive(it)) } })
            }
        }
        executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId", "PUT", body.toString())
    }
}

suspend fun InkAndKinApiClient.deleteRoleplayChannelMobile(channelId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.getRoleplayChannelDetail(
    channelId: Int,
    limit: Int = 100
): RoleplayChannelDetailResponseDto = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val raw = executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId?limit=$limit", "GET")
        json.decodeFromString<RoleplayChannelDetailResponseDto>(raw)
    }
}

suspend fun InkAndKinApiClient.postRoleplayDirectorNote(
    channelId: Int,
    content: String,
    speakerName: String? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("content", content.trim())
            speakerName?.takeIf { it.isNotBlank() }?.let { put("speakerName", it.trim()) }
        }
        executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId/messages", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.tickRoleplayChannel(
    channelId: Int,
    personaId: Int? = null
): RoleplayTickResponseDto = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            if (personaId != null && personaId > 0) put("personaId", personaId)
        }
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId/tick",
            method = "POST",
            bodyJson = body.toString(),
            client = turnClient
        )
        json.decodeFromString<RoleplayTickResponseDto>(raw)
    }
}

suspend fun InkAndKinApiClient.stopRoleplayChannel(channelId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId/stop", "POST", "{}")
    }
}

suspend fun InkAndKinApiClient.clearRoleplayChannelMessages(channelId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject { put("action", "clear") }
        executeJson("${requireBaseUrl()}/api/mobile/roleplay/channels/$channelId/messages/manage", "POST", body.toString())
    }
}

// ── 5. 关系日记与情绪数据分析（Diary & Analytics） ───────────────────────────

suspend fun InkAndKinApiClient.getDiaries(personaId: Int? = null): DiaryListResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val url = Uri.parse("${requireBaseUrl()}/api/mobile/diary")
                .buildUpon()
                .apply { if (personaId != null && personaId > 0) appendQueryParameter("personaId", personaId.toString()) }
                .build()
                .toString()
            val raw = executeJson(url, "GET")
            json.decodeFromString<DiaryListResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.generateDiaryMobile(
    personaId: Int,
    date: String? = null,
    overwrite: Boolean = true,
    allMissing: Boolean = false
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("personaId", personaId)
            date?.takeIf { it.isNotBlank() }?.let { put("date", it.trim()) }
            put("overwrite", overwrite)
            put("allMissing", allMissing)
        }
        executeJson(
            url = "${requireBaseUrl()}/api/mobile/diary/generate",
            method = "POST",
            bodyJson = body.toString(),
            client = turnClient
        )
    }
}

suspend fun InkAndKinApiClient.deleteDiaryMobile(diaryId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/diary/$diaryId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.getAnalyticsOverview(
    days: Int = 30,
    personaId: Int? = null
): AnalyticsResponseDto = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val url = Uri.parse("${requireBaseUrl()}/api/mobile/analytics")
            .buildUpon()
            .appendQueryParameter("days", days.toString())
            .apply { if (personaId != null && personaId > 0) appendQueryParameter("personaId", personaId.toString()) }
            .build()
            .toString()
        val raw = executeJson(url, "GET")
        json.decodeFromString<AnalyticsResponseDto>(raw)
    }
}

// ── 6. AI 供应商/中转站、场景配图、QQ 接入与账户管理 ─────────────────────────

suspend fun InkAndKinApiClient.getAiConfigOverview(): AiConfigOverviewDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/ai-config", "GET")
            json.decodeFromString<AiConfigOverviewDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.setDefaultAiProvider(providerName: String) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("action", "set_default")
            put("providerName", providerName)
        }
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/provider", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.setFallbackAiProvider(providerName: String) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("action", "set_fallback")
            put("providerName", providerName)
        }
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/provider", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.updateAiDialogueParams(
    temperature: Double,
    maxTokens: Int,
    contextLimit: Int
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("action", "update_extra")
            put("extraConfig", buildJsonObject {
                put("temperature", temperature)
                put("maxTokens", maxTokens)
                put("contextLimit", contextLimit)
            })
        }
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/provider", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.upsertAiProviderConfig(
    providerName: String,
    apiKey: String?,
    baseUrl: String?,
    model: String?,
    reasoningEffort: String?,
    deepseekDynamicRouting: Boolean? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("action", "upsert")
            put("providerName", providerName)
            apiKey?.takeIf { it.isNotBlank() }?.let { put("apiKey", it.trim()) }
            if (baseUrl != null) put("baseUrl", baseUrl.trim())
            if (model != null) put("model", model.trim())
            if (reasoningEffort != null) {
                if (reasoningEffort.isBlank() || reasoningEffort == "none") put("reasoningEffort", JsonNull)
                else put("reasoningEffort", reasoningEffort)
            }
            if (deepseekDynamicRouting != null) put("deepseekDynamicRouting", deepseekDynamicRouting)
        }
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/provider", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.saveAiRelay(
    id: Int? = null,
    providerName: String,
    relayName: String,
    priority: Int,
    enabled: Boolean,
    apiKey: String?,
    baseUrl: String?,
    model: String?,
    reasoningEffort: String?,
    serviceTier: AiRelayServiceTier? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            if (id != null && id > 0) put("id", id)
            put("providerName", providerName)
            put("relayName", relayName.trim())
            put("priority", priority)
            put("enabled", enabled)
            apiKey?.takeIf { it.isNotBlank() }?.let { put("apiKey", it.trim()) }
            if (baseUrl != null) put("baseUrl", baseUrl.trim())
            if (model != null) put("model", model.trim())
            if (reasoningEffort != null) {
                if (reasoningEffort.isBlank() || reasoningEffort == "none") put("reasoningEffort", JsonNull)
                else put("reasoningEffort", reasoningEffort)
            }
            putAiRelayServiceTier(providerName, baseUrl, model, serviceTier)
        }
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/relay", "POST", body.toString())
    }
}

internal fun JsonObjectBuilder.putAiRelayServiceTier(
    providerName: String,
    baseUrl: String?,
    model: String?,
    serviceTier: AiRelayServiceTier?
) {
    if (serviceTier == null || !supportsAiRelayServiceTier(providerName, baseUrl, model)) return
    put("serviceTier", serviceTier.wireValue?.let { JsonPrimitive(it) } ?: JsonNull)
}

suspend fun InkAndKinApiClient.deleteAiRelay(relayId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/ai-config/relay/$relayId", "DELETE")
    }
}

suspend fun InkAndKinApiClient.testAiConnection(
    providerName: String,
    relayId: Int? = null
): Long = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("providerName", providerName)
            if (relayId != null && relayId > 0) put("relayId", relayId)
        }
        val raw = executeJson(
            url = "${requireBaseUrl()}/api/mobile/ai-config/test",
            method = "POST",
            bodyJson = body.toString(),
            client = turnClient
        )
        val root = json.parseToJsonElement(raw) as? JsonObject
        val res = root?.get("result") as? JsonObject
        (res?.get("durationMs") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
    }
}

suspend fun InkAndKinApiClient.updateSceneImageSwitch(
    enabled: Boolean,
    priorityStrategy: String? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("enabled", enabled)
            priorityStrategy?.takeIf { it.isNotBlank() }?.let { put("priorityStrategy", it) }
        }
        executeJson("${requireBaseUrl()}/api/mobile/scene-image/config", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.getQqOverview(): QqOverviewResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/qq-overview", "GET")
            json.decodeFromString<QqOverviewResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.bindQqContact(personaId: Int, qqContactId: String, qqName: String) =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val body = buildJsonObject {
                put("action", "bind")
                put("personaId", personaId)
                put("qqContactId", qqContactId)
                put("qqName", qqName)
            }
            executeJson("${requireBaseUrl()}/api/mobile/qq-bindings", "POST", body.toString())
        }
    }

suspend fun InkAndKinApiClient.unbindQqContact(bindingId: Int) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            put("action", "unbind")
            put("id", bindingId)
        }
        executeJson("${requireBaseUrl()}/api/mobile/qq-bindings", "POST", body.toString())
    }
}

suspend fun InkAndKinApiClient.getAccountOverview(): AccountOverviewResponseDto =
    withContext(Dispatchers.IO) {
        wrapExtendedCall {
            val raw = executeJson("${requireBaseUrl()}/api/mobile/account", "GET")
            json.decodeFromString<AccountOverviewResponseDto>(raw)
        }
    }

suspend fun InkAndKinApiClient.updateAccountProfile(
    name: String? = null,
    currentPassword: String? = null,
    newPassword: String? = null
) = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        val body = buildJsonObject {
            name?.takeIf { it.isNotBlank() }?.let { put("name", it.trim()) }
            if (!newPassword.isNullOrBlank()) {
                put("currentPassword", currentPassword.orEmpty())
                put("newPassword", newPassword)
            }
        }
        executeJson("${requireBaseUrl()}/api/mobile/account", "PUT", body.toString())
    }
}

suspend fun InkAndKinApiClient.exportAccountJson(): String = withContext(Dispatchers.IO) {
    wrapExtendedCall {
        executeJson("${requireBaseUrl()}/api/mobile/account/export", "POST", "{}")
    }
}
