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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 图片背景上覆盖的整屏遮罩。返回不透明底色的半透明副本：
 * - 浅色主题：用 [SemanticPalette.surfaceRaised] 提亮，把最坏的黑照片垫到最暗文字容器之上；
 * - 深色主题：用 [SemanticPalette.scrim] 压暗，把最坏的白照片压到最亮文字容器之下。
 * 遮罩只是「背景垫层」：半透明卡片仍按用户设置的 widgetOpacity 叠在它上面，
 * 因为垫层已保证任意照片下的明度都在调色板的承载范围内，0.5 的卡片也仍然可读。
 * 保留 dimAmount 语义：用户设置更强压暗时取较大值；低于安全下限时由下限兜底。
 */
fun imageBackdropScrim(palette: SemanticPalette, dimAmount: Float): Color {
    val requested = if (dimAmount.isFinite()) dimAmount.coerceIn(0f, 1f) else 0f
    return if (palette.mode == ThemeMode.LIGHT) {
        palette.surfaceRaised.copy(alpha = maxOf(requested, SuesDesignTokens.Opacity.ImageScrimLight))
    } else {
        palette.scrim.copy(alpha = maxOf(requested, SuesDesignTokens.Opacity.ImageScrimDark))
    }
}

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
                        .background(imageBackdropScrim(palette, settings.dimAmount)),
                )
            }
        }
        content()
    }
}
