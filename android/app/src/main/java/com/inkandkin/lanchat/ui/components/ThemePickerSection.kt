package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.ui.theme.AppThemePreset
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import com.inkandkin.lanchat.ui.theme.ThemeAppearanceMode
import com.inkandkin.lanchat.ui.theme.resolveDarkTheme
import com.inkandkin.lanchat.ui.theme.resolveExtendedPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePickerCard(
    currentPreset: AppThemePreset,
    currentAppearance: ThemeAppearanceMode,
    onSelectPreset: (AppThemePreset) -> Unit,
    onSelectAppearance: (ThemeAppearanceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalInkAndKinPalette.current
    val haptic = LocalHapticFeedback.current
    val previewDark = resolveDarkTheme(currentAppearance)
    val fontScale = LocalDensity.current.fontScale

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(0.8.dp, palette.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "青春撞色主题与外观",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.chipBg
                ) {
                    Text(
                        text = currentPreset.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.chipContent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            // 跟随系统 / 浅色 / 深色三段切换
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.pageBg,
                border = BorderStroke(0.7.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeAppearanceMode.entries.forEach { mode ->
                        val active = currentAppearance == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (!active) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAppearance(mode)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else palette.subtleText
                                )
                            }
                        }
                    }
                }
            }

            // 窄屏或大字体使用单列，保留主题名称与说明的可读空间。
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (fontScale >= 1.5f || maxWidth < 280.dp) 1 else 2
                val rows = AppThemePreset.VIBRANT_PRESETS.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { preset ->
                                ThemeSwatchCard(
                                    preset = preset,
                                    previewDark = previewDark,
                                    selected = preset == currentPreset,
                                    onClick = {
                                        if (preset != currentPreset) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectPreset(preset)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size < columns) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 底部克制保留原版经典素纸回退入口
            val classicSelected = currentPreset == AppThemePreset.WARM_PAPER
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (classicSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else palette.pageBg.copy(alpha = 0.7f),
                border = BorderStroke(
                    width = if (classicSelected) 1.2.dp else 0.7.dp,
                    color = if (classicSelected) MaterialTheme.colorScheme.primary else palette.cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (!classicSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPreset(AppThemePreset.WARM_PAPER)
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            AppThemePreset.WARM_PAPER.swatchColors.forEach { dot ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dot)
                                        .border(0.4.dp, palette.cardBorder, CircleShape)
                                )
                            }
                        }
                        Text(
                            text = "经典素纸（原版温润宣纸）",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (classicSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (classicSelected) {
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

@Composable
private fun ThemeSwatchCard(
    preset: AppThemePreset,
    previewDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentPalette = LocalInkAndKinPalette.current
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    val preview = resolveExtendedPalette(preset, previewDark)
    val miniCorner = (preview.bubbleCornerDp / 2.2f).coerceIn(6f, 10f).dp
    val miniTail = (preview.bubbleTailDp / 2f).coerceIn(2f, 4f).dp

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f) else currentPalette.pageBg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.7.dp else 0.8.dp,
            color = if (selected) preview.userBubbleBg else currentPalette.cardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // 真实主题微缩实景画布：渐变背景 + 专属矢量图案 + 多色丝带 + 撞色气泡与发送圆点
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            0.0f to preview.canvasTopGlow,
                            0.45f to preview.pageBg,
                            1.0f to preview.canvasBottomTint
                        )
                    )
                    .border(0.7.dp, preview.assistantBubbleBorder.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            ) {
                ThemeCanvasDecoration(
                    palette = preview,
                    compact = true,
                    modifier = Modifier.fillMaxSize()
                )

                // 顶边 2.2dp 多色丝带
                if (preview.ribbonColors.size >= 2) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(2.4.dp)
                            .background(Brush.horizontalGradient(preview.ribbonColors))
                    )
                }

                // 迷你聊天气泡布局
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 7.dp, end = 7.dp, top = 8.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // 上排：对方撞色描边气泡 + 撞色头像圆点
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(preview.chipBg)
                                .border(0.7.dp, preview.speakerNameColor.copy(alpha = 0.65f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(topStart = miniTail, topEnd = miniCorner, bottomEnd = miniCorner, bottomStart = miniCorner))
                                .background(preview.assistantBubbleBg)
                                .border(
                                    width = preview.assistantBorderWidthDp.dp,
                                    color = preview.assistantBubbleBorder,
                                    shape = RoundedCornerShape(topStart = miniTail, topEnd = miniCorner, bottomEnd = miniCorner, bottomStart = miniCorner)
                                )
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(preview.speakerNameColor.copy(alpha = 0.72f))
                            )
                        }
                    }

                    // 下排：左角迷你撞色发送圆钮 + 右侧主色渐变用户气泡
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 迷你撞色胶囊/发送点
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(preview.sendButtonStart, preview.sendButtonEnd)
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(preview.scenePaperBg)
                                    .border(0.5.dp, preview.sceneAccentLine, RoundedCornerShape(99.dp))
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .height(17.dp)
                                .clip(RoundedCornerShape(topStart = miniCorner, topEnd = miniTail, bottomEnd = miniCorner, bottomStart = miniCorner))
                                .background(
                                    Brush.linearGradient(
                                        listOf(preview.userBubbleBg, preview.userBubbleEnd)
                                    )
                                )
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(preview.userBubbleText.copy(alpha = 0.9f))
                            )
                        }
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 5.dp, end = 5.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(preview.sendButtonStart, preview.sendButtonEnd)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "已选中",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // 标题 + 4 色青春碰撞圆点色标
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (largeFont) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    preset.swatchColors.take(4).forEach { dot ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dot)
                        )
                    }
                }
            }

            Text(
                text = preset.tagline,
                style = MaterialTheme.typography.labelMedium,
                color = currentPalette.subtleText,
                maxLines = if (largeFont) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
