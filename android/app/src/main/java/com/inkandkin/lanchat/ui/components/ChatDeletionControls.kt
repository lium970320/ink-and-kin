package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.ui.ChatDeletePlan
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette

@Composable
internal fun ChatMessageSelectionFrame(
    selectionMode: Boolean, selected: Boolean, selectable: Boolean, busy: Boolean,
    partIndex: Int, bubbleCount: Int, onToggle: () -> Unit, content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        if (selectionMode) Checkbox(checked = selected, onCheckedChange = { onToggle() },
            enabled = selectable && !busy,
            modifier = Modifier.semantics { contentDescription =
                "${if (selected) "取消选择" else "选择"}整条消息，包含 $bubbleCount 个气泡" })
        Column(Modifier.weight(1f).then(if (selected)
            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f), shape)
                .border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)) {
            if (selectionMode && bubbleCount > 1) Text("同条消息 · 气泡 ${partIndex + 1}/$bubbleCount",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
            content()
        }
    }
}

@Composable
internal fun ChatSelectionHeader(count: Int, onCancel: () -> Unit) {
    Surface(color = LocalInkAndKinPalette.current.barBg) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, "退出多选") }
            Text("已选 $count 条消息", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onCancel) { Text("取消") }
        }
    }
}

@Composable
internal fun ChatSelectionActions(count: Int, busy: Boolean, onDelete: () -> Unit) {
    val palette = LocalInkAndKinPalette.current
    Surface(color = palette.barBg, border = BorderStroke(0.5.dp, palette.cardBorder)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("同一条回复的台词和旁白会一起选中。", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onDelete, enabled = count > 0 && !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError)) {
                Icon(Icons.Outlined.DeleteOutline, null)
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "正在删除…" else "删除 $count 条消息")
            }
        }
    }
}

@Composable
internal fun ChatDeleteConfirmation(
    plan: ChatDeletePlan, sceneTitle: String?, busy: Boolean, error: String?,
    onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("删除 ${plan.messageCount} 条消息？") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (sceneTitle == null) "范围：日常聊天" else "范围：场景「$sceneTitle」")
                Text("共 ${plan.messageCount} 条原始消息、${plan.bubbleCount} 个气泡。拆分出的全部台词和旁白将一并删除。",
                    fontWeight = FontWeight.SemiBold)
                Text("将从聊天记录和后续消息上下文中移除，无法撤销。")
                plan.groups.forEachIndexed { index, group ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("第 ${index + 1} 条 · ${group.bubbleCount} 个气泡", style = MaterialTheme.typography.labelLarge)
                        Text(group.preview, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy && plan.messageCount > 0,
                modifier = Modifier.heightIn(min = 48.dp)) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (busy) "正在删除…" else "确认删除 ${plan.messageCount} 条",
                    color = if (busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}
