package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.WorkbenchDiaryEntry
import com.inkandkin.lanchat.data.WorkbenchDiaryResponse
import com.inkandkin.lanchat.data.deleteDiaryMobile
import com.inkandkin.lanchat.data.generateDiaryMobile
import com.inkandkin.lanchat.data.readWorkbenchDiary
import com.inkandkin.lanchat.data.readWorkbenchDiaryDay
import com.inkandkin.lanchat.data.workbenchTextList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchDiaryPane(personaId: Int, api: InkAndKinApiClient, onToast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val today = LocalDate.now(ZoneId.of("Asia/Shanghai"))
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = YearMonth.parse(monthKey)
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<WorkbenchDiaryResponse?>(null) }
    var entry by remember(selected) { mutableStateOf<WorkbenchDiaryEntry?>(null) }
    var dayLoading by remember(selected) { mutableStateOf(false) }
    var dayError by remember(selected) { mutableStateOf<String?>(null) }
    var dayRetry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmBulk by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<WorkbenchDiaryEntry?>(null) }

    LaunchedEffect(personaId, revision) {
        loading = true
        error = null
        workbenchResult { api.readWorkbenchDiary(personaId) }.onSuccess { data = it }
            .onFailure { error = it.message ?: "未能读取对话日记" }
        loading = false
    }
    val saved = data?.dates?.toSet() ?: data?.entries.orEmpty().map { it.date }.toSet()
    val missing = data?.missingDates.orEmpty().filter { it !in saved }.toSet()
    val datesInMonth = (saved + missing).filter { it.startsWith("$monthKey-") }.sortedDescending()
    val selectedDate = selected
    val cached = selectedDate?.let { date -> data?.entries?.firstOrNull { it.date == date } }
    LaunchedEffect(personaId, selectedDate, cached, saved, dayRetry, revision, loading) {
        dayError = null
        dayLoading = false
        entry = cached
        if (loading || selectedDate == null || cached != null || selectedDate !in saved) return@LaunchedEffect
        dayLoading = true
        workbenchResult { api.readWorkbenchDiaryDay(personaId, selectedDate) }.onSuccess {
            entry = it
            if (it == null) dayError = "该日期的日记已不存在，请刷新。"
        }.onFailure { dayError = it.message ?: "未能读取这篇日记" }
        dayLoading = false
    }

    fun generate(date: String?, bulk: Boolean = false) {
        if (busy) return
        busy = true
        scope.launch {
            workbenchResult { api.generateDiaryMobile(personaId, date = date, overwrite = false, allMissing = bulk) }
                .onSuccess { raw ->
                    val result = runCatching { api.json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
                    val count = (result?.get("count") as? JsonPrimitive)?.intOrNull
                    val id = (result?.get("id") as? JsonPrimitive)?.intOrNull
                    onToast(when {
                        bulk && count != null -> "已补写 $count 篇日记"
                        !bulk && id != null && id > 0 -> "日记已生成"
                        else -> "请求已完成，正在刷新日记"
                    })
                    if (date != null) { selected = date; monthKey = date.take(7) }
                    revision++
                }.onFailure { onToast(it.message ?: "生成日记失败") }
            busy = false
        }
    }
    val actualEntry = entry
    WorkbenchList {
        item {
            WorkbenchTitle("对话日记")
            WorkbenchMeta("查看人物视角下的每日总结、心境与原话。")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && !loading && error == null && today.toString() !in saved,
                    onClick = { generate(today.toString()) }) { Text(if (busy) "处理中…" else "生成今日日记") }
                if (missing.isNotEmpty()) TextButton(enabled = !busy && !loading, onClick = { confirmBulk = true }) {
                    Text("补写缺失日记（${missing.size}）")
                }
                TextButton(enabled = !loading && !busy, onClick = { revision++ }) { Text("刷新") }
            }
        }
        if (loading || error != null) item { WorkbenchStatus(loading, error) { revision++ } }
        if (!loading && error == null && data != null) item {
            WorkbenchCard {
                WorkbenchTitle("${month.year} 年 ${month.monthValue} 月")
                WorkbenchMeta("${saved.size} 篇已写 · ${missing.size} 天待补")
                if (data?.dates == null && saved.size == 100) WorkbenchMeta("当前服务端仅返回最近 100 篇。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { monthKey = month.minusMonths(1).toString(); selected = null }) { Text("上月") }
                    TextButton(enabled = month < YearMonth.from(today), onClick = { monthKey = month.plusMonths(1).toString(); selected = null }) { Text("下月") }
                    val monthChoices = ((saved + missing).map { it.take(7) } + monthKey).distinct().sortedDescending()
                    if (monthChoices.size > 1) WorkbenchChoice("月份", monthKey, monthChoices.map { it to it }) { monthKey = it; selected = null }
                }
                if (datesInMonth.isEmpty()) WorkbenchMeta("这个月没有日记记录。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    datesInMonth.forEach { date ->
                        FilterChip(selected = selected == date, onClick = { selected = if (selected == date) null else date },
                            label = { Text("${date.takeLast(2)} 日 · ${if (date in saved) "已写" else "待补"}") },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
        }

        if (dayLoading || dayError != null) item { WorkbenchStatus(dayLoading, dayError) { dayRetry++ } }
        if (!loading && error == null && selectedDate != null && selectedDate in missing) item {
            WorkbenchCard {
                WorkbenchTitle("$selectedDate 尚未写日记")
                TextButton(enabled = !busy, onClick = { generate(selectedDate) }) { Text("为这天补写") }
            }
        }
        if (!loading && error == null && actualEntry != null) item {
            WorkbenchCard {
                WorkbenchTitle("${actualEntry.date} 的对话日记")
                WorkbenchMeta("${actualEntry.messageCount} 条消息")
                SelectionContainer { Text(actualEntry.summary) }
                val highlights = actualEntry.highlights.workbenchTextList()
                if (highlights.isNotEmpty()) {
                    WorkbenchMeta("关键时刻")
                    highlights.forEach { Text("• $it") }
                }
                val arc = actualEntry.emotionalArc.workbenchTextList()
                if (arc.isNotEmpty()) WorkbenchMeta("情绪轨迹：${arc.joinToString(" → ") { workbenchMoodLabel(it) }}")
                val quotes = actualEntry.quotes.workbenchTextList()
                if (quotes.isNotEmpty()) {
                    WorkbenchMeta("对话原话")
                    quotes.forEach { quote -> SelectionContainer { Text("「$quote」") } }
                }
                actualEntry.reflection?.takeIf(String::isNotBlank)?.let {
                    WorkbenchMeta("人物心声")
                    SelectionContainer { Text(it) }
                }
                TextButton(enabled = !busy, onClick = { confirmDelete = actualEntry }) { Text("删除日记", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (confirmBulk) AlertDialog(onDismissRequest = { confirmBulk = false },
        title = { Text("补写缺失日记？") },
        text = { Text("将根据历史对话补写缺失的日记，已有日记会保留。") },
        dismissButton = { TextButton(onClick = { confirmBulk = false }) { Text("取消") } },
        confirmButton = { TextButton(enabled = !busy, onClick = { confirmBulk = false; generate(null, bulk = true) }) { Text("确认补写") } })
    confirmDelete?.let { diary ->
        AlertDialog(onDismissRequest = { confirmDelete = null },
            title = { Text("删除 ${diary.date} 的日记？") },
            text = { Text("此操作会删除该篇日记，对话记录会保留。") },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                confirmDelete = null
                busy = true
                scope.launch {
                    workbenchResult { api.deleteDiaryMobile(diary.id) }
                        .onSuccess { selected = null; revision++; onToast("日记已删除") }
                        .onFailure { onToast(it.message ?: "删除日记失败") }
                    busy = false
                }
            }) { Text("确认删除", color = MaterialTheme.colorScheme.error) } })
    }
}
