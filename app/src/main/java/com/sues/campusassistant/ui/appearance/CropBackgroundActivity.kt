package com.sues.campusassistant.ui.appearance

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sues.campusassistant.L10n
import com.sues.campusassistant.LanguageSettings
import com.sues.campusassistant.R
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

class CropBackgroundActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageSettings.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageSettings.applyTo(this)
        super.onCreate(savedInstanceState)
        val inputUri = intent?.data
        if (inputUri == null) {
            finish()
            return
        }
        val appearanceSettings = AppearanceStore(this).read()
        val systemDark = (
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
            )
        val mode = appearanceSettings.appearanceMode.resolveThemeMode(systemDark)
        val palette = AppearancePalettes.find(
            intent?.getStringExtra(EXTRA_THEME_ID).orEmpty()
        ).palette(mode)
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: L10n.str(R.string.str_0737)
        val instruction = intent?.getStringExtra(EXTRA_INSTRUCTION)
            ?: L10n.str(R.string.str_0739)
        val aspectRatioX = intent?.getIntExtra(EXTRA_ASPECT_RATIO_X, 1) ?: 1
        val aspectRatioY = intent?.getIntExtra(EXTRA_ASPECT_RATIO_Y, 1) ?: 1
        val outputName = intent?.getStringExtra(EXTRA_OUTPUT_NAME) ?: "cropped-background.png"
        val maxOutputEdge = intent?.getIntExtra(EXTRA_MAX_OUTPUT_EDGE, BACKGROUND_CROP_OUTPUT_MAX_EDGE)
            ?.coerceIn(1, BACKGROUND_CROP_OUTPUT_MAX_EDGE) ?: BACKGROUND_CROP_OUTPUT_MAX_EDGE
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = palette.backgroundTop.toArgb()
        window.navigationBarColor = palette.backgroundBottom.toArgb()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = mode == ThemeMode.LIGHT
            isAppearanceLightNavigationBars = mode == ThemeMode.LIGHT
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
                    aspectRatioX = aspectRatioX,
                    aspectRatioY = aspectRatioY,
                    maxOutputEdge = maxOutputEdge,
                    onCropped = ::finishWithCroppedImage,
                )
            }
        }
    }

    private suspend fun finishWithCroppedImage(bitmap: Bitmap): Result<Unit> {
        val outputName = intent?.getStringExtra(EXTRA_OUTPUT_NAME) ?: "cropped-background.png"
        val directory = File(cacheDir, "appearance-crop")
        val output = File(directory, outputName)
        val saved = try {
            withContext(Dispatchers.IO) {
                try {
                    check(directory.mkdirs() || directory.isDirectory) { getString(R.string.str_0785) }
                    FileOutputStream(output).use { stream ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            getString(R.string.str_0786)
                        }
                    }
                    true
                } catch (_: Throwable) {
                    output.delete()
                    false
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
        if (!saved) return Result.failure(IllegalStateException(getString(R.string.str_0786)))
        return try {
            val outputUri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                output,
            )
            setResult(
                Activity.RESULT_OK,
                Intent().setData(outputUri),
            )
            finish()
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            output.delete()
            Result.failure(error)
        }
    }

    companion object {
        private const val EXTRA_THEME_ID = "theme_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_INSTRUCTION = "instruction"
        private const val EXTRA_ASPECT_RATIO_X = "aspect_ratio_x"
        private const val EXTRA_ASPECT_RATIO_Y = "aspect_ratio_y"
        private const val EXTRA_OUTPUT_NAME = "output_name"
        private const val EXTRA_MAX_OUTPUT_EDGE = "max_output_edge"

        fun intent(
            context: Context,
            inputUri: Uri,
            themeId: String,
            title: String = L10n.str(R.string.str_0737),
            instruction: String = L10n.str(R.string.str_0739),
            aspectRatioX: Int = 1,
            aspectRatioY: Int = 1,
            outputName: String = "cropped-background.png",
            maxOutputEdge: Int = BACKGROUND_CROP_OUTPUT_MAX_EDGE,
        ): Intent =
            Intent(context, CropBackgroundActivity::class.java)
                .setData(inputUri)
                .putExtra(EXTRA_THEME_ID, themeId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_INSTRUCTION, instruction)
                .putExtra(EXTRA_ASPECT_RATIO_X, aspectRatioX)
                .putExtra(EXTRA_ASPECT_RATIO_Y, aspectRatioY)
                .putExtra(EXTRA_OUTPUT_NAME, outputName)
                .putExtra(EXTRA_MAX_OUTPUT_EDGE, maxOutputEdge.coerceIn(1, BACKGROUND_CROP_OUTPUT_MAX_EDGE))
    }
}

@Composable
private fun CropContent(
    inputUri: Uri,
    palette: SemanticPalette,
    title: String,
    instruction: String,
    aspectRatioX: Int,
    aspectRatioY: Int,
    maxOutputEdge: Int,
    onCropped: suspend (Bitmap) -> Result<Unit>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cropState = rememberFixedImageCropperState(inputUri)
    var saving by remember { mutableStateOf(false) }
    val aspectRatio = aspectRatioX.toFloat() / aspectRatioY.coerceAtLeast(1)

    fun crop() {
        if (!cropState.isReady || saving) return
        saving = true
        scope.launch {
            var output: Bitmap? = null
            try {
                val request = cropState.beginCrop(maxOutputEdge)
                if (request == null) {
                    Toast.makeText(context, L10n.str(R.string.str_0741), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                var renderFailed = false
                try {
                    withContext(Dispatchers.Default) {
                        output = request.render()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    renderFailed = true
                } finally {
                    cropState.endCrop()
                }
                val cropped = output
                if (renderFailed || cropped == null) {
                    Toast.makeText(context, L10n.str(R.string.str_0741), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val result = try {
                    onCropped(cropped)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Result.failure(error)
                }
                if (result.isFailure) {
                    Toast.makeText(context, L10n.str(R.string.str_0740), Toast.LENGTH_SHORT).show()
                }
            } finally {
                output?.let { if (!it.isRecycled) it.recycle() }
                saving = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        CropPanel(palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SuesDesignTokens.Touch.MinTarget),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        if (!saving) (context as? Activity)?.finish()
                    },
                ) {
                    Text(L10n.str(R.string.str_0742), color = palette.primaryText, fontSize = 14.sp)
                }
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    color = palette.primaryText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Button(
                    onClick = ::crop,
                    enabled = cropState.isReady && !saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                        disabledContainerColor = palette.surfaceVariant,
                        disabledContentColor = palette.tertiaryText,
                    ),
                ) {
                    Text(
                        if (saving) L10n.str(R.string.str_0743) else L10n.str(R.string.str_0744),
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                }
            }
            Text(
                instruction,
                modifier = Modifier.fillMaxWidth(),
                color = palette.secondaryText,
                fontSize = SuesDesignTokens.Type.PageSubtitle,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp),
        ) {
            FixedImageCropper(
                state = cropState,
                aspectRatio = aspectRatio,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(8.dp))
        CropPanel(palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    L10n.str(R.string.str_0745),
                    color = palette.secondaryText,
                    fontSize = SuesDesignTokens.Type.PageSubtitle,
                )
                Slider(
                    value = cropState.scale,
                    onValueChange = cropState::updateScale,
                    valueRange = 1f..4f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.outline,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                )
                Text(
                    "${(cropState.scale * 100).roundToInt()}%",
                    color = palette.primaryText,
                    fontSize = SuesDesignTokens.Type.PageSubtitle,
                )
            }
        }
    }
}

@Composable
private fun CropPanel(
    palette: SemanticPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(SuesDesignTokens.Radius.SectionCard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.surfaceRaised.copy(alpha = 0.94f),
                        palette.surface.copy(alpha = 0.94f),
                    )
                )
            )
            .border(1.dp, palette.cardBorder, shape)
            .padding(12.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        content = content,
    )
}

internal fun copyPickedImage(context: Context, source: Uri, prefix: String): Uri {
    val directory = File(context.cacheDir, "appearance-crop").apply {
        check(mkdirs() || isDirectory) { context.getString(R.string.str_0785) }
    }
    val extension = when (context.contentResolver.getType(source)) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic", "image/heif" -> "heic"
        else -> "jpg"
    }
    val target = File(directory, "$prefix.$extension")
    try {
        val input = context.contentResolver.openInputStream(source) ?: error(context.getString(R.string.str_0787))
        input.use { sourceStream ->
            target.outputStream().use { outputStream ->
                copyImageWithLimit(sourceStream, outputStream)
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target,
        )
    } catch (error: Throwable) {
        target.delete()
        if (error is ImageTooLargeException) {
            throw IllegalStateException(context.getString(R.string.str_0781), error)
        }
        throw error
    }
}
