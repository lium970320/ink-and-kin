package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.AiRelayDto
import com.inkandkin.lanchat.model.AiRelayServiceTier
import com.inkandkin.lanchat.model.supportsAiRelayServiceTier
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRelayServiceTierTest {
    private val relayUrl = "https://relay.example.test/v1"
    private val model = "gpt-4o"

    @Test fun readsExistingAndLegacyRelaySettings() {
        val stored = Json.decodeFromString<AiRelayDto>("""{"serviceTier":"fast"}""")
        val inherited = Json.decodeFromString<AiRelayDto>("""{"serviceTier":null}""")
        val legacy = Json.decodeFromString<AiRelayDto>("{}")

        assertEquals(AiRelayServiceTier.FAST, AiRelayServiceTier.fromWireValue(stored.serviceTier))
        assertEquals(AiRelayServiceTier.FOLLOW_RELAY, AiRelayServiceTier.fromWireValue(inherited.serviceTier))
        assertEquals(AiRelayServiceTier.FOLLOW_RELAY, AiRelayServiceTier.fromWireValue(legacy.serviceTier))
    }

    @Test fun supportsOpenAiCompatibleRelaysOutsideClaudeAndOllama() {
        assertTrue(supportsAiRelayServiceTier("OpenAI", relayUrl, model))
        assertTrue(supportsAiRelayServiceTier("DeepSeek", "http://127.0.0.1:8080/v1", "deepseek-chat"))
        assertTrue(supportsAiRelayServiceTier("OpenAI", "", ""))
        assertTrue(supportsAiRelayServiceTier("OpenAI", null, null))
        assertFalse(supportsAiRelayServiceTier(" Claude ", relayUrl, model))
        assertFalse(supportsAiRelayServiceTier("ollama", relayUrl, model))
        assertFalse(supportsAiRelayServiceTier("   ", relayUrl, model))
        assertFalse(supportsAiRelayServiceTier("OpenAI", "relay.example.test/v1", model))
    }

    @Test fun saveDistinguishesAnOmittedTierFromAnExplicitClear() {
        assertEquals("{}", savedTier(null))
        assertEquals("""{"serviceTier":null}""", savedTier(AiRelayServiceTier.FOLLOW_RELAY))
        assertEquals("{}", savedTier(AiRelayServiceTier.FOLLOW_RELAY, provider = "Claude"))
        assertEquals("{}", savedTier(AiRelayServiceTier.FAST, provider = "Ollama"))
        assertEquals("{}", savedTier(AiRelayServiceTier.FAST, url = "relay.example.test/v1"))
    }

    @Test fun saveSendsAllExplicitSpeedValues() {
        assertEquals("""{"serviceTier":"default"}""", savedTier(AiRelayServiceTier.STANDARD))
        assertEquals("""{"serviceTier":"fast"}""", savedTier(AiRelayServiceTier.FAST))
        assertEquals("""{"serviceTier":"ultrafast"}""", savedTier(AiRelayServiceTier.ULTRAFAST))
    }

    private fun savedTier(
        tier: AiRelayServiceTier?,
        provider: String = "OpenAI",
        url: String? = relayUrl,
        relayModel: String? = model
    ): String =
        buildJsonObject {
            putAiRelayServiceTier(provider, url, relayModel, tier)
        }.toString()
}
