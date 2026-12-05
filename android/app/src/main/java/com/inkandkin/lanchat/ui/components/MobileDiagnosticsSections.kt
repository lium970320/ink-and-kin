package com.inkandkin.lanchat.ui.components

import java.net.URI
import java.net.URISyntaxException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal data class MobileDiagnosticsGroup(
    val title: String,
    val fields: List<Pair<String, String?>> = emptyList(),
    val note: String? = null
)

private fun group(title: String, vararg fields: Pair<String, String?>) = MobileDiagnosticsGroup(title, fields.toList())

private fun labeledList(values: List<String>?, labels: DiagnosticLabel): String? =
    values?.mapNotNull(labels::display)?.joinToString("、")?.ifBlank { "无" }

private fun textList(values: List<String>?): String? = values?.joinToString("、")?.ifBlank { "无" }

private fun JsonObject?.flag(key: String, yes: String = "启用", no: String = "关闭"): String? =
    diagnosticFlag(diagBoolean(key), yes, no)

// Keep the useful endpoint and path; URL credentials, queries and fragments do not belong in diagnostics.
internal fun diagnosticAddress(raw: String?): String? {
    val value = raw?.trim()?.takeIf(String::isNotBlank) ?: return null
    val uri = try { URI(value) } catch (_: URISyntaxException) { return "地址格式无法识别" }
    if (uri.scheme == null && uri.rawAuthority == null && uri.rawPath?.startsWith('/') == true) return uri.rawPath
    if (uri.scheme?.lowercase() !in listOf("http", "https") || uri.host == null) return "地址格式无法识别"
    val host = uri.host
    val port = if (uri.port >= 0) ":${uri.port}" else ""
    return "${uri.scheme}://$host$port${uri.rawPath.orEmpty()}"
}

private val diagnosticErrorUrl = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
private val diagnosticErrorCredential = Regex(
    """(?i)\b(api[-_ ]?key|access[-_ ]?token|authorization|secret)\s*[:=]\s*["']?(?:Bearer\s+)?[^\s"',;}]+"""
)

internal fun diagnosticCallError(value: String?): String? = value?.let {
    diagnosticErrorCredential.replace(diagnosticErrorUrl.replace(it) { match ->
        diagnosticAddress(match.value) ?: "地址已隐藏"
    }) { match -> "${match.groupValues[1]}：已隐藏" }
}

internal fun MobileDiagnosticsData.eventGroup(includePreview: Boolean = false): MobileDiagnosticsGroup? {
    val event = turn ?: return null
    val photo = event.diagObject("photo")
    val delivery = event.diagObject("delivery")
    return group(
        "最近运行事件",
        "最近回合" to lastTurn,
        "平台" to event.diagLabel("platform", DiagnosticLabel.Platform),
        "消息通道" to event.diagLabel("channel", DiagnosticLabel.Platform),
        "运行模式" to event.diagLabel("mode", DiagnosticLabel.Mode),
        "触发来源" to event.diagLabel("trigger", DiagnosticLabel.Trigger),
        "输出倾向" to plan.diagLabel("outputMode", DiagnosticLabel.Output)
    ).let { block ->
        if (!includePreview) block else block.copy(fields = block.fields + listOf(
            "拍照门控" to photo.diagLabel("gate", DiagnosticLabel.PhotoGate),
            "投递状态" to delivery.flag("sent", "系统报告投递成功", "投递失败"),
            "用户输入" to event.diagText("inputPreview"),
            "分身回复" to event.diagText("replyPreview")
        ).filter { it.second != null })
    }
}

internal fun MobileDiagnosticsData.plannerGroups(): List<MobileDiagnosticsGroup> = buildList {
    eventGroup()?.let(::add)
    val latest = turn
    if (latest == null) {
        add(MobileDiagnosticsGroup("规划与反思", note = "暂无最近回合诊断，完成一次对话后可刷新查看。"))
        return@buildList
    }
    if (plan != null) add(group(
        "回合规划",
        "本轮意图" to plan.diagLabel("intent", DiagnosticLabel.Intent),
        "回复长度" to plan.diagLabel("replyLength", DiagnosticLabel.ReplyLength),
        "当前活动" to diagnosticActivity(plan.diagText("currentActivity")),
        "记忆模式" to plan.diagLabel("memoryMode", DiagnosticLabel.Memory),
        "可回复性" to plan.diagLabel("availability", DiagnosticLabel.Availability),
        "场景沉浸" to plan.flag("immersiveMode"),
        "对话风险" to labeledList(plan.diagTexts("risks"), DiagnosticLabel.Risk)
    ))
    if (reflection != null) {
        val reply = reflection.diagText("replyStrategy")
        add(group(
            "隐藏反思",
            "内在反应" to reflection.diagText("innerReaction"),
            "反思意图" to reflection.diagLabel("intent", DiagnosticLabel.Intent),
            "记忆检索" to reflection.flag("shouldRecallMemory", "需要", "跳过"),
            "记忆沉淀" to reflection.flag("shouldRecordMemory", "写入", "跳过"),
            "回复策略" to (DiagnosticLabel.ReplyLength.find(reply) ?: reply),
            "记忆检索词" to textList(reflection.diagTexts("memoryQueries"))
        ))
    } else add(MobileDiagnosticsGroup("隐藏反思", note = "这轮没有反思记录。"))
    add(group(
        "本轮处理与预览",
        "记忆召回" to latest.flag("memoryRecallUsed", "已使用", "未使用"),
        "原著召回" to latest.flag("sourceRecallUsed", "已使用", "未使用"),
        "视觉识别" to latest.flag("visionUsed", "已使用", "未使用"),
        "用户输入" to latest.diagText("inputPreview"),
        "分身回复" to latest.diagText("replyPreview")
    ))
    if (latest.diagText("mediaKind") != null || latest.diagText("mediaUrl") != null) add(group(
        "媒体输入",
        "媒体类型" to latest.diagLabel("mediaKind", DiagnosticLabel.Media),
        "媒体地址" to diagnosticAddress(latest.diagText("mediaUrl"))
    ))
    val delivery = latest.diagObject("delivery")
    val slot = latest.diagObject("scheduledSlot")
    add(group(
        "投递与触发",
        "投递结果" to if (delivery != null) delivery.flag("sent", "系统报告投递成功", "投递失败")
            else "非主动投递或暂无记录",
        "投递原因" to delivery.diagText("reason")?.let {
            DiagnosticLabel.Delivery.find(it) ?: "未识别的投递原因"
        },
        "投递平台" to delivery.diagLabel("platform", DiagnosticLabel.Platform),
        "投递通道" to delivery.diagLabel("channel", DiagnosticLabel.Platform),
        "定时槽位" to diagnosticPair(slot.diagText("baseTime"), slot.diagText("actualTime"), " → "),
        "触发日期" to (slot.diagText("actualDate") ?: slot.diagText("baseDate")),
        "环境事件" to latest.diagText("eventText"),
        "时段" to latest.diagLabel("period", DiagnosticLabel.Period)
    ).let { block ->
        block.copy(fields = block.fields.filterIndexed { i, field -> i == 0 || field.second != null })
    })
    latest.diagObject("voiceRequestDecision")?.let { voice ->
        add(group(
            "语音请求判定",
            "是否明确要求语音" to voice.flag("explicitVoiceRequest", "明确要求", "未明确要求"),
            "置信度" to diagnosticPercent(voice.diagDecimal("confidence")),
            "判定原因" to voice.diagText("reason")
        ))
    }
    latest.diagObject("photo")?.let { photo ->
        val mark = photo.diagObject("mark")
        val explicit = photo.diagObject("explicit")
        val markDetail = diagnosticPair(mark.flag("includeFace", "带人", "无人"), mark.flag("atHome", "在家", "在外"))
        val explicitLabel = explicit.diagLabel("kind", DiagnosticLabel.PhotoRequest)
        add(group(
            "拍照判定",
            "自然拍照门控" to photo.diagLabel("gate", DiagnosticLabel.PhotoGate),
            "模型拍照标记" to when {
                mark != null -> listOfNotNull("已输出标记", markDetail).joinToString(" · ")
                photo["mark"] == JsonNull -> "本轮没有标记"
                else -> null
            },
            "明确拍照指令" to when {
                explicitLabel != null -> "命中：$explicitLabel（可绕过门控）"
                photo["explicit"] == JsonNull -> "未命中"
                else -> null
            },
            "画面说明" to mark.diagText("scene")
        ))
    }
}

internal fun MobileDiagnosticsData.scheduleGroups(): List<MobileDiagnosticsGroup> = buildList {
    add(group(
        "生活行程",
        "生活状态" to currentState,
        "作息时段（北京时间）" to scheduleWindow,
        "日期类型" to schedule.diagLabel("dayKind", DiagnosticLabel.Day),
        "可回复性" to schedule.diagLabel("availability", DiagnosticLabel.Availability),
        "行为策略" to schedule.diagText("behavior"),
        "状态说明" to schedule.diagText("description")
    ))
    temporaryLife?.let { temporary ->
        add(group(
            "临时生活状态",
            "状态" to temporary.diagLabel("status", DiagnosticLabel.Life),
            "预计结束（北京时间）" to diagnosticTime(temporary.diagText("until")),
            "进入原因" to temporary.diagLabel("reason", DiagnosticLabel.LifeReason)
        ))
    }
    add(group(
        "运行态容器",
        "存储方式" to storageMode,
        "生活临时态" to temporaryLife.diagLabel("status", DiagnosticLabel.Life),
        "回合诊断" to if (turn == null) "暂无记录" else "已记录"
    ))
}

internal data class MobileDiagnosticsSlot(
    val baseDate: String,
    val baseTime: String,
    val actualDate: String?,
    val actualTime: String?,
    val offsetMinutes: Long?,
    val sent: Boolean?
) {
    val shift: String?
        get() = when {
            offsetMinutes == null -> null
            offsetMinutes == 0L -> "准点"
            offsetMinutes > 0L -> "+$offsetMinutes 分钟"
            else -> "$offsetMinutes 分钟"
        }
}

internal fun diagnosticSlots(schedule: JsonObject?, lastSent: JsonObject?): List<MobileDiagnosticsSlot>? =
    schedule.diagObject("days")?.flatMap { (date, entry) ->
        (entry as? JsonObject)?.mapNotNull { (time, slot) ->
            val item = slot as? JsonObject ?: return@mapNotNull null
            val baseTime = item.diagText("baseTime") ?: time
            val baseDate = item.diagText("baseDate") ?: date
            val sentDate = lastSent.diagText(baseTime)
            val sent = if (lastSent == null) null else sentDate == baseDate
            MobileDiagnosticsSlot(baseDate, baseTime, item.diagText("actualDate"),
                item.diagText("actualTime"), item.diagNumber("offsetMinutes"), sent)
        }.orEmpty()
    }?.sortedWith(compareBy(MobileDiagnosticsSlot::baseDate, MobileDiagnosticsSlot::baseTime))

internal fun diagnosticsAmbientGroup(ambient: JsonObject?): MobileDiagnosticsGroup {
    if (ambient == null) return MobileDiagnosticsGroup("环境触发消息", note = "暂无环境触发消息记录。")
    fun counts(key: String): String? = ambient.diagObject(key)?.let { map ->
        map.keys.mapNotNull { period ->
            val label = DiagnosticLabel.Period.find(period) ?: return@mapNotNull null
            val count = map.diagCount(period, " 次") ?: return@mapNotNull null
            "$label $count"
        }.joinToString(" · ").ifBlank { "无" }
    }
    return group(
        "环境触发消息",
        "日期" to ambient.diagText("date"),
        "最近发送（北京时间）" to diagnosticTime(ambient.diagText("lastSentAt")),
        "已发计数" to counts("counts"),
        "今日目标" to counts("targets")
    )
}

internal fun MobileDiagnosticsData.strategyGroups(): List<MobileDiagnosticsGroup> {
    val config = strategy ?: return listOf(MobileDiagnosticsGroup("平台输出策略", note = "服务端未提供平台输出策略。"))
    val qq = config.diagObject("qq")
    val voice = config.diagObject("voice")
    val policy = voice.diagObject("policy")
    val asr = voice.diagObject("asr")
    val tts = voice.diagObject("tts")
    val stickers = config.diagObject("stickers")
    val stickerPolicy = stickers.diagObject("policy")
    val proactive = config.diagObject("proactiveMessages")
    val platform = config.diagObject("platformRuntime")
    val platformQq = platform.diagObject("qq")
    val types = stickers.diagObject("enabledByType")?.let { map ->
        map.keys.mapNotNull { type -> map.diagCount(type)?.let { "${type.uppercase()} $it" } }
            .joinToString(" · ").ifBlank { "无" }
    }
    return listOf(
        group(
            "QQ 接入",
            "接入状态" to qq.flag("enabled"),
            "OneBot 地址" to diagnosticAddress(qq.diagText("onebotBaseUrl")),
            "群聊" to qq.flag("allowGroups"),
            "自动绑定" to qq.flag("autoBindSingleReadyPersona"),
            "访问令牌" to qq.flag("accessTokenConfigured", "已配置", "未配置"),
            "回调密钥" to qq.flag("webhookSecretConfigured", "已配置", "未配置")
        ),
        group(
            "语音策略",
            "状态" to policy.flag("enabled"),
            "回复模式" to policy.diagLabel("mode", DiagnosticLabel.Voice),
            "触发概率" to diagnosticPercent(policy.diagDecimal("probability")),
            "冷却" to policy.diagCount("cooldownSeconds", " 秒"),
            "文本上限" to policy.diagCount("maxTextLength", " 字"),
            "语音识别服务" to diagnosticPair(
                asr.diagText("provider")?.let { if (it == "zhipu") "智谱" else it }, asr.diagText("model")
            )
        ),
        group(
            "表情包策略",
            "状态" to stickerPolicy.flag("enabled"),
            "触发概率" to diagnosticPercent(stickerPolicy.diagDecimal("probability")),
            "冷却" to stickerPolicy.diagCount("cooldownSeconds", " 秒"),
            "已启用 / 总数" to diagnosticPair(stickers.diagCount("enabled"), stickers.diagCount("total")),
            "可用文件类型" to types
        ),
        group(
            "主动消息配置",
            "状态" to proactive.flag("enabled"),
            "固定槽位" to proactive.diagCount("configuredSlotCount", " 个"),
            "发送时间（北京时间）" to textList(proactive.diagTexts("times")),
            "风格提示" to when (proactive.diagBoolean("stylePromptConfigured")) {
                false -> "未设置"
                else -> proactive.diagText("stylePromptPreview")
            }
        ),
        group(
            "平台输出能力",
            "网页文字入口" to platform.diagObject("web").flag("enabled"),
            "QQ 平台" to platformQq.flag("enabled"),
            "QQ 文字" to platformQq.flag("text"),
            "QQ 语音输入" to platformQq.flag("voiceInput"),
            "QQ 语音输出" to platformQq.flag("voiceOutput"),
            "QQ 表情包" to platformQq.flag("stickers"),
            "语音合成" to tts.diagLabel("provider", DiagnosticLabel.Tts),
            "语音合成降级" to tts.diagLabel("fallbackProvider", DiagnosticLabel.Tts)
        )
    )
}

internal fun MobileDiagnosticsData.memoryGroup(): MobileDiagnosticsGroup = group(
    "长期记忆召回",
    "活跃记忆" to memoryStats.diagCount("active", " 条"),
    "高重要度" to memoryStats.diagCount("highImportance", " 条"),
    "低可信度" to memoryStats.diagCount("lowConfidence", " 条"),
    "近期读取" to memoryStats.diagCount("recentlyAccessed", " 条"),
    "固定事实" to memoryStats.diagCount("pinnedFacts", " 条"),
    "原著库文本块" to sourceChunks
)

internal fun MobileDiagnosticsData.architectureGroup(): MobileDiagnosticsGroup {
    val modules = DiagnosticLabel.Architecture.labels.mapNotNull { (key, title) ->
        architecture.diagText(key)?.let { title to it }
    }
    return MobileDiagnosticsGroup("模块架构链路", modules, if (modules.isEmpty()) "服务端未提供模块信息。" else null)
}
