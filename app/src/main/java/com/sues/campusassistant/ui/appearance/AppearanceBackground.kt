package com.sues.campusassistant.ui.appearance

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

/**
 * 外观页「遮罩」滑块的映射：在可读安全下限之上叠加用户额外强度，
 * 使 0% 仍不低于安全遮罩、100% 收到完全不透明，同时不改变旧 dimAmount 语义。
 */
fun effectiveImageScrim(palette: SemanticPalette, backgroundScrim: Float): Float {
    val floor = if (palette.mode == ThemeMode.LIGHT) {
        SuesDesignTokens.Opacity.ImageScrimLight
    } else {
        SuesDesignTokens.Opacity.ImageScrimDark
    }
    val strength = if (backgroundScrim.isFinite()) backgroundScrim.coerceIn(0f, 1f) else 0f
    return floor + strength * (1f - floor)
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
            val appearanceStore = remember(context) {
                AppearanceStore(context.applicationContext)
            }
            val path = settings.imagePath
            // 选图返回前台后刷新一次，覆盖“同一路径覆盖写入、设置对象恰好相等”的场景。
            var resumeRevision by remember { mutableIntStateOf(0) }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) resumeRevision++
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val imageFile by produceState<Pair<java.io.File, Long>?>(
                initialValue = null,
                path,
                resumeRevision,
            ) {
                value = withContext(Dispatchers.IO) {
                    appearanceStore.persistedImage(settings, preview = false)
                        ?.let { file -> file to file.lastModified() }
                }
            }
            val bitmap by produceState<ImageBitmap?>(initialValue = null, imageFile) {
                val file = imageFile?.first
                val revision = imageFile?.second
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        decodeSampledBackground(file?.path)
                    }.getOrNull()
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
                            imageBackdropScrim(
                                palette,
                                effectiveImageScrim(palette, settings.backgroundScrim),
                            ),
                        ),
                )
            }
        }
        content()
    }
}

/**
 * 背景图只按屏幕背景展示，不需要保留 2048px 原图。按最大边 1440px 采样解码，
 * 将常驻 ImageBitmap 的内存从约 16MB 降到约 4MB；解码必须在 IO 线程调用。
 */
private fun decodeSampledBackground(path: String?): ImageBitmap? {
    if (path == null) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (
        bounds.outWidth / sampleSize > MAX_BACKGROUND_EDGE ||
        bounds.outHeight / sampleSize > MAX_BACKGROUND_EDGE
    ) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}

private const val MAX_BACKGROUND_EDGE = 1440
