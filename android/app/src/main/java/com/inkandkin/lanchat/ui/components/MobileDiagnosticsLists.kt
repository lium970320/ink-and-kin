package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject

private fun JsonObject?.todayAverageDuration(): String? =
    if (diagNumber("calls") == 0L) "暂无调用" else diagnosticDuration(diagNumber("averageDurationMs"))

@Composable
internal fun DiagnosticCallsCard(
    data: MobileDiagnosticsData,
    onUsage: () -> Unit,
    onPageChanged: () -> Unit = {}
) {
    val calls = data.calls
    var requestedPage by rememberSaveable { mutableIntStateOf(0) }
    val page = mobileDiagnosticsPage(calls?.size ?: 0, requestedPage)
    DiagnosticExpandable(title = "最近调用链路", initiallyOpen = true) {
        DiagnosticTodayStrip(data.today)
        val listLabel = when {
            calls == null || calls.isEmpty() -> "近期记录"
            page.count > 1 -> "记录 ${page.start + 1}–${page.end} / ${calls.size}"
            else -> "近期 ${calls.size} 条"
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(listLabel, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onUsage, modifier = Modifier.heightIn(min = 48.dp)) { Text("分项统计") }
        }
        when {
            calls == null -> DiagnosticNote("服务端未提供近期模型调用记录。")
            calls.isEmpty() -> DiagnosticNote("暂无近期模型调用。完成一次模型请求后可刷新查看。")
            else -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ) {
                    Column {
                        calls.subList(page.start, page.end).forEachIndexed { index, call ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            key(call.diagNumber("id"), call.diagText("startedAt"), page.start + index) {
                                DiagnosticCallItem(call)
                            }
                        }
                    }
                }
                DiagnosticPageControls(page) {
                    requestedPage = it
                    onPageChanged()
                }
            }
        }
    }
}

@Composable
private fun DiagnosticTodayStrip(today: JsonObject?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            val columns = when {
                maxWidth >= 228.dp && LocalDensity.current.fontScale <= 1.25f -> 3
                maxWidth >= 192.dp && LocalDensity.current.fontScale <= 1.6f -> 2
                else -> 1
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DiagnosticHeading("今日用量")
                if (today == null) {
                    DiagnosticNote("服务端未提供今日汇总。")
                } else {
                    val metrics = listOf(
                        "调用次数" to today.diagCount("calls", " 次"),
                        "平均耗时" to today.todayAverageDuration(),
                        "失败次数" to today.diagCount("failedCalls", " 次"),
                        "总词元" to today.diagCount("totalTokens"),
                        "输入词元" to today.diagCount("inputTokens"),
                        "输出词元" to today.diagCount("outputTokens")
                    )
                    val hasFailures = (today.diagNumber("failedCalls") ?: 0L) > 0L
                    metrics.chunked(columns).forEachIndexed { rowIndex, row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEachIndexed { index, (label, value) ->
                                val alert = rowIndex * columns + index == 2 && hasFailures
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    DiagnosticNote(label)
                                    Text(
                                        value ?: DiagnosticMissing,
                                        color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }
                }
                DiagnosticNote("服务端按 UTC 日期汇总 · 记录时间为北京时间 · 词元可能含估算")
            }
        }
    }
}

@Composable
private fun DiagnosticCallItem(call: JsonObject) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val success = call.diagBoolean("success")
    val status = diagnosticFlag(success, "成功", "失败") ?: "未知状态"
    val purpose = call.diagLabel("purpose", DiagnosticLabel.Purpose) ?: "用途未提供"
    val duration = diagnosticDuration(call.diagNumber("durationMs"))
    val total = call.diagCount("totalTokens", " 词元")
    val provider = call.diagText("provider")?.let { if (it == "unknown") "未知服务商" else it }
    val model = call.diagText("model")
    val time = diagnosticTime(call.diagText("startedAt"))
    val route = call.diagText("route")
    val error = diagnosticCallError(call.diagText("error"))
    val service = listOfNotNull(provider, model).joinToString(" · ").ifBlank { "服务商与模型未提供" }
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (expanded) "收起调用详情" else "展开调用详情") {
                    expanded = !expanded
                }
                .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(service, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall)
                DiagnosticStatus(status, success?.not())
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(purpose, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val whenText = time ?: "时间未提供"
                val durationText = duration ?: "耗时未提供"
                val tokensText = total ?: "词元未提供"
                if (maxWidth >= 228.dp && LocalDensity.current.fontScale <= 1.25f) {
                    val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                    val color = MaterialTheme.colorScheme.onSurfaceVariant
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(whenText, modifier = Modifier.weight(1.2f), color = color, style = style)
                        Text(durationText, modifier = Modifier.weight(0.8f), color = color, style = style,
                            textAlign = TextAlign.End)
                        Text(tokensText, modifier = Modifier.weight(1f), color = color, style = style, textAlign = TextAlign.End)
                    }
                } else DiagnosticNote("$whenText · $durationText · $tokensText")
            }
            if (success == false && error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (expanded) {
            Column(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DiagnosticField("用途", purpose)
                DiagnosticField("发起时间（北京时间）", time)
                DiagnosticField("服务商", provider)
                DiagnosticField("模型", model)
                call.diagText("requestedProvider")?.takeIf { it != provider }?.let { DiagnosticField("原请求服务商", it) }
                DiagnosticField("耗时", duration)
                DiagnosticField("总词元", total)
                DiagnosticField("输入词元", call.diagCount("inputTokens"))
                DiagnosticField("输出词元", call.diagCount("outputTokens"))
                if (route != null) {
                    diagnosticRoute(route)?.let { DiagnosticField("路由用途", it) }
                    DiagnosticField("路由标识", route)
                }
                if (error != null || success == false) DiagnosticField("错误详情", error)
            }
        }
    }
}

@Composable
internal fun DiagnosticUsageCard(data: MobileDiagnosticsData, initiallyOpen: Boolean = false) {
    val usage = data.usage
    val today = data.today
    DiagnosticExpandable("服务商与模型用途分布", initiallyOpen = initiallyOpen) {
        if (usage == null) {
            DiagnosticNote("服务端未提供模型用量统计。")
            return@DiagnosticExpandable
        }
        DiagnosticNote("用量为当前服务的记录，按 UTC 日期统计。词元可能包含估算。")
        if (today == null) {
            DiagnosticNote("服务端未提供今日汇总。")
        } else {
            DiagnosticField("今日调用", today.diagCount("calls", " 次"))
            DiagnosticField("成功 / 失败", diagnosticPair(today.diagCount("successfulCalls", " 次"), today.diagCount("failedCalls", " 次")))
            DiagnosticField("总词元", today.diagCount("totalTokens"))
            DiagnosticField("输入 / 输出", diagnosticPair(today.diagCount("inputTokens"), today.diagCount("outputTokens")))
            DiagnosticField("平均耗时", today.todayAverageDuration())
        }
        val todayTokens = today.diagNumber("totalTokens")
        DiagnosticDistribution("按服务商统计", usage.diagObjects("byProvider"), "provider", todayTokens)
        DiagnosticDistribution("按模型用途统计", usage.diagObjects("byPurpose"), "purpose", todayTokens)
    }
}

@Composable
private fun DiagnosticDistribution(
    title: String,
    rows: List<JsonObject>?,
    dimension: String,
    todayTokens: Long?
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    DiagnosticHeading(title)
    if (rows.isNullOrEmpty()) {
        DiagnosticNote(if (rows == null) "统计未提供。" else "暂无记录。")
        return
    }
    var requestedPage by rememberSaveable { mutableIntStateOf(0) }
    val page = mobileDiagnosticsPage(rows.size, requestedPage)
    rows.subList(page.start, page.end).forEach { row ->
        val titleText = if (dimension == "purpose") row.diagLabel(dimension, DiagnosticLabel.Purpose)
            else row.diagText(dimension)?.let { if (it == "unknown") "未知服务商" else it }
        val share = diagnosticShare(row.diagNumber("totalTokens"), todayTokens)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titleText ?: DiagnosticMissing, style = MaterialTheme.typography.bodyMedium)
            DiagnosticNote(
                listOf(
                    row.diagCount("calls", " 次") ?: "次数未提供",
                    row.diagCount("totalTokens", " 词元") ?: "词元未提供",
                    share?.let { "${(it * 100).roundToInt()}%" } ?: "占比未提供"
                ).joinToString(" · ")
            )
            if (share != null) LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth())
        }
    }
    DiagnosticPageControls(page) { requestedPage = it }
}

@Composable
internal fun DiagnosticSlotsCard(data: MobileDiagnosticsData) {
    val randomized = data.proactiveRuntime.diagObject("randomizedSchedule")
    val lastSent = data.proactiveRuntime.diagObject("lastSent")
    val slots = diagnosticSlots(randomized, lastSent)
    var requestedPage by rememberSaveable { mutableIntStateOf(0) }
    val page = mobileDiagnosticsPage(slots?.size ?: 0, requestedPage)
    DiagnosticExpandable("主动消息随机计划", initiallyOpen = true,
        summary = randomized.diagCount("windowMinutes", " 分钟")?.let { "偏移窗口 ±$it" }) {
        if (slots.isNullOrEmpty()) {
            DiagnosticNote(
                if (slots == null) "暂无随机计划。主动消息未开启、未设置时间，或计划尚未生成。"
                else "当前随机计划没有定时槽位。"
            )
        } else {
            DiagnosticNote("以下日期与时间均为北京时间。")
            slots.subList(page.start, page.end).forEach { slot ->
                key(slot.baseDate, slot.baseTime) {
                    DiagnosticExpandable("${slot.baseDate} · ${slot.baseTime}", summary = when (slot.sent) {
                        true -> "已发送"
                        false -> "待触发或已错过窗口"
                        null -> "暂无发送状态"
                    }) {
                        DiagnosticField("实际触发", diagnosticPair(slot.actualDate, slot.actualTime, " "))
                        DiagnosticField("偏移", slot.shift)
                    }
                }
            }
            DiagnosticPageControls(page) { requestedPage = it }
        }
    }
    val sentEntries = lastSent?.keys?.sorted()?.mapNotNull { time -> lastSent.diagText(time)?.let { time to it } }
    DiagnosticExpandable("已发送槽位", summary = sentEntries?.takeUnless { it.isEmpty() }?.let { "${it.size} 个槽位有发送记录" }) {
        if (sentEntries.isNullOrEmpty()) DiagnosticNote("暂无已发送的固定槽位记录。")
        else sentEntries.forEach { (time, date) -> DiagnosticField(time, date) }
    }
}

@Composable
internal fun DiagnosticRecentMemoriesCard(data: MobileDiagnosticsData) {
    val memories = data.recentMemories
    DiagnosticExpandable("近期召回记录", initiallyOpen = true, summary = memories?.let { "${it.size} 条" }) {
        when {
            memories == null -> DiagnosticNote("服务端未提供近期记忆召回记录。")
            memories.isEmpty() -> DiagnosticNote("最近没有长期记忆被召回。")
            else -> memories.forEachIndexed { index, memory ->
                key(memory.diagNumber("id"), index) {
                    DiagnosticExpandable(
                        title = memory.diagText("title") ?: "无标题记忆",
                        summary = diagnosticPair(
                            memory.diagCount("importance")?.let { "重要度 $it" },
                            memory.diagCount("confidence")?.let { "可信度 $it" },
                            " · "
                        )
                    ) {
                        DiagnosticField("重要度", memory.diagCount("importance"))
                        DiagnosticField("可信度", memory.diagCount("confidence"))
                        DiagnosticField("最近读取（北京时间）", diagnosticTime(memory.diagText("lastAccessedAt")))
                        DiagnosticField("记忆描述", memory.diagText("description"))
                    }
                }
            }
        }
    }
}
