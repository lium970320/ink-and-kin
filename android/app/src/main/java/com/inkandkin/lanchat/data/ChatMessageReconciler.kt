package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.SendStatus
import java.time.Instant
import kotlin.math.abs

/** 合并回执与实时消息，不以模型耗时决定本地气泡是否还能转正。 */
internal object ChatMessageReconciler {
    private fun timestamp(value: String): Long? = runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()

    private fun matchingIds(items: List<ChatMessageItem>, incoming: MobileMessageDto, explicitTempId: Long?, allowFallback: Boolean): Set<Long> {
        if (!incoming.isUser) return emptySet()
        val pending = items.filter { it.id < 0 && it.dto.personaId == incoming.personaId &&
            it.dto.mode == incoming.mode && it.dto.sceneId == incoming.sceneId }
            .sortedBy { it.createdLocalEpochMs }
        pending.firstOrNull { it.id == explicitTempId }?.let { return setOf(it.id) }
        if (!incoming.clientMsgId.isNullOrBlank()) {
            // 明确的不同客户端编号绝不能再按相同内容合并。
            return pending.filter { it.dto.clientMsgId == incoming.clientMsgId }.map { it.id }.toSet()
        }
        val turnMatch = pending.firstOrNull { !incoming.turnId.isNullOrBlank() && it.dto.turnId == incoming.turnId }
        val serverTime = timestamp(incoming.createdAt)
        fun eligible(item: ChatMessageItem): Boolean {
            if (incoming.channel != "mobile" || item.dto.channel != "mobile") return false
            if (!item.dto.messageType.equals(incoming.messageType, ignoreCase = true)) return false
            // 发消息之前就已存在的历史正数 ID 绝不可能对应这条新发出的待确认消息。
            if (item.anchorServerId > 0L && incoming.id <= item.anchorServerId) return false
            if (!incoming.turnId.isNullOrBlank() && !item.dto.turnId.isNullOrBlank() &&
                item.dto.turnId != incoming.turnId && turnMatch == null) return false
            if (turnMatch != null) return true
            // 常规情况按消息时间戳窗口匹配；若两端存在时钟/时区偏移，则凭严格递增的服务端锚点 ID 放行新落库消息。
            val timeMatched = serverTime != null &&
                abs(serverTime - (timestamp(item.dto.createdAt) ?: item.createdLocalEpochMs)) <= 120_000L
            val anchorMatched = item.anchorServerId > 0L && incoming.id > item.anchorServerId
            return timeMatched || anchorMatched
        }
        if (incoming.messageType.equals("text", true) && (allowFallback || turnMatch != null)) {
            // 服务端会把连续输入按换行合并落库；一次消费对应的一组本地消息。
            for (start in pending.indices) {
                val group = ArrayList<ChatMessageItem>()
                for (end in start until pending.size) {
                    val item = pending[end]
                    if (!eligible(item)) break
                    group.add(item)
                    val combined = group.joinToString("\n") { it.dto.content.trim() }
                    if (combined == incoming.content.trim() && (turnMatch == null || turnMatch in group)) {
                        return group.map { it.id }.toSet()
                    }
                    if (combined.length >= incoming.content.trim().length) break
                }
            }
        } else if (!incoming.mediaUrl.isNullOrBlank()) {
            pending.firstOrNull { it.dto.messageType.equals(incoming.messageType, true) &&
                it.dto.channel == incoming.channel && it.dto.mediaUrl == incoming.mediaUrl }
                ?.let { return setOf(it.id) }
        }
        // 轮次编号可识别引用文本、命令等服务端改写过内容的单条消息。
        return turnMatch?.let { setOf(it.id) }.orEmpty()
    }

    fun merge(items: List<ChatMessageItem>, incoming: MobileMessageDto, explicitTempId: Long? = null): List<ChatMessageItem> {
        if (incoming.id <= 0) return timeline(items)
        val existing = items.firstOrNull { it.id == incoming.id }
        val identified = incoming.copy(clientMsgId = incoming.clientMsgId ?: existing?.dto?.clientMsgId,
            turnId = incoming.turnId ?: existing?.dto?.turnId)
        val matched = matchingIds(items, identified, explicitTempId, allowFallback = existing == null)
        val previous = existing ?: items.firstOrNull { it.id in matched }
        // HTTP 回执与 WebSocket 顺序任意；已有真实 ID 时仍清理匹配的临时项。
        val canonical = incoming.withKnownSceneParts(existing?.dto).copy(
            clientMsgId = incoming.clientMsgId ?: previous?.dto?.clientMsgId,
            turnId = incoming.turnId ?: previous?.dto?.turnId
        )
        val replacement = (previous ?: ChatMessageItem(canonical)).copy(dto = canonical,
            sendStatus = SendStatus.SENT, retryPayload = null,
            localPreviewUri = if (canonical.mediaUrl.isNullOrBlank()) previous?.localPreviewUri else null)
        return timeline(items.filterNot { it.id == incoming.id || it.id in matched } + replacement)
    }

    fun snapshot(server: List<MobileMessageDto>, pending: List<ChatMessageItem>): List<ChatMessageItem> =
        server.sortedBy { it.id }.fold(pending) { items, message -> merge(items, message) }

    fun acknowledge(items: List<ChatMessageItem>, tempId: Long, turnId: String?, userMessageId: Long?, mediaUrl: String?): List<ChatMessageItem> {
        val pending = items.firstOrNull { it.id == tempId } ?: return items
        val acknowledged = pending.dto.copy(turnId = turnId ?: pending.dto.turnId,
            mediaUrl = mediaUrl ?: pending.dto.mediaUrl)
        if (userMessageId != null && userMessageId > 0) {
            val existing = items.firstOrNull { it.id == userMessageId }?.dto
            return merge(items, existing ?: acknowledged.copy(id = userMessageId), tempId)
        }
        var next = items.map { if (it.id == tempId) it.copy(dto = acknowledged, sendStatus = SendStatus.SENT) else it }
        // 实时气泡可能先于 HTTP 确认到达；补齐轮次或媒体网址后再次对账。
        items.filter { it.id > 0 }.forEach { next = merge(next, it.dto) }
        return timeline(next)
    }

    fun timeline(items: List<ChatMessageItem>): List<ChatMessageItem> {
        val result = items.filter { it.id > 0 }.distinctBy { it.id }.sortedBy { it.id }.toMutableList()
        items.filter { it.id < 0 }.sortedBy { it.createdLocalEpochMs }.forEach { pending ->
            // 新发出的待确认消息绝不能排在发送前已存在的历史正数消息前面（彻底免疫两端时钟/时区偏移）。
            val minIndex = if (pending.anchorServerId > 0L) {
                val lastAnchorPos = result.indexOfLast { it.id > 0 && it.id <= pending.anchorServerId }
                if (lastAnchorPos >= 0) lastAnchorPos + 1 else 0
            } else {
                0
            }
            val time = timestamp(pending.dto.createdAt) ?: pending.createdLocalEpochMs
            var insertAt = -1
            for (i in minIndex until result.size) {
                val candidate = result[i]
                if (candidate.id <= 0L) continue
                val candidateTime = timestamp(candidate.dto.createdAt) ?: candidate.createdLocalEpochMs
                if (candidateTime > time) {
                    insertAt = i
                    break
                }
            }
            if (insertAt < 0) result.add(pending) else result.add(insertAt, pending)
        }
        return result
    }
}

/** 同一条正文的老端点快照可以缺少显示分段，内容改变则必须重新解析。 */
internal fun MobileMessageDto.withKnownSceneParts(previous: MobileMessageDto?): MobileMessageDto =
    if (sceneParts == null && previous?.sceneParts != null &&
        id == previous.id && personaId == previous.personaId && mode == previous.mode &&
        sceneId == previous.sceneId && role == previous.role &&
        messageType == previous.messageType && content == previous.content) {
        copy(sceneParts = previous.sceneParts)
    } else this
