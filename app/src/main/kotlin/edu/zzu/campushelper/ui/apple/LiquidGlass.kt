package edu.zzu.campushelper.ui.apple

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme

/**
 * Global runtime toggle for hardware-accelerated API 31+ RenderEffect glass diffusion.
 * Set [enableRenderEffect] to false to force the API 26-30 gradient fallback on all devices.
 */
object LiquidGlassConfig {
  var enableRenderEffect: Boolean = true

  fun isRenderEffectActive(override: Boolean = enableRenderEffect): Boolean {
    return override && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  }
}

@Immutable
data class LiquidGlassStyle(
  val topTint: Color,
  val bottomTint: Color,
  val sheenColor: Color,
  val rimStartColor: Color,
  val rimMidColor: Color,
  val rimEndColor: Color,
  val ambientGlowColor: Color,
  val shadowColor: Color,
)

@Composable
fun defaultLiquidGlassStyle(
  isDark: Boolean = LocalIsDarkTheme.current,
  accentTint: Color = MaterialTheme.colorScheme.primary,
  elevated: Boolean = false,
): LiquidGlassStyle {
  val hasBlur = LiquidGlassConfig.isRenderEffectActive()
  return if (isDark) {
    val baseTopAlpha = when {
      elevated && hasBlur -> 0.82f
      elevated -> 0.90f
      hasBlur -> 0.72f
      else -> 0.84f
    }
    val baseBottomAlpha = when {
      elevated && hasBlur -> 0.72f
      elevated -> 0.84f
      hasBlur -> 0.60f
      else -> 0.76f
    }
    LiquidGlassStyle(
      topTint = Color(0xFF2B2B30).copy(alpha = baseTopAlpha),
      bottomTint = Color(0xFF1A1A1E).copy(alpha = baseBottomAlpha),
      sheenColor = Color.White.copy(alpha = 0.09f),
      rimStartColor = Color.White.copy(alpha = 0.36f),
      rimMidColor = Color.White.copy(alpha = 0.08f),
      rimEndColor = accentTint.copy(alpha = 0.24f),
      ambientGlowColor = accentTint.copy(alpha = 0.20f),
      shadowColor = Color.Black.copy(alpha = 0.45f),
    )
  } else {
    val baseTopAlpha = when {
      elevated && hasBlur -> 0.84f
      elevated -> 0.92f
      hasBlur -> 0.76f
      else -> 0.88f
    }
    val baseBottomAlpha = when {
      elevated && hasBlur -> 0.74f
      elevated -> 0.85f
      hasBlur -> 0.64f
      else -> 0.79f
    }
    LiquidGlassStyle(
      topTint = Color.White.copy(alpha = baseTopAlpha),
      bottomTint = Color(0xFFF4F5FA).copy(alpha = baseBottomAlpha),
      sheenColor = Color.White.copy(alpha = 0.55f),
      rimStartColor = Color.White.copy(alpha = 0.88f),
      rimMidColor = Color.White.copy(alpha = 0.22f),
      rimEndColor = accentTint.copy(alpha = 0.18f),
      ambientGlowColor = accentTint.copy(alpha = 0.14f),
      shadowColor = Color.Black.copy(alpha = 0.14f),
    )
  }
}

/**
 * Native Compose Liquid Glass modifier (API 26-37 safe, foreground text/icons remain 100% sharp).
 * Draws ambient shadow, translucent multi-stop glass fill, inner top luminance sheen,
 * and a directional 0.75dp-1dp specular rim (top-left bright reflection -> bottom-right ambient edge).
 */
@Composable
fun Modifier.liquidGlass(
  shape: Shape,
  style: LiquidGlassStyle = defaultLiquidGlassStyle(),
  elevation: Dp = 14.dp,
  rimWidth: Dp = 0.85.dp,
): Modifier {
  return this
    .shadow(
      elevation = elevation,
      shape = shape,
      clip = false,
      ambientColor = style.shadowColor,
      spotColor = style.shadowColor,
    )
    .clip(shape)
    .background(
      brush = Brush.verticalGradient(
        colors = listOf(style.topTint, style.bottomTint),
      ),
      shape = shape,
    )
    .drawWithContent {
      // Subtle top optical sheen inside the glass curvature
      drawRect(
        brush = Brush.verticalGradient(
          colorStops = arrayOf(
            0.0f to style.sheenColor,
            0.42f to Color.Transparent,
          ),
        ),
      )

      drawContent()

      // Directional Specular Rim (top-left bright specular -> bottom-right soft ambient reflection)
      val outline = shape.createOutline(size, layoutDirection, this)
      val rimBrush = Brush.linearGradient(
        colorStops = arrayOf(
          0.0f to style.rimStartColor,
          0.48f to style.rimMidColor,
          1.0f to style.rimEndColor,
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
      )
      // Double stroke width inside clipped shape yields a razor-sharp inner rim of exact [rimWidth]
      drawOutline(
        outline = outline,
        brush = rimBrush,
        style = Stroke(width = (rimWidth * 2).toPx()),
      )
    }
}

/**
 * Layered Liquid Glass container:
 * - On API 31+ (when [LiquidGlassConfig.enableRenderEffect] is enabled), places a dedicated
 *   hardware-blurred optical refraction layer strictly BEHIND [content] via native RenderEffect.
 * - On API 26-30 (or when disabled), smoothly falls back to a pre-softened translucent gradient.
 * - Foreground [content] is never blurred.
 */
@Composable
fun LiquidGlassSurface(
  shape: Shape,
  modifier: Modifier = Modifier,
  style: LiquidGlassStyle = defaultLiquidGlassStyle(),
  elevation: Dp = 16.dp,
  rimWidth: Dp = 0.85.dp,
  blurRadius: Dp = 18.dp,
  enableRenderEffect: Boolean = LiquidGlassConfig.enableRenderEffect,
  content: @Composable BoxScope.() -> Unit,
) {
  val useNativeBlur = LiquidGlassConfig.isRenderEffectActive(enableRenderEffect)
  val density = LocalDensity.current
  val cachedRenderEffect = remember(useNativeBlur, blurRadius, density) {
    if (useNativeBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val radiusPx = with(density) { blurRadius.toPx() }.coerceAtLeast(1f)
      RenderEffect
        .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
    } else {
      null
    }
  }

  Box(
    modifier = modifier.liquidGlass(
      shape = shape,
      style = style,
      elevation = elevation,
      rimWidth = rimWidth,
    ),
  ) {
    // Dedicated refraction background layer (size-proportional glow + cached RenderEffect)
    Box(
      modifier = Modifier
        .matchParentSize()
        .graphicsLayer {
          if (cachedRenderEffect != null) {
            renderEffect = cachedRenderEffect
          }
        }
        .drawBehind {
          val radius = (size.maxDimension * 1.05f).coerceAtLeast(1f)
          drawRect(
            brush = Brush.radialGradient(
              colorStops = arrayOf(
                0.0f to style.ambientGlowColor,
                0.72f to Color.Transparent,
              ),
              center = Offset(size.width * 0.25f, 0f),
              radius = radius,
            ),
          )
        },
    )

    content()
  }
}

/**
 * Applies optional hardware-accelerated RenderEffect backdrop blur (API 31+) to an underlying
 * content container when a glass modal sheet is presented above it.
 */
fun Modifier.backdropBlurIfSupported(
  blurRadiusPx: Float,
  enableRenderEffect: Boolean = LiquidGlassConfig.enableRenderEffect,
): Modifier {
  if (blurRadiusPx <= 0.5f || !LiquidGlassConfig.isRenderEffectActive(enableRenderEffect)) {
    return this
  }
  return this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      renderEffect = RenderEffect
        .createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
    }
  }
}

/**
 * Subtle, low-saturation Apple-style ambient wash at the top of the screen
 * providing warm chromatic depth for floating glass controls without distracting from content.
 */
@Composable
fun AmbientPageBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val primary = MaterialTheme.colorScheme.primary
  val tertiary = MaterialTheme.colorScheme.tertiary
  val background = MaterialTheme.colorScheme.background

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(background),
  ) {
    // Top-left primary ambient aura
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(340.dp)
        .background(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to primary.copy(alpha = if (isDark) 0.20f else 0.10f),
              0.45f to tertiary.copy(alpha = if (isDark) 0.08f else 0.04f),
              1.0f to Color.Transparent,
            ),
          ),
        ),
    )

    content()
  }
}

/**
 * Apple-style 0.5dp indented hairline divider.
 */
@Composable
fun AppleHairlineDivider(
  modifier: Modifier = Modifier,
  startIndent: Dp = 16.dp,
  endIndent: Dp = 16.dp,
  alpha: Float = 0.45f,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(start = startIndent, end = endIndent)
      .height(0.5.dp)
      .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)),
  )
}
