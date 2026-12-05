package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.ApiRequestException
import com.inkandkin.lanchat.data.FeatureUnavailableException
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.getPersonaDiagnostics
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class MobileDiagnosticsSection(val title: String) {
    Overview("总览与调用"), Calls("调用链路"), Planner("规划反思"), Schedule("行程与策略"), Memory("记忆与架构")
}

@Composable
fun MobileDiagnosticsPane(
    personaId: Int,
    apiClient: InkAndKinApiClient,
    onToast: (String) -> Unit,
    initialSection: MobileDiagnosticsSection = MobileDiagnosticsSection.Overview
) {
    key(personaId, apiClient, initialSection) {
        DiagnosticsContent(personaId, apiClient, onToast, initialSection)
    }
}

@Composable
private fun DiagnosticsContent(
    personaId: Int,
    apiClient: InkAndKinApiClient,
    onToast: (String) -> Unit,
    initialSection: MobileDiagnosticsSection
) {
    var data by remember { mutableStateOf<MobileDiagnosticsData?>(null) }
    var loading by remember { mutableStateOf(personaId > 0) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var section by rememberSaveable { mutableStateOf(initialSection) }
    var showUsage by remember { mutableStateOf(false) }
    val toast by rememberUpdatedState(onToast)
    val scope = rememberCoroutineScope()
    val listState = key(section) { rememberLazyListState() }

    LaunchedEffect(refresh) {
        if (personaId <= 0) return@LaunchedEffect
        loading = true
        error = null
        try {
            val response = apiClient.getPersonaDiagnostics(personaId)
            if (response.isEmpty()) {
                error = "服务端未返回诊断数据，请稍后刷新。"
            } else {
                data = MobileDiagnosticsData(response)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = when (failure) {
                is FeatureUnavailableException -> "当前服务端未提供此分身的运行诊断。"
                is ApiRequestException -> when (failure.statusCode) {
                    401, 403 -> "当前会话无法读取此分身的诊断，请检查连接后刷新。"
                    else -> "服务端未能读取诊断，请稍后刷新。"
                }
                is IOException -> "暂时无法连接服务端，请检查连接后刷新。"
                else -> "读取运行诊断失败，请稍后刷新。"
            }
        } finally {
            loading = false
        }
        if (refresh > 0 && error != null) toast("刷新诊断失败")
    }
    LaunchedEffect(section, showUsage) {
        if (section == MobileDiagnosticsSection.Calls && showUsage && data != null) {
            listState.scrollToItem(1)
            showUsage = false
        }
    }

    fun choose(next: MobileDiagnosticsSection) {
        showUsage = false
        section = next
    }

    val snapshot = data
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("角色运行诊断", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                DiagnosticNote(snapshot?.lastTurn?.let { "最近回合 · 北京时间 $it" }
                    ?: snapshot?.name?.let { "$it · 只读诊断" }
                    ?: "读取诊断不会触发角色回复")
            }
            TextButton(
                enabled = !loading && personaId > 0,
                onClick = {
                    loading = true
                    error = null
                    refresh++
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(if (loading) "读取中" else "刷新") }
        }
        if (snapshot == null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (loading) CircularProgressIndicator(Modifier.size(24.dp))
                    Text(
                        when {
                            personaId <= 0 -> "未选择分身。"
                            loading -> "正在读取运行状态…"
                            else -> error ?: "暂无运行状态。"
                        },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }
        ScrollableTabRow(
            selectedTabIndex = section.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 8.dp
        ) {
            MobileDiagnosticsSection.entries.forEach { tab ->
                Tab(
                    selected = section == tab,
                    onClick = { choose(tab) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = { Text(tab.title, softWrap = false) }
                )
            }
        }
        error?.let {
            Text(
                "$it 下方保留上一次读取的数据。",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                MobileDiagnosticsSection.Overview -> {
                    item("recent") {
                        DiagnosticCallsCard(
                            snapshot,
                            onUsage = {
                                section = MobileDiagnosticsSection.Calls
                                showUsage = true
                            },
                            onPageChanged = { scope.launch { listState.scrollToItem(0) } }
                        )
                    }
                    item("overview") { DiagnosticOverview(snapshot, ::choose) }
                    item("latest-event") {
                        snapshot.eventGroup(includePreview = true)?.let { DiagnosticGroupCard(it) }
                            ?: DiagnosticGroupCard(MobileDiagnosticsGroup("最近运行事件", note = "暂无最近回合记录。"))
                    }
                    item("more-diagnostics") {
                        DiagnosticExpandable("更多运行诊断") {
                            TextButton(onClick = { choose(MobileDiagnosticsSection.Planner) }) { Text("查看规划与反思") }
                            TextButton(onClick = { choose(MobileDiagnosticsSection.Schedule) }) { Text("查看生活行程与输出策略") }
                            TextButton(onClick = { choose(MobileDiagnosticsSection.Memory) }) { Text("查看记忆与架构") }
                        }
                    }
                }
                MobileDiagnosticsSection.Calls -> {
                    item("recent") {
                        DiagnosticCallsCard(
                            snapshot,
                            onUsage = { scope.launch { listState.scrollToItem(1) } },
                            onPageChanged = { scope.launch { listState.scrollToItem(0) } }
                        )
                    }
                    item("usage") { DiagnosticUsageCard(snapshot, initiallyOpen = true) }
                }
                MobileDiagnosticsSection.Planner -> itemsIndexed(snapshot.plannerGroups(), key = { _, group -> group.title }) { _, group ->
                    DiagnosticGroupCard(group)
                }
                MobileDiagnosticsSection.Schedule -> {
                    itemsIndexed(snapshot.scheduleGroups(), key = { _, group -> group.title }) { _, group ->
                        DiagnosticGroupCard(group)
                    }
                    item("proactive-slots") { DiagnosticSlotsCard(snapshot) }
                    item("ambient") {
                        DiagnosticGroupCard(diagnosticsAmbientGroup(snapshot.proactiveRuntime.diagObject("ambientPresence")))
                    }
                    itemsIndexed(snapshot.strategyGroups(), key = { _, group -> group.title }) { _, group ->
                        DiagnosticGroupCard(group)
                    }
                }
                MobileDiagnosticsSection.Memory -> {
                    item("memory-summary") { DiagnosticGroupCard(snapshot.memoryGroup()) }
                    item("recent-memory") { DiagnosticRecentMemoriesCard(snapshot) }
                    item("architecture") { DiagnosticGroupCard(snapshot.architectureGroup()) }
                    item("usage") { DiagnosticUsageCard(snapshot) }
                }
            }
        }
    }
}

private data class DiagnosticsMetric(
    val label: String,
    val value: String?,
    val note: String?,
    val section: MobileDiagnosticsSection
)

@Composable
private fun DiagnosticOverview(data: MobileDiagnosticsData, select: (MobileDiagnosticsSection) -> Unit) {
    val metrics = listOf(
        DiagnosticsMetric("生活状态", data.currentState, data.scheduleWindow, MobileDiagnosticsSection.Schedule),
        DiagnosticsMetric("本轮意图", data.currentIntent, data.plan.diagLabel("replyLength", DiagnosticLabel.ReplyLength), MobileDiagnosticsSection.Planner),
        DiagnosticsMetric("有效记忆", data.memoryStats.diagCount("active", " 条"),
            diagnosticPair(data.memoryStats.diagCount("highImportance")?.let { "高重要 $it" },
                data.memoryStats.diagCount("lowConfidence")?.let { "低可信 $it" }, " · "), MobileDiagnosticsSection.Memory),
        DiagnosticsMetric("今日模型用量", data.today.diagCount("totalTokens", " 词元"),
            data.today.diagCount("calls", " 次调用"), MobileDiagnosticsSection.Calls)
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (LocalDensity.current.fontScale >= 1.5f) {
            metrics.forEach { DiagnosticMetricCard(it, Modifier.fillMaxWidth(), select) }
        } else {
            metrics.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { DiagnosticMetricCard(it, Modifier.weight(1f), select) }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticMetricCard(metric: DiagnosticsMetric, modifier: Modifier, select: (MobileDiagnosticsSection) -> Unit) {
    OutlinedCard(onClick = { select(metric.section) }, modifier = modifier.heightIn(min = 76.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DiagnosticNote(metric.label)
            Text(
                metric.value ?: DiagnosticMissing,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            metric.note?.let { DiagnosticNote(it) }
        }
    }
}

@Composable
internal fun DiagnosticNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun DiagnosticField(label: String, value: String?) {
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DiagnosticNote(label)
            Text(value ?: DiagnosticMissing, style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, modifier = Modifier.weight(0.38f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Text(value ?: DiagnosticMissing, modifier = Modifier.weight(0.62f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun DiagnosticHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun DiagnosticGroupCard(group: MobileDiagnosticsGroup) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DiagnosticHeading(group.title)
            group.note?.let { DiagnosticNote(it) }
            group.fields.forEach { (label, value) -> DiagnosticField(label, value) }
        }
    }
}

@Composable
internal fun DiagnosticExpandable(
    title: String,
    initiallyOpen: Boolean = false,
    modifier: Modifier = Modifier,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyOpen) }
    OutlinedCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (expanded) "收起详情" else "展开详情") { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                DiagnosticHeading(title)
                if (summary != null) DiagnosticNote(summary)
            }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
internal fun DiagnosticStatus(text: String, failed: Boolean?) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = when (failed) {
            true -> colors.errorContainer
            false -> colors.secondaryContainer
            null -> colors.surfaceVariant
        },
        contentColor = when (failed) {
            true -> colors.onErrorContainer
            false -> colors.onSecondaryContainer
            null -> colors.onSurfaceVariant
        },
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun DiagnosticPageControls(page: MobileDiagnosticsPage, change: (Int) -> Unit) {
    if (page.count <= 1) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "第 ${page.index + 1} 页，共 ${page.count} 页",
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = page.index > 0, onClick = { change(page.index - 1) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("上一页")
            }
            OutlinedButton(enabled = page.index + 1 < page.count, onClick = { change(page.index + 1) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("下一页")
            }
        }
    }
}
