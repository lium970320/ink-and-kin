package com.inkandkin.lanchat.data

import android.net.Uri
import com.inkandkin.lanchat.model.FlexibleNullableIntSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

@Serializable
internal data class WorkbenchMemories(val memories: List<WorkbenchMemory>)

@Serializable
internal data class WorkbenchMemory(
    val id: Int,
    val title: String,
    val description: String? = null,
    val category: String = "memory",
    val memoryType: String = "relationship_event",
    val importance: Int = 3,
    val confidence: Int = 3,
    val emotion: String? = null,
    val date: String? = null,
    val status: String = "active",
    val source: String = "manual",
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val sceneId: Int? = null,
    val keywords: JsonElement? = null,
    val evidenceMessageIds: JsonElement? = null,
    val messageId: Int? = null,
    val createdAt: String? = null
) {
    val evidenceIds: List<Int>
        get() = (((evidenceMessageIds as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.intOrNull }) + listOfNotNull(messageId))
            .filter { it > 0 }.distinct()
}

@Serializable
internal data class WorkbenchSceneDetail(val memory: WorkbenchSceneMemory? = null)

@Serializable
internal data class WorkbenchSceneMemory(val cache: WorkbenchSceneCache? = null)

@Serializable
internal data class WorkbenchSceneCache(
    val summary: String? = null,
    val pinnedFacts: List<WorkbenchSceneFact> = emptyList()
)

@Serializable
internal data class WorkbenchSceneFact(val fact: String, val source: String? = null)

@Serializable
internal data class WorkbenchContext(
    val startAfterMessageId: Int = 0,
    val messages: List<WorkbenchContextMessage>
)

@Serializable
internal data class WorkbenchContextMessage(
    val id: Int,
    val role: String,
    val content: String = "",
    val messageType: String = "text",
    val createdAt: String? = null,
    val channel: String? = null,
    val contextOverride: Boolean? = null,
    val effectiveInContext: Boolean? = null,
    val includedInContext: Boolean? = null
) {
    fun isIncluded(startAfterMessageId: Int): Boolean =
        effectiveInContext ?: includedInContext ?: contextOverride ?: (id > startAfterMessageId)
}

@Serializable
internal data class WorkbenchSearchResponse(val messages: List<WorkbenchSearchMessage>)

@Serializable
internal data class WorkbenchSearchMessage(
    val id: Int,
    val role: String,
    val content: String = "",
    val messageType: String = "text",
    val createdAt: String? = null,
    val channel: String? = null,
    val sceneId: Int? = null
)

@Serializable
internal data class WorkbenchSourcesResponse(val overview: WorkbenchSources)

@Serializable
internal data class WorkbenchSources(
    val stats: WorkbenchSourceStats,
    val topKeywords: List<String> = emptyList(),
    val sources: List<WorkbenchSource> = emptyList(),
    val search: WorkbenchSourceSearch
)

@Serializable
internal data class WorkbenchSourceStats(
    val sourceCount: Int,
    val chunkCount: Int,
    val chapterCount: Int,
    val tokenEstimate: Int
)

@Serializable
internal data class WorkbenchSource(
    val id: Int,
    val title: String,
    val sourceType: String,
    val originalName: String? = null,
    val chunkCount: Int,
    val chapterCount: Int,
    val tokenEstimate: Int,
    val topKeywords: List<String> = emptyList(),
    val chapters: List<WorkbenchChapter> = emptyList()
)

@Serializable
internal data class WorkbenchChapter(val title: String, val chunkCount: Int)

@Serializable
internal data class WorkbenchSourceSearch(val query: String, val results: List<WorkbenchSourceMatch>)

@Serializable
internal data class WorkbenchSourceMatch(
    val id: Int,
    val sourceTitle: String,
    val chapterTitle: String? = null,
    val chunkIndex: Int,
    val content: String,
    val score: Double,
    val matchedTerms: List<String> = emptyList()
)

@Serializable
internal data class WorkbenchEmotionResponse(val emotionReport: WorkbenchEmotionReport? = null)

@Serializable
internal data class WorkbenchEmotionReport(
    val snapshots: List<WorkbenchEmotionDay>,
    val distribution: List<WorkbenchEmotionCount>,
    val totalDays: Int,
    val totalMessages: Int
)

@Serializable
internal data class WorkbenchEmotionDay(val date: String, val emotionalState: String, val messageCount: Int)

@Serializable
internal data class WorkbenchEmotionCount(val emotionalState: String, val count: Int)

@Serializable
internal data class WorkbenchDiaryResponse(
    val entries: List<WorkbenchDiaryEntry>,
    val missingDates: List<String> = emptyList(),
    val dates: List<String>? = null
)

@Serializable
internal data class WorkbenchDiaryDayResponse(val entry: WorkbenchDiaryEntry?)

@Serializable
internal data class WorkbenchDiaryEntry(
    val id: Int,
    val date: String,
    val summary: String,
    val highlights: JsonElement? = null,
    val emotionalArc: JsonElement? = null,
    val quotes: JsonElement? = null,
    val reflection: String? = null,
    val messageCount: Int = 0
)

internal fun JsonElement?.workbenchTextList(): List<String> =
    when (this) {
        is JsonArray -> mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        is JsonPrimitive -> this.contentOrNull?.split(',', '，', '、').orEmpty()
        else -> emptyList()
    }.map(String::trim).filter(String::isNotEmpty)

private suspend inline fun <reified T> InkAndKinApiClient.workbenchRead(
    path: String,
    vararg parameters: Pair<String, String?>,
    expectedSession: MobileSession? = null
): T = withContext(Dispatchers.IO) {
    try {
        val url = Uri.parse("${expectedSession?.baseUrl ?: requireBaseUrl()}/api/mobile/$path").buildUpon().apply {
            parameters.forEach { (key, value) -> if (value != null) appendQueryParameter(key, value) }
        }.build().toString()
        json.decodeFromJsonElement<T>(json.parseToJsonElement(executeJson(url, "GET", expectedSession = expectedSession)))
    } catch (e: ApiRequestException) {
        if (e.statusCode == 404) throw FeatureUnavailableException()
        throw e
    }
}

internal suspend fun InkAndKinApiClient.readWorkbenchMemories(personaId: Int) =
    workbenchRead<WorkbenchMemories>("personas/$personaId/memories").memories

internal suspend fun InkAndKinApiClient.readWorkbenchSceneCache(personaId: Int, sceneId: Int) =
    workbenchRead<WorkbenchSceneDetail>("scenes/$sceneId/detail", "personaId" to personaId.toString()).memory?.cache

internal suspend fun InkAndKinApiClient.readWorkbenchContext(personaId: Int, sceneId: Int?, limit: Int, expectedSession: MobileSession? = null) =
    workbenchRead<WorkbenchContext>("personas/$personaId/context-messages", "sceneId" to sceneId?.toString(), "limit" to limit.toString(), expectedSession = expectedSession)

internal suspend fun InkAndKinApiClient.searchWorkbenchHistory(personaId: Int, query: String) =
    workbenchRead<WorkbenchSearchResponse>("personas/$personaId/messages/search", "q" to query, "limit" to "100").messages

internal suspend fun InkAndKinApiClient.readWorkbenchSources(personaId: Int, query: String) =
    workbenchRead<WorkbenchSourcesResponse>("personas/$personaId/sources", "q" to query.takeIf { it.isNotBlank() }).overview

internal suspend fun InkAndKinApiClient.readWorkbenchEmotion(personaId: Int, days: Int) =
    workbenchRead<WorkbenchEmotionResponse>("analytics", "personaId" to personaId.toString(), "days" to days.toString()).emotionReport

internal suspend fun InkAndKinApiClient.readWorkbenchDiary(personaId: Int) =
    workbenchRead<WorkbenchDiaryResponse>("diary", "personaId" to personaId.toString(), "limit" to "100", "includeDates" to "1")

internal suspend fun InkAndKinApiClient.readWorkbenchDiaryDay(personaId: Int, date: String) =
    workbenchRead<WorkbenchDiaryDayResponse>("diary", "personaId" to personaId.toString(), "date" to date).entry

private suspend fun InkAndKinApiClient.workbenchWrite(path: String, method: String, body: JsonObject, expectedSession: MobileSession? = null) =
    withContext(Dispatchers.IO) {
        try {
            executeJson("${expectedSession?.baseUrl ?: requireBaseUrl()}/api/mobile/$path", method, body.toString(), expectedSession = expectedSession)
        } catch (e: ApiRequestException) {
            if (e.statusCode == 404) throw FeatureUnavailableException()
            throw e
        }
    }

internal suspend fun InkAndKinApiClient.saveWorkbenchMemory(personaId: Int, memoryId: Int?, body: JsonObject) =
    if (memoryId == null) workbenchWrite("personas/$personaId/memories", "POST", body)
    else workbenchWrite("memories/$memoryId", "PUT", body)

@Serializable
internal data class WorkbenchDeleteResponse(val result: WorkbenchDeletion)

@Serializable
internal data class WorkbenchDeletion(
    val deletedMessages: Int,
    val deletedMemories: Int,
    val backupFileName: String? = null
)

internal suspend fun InkAndKinApiClient.deleteWorkbenchHistory(
    personaId: Int,
    sceneId: Int?,
    messageIds: List<Int>,
    clearAll: Boolean,
    deleteLinkedMemories: Boolean,
    resetRuntimeCaches: Boolean,
    expectedSession: MobileSession? = null
): WorkbenchDeletion {
    require(clearAll || messageIds.isNotEmpty())
    val raw = workbenchWrite("personas/$personaId/context-messages/delete", "POST", buildJsonObject {
        if (sceneId == null) put("sceneId", JsonNull) else put("sceneId", sceneId)
        put("clearAll", clearAll)
        put("deleteLinkedMemories", deleteLinkedMemories)
        put("resetRuntimeCaches", resetRuntimeCaches)
        if (!clearAll) put("messageIds", buildJsonArray { messageIds.forEach { add(JsonPrimitive(it)) } })
    }, expectedSession)
    return json.decodeFromString<WorkbenchDeleteResponse>(raw).result
}
