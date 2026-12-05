package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.MessagesPageResponseDto
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.MobileScenePartDto
import com.inkandkin.lanchat.model.SendStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class MessageHistorySyncTest {
    private fun message(id: Long, scene: Int? = null, content: String = "消息$id") = MobileMessageDto(
        id = id, personaId = 1, role = "assistant", content = content,
        sceneId = scene, mode = if (scene == null) "daily" else "scene")
    private fun items(vararg ids: Long) = ids.map { ChatMessageItem(message(it)) }

    @Test fun `reconnect reads all 123 missed messages in cursor order`() = runBlocking {
        val cursors = mutableListOf<Long>()
        val received = mutableListOf<Long>()
        syncMessagePages(100, load = { cursor ->
            cursors += cursor
            val ids = ((cursor + 1)..223L).take(50)
            MessagesPageResponseDto(ids.map { message(it) }, hasMore = ids.last() < 223)
        }, accept = { page -> received += page.messages.map { it.id }; true })
        assertEquals(listOf(100L, 150L, 200L), cursors)
        assertEquals((101L..223L).toList(), received)
    }

    @Test fun `live arrival above page does not skip the next cursor`() = runBlocking {
        val cursors = mutableListOf<Long>()
        var timeline = items(100)
        syncMessagePages(100, load = { cursor ->
            cursors += cursor
            if (cursor == 100L) MessagesPageResponseDto(listOf(message(101), message(102)), true)
            else MessagesPageResponseDto(listOf(message(103), message(104)))
        }, accept = { page ->
            timeline = ChatMessageReconciler.merge(timeline, message(999))
            page.messages.forEach { timeline = ChatMessageReconciler.merge(timeline, it) }
            true
        })
        assertEquals(listOf(100L, 102L), cursors)
        assertEquals(listOf(100L, 101L, 102L, 103L, 104L, 999L), timeline.map { it.id })
    }

    @Test fun `scene change rejects page and stops further reads`() = runBlocking {
        var loads = 0
        var displayed = emptyList<MobileMessageDto>()
        syncMessagePages(100, load = {
            loads++
            MessagesPageResponseDto(listOf(message(101, 2)), true, activeSceneId = 2)
        }, accept = { page ->
            if (page.activeSceneId != 1) false else { displayed = page.messages; true }
        })
        assertEquals(1, loads)
        assertTrue(displayed.isEmpty())
    }

    @Test fun `empty last page finishes normally`() = runBlocking {
        var loads = 0
        syncMessagePages(100, { loads++; MessagesPageResponseDto() }, { true })
        assertEquals(1, loads)
    }

    @Test fun `non advancing server cursor fails instead of looping`() = runBlocking {
        for (rows in listOf(emptyList(), listOf(message(100)))) {
            try {
                syncMessagePages(100, { MessagesPageResponseDto(rows, true) }, { true })
                fail("应拒绝无进展的分页")
            } catch (_: IOException) { }
        }
    }

    @Test fun `network failure remains visible to caller`() = runBlocking {
        try {
            syncMessagePages(100, { throw IOException("连接断开") }, { true })
            fail("应保留网络失败")
        } catch (error: IOException) { assertEquals("连接断开", error.message) }
    }

    @Test fun `cancellation is not converted to successful sync`() = runBlocking {
        try {
            syncMessagePages(100, { throw CancellationException("会话已切换") }, { true })
            fail("应传播取消")
        } catch (error: CancellationException) { assertEquals("会话已切换", error.message) }
    }

    @Test fun `late snapshot keeps messages received while request was in flight`() {
        val merged = mergeHistorySnapshot(listOf(message(100)), items(100), items(100, 101, 102), null)
        assertEquals(listOf(100L, 101L, 102L), merged.map { it.id })
    }

    @Test fun `snapshot does not resurrect messages recalled during request`() {
        val merged = mergeHistorySnapshot(listOf(message(100), message(101)), items(100), emptyList(), null, setOf(101))
        assertTrue(merged.isEmpty())
    }

    @Test fun `snapshot keeps updated live content but removes stale cached history`() {
        val updated = ChatMessageItem(message(100, content = "更新后的消息"))
        val merged = mergeHistorySnapshot(listOf(message(100)), items(99, 100), listOf(items(99).first(), updated), null)
        assertEquals(listOf(100L), merged.map { it.id })
        assertEquals("更新后的消息", merged.single().dto.content)
    }

    @Test fun `snapshot keeps same source scene attribution and honors changed source text`() {
        val old = message(97, 2, "原始正文")
        val structured = old.copy(sceneParts = listOf(MobileScenePartDto("dialogue", "对话", "阿禾")))
        val current = listOf(ChatMessageItem(structured))
        assertEquals(structured.sceneParts, mergeHistorySnapshot(listOf(old), current, current, 2).single().dto.sceneParts)
        assertEquals(structured.sceneParts, mergeHistorySnapshot(listOf(old), listOf(ChatMessageItem(old)), current, 2).single().dto.sceneParts)
        assertNull(mergeHistorySnapshot(listOf(old.copy(content = "改写正文")), current, current, 2).single().dto.sceneParts)
        assertTrue(mergeHistorySnapshot(listOf(old), current, current, 3).isEmpty())
    }

    @Test fun `recent refresh replaces scene attribution in place and preserves older history and pending sends`() {
        val older = ChatMessageItem(message(5, 2))
        val cached = ChatMessageItem(message(97, 2).copy(
            sceneParts = listOf(MobileScenePartDto("unattributed", "等一下。")),
            excludedFromContext = true, replyToMessageId = older.id
        ), quotedSummary = "早先的消息")
        val sending = ChatMessageItem(message(-1, 2).copy(role = "user"), sendStatus = SendStatus.SENDING)
        val fresh = cached.dto.copy(
            sceneParts = listOf(MobileScenePartDto("dialogue", "等一下。", "阿禾")),
            excludedFromContext = false, replyToMessageId = null
        )
        val current = listOf(older, cached, sending)
        val refreshed = refreshLoadedSceneParts(listOf(fresh, message(120, 2)), current, current, 1, 2, emptySet())
        assertEquals(listOf(older, cached.copy(dto = cached.dto.copy(sceneParts = fresh.sceneParts)), sending), refreshed)
        assertSame(older, refreshed.first())
        assertSame(sending, refreshed.last())
    }

    @Test fun `recent refresh never restores recalled rows or replaces newer live parts`() {
        val oldParts = listOf(MobileScenePartDto("unattributed", "留一下。"))
        val newParts = listOf(MobileScenePartDto("dialogue", "留一下。", "阿禾"))
        val recalled = ChatMessageItem(message(97, 2).copy(sceneParts = oldParts))
        val cached = ChatMessageItem(message(98, 2).copy(sceneParts = oldParts))
        val newer = cached.copy(dto = cached.dto.copy(sceneParts = newParts))
        val arrival = ChatMessageItem(message(99, 2))
        val result = refreshLoadedSceneParts(listOf(recalled.dto, cached.dto, arrival.dto.copy(sceneParts = oldParts)),
            listOf(recalled, cached), listOf(newer, arrival), 1, 2, setOf(recalled.id))
        assertEquals(listOf(newer, arrival), result)
    }

    @Test fun `recent refresh ignores responses without parts and rows from a different source`() {
        val cached = ChatMessageItem(message(97, 2).copy(sceneParts = listOf(MobileScenePartDto("unattributed", "走吧。"))))
        val fresh = cached.dto.copy(sceneParts = listOf(MobileScenePartDto("dialogue", "走吧。", "阿禾")))
        val current = listOf(cached)
        for (row in listOf(fresh.copy(sceneParts = null), fresh.copy(personaId = 3), fresh.copy(sceneId = 3),
            fresh.copy(mode = "daily"), fresh.copy(content = "换了正文"), fresh.copy(role = "user"))) {
            assertEquals(current, refreshLoadedSceneParts(listOf(row), current, current, 1, 2, emptySet()))
        }
    }

    @Test fun `new scene cannot inherit old scene messages or unsent text`() {
        val pending = ChatMessageItem(message(-1).copy(role = "user"))
        val merged = mergeHistorySnapshot(listOf(message(200, 2)), items(100), items(100, 101) + pending, 2)
        assertEquals(listOf(200L), merged.map { it.id })
    }

    @Test fun `snapshot still reconciles a pending message against server receipt`() {
        val pending = ChatMessageItem(message(-1).copy(role = "user", clientMsgId = "request-a"))
        val receipt = pending.dto.copy(id = 101)
        val merged = mergeHistorySnapshot(listOf(receipt), emptyList(), listOf(pending), null)
        assertEquals(listOf(101L), merged.map { it.id })
    }

    @Test fun `duplicate request is coalesced and different personas remain independent`() {
        val tracker = HistoryRequestTracker()
        val first = tracker.start(1, HistoryRequestTracker.Kind.INITIAL)!!
        assertNull(tracker.start(1, HistoryRequestTracker.Kind.INITIAL))
        assertNotNull(tracker.start(2, HistoryRequestTracker.Kind.INITIAL))
        assertTrue(tracker.finish(first))
        assertNotNull(tracker.start(1, HistoryRequestTracker.Kind.INITIAL))
    }

    @Test fun `old completion cannot clear new scene loading indicator`() {
        val tracker = HistoryRequestTracker()
        val old = tracker.start(1, HistoryRequestTracker.Kind.OLDER)!!
        tracker.invalidate(1)
        val fresh = tracker.start(1, HistoryRequestTracker.Kind.OLDER)!!
        assertFalse(tracker.isCurrent(old))
        assertFalse(tracker.finish(old))
        assertTrue(tracker.isCurrent(fresh))
        tracker.clear()
        assertFalse(tracker.isCurrent(fresh))
    }

    @Test fun `recent scene refresh is coalesced without blocking incremental history and invalidates on scene switch`() {
        val tracker = HistoryRequestTracker()
        val recent = tracker.start(1, HistoryRequestTracker.Kind.RECENT_SCENE_PARTS)!!
        val incremental = tracker.start(1, HistoryRequestTracker.Kind.INCREMENTAL)!!
        assertNull(tracker.start(1, HistoryRequestTracker.Kind.RECENT_SCENE_PARTS))
        tracker.invalidate(1)
        assertFalse(tracker.isCurrent(recent))
        assertFalse(tracker.isCurrent(incremental))
    }
}
