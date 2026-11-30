package com.sues.campusassistant.ui.theme

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** 对话框中的关闭、取消、稍后和完成操作统一使用同一文字按钮样式。 */
@Composable
fun DialogDismissButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = SuesColors.SecondaryText,
            disabledContentColor = SuesColors.TertiaryText,
        ),
    ) {
        Text(text)
    }
}
