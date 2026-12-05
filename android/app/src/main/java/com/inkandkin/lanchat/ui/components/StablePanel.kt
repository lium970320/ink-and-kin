package com.inkandkin.lanchat.ui.components

import android.os.Build
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
import android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette

/** Scroll gestures belong to the panel content. This window has no draggable dismiss state. */
@Composable
internal fun StablePanel(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    // Read the host window's inset pixels before the dialog creates its own window.
    val hostInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val hostPadding = with(density) {
        PaddingValues.Absolute(
            left = hostInsets.getLeft(this, direction).toDp(),
            top = hostInsets.getTop(this).toDp(),
            right = hostInsets.getRight(this, direction).toDp(),
            bottom = hostInsets.getBottom(this).toDp()
        )
    }
    Dialog(
        onDismissRequest = { if (dismissEnabled) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissEnabled,
            dismissOnClickOutside = false,
            // Compose 1.7 replaces the window size with the measured content when this is false.
            usePlatformDefaultWidth = true,
            decorFitsSystemWindows = false
        )
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            if (window != null) {
                val attrs = window.attributes
                val resize = (attrs.softInputMode and SOFT_INPUT_MASK_ADJUST.inv()) or SOFT_INPUT_ADJUST_RESIZE
                val hasFitTypes = Build.VERSION.SDK_INT >= 30 && attrs.fitInsetsTypes != 0
                if (attrs.width != MATCH_PARENT || attrs.height != MATCH_PARENT || attrs.softInputMode != resize || hasFitTypes) {
                    attrs.width = MATCH_PARENT
                    attrs.height = MATCH_PARENT
                    // 保留已有可见性标记，只替换官方调整掩码；Lint 无法推导此位运算。
                    @Suppress("WrongConstant")
                    attrs.softInputMode = resize
                    if (Build.VERSION.SDK_INT >= 30) attrs.fitInsetsTypes = 0
                    window.attributes = attrs
                }
            }
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .padding(hostPadding)
                .consumeWindowInsets(hostPadding)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            val wide = maxWidth >= 600.dp
            val edge = if (wide && maxHeight >= 480.dp) 16.dp else 0.dp
            Surface(
                modifier = Modifier
                    .padding(horizontal = if (wide) 16.dp else 0.dp, vertical = edge)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                shape = if (edge > 0.dp) RoundedCornerShape(20.dp) else RectangleShape,
                color = palette.pageBg,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = if (edge > 0.dp) BorderStroke(1.dp, palette.cardBorder) else null
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.subtleText,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TextButton(onClick = onDismiss, enabled = dismissEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("关闭")
                        }
                    }
                    HorizontalDivider(color = palette.cardBorder)
                    content()
                }
            }
        }
    }
}

@Composable
internal fun <T> StablePanelNavigation(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    pickerLabel: String = "切换分区"
) {
    val palette = LocalInkAndKinPalette.current
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxHeight < 420.dp || (fontScale >= 1.5f && (maxWidth < 480.dp || maxHeight < 600.dp))
        if (compact) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = pickerLabel }
                ) {
                    Text(label(selected), modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ExpandMore, contentDescription = null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    items.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(if (item == selected) "${label(item)}（当前）" else label(item)) },
                            onClick = { expanded = false; onSelect(item) }
                        )
                    }
                }
            }
        } else {
            val columns = if ((maxWidth >= 280.dp && fontScale <= 1.25f) || maxWidth >= 480.dp) 4 else 3
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.chunked(columns).forEach { entries ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        entries.forEach { item ->
                            val current = item == selected
                            val shape = RoundedCornerShape(12.dp)
                            Surface(
                                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                                shape = shape,
                                color = if (current) colors.primaryContainer else palette.cardBg,
                                contentColor = if (current) colors.onPrimaryContainer else colors.onSurface,
                                border = BorderStroke(1.dp, if (current) colors.primary else palette.cardBorder)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize()
                                        .selectable(selected = current, role = Role.Tab, onClick = { onSelect(item) })
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label(item), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium)
                                }
                            }
                        }
                        repeat(columns - entries.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
