package com.inkandkin.lanchat.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.ui.components.AppUpdateControls
import com.inkandkin.lanchat.BuildConfig
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.SavedServer
import com.inkandkin.lanchat.data.UrlResolver
import com.inkandkin.lanchat.data.appLabel
import com.inkandkin.lanchat.data.bindQqContact
import com.inkandkin.lanchat.data.deleteAiRelay
import com.inkandkin.lanchat.data.exportAccountJson
import com.inkandkin.lanchat.data.getAccountOverview
import com.inkandkin.lanchat.data.getAiConfigOverview
import com.inkandkin.lanchat.data.getQqOverview
import com.inkandkin.lanchat.data.saveAiRelay
import com.inkandkin.lanchat.data.setDefaultAiProvider
import com.inkandkin.lanchat.data.setFallbackAiProvider
import com.inkandkin.lanchat.data.testAiConnection
import com.inkandkin.lanchat.data.unbindQqContact
import com.inkandkin.lanchat.data.updateAccountProfile
import com.inkandkin.lanchat.data.updateAiDialogueParams
import com.inkandkin.lanchat.data.updateSceneImageSwitch
import com.inkandkin.lanchat.data.upsertAiProviderConfig
import com.inkandkin.lanchat.model.AccountOverviewResponseDto
import com.inkandkin.lanchat.model.AiConfigOverviewDto
import com.inkandkin.lanchat.model.AiProviderDto
import com.inkandkin.lanchat.model.AiRelayDto
import com.inkandkin.lanchat.model.AiRelayServiceTier
import com.inkandkin.lanchat.model.DiscoveredServer
import com.inkandkin.lanchat.model.PersonaSummaryDto
import com.inkandkin.lanchat.model.ProactiveTargetMode
import com.inkandkin.lanchat.model.QqOverviewResponseDto
import com.inkandkin.lanchat.model.supportsAiRelayServiceTier
import com.inkandkin.lanchat.ui.InkAndKinUiState
import com.inkandkin.lanchat.ui.components.SavedServerList
import com.inkandkin.lanchat.ui.components.ThemePickerCard
import com.inkandkin.lanchat.ui.components.WorkbenchStatus
import com.inkandkin.lanchat.ui.components.StablePanelNavigation
import com.inkandkin.lanchat.ui.components.workbenchResult
import com.inkandkin.lanchat.ui.theme.AppThemePreset
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import com.inkandkin.lanchat.ui.theme.ThemeAppearanceMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHubScreen(
    state: InkAndKinUiState,
    apiClient: InkAndKinApiClient,
    onSelectProactiveMode: (ProactiveTargetMode) -> Unit,
    onSelectThemePreset: (AppThemePreset) -> Unit = {},
    onSelectThemeAppearance: (ThemeAppearanceMode) -> Unit = {},
    onScanLan: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
    onSelectSavedServer: (SavedServer) -> Unit,
    onAddServer: () -> Unit,
    onApplyManualUrl: (String) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleAutoPlayVoice: (Boolean) -> Unit,
    onCheckVersion: (Boolean) -> Unit,
    onDownloadUpdate: () -> Unit,
    onLogout: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = LocalInkAndKinPalette.current
    var sectionTab by remember { mutableIntStateOf(0) }
    var editingUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var confirmLogout by remember { mutableStateOf(false) }

    var aiConfig by remember { mutableStateOf<AiConfigOverviewDto?>(null) }
    var qqOverview by remember { mutableStateOf<QqOverviewResponseDto?>(null) }
    var accountOverview by remember { mutableStateOf<AccountOverviewResponseDto?>(null) }
    var sectionLoading by remember { mutableStateOf(false) }
    var sectionError by remember { mutableStateOf<String?>(null) }
    var sectionRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { onCheckVersion(false) }

    LaunchedEffect(sectionTab, state.sessionActivation, sectionRevision) {
        sectionError = null
        sectionLoading = sectionTab != 0
        workbenchResult {
            when (sectionTab) {
                1 -> aiConfig = apiClient.getAiConfigOverview()
                2 -> qqOverview = apiClient.getQqOverview()
                3 -> accountOverview = apiClient.getAccountOverview()
            }
        }.onFailure { sectionError = it.message ?: "读取设置失败，请重试。" }
        sectionLoading = false
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("解除此手机配对？") },
            text = { Text("退出后将断开当前局域网实时连接，可随时通过扫码重新连接。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    }
                ) { Text("确认解除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            }
        )
    }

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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("设置与系统中心", style = MaterialTheme.typography.titleLarge)
                val sections = listOf("连接与更新", "AI 与中转站", "QQ 接入", "账户与数据")
                StablePanelNavigation(items = sections.indices.toList(), selected = sectionTab,
                    label = { sections[it] }, onSelect = { sectionTab = it })
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val missingSectionData = when (sectionTab) {
                1 -> aiConfig == null
                2 -> qqOverview == null
                3 -> accountOverview == null
                else -> false
            }
            if (sectionTab != 0 && (sectionLoading || sectionError != null || missingSectionData)) {
                item { WorkbenchStatus(sectionLoading || (missingSectionData && sectionError == null), sectionError) { sectionRevision++ } }
            } else {
            when (sectionTab) {
                0 -> {
                    // 配色主题与明暗外观选择器
                    item {
                        ThemePickerCard(
                            currentPreset = state.themePreset,
                            currentAppearance = state.themeAppearance,
                            onSelectPreset = onSelectThemePreset,
                            onSelectAppearance = onSelectThemeAppearance
                        )
                    }

                    // 当前网址一键复制 + 扫码切换卡片
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.cardBg,
                            border = BorderStroke(0.8.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${state.serverKind?.appLabel ?: "已连接"} · ${state.user?.displayName ?: "用户"}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = state.baseUrl,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(state.baseUrl))
                                            onToast("已复制当前服务器地址：${state.baseUrl}")
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "复制网址")
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onOpenQrScanner,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("扫码切换 / 绑定新服")
                                    }
                                    OutlinedButton(
                                        onClick = onScanLan,
                                        enabled = !state.isScanningLan,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (state.isScanningLan) "扫描中" else "探测 IP")
                                    }
                                }

                                SavedServerList(
                                    servers = state.savedServers,
                                    activeUrl = state.baseUrl,
                                    activeKind = state.serverKind,
                                    isBusy = state.isPairingBusy,
                                    onSelect = onSelectSavedServer
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editingUrl,
                                        onValueChange = { editingUrl = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { onApplyManualUrl(editingUrl) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("切换") }
                                }
                                TextButton(onClick = onAddServer) { Text("前往配对页添加其他服务器") }
                            }
                        }
                    }

                    // 主动消息投递策略
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.cardBg,
                            border = BorderStroke(0.8.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("角色主动问候与定时照片投递去向", style = MaterialTheme.typography.titleMedium)
                                ProactiveTargetMode.entries.forEach { mode ->
                                    val selected = state.proactiveMode == mode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectProactiveMode(mode) }
                                            .padding(vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = selected, onClick = { onSelectProactiveMode(mode) })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mode.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            )
                                            Text(mode.subtitle, style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 后台保活与语音设置 + APK 版本更新（Mirrai & 书中人双端通用）
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.cardBg,
                            border = BorderStroke(0.8.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("后台常驻接收主动问候", style = MaterialTheme.typography.bodyLarge)
                                        Text("锁屏或切后台保持实时长连接", style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                                    }
                                    Switch(checked = state.keepAliveEnabled, onCheckedChange = onToggleKeepAlive)
                                }
                                HorizontalDivider(color = palette.cardBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("自动播放角色语音回复", style = MaterialTheme.typography.bodyLarge)
                                        Text("收到新语音气泡时自动顺序播放", style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                                    }
                                    Switch(checked = state.autoPlayVoice, onCheckedChange = onToggleAutoPlayVoice)
                                }
                                HorizontalDivider(color = palette.cardBorder)

                                val remoteVer = state.versionInfo
                                val hasNewer = remoteVer != null && remoteVer.versionCode > BuildConfig.VERSION_CODE
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("客户端版本与更新", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "当前 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" +
                                                (remoteVer?.versionName?.let { " · 服务端 v$it" } ?: ""),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.subtleText
                                        )
                                    }
                                    TextButton(onClick = { onCheckVersion(true) }, enabled = !state.isCheckingVersion) {
                                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (state.isCheckingVersion) "检查中…" else "检查更新")
                                    }
                                }

                                AppUpdateControls(state, onDownloadUpdate)
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { confirmLogout = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("退出当前设备配对")
                        }
                    }
                }

                1 -> {
                    item {
                        AiConfigSectionPane(
                            aiConfig = aiConfig,
                            apiClient = apiClient,
                            onReload = { sectionRevision++ },
                            onToast = onToast
                        )
                    }
                }

                2 -> {
                    item {
                        QqConfigSectionPane(
                            qqOverview = qqOverview,
                            personas = state.personas,
                            apiClient = apiClient,
                            onReload = { sectionRevision++ },
                            onToast = onToast
                        )
                    }
                }

                3 -> {
                    item {
                        AccountSectionPane(
                            account = accountOverview,
                            apiClient = apiClient,
                            onReload = { sectionRevision++ },
                            onToast = onToast
                        )
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiConfigSectionPane(
    aiConfig: AiConfigOverviewDto?,
    apiClient: InkAndKinApiClient,
    onReload: () -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()

    if (aiConfig == null) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(strokeWidth = 2.dp)
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onReload) { Text("重新加载 AI 设置") }
        }
        return
    }

    val defaultName = aiConfig.defaultConfig?.providerName.orEmpty()
    val fallbackName = aiConfig.defaultConfig?.fallbackProvider.orEmpty()
    val extra = aiConfig.defaultConfig?.extraConfig
    var tempVal by remember(aiConfig) {
        mutableFloatStateOf(((extra?.get("temperature") as? JsonPrimitive)?.doubleOrNull ?: 0.7).toFloat())
    }
    var maxTokVal by remember(aiConfig) {
        mutableFloatStateOf(((extra?.get("maxTokens") as? JsonPrimitive)?.intOrNull ?: 4096).toFloat())
    }
    var ctxLimVal by remember(aiConfig) {
        mutableFloatStateOf(((extra?.get("contextLimit") as? JsonPrimitive)?.intOrNull ?: 20).toFloat())
    }
    var expandedProvider by remember { mutableStateOf<String?>(null) }
    var editingRelayFor by remember { mutableStateOf<Pair<String, AiRelayDto?>?>(null) }

    if (editingRelayFor != null) {
        val (provName, existing) = editingRelayFor!!
        var rName by remember(existing) { mutableStateOf(existing?.relayName.orEmpty()) }
        var rPrio by remember(existing) { mutableStateOf((existing?.priority ?: 10).toString()) }
        var rUrl by remember(existing) { mutableStateOf(existing?.baseUrl.orEmpty()) }
        var rModel by remember(existing) { mutableStateOf(existing?.model.orEmpty()) }
        var rKey by remember(existing) { mutableStateOf("") }
        var rEffort by remember(existing) { mutableStateOf(existing?.reasoningEffort ?: "none") }
        var serviceTier by remember(existing) { mutableStateOf(AiRelayServiceTier.fromWireValue(existing?.serviceTier)) }
        var rEnabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
        var savingRelay by remember(existing) { mutableStateOf(false) }
        var relaySaveError by remember(existing) { mutableStateOf<String?>(null) }
        val relayFormScroll = rememberScrollState()
        val showServiceTier = supportsAiRelayServiceTier(provName, rUrl, rModel)

        AlertDialog(
            onDismissRequest = { if (!savingRelay) editingRelayFor = null },
            title = { Text(if (existing == null) "新增 $provName 中转站" else "编辑中转站") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(relayFormScroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    relaySaveError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("站点名称 *") }, singleLine = true, enabled = !savingRelay)
                    OutlinedTextField(value = rPrio, onValueChange = { rPrio = it }, label = { Text("优先级（数字越大越优先，1~10，10 最高）") }, singleLine = true, enabled = !savingRelay)
                    OutlinedTextField(value = rUrl, onValueChange = { rUrl = it }, label = { Text("Base URL") }, singleLine = true, enabled = !savingRelay)
                    OutlinedTextField(value = rModel, onValueChange = { rModel = it }, label = { Text("模型名称") }, singleLine = true, enabled = !savingRelay)
                    OutlinedTextField(value = rKey, onValueChange = { rKey = it }, label = { Text("API Key（留空保留原密钥）") }, singleLine = true, enabled = !savingRelay)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("none" to "默认", "low" to "低思考", "medium" to "中思考", "high" to "高思考", "xhigh" to "极高").forEach { (k, label) ->
                            FilterChip(selected = rEffort == k, onClick = { rEffort = k }, label = { Text(label) }, enabled = !savingRelay)
                        }
                    }
                    if (showServiceTier) {
                        Text("生成速度", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            modifier = Modifier.selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiRelayServiceTier.entries.forEach { tier ->
                                FilterChip(
                                    selected = serviceTier == tier,
                                    onClick = { serviceTier = tier },
                                    label = { Text(tier.label) },
                                    enabled = !savingRelay
                                )
                            }
                        }
                        Text(
                            "随中转站设置保存。实际速度和计费由所配置的服务商或中转网关决定。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("启用该中转站")
                        Switch(checked = rEnabled, onCheckedChange = { rEnabled = it }, enabled = !savingRelay)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !savingRelay,
                    onClick = {
                        if (savingRelay) return@Button
                        if (rName.isBlank()) {
                            relaySaveError = "请填写中转站名称"
                            scope.launch { relayFormScroll.scrollTo(0) }
                            return@Button
                        }
                        relaySaveError = null
                        savingRelay = true
                        scope.launch {
                            try {
                                apiClient.saveAiRelay(
                                    id = existing?.id,
                                    providerName = provName,
                                    relayName = rName,
                                    priority = rPrio.toIntOrNull() ?: (existing?.priority ?: 10),
                                    enabled = rEnabled,
                                    apiKey = rKey.takeIf { it.isNotBlank() },
                                    baseUrl = rUrl,
                                    model = rModel,
                                    reasoningEffort = rEffort,
                                    serviceTier = serviceTier
                                )
                                editingRelayFor = null
                                onToast("中转站配置已保存")
                                onReload()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                relaySaveError = error.message?.takeIf { it.isNotBlank() } ?: "保存失败，请重试。"
                                relayFormScroll.scrollTo(0)
                            } finally {
                                savingRelay = false
                            }
                        }
                    }
                ) { Text(if (savingRelay) "保存中…" else "保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingRelayFor = null }, enabled = !savingRelay) { Text("取消") }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 供应商与中转站列表
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.cardBg,
            border = BorderStroke(0.8.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("AI 模型供应商与多级中转站", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "当前主模型：${defaultName.ifBlank { "未设置" }} · 备用：${fallbackName.ifBlank { "无" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                aiConfig.providers.forEach { prov: AiProviderDto ->
                    val isExp = expandedProvider == prov.name
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.pageBg,
                        border = BorderStroke(
                            if (prov.name == defaultName) 1.2.dp else 0.7.dp,
                            if (prov.name == defaultName) MaterialTheme.colorScheme.primary else palette.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { expandedProvider = if (isExp) null else prov.name }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${prov.name} ${if (prov.name == defaultName) "· 默认" else ""}",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${if (prov.configured) "已配置" else "未配置"} · ${prov.relays.size} 个中转站",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.subtleText
                                    )
                                }
                                Row {
                                    if (prov.name != defaultName) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    runCatching { apiClient.setDefaultAiProvider(prov.name) }
                                                        .onSuccess {
                                                            onToast("已设 ${prov.name} 为默认主模型")
                                                            onReload()
                                                        }
                                                        .onFailure { onToast(it.message ?: "切换失败") }
                                                }
                                            }
                                        ) { Text("设默认") }
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                runCatching { apiClient.testAiConnection(prov.name) }
                                                    .onSuccess { ms -> onToast("${prov.name} 连通正常 (${ms} ms)") }
                                                    .onFailure { onToast(it.message ?: "连接测试未通过") }
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Speed, contentDescription = "测速", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }

                            if (isExp) {
                                HorizontalDivider(color = palette.cardBorder)
                                var pModel by remember(prov) { mutableStateOf(prov.model.orEmpty()) }
                                var pBaseUrl by remember(prov) { mutableStateOf(prov.baseUrl.orEmpty()) }
                                var pKey by remember(prov) { mutableStateOf("") }
                                var pDyn by remember(prov) { mutableStateOf(prov.dynamicRouting) }

                                OutlinedTextField(value = pModel, onValueChange = { pModel = it }, label = { Text("默认模型名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = pBaseUrl, onValueChange = { pBaseUrl = it }, label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = pKey, onValueChange = { pKey = it }, label = { Text("API Key（留空不改）") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                                if (prov.name.equals("DeepSeek", ignoreCase = true)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("DeepSeek 动态 Flash/Pro 分流", style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = pDyn, onCheckedChange = { pDyn = it })
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                runCatching {
                                                    apiClient.upsertAiProviderConfig(
                                                        providerName = prov.name,
                                                        apiKey = pKey.takeIf { it.isNotBlank() },
                                                        baseUrl = pBaseUrl,
                                                        model = pModel,
                                                        reasoningEffort = prov.reasoningEffort,
                                                        deepseekDynamicRouting = if (prov.name.equals("DeepSeek", true)) pDyn else null
                                                    )
                                                }.onSuccess {
                                                    onToast("已保存 ${prov.name} 配置")
                                                    onReload()
                                                }.onFailure { onToast(it.message ?: "保存失败") }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("保存供应商") }

                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                runCatching { apiClient.setFallbackAiProvider(prov.name) }
                                                    .onSuccess {
                                                        onToast("已设 ${prov.name} 为故障备用供应商")
                                                        onReload()
                                                    }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("设为备用") }
                                }

                                // 中转站子列表
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("下属中转站列表", style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { editingRelayFor = prov.name to null }) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text("添加中转站")
                                    }
                                }

                                prov.relays.sortedByDescending { it.priority }.forEach { relay ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { editingRelayFor = prov.name to relay }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "[P${relay.priority}] ${relay.relayName} ${if (!relay.enabled) "(已停用)" else ""}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = listOfNotNull(relay.model, relay.reasoningEffort?.let { "思考:$it" }).joinToString(" · "),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.subtleText
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { apiClient.testAiConnection(prov.name, relay.id) }
                                                            .onSuccess { ms -> onToast("${relay.relayName} 正常 (${ms} ms)") }
                                                            .onFailure { onToast(it.message ?: "站点测速失败") }
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(Icons.Outlined.Speed, contentDescription = "测速", modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { apiClient.deleteAiRelay(relay.id) }
                                                            .onSuccess {
                                                                onToast("已删除中转站")
                                                                onReload()
                                                            }
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "删除",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 场景配图与对话参数滑块
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.cardBg,
            border = BorderStroke(0.8.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                aiConfig.sceneImageConfig?.let { imgCfg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("剧情场景配图 (/p 指令)", style = MaterialTheme.typography.titleMedium)
                            Text("策略：${imgCfg.priorityStrategy}", style = MaterialTheme.typography.labelMedium, color = palette.subtleText)
                        }
                        Switch(
                            checked = imgCfg.enabled,
                            onCheckedChange = { next ->
                                scope.launch {
                                    runCatching { apiClient.updateSceneImageSwitch(next) }
                                        .onSuccess {
                                            onToast(if (next) "已启用剧情场景配图" else "已关闭场景配图")
                                            onReload()
                                        }
                                }
                            }
                        )
                    }
                    HorizontalDivider(color = palette.cardBorder)
                }

                Text("全局对话生成参数", style = MaterialTheme.typography.titleMedium)
                Text("创造性 Temperature：${String.format("%.1f", tempVal)}", style = MaterialTheme.typography.labelLarge)
                Slider(value = tempVal, onValueChange = { tempVal = it }, valueRange = 0f..1.8f)

                Text("最大回复长度 Max Tokens：${maxTokVal.toInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(value = maxTokVal, onValueChange = { maxTokVal = it }, valueRange = 512f..8192f)

                Text("上下文窗口条数：${ctxLimVal.toInt()} 条", style = MaterialTheme.typography.labelLarge)
                Slider(value = ctxLimVal, onValueChange = { ctxLimVal = it }, valueRange = 6f..50f)

                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                apiClient.updateAiDialogueParams(
                                    temperature = String.format("%.1f", tempVal).toDouble(),
                                    maxTokens = maxTokVal.toInt(),
                                    contextLimit = ctxLimVal.toInt()
                                )
                            }.onSuccess { onToast("对话参数已保存") }
                                .onFailure { onToast(it.message ?: "保存失败") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("保存对话参数") }
            }
        }
    }
}

@Composable
private fun QqConfigSectionPane(
    qqOverview: QqOverviewResponseDto?,
    personas: List<PersonaSummaryDto>,
    apiClient: InkAndKinApiClient,
    onReload: () -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()
    var targetPersonaId by remember(personas) {
        mutableIntStateOf(personas.firstOrNull()?.id ?: 0)
    }

    if (qqOverview == null) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(strokeWidth = 2.dp)
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onReload) { Text("刷新 QQ 接入状态") }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(0.8.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("QQ OneBot 状态与联系人绑定", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "状态：${qqOverview.status.status}${qqOverview.status.loggedInUser?.let { " · $it" } ?: ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (qqOverview.status.status == "connected") palette.onlineDot else palette.subtleText
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                }
            }

            if (personas.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    personas.forEach { p ->
                        FilterChip(
                            selected = targetPersonaId == p.id,
                            onClick = { targetPersonaId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            val bindMap = qqOverview.bindings.associateBy { it.wechatContactId }
            if (qqOverview.recentContacts.isEmpty()) {
                Text("暂无最近 QQ 联系人记录", style = MaterialTheme.typography.bodyMedium, color = palette.subtleText)
            } else {
                qqOverview.recentContacts.forEach { contact ->
                    val bound = bindMap[contact.id]
                    val boundName = personas.firstOrNull { it.id == bound?.personaId }?.name
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text(
                                text = if (bound != null) "已绑定：${boundName ?: "#${bound.personaId}"}" else contact.lastMessagePreview,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (bound != null) MaterialTheme.colorScheme.primary else palette.subtleText
                            )
                        }
                        if (bound != null) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { apiClient.unbindQqContact(bound.id) }
                                            .onSuccess {
                                                onToast("已解除 QQ 绑定")
                                                onReload()
                                            }
                                            .onFailure { onToast(it.message ?: "解绑失败") }
                                    }
                                }
                            ) { Text("解绑", color = MaterialTheme.colorScheme.error) }
                        } else if (targetPersonaId > 0) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { apiClient.bindQqContact(targetPersonaId, contact.id, contact.name) }
                                            .onSuccess {
                                                onToast("已绑定联系人")
                                                onReload()
                                            }
                                            .onFailure { onToast(it.message ?: "绑定失败") }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("绑定") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSectionPane(
    account: AccountOverviewResponseDto?,
    apiClient: InkAndKinApiClient,
    onReload: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()

    var displayName by remember(account) { mutableStateOf(account?.profile?.name.orEmpty()) }
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(0.8.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("个人资料、密码与数据导出", style = MaterialTheme.typography.titleMedium)
            if (account != null) {
                Text(
                    text = "登录账号：${account.profile.username}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.subtleText
                )
            }
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("显示昵称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = currentPwd,
                onValueChange = { currentPwd = it },
                label = { Text("当前密码（仅修改密码时填写）") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newPwd,
                onValueChange = { newPwd = it },
                label = { Text("新密码（至少 6 位，不改留空）") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                apiClient.updateAccountProfile(
                                    name = displayName,
                                    currentPassword = currentPwd.takeIf { newPwd.isNotBlank() },
                                    newPassword = newPwd.takeIf { it.isNotBlank() }
                                )
                            }.onSuccess {
                                currentPwd = ""
                                newPwd = ""
                                onToast("账户设置已更新")
                                onReload()
                            }.onFailure { onToast(it.message ?: "更新失败") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("保存资料") }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            runCatching { apiClient.exportAccountJson() }
                                .onSuccess { jsonStr ->
                                    runCatching {
                                        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val exportFile = File(exportDir, "ink-and-kin-backup-${System.currentTimeMillis()}.json")
                                        exportFile.writeText(jsonStr, Charsets.UTF_8)
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.updates",
                                            exportFile
                                        )
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "导出分享账户备份 JSON"))
                                    }.onFailure { onToast(it.message ?: "写入备份文件失败") }
                                }
                                .onFailure { onToast(it.message ?: "导出失败") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("导出备份") }
            }
        }
    }
}
