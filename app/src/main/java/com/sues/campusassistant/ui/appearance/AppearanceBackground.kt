package com.sues.campusassistant.ui.appearance

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppearanceBackground(
    settings: AppearanceSettings,
    palette: SemanticPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = when (settings.backgroundMode) {
        BackgroundMode.THEME -> Modifier.background(palette.backgroundBrush)
        BackgroundMode.SOLID -> Modifier.background(AppearancePalettes.solidColor(settings))
        BackgroundMode.IMAGE -> Modifier.background(palette.backgroundBrush)
    }
    Box(modifier = modifier.then(base)) {
        if (settings.backgroundMode == BackgroundMode.IMAGE) {
            val context = LocalContext.current
            val path = settings.imagePath
            val imageFile = AppearanceStore(context).persistedImage(settings, preview = false)
            val imageRevision = imageFile?.lastModified() ?: 0L
            val bitmap by produceState<ImageBitmap?>(initialValue = null, path, imageRevision) {
                value = withContext(Dispatchers.IO) {
                    imageFile?.let { file ->
                        runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
                    }
                }
            }
            bitmap?.let { image ->
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.blurRadius > 0f) {
                    Modifier.blur(settings.blurRadius.dp)
                } else {
                    Modifier
                }
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    // matchParentSize：图片只跟随父容器尺寸，不能反过来把 wrapContent 的预览框撑高。
                    modifier = Modifier
                        .matchParentSize()
                        .then(blurModifier)
                        .graphicsLayer {
                            scaleX = settings.imageScale
                            scaleY = settings.imageScale
                            translationX = settings.imageOffsetX * size.width * 0.25f
                            translationY = settings.imageOffsetY * size.height * 0.25f
                        },
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            if (palette.mode == ThemeMode.LIGHT) {
                                palette.surfaceRaised.copy(alpha = 0.24f)
                            } else {
                                palette.scrim.copy(alpha = settings.dimAmount)
                            },
                        ),
                )
            }
        }
        content()
    }
}
