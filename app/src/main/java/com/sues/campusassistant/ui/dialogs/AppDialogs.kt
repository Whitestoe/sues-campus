package com.sues.campusassistant.ui.dialogs

import androidx.compose.ui.res.stringResource

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.R
import com.sues.campusassistant.CampusViewModel
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.ui.theme.DialogDismissButton
import com.sues.campusassistant.ui.theme.SuesColors

/** 意见反馈：生成 GitHub Issue 链接，避免收集用户隐私。 */
@Composable
internal fun FeedbackDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    val categoryOptions = listOf(
        stringResource(R.string.str_0729),
        stringResource(R.string.str_0730),
        stringResource(R.string.str_0731),
    )
    var category by remember { mutableStateOf(categoryOptions.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_0002)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryOptions.forEach { value ->
                        val selected = category == value
                        Button(
                            onClick = { category = value },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) SuesColors.Primary else Color.Transparent,
                                contentColor = if (selected) SuesColors.OnPrimary else SuesColors.SecondaryText,
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            border = BorderStroke(1.dp, if (selected) SuesColors.Primary else SuesColors.Outline),
                        ) {
                            Text(
                                value,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(2_000) },
                    label = { Text(stringResource(R.string.str_0003)) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.str_0004),
                    color = SuesColors.Notice,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val title = "[$category] Android $versionName"
                    val body = buildString {
                        appendLine(context.getString(R.string.str_0005))
                        appendLine(category)
                        appendLine()
                        appendLine(context.getString(R.string.str_0006))
                        appendLine(details.trim())
                        appendLine()
                        appendLine(context.getString(R.string.str_0007))
                        appendLine(context.getString(R.string.str_0757, Build.VERSION.RELEASE))
                        appendLine(context.getString(R.string.str_0758, versionName))
                    }
                    val issueUrl = Uri.Builder()
                        .scheme("https")
                        .authority("github.com")
                        .appendPath("Whitestoe")
                        .appendPath("sues-campus")
                        .appendPath("issues")
                        .appendPath("new")
                        .appendQueryParameter("title", title)
                        .appendQueryParameter("body", body)
                        .build()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, issueUrl)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, context.getString(R.string.str_0009), Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                enabled = details.isNotBlank(),
            ) {
                Text(stringResource(R.string.str_0010))
            }
        },
        dismissButton = {
            DialogDismissButton(text = stringResource(R.string.str_0011), onClick = onDismiss)
        },
    )
}

/** 教务账号：只在本机加密保存，用于自动填写登录页。 */
@Composable
internal fun AcademicCredentialDialog(
    initialUsername: String,
    hasSavedCredentials: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_0012)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.str_0013),
                    color = SuesColors.SecondaryText,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.trim() },
                    label = { Text(stringResource(R.string.str_0014)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (hasSavedCredentials) stringResource(R.string.str_0015) else stringResource(R.string.str_0016)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank(),
            ) { Text(stringResource(R.string.str_0017)) }
        },
        dismissButton = {
            DialogDismissButton(stringResource(R.string.str_0011), onClick = onDismiss)
        },
    )
}

/** 宿舍余电：按缴费页实际层级配置寝室路径。 */
@Composable
internal fun RoomConfigDialog(
    current: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val labels = ElectricityAutomationStore.roomPathLabels
    var values by remember {
        mutableStateOf(List(labels.size) { current.getOrElse(it) { "" } })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_0018)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.str_0019),
                    color = SuesColors.SecondaryText,
                    fontSize = 12.sp,
                )
                labels.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values[index],
                        onValueChange = { changed ->
                            values = values.toMutableList().also { it[index] = changed.trim() }
                        },
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(values) },
                enabled = values.all(String::isNotBlank),
            ) { Text(stringResource(R.string.str_0020)) }
        },
        dismissButton = {
            DialogDismissButton(stringResource(R.string.str_0011), onClick = onDismiss)
        },
    )
}

/** 完美校园短信/密码登录。 */
@Composable
internal fun LoginDialog(viewModel: CampusViewModel, onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_0021)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(20) },
                    label = { Text(stringResource(R.string.str_0022)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.str_0023)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(8) },
                    label = { Text(stringResource(R.string.str_0024)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.str_0025),
                    color = SuesColors.Notice,
                    fontSize = 12.sp,
                )
                if (viewModel.message.isNotBlank()) {
                    Text(viewModel.message, color = SuesColors.Notice, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendCode(phone) },
                        enabled = !viewModel.busy && phone.length >= 5,
                    ) { Text(stringResource(R.string.str_0026)) }
                    Button(
                        onClick = {
                            if (code.isNotBlank()) viewModel.loginWithSms(phone, code)
                            else viewModel.loginWithPassword(phone, password)
                        },
                        enabled = !viewModel.busy && phone.length >= 5 &&
                            (code.length >= 4 || password.isNotEmpty()),
                    ) { Text(if (viewModel.busy) stringResource(R.string.str_0027) else stringResource(R.string.str_0028)) }
                }
            }
        },
        confirmButton = { DialogDismissButton(stringResource(R.string.str_0029), onClick = onDismiss) },
    )
}

/** U净短信登录。 */
@Composable
internal fun LaundryLoginDialog(viewModel: CampusViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var loginAttempted by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel.laundryLoggedIn, viewModel.laundryBusy, loginAttempted) {
        if (loginAttempted && viewModel.laundryLoggedIn && !viewModel.laundryBusy) {
            Toast.makeText(context, context.getString(R.string.str_0030), Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_0031)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.str_0032),
                    color = SuesColors.Notice,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(20) },
                    label = { Text(stringResource(R.string.str_0022)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(8) },
                    label = { Text(stringResource(R.string.str_0024)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (viewModel.laundryMessage.isNotBlank()) {
                    Text(
                        viewModel.laundryMessage,
                        color = if (viewModel.laundryMessageIsSuccess) SuesColors.Success
                        else SuesColors.Notice,
                        fontSize = 12.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendLaundryCode(phone) },
                        enabled = !viewModel.laundryBusy && phone.length >= 6,
                    ) { Text(if (viewModel.laundryCodeSent) stringResource(R.string.str_0033) else stringResource(R.string.str_0026)) }
                    Button(
                        onClick = {
                            loginAttempted = true
                            viewModel.loginLaundry(phone, code)
                        },
                        enabled = !viewModel.laundryBusy && phone.length >= 6 && code.length >= 4,
                    ) { Text(if (viewModel.laundryBusy) stringResource(R.string.str_0027) else stringResource(R.string.str_0028)) }
                }
            }
        },
        confirmButton = { DialogDismissButton(stringResource(R.string.str_0029), onClick = onDismiss) },
    )
}
