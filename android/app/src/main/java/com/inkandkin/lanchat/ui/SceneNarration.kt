package com.inkandkin.lanchat.ui

/** 展示旧场景消息时沿用 shared/scene-narration.ts 的归并规则，原始消息仍用于复制和引用。 */
internal object SceneNarration {
    private const val MIN_FRAGMENTS = 3
    private const val MAX_FRAGMENT_LENGTH = 24
    private const val VERY_SHORT_SENTENCE_LENGTH = 12
    private const val TARGET_PARAGRAPH_LENGTH = 84
    private const val MAX_PARAGRAPH_LENGTH = 150
    private val tokens = Regex("""\[\[SCENE_PROMPT\]\][\s\S]*$|\[\[[^\]]*\]\]|“[^”]*”|‘[^’]*’|「[^」]*」|『[^』]*』|＂[^＂]*＂|"[^"\r\n]*"|【|】""")
    private val han = Regex("\\p{IsHan}")
    private val formatting = Regex("""[【】\[\]\r\n：:“”‘’「」『』＂"]""")
    private val label = Regex("^(?:旁白|动作|台词|对白|场景|系统|导演|地点|时间|开始|开场|结束|切换)$|^(?:系统(?:提示|通知)|导演(?:指令|提示))")
    private val transition = Regex("""^(?:镜头一转|画面一转|切到|转场|场景切换|与此同时|另一边|另一头|另一处|次日|翌日|第二天|当天晚些时候|当天晚上|那天晚上|翌晨|隔天|后来|片刻之后|过了(?:一|几)[会阵]|[一二三四五六七八九十百几数两半\d]+(?:分钟|刻钟|小时|天|周|个月|年)(?:后|过去))""")
    private val multipleSentences = Regex("""[。！？!?…．.][ \t]*[\p{L}\p{N}]""")
    private const val SENTENCE_END = "。！？!?…．."
    private const val PUNCTUATION_BOUNDARY = "，,、；;。！？!?…．.：:—"
    private const val INCOMPLETE_FRAGMENT_END = "着的地得把被将朝向于从在用给和与及或"
    private const val CONTINUATION_START = "的地得了着过们"

    private data class Fragment(val start: Int, val end: Int, val text: String)

    private fun isShortNarration(text: String) =
        text.length <= MAX_FRAGMENT_LENGTH && han.containsMatchIn(text) &&
            !formatting.containsMatchIn(text) && !label.containsMatchIn(text) &&
            !transition.containsMatchIn(text) && !multipleSentences.containsMatchIn(text)

    private fun joinFragments(fragments: List<Fragment>): String {
        val paragraphs = mutableListOf<String>()
        val paragraph = StringBuilder()
        var previous = ""
        fun finishParagraph() {
            val ending = if (paragraph.last() in PUNCTUATION_BOUNDARY) "" else "。"
            paragraphs.add("【$paragraph$ending】")
            paragraph.clear()
        }
        for (fragment in fragments) {
            val text = fragment.text
            if (paragraph.length >= TARGET_PARAGRAPH_LENGTH &&
                (paragraph.last() in SENTENCE_END || paragraph.length + text.length + 1 > MAX_PARAGRAPH_LENGTH)
            ) {
                finishParagraph()
            }
            if (paragraph.isNotEmpty() && previous.last() !in PUNCTUATION_BOUNDARY &&
                text.first() !in PUNCTUATION_BOUNDARY && previous.length > 3 &&
                previous.last() !in INCOMPLETE_FRAGMENT_END && text.first() !in CONTINUATION_START
            ) {
                paragraph.append('，')
            }
            paragraph.append(text)
            previous = text
        }
        finishParagraph()
        return paragraphs.joinToString("\n\n")
    }

    fun mergeFragments(text: String): String {
        val result = StringBuilder()
        val run = mutableListOf<Fragment>()
        var writtenThrough = 0
        fun finishRun() {
            if (run.size >= MIN_FRAGMENTS &&
                (run.any { it.text.last() !in SENTENCE_END } || run.all { it.text.length <= VERY_SHORT_SENTENCE_LENGTH })
            ) {
                result.append(text, writtenThrough, run.first().start).append(joinFragments(run))
                writtenThrough = run.last().end
            }
            run.clear()
        }
        var depth = 0
        var start = 0
        for (token in tokens.findAll(text)) {
            when (token.value) {
                "【" -> {
                    if (depth == 0) start = token.range.first
                    depth++
                }
                "】" -> {
                    if (depth == 0) continue
                    depth--
                    if (depth != 0) continue
                    val end = token.range.last + 1
                    val inner = text.substring(start + 1, token.range.first).trim()
                    val previous = run.lastOrNull()
                    if (previous != null && text.substring(previous.end, start).isNotBlank()) finishRun()
                    if (isShortNarration(inner)) run.add(Fragment(start, end, inner))
                    else finishRun()
                }
            }
        }
        finishRun()
        return if (result.isEmpty()) text else result.append(text, writtenThrough, text.length).toString()
    }
}
