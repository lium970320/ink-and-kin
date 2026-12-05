package com.inkandkin.lanchat.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.inkandkin.lanchat.data.UrlResolver
import com.inkandkin.lanchat.media.RecordedVoicePayload
import com.inkandkin.lanchat.media.VoicePlayerManager
import com.inkandkin.lanchat.media.VoiceRecorderManager
import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.ConnectionState
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.ScenesResponseDto
import com.inkandkin.lanchat.model.SendStatus
import com.inkandkin.lanchat.ui.ChatDisplayPart
import com.inkandkin.lanchat.ui.ChatLane
import com.inkandkin.lanchat.ui.ChatPartKind
import com.inkandkin.lanchat.ui.ChatRevealQueue
import com.inkandkin.lanchat.ui.InkAndKinUiState
import com.inkandkin.lanchat.ui.MAX_CHAT_DELETE_MESSAGES
import com.inkandkin.lanchat.ui.chatDeletePlan
import com.inkandkin.lanchat.ui.components.ChatDeleteConfirmation
import com.inkandkin.lanchat.ui.components.ChatMessageSelectionFrame
import com.inkandkin.lanchat.ui.components.ChatSelectionHeader
import com.inkandkin.lanchat.ui.components.ChatSelectionActions
import com.inkandkin.lanchat.ui.components.ThemeCanvasDecoration
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    persona: PersonaSummaryDto,
    state: InkAndKinUiState,
    voicePlayer: VoicePlayerManager,
    onBack: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenSceneMemory: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendText: (String) -> Unit,
    onSendVoice: (RecordedVoicePayload) -> Unit,
    onPickImage: (Uri) -> Unit,
    onRetryMessage: (ChatMessageItem) -> Unit,
    onUserTyping: () -> Unit,
    onStopTurn: () -> Unit,
    onSetReplyTarget: (MobileMessageDto?) -> Unit,
    onDeleteMessages: (Int?, List<Long>) -> Unit,
    onLoadOlder: () -> Unit,
    onOpenScenePicker: () -> Unit,
    onSwitchScene: (Int?, String?) -> Unit,
    onResetSegment: () -> Unit,
    onShowHint: (String) -> Unit,
    onReconnect: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalInkAndKinPalette.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val personaId = persona.id
    val messages = state.messagesByPersona[personaId].orEmpty()
    val hasMore = state.hasMoreByPersona[personaId] == true
    val isLoadingInitial = state.isLoadingMessagesFor(personaId) && messages.isEmpty()
    val isLoadingOlder = state.isLoadingOlderFor(personaId)
    val isTyping = state.typingByPersona[personaId] == true
    val activeSceneId = state.activeSceneIdByPersona.getOrDefault(personaId, persona.activeSceneId)
    val activeSceneTitle = state.activeSceneTitleByPersona.getOrDefault(personaId, persona.activeSceneTitle)
    val historyRevision = state.historyRevisionByPersona[personaId] ?: 0
    val instantDisplayIds = state.instantDisplayMessageIdsByPersona[personaId].orEmpty()
    val personaScenesState = state.scenesByPersona[personaId]
    var selectionMode by rememberSaveable(state.sessionActivation, personaId, activeSceneId, historyRevision) { mutableStateOf(false) }
    var selectedArray by rememberSaveable(state.sessionActivation, personaId, activeSceneId, historyRevision) { mutableStateOf(longArrayOf()) }
    var pendingDeleteArray by rememberSaveable(state.sessionActivation, personaId, activeSceneId, historyRevision) { mutableStateOf<LongArray?>(null) }
    val selectedIds = selectedArray.toSet()
    val deletion = state.messageDeletionByPersona[personaId]
    val deleting = deletion?.isDeleting == true
    val availablePlan = remember(messages, personaId, activeSceneId) {
        chatDeletePlan(messages, messages.map { it.id }.toSet(), personaId, activeSceneId)
    }
    val availableIds = availablePlan.messageIds.toSet()
    val availableGroups = remember(availablePlan) { availablePlan.groups.associateBy { it.id } }
    val selectionPlan = remember(availablePlan, selectedIds) {
        availablePlan.copy(groups = availablePlan.groups.filter { it.id in selectedIds })
    }
    val pendingDeleteIds = pendingDeleteArray?.toSet()
    val confirmationPlan = pendingDeleteIds?.let { ids ->
        availablePlan.copy(groups = availablePlan.groups.filter { it.id in ids })
    }
    fun finishSelection() {
        if (!deleting) { selectionMode = false; selectedArray = longArrayOf(); pendingDeleteArray = null }
    }
    fun toggleSelection(id: Long) {
        if (deleting || id !in availableIds) return
        if (id !in selectedIds && selectedIds.size >= MAX_CHAT_DELETE_MESSAGES) {
            onShowHint("每次最多选择 $MAX_CHAT_DELETE_MESSAGES 条消息。")
            return
        }
        selectedArray = (if (id in selectedIds) selectedIds - id else selectedIds + id).toLongArray()
    }
    BackHandler {
        when {
            deleting -> Unit
            pendingDeleteArray != null -> pendingDeleteArray = null
            selectionMode -> finishSelection()
            else -> onBack()
        }
    }
    LaunchedEffect(availableIds) {
        val retained = selectedArray.toSet().intersect(availableIds)
        if (selectedArray.isNotEmpty() && retained.isEmpty()) selectionMode = false
        selectedArray = retained.toLongArray()
        if (pendingDeleteArray?.none { it in availableIds } == true) pendingDeleteArray = null
    }
    LaunchedEffect(selectionMode, pendingDeleteArray != null) {
        if (selectionMode || pendingDeleteArray != null) focusManager.clearFocus()
    }
    if (confirmationPlan != null && confirmationPlan.messageCount > 0) {
        ChatDeleteConfirmation(confirmationPlan,
            sceneTitle = if (activeSceneId == null) null else activeSceneTitle ?: "当前场景",
            busy = deleting,
            error = deletion?.takeIf { it.sceneId == activeSceneId && it.messageIds == pendingDeleteIds }?.error,
            onDismiss = { pendingDeleteArray = null },
            onConfirm = { onDeleteMessages(activeSceneId, confirmationPlan.messageIds) })
    }

    // 前台使用轻快自然的展示节奏，后台/补拉消息立即落定绝不慢弹
    val presentation = remember(state.sessionActivation, personaId, activeSceneId, historyRevision) {
        ChatRevealQueue(
            pacingBaseMs = 210L,
            pacingPerCharMs = 7L,
            pacingMinMs = 240L,
            pacingMaxMs = 540L
        )
    }
    var displayParts by remember(presentation) { mutableStateOf<List<ChatDisplayPart>>(emptyList()) }
    var hasQueuedParts by remember(presentation) { mutableStateOf(false) }
    val historyReady = !state.isLoadingMessagesFor(personaId)

    val listState = remember(presentation) { LazyListState() }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var initialPositioned by remember(presentation) { mutableStateOf(false) }
    var syncedAfterHistoryReady by remember(presentation) { mutableStateOf(false) }
    var isProgrammaticScroll by remember(presentation) { mutableStateOf(false) }
    var userDetachedFromBottom by remember(presentation) { mutableStateOf(false) }
    var unreadBelowCount by remember(presentation) { mutableIntStateOf(0) }
    var lastObservedBottomKey by remember(presentation) { mutableStateOf<String?>(null) }
    var lastObservedUserKey by remember(presentation) { mutableStateOf<String?>(null) }
    var pendingOlderAnchor by remember(presentation) { mutableStateOf<Pair<String, Int>?>(null) }

    val bottomThresholdPx = with(density) { 64.dp.toPx() }
    val isAtBottom by remember(listState, bottomThresholdPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) {
                true
            } else {
                val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
                last.index >= total - 1 && (last.offset + last.size) <= info.viewportEndOffset + bottomThresholdPx
            }
        }
    }

    suspend fun scrollToBottomImmediate(targetIndex: Int) {
        val safeTarget = targetIndex.coerceAtLeast(0)
        isProgrammaticScroll = true
        try {
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > safeTarget }
            listState.scrollToItem(safeTarget)
            withFrameNanos { }
            if (listState.layoutInfo.totalItemsCount > safeTarget) {
                listState.scrollToItem(safeTarget)
            }
        } finally {
            isProgrammaticScroll = false
        }
    }

    suspend fun animateScrollToBottom(targetIndex: Int) {
        val safeTarget = targetIndex.coerceAtLeast(0)
        isProgrammaticScroll = true
        try {
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > safeTarget }
            listState.animateScrollToItem(safeTarget)
        } finally {
            isProgrammaticScroll = false
        }
    }

    // 仅追踪用户手动上滑脱离底部与滑回底部，屏蔽程序自动滚底造成的误判
    LaunchedEffect(isUserDragging, isAtBottom) {
        if (isAtBottom) {
            userDetachedFromBottom = false
            unreadBelowCount = 0
        } else if (isUserDragging) {
            userDetachedFromBottom = true
        }
    }

    // 应用切至后台时瞬间落定所有未展示完的段落，切回前台立即可见不再慢弹
    LaunchedEffect(presentation, state.isInForeground) {
        if (!state.isInForeground && presentation.hasPending()) {
            presentation.flushAll()
            displayParts = presentation.visible()
            hasQueuedParts = false
        }
    }

    // 驱动队列更新与前台柔和逐段呈现
    LaunchedEffect(presentation, messages, historyReady, instantDisplayIds, state.isInForeground, selectionMode, pendingDeleteArray != null) {
        val flushNow = !state.isInForeground || selectionMode || pendingDeleteArray != null
        presentation.update(
            items = messages,
            historyReady = historyReady,
            immediateIds = instantDisplayIds,
            flushImmediate = flushNow
        )
        displayParts = presentation.visible()
        hasQueuedParts = presentation.hasPending()
        while (presentation.hasPending()) {
            if (!state.isInForeground) {
                presentation.flushAll()
                displayParts = presentation.visible()
                hasQueuedParts = false
                break
            }
            val wait = presentation.waitMillis(SystemClock.elapsedRealtime())
            if (wait > 0L) delay(wait)
            val allowAnim = isAtBottom && !userDetachedFromBottom
            if (!allowAnim) presentation.dropPendingAnimations()
            presentation.revealNext(SystemClock.elapsedRealtime(), grantAnimation = allowAnim)
            displayParts = presentation.visible()
            hasQueuedParts = presentation.hasPending()
        }
    }

    // 底部锚点索引：hasMore 头部(0或1) + displayParts.size
    val bottomAnchorIndex = displayParts.size + if (hasMore) 1 else 0
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    // 加载更早历史后无缝恢复阅读锚点，不跳顶也不滚底
    LaunchedEffect(displayParts.firstOrNull()?.key, displayParts.size) {
        val anchor = pendingOlderAnchor ?: return@LaunchedEffect
        val (anchorKey, anchorOffset) = anchor
        val foundIdx = displayParts.indexOfFirst { it.key == anchorKey }
        if (foundIdx >= 0) {
            val headerOffset = if (hasMore) 1 else 0
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(foundIdx + headerOffset, anchorOffset)
            } finally {
                isProgrammaticScroll = false
            }
            pendingOlderAnchor = null
        }
    }

    // 固定本次组合的消息快照；分批补拉期间，协程启动时的状态可能已经更新。
    val scrollParts = displayParts
    // 智能贴底控制：首次进入及首轮历史加载完必定位到最底部；用户手动上滑翻看历史绝不强拉
    LaunchedEffect(presentation, scrollParts.lastOrNull()?.key, scrollParts.size, hasMore, historyReady) {
        if (scrollParts.isEmpty() || pendingOlderAnchor != null) return@LaunchedEffect
        val latestPart = scrollParts.last()
        val latestKey = latestPart.key
        val latestUserKey = scrollParts.lastOrNull { it.source.dto.isUser }?.key

        if (!initialPositioned) {
            scrollToBottomImmediate(bottomAnchorIndex)
            initialPositioned = true
            if (historyReady) syncedAfterHistoryReady = true
            userDetachedFromBottom = false
            unreadBelowCount = 0
            lastObservedBottomKey = latestKey
            lastObservedUserKey = latestUserKey
            return@LaunchedEffect
        }

        // 先展示本地缓存后网络历史首次返回：若用户未主动上滑，重新对齐到最新最底部
        if (historyReady && !syncedAfterHistoryReady) {
            if (!userDetachedFromBottom) {
                scrollToBottomImmediate(bottomAnchorIndex)
                unreadBelowCount = 0
            }
            syncedAfterHistoryReady = true
            lastObservedBottomKey = latestKey
            if (latestUserKey != null) lastObservedUserKey = latestUserKey
            return@LaunchedEffect
        }

        val isNewBottomPart = latestKey != lastObservedBottomKey
        val isNewUserSend = latestUserKey != null && latestUserKey != lastObservedUserKey && latestPart.source.dto.isUser
        if (!isNewBottomPart) return@LaunchedEffect

        if (isNewUserSend) {
            userDetachedFromBottom = false
            unreadBelowCount = 0
            animateScrollToBottom(bottomAnchorIndex)
        } else if (!selectionMode && pendingDeleteArray == null && !userDetachedFromBottom && !isUserDragging) {
            // 新消息插入后，旧的底部已不再是列表底部；按用户是否主动离开判断跟随。
            animateScrollToBottom(bottomAnchorIndex)
        } else {
            unreadBelowCount = (unreadBelowCount + 1).coerceAtMost(99)
        }
        // 滚动完成后才确认这一批，避免重组取消动画后误以为已经跟随到最新位置。
        lastObservedBottomKey = latestKey
        if (latestUserKey != null) lastObservedUserKey = latestUserKey
    }

    // 软键盘弹起时同步补偿滚动：键盘高度每增一像素，聊天内容跟手上移，确保最新消息始终完整可见
    var prevImeBottomPx by remember(presentation) { mutableIntStateOf(0) }
    LaunchedEffect(imeBottomPx) {
        val delta = imeBottomPx - prevImeBottomPx
        prevImeBottomPx = imeBottomPx
        if (delta > 0 && displayParts.isNotEmpty() && !userDetachedFromBottom) {
            isProgrammaticScroll = true
            try {
                listState.scrollBy(delta.toFloat())
                withFrameNanos { }
                if (listState.layoutInfo.totalItemsCount > bottomAnchorIndex) {
                    listState.scrollToItem(bottomAnchorIndex)
                }
                delay(65L)
                if (!userDetachedFromBottom && !isAtBottom && listState.layoutInfo.totalItemsCount > bottomAnchorIndex) {
                    listState.scrollToItem(bottomAnchorIndex)
                }
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    val playingMsgId by voicePlayer.playingMessageId.collectAsState()
    val bufferingMsgId by voicePlayer.bufferingMessageId.collectAsState()

    val recorder = remember { VoiceRecorderManager(context) }
    val isRecording by recorder.isRecording.collectAsState()
    val recordAmplitude by recorder.amplitude.collectAsState()
    val recordElapsedSec by recorder.elapsedSeconds.collectAsState()
    var isSlideCanceling by remember { mutableStateOf(false) }

    DisposableEffect(personaId) {
        onDispose {
            recorder.release()
        }
    }

    var inputText by rememberSaveable(personaId) { mutableStateOf("") }
    var voiceInputMode by rememberSaveable(personaId) { mutableStateOf(false) }
    var showSceneSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickImage(uri)
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onShowHint("麦克风已授权，请按住说话")
        } else {
            onShowHint("需要麦克风权限才能发送语音消息")
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("新开本段对话？") },
            text = { Text("将开启一段全新的对话上下文，历史记录仍安全保留在台式机中。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetSegment()
                    }
                ) {
                    Text("确认新开")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showSceneSheet) {
        ScenePickerBottomSheet(
            scenesState = personaScenesState,
            isLoading = state.isLoadingScenes,
            currentSceneId = activeSceneId,
            onDismiss = { showSceneSheet = false },
            onSelectDaily = {
                showSceneSheet = false
                onSwitchScene(null, null)
            },
            onSelectScene = { id, title ->
                showSceneSheet = false
                onSwitchScene(id, title)
            }
        )
    }

    if (previewImageUrl != null) {
        FullscreenImageDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    // 主题定制三段氛围光晕画布
    val ambientGlow = Brush.verticalGradient(
        0.0f to palette.canvasTopGlow,
        0.26f to palette.pageBg,
        1.0f to palette.canvasBottomTint
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientGlow)
    ) {
        // 每套主题专属轻量矢量氛围装饰层（气泡/手账格/海浪/孟菲斯几何/花瓣/流云）
        ThemeCanvasDecoration(
            palette = palette,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. 精致静奢顶栏（含微光连接态与优雅呼吸打字提示）
            if (selectionMode) ChatSelectionHeader(selectionPlan.messageCount, ::finishSelection)
            else ChatTopBar(
                baseUrl = state.baseUrl,
                persona = persona,
                connectionState = state.connectionState,
                isTyping = isTyping || hasQueuedParts,
                activeSceneTitle = activeSceneTitle,
                onBack = onBack,
                onClickScene = {
                    onOpenScenePicker()
                    showSceneSheet = true
                },
                onOpenWorkbench = onOpenWorkbench,
                onOpenSettings = onOpenSettings
            )

            // 非在线时在顶栏下方轻柔滑出细提示条，在线时完全隐身零干扰
            AnimatedVisibility(
                visible = state.connectionState != ConnectionState.CONNECTED,
                enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 360f)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 360f)) + fadeOut()
            ) {
                ConnectionNoticeBar(
                    connectionState = state.connectionState,
                    onReconnect = onReconnect,
                    onOpenSettings = onOpenSettings
                )
            }

            // 2. 消息流主体
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isLoadingInitial) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PersonaAvatar(
                                avatarUrl = UrlResolver.resolveMediaUrl(state.baseUrl, persona.avatarUrl),
                                name = persona.name,
                                sizeDp = 64
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "与 ${persona.name} 直连就绪",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (!activeSceneTitle.isNullOrBlank()) {
                                    "当前剧场：$activeSceneTitle"
                                } else {
                                    "说点什么吧，或点下方「拍一张」看看此刻状态"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.subtleText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        if (hasMore) {
                            item(key = "load_older_header") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp, bottom = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingOlder) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = palette.cardBg.copy(alpha = 0.85f),
                                            border = BorderStroke(0.7.dp, palette.cardBorder),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    // 锚定当前屏幕首可见消息，拉回旧历史后无缝保持原位
                                                    val firstIdx = listState.firstVisibleItemIndex - 1
                                                    val anchorPart = displayParts.getOrNull(firstIdx.coerceAtLeast(0))
                                                    if (anchorPart != null) {
                                                        pendingOlderAnchor = anchorPart.key to listState.firstVisibleItemScrollOffset
                                                    }
                                                    onLoadOlder()
                                                }
                                        ) {
                                            Text(
                                                text = "加载更早的对话",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.subtleText,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(displayParts, key = { _, p -> p.key }) { index, part ->
                            val item = part.source
                            val prevPart = displayParts.getOrNull(index - 1)
                            val sameSourceAsPrev = prevPart != null && prevPart.source.id == item.id
                            val isContinuousDialogue = part.isDialogueContinuation(prevPart)

                            val showTimeDivider = shouldShowTimeDivider(
                                prev = prevPart?.source,
                                current = item,
                                isFirstPartOfMessage = part.index == 0
                            )

                            val topGap = when {
                                index == 0 -> 0.dp
                                showTimeDivider -> 14.dp
                                isContinuousDialogue -> 5.dp
                                sameSourceAsPrev -> 8.dp
                                prevPart?.source?.dto?.isUser == item.dto.isUser -> 10.dp
                                else -> 14.dp
                            }

                            val animateEntry = remember(presentation, part.key) {
                                presentation.claimAnimation(part.key)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = topGap)
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = spring(
                                            dampingRatio = 0.90f,
                                            stiffness = 380f
                                        )
                                    )
                            ) {
                                if (showTimeDivider) {
                                    val label = formatChatDividerTime(item.dto.createdAt, item.createdLocalEpochMs)
                                    if (label.isNotEmpty()) {
                                        ChatTimeDivider(label = label)
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                }

                                ChatMessageSelectionFrame(
                                    selectionMode = selectionMode,
                                    selected = item.id in selectedIds || item.id in pendingDeleteIds.orEmpty(),
                                    selectable = item.id in availableIds, busy = deleting,
                                    partIndex = part.index,
                                    bubbleCount = availableGroups[item.id]?.bubbleCount ?: 1,
                                    onToggle = { toggleSelection(item.id) }
                                ) { MessageRow(
                                    baseUrl = state.baseUrl,
                                    persona = persona,
                                    item = item,
                                    displayPart = part,
                                    sceneUserFallback = state.user?.displayName,
                                    showSpeakerHeader = !isContinuousDialogue,
                                    animateEntry = animateEntry,
                                    isPlayingVoice = playingMsgId == item.id,
                                    isBufferingVoice = bufferingMsgId == item.id,
                                    onToggleVoice = { resolvedAudioUrl ->
                                        voicePlayer.togglePlay(item.id, resolvedAudioUrl)
                                    },
                                    onClickImage = { imgUrl ->
                                        previewImageUrl = imgUrl
                                    },
                                    onQuoteMessage = { dto ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSetReplyTarget(dto)
                                    },
                                    onCopiedToast = {
                                        onShowHint("已复制消息文本")
                                    },
                                    onRetry = { onRetryMessage(item) },
                                    selectionMode = selectionMode,
                                    selectionEnabled = !deleting && item.id in availableIds,
                                    onToggleSelection = { toggleSelection(item.id) },
                                    onRequestDelete = { pendingDeleteArray = longArrayOf(item.id) },
                                    onEnterSelection = {
                                        selectionMode = true
                                        selectedArray = longArrayOf(item.id)
                                    }
                                ) }
                            }
                        }

                        item(key = "chat_bottom_anchor") {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                // 向上翻看历史时的优雅悬浮胶囊：「↓ N 条新消息」或「↓ 回到最新」
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isAtBottom && displayParts.isNotEmpty(),
                    enter = fadeIn(tween(180)) + slideInVertically(
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f),
                        initialOffsetY = { it / 2 }
                    ),
                    exit = fadeOut(tween(140)) + slideOutVertically(
                        animationSpec = tween(140),
                        targetOffsetY = { it / 2 }
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (unreadBelowCount > 0) MaterialTheme.colorScheme.primary else palette.cardBg,
                        border = if (unreadBelowCount > 0) null else BorderStroke(0.8.dp, palette.cardBorder),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                userDetachedFromBottom = false
                                unreadBelowCount = 0
                                scope.launch {
                                    animateScrollToBottom(bottomAnchorIndex)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "回到最新消息",
                                tint = if (unreadBelowCount > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (unreadBelowCount > 0) "$unreadBelowCount 条新消息" else "回到底部",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (unreadBelowCount > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 3. 精简清爽的静奢底部输入区（移除与顶栏重复的场景/工作台按钮，显著扩大阅读视野）
            if (selectionMode) ChatSelectionActions(selectionPlan.messageCount, deleting,
                onDelete = { pendingDeleteArray = selectionPlan.messageIds.toLongArray() })
            else Surface(
                color = palette.barBg,
                shadowElevation = 3.dp,
                border = BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(top = 6.dp, bottom = 8.dp)
                ) {
                    // 引用回复条
                    AnimatedVisibility(visible = state.replyingToMessage != null) {
                        val replyTarget = state.replyingToMessage
                        if (replyTarget != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.pageBg,
                                border = BorderStroke(0.7.dp, palette.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Reply,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = buildString {
                                            append(if (replyTarget.isUser) "引用我的消息：" else "引用 ${persona.name}：")
                                            append(
                                                when {
                                                    replyTarget.isVoice -> "[语音消息]"
                                                    replyTarget.isImage -> "[图片]"
                                                    else -> replyTarget.content.replace('\n', ' ')
                                                }
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.narrationText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onSetReplyTarget(null) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "取消引用",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 精炼快捷行：仅留最直接聊天动作，动态浮现“停止回复”和“展开全部”
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            QuickActionChip(
                                icon = Icons.Outlined.AutoStories,
                                label = "剧本记忆",
                                onClick = onOpenSceneMemory
                            )
                        }
                        item {
                            QuickActionChip(
                                icon = Icons.Outlined.CameraAlt,
                                label = "拍一张",
                                onClick = { onSendText("/p") }
                            )
                        }
                        item {
                            QuickActionChip(
                                icon = Icons.Outlined.RestartAlt,
                                label = "新开本段",
                                onClick = { showResetConfirm = true }
                            )
                        }
                        if (isTyping) {
                            item {
                                QuickActionChip(
                                    icon = Icons.Outlined.StopCircle,
                                    label = "停止回复",
                                    dangerHighlight = true,
                                    onClick = onStopTurn
                                )
                            }
                        }
                        if (hasQueuedParts && !isTyping) {
                            item {
                                QuickActionChip(
                                    icon = Icons.Outlined.FastForward,
                                    label = "展开全部",
                                    highlighted = true,
                                    onClick = {
                                        presentation.flushAll()
                                        displayParts = presentation.visible()
                                        hasQueuedParts = false
                                    }
                                )
                            }
                        }
                    }

                    // 主输入控制行
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = { voiceInputMode = !voiceInputMode },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = if (voiceInputMode) Icons.Outlined.Keyboard else Icons.Outlined.Mic,
                                contentDescription = if (voiceInputMode) "切换键盘" else "切换语音",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (voiceInputMode) {
                            val cancelThresholdPx = with(density) { 64.dp.toPx() }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = when {
                                    isRecording && isSlideCanceling -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                    isRecording -> MaterialTheme.colorScheme.primaryContainer
                                    else -> palette.pageBg
                                },
                                border = BorderStroke(
                                    width = if (isRecording) 1.dp else 0.8.dp,
                                    color = when {
                                        isRecording && isSlideCanceling -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                        isRecording -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        else -> palette.cardBorder
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .pointerInput(personaId) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!hasPerm) {
                                                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                return@awaitEachGesture
                                            }

                                            voicePlayer.stopAll()
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isSlideCanceling = false
                                            val started = recorder.startRecording()
                                            if (!started) {
                                                onShowHint("无法启动麦克风录音")
                                                return@awaitEachGesture
                                            }

                                            val startY = down.position.y
                                            var completedNormally = false
                                            try {
                                                var pointerActive = true
                                                while (pointerActive) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: event.changes.firstOrNull()
                                                    if (change == null || !change.pressed) {
                                                        pointerActive = false
                                                    } else {
                                                        val dy = change.position.y - startY
                                                        val nextCanceling = dy < -cancelThresholdPx
                                                        if (nextCanceling != isSlideCanceling) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                        isSlideCanceling = nextCanceling
                                                        change.consume()
                                                    }
                                                }

                                                val canceledByGesture = isSlideCanceling
                                                isSlideCanceling = false
                                                completedNormally = true
                                                if (canceledByGesture) {
                                                    recorder.cancelRecording()
                                                    onShowHint("已取消发送语音")
                                                } else {
                                                    scope.launch {
                                                        recorder.stopAndEncode()
                                                            .onSuccess { clip -> onSendVoice(clip) }
                                                            .onFailure { err ->
                                                                onShowHint(err.message ?: "说话时间太短")
                                                            }
                                                    }
                                                }
                                            } finally {
                                                if (!completedNormally) {
                                                    isSlideCanceling = false
                                                    recorder.cancelRecording()
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when {
                                            isRecording && isSlideCanceling -> "松开手指，取消发送"
                                            isRecording -> "松开发送 · 上滑取消"
                                            else -> "按住 说话"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSlideCanceling) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        } else {
                            // 温润无生硬外框的药丸输入容器
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = palette.pageBg,
                                border = BorderStroke(0.8.dp, palette.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 15.dp, vertical = 11.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = "发消息给 ${persona.name}…",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.subtleText
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { next ->
                                            inputText = next
                                            if (next.isNotBlank()) {
                                                onUserTyping()
                                            }
                                        },
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        maxLines = 5,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = "选择图片发送",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val canSend = !voiceInputMode && inputText.trim().isNotEmpty()
                        AnimatedVisibility(
                            visible = canSend,
                            enter = scaleIn(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
                                initialScale = 0.72f
                            ) + fadeIn(tween(140)),
                            exit = scaleOut(
                                animationSpec = tween(120),
                                targetScale = 0.72f
                            ) + fadeOut(tween(120))
                        ) {
                            val sendBrush = Brush.linearGradient(
                                colors = listOf(palette.sendButtonStart, palette.sendButtonEnd)
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                shadowElevation = 2.5.dp,
                                modifier = Modifier
                                    .padding(start = 2.dp, end = 2.dp, bottom = 2.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(sendBrush)
                                    .clickable {
                                        val toSend = inputText
                                        inputText = ""
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSendText(toSend)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = "发送",
                                        tint = palette.sendButtonContent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 录音中央实时声波浮层
        if (isRecording) {
            VoiceRecordingOverlay(
                amplitude = recordAmplitude,
                elapsedSeconds = recordElapsedSec,
                isCancelState = isSlideCanceling,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun ChatTopBar(
    baseUrl: String,
    persona: PersonaSummaryDto,
    connectionState: ConnectionState,
    isTyping: Boolean,
    activeSceneTitle: String?,
    onBack: () -> Unit,
    onClickScene: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val avatarUrl = UrlResolver.resolveMediaUrl(baseUrl, persona.avatarUrl)
    val statusDotColor = when (connectionState) {
        ConnectionState.CONNECTED -> palette.onlineDot
        ConnectionState.CONNECTING -> palette.warningDot
        ConnectionState.DISCONNECTED, ConnectionState.AUTH_EXPIRED -> MaterialTheme.colorScheme.error
    }

    Surface(
        color = palette.barBg,
        shadowElevation = 0.8.dp,
        border = if (palette.ribbonColors.size >= 2) null else BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回角色列表"
                    )
                }

                Box(modifier = Modifier.size(39.dp)) {
                    PersonaAvatar(
                        avatarUrl = avatarUrl,
                        name = persona.name,
                        sizeDp = 38
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                            .border(1.6.dp, palette.barBg, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClickScene)
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = persona.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isTyping) {
                        TypingDotsLabel()
                    } else {
                        val subtitle = when {
                            !activeSceneTitle.isNullOrBlank() -> "剧场 · $activeSceneTitle"
                            !persona.emotionalState.isNullOrBlank() -> formatChatMoodLabel(persona.emotionalState)
                            !persona.scheduleSummary.isNullOrBlank() -> persona.scheduleSummary
                            else -> "局域网实时直连"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!activeSceneTitle.isNullOrBlank()) palette.accentSecondary else palette.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onClickScene) {
                    Icon(
                        imageVector = Icons.Outlined.AutoStories,
                        contentDescription = "切换剧场场景",
                        tint = if (!activeSceneTitle.isNullOrBlank()) {
                            palette.accentSecondary
                        } else {
                            palette.speakerNameColor.copy(alpha = 0.85f)
                        }
                    )
                }

                IconButton(onClick = onOpenWorkbench) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "陪伴工作台（记忆与诊断）",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "主题与连接设置",
                        tint = palette.accentSecondary
                    )
                }
            }

            // 青春多色拼色装饰丝带（每套活泼主题专属四色渐变）
            if (palette.ribbonColors.size >= 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.4.dp)
                        .background(Brush.horizontalGradient(palette.ribbonColors))
                )
            }
        }
    }
}

@Composable
private fun TypingDotsLabel() {
    val infinite = rememberInfiniteTransition(label = "typingDots")
    val a1 by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 0), RepeatMode.Reverse),
        label = "dot1"
    )
    val a2 by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 150), RepeatMode.Reverse),
        label = "dot2"
    )
    val a3 by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, delayMillis = 300), RepeatMode.Reverse),
        label = "dot3"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "正在输入",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(2.dp))
        listOf(a1, a2, a3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun ConnectionNoticeBar(
    connectionState: ConnectionState,
    onReconnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val isConnecting = connectionState == ConnectionState.CONNECTING
    val bg = if (isConnecting) {
        palette.warningDot.copy(alpha = 0.11f)
    } else {
        MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
    }
    val fg = if (isConnecting) palette.warningDot else MaterialTheme.colorScheme.error

    Surface(
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (connectionState == ConnectionState.AUTH_EXPIRED) onOpenSettings() else onReconnect()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = fg
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.WifiOff,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = when (connectionState) {
                        ConnectionState.CONNECTING -> "正在连接服务器…"
                        ConnectionState.AUTH_EXPIRED -> "配对凭证已失效，点击前往重新连接"
                        else -> "连接已断开，点击立即重连"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isConnecting) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "重试连接",
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatTimeDivider(label: String) {
    val palette = LocalInkAndKinPalette.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = palette.chipBg.copy(alpha = 0.78f),
            border = BorderStroke(0.5.dp, palette.chipContent.copy(alpha = 0.14f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = palette.chipContent.copy(alpha = 0.88f),
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.5.dp)
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    dangerHighlight: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val bgColor = when {
        dangerHighlight -> MaterialTheme.colorScheme.error.copy(alpha = 0.13f)
        highlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        else -> palette.pageBg
    }
    val borderColor = when {
        dangerHighlight -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> palette.cardBorder.copy(alpha = 0.9f)
    }
    val contentColor = when {
        !enabled -> palette.subtleText.copy(alpha = 0.45f)
        dangerHighlight -> MaterialTheme.colorScheme.error
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> palette.chipContent
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(0.6.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.5.dp)
            )
            Spacer(modifier = Modifier.width(4.5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    baseUrl: String,
    persona: PersonaSummaryDto,
    item: ChatMessageItem,
    displayPart: ChatDisplayPart,
    sceneUserFallback: String?,
    showSpeakerHeader: Boolean,
    animateEntry: Boolean,
    isPlayingVoice: Boolean,
    isBufferingVoice: Boolean,
    onToggleVoice: (String) -> Unit,
    onClickImage: (String) -> Unit,
    onQuoteMessage: (MobileMessageDto) -> Unit,
    onCopiedToast: () -> Unit,
    onRetry: () -> Unit,
    selectionMode: Boolean,
    selectionEnabled: Boolean,
    onToggleSelection: () -> Unit,
    onRequestDelete: () -> Unit,
    onEnterSelection: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val clipboard = LocalClipboardManager.current
    val dto = item.dto
    val isUser = dto.isUser
    val displayText = displayPart.text
    val isNarration = displayPart.kind == ChatPartKind.NARRATION
    val placement = displayPart.speakerPlacement(persona, sceneUserFallback)
    val isRight = placement.lane == ChatLane.RIGHT
    val isCentered = placement.lane == ChatLane.CENTER
    val speakerName = placement.name
    val showName = speakerName != null && (isRight || showSpeakerHeader)

    // 整行统一物理临界阻尼弹簧微浮现：无 0.88x 廉价缩放弹跳，无头像气泡割裂感
    val shouldAnimate = animateEntry && android.animation.ValueAnimator.areAnimatorsEnabled()
    var entered by remember(displayPart.key) { mutableStateOf(!shouldAnimate) }
    LaunchedEffect(displayPart.key) { entered = true }
    val alphaProgress by animateFloatAsState(
        targetValue = if (entered || !shouldAnimate) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "msgAlpha"
    )
    val liftProgress by animateFloatAsState(
        targetValue = if (entered || !shouldAnimate) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
        label = "msgLift"
    )
    val density = LocalDensity.current
    var showMenu by remember { mutableStateOf(false) }
    fun activate(action: () -> Unit) {
        if (selectionMode) { if (selectionEnabled) onToggleSelection() } else action()
    }
    fun openMenu() {
        if (selectionMode) { if (selectionEnabled) onToggleSelection() } else showMenu = true
    }

    val resolvedMediaUrl = item.localPreviewUri?.takeIf { it.isNotBlank() }
        ?: UrlResolver.resolveMediaUrl(baseUrl, dto.mediaUrl)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = alphaProgress
                translationY = with(density) { (if (isCentered) 9.dp else 7.dp).toPx() } * (1f - liftProgress)
            },
        horizontalAlignment = if (isRight) Alignment.End else if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isRight) Arrangement.End else if (isCentered) Arrangement.Center else Arrangement.Start,
            verticalAlignment = if (isUser && speakerName == null) Alignment.Bottom else Alignment.Top
        ) {
            if (placement.usePersonaAvatar) {
                if (showName) {
                    PersonaAvatar(
                        avatarUrl = UrlResolver.resolveMediaUrl(baseUrl, persona.avatarUrl),
                        name = persona.name,
                        sizeDp = 38
                    )
                } else {
                    Spacer(modifier = Modifier.width(38.dp))
                }
                Spacer(modifier = Modifier.width(9.dp))
            }

            // 用户发送中指示器
            if (isUser && item.sendStatus == SendStatus.SENDING) {
                Box(modifier = Modifier.padding(end = 7.dp, bottom = 9.dp)) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = palette.subtleText
                    )
                }
            }

            Box(modifier = if (isRight && speakerName != null) Modifier.weight(1f, fill = false) else Modifier) {
                Column(
                    modifier = Modifier.widthIn(max = if (isCentered && displayPart.kind != ChatPartKind.MEDIA) 520.dp else 292.dp),
                    horizontalAlignment = if (isRight && speakerName != null) Alignment.End else Alignment.Start
                ) {
                    if (showName && speakerName != null) {
                        Text(
                            text = speakerName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = palette.speakerNameColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 3.dp, end = 3.dp, bottom = 5.dp)
                        )
                    }

                    when {
                        // 1. 情绪表情包
                        dto.isSticker && !resolvedMediaUrl.isNullOrBlank() -> {
                            AsyncImage(
                                model = resolvedMediaUrl,
                                contentDescription = "情绪表情",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(132.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = { activate { onClickImage(resolvedMediaUrl) } },
                                        onLongClick = ::openMenu
                                    )
                            )
                        }

                        // 2. 图片 / 角色自拍气泡
                        dto.isImage && !resolvedMediaUrl.isNullOrBlank() -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isUser) palette.userBubbleBg else palette.assistantBubbleBg,
                                border = if (isUser) null else BorderStroke(0.7.dp, palette.assistantBubbleBorder),
                                shadowElevation = 0.8.dp,
                                modifier = Modifier
                                    .widthIn(max = 242.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .combinedClickable(
                                        onClick = { activate { onClickImage(resolvedMediaUrl) } },
                                        onLongClick = ::openMenu
                                    )
                            ) {
                                Column {
                                    Box {
                                        AsyncImage(
                                            model = resolvedMediaUrl,
                                            contentDescription = "照片",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 120.dp, max = 290.dp)
                                        )
                                        if (isUser && item.sendStatus == SendStatus.SENDING) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .background(Color.Black.copy(alpha = 0.28f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                    if (dto.content.isNotBlank()) {
                                        Text(
                                            text = dto.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isUser) palette.userBubbleText else palette.assistantBubbleText,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 3. 语音条气泡
                        dto.isVoice -> {
                            val dur = (dto.mediaDuration ?: 3).coerceAtLeast(1)
                            val bubbleWidth = (100 + (dur.coerceAtMost(35) * 3.5f).toInt()).dp
                            val corner = palette.bubbleCornerDp.dp
                            val tail = palette.bubbleTailDp.dp
                            val voiceShape = RoundedCornerShape(
                                topStart = corner,
                                topEnd = corner,
                                bottomStart = if (isUser) corner else tail,
                                bottomEnd = if (isUser) tail else corner
                            )
                            val voiceBubbleBrush = Brush.linearGradient(
                                colors = listOf(palette.userBubbleBg, palette.userBubbleEnd)
                            )
                            Surface(
                                shape = voiceShape,
                                color = if (isUser) Color.Transparent else palette.assistantBubbleBg,
                                border = if (isUser) null else BorderStroke(palette.assistantBorderWidthDp.dp, palette.assistantBubbleBorder),
                                shadowElevation = if (isUser) 1.4.dp else 0.7.dp,
                                modifier = Modifier
                                    .widthIn(min = bubbleWidth, max = 270.dp)
                                    .clip(voiceShape)
                                    .then(if (isUser) Modifier.background(voiceBubbleBrush) else Modifier)
                                    .combinedClickable(
                                        onClick = { activate {
                                            if (!resolvedMediaUrl.isNullOrBlank()) {
                                                onToggleVoice(resolvedMediaUrl)
                                            }
                                        } },
                                        onLongClick = ::openMenu
                                    )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                    ) {
                                        if (isBufferingVoice) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 1.8.dp,
                                                color = if (isUser) palette.userBubbleText else MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlayingVoice) Icons.Outlined.GraphicEq else Icons.AutoMirrored.Outlined.VolumeUp,
                                                contentDescription = "播放语音",
                                                tint = if (isUser) palette.userBubbleText else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${dur}″",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = if (isUser) palette.userBubbleText else palette.assistantBubbleText
                                        )
                                        if (isPlayingVoice) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "播放中",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isUser) palette.userBubbleText.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (dto.content.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = dto.content,
                                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 18.sp),
                                            color = if (isUser) {
                                                palette.userBubbleText.copy(alpha = 0.86f)
                                            } else {
                                                palette.narrationText
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 4. 文艺书页感旁白段（温润半透卡片 + 精致细暖线，告别沉重方框）
                        isCentered && displayPart.kind != ChatPartKind.MEDIA -> {
                            Surface(
                                shape = RoundedCornerShape(15.dp),
                                color = palette.scenePaperBg.copy(alpha = 0.86f),
                                border = BorderStroke(0.6.dp, palette.assistantBubbleBorder.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .widthIn(max = 504.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .combinedClickable(
                                        onClick = { activate {} },
                                        onLongClick = ::openMenu
                                    )
                            ) {
                                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 11.dp)
                                            .padding(start = 11.dp)
                                            .width(2.2.dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.sceneAccentLine.copy(alpha = 0.85f))
                                    )
                                    Column(modifier = Modifier.padding(start = 11.dp, end = 14.dp, top = 10.dp, bottom = 11.dp)) {
                                        Text(
                                            text = if (isNarration) "旁白" else "未署名台词",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = palette.sceneAccentLine,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                        if (displayPart.index == 0 && !item.quotedSummary.isNullOrBlank()) {
                                            QuotedSnippetBlock(
                                                text = item.quotedSummary,
                                                isInsideUserBubble = false
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                        }
                                        Text(
                                            text = displayText,
                                            color = palette.narrationText,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.2.sp,
                                                lineHeight = 23.5.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // 5. 主题定制造型与撞色文字气泡
                        else -> {
                            val corner = palette.bubbleCornerDp.dp
                            val tail = palette.bubbleTailDp.dp
                            val groupedTop = (palette.bubbleCornerDp / 2).coerceAtLeast(8).dp
                            val bubbleShape = RoundedCornerShape(
                                topStart = if (!isRight && !showSpeakerHeader) groupedTop else corner,
                                topEnd = corner,
                                bottomStart = if (isRight) corner else tail,
                                bottomEnd = if (isRight) tail else corner
                            )
                            val textBubbleBrush = Brush.linearGradient(
                                colors = listOf(palette.userBubbleBg, palette.userBubbleEnd)
                            )
                            Surface(
                                shape = bubbleShape,
                                color = if (isRight) Color.Transparent else palette.assistantBubbleBg,
                                border = if (isRight) null else BorderStroke(palette.assistantBorderWidthDp.dp, palette.assistantBubbleBorder),
                                shadowElevation = if (isRight) 1.6.dp else 0.75.dp,
                                modifier = Modifier
                                    .widthIn(max = 292.dp)
                                    .clip(bubbleShape)
                                    .then(if (isRight) Modifier.background(textBubbleBrush) else Modifier)
                                    .combinedClickable(
                                        onClick = { activate {} },
                                        onLongClick = ::openMenu
                                    )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.5.dp)) {
                                    if (displayPart.index == 0 && !item.quotedSummary.isNullOrBlank()) {
                                        QuotedSnippetBlock(
                                            text = item.quotedSummary,
                                            isInsideUserBubble = isRight
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    Text(
                                        text = displayText,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                                        color = if (isRight) palette.userBubbleText else palette.assistantBubbleText
                                    )
                                }
                            }
                        }
                    }
                }

                // 长按菜单
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (dto.content.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制文本") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.ContentCopy, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                clipboard.setText(AnnotatedString(dto.content))
                                onCopiedToast()
                            }
                        )
                    }
                    if (dto.id > 0L) {
                        DropdownMenuItem(
                            text = { Text("引用回复") },
                            leadingIcon = {
                                Icon(imageVector = Icons.AutoMirrored.Outlined.Reply, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onQuoteMessage(dto)
                            }
                        )
                        DropdownMenuItem(text = { Text("多选消息") }, enabled = selectionEnabled,
                            leadingIcon = { Icon(Icons.Outlined.Checklist, null) },
                            onClick = { showMenu = false; onEnterSelection() })
                        DropdownMenuItem(text = { Text("删除整条消息", color = MaterialTheme.colorScheme.error) },
                            enabled = selectionEnabled,
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { showMenu = false; onRequestDelete() })
                    }
                }
            }
            if (isRight && speakerName != null) {
                Spacer(modifier = Modifier.width(9.dp))
                PersonaAvatar(avatarUrl = null, name = speakerName, sizeDp = 38)
            }
        }

        // 用户发送失败时提供明确醒目、易点击的重试胶囊
        if (isUser && item.sendStatus == SendStatus.FAILED) {
            Spacer(modifier = Modifier.height(5.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.11f),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !selectionMode, onClick = onRetry)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = "点击重发",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(13.5.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "发送失败 · 点击重试",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private fun formatChatMoodLabel(raw: String): String = when (raw.lowercase()) {
    "warm" -> "心境 · 温柔"
    "happy" -> "心境 · 愉悦"
    "playful" -> "心境 · 俏皮"
    "nostalgic" -> "心境 · 怀旧"
    "melancholy" -> "心境 · 微澜"
    "distant" -> "心境 · 克制"
    else -> raw
}

private fun parseMessageEpochMs(iso: String?, fallback: Long): Long {
    if (!iso.isNullOrBlank()) {
        runCatching { return Instant.parse(iso).toEpochMilli() }
    }
    return fallback
}

private fun shouldShowTimeDivider(
    prev: ChatMessageItem?,
    current: ChatMessageItem,
    isFirstPartOfMessage: Boolean
): Boolean {
    if (!isFirstPartOfMessage) return false
    if (prev == null) return true
    if (prev.id == current.id) return false
    val prevMs = parseMessageEpochMs(prev.dto.createdAt, prev.createdLocalEpochMs)
    val currMs = parseMessageEpochMs(current.dto.createdAt, current.createdLocalEpochMs)
    // 待确认本地气泡紧跟服务端历史消息时，避免因两端时区偏移把“偏快的服务端时间”误判成新时间分隔
    if (current.id < 0L && prev.id > 0L) {
        return (currMs - prevMs) >= 10 * 60 * 1000L
    }
    return (currMs - prevMs) >= 10 * 60 * 1000L || (prevMs - currMs) >= 10 * 60 * 1000L
}

private fun formatChatDividerTime(iso: String?, fallbackMs: Long): String {
    return runCatching {
        val ms = parseMessageEpochMs(iso, fallbackMs)
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(ms).atZone(zone)
        val today = LocalDate.now(zone)
        when {
            zdt.toLocalDate() == today -> zdt.format(DateTimeFormatter.ofPattern("HH:mm"))
            zdt.toLocalDate() == today.minusDays(1) -> zdt.format(DateTimeFormatter.ofPattern("昨天 HH:mm"))
            zdt.year == today.year -> zdt.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
            else -> zdt.format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm"))
        }
    }.getOrDefault("")
}

@Composable
private fun QuotedSnippetBlock(
    text: String,
    isInsideUserBubble: Boolean
) {
    val palette = LocalInkAndKinPalette.current
    val bg = if (isInsideUserBubble) {
        Color.White.copy(alpha = 0.12f)
    } else {
        palette.chipBg.copy(alpha = 0.58f)
    }
    val fg = if (isInsideUserBubble) {
        palette.userBubbleText.copy(alpha = 0.86f)
    } else {
        palette.narrationText
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun VoiceRecordingOverlay(
    amplitude: Float,
    elapsedSeconds: Int,
    isCancelState: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xE6201D1A),
        shadowElevation = 8.dp,
        modifier = modifier.size(width = 182.dp, height = 158.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFFAF8F5)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(46.dp)
            ) {
                val weights = listOf(0.45f, 0.75f, 1.0f, 0.85f, 0.55f, 0.9f, 0.5f)
                weights.forEach { factor ->
                    val barH = (10f + 34f * (amplitude * factor).coerceIn(0.1f, 1f)).dp
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(barH)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isCancelState) Color(0xFFE57365) else MaterialTheme.colorScheme.primary
                            )
                    )
                }
            }

            Text(
                text = if (isCancelState) "松开手指，取消发送" else "手指上滑，取消发送",
                style = MaterialTheme.typography.labelMedium,
                color = if (isCancelState) Color(0xFFFF9A8D) else Color(0xFFD2C8BE)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScenePickerBottomSheet(
    scenesState: ScenesResponseDto?,
    isLoading: Boolean,
    currentSceneId: Int?,
    onDismiss: () -> Unit,
    onSelectDaily: () -> Unit,
    onSelectScene: (Int, String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.pageBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "选择对话与剧场模式",
                    style = MaterialTheme.typography.titleLarge
                )
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            val isPlainDaily = currentSceneId == null
            SceneOptionCard(
                title = "日常对话",
                subtitle = "自然轻快的即时聊天节奏，如同手机通讯软件面对面闲聊",
                selected = isPlainDaily,
                onClick = onSelectDaily
            )

            val scenes = scenesState?.scenes.orEmpty()
            if (scenes.isNotEmpty()) {
                HorizontalDivider(color = palette.cardBorder)
                Text(
                    text = "已创建的专属剧场",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.subtleText
                )
                scenes.forEach { scene ->
                    val metaLine = listOfNotNull(
                        scene.location?.takeIf { it.isNotBlank() },
                        scene.timeOfDay?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    val desc = buildString {
                        if (metaLine.isNotEmpty()) append(metaLine)
                        if (!scene.description.isNullOrBlank()) {
                            if (isNotEmpty()) append("\n")
                            append(scene.description)
                        }
                    }.ifBlank { "进入此剧场展开沉浸互动" }

                    SceneOptionCard(
                        title = scene.title,
                        subtitle = desc,
                        selected = currentSceneId == scene.id,
                        onClick = { onSelectScene(scene.id, scene.title) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SceneOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else palette.cardBg,
        border = BorderStroke(
            width = if (selected) 1.3.dp else 0.8.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else palette.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(lineHeight = 18.sp),
                    color = palette.narrationText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "当前选中",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun FullscreenImageDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = newScale
        offset = if (newScale <= 1.02f) {
            Offset.Zero
        } else {
            offset + panChange
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF20D0E10))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "大图预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
                    .transformable(state = transformState)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭大图",
                    tint = Color.White
                )
            }
        }
    }
}
