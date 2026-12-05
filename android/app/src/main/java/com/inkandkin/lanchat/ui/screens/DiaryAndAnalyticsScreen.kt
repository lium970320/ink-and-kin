package com.inkandkin.lanchat.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.deleteDiaryMobile
import com.inkandkin.lanchat.data.generateDiaryMobile
import com.inkandkin.lanchat.data.getAnalyticsOverview
import com.inkandkin.lanchat.data.getDiaries
import com.inkandkin.lanchat.model.AnalyticsResponseDto
import com.inkandkin.lanchat.model.DiaryEntryDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.ui.InkAndKinUiState
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import kotlinx.coroutines.launch

@Composable
fun DiaryAndAnalyticsScreen(
    state: InkAndKinUiState,
    apiClient: InkAndKinApiClient,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    var subTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBg)
    ) {
        Surface(color = palette.barBg, shadowElevation = 0.5.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("关系日记与情绪洞察", style = MaterialTheme.typography.titleLarge)
                TabRow(
                    selectedTabIndex = subTab,
                    containerColor = palette.pageBg,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                    divider = {}
                ) {
                    Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("私密日记本") })
                    Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("数据与情绪统计") })
                }
            }
        }

        AnimatedContent(
            targetState = subTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "diaryAnalyticsSwitch"
        ) { idx ->
            if (idx == 0) {
                DiaryBookPane(
                    personas = state.personas,
                    apiClient = apiClient,
                    onToast = onToast
                )
            } else {
                AnalyticsDashboardPane(
                    personas = state.personas,
                    apiClient = apiClient,
                    onToast = onToast
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiaryBookPane(
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var selectedPersonaId by rememberSaveable {
        mutableIntStateOf(personas.firstOrNull()?.id ?: 0)
    }
    LaunchedEffect(personas) {
        if (personas.isNotEmpty() && personas.none { it.id == selectedPersonaId }) {
            selectedPersonaId = personas.first().id
        }
    }
    var isLoading by remember { mutableStateOf(true) }
    var isGenerating by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<DiaryEntryDto>>(emptyList()) }
    var missingDates by remember { mutableStateOf<List<String>>(emptyList()) }

    fun reload() {
        scope.launch {
            isLoading = true
            runCatching { apiClient.getDiaries(selectedPersonaId.takeIf { it > 0 }) }
                .onSuccess {
                    entries = it.entries
                    missingDates = it.missingDates
                }
                .onFailure { onToast(it.message ?: "读取日记失败") }
            isLoading = false
        }
    }

    LaunchedEffect(selectedPersonaId) { reload() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (personas.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                personas.forEach { p ->
                    FilterChip(
                        selected = selectedPersonaId == p.id,
                        onClick = { selectedPersonaId = p.id },
                        label = { Text(p.name) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (selectedPersonaId <= 0 || isGenerating) return@Button
                    isGenerating = true
                    scope.launch {
                        runCatching {
                            apiClient.generateDiaryMobile(personaId = selectedPersonaId, overwrite = true)
                        }.onSuccess {
                            onToast("今日手记已落笔保存")
                            reload()
                        }.onFailure { onToast(it.message ?: "生成日记失败") }
                        isGenerating = false
                    }
                },
                enabled = !isGenerating && selectedPersonaId > 0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("落笔撰写中…")
                } else {
                    Icon(Icons.Outlined.HistoryEdu, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("撰写今日日记")
                }
            }

            if (missingDates.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        if (isGenerating || selectedPersonaId <= 0) return@OutlinedButton
                        isGenerating = true
                        scope.launch {
                            runCatching {
                                apiClient.generateDiaryMobile(personaId = selectedPersonaId, allMissing = true)
                            }.onSuccess {
                                onToast("已补齐缺失日期的日记")
                                reload()
                            }.onFailure { onToast(it.message ?: "补写失败") }
                            isGenerating = false
                        }
                    },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("补齐 (${missingDates.size})")
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有关系日记，点击上方「撰写今日日记」记录第一篇心声", color = palette.subtleText)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                items(entries, key = { it.id }) { diary ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.scenePaperBg,
                        border = BorderStroke(0.9.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📖 ${diary.date} · 当日 ${diary.messageCount} 条互动",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching { apiClient.deleteDiaryMobile(diary.id) }
                                                .onSuccess {
                                                    onToast("已删除该篇日记")
                                                    reload()
                                                }
                                                .onFailure { onToast(it.message ?: "删除失败") }
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "删除日记",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (diary.emotionalArc.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    diary.emotionalArc.forEach { mood ->
                                        Surface(shape = RoundedCornerShape(999.dp), color = palette.chipBg) {
                                            Text(
                                                text = mood,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.chipContent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = diary.summary,
                                style = MaterialTheme.typography.bodyLarge
                            )

                            if (diary.highlights.isNotEmpty()) {
                                HorizontalDivider(color = palette.cardBorder)
                                diary.highlights.forEach { hl ->
                                    Text(
                                        text = "✦ $hl",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.narrationText
                                    )
                                }
                            }

                            if (diary.quotes.isNotEmpty()) {
                                diary.quotes.forEach { qt ->
                                    Text(
                                        text = "「$qt」",
                                        style = MaterialTheme.typography.labelLarge.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (!diary.reflection.isNullOrBlank()) {
                                HorizontalDivider(color = palette.cardBorder)
                                Text(
                                    text = diary.reflection,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.narrationText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyticsDashboardPane(
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    var selectedDays by rememberSaveable { mutableIntStateOf(30) }
    var selectedPersonaId by rememberSaveable {
        mutableIntStateOf(personas.firstOrNull()?.id ?: 0)
    }
    LaunchedEffect(personas) {
        if (personas.isNotEmpty() && personas.none { it.id == selectedPersonaId }) {
            selectedPersonaId = personas.first().id
        }
    }
    var isLoading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<AnalyticsResponseDto?>(null) }

    LaunchedEffect(selectedDays, selectedPersonaId) {
        isLoading = true
        runCatching { apiClient.getAnalyticsOverview(selectedDays, selectedPersonaId.takeIf { it > 0 }) }
            .onSuccess { data = it }
            .onFailure { onToast(it.message ?: "加载数据统计失败") }
        isLoading = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (personas.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        personas.forEach { p ->
                            FilterChip(
                                selected = selectedPersonaId == p.id,
                                onClick = { selectedPersonaId = p.id },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7 to "近 7 天", 30 to "近 30 天", 90 to "近 90 天").forEach { (d, label) ->
                            FilterChip(
                                selected = selectedDays == d,
                                onClick = { selectedDays = d },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }
            return@LazyColumn
        }

        val overview = data?.overview
        val stats = overview?.stats
        val intimacy = data?.intimacy

        // 1. 亲密度圆环动态进度卡片
        if (intimacy != null) {
            item {
                val ratioTarget = (intimacy.score / intimacy.nextThreshold.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                val animatedSweep by animateFloatAsState(
                    targetValue = ratioTarget * 360f,
                    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    label = "intimacyArc"
                )
                val primaryColor = MaterialTheme.colorScheme.primary
                val trackColor = palette.cardBorder

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 8.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke)
                                )
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = animatedSweep,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${intimacy.score.toInt()}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryColor
                            )
                        }
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "当前羁绊等级：${intimacy.level ?: "初识"}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (!intimacy.nextLevel.isNullOrBlank()) {
                                    "下一阶「${intimacy.nextLevel}」目标阈值 ${intimacy.nextThreshold.toInt()}"
                                } else {
                                    "已抵达最高心意羁绊阶梯"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.subtleText
                            )
                        }
                    }
                }
            }
        }

        // 2. 四项关键指标卡片
        if (stats != null) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "总消息" to "${stats.totalMessages}",
                        "活跃天" to "${stats.activeDays}",
                        "日均互动" to String.format("%.1f", stats.avgMessagesPerDay),
                        "日记篇数" to "${stats.totalDiaries}"
                    ).forEach { (k, v) ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.cardBg,
                            border = BorderStroke(0.7.dp, palette.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(v, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                Text(k, style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                            }
                        }
                    }
                }
            }
        }

        // 3. 每日对话量趋势柱状图（Canvas 绘制）
        val volList = overview?.messageVolume.orEmpty().takeLast(14)
        if (volList.isNotEmpty()) {
            item {
                val barColor = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("近期每日消息热度趋势", style = MaterialTheme.typography.titleMedium)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val maxCnt = (volList.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                            val slotW = size.width / volList.size
                            val barW = (slotW * 0.56f).coerceAtLeast(4.dp.toPx())
                            volList.forEachIndexed { i, pt ->
                                val h = (pt.count.toFloat() / maxCnt) * (size.height * 0.88f)
                                val barH = h.coerceAtLeast(3.dp.toPx())
                                val x = i * slotW + (slotW - barW) / 2f
                                val y = size.height - barH
                                drawRoundRect(
                                    color = if (pt.count > 0) barColor else barColor.copy(alpha = 0.18f),
                                    topLeft = Offset(x, y),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(volList.first().date.takeLast(5), style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                            Text(volList.last().date.takeLast(5), style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                        }
                    }
                }
            }
        }

        // 4. 分身互动排行
        val engagements = overview?.personaEngagement.orEmpty()
        if (engagements.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("角色陪伴互动分布", style = MaterialTheme.typography.titleMedium)
                        engagements.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                Text(
                                    text = "${item.messageCount} 条 · ${item.intimacyLevel ?: "初识"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
