package com.inkandkin.lanchat.ui

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.PersonaSummaryDto

internal enum class ChatPartKind { USER, DIALOGUE, NARRATION, UNATTRIBUTED, MEDIA }
internal enum class ChatLane { LEFT, RIGHT, CENTER }

internal data class ChatSpeakerPlacement(
    val lane: ChatLane,
    val name: String? = null,
    val usePersonaAvatar: Boolean = false
)

internal data class ChatDisplayPart(
    val source: ChatMessageItem,
    val index: Int,
    val text: String,
    val kind: ChatPartKind,
    val speaker: String? = null
) {
    val key: String get() = "${source.id}:$index"

    fun isDialogueContinuation(previous: ChatDisplayPart?): Boolean =
        previous != null && previous.source.id == source.id &&
            kind == ChatPartKind.DIALOGUE && previous.kind == ChatPartKind.DIALOGUE &&
            (!source.dto.isSceneMode || (speaker != null && speaker.equals(previous.speaker, ignoreCase = true)))

    fun speakerPlacement(persona: PersonaSummaryDto, sceneUserFallback: String?): ChatSpeakerPlacement {
        if (source.dto.isUser) {
            val dto = source.dto
            val name = if (dto.isSceneMode && dto.messageType == "text" && !dto.isVoice && !dto.isImage) {
                persona.sceneUserName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: sceneUserFallback?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "我"
            } else null
            return ChatSpeakerPlacement(ChatLane.RIGHT, name)
        }
        if (kind == ChatPartKind.NARRATION || kind == ChatPartKind.UNATTRIBUTED) {
            return ChatSpeakerPlacement(ChatLane.CENTER)
        }
        if (!source.dto.isSceneMode || kind == ChatPartKind.MEDIA) {
            return ChatSpeakerPlacement(ChatLane.LEFT, persona.name, usePersonaAvatar = true)
        }
        val name = speaker?.trim()?.takeIf { it.isNotEmpty() } ?: return ChatSpeakerPlacement(ChatLane.CENTER)
        return if (name.equals(persona.name.trim(), ignoreCase = true)) {
            ChatSpeakerPlacement(ChatLane.LEFT, persona.name, usePersonaAvatar = true)
        } else {
            ChatSpeakerPlacement(ChatLane.RIGHT, name)
        }
    }
}

/** 展示分段独立于数据库消息；复制、引用和重试仍使用完整的原始消息。 */
internal object ChatParagraphs {
    private val tokens = Regex("【[^】]*】|(?m)^(?:旁白|动作|场景描写)[：:][^\\n]*|(?m)^(?:台词|对白)[：:][^\\n]*|“[^”]*”|‘[^’]*’|「[^」]*」|『[^』]*』|＂[^＂]*＂|\"[^\"\\n]+\"|(?<![A-Za-z0-9*])\\*[^\\s*](?:[^*]*[^\\s*])?\\*(?![A-Za-z0-9*])|（[^）]*）|(?<![A-Za-z0-9])\\((?=[^)]*[一-鿿])[^)]*\\)")
    private val namedLine = Regex("(?m)^[ \\t]*([\\u3400-\\u9fff·]{1,10}|[A-Za-z][A-Za-z. '-]{0,29})[：:][ \\t]*([^\\r\\n]+)")
    private val nonSpeakerLabels = setOf(
        "旁白", "动作", "场景描写", "台词", "对白", "说话", "对话", "叙述", "地点", "时间", "提示", "说明",
        "场景", "背景", "环境", "内容", "我", "你", "他", "她", "人物", "角色", "用户", "主角", "配角", "路人", "来人"
    )
    private val nonSpeakerSuffix = Regex("(?:说|问|答|说道|问道|回答|心想|想到)$")
    private val speechOpeners = setOf('“', '‘', '「', '『', '＂', '"')
    private fun isSpeech(text: String) = text.first() in speechOpeners || text.startsWith("台词：") || text.startsWith("台词:") || text.startsWith("对白：") || text.startsWith("对白:")
    private data class MarkedSpan(val range: IntRange, val value: String, val speaker: String? = null) {
        val hasSpeaker: Boolean get() = speaker != null
    }
    private data class Piece(val text: String, val kind: ChatPartKind, val speaker: String? = null)

    /** 最先开始的完整标记拥有内部文本；方括号旁白支持嵌套。 */
    private fun markedSpans(raw: String, scene: Boolean): List<MarkedSpan> {
        val names = if (scene) namedLine.findAll(raw).mapNotNull { match ->
            val name = match.groupValues[1].trim()
            if (name in nonSpeakerLabels || nonSpeakerSuffix.containsMatchIn(name)) return@mapNotNull null
            val body = match.groups[2] ?: return@mapNotNull null
            val narrationStart = tokens.findAll(body.value).firstOrNull { it.value.startsWith('【') }?.range?.first
                ?: body.value.length
            val speech = body.value.substring(0, narrationStart).trim()
            if (speech.isEmpty() || speech.startsWith('【')) null
            else MarkedSpan(match.range.first until (body.range.first + narrationStart), speech, speaker = name)
        }.toList() else emptyList()
        val result = mutableListOf<MarkedSpan>()
        var cursor = 0
        var nameIndex = 0
        while (cursor < raw.length) {
            while (nameIndex < names.size && names[nameIndex].range.first < cursor) nameIndex++
            val named = names.getOrNull(nameIndex)
            val match = tokens.find(raw, cursor)
            if (named != null && (match == null || named.range.first <= match.range.first)) {
                result.add(named)
                cursor = named.range.last + 1
                continue
            }
            if (match == null) break
            if (!match.value.startsWith('【')) {
                result.add(MarkedSpan(match.range, match.value))
                cursor = match.range.last + 1
                continue
            }
            val begin = match.range.first
            cursor = begin
            var depth = 0
            do {
                if (raw[cursor] == '【') depth++
                if (raw[cursor] == '】') depth--
                cursor++
            } while (cursor < raw.length && depth > 0)
            if (depth == 0) {
                result.add(MarkedSpan(begin until cursor, raw.substring(begin, cursor)))
            } else {
                // 未闭合的孤立【仅跳过该字符，避免吞掉后文的合法旁白或台词
                cursor = begin + 1
            }
        }
        return result
    }

    private fun isSpeechParagraph(raw: String, span: MarkedSpan): Boolean {
        if (!isSpeech(span.value)) return false
        val lineStart = raw.lastIndexOf('\n', (span.range.first - 1).coerceAtLeast(0)) + 1
        val lineEnd = raw.indexOf('\n', span.range.last + 1).let { if (it < 0) raw.length else it }
        val before = raw.substring(lineStart, span.range.first).trim()
        val after = raw.substring(span.range.last + 1, lineEnd).trim()
        return before.endsWith('：') || before.endsWith(':') ||
            (before.isEmpty() && after.all { it in "。！？!?；;，," })
    }

    fun split(item: ChatMessageItem): List<ChatDisplayPart> {
        val dto = item.dto
        if (dto.isUser) return listOf(ChatDisplayPart(item, 0, dto.content, ChatPartKind.USER))
        if (dto.isVoice || dto.isImage || dto.isSticker || dto.messageType != "text") {
            return listOf(ChatDisplayPart(item, 0, dto.content, ChatPartKind.MEDIA))
        }
        if (dto.isSceneMode) dto.sceneParts?.let { sceneParts ->
            val structured = sceneParts.mapNotNull { part ->
                val text = part.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val speaker = part.speaker?.trim()?.takeIf { it.isNotEmpty() }
                when {
                    part.kind == "narration" -> Piece(text, ChatPartKind.NARRATION)
                    part.kind == "dialogue" && speaker != null -> Piece(text, ChatPartKind.DIALOGUE, speaker)
                    else -> Piece(text, ChatPartKind.UNATTRIBUTED)
                }
            }
            return structured.mapIndexed { index, part ->
                ChatDisplayPart(item, index, part.text, part.kind, part.speaker)
            }
        }
        val raw = if (dto.isSceneMode) {
            val visible = dto.content.substringBefore("[[SCENE_PROMPT]]").trim()
            if (visible.isEmpty()) return emptyList()
            SceneNarration.mergeFragments(visible)
        } else dto.content
        val matches = markedSpans(raw, dto.isSceneMode)
        // 旧场景的无署名文本仍按原格式切段，显示时保持中性。
        // 无显式旁白、但有引号台词时，兼容“叙述 + 引号台词”的散文格式。
        val hasNarrationMarkers = matches.any { !it.hasSpeaker && !isSpeech(it.value) }
        val outsideKind = if (dto.isSceneMode && !hasNarrationMarkers && matches.any { isSpeechParagraph(raw, it) }) {
            ChatPartKind.NARRATION
        } else ChatPartKind.DIALOGUE
        val result = ArrayList<Piece>()
        val fragments = ArrayList<Pair<String, ChatPartKind>>()
        fun fragment(text: String, kind: ChatPartKind) {
            if (text.isEmpty()) return
            if (fragments.lastOrNull()?.second == kind) {
                val previous = fragments.removeAt(fragments.lastIndex)
                fragments.add((previous.first + text) to kind)
            } else fragments.add(text to kind)
        }
        fun outside(start: Int, end: Int) {
            var position = start
            while (position < end) {
                val lineStart = raw.lastIndexOf('\n', (position - 1).coerceAtLeast(0)) + 1
                val lineEnd = raw.indexOf('\n', position).let { if (it < 0) raw.length else it }
                val next = minOf(end, lineEnd + 1)
                val inlineSpeech = matches.any {
                    it.range.first >= lineStart && it.range.first < lineEnd && isSpeech(it.value) && !isSpeechParagraph(raw, it)
                }
                fragment(raw.substring(position, next), if (inlineSpeech) ChatPartKind.DIALOGUE else outsideKind)
                position = next
            }
        }
        fun append(text: String, kind: ChatPartKind) {
            text.split(Regex("\\r?\\n+")).map(String::trim).filter(String::isNotEmpty).forEach { paragraph ->
                // 超长段落只在完整句子边界拆开，不截断字符或省略正文。
                var chunk = StringBuilder()
                paragraph.split(Regex("(?<=[。！？!?；;])")).filter(String::isNotEmpty).forEach { sentence ->
                    val closingOnly = sentence.all { it in "”」』\"）)】" }
                    if (!closingOnly && chunk.isNotEmpty() && chunk.length + sentence.length > 160) {
                        result.add(Piece(chunk.toString(), kind)); chunk = StringBuilder()
                    }
                    chunk.append(sentence)
                }
                if (chunk.isNotEmpty()) result.add(Piece(chunk.toString(), kind))
                else result.add(Piece(paragraph, kind))
            }
        }
        fun flushFragments() {
            fragments.forEach { (text, kind) -> append(text, kind) }
            fragments.clear()
        }

        var cursor = 0
        matches.forEach { match ->
            outside(cursor, match.range.first)
            val kind = if (match.hasSpeaker || isSpeech(match.value)) ChatPartKind.DIALOGUE else ChatPartKind.NARRATION
            if (match.hasSpeaker || (dto.isSceneMode && match.value.startsWith('【'))) {
                // 一对完整的【】就是原文指定的一个旁白段，按原样显示在同一张卡片里。
                flushFragments()
                result.add(Piece(match.value, kind, match.speaker))
            } else {
                fragment(if (match.value.startsWith('*')) match.value.removePrefix("*").removeSuffix("*") else match.value, kind)
            }
            cursor = match.range.last + 1
        }
        outside(cursor, raw.length)
        flushFragments()
        if (result.isEmpty()) result.add(Piece(raw, outsideKind))
        return result.mapIndexed { index, part -> ChatDisplayPart(item, index, part.text, part.kind, part.speaker) }
    }
}

/** UI 层串行展示队列：历史与后台/同步消息立即显示，仅前台实时新回复柔和逐段释放。 */
internal class ChatRevealQueue(
    private val pacingBaseMs: Long = 650L,
    private val pacingPerCharMs: Long = 22L,
    private val pacingMinMs: Long = 850L,
    private val pacingMaxMs: Long = 2200L
) {
    private var initialized = false
    private var historyBoundary = 0L
    private var parts: List<ChatDisplayPart> = emptyList()
    private val shown = mutableMapOf<Long, Int>()
    private val animationTickets = mutableSetOf<String>()
    private var nextAt = 0L

    fun update(
        items: List<ChatMessageItem>,
        historyReady: Boolean,
        immediateIds: Set<Long> = emptySet(),
        flushImmediate: Boolean = false
    ) {
        parts = items.flatMap(ChatParagraphs::split)
        if (!initialized) {
            parts.groupBy { it.source.id }.forEach { (id, segments) -> shown[id] = segments.size }
            if (historyReady) {
                initialized = true
                historyBoundary = items.maxOfOrNull { it.id.coerceAtLeast(0) } ?: 0L
            }
            return
        }
        parts.groupBy { it.source.id }.forEach { (id, segments) ->
            if (flushImmediate || id <= historyBoundary || id in immediateIds || segments.first().source.dto.isUser) {
                shown[id] = segments.size
            } else {
                shown.putIfAbsent(id, 0)
            }
        }
        if (flushImmediate) {
            nextAt = 0L
        }
        animationTickets.retainAll(parts.map { it.key }.toSet())
    }

    fun flushAll() {
        parts.groupBy { it.source.id }.forEach { (id, segments) ->
            shown[id] = segments.size
        }
        animationTickets.clear()
        nextAt = 0L
    }

    fun dropPendingAnimations() {
        animationTickets.clear()
    }

    fun visible(): List<ChatDisplayPart> = parts.filter { it.index < (shown[it.source.id] ?: 0) }
    fun hasPending(): Boolean = parts.any { it.index >= (shown[it.source.id] ?: 0) }
    fun waitMillis(now: Long): Long = (nextAt - now).coerceAtLeast(0)

    fun revealNext(now: Long, grantAnimation: Boolean = true): Boolean {
        if (now < nextAt) return false
        val next = parts.firstOrNull { it.index >= (shown[it.source.id] ?: 0) } ?: return false
        shown[next.source.id] = next.index + 1
        if (grantAnimation) {
            animationTickets.add(next.key)
        }
        nextAt = now + (pacingBaseMs + next.text.codePointCount(0, next.text.length) * pacingPerCharMs)
            .coerceIn(pacingMinMs, pacingMaxMs)
        return true
    }

    fun claimAnimation(key: String): Boolean = animationTickets.remove(key)
}
