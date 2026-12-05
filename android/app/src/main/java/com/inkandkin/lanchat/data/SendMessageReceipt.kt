package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.MobileMessageDto
import kotlinx.serialization.json.*

data class SendMessageReceipt(
    val messages: List<MobileMessageDto>,
    val turnId: String? = null,
    val userMessageId: Long? = null,
    val mediaUrl: String? = null
)

internal fun decodeSendMessageReceipt(json: Json, raw: String, messages: List<MobileMessageDto>): SendMessageReceipt {
    val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    val mediaUrl = (root?.get("audioUrl") as? JsonPrimitive)?.contentOrNull
        ?: (root?.get("imageUrl") as? JsonPrimitive)?.contentOrNull
    return SendMessageReceipt(messages,
        (root?.get("turnId") as? JsonPrimitive)?.contentOrNull,
        (root?.get("userMessageId") as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 },
        mediaUrl)
}
