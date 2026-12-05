package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.MessagesPageResponseDto
import com.inkandkin.lanchat.model.MobileMessageDto
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

/** 游标只跟随本次补拉的响应前进，不能用同时到达的实时消息跳过尚未读取的页。 */
internal suspend fun syncMessagePages(
    afterId: Long,
    load: suspend (Long) -> MessagesPageResponseDto,
    accept: (MessagesPageResponseDto) -> Boolean
) {
    var cursor = afterId
    while (true) {
        currentCoroutineContext().ensureActive()
        val page = load(cursor)
        currentCoroutineContext().ensureActive()
        if (!accept(page) || !page.hasMore) return
        val next = page.messages.maxOfOrNull { it.id } ?: cursor
        if (next <= cursor) throw IOException("消息同步未能继续，请重新连接后重试。")
        cursor = next
    }
}

/** 全量刷新仍以服务器为准，但不能覆盖请求期间新到达、更新或已撤回的消息。 */
internal fun mergeHistorySnapshot(
    server: List<MobileMessageDto>,
    atRequest: List<ChatMessageItem>,
    current: List<ChatMessageItem>,
    sceneId: Int?,
    recalledIds: Set<Long> = emptySet()
): List<ChatMessageItem> {
    val mode = if (sceneId == null) "daily" else "scene"
    fun inScope(message: MobileMessageDto) = message.sceneId == sceneId && message.mode == mode
    val before = atRequest.filter { it.id > 0 && inScope(it.dto) }.associateBy { it.id }
    val now = current.filter { inScope(it.dto) && it.id !in recalledIds }
    val currentById = now.associateBy { it.id }
    val removed = (before.keys - now.map { it.id }.toSet()) + recalledIds
    val serverRows = server.filter { inScope(it) && it.id !in removed }
        .map { it.withKnownSceneParts(currentById[it.id]?.dto) }
    var merged = ChatMessageReconciler.snapshot(serverRows, now.filter { it.id < 0 })
    now.filter { it.id > 0 && before[it.id]?.dto != it.dto }.forEach {
        merged = ChatMessageReconciler.merge(merged, it.dto)
    }
    return merged
}

/** 只更新最近页与已载入历史重叠的场景分段，增量补拉仍负责新增消息。 */
internal fun refreshLoadedSceneParts(
    recent: List<MobileMessageDto>,
    atRequest: List<ChatMessageItem>,
    current: List<ChatMessageItem>,
    personaId: Int,
    sceneId: Int,
    recalledIds: Set<Long>
): List<ChatMessageItem> {
    val previousById = atRequest.associateBy { it.id }
    val recentById = recent.filter { it.id > 0 && it.personaId == personaId && it.sceneId == sceneId &&
        it.isSceneMode && it.isAssistant && it.messageType == "text" && it.id !in recalledIds
    }.associateBy { it.id }
    return current.map { item ->
        val incoming = recentById[item.id] ?: return@map item
        val parts = incoming.sceneParts ?: return@map item
        val previous = previousById[item.id]?.dto ?: return@map item
        val dto = item.dto
        if (dto.personaId != personaId || dto.sceneId != sceneId || !dto.isSceneMode ||
            dto.role != incoming.role || dto.messageType != incoming.messageType || dto.content != incoming.content ||
            dto.sceneParts != previous.sceneParts || dto.sceneParts == parts
        ) item else item.copy(dto = dto.copy(sceneParts = parts))
    }
}

/** 主线程使用；旧请求结束时不能清除新请求的加载状态。 */
internal class HistoryRequestTracker {
    enum class Kind { INITIAL, OLDER, INCREMENTAL, RECENT_SCENE_PARTS }
    class Ticket internal constructor(val personaId: Int, val kind: Kind)
    private val active = mutableMapOf<Pair<Int, Kind>, Ticket>()
    fun isRunning(personaId: Int, kind: Kind) = active.containsKey(personaId to kind)
    fun start(personaId: Int, kind: Kind): Ticket? {
        val key = personaId to kind
        if (key in active) return null
        return Ticket(personaId, kind).also { active[key] = it }
    }
    fun isCurrent(ticket: Ticket) = active[ticket.personaId to ticket.kind] === ticket
    fun finish(ticket: Ticket): Boolean {
        if (!isCurrent(ticket)) return false
        active.remove(ticket.personaId to ticket.kind)
        return true
    }
    fun invalidate(personaId: Int) { active.keys.removeAll { it.first == personaId } }
    fun clear() { active.clear() }
}
