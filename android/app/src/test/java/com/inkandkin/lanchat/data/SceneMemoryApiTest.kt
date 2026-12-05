package com.inkandkin.lanchat.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class SceneMemoryApiTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `unentered scene can load without a memory row`() {
        val detail = json.decodeFromString<SceneMemoryDetail>("""{"ok":true,"memory":{"stateId":null,"storyState":null,"cache":null}}""")
        assertNull(detail.memory.stateId)
        assertNull(detail.memory.cache)
    }

    @Test fun `receipt keeps calibrated turns and updates cache`() {
        val oldFact = SceneMemoryFact("f1", "旧事实")
        val updatedFact = SceneMemoryFact("f2", "已经确认的新事实", source = "user")
        val current = SceneMemoryDetail(
            memory = SceneMemorySnapshot(
                3,
                SceneMemoryStory(9, "today"),
                SceneMemoryCache("本地详情摘要", listOf(oldFact), listOf(SceneMemoryThread("t1", "待推进")))
            )
        )
        val next = SceneMemorySnapshot(
            3,
            SceneMemoryStory(0),
            SceneMemoryCache("最新摘要", listOf(updatedFact), listOf(SceneMemoryThread("t1", "待推进")))
        )
        val merged = mergeSceneMemoryReceipt(current, next)!!
        assertEquals(9, merged.memory.storyState!!.turn)
        assertEquals("最新摘要", merged.memory.cache!!.summary)
        assertEquals(listOf(updatedFact), merged.memory.cache.pinnedFacts)
        assertEquals(1, merged.memory.cache.openThreads.size)
    }

    @Test fun `receipt from replaced memory row requires reload`() {
        assertNull(mergeSceneMemoryReceipt(SceneMemoryDetail(memory = SceneMemorySnapshot(3)), SceneMemorySnapshot(4)))
        assertNull(mergeSceneMemoryReceipt(SceneMemoryDetail(memory = SceneMemorySnapshot(3)), SceneMemorySnapshot()))
        assertEquals(4, mergeSceneMemoryReceipt(SceneMemoryDetail(), SceneMemorySnapshot(4))!!.memory.stateId)
    }

    @Test fun `request cannot replace persona scene or action scope`() {
        for (key in listOf("personaId", "sceneId", "action")) {
            assertThrows(IllegalArgumentException::class.java) { sceneMemoryActionBody(2, "update", buildJsonObject { put(key, 8) }) }
        }
        assertThrows(IllegalArgumentException::class.java) { sceneMemoryActionBody(0, "update", buildJsonObject {}) }
        assertThrows(IllegalArgumentException::class.java) { sceneMemoryActionBody(2, "unknown", buildJsonObject {}) }
        val request = sceneMemoryActionBody(2, "update", buildJsonObject { put("removePinnedFactId", "fact-1") })
        assertEquals("2", request["personaId"].toString())
        assertEquals("\"fact-1\"", request["removePinnedFactId"].toString())
    }

    @Test fun `old server silent no-op is not accepted as a saved fact`() {
        val old = SceneMemoryReceipt(success = true, memory = SceneMemorySnapshot(cache = SceneMemoryCache()))
        assertThrows(IllegalStateException::class.java) { old.requireFactSaved("人物说明") }
        val saved = old.copy(memory = SceneMemorySnapshot(cache = SceneMemoryCache(pinnedFacts = listOf(SceneMemoryFact("f1", "人物说明", "user")))))
        assertSame(saved, saved.requireFactSaved("人物说明"))
        assertThrows(IllegalStateException::class.java) { saved.requireFactRemoved("f1") }
        assertSame(saved, saved.requireFactRemoved("already-removed"))
    }
}
