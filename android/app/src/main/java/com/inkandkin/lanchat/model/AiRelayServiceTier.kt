package com.inkandkin.lanchat.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class AiRelayServiceTier(val wireValue: String?, val label: String) {
    FOLLOW_RELAY(null, "跟随中转站"),
    STANDARD("default", "标准"),
    FAST("fast", "Fast"),
    ULTRAFAST("ultrafast", "Ultrafast");

    companion object {
        fun fromWireValue(value: String?): AiRelayServiceTier =
            entries.firstOrNull { it.wireValue == value } ?: FOLLOW_RELAY
    }
}

private val unsupportedServiceTierProviders = setOf("claude", "ollama")

internal fun supportsAiRelayServiceTier(providerName: String, baseUrl: String?, model: String?): Boolean {
    val normalizedProvider = providerName.trim().lowercase()
    if (normalizedProvider.isEmpty() || normalizedProvider in unsupportedServiceTierProviders) return false
    val trimmedUrl = baseUrl?.trim().orEmpty()
    if (trimmedUrl.isNotEmpty() && trimmedUrl.toHttpUrlOrNull() == null) return false
    return true
}
