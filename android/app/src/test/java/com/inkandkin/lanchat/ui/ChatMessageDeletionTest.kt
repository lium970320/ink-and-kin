package com.inkandkin.lanchat.ui

import com.inkandkin.lanchat.data.mergeHistorySnapshot
import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.MobileScenePartDto
import com.inkandkin.lanchat.model.RetryPayload
import com.inkandkin.lanchat.model.SendStatus
import org.junit.Assert.*
import org.junit.Test

class ChatMessageDeletionTest {
    private fun message(id: Long, scene: Int? = null, persona: Int = 1) = ChatMessageItem(
        MobileMessageDto(id = id, personaId = persona, content = "消息$id", sceneId = scene,
            mode = if (scene == null) "daily" else "scene"))

    private fun sceneReply(id: Long) = message(id, 2).let { item -> item.copy(dto = item.dto.copy(
        sceneParts = listOf(MobileScenePartDto("dialogue", "我先走。", "阿岚"),
            MobileScenePartDto("narration", "雨停了。"),
            MobileScenePartDto("dialogue", "等我一下。", "小榆")))) }

    @Test fun `three speaker bubbles still select one original message`() {
        val reply = sceneReply(10)
        val plan = chatDeletePlan(listOf(reply, reply), setOf(10), 1, 2)
        assertEquals(listOf(10L), plan.messageIds)
        assertEquals(1, plan.messageCount)
        assertEquals(3, plan.bubbleCount)
        assertTrue(plan.groups.single().preview.contains("阿岚：我先走。"))
        assertTrue(plan.groups.single().preview.contains("小榆：等我一下。"))
    }

    @Test fun `multiple originals count independently of their visible parts`() {
        val messages = listOf(sceneReply(10), message(11, 2).let { it.copy(dto = it.dto.copy(role = "user")) })
        val plan = chatDeletePlan(messages, setOf(11, 10), 1, 2)
        assertEquals(listOf(10L, 11L), plan.messageIds)
        assertEquals(2, plan.messageCount)
        assertEquals(4, plan.bubbleCount)
    }

    @Test fun `selection cannot cross persona scene or mode boundaries`() {
        val messages = listOf(message(10), message(11, 2), message(12, 3), message(13, persona = 2),
            message(14, 2).let { it.copy(dto = it.dto.copy(mode = "daily")) })
        val selected = messages.map { it.id }.toSet()
        assertEquals(listOf(10L), chatDeletePlan(messages, selected, 1, null).messageIds)
        assertEquals(listOf(11L), chatDeletePlan(messages, selected, 1, 2).messageIds)
    }

    @Test fun `pending and invalid server ids cannot reach integer delete endpoint`() {
        val messages = listOf(message(-1), message(0), message(Int.MAX_VALUE.toLong() + 1), message(5))
        assertEquals(listOf(5L), chatDeletePlan(messages, messages.map { it.id }.toSet(), 1, null).messageIds)
        assertEquals(0, chatDeletePlan(messages, emptySet(), 1, null).messageCount)
    }

    @Test fun `delete removes whole scene source and cancels queued paragraphs`() {
        val reply = sceneReply(10)
        val queue = ChatRevealQueue()
        queue.update(listOf(message(9, 2)), historyReady = true)
        queue.update(listOf(message(9, 2), reply), historyReady = true)
        assertTrue(queue.hasPending())
        val remaining = removeDeletedChatMessages(listOf(message(9, 2), reply, message(11, 2)), setOf(10))
        queue.update(remaining, historyReady = true)
        queue.flushAll()
        assertEquals(listOf(9L, 11L), remaining.map { it.id })
        assertTrue(queue.visible().none { it.source.id == 10L })
    }

    @Test fun `delete removes quote excerpts and all retry references but preserves pending content`() {
        val payloads = listOf(RetryPayload.Text("待重试文字", "t", 10), RetryPayload.Voice("audio", 2, "v", 10),
            RetryPayload.Image("image", "image/png", "image.png", "图片说明", "i", 10))
        val pending = payloads.mapIndexed { index, payload -> message(-index - 1L).let {
            it.copy(dto = it.dto.copy(role = "user", replyToMessageId = 10), sendStatus = SendStatus.FAILED,
                quotedSummary = "应移除的引用正文", retryPayload = payload)
        } }
        val after = removeDeletedChatMessages(listOf(message(10)) + pending, setOf(10))
        assertEquals(pending.map { it.dto.content }, after.map { it.dto.content })
        assertTrue(after.all { it.dto.replyToMessageId == null && it.quotedSummary == null && it.sendStatus == SendStatus.FAILED })
        assertNull((after[0].retryPayload as RetryPayload.Text).replyToMessageId)
        assertNull((after[1].retryPayload as RetryPayload.Voice).replyToMessageId)
        assertNull((after[2].retryPayload as RetryPayload.Image).replyToMessageId)
    }

    @Test fun `unrelated quote remains intact`() {
        val unrelated = message(12).let { it.copy(dto = it.dto.copy(replyToMessageId = 11), quotedSummary = "保留引用") }
        assertEquals(listOf(unrelated), removeDeletedChatMessages(listOf(message(10), unrelated), setOf(10)))
    }

    @Test fun `late history cannot resurrect a deleted scene reply`() {
        val before = listOf(sceneReply(10), message(11, 2))
        val after = removeDeletedChatMessages(before, setOf(10))
        val merged = mergeHistorySnapshot(before.map { it.dto }, before, after, 2, setOf(10))
        assertEquals(listOf(11L), merged.map { it.id })
        assertEquals(1, chatDeletePlan(merged, setOf(10, 11), 1, 2).messageCount)
    }
}
