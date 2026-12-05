package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class WorkbenchTab(val label: String) {
    DIAGNOSTICS("调用与诊断"), OVERVIEW("陪伴概览"), SCENE_MEMORY("剧本记忆中枢"), MEMORY("记忆时间线"), HISTORY("上下文"),
    SOURCES("资料库"), EMOTION("情绪报告"), DIARY("对话日记")
}

@Composable
fun ChatWorkbenchSheet(
    persona: PersonaSummaryDto,
    activeSceneId: Int?,
    apiClient: InkAndKinApiClient,
    onDismiss: () -> Unit,
    onOpenPersonaEditor: () -> Unit,
    onHistoryChanged: () -> Unit,
    onToast: (String) -> Unit,
    onSwitchScene: ((Int?, String?) -> Unit)? = null,
    onPersonaChanged: () -> Unit = {},
    openSceneMemory: Boolean = false
) {
    var tab by rememberSaveable(persona.id, openSceneMemory) { mutableStateOf(if (openSceneMemory) WorkbenchTab.SCENE_MEMORY else WorkbenchTab.DIAGNOSTICS) }
    var memoryBusy by androidx.compose.runtime.remember { mutableStateOf(false) }
    var reference by rememberSaveable(persona.id) { mutableStateOf<Int?>(null) }
    var referenceScene by rememberSaveable(persona.id) { mutableStateOf<Int?>(null) }

    StablePanel(title = "陪伴工作台", subtitle = persona.name, onDismiss = onDismiss, dismissEnabled = !memoryBusy) {
        StablePanelNavigation(
            items = WorkbenchTab.entries,
            selected = tab,
            label = { it.label },
            onSelect = { next ->
                if (memoryBusy) return@StablePanelNavigation
                if (tab != next) {
                    reference = null
                    referenceScene = null
                }
                tab = next
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(persona.id, tab) {
                when (tab) {
                    WorkbenchTab.OVERVIEW -> WorkbenchOverviewPane(persona, activeSceneId, apiClient,
                        onOpenPersonaEditor = { onDismiss(); onOpenPersonaEditor() },
                        onSwitchScene = onSwitchScene?.let { change -> { id, title -> onDismiss(); change(id, title) } },
                        onPersonaChanged = onPersonaChanged,
                        onToast = onToast,
                        onOpenSection = { tab = it })
                    WorkbenchTab.MEMORY -> WorkbenchMemoryPane(persona.id, activeSceneId, apiClient, onToast) { id, sceneId ->
                        reference = id
                        referenceScene = sceneId
                        tab = WorkbenchTab.HISTORY
                    }
                    WorkbenchTab.SCENE_MEMORY -> SceneMemoryContent(persona.id, activeSceneId, apiClient, onToast, onHistoryChanged) { memoryBusy = it }
                    WorkbenchTab.HISTORY -> WorkbenchHistoryPane(persona.id, activeSceneId, apiClient,
                        onHistoryChanged, onToast, reference, referenceScene)
                    WorkbenchTab.SOURCES -> WorkbenchSourcesPane(persona.id, apiClient)
                    WorkbenchTab.EMOTION -> WorkbenchEmotionPane(persona.id, apiClient)
                    WorkbenchTab.DIARY -> WorkbenchDiaryPane(persona.id, apiClient, onToast)
                    WorkbenchTab.DIAGNOSTICS -> MobileDiagnosticsPane(persona.id, apiClient, onToast)
                }
            }
        }
    }
}

@Composable
internal fun WorkbenchList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
internal fun WorkbenchCard(content: @Composable () -> Unit) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
internal fun WorkbenchTitle(title: String) = Text(title, style = MaterialTheme.typography.titleMedium)

@Composable
internal fun WorkbenchMeta(text: String) = Text(
    text, style = MaterialTheme.typography.bodySmall, color = LocalInkAndKinPalette.current.subtleText
)

@Composable
internal fun WorkbenchStatus(loading: Boolean, error: String?, onRetry: () -> Unit) {
    if (loading) {
        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (error != null) {
        WorkbenchCard {
            Text(error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
internal fun WorkbenchSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    onSearch: (() -> Unit)? = null,
    onClear: () -> Unit = { onValueChange("") },
    searchEnabled: Boolean = true
) {
    val focus = LocalFocusManager.current
    fun submit() {
        if (searchEnabled) {
            focus.clearFocus()
            onSearch?.invoke()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (value.isNotEmpty()) ({
                IconButton(onClick = onClear) { Icon(Icons.Outlined.Close, contentDescription = "清除搜索") }
            }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Done),
            keyboardActions = KeyboardActions(onSearch = { submit() }, onDone = { focus.clearFocus() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).semantics { contentDescription = hint }
        )
        if (onSearch != null) {
            IconButton(onClick = ::submit, enabled = searchEnabled,
                modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = "执行搜索")
            }
        }
    }
}

internal inline fun <T> workbenchResult(action: () -> T): Result<T> = try {
    Result.success(action())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

private val workbenchDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    .withZone(ZoneId.of("Asia/Shanghai"))

internal fun workbenchTime(raw: String?): String? = raw?.let {
    runCatching { workbenchDateTime.format(Instant.parse(it)) }.getOrDefault(it.take(16).replace('T', ' '))
}
