package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.WorkbenchSources
import com.inkandkin.lanchat.data.readWorkbenchSources

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkbenchSourcesPane(personaId: Int, api: InkAndKinApiClient) {
    var input by rememberSaveable { mutableStateOf("") }
    var requested by rememberSaveable { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<WorkbenchSources?>(null) }
    LaunchedEffect(personaId, requested, revision) {
        loading = true
        error = null
        workbenchResult { api.readWorkbenchSources(personaId, requested) }
            .onSuccess { data = it }
            .onFailure { error = it.message ?: "未能读取资料库" }
        loading = false
    }
    fun submit(query: String) {
        input = query.take(120)
        requested = input.trim()
        revision++
    }
    val overview = data
    WorkbenchList {
        item {
            WorkbenchSearchField(input, { input = it.take(120) }, "搜索资料", onSearch = { submit(input) },
                onClear = { submit("") }, searchEnabled = input.isNotBlank())
            WorkbenchMeta("浏览和检索已入库的原著、设定和背景资料。")
        }
        if (loading || error != null) item { WorkbenchStatus(loading, error) { revision++ } }
        if (overview != null) {
            item {
                WorkbenchCard {
                    WorkbenchTitle("资料库概览")
                    with(overview.stats) {
                        Text("$sourceCount 个来源 · $chunkCount 个片段 · $chapterCount 章")
                        WorkbenchMeta("约 $tokenEstimate 个词元")
                    }
                    TextButton(onClick = { revision++ }, enabled = !loading) { Text("刷新资料") }
                    if (overview.topKeywords.isNotEmpty()) {
                        WorkbenchMeta("推荐关键词")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            overview.topKeywords.forEach { keyword ->
                                TextButton(onClick = { submit(keyword) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(keyword) }
                            }
                        }
                    }
                }
            }
            if (!loading && error == null && overview.search.query == requested && requested.isNotEmpty()) {
                item {
                    WorkbenchTitle("「$requested」的检索结果")
                    if (overview.search.results.isEmpty()) WorkbenchMeta("没有匹配的片段，试试人物名或更短的关键词。")
                }
                items(overview.search.results, key = { "result-${it.id}" }) { match ->
                    var expanded by rememberSaveable(requested) { mutableStateOf(false) }
                    var overflowed by remember(requested) { mutableStateOf(false) }
                    WorkbenchCard {
                        WorkbenchTitle(match.sourceTitle)
                        WorkbenchMeta("${match.chapterTitle ?: "未分章"} · 片段 ${match.chunkIndex + 1} · 相关度 ${match.score}")
                        SelectionContainer {
                            Text(match.content, maxLines = if (expanded) Int.MAX_VALUE else 5,
                                overflow = TextOverflow.Ellipsis, onTextLayout = { if (!expanded) overflowed = it.hasVisualOverflow })
                        }
                        if (expanded || overflowed) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起片段" else "展开片段") }
                        if (match.matchedTerms.isNotEmpty()) WorkbenchMeta("匹配词：${match.matchedTerms.joinToString("、")}")
                    }
                }
            }
            item {
                WorkbenchTitle("入库来源")
                if (overview.sources.isEmpty()) WorkbenchMeta("暂无资料。导入原著或设定后会在这里显示。")
            }
            items(overview.sources, key = { "source-${it.id}" }) { source ->
                var expanded by rememberSaveable { mutableStateOf(false) }
                WorkbenchCard {
                    WorkbenchTitle(source.title)
                    val type = when (source.sourceType.lowercase()) {
                        "epub" -> "电子书"
                        "pdf" -> "PDF 文档"
                        "txt", "text" -> "文本文档"
                        "markdown", "md" -> "Markdown 文档"
                        else -> "资料文档"
                    }
                    WorkbenchMeta(listOfNotNull(type, source.originalName, "来源 #${source.id}").joinToString(" · "))
                    WorkbenchMeta("${source.chunkCount} 个片段 · ${source.chapterCount} 章 · 约 ${source.tokenEstimate} 个词元")
                    if (source.topKeywords.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        source.topKeywords.forEach { keyword -> TextButton(onClick = { submit(keyword) }) { Text(keyword) } }
                    }
                    if (source.chapters.isNotEmpty()) {
                        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起章节" else "查看章节") }
                        if (expanded) {
                            if (source.chapterCount > source.chapters.size) WorkbenchMeta("以下为服务端返回的前 ${source.chapters.size} 章。")
                            source.chapters.forEach { chapter -> WorkbenchMeta("${chapter.title} · ${chapter.chunkCount} 段") }
                        }
                    }
                }
            }
        }
    }
}
