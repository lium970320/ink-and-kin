package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import com.inkandkin.lanchat.data.WorkbenchEmotionReport
import com.inkandkin.lanchat.data.readWorkbenchEmotion
import com.inkandkin.lanchat.data.updatePersonaDetail
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.ScenesResponseDto
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val workbenchMoods = linkedMapOf(
    "warm" to ("温柔" to "温柔体贴，充满关怀"),
    "playful" to ("俏皮" to "轻松活泼，爱开玩笑"),
    "nostalgic" to ("思念" to "有些想念，带着回忆"),
    "melancholy" to ("忧郁" to "情绪低落，需要安慰"),
    "happy" to ("开心" to "心情很好，充满活力"),
    "distant" to ("疏离" to "有些距离感，话不多")
)

internal fun workbenchMoodLabel(value: String): String = workbenchMoods[value.lowercase()]?.first ?: value

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchOverviewPane(
    persona: PersonaSummaryDto,
    activeSceneId: Int?,
    api: InkAndKinApiClient,
    onOpenPersonaEditor: () -> Unit,
    onSwitchScene: ((Int?, String?) -> Unit)?,
    onPersonaChanged: () -> Unit,
    onToast: (String) -> Unit,
    onOpenSection: (WorkbenchTab) -> Unit
) {
    val scope = rememberCoroutineScope()
    var mood by remember(persona.id, persona.emotionalState) { mutableStateOf(persona.emotionalState) }
    var saving by remember { mutableStateOf(false) }
    var showScenes by rememberSaveable { mutableStateOf(false) }
    var scenes by remember { mutableStateOf<ScenesResponseDto?>(null) }
    var sceneError by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(persona.id, showScenes, revision) {
        if (showScenes) {
            sceneError = null
            workbenchResult { api.getScenes(persona.id) }.onSuccess { scenes = it }
                .onFailure { sceneError = it.message ?: "未能读取剧场列表" }
        }
    }
    val currentScene = scenes?.scenes?.firstOrNull { it.id == activeSceneId }?.title ?: persona.activeSceneTitle
    WorkbenchList {
        item {
            WorkbenchCard {
                WorkbenchTitle("当前情感状态")
                val selected = mood?.let { workbenchMoods[it] }
                Text(selected?.first ?: mood ?: "尚未设置")
                selected?.second?.let { WorkbenchMeta(it) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    workbenchMoods.forEach { (code, info) ->
                        FilterChip(selected = mood == code, enabled = !saving, onClick = {
                            if (mood != code && !saving) {
                                saving = true
                                scope.launch {
                                    workbenchResult { api.updatePersonaDetail(persona.id, emotionalState = code) }
                                        .onSuccess {
                                            mood = code
                                            onPersonaChanged()
                                            onToast("情感状态已更新为${info.first}")
                                        }.onFailure { onToast(it.message ?: "更新情感状态失败") }
                                    saving = false
                                }
                            }
                        }, label = { Text(info.first) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                TextButton(onClick = onOpenPersonaEditor) { Text("编辑人物画像") }
            }
        }
        item {
            WorkbenchCard {
                WorkbenchTitle("情境剧场")
                Text(if (activeSceneId != null) "进行中：${currentScene ?: "场景 #$activeSceneId"}" else "当前处于日常陪伴")
                if (onSwitchScene != null) {
                    TextButton(onClick = { showScenes = !showScenes }) { Text(if (showScenes) "收起剧场" else "切换剧场") }
                    if (showScenes) {
                        WorkbenchStatus(scenes == null && sceneError == null, sceneError) { revision++ }
                        if (activeSceneId != null) OutlinedButton(onClick = { onSwitchScene(null, null) }) { Text("退出剧场，返回日常") }
                        if (scenes?.scenes?.isEmpty() == true) WorkbenchMeta("暂无可切换的剧场。")
                        scenes?.scenes.orEmpty().forEach { scene ->
                            if (scene.id != activeSceneId) OutlinedButton(onClick = { onSwitchScene(scene.id, scene.title) }, modifier = Modifier.fillMaxWidth()) { Text(scene.title) }
                        }
                    }
                }
            }
        }
        item {
            WorkbenchCard {
                WorkbenchTitle("记忆与感知")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkbenchTab.entries.filter { it != WorkbenchTab.OVERVIEW }.forEach { entry ->
                        OutlinedButton(onClick = { onOpenSection(entry) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(entry.label) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchEmotionPane(personaId: Int, api: InkAndKinApiClient) {
    var days by rememberSaveable { mutableIntStateOf(30) }
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember(days) { mutableStateOf(true) }
    var error by remember(days) { mutableStateOf<String?>(null) }
    var report by remember(days) { mutableStateOf<WorkbenchEmotionReport?>(null) }
    LaunchedEffect(personaId, days, retry) {
        loading = true
        error = null
        workbenchResult { api.readWorkbenchEmotion(personaId, days) }.onSuccess {
            report = it
            if (it == null) error = "服务端未返回情绪报告。"
        }.onFailure { error = it.message ?: "未能读取情绪报告" }
        loading = false
    }
    val data = report
    WorkbenchList {
        item {
            WorkbenchTitle("心境波动与情绪档案")
            WorkbenchMeta("基于对话的情绪记录，按日查看主心境。")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { range ->
                    FilterChip(selected = days == range, onClick = { days = range }, label = { Text("近 $range 天") },
                        modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        if (loading || error != null) item { WorkbenchStatus(loading, error) { retry++ } }
        if (!loading && error == null && data != null) {
            item {
                WorkbenchCard {
                    WorkbenchTitle("情绪概览")
                    Text("${data.totalDays} 天有记录 · 共 ${data.totalMessages} 条消息")
                    data.distribution.maxByOrNull { it.count }?.let { WorkbenchMeta("最常见心境：${workbenchMoodLabel(it.emotionalState)}") }
                    if (data.snapshots.isEmpty()) WorkbenchMeta("这段时间暂无情绪记录。")
                }
            }
            if (data.distribution.isNotEmpty()) item {
                WorkbenchCard {
                    WorkbenchTitle("心境分布")
                    val total = data.distribution.sumOf { it.count }
                    data.distribution.sortedByDescending { it.count }.forEach { item ->
                        val fraction = if (total > 0) (item.count.toFloat() / total).coerceIn(0f, 1f) else 0f
                        Text("${workbenchMoodLabel(item.emotionalState)} · ${(fraction * 100).roundToInt()}%")
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (data.snapshots.isNotEmpty()) item { WorkbenchTitle("每日心境") }
            itemsIndexed(data.snapshots.sortedByDescending { it.date }, key = { index, item -> "${item.date}-$index" }) { _, item ->
                WorkbenchCard {
                    Text("${item.date} · ${workbenchMoodLabel(item.emotionalState)}")
                    WorkbenchMeta("${item.messageCount} 条消息")
                }
            }
        }
    }
}
