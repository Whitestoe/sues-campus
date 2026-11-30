package com.sues.campusassistant.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sues.campusassistant.data.AndroidUpdateViewModel
import java.io.File

@Composable
fun AndroidUpdateHost(viewModel: AndroidUpdateViewModel) {
    val context = LocalContext.current
    val state = viewModel.state
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        state.readyFile?.let { file ->
            if (context.packageManager.canRequestPackageInstalls()) {
                launchInstaller(context, file)
            } else {
                Toast.makeText(context, "仍未允许安装未知应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkAutomatically()
    }

    val release = state.release ?: return
    if (!state.visible) return

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text("发现新版本 ${release.versionName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("更新包只会从本项目的 GitHub Release 下载，并在安装前校验 SHA-256。")
                when {
                    state.downloading -> {
                        Text(
                            state.progress?.let { "正在下载：$it%" }
                                ?: "正在连接 GitHub…"
                        )
                        state.progress?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } ?: LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    state.readyFile != null -> {
                        Text("下载和校验已完成。安装时 Android 仍会要求你确认，并检查新旧 APK 签名一致。")
                    }
                    state.error != null -> {
                        Text(state.error)
                    }
                    else -> {
                        Text("当前版本升级后，GitHub Release 检查最多每 24 小时执行一次。")
                    }
                }
            }
        },
        confirmButton = {
            when {
                state.downloading -> {
                    TextButton(onClick = viewModel::cancelDownload) { Text("取消下载") }
                }
                state.readyFile != null -> {
                    Button(
                        onClick = {
                            val file = state.readyFile ?: return@Button
                            if (context.packageManager.canRequestPackageInstalls()) {
                                launchInstaller(context, file)
                            } else {
                                settingsLauncher.launch(
                                    Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            }
                        }
                    ) { Text("安装更新") }
                }
                state.error != null -> {
                    Button(onClick = viewModel::download) { Text("重试") }
                }
                else -> {
                    Button(onClick = viewModel::download) { Text("下载更新") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismiss) { Text("稍后") }
        },
    )
}

private fun launchInstaller(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "无法启动系统安装器", Toast.LENGTH_SHORT).show()
    }
}
