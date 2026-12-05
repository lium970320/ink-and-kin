package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ChatMessageReconcilerTest {
    private val sent = 1_700_000_000_000L
    private fun message(id: Long, text: String = "你好", at: Long = sent, role: String = "user", turn: String? = null) =
        MobileMessageDto(id = id, personaId = 1, role = role, content = text, channel = "mobile",
            createdAt = Instant.ofEpochMilli(at).toString(), turnId = turn)
    private fun pending(id: Long = -1, text: String = "你好", at: Long = sent, turn: String? = null) =
        ChatMessageItem(message(id, text, at, turn = turn), createdLocalEpochMs = at, sendStatus = SendStatus.SENDING)

    @Test fun scenePartsSurviveRealtimeAndCacheRoundTripWithoutChangingMessageRole() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
        val legacy = json.decodeFromString<MobileMessageDto>(
            """{"id":10,"personaId":1,"role":"assistant","content":"整条正文","sceneId":2,"mode":"scene"}"""
        )
        assertNull(legacy.sceneParts)
        val recent = json.decodeFromString<MobileMessageDto>(
            """{"id":10,"personaId":1,"role":"assistant","content":"整条正文","sceneId":2,"mode":"scene","sceneParts":[{"kind":"dialogue","text":"地图在这里。","speaker":"阿禾"}]}"""
        )
        val live = ChatMessageReconciler.merge(listOf(ChatMessageItem(legacy)), recent)
        val afterDuplicate = ChatMessageReconciler.merge(live, legacy)
        val cached = json.decodeFromString<List<MobileMessageDto>>(json.encodeToString(afterDuplicate.map { it.dto })).single()
        assertEquals(recent.sceneParts, cached.sceneParts)
        assertTrue(cached.isAssistant)
        assertEquals("整条正文", cached.content)
        assertNull(ChatMessageReconciler.merge(live, legacy.copy(content = "已改")).single().dto.sceneParts)
        val scenePersona = json.decodeFromString<PersonaSummaryDto>("""{"id":1,"name":"林舟","sceneUserName":"宁安"}""")
        assertEquals("宁安", json.decodeFromString<PersonaSummaryDto>(json.encodeToString(scenePersona)).sceneUserName)
    }

    @Test fun replyArrivingYearsLaterStillReconcilesByMessageTimestamp() {
        val result = ChatMessageReconciler.merge(listOf(pending()), message(10))
        assertEquals(listOf(10L), result.map { it.id })
    }
    @Test fun turnIdentifierSurvivesLongServerDelayAndRewrittenText() {
        val result = ChatMessageReconciler.merge(listOf(pending(turn = "turn-1")),
            message(10, "引用信息\n你好", sent + 900_000L, turn = "turn-1"))
        assertEquals(listOf(10L), result.map { it.id })
    }
    @Test fun combinedMessagesRemoveEveryMatchingLocalBubble() {
        val items = listOf(pending(-1, "第一句"), pending(-2, "第二句", sent + 1000))
        assertEquals(listOf(10L), ChatMessageReconciler.merge(items,
            message(10, "第一句\n第二句", sent + 2000)).map { it.id })
    }
    @Test fun snapshotConsumesIdenticalMessagesOneToOne() {
        val items = listOf(pending(-1, "好"), pending(-2, "好", sent + 1000))
        val result = ChatMessageReconciler.snapshot(listOf(message(10, "好")), items)
        assertEquals(setOf(10L, -2L), result.map { it.id }.toSet())
    }
    @Test fun existingServerMessageStillCleansMatchingPendingBubble() {
        val result = ChatMessageReconciler.merge(listOf(ChatMessageItem(message(10)), pending()), message(10), -1)
        assertEquals(listOf(10L), result.map { it.id })
    }
    @Test fun realtimeBeforeAcknowledgementIsReconciled() {
        val real = message(10, "引用内容\n你好", turn = "turn-1")
        val before = ChatMessageReconciler.merge(listOf(pending()), real)
        assertEquals(2, before.size)
        val after = ChatMessageReconciler.acknowledge(before, -1, "turn-1", null, null)
        assertEquals(listOf(10L), after.map { it.id })
    }
    @Test fun acknowledgementBeforeRealtimeIsReconciled() {
        val before = ChatMessageReconciler.acknowledge(listOf(pending()), -1, "turn-1", null, null)
        assertEquals(listOf(10L), ChatMessageReconciler.merge(before,
            message(10, "改写内容", turn = "turn-1")).map { it.id })
    }
    @Test fun differentClientIdsNeverMatchOnlyByContent() {
        val item = pending().copy(dto = message(-1).copy(clientMsgId = "one"))
        assertEquals(2, ChatMessageReconciler.merge(listOf(item), message(10).copy(clientMsgId = "two")).size)
    }
    @Test fun assistantReplyDoesNotAcknowledgeUnsentUserMessage() {
        val result = ChatMessageReconciler.merge(listOf(pending()), message(11, "回复", sent + 5000, "assistant"))
        assertEquals(listOf(-1L, 11L), result.map { it.id })
    }
    @Test fun oldHistoryAndOtherChannelsDoNotConsumeNewInput() {
        assertEquals(2, ChatMessageReconciler.merge(listOf(pending()), message(10, at = sent - 600_000)).size)
        assertEquals(2, ChatMessageReconciler.merge(listOf(pending()), message(10).copy(channel = "qq")).size)
    }
    @Test fun repeatedSnapshotsAndRealtimeEventsStayIdempotent() {
        var result = listOf(pending())
        repeat(5) { result = ChatMessageReconciler.merge(result, message(10)) }
        assertEquals(listOf(10L), result.map { it.id })
    }
    @Test fun duplicateRealtimeEventDoesNotConsumeAnotherIdenticalInput() {
        val result = ChatMessageReconciler.merge(listOf(ChatMessageItem(message(10)), pending(-2)), message(10))
        assertEquals(setOf(10L, -2L), result.map { it.id }.toSet())
    }
    @Test fun numericImageReceiptReconcilesWithoutGuessingByMediaType() {
        val image = pending().copy(dto = message(-1).copy(messageType = "image", mediaUrl = "file://local"))
        assertEquals(listOf(10L), ChatMessageReconciler.acknowledge(listOf(image), -1, null, 10, null).map { it.id })
    }
    @Test fun voiceUrlReceiptReconcilesEarlierRealtimeMessage() {
        val voice = pending().copy(dto = message(-1, "").copy(messageType = "voice"))
        val real = message(10, "转写", turn = "voice-fallback-turn").copy(messageType = "voice", mediaUrl = "/uploads/voice.m4a")
        val before = ChatMessageReconciler.merge(listOf(voice), real)
        assertEquals(2, before.size)
        assertEquals(listOf(10L), ChatMessageReconciler.acknowledge(before, -1, "turn-1", null, real.mediaUrl).map { it.id })
    }
    @Test fun acceptedReceiptPreservesTurnAndNumericMessageId() {
        val result = decodeSendMessageReceipt(Json, """{"accepted":true,"turnId":"turn-1","userMessageId":10,"audioUrl":"/uploads/a.m4a"}""", emptyList())
        assertEquals("turn-1", result.turnId); assertEquals(10L, result.userMessageId)
        assertEquals("/uploads/a.m4a", result.mediaUrl)
    }
    @Test fun imageReceiptPreservesImageUrlFallback() {
        val result = decodeSendMessageReceipt(Json, """{"ok":true,"turnId":"turn-2","userMessageId":12,"imageUrl":"/uploads/p.jpg"}""", emptyList())
        assertEquals("turn-2", result.turnId); assertEquals(12L, result.userMessageId)
        assertEquals("/uploads/p.jpg", result.mediaUrl)
    }
    @Test fun pendingMessageNeverJumpsAheadOfExistingHistoryUnderTimezoneSkew() {
        val eightHoursMs = 8L * 60L * 60L * 1000L
        val history = listOf(
            ChatMessageItem(message(6374, "叔，你在干嘛", at = sent + eightHoursMs - 60_000L)),
            ChatMessageItem(message(6375, "刚吃完午饭", at = sent + eightHoursMs - 30_000L, role = "assistant"))
        )
        val localPending = pending(-1, "不是才十一点四十吗", at = sent).copy(anchorServerId = 6375L)
        val afterAck = ChatMessageReconciler.acknowledge(history + localPending, -1L, "turn-tz", null, null)
        assertEquals(listOf(6374L, 6375L, -1L), afterAck.map { it.id })
    }
    @Test fun serverReplyWithTimezoneOffsetStillReconcilesByAnchorId() {
        val eightHoursMs = 8L * 60L * 60L * 1000L
        val oldSameText = ChatMessageItem(message(6300, "不是才十一点四十吗", at = sent + eightHoursMs - 90_000L))
        val history = listOf(
            oldSameText,
            ChatMessageItem(message(6375, "刚吃完午饭", at = sent + eightHoursMs - 30_000L, role = "assistant"))
        )
        val localPending = pending(-1, "不是才十一点四十吗", at = sent).copy(anchorServerId = 6375L)
        // 旧历史 6300 绝不能吞掉新发出的 -1
        val afterOld = ChatMessageReconciler.merge(history + localPending, oldSameText.dto)
        assertEquals(listOf(6300L, 6375L, -1L), afterOld.map { it.id })
        // 增量同步返回无 turnId 且快 8 小时的新落库消息 6377，必须原地转正 -1 绝不重复
        val synced = message(6377, "不是才十一点四十吗", at = sent + eightHoursMs + 5_000L, turn = null)
        val reconciled = ChatMessageReconciler.merge(afterOld, synced)
        assertEquals(listOf(6300L, 6375L, 6377L), reconciled.map { it.id })
    }
}
