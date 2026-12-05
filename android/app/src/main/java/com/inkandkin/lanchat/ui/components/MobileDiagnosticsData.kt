package com.inkandkin.lanchat.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

internal const val DiagnosticMissing = "未提供"
internal const val DiagnosticPageSize = 8

internal fun JsonObject?.diagObject(key: String): JsonObject? = this?.get(key) as? JsonObject
internal fun JsonObject?.diagObjects(key: String): List<JsonObject>? =
    (this?.get(key) as? JsonArray)?.filterIsInstance<JsonObject>()

private fun JsonPrimitive.diagString(): String? = content.takeIf { isString && it.isNotBlank() }
internal fun JsonObject?.diagText(key: String): String? = (this?.get(key) as? JsonPrimitive)?.diagString()
internal fun JsonObject?.diagTexts(key: String): List<String>? =
    (this?.get(key) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.diagString() }

internal fun JsonObject?.diagNumber(key: String): Long? =
    (this?.get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull

internal fun JsonObject?.diagDecimal(key: String): Double? =
    (this?.get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull?.takeIf(Double::isFinite)

internal fun JsonObject?.diagBoolean(key: String): Boolean? =
    (this?.get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull

internal fun diagnosticNumber(value: Long?, suffix: String = ""): String? =
    value?.let { NumberFormat.getIntegerInstance(Locale.SIMPLIFIED_CHINESE).format(it) + suffix }

internal fun JsonObject?.diagCount(key: String, suffix: String = ""): String? =
    diagnosticNumber(diagNumber(key), suffix)

private val diagnosticDateFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss", Locale.SIMPLIFIED_CHINESE)
    .withZone(ZoneId.of("Asia/Shanghai"))

internal fun diagnosticTime(value: String?): String? = value?.let {
    try {
        diagnosticDateFormat.format(Instant.parse(it))
    } catch (_: DateTimeParseException) {
        null
    }
}

internal fun diagnosticDuration(value: Long?): String? = when {
    value == null || value < 0 -> null
    value < 1000 -> "$value 毫秒"
    else -> String.format(Locale.SIMPLIFIED_CHINESE, "%.1f 秒", value / 1000.0)
}

internal fun diagnosticPercent(value: Double?): String? =
    value?.takeIf { it in 0.0..1.0 }?.let { "${(it * 100).roundToInt()}%" }

internal fun diagnosticShare(part: Long?, total: Long?): Float? =
    if (part != null && part >= 0 && total != null && total > 0 && part <= total) part.toFloat() / total else null

internal fun diagnosticFlag(value: Boolean?, yes: String = "启用", no: String = "关闭"): String? =
    when (value) {
        true -> yes
        false -> no
        null -> null
    }

internal fun diagnosticPair(first: String?, second: String?, separator: String = " / "): String? =
    if (first == null && second == null) null
    else "${first ?: DiagnosticMissing}$separator${second ?: DiagnosticMissing}"

internal data class MobileDiagnosticsPage(val start: Int, val end: Int, val index: Int, val count: Int)

internal fun mobileDiagnosticsPage(size: Int, requestedIndex: Int): MobileDiagnosticsPage {
    if (size <= 0) return MobileDiagnosticsPage(0, 0, 0, 0)
    val pageCount = (size - 1) / DiagnosticPageSize + 1
    val index = requestedIndex.coerceIn(0, pageCount - 1)
    val start = index * DiagnosticPageSize
    return MobileDiagnosticsPage(start, start + minOf(DiagnosticPageSize, size - start), index, pageCount)
}

internal enum class DiagnosticLabel(val labels: Map<String, String>) {
    Life(mapOf(
        "scene_awake" to "场景中清醒", "drowsy_awake" to "半睡半醒", "sleeping" to "睡眠",
        "morning_waking" to "晨起", "commuting_to_work" to "去所里路上",
        "working_morning" to "上午工作", "lunch_break" to "午饭休息", "midday_rest" to "午间休息",
        "working_afternoon" to "下午工作", "commuting_home" to "下班路上",
        "dinner_at_home" to "晚饭在家", "evening_home" to "晚间在家", "night_reading" to "夜间阅读",
        "pre_sleep" to "准备睡觉", "weekend_morning" to "周末早晨", "weekend_home" to "周末在家",
        "weekend_errands" to "周末外出", "sunday_work_prep" to "周日准备工作"
    )),
    Availability(mapOf(
        "silent_unless_urgent" to "普通消息静默，只回应叫醒或急事", "brief" to "只适合短回复",
        "normal" to "正常回复", "open" to "适合展开聊天或语音"
    )),
    Intent(mapOf(
        "daily_chat" to "日常聊天", "affection_expression" to "爱意表达", "emotional_support" to "情绪支持",
        "source_recall" to "原著回忆", "correction" to "纠错", "media" to "媒体回应", "voice" to "语音回应",
        "teasing" to "玩笑调侃", "technical" to "技术问题", "unknown" to "未识别"
    )),
    Platform(mapOf("web" to "网页", "mobile" to "手机直连", "qq" to "QQ", "wechat" to "微信")),
    Mode(mapOf("reply" to "被动回复", "proactive" to "主动消息")),
    Trigger(mapOf(
        "scheduled" to "定时触发", "ambient" to "环境触发", "incoming_message" to "收到消息触发",
        "user_message" to "用户消息", "manual" to "手动触发", "webhook" to "外部回调"
    )),
    Output(mapOf(
        "text" to "文字", "voice" to "语音", "sticker" to "表情包", "mixed" to "混合输出", "auto" to "自动判断",
        "voice_candidate" to "候选语音", "media_reply" to "媒体回复", "silent" to "静默"
    )),
    Memory(mapOf(
        "none" to "不召回", "light" to "轻量召回", "normal" to "常规召回", "deep" to "深度召回",
        "source" to "原著优先", "recent_context" to "近期上下文", "source_library" to "原著资料库",
        "relationship_ledger" to "关系记录", "schedule_state" to "日程状态"
    )),
    ReplyLength(mapOf("short" to "短回复", "medium" to "中等回复", "long" to "长回复", "brief" to "简短回复", "silent" to "静默")),
    Voice(mapOf(
        "never" to "永不发语音", "requested" to "仅明确要求", "smart" to "智能判定",
        "sometimes" to "低频自然发送", "always" to "总是语音"
    )),
    Tts(mapOf("windows-sapi" to "Windows SAPI", "edge" to "Edge TTS", "voxcpm" to "VoxCPM", "minimax" to "MiniMax", "none" to "无降级")),
    Purpose(mapOf(
        "chat" to "聊天", "media_reply" to "媒体回复", "source_recall" to "原著召回", "source" to "原著召回",
        "roleplay" to "角色群聊", "reflection" to "隐藏反思", "proactive" to "主动消息", "voice_policy" to "语音判定",
        "tts_enrichment" to "语音润色", "persona_analysis" to "人物分析", "skill_pipeline" to "技能流水线",
        "graduation" to "毕业判断", "memory_extract" to "记忆提取", "diary" to "日记生成", "utility" to "辅助工具",
        "scene_image_prompt" to "配图提示词", "scene_image_synopsis" to "配图梗概", "scene_memory_summary" to "场景记忆摘要",
        "unknown" to "未知用途"
    )),
    Risk(mapOf(
        "source_hallucination" to "原著事实编造", "context_fragmentation" to "上下文碎片化",
        "sleep_state_conflict" to "睡眠状态冲突", "repetition" to "内容重复", "over_reply" to "回复过长",
        "persona_drift" to "人物设定偏移", "memory_contamination" to "记忆污染",
        "relationship_boundary" to "关系边界", "emotion_mismatch" to "情绪不匹配", "none" to "未识别到风险"
    )),
    Day(mapOf("weekday" to "工作日", "saturday" to "星期六", "sunday" to "星期日")),
    Period(mapOf("day" to "白天", "evening" to "晚间", "lateNight" to "深夜")),
    Media(mapOf("image" to "图片", "emoticon" to "表情包", "voice" to "语音")),
    PhotoGate(mapOf(
        "allow" to "允许自然拍照", "off(asleep)" to "关闭（睡眠静默）",
        "off(cooldown)" to "关闭（冷却中）", "off(recall)" to "关闭（原著考据轮）"
    )),
    PhotoRequest(mapOf("environment" to "拍环境或家", "selfie" to "自拍")),
    Delivery(mapOf("no_binding" to "没有可用的绑定", "qq_offline" to "QQ 离线", "qq_send_failed" to "QQ 发送失败")),
    LifeReason(mapOf("wake_message" to "被消息叫醒", "urgent_message" to "收到急事消息", "continued_chat" to "继续聊天")),
    Architecture(mapOf(
        "textRuntime" to "文字对话", "mediaRuntime" to "媒体对话", "turnPlanner" to "回合规划",
        "reflection" to "隐藏反思", "memoryRecall" to "长期记忆召回", "sourceRecall" to "原著召回", "lifeSchedule" to "生活行程"
    ));

    fun find(value: String?): String? = value?.let { labels[it] }

    fun display(value: String?): String? = value?.let { labels[it] ?: "未识别" }
}

internal fun JsonObject?.diagLabel(key: String, label: DiagnosticLabel): String? = label.display(diagText(key))

internal fun diagnosticActivity(value: String?): String? = value?.let {
    val life = DiagnosticLabel.Life.find(it.substringBefore('/'))
    if (life != null) {
        val description = it.substringAfter('/', "").takeIf { part -> part.isNotBlank() && part != life }
        listOfNotNull(life, description).joinToString(" · ")
    } else it.substringAfter('/', "").takeIf(String::isNotBlank) ?: it.takeIf { text -> text.any { c -> c.code > 127 } }
}

internal fun diagnosticRoute(value: String?): String? = value?.let {
    val parts = it.split('.')
    when (parts.firstOrNull()) {
        "social" -> listOfNotNull(
            DiagnosticLabel.Platform.find(parts.getOrNull(1)),
            when (parts.getOrNull(2)) {
                "text_reply" -> "文字回复"
                "media_reply" -> "媒体回复"
                "source_grounding" -> "原著证据"
                "reflection" -> "隐藏反思"
                else -> "对话链路"
            }
        ).joinToString(" · ")
        "roleplay" -> "角色频道"
        "proactive" -> listOfNotNull(DiagnosticLabel.Platform.find(parts.getOrNull(1)), "主动消息").joinToString(" · ")
        "voice" -> "语音判定"
        "tts" -> "语音合成"
        "memory" -> "记忆维护"
        "scene" -> "剧场"
        "diary" -> "日记"
        "persona" -> "人物分析"
        "qq" -> "QQ"
        else -> null
    }
}

internal class MobileDiagnosticsData(private val root: JsonObject) {
    val name = root.diagText("name")
    val turn = root.diagObject("runtimeDiagnostics")
    val plan = turn.diagObject("turnPlan")
    val reflection = turn.diagObject("reflection")
    val schedule = root.diagObject("scheduleState")
    val temporaryLife = root.diagObject("runtimeLifeState")
    val strategy = root.diagObject("outputStrategy")
    val usage = root.diagObject("llmUsage")
    val today = usage.diagObject("today")
    val calls = usage.diagObjects("recent")
    val lastTurn = diagnosticTime(turn.diagText("lastTurnAt"))
    val memoryStats = root.diagObject("memoryStats")
    val recentMemories = root.diagObjects("recentlyAccessedMemories")
    val sourceChunks = root.diagObject("sourceLibrary").let { it.diagCount("chunkCount") ?: it.diagCount("chunks") }
    val architecture = root.diagObject("architecture")
    val proactiveRuntime = root.diagObject("personaRuntime").diagObject("proactiveMessages")
    val storageMode = root.diagTexts("personaDataKeys")?.let {
        if ("personaRuntime" in it) "统一运行态" else "兼容旧版运行态"
    }
    val currentState = DiagnosticLabel.Life.display(
        when {
            plan.diagBoolean("immersiveMode") == true -> "scene_awake"
            temporaryLife.diagText("status") == "drowsy_awake" -> "drowsy_awake"
            else -> schedule.diagText("stateId")
        }
    )
    val currentIntent = DiagnosticLabel.Intent.display(plan.diagText("intent") ?: reflection.diagText("intent"))
    val scheduleWindow = diagnosticPair(schedule.diagText("start"), schedule.diagText("end"), " 至 ")
}
