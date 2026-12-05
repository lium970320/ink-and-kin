package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.inkandkin.lanchat.data.WorkbenchMemory
import com.inkandkin.lanchat.data.WorkbenchSceneCache
import com.inkandkin.lanchat.data.autoExtractMemories
import com.inkandkin.lanchat.data.deletePersonaMemory
import com.inkandkin.lanchat.data.readWorkbenchMemories
import com.inkandkin.lanchat.data.readWorkbenchSceneCache
import com.inkandkin.lanchat.data.saveWorkbenchMemory
import com.inkandkin.lanchat.data.workbenchTextList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val memoryCategories = linkedMapOf("memory" to "记忆", "milestone" to "里程碑", "anniversary" to "纪念日")
private val memoryTypes = linkedMapOf(
    "user_fact" to "用户事实", "relationship_event" to "关系事件", "promise" to "承诺约定",
    "preference" to "偏好习惯", "emotional_moment" to "情绪节点", "conflict" to "冲突修复",
    "open_loop" to "未完成话题", "persona_background" to "人物背景", "source_fact" to "原著资料",
    "daily_summary" to "每日总结"
)
private val memorySources = linkedMapOf(
    "manual" to "手动添加", "chat" to "日常对话", "daily_summary" to "每日整理",
    "source_material" to "资料沉淀", "import" to "外部导入", "system" to "系统生成"
)
private val memoryStatuses = linkedMapOf("active" to "有效", "archived" to "已归档", "contradicted" to "已标错")
private const val ALL_MEMORIES = -1
private const val DAILY_MEMORIES = 0

@Composable
internal fun <T> WorkbenchChoice(label: String, value: T, choices: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("$label：${choices.firstOrNull { it.first == value }?.second ?: "未识别"}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (key, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchMemoryPane(
    personaId: Int,
    activeSceneId: Int?,
    api: InkAndKinApiClient,
    onToast: (String) -> Unit,
    onOpenReference: (Int, Int?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var scopeId by rememberSaveable(activeSceneId) { mutableIntStateOf(activeSceneId ?: DAILY_MEMORIES) }
    var search by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("all") }
    var type by rememberSaveable { mutableStateOf("all") }
    var source by rememberSaveable { mutableStateOf("all") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var memories by remember { mutableStateOf<List<WorkbenchMemory>>(emptyList()) }
    var sceneNames by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var edit by remember { mutableStateOf<WorkbenchMemory?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WorkbenchMemory?>(null) }
    var sceneCache by remember(scopeId) { mutableStateOf<WorkbenchSceneCache?>(null) }
    var sceneCacheError by remember(scopeId) { mutableStateOf<String?>(null) }
    var sceneCacheRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(personaId, revision) {
        loading = true
        error = null
        workbenchResult { api.readWorkbenchMemories(personaId) }
            .onSuccess { memories = it }
            .onFailure { error = it.message ?: "未能读取长期记忆" }
        loading = false
    }
    LaunchedEffect(personaId) {
        workbenchResult { api.getScenes(personaId) }.onSuccess { data -> sceneNames = data.scenes.associate { it.id to it.title } }
    }
    LaunchedEffect(personaId, scopeId, sceneCacheRevision) {
        if (scopeId > 0) {
            sceneCacheError = null
            workbenchResult { api.readWorkbenchSceneCache(personaId, scopeId) }
                .onSuccess { sceneCache = it }
                .onFailure { sceneCacheError = it.message ?: "未能读取场景剧情记忆" }
        }
    }

    val currentIds = (sceneNames.keys + listOfNotNull(activeSceneId) + memories.mapNotNull { it.sceneId })
        .filter { it > 0 }.distinct().sorted()
    val scoped = memories.filter { scopeId == ALL_MEMORIES || (it.sceneId ?: DAILY_MEMORIES) == scopeId }
    fun sceneName(id: Int) = sceneNames[id] ?: "场景 #$id"
    val scopeOptions = listOf(ALL_MEMORIES to "全部", DAILY_MEMORIES to "日常") + currentIds.map { it to sceneName(it) }
    val formScopes = scopeOptions.filter { it.first >= DAILY_MEMORIES }
    val activeCount = scoped.count { it.status == "active" }
    val filtered = scoped.filter { memory ->
        val statusMatch = when (status) {
            "all" -> true
            "low" -> memory.confidence <= 2
            "high" -> memory.importance >= 4
            else -> status == memory.status
        }
        statusMatch && (type == "all" || type == memory.memoryType) && (source == "all" || source == memory.source) &&
            listOfNotNull(memory.title, memory.description, memory.date, memory.emotion, memoryTypes[memory.memoryType],
                memorySources[memory.source], memory.sceneId?.let(::sceneName), memory.keywords.workbenchTextList().joinToString("、"))
                .any { it.contains(search.trim(), ignoreCase = true) }
    }

    fun changeStatus(memory: WorkbenchMemory, next: String) {
        if (busy) return
        busy = true
        scope.launch {
            workbenchResult {
                api.saveWorkbenchMemory(personaId, memory.id, buildJsonObject {
                    put("status", next)
                    if (next == "contradicted") put("confidence", 1)
                })
            }.onSuccess { revision++ }.onFailure { onToast(it.message ?: "更新记忆状态失败") }
            busy = false
        }
    }

    var showFilters by rememberSaveable { mutableStateOf(false) }
    WorkbenchList {
        item {
            WorkbenchSearchField(search, { search = it }, "搜索记忆")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { creating = true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("新增记忆")
                }
                OutlinedButton(onClick = {
                    busy = true
                    scope.launch {
                        workbenchResult { api.autoExtractMemories(personaId, scopeId.takeIf { it > 0 }) }
                            .onSuccess { count -> onToast("已提炼 $count 条记忆"); revision++ }
                            .onFailure { onToast(it.message ?: "自动提炼失败") }
                        busy = false
                    }
                }, enabled = !busy && scopeId != ALL_MEMORIES,
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("智能提炼") }
                TextButton(onClick = { showFilters = !showFilters }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (showFilters) "收起筛选" else "筛选")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkbenchChoice("范围", scopeId, scopeOptions) { scopeId = it }
                if (showFilters) {
                    WorkbenchChoice("状态", status, listOf("all" to "全部", "low" to "低可信", "high" to "高重要") + memoryStatuses.toList()) { status = it }
                    WorkbenchChoice("类型", type, listOf("all" to "全部") + memoryTypes.toList()) { type = it }
                    WorkbenchChoice("来源", source, listOf("all" to "全部") + memorySources.toList()) { source = it }
                }
            }
            if (!loading && error == null) WorkbenchMeta("${scoped.size} 条记忆 · $activeCount 条有效 · 当前显示 ${filtered.size} 条")
            if (scopeId == ALL_MEMORIES) WorkbenchMeta("选择日常或某个场景后可智能提炼。")
        }
        if (loading || error != null) item { WorkbenchStatus(loading, error) { revision++ } }
        if (sceneCacheError != null) item { WorkbenchStatus(false, sceneCacheError) { sceneCacheRevision++ } }
        val cache = sceneCache
        if (cache != null && (!cache.summary.isNullOrBlank() || cache.pinnedFacts.isNotEmpty())) {
            item {
                WorkbenchCard {
                    WorkbenchTitle("场景剧情滚动记忆")
                    cache.summary?.takeIf(String::isNotBlank)?.let { Text(it) }
                    if (cache.pinnedFacts.isNotEmpty()) WorkbenchMeta("已确认事实")
                    cache.pinnedFacts.forEach { fact -> Text("• ${fact.fact}") }
                }
            }
        }
        if (!loading && error == null && filtered.isEmpty()) item {
            WorkbenchMeta(if (scoped.isEmpty()) "这个范围暂无记忆，可以新增一条。" else "未找到匹配的记忆，试试更短的关键词。")
        }
        if (error == null) items(filtered, key = { it.id }) { memory ->
            WorkbenchCard {
                WorkbenchTitle(memory.title)
                WorkbenchMeta(listOfNotNull(memory.date ?: workbenchTime(memory.createdAt),
                    memory.sceneId?.let(::sceneName) ?: "日常", memoryStatuses[memory.status] ?: "未知状态").joinToString(" · "))
                WorkbenchMeta(listOfNotNull(memoryCategories[memory.category], memoryTypes[memory.memoryType],
                    memorySources[memory.source], "重要度 ${memory.importance}/5", "可信度 ${memory.confidence}/5").joinToString(" · "))
                memory.description?.takeIf(String::isNotBlank)?.let { Text(it) }
                memory.emotion?.takeIf(String::isNotBlank)?.let { WorkbenchMeta("情绪：${workbenchMoodLabel(it)}") }
                memory.keywords.workbenchTextList().takeIf { it.isNotEmpty() }?.let { WorkbenchMeta("关键词：${it.joinToString("、")}") }
                if (memory.evidenceIds.isNotEmpty()) {
                    WorkbenchMeta("证据消息")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        memory.evidenceIds.forEach { id ->
                            TextButton(onClick = { onOpenReference(id, memory.sceneId) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("#$id") }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = !busy, onClick = { edit = memory }) { Text("编辑") }
                    if (memory.status == "active") {
                        TextButton(enabled = !busy, onClick = { changeStatus(memory, "archived") }) { Text("归档") }
                        TextButton(enabled = !busy, onClick = { changeStatus(memory, "contradicted") }) { Text("标错") }
                    } else {
                        TextButton(enabled = !busy, onClick = { changeStatus(memory, "active") }) { Text("恢复有效") }
                    }
                    TextButton(enabled = !busy, onClick = { deleting = memory }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (creating || edit != null) WorkbenchMemoryEditor(edit, scopeId.coerceAtLeast(DAILY_MEMORIES), formScopes, busy,
        onDismiss = { creating = false; edit = null }, onSave = { payload ->
            if (!busy) {
                val memoryId = edit?.id
                busy = true
                scope.launch {
                    workbenchResult { api.saveWorkbenchMemory(personaId, memoryId, payload) }
                        .onSuccess { creating = false; edit = null; onToast("记忆已保存"); revision++ }
                        .onFailure { onToast(it.message ?: "保存记忆失败") }
                    busy = false
                }
            }
        })
    deleting?.let { memory ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除这条记忆？") },
            text = { Text("「${memory.title}」将从长期记忆中删除，原始消息会保留。") },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                deleting = null
                busy = true
                scope.launch {
                    workbenchResult { api.deletePersonaMemory(memory.id) }
                        .onSuccess { onToast("记忆已删除"); revision++ }
                        .onFailure { onToast(it.message ?: "删除记忆失败") }
                    busy = false
                }
            }) { Text("确认删除", color = MaterialTheme.colorScheme.error) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkbenchMemoryEditor(
    memory: WorkbenchMemory?,
    defaultScope: Int,
    scopes: List<Pair<Int, String>>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (kotlinx.serialization.json.JsonObject) -> Unit
) {
    var title by rememberSaveable(memory?.id) { mutableStateOf(memory?.title.orEmpty()) }
    var description by rememberSaveable(memory?.id) { mutableStateOf(memory?.description.orEmpty()) }
    var date by rememberSaveable(memory?.id) { mutableStateOf(memory?.date.orEmpty()) }
    var emotion by rememberSaveable(memory?.id) { mutableStateOf(memory?.emotion.orEmpty()) }
    val initialKeywords = memory?.keywords.workbenchTextList().joinToString("、")
    var keywords by rememberSaveable(memory?.id) { mutableStateOf(initialKeywords) }
    var category by rememberSaveable(memory?.id) { mutableStateOf(memory?.category ?: "memory") }
    var type by rememberSaveable(memory?.id) { mutableStateOf(memory?.memoryType ?: "relationship_event") }
    var source by rememberSaveable(memory?.id) { mutableStateOf(memory?.source ?: "manual") }
    var status by rememberSaveable(memory?.id) { mutableStateOf(memory?.status ?: "active") }
    var importance by rememberSaveable(memory?.id) { mutableIntStateOf(memory?.importance ?: 3) }
    var confidence by rememberSaveable(memory?.id) { mutableIntStateOf(memory?.confidence ?: 3) }
    var scopeId by rememberSaveable(memory?.id) { mutableIntStateOf(if (memory == null) defaultScope else memory.sceneId ?: DAILY_MEMORIES) }
    val levels = (1..5).map { it to "$it / 5" }
    val parsedKeywords = keywords.split(',', '，', '、', '\n').map(String::trim).filter(String::isNotEmpty).distinct()
    val keywordError = keywords != initialKeywords && (parsedKeywords.size > 12 || parsedKeywords.any { it.length > 24 })

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (memory == null) "新增长期记忆" else "编辑长期记忆") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { if (it.length <= 200) title = it }, label = { Text("记忆标题（必填）") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { if (it.length <= 2000) description = it }, label = { Text("具体内容") },
                    minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkbenchChoice("范围", scopeId, scopes) { scopeId = it }
                    WorkbenchChoice("分类", category, memoryCategories.toList()) { category = it }
                    WorkbenchChoice("类型", type, memoryTypes.toList()) { type = it }
                    WorkbenchChoice("来源", source, memorySources.toList()) { source = it }
                    if (memory != null) WorkbenchChoice("状态", status, memoryStatuses.toList()) { status = it }
                    WorkbenchChoice("重要度", importance, levels) { importance = it }
                    WorkbenchChoice("可信度", confidence, levels) { confidence = it }
                }
                OutlinedTextField(date, { if (it.length <= 50) date = it }, label = { Text("记忆日期") },
                    placeholder = { Text("年-月-日") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(emotion, { if (it.length <= 50) emotion = it }, label = { Text("情绪") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(keywords, { keywords = it }, label = { Text("关键词") },
                    supportingText = { Text("以顿号或逗号分隔，最多 12 个，每个不超过 24 字符") },
                    isError = keywordError, maxLines = 3, modifier = Modifier.fillMaxWidth())
                memory?.evidenceIds?.takeIf { it.isNotEmpty() }?.let {
                    WorkbenchMeta("关联证据：${it.joinToString("、") { id -> "#$id" }}")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } },
        confirmButton = {
            Button(enabled = !busy && title.isNotBlank() && !keywordError, onClick = {
                onSave(buildJsonObject {
                    put("title", title.trim())
                    if (memory == null || description != memory.description.orEmpty()) put("description", description.trim())
                    if (memory == null || date != memory.date.orEmpty()) put("date", date.trim())
                    if (memory == null || emotion != memory.emotion.orEmpty()) put("emotion", emotion.trim())
                    if (category in memoryCategories) put("category", category)
                    if (type in memoryTypes) put("memoryType", type)
                    if (source in memorySources) put("source", source)
                    if (importance in 1..5) put("importance", importance)
                    if (confidence in 1..5) put("confidence", confidence)
                    if (memory != null && status in memoryStatuses) put("status", status)
                    if (scopeId > 0) put("sceneId", scopeId) else put("sceneId", JsonNull)
                    if (keywords != initialKeywords) put("keywords", buildJsonArray { parsedKeywords.forEach { add(JsonPrimitive(it)) } })
                })
            }) { Text(if (busy) "保存中…" else "保存") }
        }
    )
}
