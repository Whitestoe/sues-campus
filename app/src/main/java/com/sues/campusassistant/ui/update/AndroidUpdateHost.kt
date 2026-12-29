package com.sues.campusassistant.ui.update

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sues.campusassistant.data.AndroidUpdateViewModel
import com.sues.campusassistant.ui.theme.DialogDismissButton
import com.sues.campusassistant.ui.theme.SuesColors
import java.io.File
import java.security.MessageDigest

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
                Toast.makeText(context, context.getString(R.string.str_0164), Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkAutomatically()
    }

    if (!state.visible) return
    val release = state.release

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = {
            Text(
                when {
                    state.checking -> stringResource(R.string.str_0165)
                    release != null -> stringResource(R.string.str_0761, release.versionName)
                    else -> stringResource(R.string.str_0166)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (release != null) {
                    Text(
                        stringResource(
                            R.string.str_0762,
                            viewModel.currentVersionName,
                            release.versionName,
                        )
                    )
                    Text(stringResource(R.string.str_0167))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SuesColors.Surface)
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            release.releaseNotes,
                            color = SuesColors.SecondaryText,
                        )
                    }
                    Text(
                        stringResource(R.string.str_0168) +
                            stringResource(R.string.str_0169)
                    )
                }
                when {
                    state.checking -> {
                        Text(stringResource(R.string.str_0170))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    state.downloading -> {
                        Text(
                            state.progress?.let { stringResource(R.string.str_0763, it) }
                                ?: stringResource(R.string.str_0172)
                        )
                        Text(stringResource(R.string.str_0173))
                        state.progress?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } ?: LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    state.readyFile != null -> {
                        Text(stringResource(R.string.str_0174))
                    }
                    state.error != null -> {
                        Text(state.error)
                    }
                    state.statusMessage != null -> {
                        Text(state.statusMessage)
                    }
                    else -> {
                        Text(stringResource(R.string.str_0175))
                    }
                }
            }
        },
        confirmButton = {
            when {
                state.checking -> {
                    TextButton(onClick = {}, enabled = false) { Text(stringResource(R.string.str_0176)) }
                }
                state.downloading -> {
                    DialogDismissButton(stringResource(R.string.str_0177), onClick = viewModel::cancelDownload)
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
                    ) { Text(stringResource(R.string.str_0178)) }
                }
                state.error != null -> {
                    Button(
                        onClick = {
                            if (state.release == null) viewModel.checkManually()
                            else viewModel.download()
                        }
                    ) { Text(stringResource(R.string.str_0179)) }
                }
                state.statusMessage != null -> {
                    Unit
                }
                else -> {
                    Button(onClick = viewModel::download) { Text(stringResource(R.string.str_0180)) }
                }
            }
        },
        dismissButton = {
            DialogDismissButton(
                text = when {
                    state.downloading -> stringResource(R.string.str_0181)
                    release == null -> stringResource(R.string.str_0764)
                    else -> stringResource(R.string.str_0182)
                },
                onClick = viewModel::hideDialog,
            )
        },
    )
}

private fun launchInstaller(context: Context, file: File) {
    if (!hasExpectedSigner(context, file)) {
        file.delete()
        Toast.makeText(
            context,
            context.getString(R.string.str_0183),
            Toast.LENGTH_LONG,
        ).show()
        return
    }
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
        Toast.makeText(context, context.getString(R.string.str_0184), Toast.LENGTH_SHORT).show()
    }
}

private fun hasExpectedSigner(context: Context, file: File): Boolean = runCatching {
    val archive = context.packageManager.getPackageArchiveInfo(
        file.absolutePath,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        },
    ) ?: return@runCatching false
    if (archive.packageName != context.packageName) return@runCatching false

    val installed = context.packageManager.getPackageInfo(
        context.packageName,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        },
    )
    val archiveHashes = signerHashes(archive)
    val installedHashes = signerHashes(installed)
    archiveHashes.isNotEmpty() && archiveHashes.all(installedHashes::contains)
}.getOrDefault(false)

private fun signerHashes(info: android.content.pm.PackageInfo): Set<String> {
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.signingInfo?.apkContentsSigners.orEmpty()
    } else {
        @Suppress("DEPRECATION")
        info.signatures.orEmpty()
    }
    return signatures.mapTo(mutableSetOf()) { signature ->
        MessageDigest.getInstance("SHA-256")
            .digest(signature.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
