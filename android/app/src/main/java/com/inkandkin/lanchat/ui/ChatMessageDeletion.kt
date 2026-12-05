package com.inkandkin.lanchat.ui

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.RetryPayload

data class MessageDeletionUiState(
    val sceneId: Int?,
    val messageIds: Set<Long>,
    val isDeleting: Boolean = true,
    val error: String? = null
)

internal const val MAX_CHAT_DELETE_MESSAGES = 500

internal data class ChatDeleteGroup(val id: Long, val bubbleCount: Int, val preview: String)
internal data class ChatDeletePlan(val groups: List<ChatDeleteGroup>) {
    val messageIds get() = groups.map { it.id }
    val messageCount get() = groups.size
    val bubbleCount get() = groups.sumOf { it.bubbleCount }
}

/** 选择单位始终是落库消息；一个消息拆出的说话人及旁白共享同一个编号。 */
internal fun chatDeletePlan(
    messages: List<ChatMessageItem>, selectedIds: Set<Long>, personaId: Int, sceneId: Int?
): ChatDeletePlan = ChatDeletePlan(messages.asSequence()
    .filter { it.id in selectedIds && it.id in 1..Int.MAX_VALUE.toLong() &&
        it.dto.personaId == personaId && it.dto.sceneId == sceneId &&
        it.dto.isSceneMode == (sceneId != null) }
    .distinctBy { it.id }
    .map { item ->
        val parts = ChatParagraphs.split(item)
        val preview = parts.joinToString(" · ") { part ->
            listOfNotNull(part.speaker, part.text).joinToString("：")
        }.ifBlank { if (item.dto.isImage) "[图片]" else if (item.dto.isVoice) "[语音]" else "[消息]" }
        ChatDeleteGroup(item.id, parts.size.coerceAtLeast(1), preview.replace('\n', ' ').take(160))
    }.toList())

/** 删除也清掉本地引用摘录和待发送引用，避免仍在界面或重试负载中携带已删除正文。 */
internal fun removeDeletedChatMessages(items: List<ChatMessageItem>, ids: Set<Long>): List<ChatMessageItem> =
    items.filterNot { it.id in ids }.map { item ->
        if (item.dto.replyToMessageId !in ids) item else item.copy(
            dto = item.dto.copy(replyToMessageId = null),
            quotedSummary = null,
            retryPayload = when (val payload = item.retryPayload) {
                is RetryPayload.Text -> payload.copy(replyToMessageId = null)
                is RetryPayload.Voice -> payload.copy(replyToMessageId = null)
                is RetryPayload.Image -> payload.copy(replyToMessageId = null)
                null -> null
            }
        )
    }
