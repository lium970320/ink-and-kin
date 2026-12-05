package com.inkandkin.lanchat.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.UrlResolver
import com.inkandkin.lanchat.data.clearRoleplayChannelMessages
import com.inkandkin.lanchat.data.copySceneToMine
import com.inkandkin.lanchat.data.createRoleplayChannelMobile
import com.inkandkin.lanchat.data.deleteCustomScene
import com.inkandkin.lanchat.data.deleteRoleplayChannelMobile
import com.inkandkin.lanchat.data.generateSceneOverlayDraft
import com.inkandkin.lanchat.data.getFullScenes
import com.inkandkin.lanchat.data.getRoleplayChannelDetail
import com.inkandkin.lanchat.data.getRoleplayChannels
import com.inkandkin.lanchat.data.postRoleplayDirectorNote
import com.inkandkin.lanchat.data.saveCustomScene
import com.inkandkin.lanchat.data.stopRoleplayChannel
import com.inkandkin.lanchat.data.tickRoleplayChannel
import com.inkandkin.lanchat.data.updateRoleplayChannelMobile
import com.inkandkin.lanchat.model.FullSceneDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.RoleplayChannelDto
import com.inkandkin.lanchat.model.RoleplayMessageDto
import com.inkandkin.lanchat.ui.InkAndKinUiState
import com.inkandkin.lanchat.ui.components.SceneMemoryHub
import com.inkandkin.lanchat.ui.components.StablePanel
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QUICK_SCENE_ICONS = listOf("🎭", "🌙", "☕", "🌧️", "🌸", "🚂", "📚", "🕯️", "🏖️", "🎆")

@Composable
fun TheaterAndRoleplayScreen(
    state: InkAndKinUiState,
    apiClient: InkAndKinApiClient,
    onEnterSceneChat: (personaId: Int, sceneId: Int?, sceneTitle: String?) -> Unit,
    onToast: (String) -> Unit,
    onImmersiveStageChanged: (Boolean) -> Unit = {}
) {
    val palette = LocalInkAndKinPalette.current
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    var openedChannelId by rememberSaveable { mutableStateOf<Int?>(null) }

    // 顶栏按钮驱动子页面动作的轻量事件计数，彻底避免列表中塞按钮导致挤压变形
    var createSceneTrigger by remember { mutableIntStateOf(0) }
    var createChannelTrigger by remember { mutableIntStateOf(0) }
    var refreshScenesTrigger by remember { mutableIntStateOf(0) }
    var refreshChannelsTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(openedChannelId) {
        onImmersiveStageChanged(openedChannelId != null)
    }
    DisposableEffect(Unit) {
        onDispose {
            onImmersiveStageChanged(false)
        }
    }

    if (openedChannelId != null) {
        RoleplayStageView(
            channelId = openedChannelId!!,
            baseUrl = state.baseUrl,
            personas = state.personas,
            apiClient = apiClient,
            onBack = { openedChannelId = null },
            onToast = onToast
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBg)
    ) {
        // 顶部标题栏 + 胶囊分段切换器
        Surface(
            color = palette.barBg,
            shadowElevation = 0.8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "剧场与频道",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (subTab == 0) refreshScenesTrigger++ else refreshChannelsTrigger++
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "刷新列表",
                                tint = palette.subtleText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Button(
                            onClick = {
                                if (subTab == 0) createSceneTrigger++ else createChannelTrigger++
                            },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (subTab == 0) "新建剧场" else "新建频道",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                TheaterSegmentedControl(
                    selectedIndex = subTab,
                    onSelect = { subTab = it }
                )
            }
        }

        AnimatedContent(
            targetState = subTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "theaterSubTab"
        ) { idx ->
            if (idx == 0) {
                ScenesGalleryPane(
                    baseUrl = state.baseUrl,
                    personas = state.personas,
                    activeSceneIdByPersona = state.activeSceneIdByPersona,
                    apiClient = apiClient,
                    createTrigger = createSceneTrigger,
                    refreshTrigger = refreshScenesTrigger,
                    onEnterSceneChat = onEnterSceneChat,
                    onToast = onToast
                )
            } else {
                RoleplayChannelsPane(
                    baseUrl = state.baseUrl,
                    personas = state.personas,
                    apiClient = apiClient,
                    createTrigger = createChannelTrigger,
                    refreshTrigger = refreshChannelsTrigger,
                    onOpenChannel = { openedChannelId = it },
                    onToast = onToast
                )
            }
        }
    }
}

@Composable
private fun TheaterSegmentedControl(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val tabs = listOf(
        "剧情剧场" to Icons.Outlined.TheaterComedy,
        "角色生活频道" to Icons.Outlined.Forum
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.pageBg,
        border = BorderStroke(0.7.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, (label, icon) ->
                val selected = selectedIndex == index
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (selected) palette.cardBg else Color.Transparent,
                    shadowElevation = if (selected) 1.5.dp else 0.dp,
                    border = if (selected) {
                        BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onSelect(index) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else palette.subtleText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary else palette.subtleText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenesGalleryPane(
    baseUrl: String,
    personas: List<PersonaSummaryDto>,
    activeSceneIdByPersona: Map<Int, Int?>,
    apiClient: InkAndKinApiClient,
    createTrigger: Int,
    refreshTrigger: Int,
    onEnterSceneChat: (Int, Int?, String?) -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var scenes by remember { mutableStateOf<List<FullSceneDto>>(emptyList()) }
    var selectedPersonaId by remember(personas) {
        mutableIntStateOf(personas.firstOrNull()?.id ?: 0)
    }
    var editingScene by remember { mutableStateOf<FullSceneDto?>(null) }
    var showSceneEditor by remember { mutableStateOf(false) }
    var pendingDeleteScene by remember { mutableStateOf<FullSceneDto?>(null) }
    var memorySceneId by rememberSaveable(selectedPersonaId) { mutableStateOf<Int?>(null) }

    LaunchedEffect(personas) {
        if (personas.isNotEmpty() && personas.none { it.id == selectedPersonaId }) {
            selectedPersonaId = personas.first().id
        }
    }

    LaunchedEffect(createTrigger) {
        if (createTrigger > 0) {
            editingScene = null
            showSceneEditor = true
        }
    }

    fun reload() {
        scope.launch {
            isLoading = true
            runCatching { apiClient.getFullScenes() }
                .onSuccess { scenes = it }
                .onFailure { onToast(it.message ?: "读取剧场列表失败") }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) reload()
    }

    val selectedPersona = personas.firstOrNull { it.id == selectedPersonaId }
    val activeSceneForSelected = activeSceneIdByPersona.getOrDefault(
        selectedPersonaId,
        selectedPersona?.activeSceneId
    )
    val activeSceneItem = scenes.firstOrNull { it.id == activeSceneForSelected }

    memorySceneId?.let { sceneId ->
        SceneMemoryHub(
            personaId = selectedPersonaId,
            personaName = selectedPersona?.name ?: "当前人物",
            initialSceneId = sceneId,
            api = apiClient,
            onDismiss = { memorySceneId = null },
            onToast = onToast,
            activeSceneId = activeSceneForSelected
        )
    }

    // 删除自定义剧场二次确认弹窗，防止误触
    pendingDeleteScene?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteScene = null },
            title = { Text("删除自定义剧场") },
            text = { Text("确定要删除「${target.name}」吗？删除后无法恢复。") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteScene = null
                        scope.launch {
                            runCatching { apiClient.deleteCustomScene(target.id) }
                                .onSuccess {
                                    onToast("已删除该剧场")
                                    reload()
                                }
                                .onFailure { onToast(it.message ?: "删除失败") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteScene = null }) { Text("取消") }
            }
        )
    }

    if (showSceneEditor) {
        SceneEditorPanel(
            target = editingScene,
            selectedPersonaId = selectedPersonaId,
            apiClient = apiClient,
            onDismiss = {
                showSceneEditor = false
                editingScene = null
            },
            onSaved = {
                showSceneEditor = false
                editingScene = null
                onToast("剧场保存成功")
                reload()
            },
            onToast = onToast
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 横向可滚动角色胶囊选择条：彻底解决角色过多时挤掉按钮或换行堆叠的问题
        if (personas.isNotEmpty()) {
            Surface(
                color = palette.barBg.copy(alpha = 0.68f),
                border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "演绎角色",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.subtleText,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp)
                    )
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(personas, key = { it.id }) { p ->
                            val selected = selectedPersonaId == p.id
                            val avatar = UrlResolver.resolveMediaUrl(baseUrl, p.avatarUrl)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    palette.cardBg
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.2.dp else 0.7.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        palette.cardBorder
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedPersonaId = p.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        start = 5.dp,
                                        end = 11.dp,
                                        top = 4.dp,
                                        bottom = 4.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PersonaAvatar(
                                        avatarUrl = avatar,
                                        name = p.name,
                                        sizeDp = 22
                                    )
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (scenes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TheaterComedy,
                        contentDescription = null,
                        tint = palette.subtleText,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "暂无剧情剧场",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "点击右上角「新建剧场」，为分身定制专属场景与开场氛围。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.subtleText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 28.dp
                )
            ) {
                if (activeSceneForSelected != null && selectedPersonaId > 0) {
                    item(key = "active_scene_banner") {
                        ActiveSceneStatusCard(
                            personaName = selectedPersona?.name ?: "当前角色",
                            sceneLabel = activeSceneItem?.let {
                                "${it.icon ?: "🎭"} ${it.name}"
                            } ?: "剧场模式进行中",
                            onExitScene = { onEnterSceneChat(selectedPersonaId, null, null) }
                        )
                    }
                }

                items(scenes, key = { it.id }) { scene ->
                    val isActive = activeSceneForSelected == scene.id
                    SceneGalleryCard(
                        scene = scene,
                        isActive = isActive,
                        canEnterChat = selectedPersonaId > 0,
                        onCopy = {
                            scope.launch {
                                runCatching { apiClient.copySceneToMine(scene.id) }
                                    .onSuccess {
                                        onToast("已复制为我的自定义副本")
                                        reload()
                                    }
                                    .onFailure { onToast(it.message ?: "复制失败") }
                            }
                        },
                        onEdit = {
                            editingScene = scene
                            showSceneEditor = true
                        },
                        onRequestDelete = { pendingDeleteScene = scene },
                        onOpenMemory = { memorySceneId = scene.id },
                        onEnterScene = {
                            onEnterSceneChat(selectedPersonaId, scene.id, scene.name)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveSceneStatusCard(
    personaName: String,
    sceneLabel: String,
    onExitScene: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.scenePaperBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.TheaterComedy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$personaName 正在剧场演绎",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sceneLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onExitScene,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = "退回日常",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SceneGalleryCard(
    scene: FullSceneDto,
    isActive: Boolean,
    canEnterChat: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onOpenMemory: () -> Unit,
    onEnterScene: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(
            width = if (isActive) 1.4.dp else 0.8.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else palette.cardBorder
        ),
        shadowElevation = if (isActive) 2.dp else 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 卡片头部：图标徽章 + 标题与身份标签 + 右上角操作组
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        palette.scenePaperBg
                    },
                    border = BorderStroke(
                        0.7.dp,
                        if (isActive) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        } else {
                            palette.cardBorder
                        }
                    ),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = scene.icon?.takeIf { it.isNotBlank() } ?: "🎭",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = scene.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.chipBg
                        ) {
                            Text(
                                text = if (scene.isBuiltin) "官方精选" else "我的自定义",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.chipContent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (isActive) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "演绎中",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "复制副本",
                            tint = palette.subtleText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (!scene.isBuiltin) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "编辑剧场",
                                tint = palette.subtleText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onRequestDelete, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "删除剧场",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (!scene.description.isNullOrBlank()) {
                Text(
                    text = scene.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.narrationText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canEnterChat) {
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.55f))
                // 底部操作栏：等高双按钮横排对齐，彻底消除折行与高矮不齐
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenMemory,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoStories,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "记忆中枢",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onEnterScene,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TheaterComedy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isActive) "继续演绎" else "切入剧场开聊",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneEditorPanel(
    target: FullSceneDto?,
    selectedPersonaId: Int,
    apiClient: InkAndKinApiClient,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var name by remember(target) { mutableStateOf(target?.name.orEmpty()) }
    var icon by remember(target) { mutableStateOf(target?.icon ?: "🎭") }
    var desc by remember(target) { mutableStateOf(target?.description.orEmpty()) }
    var overlay by remember(target) { mutableStateOf(target?.systemPromptOverlay.orEmpty()) }
    var personaIdOverride by remember(target) { mutableStateOf(target?.personaIdentityOverride.orEmpty()) }
    var userIdOverride by remember(target) { mutableStateOf(target?.userIdentityOverride.orEmpty()) }
    var seed by remember(target) { mutableStateOf(target?.contextSeed.orEmpty()) }
    var isGeneratingOverlay by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    StablePanel(
        title = if (target == null) "新建自定义剧场" else "编辑剧场",
        subtitle = target?.name,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.take(4) },
                    label = { Text("图标") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.width(82.dp)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("剧场标题 *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            // 快捷图标选择条
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(QUICK_SCENE_ICONS) { emoji ->
                    val chosen = icon == emoji
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else palette.cardBg,
                        border = BorderStroke(
                            width = if (chosen) 1.2.dp else 0.7.dp,
                            color = if (chosen) MaterialTheme.colorScheme.primary else palette.cardBorder
                        ),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { icon = emoji }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text("场景环境与氛围描述") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "场景专属行为提示词",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                if (selectedPersonaId > 0) {
                    TextButton(
                        onClick = {
                            if (isGeneratingOverlay) return@TextButton
                            isGeneratingOverlay = true
                            scope.launch {
                                runCatching {
                                    apiClient.generateSceneOverlayDraft(
                                        selectedPersonaId,
                                        name.ifBlank { "新场景" },
                                        desc
                                    )
                                }.onSuccess { draft ->
                                    if (draft.isNotBlank()) overlay = draft
                                    onToast("已根据角色画像生成提示词草稿")
                                }.onFailure { onToast(it.message ?: "生成失败") }
                                isGeneratingOverlay = false
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isGeneratingOverlay) "生成中…" else "智能拟稿")
                    }
                }
            }

            OutlinedTextField(
                value = overlay,
                onValueChange = { overlay = it },
                placeholder = { Text("指导角色在此场景中的语气、主动性与细节分寸…") },
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = personaIdOverride,
                onValueChange = { personaIdOverride = it },
                label = { Text("角色身份覆盖（可选）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = userIdOverride,
                onValueChange = { userIdOverride = it },
                label = { Text("我的身份覆盖（可选）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = seed,
                onValueChange = { seed = it },
                label = { Text("开场前情导语（可选）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (name.isBlank()) {
                        onToast("请填写剧场标题")
                        return@Button
                    }
                    isSaving = true
                    scope.launch {
                        runCatching {
                            apiClient.saveCustomScene(
                                sceneId = target?.id,
                                name = name,
                                icon = icon,
                                description = desc,
                                systemPromptOverlay = overlay,
                                personaIdentityOverride = personaIdOverride,
                                userIdentityOverride = userIdOverride,
                                contextSeed = seed
                            )
                        }.onSuccess {
                            onSaved()
                        }.onFailure { onToast(it.message ?: "保存失败") }
                        isSaving = false
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(if (isSaving) "保存中…" else "保存剧场")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoleplayChannelsPane(
    baseUrl: String,
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    createTrigger: Int,
    refreshTrigger: Int,
    onOpenChannel: (Int) -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var channels by remember { mutableStateOf<List<RoleplayChannelDto>>(emptyList()) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingDeleteChannel by remember { mutableStateOf<RoleplayChannelDto?>(null) }

    fun reload() {
        scope.launch {
            isLoading = true
            runCatching { apiClient.getRoleplayChannels().channels }
                .onSuccess { channels = it }
                .onFailure { onToast(it.message ?: "读取角色频道失败") }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) reload()
    }
    LaunchedEffect(createTrigger) {
        if (createTrigger > 0) showCreate = true
    }

    // 删除频道二次确认，避免误点清空整条群像剧情
    pendingDeleteChannel?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteChannel = null },
            title = { Text("删除角色频道") },
            text = { Text("确定要删除「${target.name}」及其舞台记录吗？此操作无法撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteChannel = null
                        scope.launch {
                            runCatching { apiClient.deleteRoleplayChannelMobile(target.id) }
                                .onSuccess {
                                    onToast("已删除该频道")
                                    reload()
                                }
                                .onFailure { onToast(it.message ?: "删除失败") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChannel = null }) { Text("取消") }
            }
        )
    }

    // 升级为全高 StablePanel，软键盘弹起与多角色勾选完全不挤压变形
    if (showCreate) {
        CreateRoleplayChannelPanel(
            baseUrl = baseUrl,
            personas = personas,
            apiClient = apiClient,
            onDismiss = { showCreate = false },
            onCreated = { id ->
                showCreate = false
                onToast("频道创建成功")
                reload()
                if (id > 0) onOpenChannel(id)
            },
            onToast = onToast
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (channels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.scenePaperBg,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "还没有角色生活频道",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "邀请两位或多位分身登上同一舞台，让他们自主互动、演绎群像故事，你也可以随时作为导演插入引导。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.subtleText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showCreate = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("新建首个角色频道")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 28.dp
                )
            ) {
                item(key = "roleplay_hint_strip") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.scenePaperBg,
                        border = BorderStroke(0.7.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "让多位分身在同一舞台自主互动、演绎群像故事",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.narrationText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                items(channels, key = { it.id }) { ch ->
                    RoleplayChannelCard(
                        channel = ch,
                        baseUrl = baseUrl,
                        onOpen = { onOpenChannel(ch.id) },
                        onRequestDelete = { pendingDeleteChannel = ch }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoleplayChannelCard(
    channel: RoleplayChannelDto,
    baseUrl: String,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val summaryText = channel.description?.takeIf { it.isNotBlank() }
        ?: channel.scenePrompt?.takeIf { it.isNotBlank() }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(0.8.dp, palette.cardBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 标题与删除按钮：标题明确 weight(1f) 与单行省略，杜绝顶飞右侧按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${channel.members.size} 位登场角色")
                            if (channel.messageCount > 0) {
                                append(" · ${channel.messageCount} 条舞台记录")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "删除频道",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (!summaryText.isNullOrBlank()) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.narrationText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 成员头像胶囊列表
            if (channel.members.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    channel.members.forEach { member ->
                        val avatar = UrlResolver.resolveMediaUrl(baseUrl, member.avatarUrl)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.chipBg,
                            border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    end = 9.dp,
                                    top = 3.dp,
                                    bottom = 3.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                PersonaAvatar(
                                    avatarUrl = avatar,
                                    name = member.name,
                                    sizeDp = 19
                                )
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.chipContent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.55f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (channel.messageCount > 0) "点击继续观看或导演剧情" else "点击进入舞台开启首场对话",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "进入舞台",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateRoleplayChannelPanel(
    baseUrl: String,
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    onDismiss: () -> Unit,
    onCreated: (Int) -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var chName by remember { mutableStateOf("") }
    var chDesc by remember { mutableStateOf("") }
    var chPrompt by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<Int>() }
    var isCreating by remember { mutableStateOf(false) }

    StablePanel(
        title = "创建多角色生活频道",
        subtitle = "至少选择 2 位分身共同登台演绎",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = chName,
                onValueChange = { chName = it },
                label = { Text("频道名称 *") },
                placeholder = { Text("例如：午夜书店茶话会") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = chDesc,
                onValueChange = { chDesc = it },
                label = { Text("频道简介（可选）") },
                placeholder = { Text("一句话介绍这个群像生活频道的主题") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = chPrompt,
                onValueChange = { chPrompt = it },
                label = { Text("舞台背景与导演提示词（可选）") },
                placeholder = { Text("描述时间地点、角色关系与当前正在发生的事件…") },
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "选择登场角色（至少 2 位）",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "已选 ${selectedIds.size} 位",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedIds.size >= 2) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        palette.subtleText
                    }
                )
            }

            if (personas.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.scenePaperBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "当前暂无可用角色，请先在「分身」页面创建至少两位角色。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.subtleText,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    personas.forEach { p ->
                        val checked = p.id in selectedIds
                        val avatar = UrlResolver.resolveMediaUrl(baseUrl, p.avatarUrl)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                palette.cardBg
                            },
                            border = BorderStroke(
                                width = if (checked) 1.3.dp else 0.8.dp,
                                color = if (checked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    palette.cardBorder
                                }
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (checked) selectedIds.remove(p.id) else selectedIds.add(p.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                PersonaAvatar(
                                    avatarUrl = avatar,
                                    name = p.name,
                                    sizeDp = 24
                                )
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (checked) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (checked) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "已选中",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (chName.isBlank() || selectedIds.size < 2) {
                        onToast("请填写名称并至少选择 2 位不同角色")
                        return@Button
                    }
                    isCreating = true
                    scope.launch {
                        runCatching {
                            apiClient.createRoleplayChannelMobile(
                                name = chName.trim(),
                                description = chDesc.trim(),
                                scenePrompt = chPrompt.trim(),
                                memberPersonaIds = selectedIds.toList()
                            )
                        }.onSuccess { id ->
                            onCreated(id)
                        }.onFailure { onToast(it.message ?: "创建频道失败") }
                        isCreating = false
                    }
                },
                enabled = !isCreating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(if (isCreating) "创建中…" else "创建并进入舞台")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RoleplayStageView(
    channelId: Int,
    baseUrl: String,
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    onBack: () -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var channel by remember { mutableStateOf<RoleplayChannelDto?>(null) }
    var messages by remember { mutableStateOf<List<RoleplayMessageDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isTicking by remember { mutableStateOf(false) }
    var continuousRun by remember { mutableStateOf(false) }
    var directorInput by remember { mutableStateOf("") }
    var showEditPrompt by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var expandScenePrompt by remember { mutableStateOf(false) }

    val handleExitStage: () -> Unit = {
        continuousRun = false
        onBack()
    }

    // 拦截系统返回手势与物理返回键，避免直接退出应用
    BackHandler(onBack = handleExitStage)

    suspend fun reloadSilently() {
        runCatching { apiClient.getRoleplayChannelDetail(channelId, limit = 120) }
            .onSuccess {
                channel = it.channel
                messages = it.messages
            }
    }

    LaunchedEffect(channelId) {
        isLoading = true
        reloadSilently()
        isLoading = false
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // 连续推进协程循环
    LaunchedEffect(continuousRun) {
        while (continuousRun) {
            isTicking = true
            val ok = runCatching { apiClient.tickRoleplayChannel(channelId) }
                .onSuccess { res ->
                    reloadSilently()
                    if (res.turn.cancelled) continuousRun = false
                }
                .onFailure {
                    onToast(it.message ?: "推进中止")
                    continuousRun = false
                }
                .isSuccess
            isTicking = false
            if (!ok || !continuousRun) break
            delay(800L)
        }
    }

    // 编辑舞台设定改用 StablePanel，避免多行背景词被软键盘遮挡
    if (showEditPrompt && channel != null) {
        var promptDraft by remember(channel) { mutableStateOf(channel?.scenePrompt.orEmpty()) }
        var isUpdating by remember { mutableStateOf(false) }
        StablePanel(
            title = "舞台背景与导演设定",
            subtitle = channel?.name,
            onDismiss = { showEditPrompt = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "修改后将立即作用于后续角色互动的舞台氛围与事件走向。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.subtleText
                )
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    label = { Text("舞台背景与导演提示词") },
                    minLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        isUpdating = true
                        scope.launch {
                            runCatching {
                                apiClient.updateRoleplayChannelMobile(channelId, scenePrompt = promptDraft)
                            }.onSuccess {
                                showEditPrompt = false
                                reloadSilently()
                                onToast("舞台设定已更新")
                            }.onFailure { onToast(it.message ?: "更新失败") }
                            isUpdating = false
                        }
                    },
                    enabled = !isUpdating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (isUpdating) "保存中…" else "保存舞台设定")
                }
            }
        }
    }

    // 清台二次确认弹窗，防止误触清空整场群像演出
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空舞台记录") },
            text = { Text("确定要清空当前频道内的全部演绎对话吗？频道设定与登场成员会保留。") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        continuousRun = false
                        scope.launch {
                            runCatching { apiClient.clearRoleplayChannelMessages(channelId) }
                                .onSuccess {
                                    reloadSilently()
                                    onToast("已清空舞台记录")
                                }
                                .onFailure { onToast(it.message ?: "清空失败") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("确认清台")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }

    // 预构建角色头像与区分色映射表
    val avatarMap = remember(channel, personas, baseUrl) {
        buildMap<Int, String?> {
            personas.forEach { put(it.id, UrlResolver.resolveMediaUrl(baseUrl, it.avatarUrl)) }
            channel?.members?.forEach {
                if (!it.avatarUrl.isNullOrBlank()) {
                    put(it.personaId, UrlResolver.resolveMediaUrl(baseUrl, it.avatarUrl))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBg)
    ) {
        // 舞台顶栏：紧凑排版 + 防止标题溢出 + 将清台收入顶栏防底部拥挤
        Surface(
            color = palette.barBg,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleExitStage) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回频道列表"
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = channel?.name ?: "角色频道",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            continuousRun -> "自动连续演绎中…"
                            isTicking -> "角色正在酝酿台词…"
                            else -> channel?.members?.joinToString(" · ") { it.name }.orEmpty()
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (continuousRun || isTicking) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            palette.subtleText
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showEditPrompt = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "编辑导演设定",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { scope.launch { reloadSilently() } }) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "刷新舞台",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { showClearConfirm = true },
                    enabled = messages.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "清空舞台记录",
                        tint = if (messages.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            palette.subtleText.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 可折叠舞台背景设定轻提示条
        val promptText = channel?.scenePrompt?.trim().orEmpty()
        if (promptText.isNotBlank()) {
            Surface(
                color = palette.scenePaperBg,
                border = BorderStroke(0.5.dp, palette.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandScenePrompt = !expandScenePrompt }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "舞台背景设定",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (expandScenePrompt) {
                                Icons.Outlined.ExpandLess
                            } else {
                                Icons.Outlined.ExpandMore
                            },
                            contentDescription = if (expandScenePrompt) "收起背景" else "展开背景",
                            tint = palette.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = promptText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.narrationText,
                        maxLines = if (expandScenePrompt) 12 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 舞台剧情列表区
        if (isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TheaterComedy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "舞台已就绪，等待开演",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "点击下方「推进一拍」让角色自然接话，或在底栏输入一条旁白开启第一幕。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.subtleText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isDirector = msg.role == "user"
                    if (isDirector) {
                        DirectorNoteCard(msg = msg)
                    } else {
                        val accentColor = remember(msg.personaId, msg.speakerName, palette.ribbonColors) {
                            val accents = palette.ribbonColors
                            if (accents.isNotEmpty()) {
                                val seed = kotlin.math.abs((msg.personaId ?: msg.speakerName.hashCode()))
                                accents[seed % accents.size]
                            } else {
                                palette.speakerNameColor
                            }
                        }
                        RoleplaySpeechCard(
                            msg = msg,
                            avatarUrl = msg.personaId?.let { avatarMap[it] },
                            speakerAccent = accentColor
                        )
                    }
                }

                if (isTicking) {
                    item(key = "stage_ticking_indicator") {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.chipBg,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.8.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "下一位角色正在组织台词…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.chipContent
                                )
                            }
                        }
                    }
                }
            }
        }

        // 底部沉浸舞台控制区：完整处理手势条与软键盘内边距，按钮双列等高永不折行
        Surface(
            color = palette.barBg,
            shadowElevation = 4.dp,
            border = BorderStroke(0.6.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (isTicking) return@Button
                            isTicking = true
                            scope.launch {
                                runCatching { apiClient.tickRoleplayChannel(channelId) }
                                    .onSuccess { reloadSilently() }
                                    .onFailure { onToast(it.message ?: "推进失败") }
                                isTicking = false
                            }
                        },
                        enabled = !isTicking && !continuousRun,
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(42.dp)
                    ) {
                        if (isTicking && !continuousRun) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "演绎中…",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "推进一拍",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (continuousRun || isTicking) {
                        OutlinedButton(
                            onClick = {
                                continuousRun = false
                                scope.launch {
                                    runCatching { apiClient.stopRoleplayChannel(channelId) }
                                    onToast("已发送停止信号")
                                }
                            },
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.StopCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "停止演绎",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { continuousRun = true },
                            shape = RoundedCornerShape(13.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .height(42.dp)
                        ) {
                            Text(
                                text = "连续推进",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = directorInput,
                        onValueChange = { directorInput = it },
                        placeholder = {
                            Text(
                                text = "输入旁白或导演引导发言…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f)
                    )
                    val canSend = directorInput.isNotBlank()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(
                                        listOf(palette.sendButtonStart, palette.sendButtonEnd)
                                    )
                                } else {
                                    Brush.linearGradient(
                                        listOf(palette.chipBg, palette.chipBg)
                                    )
                                }
                            )
                            .clickable(enabled = canSend) {
                                val txt = directorInput.trim()
                                if (txt.isEmpty()) return@clickable
                                directorInput = ""
                                scope.launch {
                                    runCatching { apiClient.postRoleplayDirectorNote(channelId, txt) }
                                        .onSuccess { reloadSilently() }
                                        .onFailure { onToast(it.message ?: "发送失败") }
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "发送导演指令",
                            tint = if (canSend) palette.sendButtonContent else palette.subtleText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorNoteCard(msg: RoleplayMessageDto) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.scenePaperBg,
        border = BorderStroke(0.8.dp, palette.sceneAccentLine.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(palette.sceneAccentLine)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (msg.speakerName.isNotBlank()) {
                        "🎬 导演引导 · ${msg.speakerName}"
                    } else {
                        "🎬 导演引导"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun RoleplaySpeechCard(
    msg: RoleplayMessageDto,
    avatarUrl: String?,
    speakerAccent: Color
) {
    val palette = LocalInkAndKinPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PersonaAvatar(
            avatarUrl = avatarUrl,
            name = msg.speakerName.ifBlank { "角" },
            sizeDp = 36
        )
        Surface(
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            color = palette.cardBg,
            border = BorderStroke(0.8.dp, palette.cardBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = msg.speakerName.ifBlank { "角色" },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = speakerAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!msg.innerThought.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.pageBg.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(speakerAccent.copy(alpha = 0.55f))
                            )
                            Text(
                                text = "内心独白：${msg.innerThought}",
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = palette.narrationText,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 9.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
