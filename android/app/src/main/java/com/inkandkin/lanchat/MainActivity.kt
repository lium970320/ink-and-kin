package com.inkandkin.lanchat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import java.io.File
import androidx.core.util.Consumer
import com.inkandkin.lanchat.data.UrlResolver
import com.inkandkin.lanchat.model.MainHubTab
import com.inkandkin.lanchat.service.NotificationHelper
import com.inkandkin.lanchat.ui.InAppBanner
import com.inkandkin.lanchat.ui.InkAndKinViewModel
import com.inkandkin.lanchat.ui.components.ChatWorkbenchSheet
import com.inkandkin.lanchat.ui.components.CreatePersonaSheet
import com.inkandkin.lanchat.ui.components.PersonaProfileEditorSheet
import com.inkandkin.lanchat.ui.components.QrScannerDialog
import com.inkandkin.lanchat.ui.components.SettingsBottomSheet
import com.inkandkin.lanchat.ui.screens.ChatScreen
import com.inkandkin.lanchat.ui.screens.DiaryAndAnalyticsScreen
import com.inkandkin.lanchat.ui.screens.PairingScreen
import com.inkandkin.lanchat.ui.screens.PersonaListScreen
import com.inkandkin.lanchat.ui.screens.SettingsHubScreen
import com.inkandkin.lanchat.ui.screens.TheaterAndRoleplayScreen
import com.inkandkin.lanchat.ui.theme.InkAndKinTheme
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import com.inkandkin.lanchat.ui.theme.resolveDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: InkAndKinViewModel by viewModels()

    private val installPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (packageManager.canRequestPackageInstalls()) viewModel.downloadAndInstallUpdate()
        else viewModel.reportInstallError("请允许此应用安装更新，再点击“继续安装”。")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            dispatchIncomingIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            val isDark = resolveDarkTheme(state.themeAppearance)
            val rootView = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, rootView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
            InkAndKinTheme(
                preset = state.themePreset,
                appearanceMode = state.themeAppearance,
                darkTheme = isDark
            ) {
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                LaunchedEffect(state.pendingInstallPath) {
                    val path = state.pendingInstallPath ?: return@LaunchedEffect
                    viewModel.consumeInstallRequest()
                    try {
                        if (!packageManager.canRequestPackageInstalls()) {
                            installPermissionLauncher.launch(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                android.net.Uri.parse("package:$packageName")))
                        } else {
                            val file = File(path)
                            check(file.isFile) { "已下载的安装包不存在，请重新下载。" }
                            val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.updates", file)
                            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        }
                    } catch (error: Exception) {
                        viewModel.reportInstallError(error.message ?: "无法打开系统安装界面，请重试。")
                    }
                }

                var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
                var showCreatePersonaSheet by rememberSaveable { mutableStateOf(false) }
                var editingPersonaId by rememberSaveable { mutableStateOf<Int?>(null) }
                var workbenchPersonaId by rememberSaveable { mutableStateOf<Int?>(null) }
                var workbenchOpenSceneMemory by rememberSaveable { mutableStateOf(false) }
                var showGlobalQrScanner by rememberSaveable { mutableStateOf(false) }
                var requestedNotifOnce by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(state.sessionActivation, state.isAuthenticated) {
                    showSettingsSheet = false
                    showCreatePersonaSheet = false
                    editingPersonaId = null
                    workbenchPersonaId = null
                    workbenchOpenSceneMemory = false
                }

                val showHint: (String) -> Unit = remember {
                    { hint ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(hint)
                        }
                    }
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ -> }

                // 监听运行期 singleTask 新到达的扫码 Deep Link 或系统通知点击
                DisposableEffect(Unit) {
                    val listener = Consumer<Intent> { newIntent ->
                        dispatchIncomingIntent(newIntent)
                    }
                    addOnNewIntentListener(listener)
                    onDispose {
                        removeOnNewIntentListener(listener)
                    }
                }

                // 首次配对成功后温和申请 Android 13+ 通知权限以支持后台主动问候提醒
                LaunchedEffect(state.isAuthenticated, state.keepAliveEnabled) {
                    if (state.isAuthenticated &&
                        state.keepAliveEnabled &&
                        !requestedNotifOnce &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            requestedNotifOnce = true
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                // 自动收起前台主动问候浮层
                LaunchedEffect(state.inAppBanner) {
                    if (state.inAppBanner != null) {
                        delay(5500L)
                        viewModel.dismissInAppBanner()
                    }
                }

                // 收集轻提示
                LaunchedEffect(Unit) {
                    viewModel.toastEvents.collect { msg ->
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                if (showGlobalQrScanner) {
                    QrScannerDialog(
                        onDismiss = { showGlobalQrScanner = false },
                        onResult = { raw ->
                            showGlobalQrScanner = false
                            viewModel.handleScannedQrText(raw)
                        },
                        onErrorHint = showHint
                    )
                }

                if (showCreatePersonaSheet && state.isAuthenticated) {
                    CreatePersonaSheet(
                        apiClient = viewModel.apiClient,
                        onDismiss = { showCreatePersonaSheet = false },
                        onCreated = { newId ->
                            showCreatePersonaSheet = false
                            viewModel.refreshPersonas(allowAutoEnter = false)
                            if (newId > 0) {
                                viewModel.openPersonaChat(newId)
                            }
                        },
                        onToast = showHint
                    )
                }

                if (editingPersonaId != null && state.isAuthenticated) {
                    val targetId = editingPersonaId!!
                    PersonaProfileEditorSheet(
                        personaId = targetId,
                        apiClient = viewModel.apiClient,
                        onDismiss = { editingPersonaId = null },
                        onSaved = {
                            editingPersonaId = null
                            viewModel.refreshPersonas(allowAutoEnter = false)
                        },
                        onDeleted = {
                            editingPersonaId = null
                            if (state.activePersonaId == targetId) {
                                viewModel.navigateBackToPersonaList()
                            } else {
                                viewModel.refreshPersonas(allowAutoEnter = false)
                            }
                        },
                        onToast = showHint
                    )
                }

                if (workbenchPersonaId != null && state.isAuthenticated) {
                    val targetPersona = state.personas.firstOrNull { it.id == workbenchPersonaId }
                    if (targetPersona != null) {
                        val activeSceneId = state.activeSceneIdByPersona.getOrDefault(
                            targetPersona.id,
                            targetPersona.activeSceneId
                        )
                        ChatWorkbenchSheet(
                            persona = targetPersona,
                            activeSceneId = activeSceneId,
                            apiClient = viewModel.apiClient,
                            onDismiss = { workbenchPersonaId = null },
                            onOpenPersonaEditor = { editingPersonaId = targetPersona.id },
                            onHistoryChanged = { viewModel.loadInitialOrSyncMessages(targetPersona.id) },
                            onSwitchScene = { sceneId, title -> viewModel.switchScene(targetPersona.id, sceneId, title) },
                            onPersonaChanged = { viewModel.refreshPersonas(allowAutoEnter = false) },
                            onToast = showHint,
                            openSceneMemory = workbenchOpenSceneMemory
                        )
                    } else {
                        workbenchPersonaId = null
                    }
                }

                val handleKeepAliveToggle: (Boolean) -> Unit = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    viewModel.setKeepAliveEnabled(enabled)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val currentScreenKey = when {
                        !state.isAuthenticated -> "pairing"
                        state.activePersona != null -> "chat_${state.sessionActivation}_${state.activePersona!!.id}"
                        else -> "hub_${state.sessionActivation}"
                    }

                    AnimatedContent(
                        targetState = currentScreenKey,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "mainScreenNav"
                    ) { screen ->
                        when {
                            screen == "pairing" -> {
                                PairingScreen(
                                    state = state,
                                    onUrlChange = viewModel::updatePairInputUrl,
                                    onCodeChange = viewModel::updatePairInputCode,
                                    onScanLan = viewModel::scanLanServers,
                                    onSelectServer = viewModel::selectDiscoveredServer,
                                    onSelectSavedServer = viewModel::selectSavedServer,
                                    onPingUrl = { viewModel.pingManualUrl() },
                                    onPairWithCode = { viewModel.pairWithCode() },
                                    onLoginWithPassword = { u, p ->
                                        viewModel.loginWithPassword(state.pairInputUrl, u, p)
                                    },
                                    onScannedQr = viewModel::handleScannedQrText,
                                    onShowHint = showHint
                                )
                            }

                            screen.startsWith("chat_") && state.activePersona != null -> {
                                val persona = state.activePersona!!
                                ChatScreen(
                                    persona = persona,
                                    state = state,
                                    voicePlayer = viewModel.voicePlayer,
                                    onBack = viewModel::navigateBackToPersonaList,
                                    onOpenWorkbench = { workbenchOpenSceneMemory = false; workbenchPersonaId = persona.id },
                                    onOpenSceneMemory = { workbenchOpenSceneMemory = true; workbenchPersonaId = persona.id },
                                    onOpenSettings = { showSettingsSheet = true },
                                    onSendText = { txt -> viewModel.sendText(persona.id, txt) },
                                    onSendVoice = { clip -> viewModel.sendRecordedVoice(persona.id, clip) },
                                    onPickImage = { uri -> viewModel.sendPickedImage(persona.id, uri) },
                                    onRetryMessage = { item -> viewModel.retryFailedMessage(persona.id, item) },
                                    onUserTyping = { viewModel.onUserInputTyping(persona.id) },
                                    onStopTurn = { viewModel.stopAssistantTurn(persona.id) },
                                    onSetReplyTarget = viewModel::setReplyTarget,
                                    onDeleteMessages = { sceneId, ids -> viewModel.deleteChatMessages(persona.id, sceneId, ids) },
                                    onLoadOlder = { viewModel.loadOlderMessages(persona.id) },
                                    onOpenScenePicker = { viewModel.loadScenes(persona.id) },
                                    onSwitchScene = { sid, stitle ->
                                        viewModel.switchScene(persona.id, sid, stitle)
                                    },
                                    onResetSegment = { viewModel.resetConversationSegment(persona.id) },
                                    onShowHint = showHint,
                                    onReconnect = viewModel::requestReconnect
                                )
                            }

                            else -> {
                                var isImmersiveStage by rememberSaveable { mutableStateOf(false) }
                                LaunchedEffect(state.activeMainTab) {
                                    if (state.activeMainTab != MainHubTab.THEATER) {
                                        isImmersiveStage = false
                                    }
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        AnimatedContent(
                                            targetState = state.activeMainTab,
                                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                                            label = "mainHubTabContent"
                                        ) { tab ->
                                            when (tab) {
                                                MainHubTab.LOBBY -> PersonaListScreen(
                                                    state = state,
                                                    onSelectPersona = viewModel::openPersonaChat,
                                                    onEditPersona = { editingPersonaId = it },
                                                    onCreatePersona = { showCreatePersonaSheet = true },
                                                    onOpenQrScanner = { showGlobalQrScanner = true },
                                                    onRefresh = { viewModel.refreshPersonas(allowAutoEnter = false) },
                                                    onOpenSettings = { viewModel.selectMainTab(MainHubTab.SETTINGS) }
                                                )

                                                MainHubTab.THEATER -> TheaterAndRoleplayScreen(
                                                    state = state,
                                                    apiClient = viewModel.apiClient,
                                                    onEnterSceneChat = { pid, sid, stitle ->
                                                        viewModel.enterSceneChat(pid, sid, stitle)
                                                    },
                                                    onToast = showHint,
                                                    onImmersiveStageChanged = { active ->
                                                        isImmersiveStage = active
                                                    }
                                                )

                                                MainHubTab.DIARY -> DiaryAndAnalyticsScreen(
                                                    state = state,
                                                    apiClient = viewModel.apiClient,
                                                    onToast = showHint
                                                )

                                                MainHubTab.SETTINGS -> SettingsHubScreen(
                                                    state = state,
                                                    apiClient = viewModel.apiClient,
                                                    onSelectProactiveMode = viewModel::updateProactiveTargetMode,
                                                    onSelectThemePreset = viewModel::setThemePreset,
                                                    onSelectThemeAppearance = viewModel::setThemeAppearance,
                                                    onScanLan = viewModel::scanLanServers,
                                                    onOpenQrScanner = { showGlobalQrScanner = true },
                                                    onSelectServer = viewModel::selectDiscoveredServer,
                                                    onSelectSavedServer = viewModel::selectSavedServer,
                                                    onAddServer = viewModel::openServerPicker,
                                                    onApplyManualUrl = viewModel::switchServerAtAddress,
                                                    onToggleKeepAlive = handleKeepAliveToggle,
                                                    onToggleAutoPlayVoice = viewModel::setAutoPlayVoice,
                                                    onCheckVersion = viewModel::checkAppVersion,
                                                    onDownloadUpdate = viewModel::downloadAndInstallUpdate,
                                                    onLogout = viewModel::logoutAndUnpair,
                                                    onToast = showHint
                                                )
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = !isImmersiveStage,
                                        enter = slideInVertically { it } + fadeIn(),
                                        exit = slideOutVertically { it } + fadeOut()
                                    ) {
                                        MainBottomNavBar(
                                            selectedTab = state.activeMainTab,
                                            onSelectTab = viewModel::selectMainTab
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 前台其他页面收到角色主动问候时的温润浮层卡片
                    AnimatedVisibility(
                        visible = state.inAppBanner != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        state.inAppBanner?.let { banner ->
                            InAppProactiveBanner(
                                banner = banner,
                                onClick = { viewModel.openPersonaChat(banner.personaId) },
                                onDismiss = viewModel::dismissInAppBanner
                            )
                        }
                    }

                    // 聊天页快捷连接与外观设置抽屉
                    if (showSettingsSheet && state.isAuthenticated) {
                        SettingsBottomSheet(
                            state = state,
                            onDismiss = { showSettingsSheet = false },
                            onSelectThemePreset = viewModel::setThemePreset,
                            onSelectThemeAppearance = viewModel::setThemeAppearance,
                            onSelectProactiveMode = viewModel::updateProactiveTargetMode,
                            onScanLan = viewModel::scanLanServers,
                            onSelectServer = {
                                showSettingsSheet = false
                                viewModel.selectDiscoveredServer(it)
                            },
                            onSelectSavedServer = {
                                showSettingsSheet = false
                                viewModel.selectSavedServer(it)
                            },
                            onAddServer = {
                                showSettingsSheet = false
                                viewModel.openServerPicker()
                            },
                            onApplyManualUrl = { rawUrl ->
                                showSettingsSheet = false
                                viewModel.switchServerAtAddress(rawUrl)
                            },
                            onToggleKeepAlive = handleKeepAliveToggle,
                            onToggleAutoPlayVoice = viewModel::setAutoPlayVoice,
                            onCheckVersion = viewModel::checkAppVersion,
                            onDownloadUpdate = viewModel::downloadAndInstallUpdate,
                            onLogout = viewModel::logoutAndUnpair
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(bottom = 82.dp)
                    )
                }
            }
        }
    }

    private fun dispatchIncomingIntent(incoming: Intent?) {
        if (incoming == null) return

        // 1. 检查扫码一键配对 Deep Link: ink-and-kin://pair?url=...&code=... 或 mirrai://pair?...
        val deepLink = UrlResolver.parsePairDeepLink(incoming.data)
        if (deepLink != null) {
            viewModel.handlePairDeepLink(deepLink)
            incoming.data = null
            return
        }

        // 2. 检查系统通知栏点击携带的目标角色 ID
        val openPersonaId = incoming.getIntExtra(NotificationHelper.EXTRA_OPEN_PERSONA_ID, -1)
        if (openPersonaId > 0) {
            viewModel.openPersonaFromNotification(openPersonaId)
            incoming.removeExtra(NotificationHelper.EXTRA_OPEN_PERSONA_ID)
        }
    }
}

@Composable
private fun MainBottomNavBar(
    selectedTab: MainHubTab,
    onSelectTab: (MainHubTab) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val haptic = LocalHapticFeedback.current
    val navItems: List<Pair<MainHubTab, ImageVector>> = listOf(
        MainHubTab.LOBBY to Icons.Outlined.Forum,
        MainHubTab.THEATER to Icons.Outlined.AutoStories,
        MainHubTab.DIARY to Icons.Outlined.Insights,
        MainHubTab.SETTINGS to Icons.Outlined.Settings
    )

    Surface(
        color = palette.barBg,
        shadowElevation = 4.dp,
        border = BorderStroke(0.6.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { (tab, icon) ->
                val active = selectedTab == tab
                val itemScale by animateFloatAsState(
                    targetValue = if (active) 1.04f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    label = "navTabScale_${tab.name}"
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                    } else {
                        palette.barBg
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            scaleX = itemScale
                            scaleY = itemScale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (!active) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.title,
                            tint = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                palette.subtleText
                            },
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                palette.subtleText
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InAppProactiveBanner(
    banner: InAppBanner,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${banner.personaName} · 主动问候",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = banner.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "忽略",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
