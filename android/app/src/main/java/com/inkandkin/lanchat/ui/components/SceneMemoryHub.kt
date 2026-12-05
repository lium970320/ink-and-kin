package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.*
import com.inkandkin.lanchat.model.FullSceneDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
internal fun SceneMemoryHub(
    personaId: Int, personaName: String, initialSceneId: Int?, api: InkAndKinApiClient,
    onDismiss: () -> Unit, onToast: (String) -> Unit, onHistoryChanged: () -> Unit = {}, activeSceneId: Int? = initialSceneId
) {
    var busy by remember { mutableStateOf(false) }
    StablePanel(title = "剧本记忆中枢", subtitle = personaName, dismissEnabled = !busy, onDismiss = onDismiss) {
        SceneMemoryContent(personaId, initialSceneId, api, onToast, onHistoryChanged, activeSceneId = activeSceneId, onBusyChanged = { busy = it })
    }
}

@Composable
internal fun SceneMemoryContent(
    personaId: Int, initialSceneId: Int?, api: InkAndKinApiClient, onToast: (String) -> Unit,
    onHistoryChanged: () -> Unit = {}, activeSceneId: Int? = initialSceneId, onBusyChanged: (Boolean) -> Unit = {}
) {
    val session = api.currentSessionSnapshot()
    if (session == null) { Text("连接已结束，请重新连接后打开记忆中枢。", Modifier.padding(16.dp)); return }
    val origin = "${session.baseUrl}#${session.activation}"
    var scenes by remember(origin, personaId) { mutableStateOf<List<FullSceneDto>>(emptyList()) }
    var selected by rememberSaveable(origin, personaId, initialSceneId) { mutableIntStateOf(initialSceneId ?: 0) }
    var loading by remember(origin, personaId) { mutableStateOf(true) }
    var error by remember(origin, personaId) { mutableStateOf<String?>(null) }
    var listRevision by remember { mutableIntStateOf(0) }
    var memoryRevision by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var history by rememberSaveable(origin, personaId, selected) { mutableStateOf(false) }
    var historyBusy by remember { mutableStateOf(false) }
    LaunchedEffect(origin, personaId, listRevision) {
        loading = true; error = null
        workbenchResult { api.readMemoryScenes(session) }.onSuccess {
            scenes = it
            if (selected == 0) selected = it.firstOrNull()?.id ?: 0
        }.onFailure { error = it.message ?: "读取剧本列表失败" }
        loading = false
    }
    Column(Modifier.fillMaxSize()) {
        WorkbenchStatus(loading, error) { listRevision++ }
        if (!loading && error == null && scenes.isEmpty()) {
            Text("还没有可管理的剧本，请先在剧场大厅新建。", Modifier.padding(16.dp))
        }
        val scene = scenes.firstOrNull { it.id == selected }
        if (scene != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedButton(onClick = { menu = true }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("${scene.icon ?: "🎭"} ${scene.name} · 切换剧本")
                }
                DropdownMenu(expanded = menu && !busy, onDismissRequest = { menu = false }, modifier = Modifier.heightIn(max = 420.dp)) {
                    scenes.forEach { choice ->
                        DropdownMenuItem(text = { Text(choice.name + if (choice.id == activeSceneId) "（进行中）" else "") },
                            onClick = { menu = false; selected = choice.id })
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                // 每次重新进入作用域创建独立协程，旧请求在 A→B→A 时也不能写回新面板。
                key(origin, personaId, scene.id) {
                    SceneMemoryEditor(personaId, scene, api, session, memoryRevision, onToast, onOpenHistory = { history = true }) {
                        busy = it; onBusyChanged(it)
                    }
                }
            }
            if (history) StablePanel(title = "聊天记录与上下文", subtitle = scene.name, dismissEnabled = !historyBusy, onDismiss = { history = false; memoryRevision++ }) {
                WorkbenchHistoryPane(personaId, scene.id, api, {
                    memoryRevision++; onHistoryChanged()
                }, onToast, null, null, fixedSceneId = scene.id, onBusyChanged = { historyBusy = it }, expectedSession = session)
            }
        } else if (!loading && scenes.isNotEmpty()) {
            TextButton(onClick = { selected = scenes.first().id }) { Text("原剧本已不可用，选择其他剧本") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneMemoryEditor(
    personaId: Int, scene: FullSceneDto, api: InkAndKinApiClient, session: MobileSession, externalRevision: Int,
    onToast: (String) -> Unit, onOpenHistory: () -> Unit, onBusyChanged: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<SceneMemoryDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var revision by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf("前情与线索") }
    var summary by rememberSaveable { mutableStateOf("") }
    var summaryDirty by rememberSaveable { mutableStateOf(false) }
    var newFact by rememberSaveable { mutableStateOf("") }
    var characterNote by rememberSaveable { mutableStateOf("") }
    var noteSaved by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    val ready = !loading && !busy && detail != null
    val cache = detail?.memory?.cache ?: SceneMemoryCache()
    SideEffect { onBusyChanged(busy) }
    DisposableEffect(Unit) { onDispose { onBusyChanged(false) } }

    suspend fun change(action: String, fields: JsonObject = buildJsonObject {}): SceneMemoryReceipt =
        api.changeSceneMemory(session, personaId, scene.id, action, fields)

    suspend fun refresh() {
        val fresh = api.readSceneMemory(session, personaId, scene.id)
        detail = fresh
        if (!summaryDirty) summary = fresh.memory.cache?.summary.orEmpty()
    }
    suspend fun applyReceipt(receipt: SceneMemoryReceipt) {
        val current = detail
        val memory = receipt.memory
        val merged = if (current != null && memory != null) mergeSceneMemoryReceipt(current, memory) else null
        if (merged == null) refresh() else {
            detail = merged
            if (!summaryDirty) summary = merged.memory.cache?.summary.orEmpty()
        }
    }
    fun perform(label: String, action: suspend () -> Unit) {
        if (busy || loading || detail == null) return
        busy = true; busyLabel = label; error = null; notice = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "$label 失败，请刷新核对。" }
            finally { busy = false }
        }
    }
    suspend fun summarize() {
        change("summarize")
        noteSaved = false
        notice = "前情已重新提炼。"
        try { refresh() } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw IllegalStateException("提炼已完成，但列表刷新失败。请点击刷新，不必重复提炼。", e)
        }
    }
    LaunchedEffect(revision, externalRevision) {
        loading = true; error = null
        workbenchResult { refresh() }.onFailure { error = it.message ?: "读取剧本记忆失败" }
        loading = false
    }

    confirm?.let { (action, id) ->
        AlertDialog(onDismissRequest = { if (!busy) confirm = null }, title = { Text(if (action == "clear") "清空这个剧本的记忆？" else "删除这条记录？") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (action == "clear") "将重置「${scene.name}」的摘要、事实和剧情进度。聊天记录保留。"
                    else "仅删除「${scene.name}」中选中的这条事实，其他记录保留。")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton(enabled = ready, onClick = {
                perform("删除记忆") {
                    if (action == "clear") {
                        change("clear")
                        confirm = null; summaryDirty = false; summary = ""; characterNote = ""; newFact = ""; noteSaved = false
                        detail = null
                        try { refresh() } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            throw IllegalStateException("记忆已清空，但读取最新状态失败。请刷新查看，不必再次清空。", e)
                        }
                    } else {
                        val receipt = change("update", buildJsonObject { put("removePinnedFactId", id) }).requireFactRemoved(id)
                        confirm = null
                        applyReceipt(receipt)
                    }
                    confirm = null; notice = "已更新所选剧本的记忆。"
                }
            }) { Text(if (busy) "处理中…" else "确认删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }, enabled = !busy) { Text("取消") } })
    }

    Column(Modifier.fillMaxSize()) {
        StablePanelNavigation(listOf("前情与线索", "事实与人物"), section, { it },
            onSelect = { if (!busy) section = it }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (busy) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("$busyLabel…", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                WorkbenchStatus(loading, error) { if (!busy) revision++ }
                notice?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
            }
            if (detail != null) {
                item { WorkbenchCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (scene.isBuiltin) "预置剧本" else "自建剧本", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { revision++ }, enabled = ready) { Text("刷新") }
                    }
                    scene.description?.takeIf { it.isNotBlank() }?.let { WorkbenchMeta(it) }
                    WorkbenchMeta("只管理所选剧本的记忆，不切换正在进行的聊天。")
                    WorkbenchMeta("${detail?.memory?.storyState?.turn ?: 0} 回合 · ${cache.pinnedFacts.size} 条事实 · ${cache.openThreads.count { it.status == "open" }} 条待推进线索")
                    WorkbenchMeta("剧情更新：${workbenchTime(detail?.memory?.storyState?.updatedAt) ?: "暂无活动"}")
                    TextButton(onClick = onOpenHistory, enabled = ready) { Text("查看聊天记录与上下文") }
                } }
                when (section) {
                    "事实与人物" -> {
                        item { WorkbenchCard {
                            WorkbenchTitle("补充人物说明")
                            WorkbenchMeta("补充身份、称呼或人物关系。说明先保存为事实，再重新提炼前情。")
                            OutlinedTextField(characterNote, { characterNote = it.take(300) }, enabled = ready, minLines = 2,
                                label = { Text("人物说明") }, supportingText = { Text("${characterNote.length}/300") }, modifier = Modifier.fillMaxWidth())
                            Button(enabled = ready && !summaryDirty && characterNote.isNotBlank(), onClick = { perform("保存人物说明并提炼") {
                                val receipt = change("update", buildJsonObject { put("addUserFact", characterNote.trim()) }).requireFactSaved(characterNote.trim())
                                characterNote = ""; noteSaved = true
                                try { applyReceipt(receipt); summarize() } catch (e: Exception) {
                                    if (e is CancellationException) throw e
                                    if (!noteSaved) throw e
                                    throw IllegalStateException("人物说明已保存；重新提炼未完成：${e.message}", e)
                                }
                            } }) { Text("保存说明并重新提炼") }
                            if (noteSaved) TextButton(enabled = ready && !summaryDirty, onClick = { perform("重试提炼前情") { summarize() } }) { Text("说明已保存，只重试提炼") }
                            if (summaryDirty) WorkbenchMeta("前情有未保存的编辑，请先处理。")
                        } }
                        item { WorkbenchCard {
                            WorkbenchTitle("添加已确认事实")
                            OutlinedTextField(newFact, { newFact = it.take(300) }, enabled = ready, minLines = 2,
                                label = { Text("事实内容") }, modifier = Modifier.fillMaxWidth())
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = ready && newFact.isNotBlank(), onClick = { perform("保存事实") {
                                    val receipt = change("update", buildJsonObject { put("addUserFact", newFact.trim()) }).requireFactSaved(newFact.trim())
                                    newFact = ""; notice = "事实已保存。"
                                    applyReceipt(receipt)
                                } }) { Text("添加事实") }
                                OutlinedButton(enabled = ready, onClick = { perform("提炼近期事实") {
                                    val result = change("extract_facts")
                                    notice = "本次新增 ${result.addedCount} 条事实。"
                                    try { refresh() } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                        throw IllegalStateException("事实提炼已完成，但列表刷新失败。请点击刷新，不必重新提炼。", e)
                                    }
                                } }) { Text("提炼近期事实") }
                            }
                        } }
                        if (cache.pinnedFacts.isEmpty()) item { WorkbenchMeta("暂时没有已确认事实。") }
                        items(cache.pinnedFacts, key = { it.id }) { fact -> WorkbenchCard {
                            Text(fact.fact, style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (fact.source == "user") "手动确认" else "自动提炼", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                                TextButton(enabled = ready, onClick = { confirm = "remove_fact" to fact.id }) { Text("删除事实", color = MaterialTheme.colorScheme.error) }
                            }
                        } }
                    }
                    else -> {
                        item { WorkbenchCard {
                            WorkbenchTitle("前情摘要")
                            if (detail?.memory?.stateId == null) WorkbenchMeta("这个剧本还没有记忆。可以先写好摘要和事实，无需进入聊天。")
                            OutlinedTextField(summary, { summary = it.take(2000); summaryDirty = summary != cache.summary.orEmpty() },
                                enabled = ready, minLines = 4, maxLines = 10, label = { Text("已发生的前情") },
                                modifier = Modifier.fillMaxWidth(), supportingText = { Text("${summary.length}/2000${if (summaryDirty) " · 尚未保存" else ""}") })
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = ready && summaryDirty, onClick = { perform("保存摘要") {
                                    val receipt = change("update", buildJsonObject { put("summary", summary) })
                                    summaryDirty = false; applyReceipt(receipt); notice = "摘要已保存。"
                                } }) { Text("保存摘要") }
                                OutlinedButton(enabled = ready && !summaryDirty, onClick = { perform("提炼前情") { summarize() } }) { Text("重新提炼") }
                                if (summaryDirty) TextButton(enabled = ready, onClick = { summary = cache.summary.orEmpty(); summaryDirty = false }) { Text("撤销编辑") }
                            }
                            if (summaryDirty) WorkbenchMeta("先保存或撤销编辑，再自动提炼。")
                        } }
                        if (cache.openThreads.isNotEmpty()) item { WorkbenchCard {
                            WorkbenchTitle("剧情线索")
                            WorkbenchMeta("在接下来的对话中提醒人物自然推进这些事件。")
                            cache.openThreads.forEach { thread -> Text(
                                "${if (thread.status == "resolved") "已完成" else "待推进"} · ${thread.summary}",
                                textDecoration = if (thread.status == "resolved") TextDecoration.LineThrough else null,
                                style = MaterialTheme.typography.bodyMedium) }
                        } }
                        item { OutlinedButton(enabled = ready && !summaryDirty, onClick = { confirm = "clear" to "" }, modifier = Modifier.fillMaxWidth()) {
                            Text("清空本剧本记忆与进度", color = MaterialTheme.colorScheme.error)
                        } }
                    }
                }
            }
        }
    }
}
