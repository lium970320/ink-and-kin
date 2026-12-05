package com.inkandkin.lanchat.ui.components

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileDiagnosticsDataTest {
    private fun obj(raw: String) = Json.parseToJsonElement(raw) as JsonObject

    @Test
    fun incompletePayloadDoesNotInventUsageOrStatus() {
        val data = MobileDiagnosticsData(obj("""
            {"scheduleState":{"stateId":"sleeping","dayKind":"weekday"},
             "runtimeLifeState":{"status":"drowsy_awake"},
             "runtimeDiagnostics":{"lastTurnAt":"2026-11-15T18:03:04.000Z","channel":"mobile",
                "memoryRecallUsed":false,"turnPlan":{"intent":"source_recall","memoryMode":"source_library"}},
             "llmUsage":{"today":{"calls":0,"inputTokens":null},"recent":[]},
             "sourceLibrary":{"chunks":0}}
        """.trimIndent()))

        assertEquals("半睡半醒", data.currentState)
        assertEquals("原著回忆", data.currentIntent)
        assertEquals("11-16 02:03:04", data.lastTurn)
        assertEquals("手机直连", data.eventGroup()?.fields?.toMap()?.get("消息通道"))
        assertEquals("0 次", data.today.diagCount("calls", " 次"))
        assertNull(data.today.diagCount("inputTokens"))
        assertEquals("0", data.sourceChunks)
        assertTrue(data.calls?.isEmpty() == true)
        val handling = data.plannerGroups().single { it.title == "本轮处理与预览" }.fields.toMap()
        assertEquals("未使用", handling["记忆召回"])
        assertNull(handling["视觉识别"])
        assertNull(diagnosticShare(0L, 0L))
        assertEquals(0f, diagnosticShare(0L, 5L))
    }

    @Test
    fun scheduledSlotMatchesTheBaseDateAcrossMidnight() {
        val randomized = obj("""
            {"days":{"2026-11-15":{"23:58":{"baseDate":"2026-11-15","baseTime":"23:58",
                "actualDate":"2026-11-16","actualTime":"00:03","offsetMinutes":5}}}}
        """.trimIndent())
        val slot = diagnosticSlots(randomized, obj("""{"23:58":"2026-11-15"}"""))!!.single()

        assertEquals("2026-11-16", slot.actualDate)
        assertEquals("00:03", slot.actualTime)
        assertEquals("+5 分钟", slot.shift)
        assertEquals(true, slot.sent)
        assertNull(diagnosticSlots(randomized, null)!!.single().sent)
        assertEquals(false, diagnosticSlots(randomized, obj("""{"23:58":"2026-11-16"}"""))!!.single().sent)
    }

    @Test
    fun recentCallsCanPageThroughAllServerRecordsAndHandleRefreshShrinkage() {
        val records = (1..20).toList()
        val displayed = (0..2).flatMap { requested ->
            val page = mobileDiagnosticsPage(records.size, requested)
            records.subList(page.start, page.end)
        }

        assertEquals(records, displayed)
        assertEquals(MobileDiagnosticsPage(0, 7, 0, 1), mobileDiagnosticsPage(7, 2))
        assertEquals(MobileDiagnosticsPage(0, 0, 0, 0), mobileDiagnosticsPage(0, 2))
    }

    @Test
    fun callErrorsKeepUsefulContextWithoutKnownCredentialFields() {
        val safe = diagnosticCallError(
            "请求失败 https://user:pass@example.test/api?token=value#info; authorization: Bearer example-credential"
        ).orEmpty()

        assertTrue(safe.contains("请求失败"))
        assertTrue(safe.contains("https://example.test/api"))
        assertFalse(safe.contains("user:pass"))
        assertFalse(safe.contains("token=value"))
        assertFalse(safe.contains("example-credential"))
        assertEquals("/uploads/example.png", diagnosticAddress("/uploads/example.png?secret=value"))
    }
}
