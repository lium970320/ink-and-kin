package com.inkandkin.lanchat.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.ui.InkAndKinUiState

@Composable
fun AppUpdateControls(state: InkAndKinUiState, onUpdate: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onUpdate, enabled = !state.isDownloadingUpdate && state.isAuthenticated,
            modifier = Modifier.fillMaxWidth()) {
            Text(when {
                state.isDownloadingUpdate -> "正在下载更新 ${state.updateProgress}%"
                state.updateApkPath != null -> "继续安装已下载的更新"
                else -> "下载最新版本并安装"
            })
        }
        if (state.isDownloadingUpdate) {
            LinearProgressIndicator(progress = { state.updateProgress / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Text("通过当前连接的电脑下载，完成后确认系统安装即可保留数据升级。",
            style = MaterialTheme.typography.bodySmall)
        state.updateError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
