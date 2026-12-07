package com.sues.campusassistant.ui.appearance

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class CropBackgroundActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val inputUri = intent?.data
        if (inputUri == null) {
            finish()
            return
        }
        val palette = AppearancePalettes.find(
            intent?.getStringExtra(EXTRA_THEME_ID).orEmpty()
        ).palette
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "调整背景范围"
        val instruction = intent?.getStringExtra(EXTRA_INSTRUCTION)
            ?: "裁切框比例固定；拖动图片调整位置，双指缩放图片"
        val fixAspectRatio = intent?.getBooleanExtra(EXTRA_FIX_ASPECT_RATIO, false) == true
        val aspectRatioX = intent?.getIntExtra(EXTRA_ASPECT_RATIO_X, 1) ?: 1
        val aspectRatioY = intent?.getIntExtra(EXTRA_ASPECT_RATIO_Y, 1) ?: 1
        val outputName = intent?.getStringExtra(EXTRA_OUTPUT_NAME) ?: "cropped-background.png"
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = palette.backgroundTop.toArgb()
        window.navigationBarColor = palette.backgroundBottom.toArgb()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.backgroundBrush),
            ) {
                CropContent(
                    inputUri = inputUri,
                    palette = palette,
                    title = title,
                    instruction = instruction,
                    fixAspectRatio = fixAspectRatio,
                    aspectRatioX = aspectRatioX,
                    aspectRatioY = aspectRatioY,
                    onCropped = ::finishWithCroppedImage,
                )
            }
        }
    }

    private fun finishWithCroppedImage(bitmap: Bitmap) {
        val outputName = intent?.getStringExtra(EXTRA_OUTPUT_NAME) ?: "cropped-background.png"
        lifecycleScope.launch {
            val output = withContext(Dispatchers.IO) {
                runCatching {
                    val directory = File(cacheDir, "appearance-crop").apply {
                        check(mkdirs() || isDirectory)
                    }
                    File(directory, outputName).apply {
                        FileOutputStream(this).use { stream ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                        }
                    }
                }.getOrNull()
            }
            if (output == null) {
                Toast.makeText(this@CropBackgroundActivity, "保存裁切图片失败", Toast.LENGTH_SHORT).show()
                return@launch
            }
            bitmap.recycle()
            val outputUri = FileProvider.getUriForFile(
                this@CropBackgroundActivity,
                "$packageName.fileprovider",
                output,
            )
            setResult(
                Activity.RESULT_OK,
                Intent().setData(outputUri),
            )
            finish()
        }
    }

    companion object {
        private const val EXTRA_THEME_ID = "theme_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_INSTRUCTION = "instruction"
        private const val EXTRA_FIX_ASPECT_RATIO = "fix_aspect_ratio"
        private const val EXTRA_ASPECT_RATIO_X = "aspect_ratio_x"
        private const val EXTRA_ASPECT_RATIO_Y = "aspect_ratio_y"
        private const val EXTRA_OUTPUT_NAME = "output_name"

        fun intent(
            context: Context,
            inputUri: Uri,
            themeId: String,
            title: String = "调整背景范围",
            instruction: String = "裁切框比例固定；拖动图片调整位置，双指缩放图片",
            fixAspectRatio: Boolean = false,
            aspectRatioX: Int = 1,
            aspectRatioY: Int = 1,
            outputName: String = "cropped-background.png",
        ): Intent =
            Intent(context, CropBackgroundActivity::class.java)
                .setData(inputUri)
                .putExtra(EXTRA_THEME_ID, themeId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_INSTRUCTION, instruction)
                .putExtra(EXTRA_FIX_ASPECT_RATIO, fixAspectRatio)
                .putExtra(EXTRA_ASPECT_RATIO_X, aspectRatioX)
                .putExtra(EXTRA_ASPECT_RATIO_Y, aspectRatioY)
                .putExtra(EXTRA_OUTPUT_NAME, outputName)
    }
}

@Composable
private fun CropContent(
    inputUri: Uri,
    palette: SemanticPalette,
    title: String,
    instruction: String,
    fixAspectRatio: Boolean,
    aspectRatioX: Int,
    aspectRatioY: Int,
    onCropped: (Bitmap) -> Unit,
) {
    val context = LocalContext.current
    var cropView by remember { mutableStateOf<CropImageView?>(null) }
    var imageReady by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun crop() {
        val view = cropView ?: return
        saving = true
        view.setOnCropImageCompleteListener { _, result ->
            val bitmap = result.bitmap
            if (!result.isSuccessful || bitmap == null) {
                saving = false
                Toast.makeText(context, "裁切失败，请重试", Toast.LENGTH_SHORT).show()
            } else {
                onCropped(bitmap)
            }
        }
        view.croppedImageAsync()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    if (!saving) (context as? Activity)?.finish()
                },
            ) {
                Text("‹ 返回", color = palette.primaryText, fontSize = 14.sp)
            }
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = palette.primaryText,
                fontSize = 18.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Button(
                onClick = ::crop,
                enabled = imageReady && !saving,
            ) {
                Text(if (saving) "处理中…" else "完成", fontSize = 12.sp)
            }
        }
        Text(
            instruction,
            modifier = Modifier.fillMaxWidth(),
            color = palette.secondaryText,
            fontSize = 10.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(1.dp, palette.outline, RoundedCornerShape(20.dp)),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    CropImageView(viewContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setCenterMoveEnabled(true)
                        setFixedAspectRatio(fixAspectRatio)
                        setImageCropOptions(
                            CropImageOptions(
                                canChangeCropWindow = false,
                                guidelines = CropImageView.Guidelines.ON,
                                scaleType = CropImageView.ScaleType.FIT_CENTER,
                                fixAspectRatio = fixAspectRatio,
                                aspectRatioX = aspectRatioX,
                                aspectRatioY = aspectRatioY,
                                initialCropWindowPaddingRatio = 0.12f,
                                guidelinesColor = palette.accent.copy(alpha = 0.52f).toArgb(),
                                borderLineColor = palette.accent.copy(alpha = 0.82f).toArgb(),
                                borderCornerColor = palette.accent.toArgb(),
                                backgroundColor = palette.surface.toArgb(),
                            )
                        )
                        setOnSetImageUriCompleteListener { _, _, error ->
                            imageReady = error == null
                            if (error != null) {
                                Toast.makeText(viewContext, "无法加载所选图片", Toast.LENGTH_SHORT).show()
                            }
                        }
                        setImageUriAsync(inputUri)
                        cropView = this
                    }
                },
            )
        }
    }
}

internal fun copyPickedImage(context: Context, source: Uri, prefix: String): Uri {
    val directory = File(context.cacheDir, "appearance-crop").apply {
        check(mkdirs() || isDirectory) { "无法创建图片缓存目录" }
    }
    val extension = when (context.contentResolver.getType(source)) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic", "image/heif" -> "heic"
        else -> "jpg"
    }
    val target = File(directory, "$prefix.$extension")
    context.contentResolver.openInputStream(source)?.use { input ->
        target.outputStream().use { output ->
            input.copyTo(output)
        }
    } ?: error("无法打开所选图片")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        target,
    )
}
