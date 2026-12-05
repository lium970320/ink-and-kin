package com.inkandkin.lanchat.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkandkin.lanchat.BuildConfig
import com.inkandkin.lanchat.R
import com.inkandkin.lanchat.data.SavedServer
import com.inkandkin.lanchat.data.UrlResolver
import com.inkandkin.lanchat.data.appLabel
import com.inkandkin.lanchat.model.DiscoveredServer
import com.inkandkin.lanchat.ui.InkAndKinUiState
import com.inkandkin.lanchat.ui.components.QrScannerDialog
import com.inkandkin.lanchat.ui.components.SavedServerList
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette

@Composable
fun PairingScreen(
    state: InkAndKinUiState,
    onUrlChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onScanLan: () -> Unit,
    onSelectServer: (DiscoveredServer) -> Unit,
    onSelectSavedServer: (SavedServer) -> Unit,
    onPingUrl: () -> Unit,
    onPairWithCode: () -> Unit,
    onLoginWithPassword: (String, String) -> Unit,
    onScannedQr: (String) -> Unit,
    onShowHint: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val normalizedOriginKey = UrlResolver.normalizeBaseUrl(state.pairInputUrl)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var username by rememberSaveable(normalizedOriginKey, state.pairInputKind) { mutableStateOf("") }
    var password by remember(normalizedOriginKey, state.pairInputKind) { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }

    if (showQrScanner) {
        QrScannerDialog(
            onDismiss = { showQrScanner = false },
            onResult = { rawText ->
                showQrScanner = false
                onScannedQr(rawText)
            },
            onErrorHint = onShowHint
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 品牌抬头
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = Color(0xFFF7F9FF),
                border = BorderStroke(0.9.dp, palette.cardBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_mark),
                        contentDescription = "书中人品牌标志",
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "书中人 · Mirrai",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "双端全功能陪伴客户端 v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.subtleText
                )
            }
        }

        // 主推大卡片：内置相机扫码一键配对（弹簧按压缩放微动效）
        val scanInteract = remember { MutableInteractionSource() }
        val isScanPressed by scanInteract.collectIsPressedAsState()
        val scanScale by animateFloatAsState(
            targetValue = if (isScanPressed) 0.975f else 1f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
            label = "scanCardScale"
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scanScale
                    scaleY = scanScale
                }
                .clip(RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = scanInteract,
                    indication = null,
                    enabled = !state.isPairingBusy
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showQrScanner = true
                }
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                palette.scenePaperBg.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = "打开扫码器",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "扫码一键配对连接",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "对准电脑设置页「手机直连」二维码（或从相册选截图），自动填入网址与配对码",
                        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 17.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                    )
                }
            }
        }

        SavedServerList(state.savedServers, isBusy = state.isPairingBusy, onSelect = onSelectSavedServer)

        // 局域网自动发现与地址卡片
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.cardBg,
            border = BorderStroke(0.8.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lan,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "服务器局域网网址",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // 一键粘贴剪贴板网址
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.chipBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val clipText = clipboard.getText()?.text?.trim().orEmpty()
                                    if (clipText.isNotEmpty()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUrlChange(clipText)
                                        onShowHint("已粘贴剪贴板内容")
                                    } else {
                                        onShowHint("剪贴板为空，请先在网页点击复制连接网址")
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "粘贴网址",
                                    tint = palette.chipContent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "粘贴",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.chipContent
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.chipBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !state.isScanningLan) { onScanLan() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.isScanningLan) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.8.dp,
                                        color = palette.chipContent
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "扫描局域网",
                                        tint = palette.chipContent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (state.isScanningLan) "探测中…" else "自动探测",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.chipContent
                                )
                            }
                        }
                    }
                }

                // 已发现的台式机列表
                if (state.discoveredServers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.discoveredServers.forEach { srv ->
                            val isSelected = UrlResolver.normalizeBaseUrl(state.pairInputUrl) == srv.baseUrl
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    palette.pageBg
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 0.7.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else palette.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .clickable { onSelectServer(srv) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (srv.reachable) palette.onlineDot else palette.warningDot)
                                        )
                                        Spacer(modifier = Modifier.width(9.dp))
                                        Text(
                                            text = listOfNotNull(srv.kind?.appLabel, srv.baseUrl).joinToString(" · "),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (srv.reachable && srv.latencyMs != null) {
                                            "在线 · ${srv.latencyMs} ms"
                                        } else {
                                            "不可达"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (srv.reachable) palette.onlineDot else palette.subtleText
                                    )
                                }
                            }
                        }
                    }
                } else if (!state.isScanningLan) {
                    Text(
                        text = "未收到广播响应时，可在电脑设置页点击复制连接网址后粘贴至下方，或直接用上方扫码。",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.subtleText
                    )
                }

                // 手动输入地址与测速验活
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.pairInputUrl,
                        onValueChange = onUrlChange,
                        placeholder = { Text("http://192.168.x.x:3000") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = palette.cardBorder
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        )
                    )

                    OutlinedButton(
                        onClick = onPingUrl,
                        enabled = !state.isPingingManual && state.pairInputUrl.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.height(54.dp)
                    ) {
                        if (state.isPingingManual) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.manualPingMs?.let { "${it}ms" } ?: "测速",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 配对码 / 账号密码 登录卡片
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.cardBg,
            border = BorderStroke(0.8.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = palette.pageBg,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                    divider = {}
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("6 位配对码绑定") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("账号密码登录") }
                    )
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = state.pairInputCode,
                        onValueChange = onCodeChange,
                        label = { Text("6 位配对码") },
                        placeholder = { Text("输入电脑显示的 6 位数字") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Key, contentDescription = null)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = palette.cardBorder
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onPairWithCode() })
                    )

                    Button(
                        onClick = onPairWithCode,
                        enabled = !state.isPairingBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isPairingBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在绑定连接…", style = MaterialTheme.typography.titleMedium)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("一键配对进入对话", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("用户名") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Person, contentDescription = null)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = palette.cardBorder
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = palette.cardBorder
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onLoginWithPassword(username, password) }
                        )
                    )

                    Button(
                        onClick = { onLoginWithPassword(username, password) },
                        enabled = !state.isPairingBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isPairingBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在登录…", style = MaterialTheme.typography.titleMedium)
                        } else {
                            Text("登录并绑定此手机", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                AnimatedVisibility(visible = !state.pairingHint.isNullOrBlank()) {
                    Text(
                        text = state.pairingHint.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
