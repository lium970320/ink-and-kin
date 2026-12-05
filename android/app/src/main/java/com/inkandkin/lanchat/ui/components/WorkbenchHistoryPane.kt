package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.MobileSession
import com.inkandkin.lanchat.data.WorkbenchContext
import com.inkandkin.lanchat.data.WorkbenchSearchMessage
import com.inkandkin.lanchat.data.deleteWorkbenchHistory
import com.inkandkin.lanchat.data.readWorkbenchContext
import com.inkandkin.lanchat.data.searchWorkbenchHistory
import com.inkandkin.lanchat.data.setContextInclusion
import com.inkandkin.lanchat.model.MobileMessageDto
import kotlinx.coroutines.launch

private data class WorkbenchHistoryRemoval(val ids: List<Int> = emptyList(), val clearAll: Boolean = false)

private fun workbenchChannel(channel: String?): String? = when (channel) {
    "web" -> "网页"
    "qq" -> "QQ"
    "mobile" -> "手机"
    else -> null
}

private fun workbenchMessageBody(content: String, type: String, role: String): String = when {
    type == "image" && role != "user" -> "［图片］"
    content.isNotBlank() -> content
    type == "image" -> "［图片］"
    type == "voice" -> "［语音］"
    type == "sticker" -> "［表情］"
    else -> "［无文字内容］"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchHistoryPane(
    personaId: Int,
    activeSceneId: Int?,
    api: InkAndKinApiClient,
    onHistoryChanged: () -> Unit,
    onToast: (String) -> Unit,
    referenceId: Int?,
    referenceSceneId: Int?,
    fixedSceneId: Int? = null,
    onBusyChanged: (Boolean) -> Unit = {},
    expectedSession: MobileSession? = null
) {
    val scope = rememberCoroutineScope()
    val session = remember(expectedSession?.activation) { expectedSession ?: api.currentSessionSnapshot() }
    if (session == null) { Text("连接已结束，请重新连接后查看历史。"); return }
    var sceneKey by rememberSaveable(activeSceneId, referenceId, referenceSceneId) {
        mutableIntStateOf((if (referenceId == null) activeSceneId else referenceSceneId) ?: 0)
    }
    val sceneId = fixedSceneId ?: sceneKey.takeIf { it > 0 }
    var query by rememberSaveable(referenceId) { mutableStateOf(referenceId?.let { "#$it" }.orEmpty()) }
    var newest by rememberSaveable { mutableStateOf(true) }
    var limit by rememberSaveable(sceneKey) { mutableIntStateOf(if (referenceId == null) 150 else 500) }
    var revision by remember { mutableIntStateOf(0) }
    var selected by remember(sceneKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var expanded by remember(sceneKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var confirmAction by remember(sceneKey) { mutableStateOf<String?>(null) }
    var removal by remember(sceneKey) { mutableStateOf<WorkbenchHistoryRemoval?>(null) }
    var busy by remember { mutableStateOf(false) }
    SideEffect { onBusyChanged(busy) }
    DisposableEffect(Unit) { onDispose { onBusyChanged(false) } }
    var deletionNote by remember(sceneKey) { mutableStateOf<String?>(null) }
    var backupName by remember(sceneKey) { mutableStateOf<String?>(null) }
    var loading by remember(sceneKey) { mutableStateOf(true) }
    var error by remember(sceneKey) { mutableStateOf<String?>(null) }
    var context by remember(sceneKey) { mutableStateOf<WorkbenchContext?>(null) }
    var scenes by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var fullSearch by rememberSaveable { mutableStateOf(false) }
    var globalInput by rememberSaveable { mutableStateOf("") }
    var globalQuery by rememberSaveable { mutableStateOf("") }
    var globalRetry by remember { mutableIntStateOf(0) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<WorkbenchSearchMessage>>(emptyList()) }

    LaunchedEffect(personaId, fixedSceneId, session.activation) {
        if (fixedSceneId != null) return@LaunchedEffect
        workbenchResult { api.getScenes(personaId) }.onSuccess { data -> scenes = data.scenes.associate { it.id to it.title } }
    }
    LaunchedEffect(personaId, sceneKey, fixedSceneId, session.activation, limit, revision) {
        loading = true
        error = null
        workbenchResult { api.readWorkbenchContext(personaId, sceneId, limit, session) }
            .onSuccess { context = it }
            .onFailure { error = it.message ?: "未能读取消息" }
        loading = false
    }
    LaunchedEffect(personaId, fullSearch, globalQuery, globalRetry, revision) {
        searchError = null
        results = emptyList()
        searchLoading = false
        if (!fullSearch || globalQuery.isBlank()) return@LaunchedEffect
        searchLoading = true
        workbenchResult { api.searchWorkbenchHistory(personaId, globalQuery) }
            .onSuccess { results = it }
            .onFailure { searchError = it.message ?: "全文搜索失败" }
        searchLoading = false
    }

    val rows = context?.messages.orEmpty()
    val boundary = context?.startAfterMessageId ?: 0
    val needle = query.trim()
    val exactId = needle.takeIf { it.startsWith('#') }?.drop(1)?.toIntOrNull()
    val matching = rows.filter { row ->
        exactId?.let { row.id == it } ?: listOf(row.content, "#${row.id}", if (row.role == "user") "我" else "角色")
            .any { it.contains(needle, ignoreCase = true) }
    }.let { if (newest) it.asReversed() else it }
    val visibleIds = matching.map { it.id }.toSet()
    val sceneChoices = listOf(0 to "日常") + (scenes.keys + listOfNotNull(activeSceneId, sceneId)).distinct()
        .sorted().map { it to (scenes[it] ?: "场景 #$it") }

    fun updateContext(ids: List<Int>, included: Boolean?, restoreAll: Boolean = false, allScene: Boolean = false) {
        if (busy || (ids.isEmpty() && !restoreAll && !(allScene && sceneId != null))) return
        busy = true
        scope.launch {
            workbenchResult { api.setContextInclusion(personaId, sceneId, ids, included, restoreAll, session) }
                .onSuccess { revision++; onHistoryChanged(); onToast("上下文已更新") }
                .onFailure { onToast(it.message ?: "更新上下文失败") }
            busy = false
        }
    }

    var foundReference by remember(exactId) { mutableStateOf<MobileMessageDto?>(null) }
    var referenceLoading by remember(exactId) { mutableStateOf(false) }
    var referenceError by remember(exactId) { mutableStateOf<String?>(null) }
    var referenceRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(personaId, exactId, loading, matching.isEmpty(), referenceRetry, revision, fullSearch) {
        referenceError = null
        foundReference = null
        referenceLoading = false
        if (fixedSceneId != null || exactId == null || exactId <= 0 || loading || matching.isNotEmpty() || fullSearch) return@LaunchedEffect
        referenceLoading = true
        workbenchResult { api.getMessages(personaId, limit = 1, beforeId = exactId.toLong() + 1, scope = "all") }
            .onSuccess { page -> foundReference = page.messages.singleOrNull { it.id == exactId.toLong() } }
            .onFailure { referenceError = it.message ?: "未能读取引用消息" }
        referenceLoading = false
    }

    WorkbenchList {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fixedSceneId == null) {
                    WorkbenchChoice("查看", fullSearch, listOf(false to "上下文管理", true to "全文搜索")) { fullSearch = it }
                    if (!fullSearch && !busy) WorkbenchChoice("范围", sceneKey, sceneChoices) { sceneKey = it; query = "" }
                } else WorkbenchMeta("仅管理这个剧本的聊天记录与上下文。")
            }
            if (fullSearch) {
                WorkbenchSearchField(globalInput, { globalInput = it.take(200) }, "搜索消息",
                    onSearch = { globalQuery = globalInput.trim(); globalRetry++ },
                    onClear = { globalInput = ""; globalQuery = "" }, searchEnabled = globalInput.isNotBlank())
                WorkbenchMeta("跨日常与场景检索，最多返回 100 条匹配消息。")
            } else {
                WorkbenchSearchField(query, { query = it }, "筛选消息")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkbenchChoice("排序", newest, listOf(true to "最新优先", false to "最早优先")) { newest = it }
                    WorkbenchChoice("读取", limit, listOf(150 to "最近 150 条", 300 to "最近 300 条", 500 to "最近 500 条")) { limit = it }
                }
                deletionNote?.let { WorkbenchMeta(it) }
                backupName?.let { WorkbenchMeta("服务端备份：$it") }
                if (context != null && error == null) {
                    WorkbenchMeta("已读取 ${rows.size} 条 · 纳入上下文 ${rows.count { it.isIncluded(boundary) }} 条")
                    if (boundary > 0) WorkbenchMeta("当前段落从消息 #$boundary 之后开始；手动设置优先。")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(enabled = !busy && !loading && visibleIds.isNotEmpty(), onClick = {
                            selected = if (selected.containsAll(visibleIds)) selected - visibleIds else selected + visibleIds
                        }) { Text(if (visibleIds.isNotEmpty() && selected.containsAll(visibleIds)) "取消选择结果" else "选择筛选结果") }
                        TextButton(enabled = !busy && !loading, onClick = { confirmAction = "restore" }) { Text("全部恢复默认") }
                        if (sceneId != null) {
                            TextButton(enabled = !busy && !loading, onClick = { confirmAction = "include" }) { Text("全场景纳入") }
                            TextButton(enabled = !busy && !loading, onClick = { confirmAction = "exclude" }) { Text("全场景排除") }
                        }
                        TextButton(enabled = !busy && !loading, onClick = { removal = WorkbenchHistoryRemoval(clearAll = true) }) {
                            Text(if (sceneId == null) "清空人物全部消息" else "清空场景消息", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (selected.isNotEmpty()) {
                        WorkbenchMeta("已选 ${selected.size} 条，其中 ${selected.count { it !in visibleIds }} 条未显示在当前筛选结果中")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(enabled = !busy && !loading, onClick = { updateContext(selected.toList(), true) }) { Text("纳入所选") }
                            TextButton(enabled = !busy && !loading, onClick = { updateContext(selected.toList(), false) }) { Text("排除所选") }
                            TextButton(enabled = !busy && !loading, onClick = { updateContext(selected.toList(), null) }) { Text("所选恢复默认") }
                            TextButton(enabled = !busy && !loading, onClick = { removal = WorkbenchHistoryRemoval(selected.toList()) }) {
                                Text("删除所选", color = MaterialTheme.colorScheme.error)
                            }
                            TextButton(onClick = { selected = emptySet() }) { Text("取消选择") }
                        }
                    }
                }
            }
        }

        if (fullSearch) {
            if (searchLoading || searchError != null) item { WorkbenchStatus(searchLoading, searchError) { globalRetry++ } }
            if (!searchLoading && searchError == null && globalQuery.isNotBlank() && results.isEmpty()) item { WorkbenchMeta("没有找到匹配的消息。") }
            items(results, key = { "global-${it.id}" }) { message ->
                WorkbenchCard {
                    WorkbenchTitle("${if (message.role == "user") "我" else "角色"} · #${message.id}")
                    WorkbenchMeta(listOfNotNull(workbenchTime(message.createdAt), workbenchChannel(message.channel),
                        message.sceneId?.let { scenes[it] ?: "场景 #$it" } ?: "日常").joinToString(" · "))
                    Text(workbenchMessageBody(message.content, message.messageType, message.role))
                    TextButton(enabled = !busy, onClick = {
                        sceneKey = message.sceneId ?: 0
                        query = "#${message.id}"
                        fullSearch = false
                    }) { Text("定位到上下文") }
                }
            }
        } else {
            if (loading || error != null) item { WorkbenchStatus(loading, error) { revision++ } }
            if (referenceLoading || referenceError != null) item { WorkbenchStatus(referenceLoading, referenceError) { referenceRetry++ } }
            foundReference?.let { message ->
                item {
                    WorkbenchCard {
                        WorkbenchTitle("引用消息 #${message.id}")
                        WorkbenchMeta(listOfNotNull(workbenchTime(message.createdAt), workbenchChannel(message.channel),
                            message.sceneId?.let { scenes[it] ?: "场景 #$it" } ?: "日常").joinToString(" · "))
                        Text(workbenchMessageBody(message.content, message.messageType, message.role))
                        WorkbenchMeta("这条消息不在当前管理列表中，只能查看。")
                    }
                }
            }
            if (!loading && error == null && !referenceLoading && referenceError == null && matching.isEmpty() && foundReference == null) item {
                WorkbenchMeta(if (exactId != null) "引用消息不存在或已删除。" else "没有符合当前筛选条件的消息。")
            }
            if (error == null) items(matching, key = { it.id }) { row ->
                WorkbenchCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = row.id in selected, onCheckedChange = { checked ->
                            selected = if (checked) selected + row.id else selected - row.id
                        }, enabled = !busy)
                        Column(Modifier.weight(1f)) {
                            WorkbenchTitle("${if (row.role == "user") "我" else "角色"} · #${row.id}")
                            WorkbenchMeta(listOfNotNull(workbenchTime(row.createdAt), workbenchChannel(row.channel)).joinToString(" · "))
                        }
                    }
                    val included = row.isIncluded(boundary)
                    WorkbenchMeta("${if (included) "已纳入上下文" else "未纳入上下文"} · ${if (row.contextOverride == null) "按默认规则" else "手动指定"}")
                    val text = workbenchMessageBody(row.content, row.messageType, row.role)
                    val showAll = row.id in expanded
                    var overflowed by remember(row.id, text) { mutableStateOf(false) }
                    Text(text, maxLines = if (showAll) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!showAll) overflowed = it.hasVisualOverflow })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (text.length > 36 || text.count { it == '\n' } >= 3) TextButton(onClick = {
                            expanded = if (showAll) expanded - row.id else expanded + row.id
                        }) { Text(if (showAll) "收起正文" else "展开正文") }
                        TextButton(enabled = !busy && !loading, onClick = { updateContext(listOf(row.id), !included) }) {
                            Text(if (included) "排除上下文" else "纳入上下文")
                        }
                        if (row.contextOverride != null) TextButton(enabled = !busy && !loading, onClick = { updateContext(listOf(row.id), null) }) { Text("恢复默认") }
                        TextButton(enabled = !busy && !loading, onClick = { removal = WorkbenchHistoryRemoval(listOf(row.id)) }) {
                            Text("删除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    confirmAction?.let { action ->
        val isRestore = action == "restore"
        val isInclude = action == "include"
        AlertDialog(onDismissRequest = { confirmAction = null },
            title = { Text(when {
                isRestore -> "恢复默认上下文？"
                isInclude -> "纳入整个场景的消息？"
                else -> "排除整个场景的消息？"
            }) },
            text = { Text(when {
                isInclude -> "这个场景的现有消息都将标记为纳入上下文，包含当前列表未显示的消息。"
                !isRestore -> "这个场景的现有消息将不再进入后续回复的上下文，包含当前列表未显示的消息。"
                sceneId == null -> "会移除日常消息的手动设置，并重置日常对话起点。"
                else -> "会移除该场景所有消息的手动设置，并按该场景目前的对话起点判断。"
            }) },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                confirmAction = null
                updateContext(emptyList(), if (isRestore) null else isInclude, restoreAll = isRestore, allScene = !isRestore)
            }) { Text("确认") } })
    }

    removal?.let { request ->
        val personClear = request.clearAll && sceneId == null
        var deleteLinked by remember(request) { mutableStateOf(false) }
        var resetCaches by remember(request) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { removal = null },
            title = { Text(when {
                personClear -> "清空这个人物的全部消息？"
                request.clearAll -> "清空这个场景的全部消息？"
                else -> "删除 ${request.ids.size} 条消息？"
            }) },
            text = {
                Column {
                    Text(when {
                        personClear -> "会清除该人物的日常和场景消息，保留长期记忆，并重置运行缓存。"
                        request.clearAll -> "会清除这个场景的全部消息，包括列表未显示的消息。"
                        else -> "所选消息将从聊天记录中移除。"
                    })
                    WorkbenchMeta("服务端会先备份将要删除的记录。")
                    if (!personClear) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = deleteLinked, onCheckedChange = { deleteLinked = it })
                            Text("同时删除引用这些消息的长期记忆")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = resetCaches, onCheckedChange = { resetCaches = it })
                            Text("重置人物运行缓存")
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { removal = null }) { Text("取消") } },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                removal = null
                deletionNote = null
                backupName = null
                busy = true
                scope.launch {
                    workbenchResult { api.deleteWorkbenchHistory(personaId, sceneId, request.ids, request.clearAll, deleteLinked, resetCaches, session) }
                        .onSuccess { deleted ->
                            selected = if (request.clearAll) emptySet() else selected - request.ids.toSet()
                            val message = if (deleted.deletedMessages == 0 && deleted.deletedMemories == 0) {
                                "没有删除任何记录。"
                            } else {
                                "已删除 ${deleted.deletedMessages} 条消息、${deleted.deletedMemories} 条关联记忆。"
                            }
                            deletionNote = message
                            backupName = deleted.backupFileName
                            revision++; onHistoryChanged(); onToast(message)
                        }.onFailure { onToast(it.message ?: "未能删除聊天记录") }
                    busy = false
                }
            }) { Text(if (request.clearAll) "确认清空" else "确认删除", color = MaterialTheme.colorScheme.error) } }
        )
    }
}
