package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.FullSceneDto
import com.inkandkin.lanchat.model.FullScenesListResponseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
internal data class SceneMemoryDetail(
    val scene: FullSceneDto? = null,
    val memory: SceneMemorySnapshot = SceneMemorySnapshot()
)

@Serializable
internal data class SceneMemorySnapshot(
    val stateId: Int? = null,
    val storyState: SceneMemoryStory? = null,
    val cache: SceneMemoryCache? = null
)

@Serializable
internal data class SceneMemoryStory(val turn: Int = 0, val updatedAt: String? = null)

@Serializable
internal data class SceneMemoryCache(
    val summary: String? = null,
    val pinnedFacts: List<SceneMemoryFact> = emptyList(),
    val openThreads: List<SceneMemoryThread> = emptyList()
)

@Serializable
internal data class SceneMemoryFact(val id: String, val fact: String, val source: String = "llm", val sourceMaxMessageId: Int? = null)

@Serializable
internal data class SceneMemoryThread(val id: String, val summary: String, val status: String = "open")

@Serializable
internal data class SceneMemoryReceipt(
    val success: Boolean? = null,
    val memory: SceneMemorySnapshot? = null,
    val summary: String? = null,
    val addedCount: Int = 0
)

/** 不接受已被清空或重建的旧记忆行，保留已校准的剧情轮次。 */
internal fun mergeSceneMemoryReceipt(current: SceneMemoryDetail, next: SceneMemorySnapshot): SceneMemoryDetail? {
    if (current.memory.stateId != null && current.memory.stateId != next.stateId) return null
    return current.copy(memory = next.copy(storyState = current.memory.storyState ?: next.storyState, cache = next.cache))
}

internal fun sceneMemoryActionBody(personaId: Int, action: String, fields: JsonObject): JsonObject {
    require(personaId > 0)
    require(action in setOf("update", "summarize", "extract_facts", "clear"))
    require(fields.keys.none { it == "personaId" || it == "sceneId" || it == "action" })
    return buildJsonObject { put("personaId", personaId); put("action", action); fields.forEach { (key, value) -> put(key, value) } }
}

internal suspend fun InkAndKinApiClient.readMemoryScenes(session: MobileSession): List<FullSceneDto> = withContext(Dispatchers.IO) {
    json.decodeFromString<FullScenesListResponseDto>(executeJson("${session.baseUrl}/api/mobile/scenes", "GET", expectedSession = session)).scenes
}

internal fun SceneMemoryReceipt.requireFactSaved(text: String): SceneMemoryReceipt {
    check(memory?.cache?.pinnedFacts?.any { it.source == "user" && it.fact == text } == true) { "服务器未确认这条事实已保存，请先更新电脑端服务。输入已保留。" }
    return this
}

internal fun SceneMemoryReceipt.requireFactRemoved(id: String): SceneMemoryReceipt {
    check(memory != null && memory.cache?.pinnedFacts.orEmpty().none { it.id == id }) { "服务器未确认删除成功，请先更新电脑端服务。" }
    return this
}

internal suspend fun InkAndKinApiClient.readSceneMemory(session: MobileSession, personaId: Int, sceneId: Int): SceneMemoryDetail = withContext(Dispatchers.IO) {
    require(personaId > 0 && sceneId > 0)
    json.decodeFromString(executeJson("${session.baseUrl}/api/mobile/scenes/$sceneId/detail?personaId=$personaId", "GET", expectedSession = session))
}

internal suspend fun InkAndKinApiClient.changeSceneMemory(
    session: MobileSession, personaId: Int, sceneId: Int, action: String, fields: JsonObject = buildJsonObject {}
): SceneMemoryReceipt = withContext(Dispatchers.IO) {
    require(sceneId > 0)
    // 长提炼沿用不自动重放的客户端；404 等业务错误保留服务端原文。
    json.decodeFromString(executeJson("${session.baseUrl}/api/mobile/scenes/$sceneId/memory-action", "POST",
        sceneMemoryActionBody(personaId, action, fields).toString(), client = turnClient, expectedSession = session))
}
