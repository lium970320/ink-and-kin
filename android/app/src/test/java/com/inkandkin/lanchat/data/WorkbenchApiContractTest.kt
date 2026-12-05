package com.inkandkin.lanchat.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkbenchApiContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `online context state takes precedence over segment fallback`() {
        val response = json.decodeFromString<WorkbenchContext>(
            """{"ok":true,"startAfterMessageId":12,"messages":[
              {"id":18,"role":"user","contextOverride":false,"effectiveInContext":false},
              {"id":7,"role":"assistant","contextOverride":true,"effectiveInContext":true},
              {"id":11,"role":"user"},
              {"id":19,"role":"assistant","includedInContext":false}
            ]}"""
        )
        assertEquals(listOf(false, true, false, false), response.messages.map { it.isIncluded(response.startAfterMessageId) })
    }

    @Test
    fun `source overview reads actual search hits and chapter counts`() {
        val data = json.decodeFromString<WorkbenchSourcesResponse>(
            """{"ok":true,"overview":{
              "stats":{"sourceCount":1,"chunkCount":2,"chapterCount":1,"tokenEstimate":120},
              "topKeywords":["山"],"sources":[{"id":4,"title":"原著","sourceType":"epub","chunkCount":2,
                "chapterCount":1,"tokenEstimate":120,"chapters":[{"title":"归来","chunkCount":2,"tokenEstimate":120}]}],
              "search":{"query":"山","results":[{"id":8,"sourceTitle":"原著","chapterTitle":"归来",
                "chunkIndex":0,"content":"山色渐深。","score":2.5,"matchedTerms":["山"]}]}
            }}"""
        ).overview
        assertEquals(1, data.stats.sourceCount)
        assertEquals(2, data.sources.single().chapters.single().chunkCount)
        assertEquals("山色渐深。", data.search.results.single().content)
        assertEquals(listOf("山"), data.search.results.single().matchedTerms)
    }

    @Test
    fun `no deletion and historical dates retain service response semantics`() {
        val deletion = json.decodeFromString<WorkbenchDeleteResponse>(
            """{"ok":true,"result":{"deletedMessages":0,"deletedMemories":0,"backupFileName":null}}"""
        ).result
        val diary = json.decodeFromString<WorkbenchDiaryResponse>(
            """{"ok":true,"entries":[],"missingDates":["2026-11-16"],"dates":["2025-09-09"]}"""
        )
        val missingDay = json.decodeFromString<WorkbenchDiaryDayResponse>("""{"ok":true,"entry":null}""")
        assertEquals(0, deletion.deletedMessages)
        assertNull(deletion.backupFileName)
        assertTrue(diary.entries.isEmpty())
        assertEquals(listOf("2025-09-09"), diary.dates)
        assertFalse(diary.missingDates.contains("2025-09-09"))
        assertNull(missingDay.entry)
    }
}
