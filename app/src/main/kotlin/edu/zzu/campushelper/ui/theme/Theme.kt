package edu.zzu.campushelper.ui.theme

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.AppThemePalette
import edu.zzu.campushelper.model.ThemeModeOption

val LocalIsDarkTheme = compositionLocalOf { false }

/** Bottom clearance (dp) occupied by the floating capsule nav bar + bottom system gesture inset. */
val LocalBottomNavClearance = compositionLocalOf { 0.dp }

private fun zzuCrimsonLight() = lightColorScheme(
  primary = ZzuCrimson,
  onPrimary = Color.White,
  primaryContainer = ZzuCrimsonContainer,
  onPrimaryContainer = ZzuOnCrimsonContainer,
  secondary = MeihuTeal,
  onSecondary = Color.White,
  secondaryContainer = MeihuTealContainer,
  onSecondaryContainer = MeihuOnTealContainer,
  tertiary = GinkgoGold,
  onTertiary = Color.White,
  tertiaryContainer = GinkgoGoldContainer,
  onTertiaryContainer = GinkgoOnGoldContainer,
  background = SurfaceLight,
  onBackground = OnSurfaceLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceContainerHighLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = SurfaceCardLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  outlineVariant = OutlineVariantLight,
)

private fun zzuCrimsonDark() = darkColorScheme(
  primary = ZzuCrimsonDark,
  onPrimary = Color(0xFF5F0A1A),
  primaryContainer = Color(0xFF7D1125),
  onPrimaryContainer = ZzuCrimsonContainer,
  secondary = MeihuTealDark,
  onSecondary = Color(0xFF00363E),
  secondaryContainer = Color(0xFF004E59),
  onSecondaryContainer = MeihuTealContainer,
  tertiary = GinkgoGoldDark,
  onTertiary = Color(0xFF573100),
  tertiaryContainer = Color(0xFF7C4700),
  onTertiaryContainer = GinkgoGoldContainer,
  background = SurfaceDark,
  onBackground = OnSurfaceDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceContainerHighDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceCardDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  outlineVariant = OutlineVariantDark,
)

private fun meihuTealLight() = lightColorScheme(
  primary = Color(0xFF0F6B75),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFC4F0F7),
  onPrimaryContainer = Color(0xFF001F24),
  secondary = Color(0xFF2E6F40),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFC9F2D0),
  onSecondaryContainer = Color(0xFF082811),
  tertiary = Color(0xFFA66000),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFFDDB8),
  onTertiaryContainer = Color(0xFF361D00),
  background = SurfaceLight,
  onBackground = OnSurfaceLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceContainerHighLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = SurfaceCardLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  outlineVariant = OutlineVariantLight,
)

private fun meihuTealDark() = darkColorScheme(
  primary = Color(0xFF83D3DF),
  onPrimary = Color(0xFF00363D),
  primaryContainer = Color(0xFF004F58),
  onPrimaryContainer = Color(0xFFC4F0F7),
  secondary = Color(0xFF9AD9A5),
  onSecondary = Color(0xFF0E3818),
  secondaryContainer = Color(0xFF20512D),
  onSecondaryContainer = Color(0xFFC9F2D0),
  tertiary = Color(0xFFFFBA69),
  onTertiary = Color(0xFF573100),
  tertiaryContainer = Color(0xFF7C4700),
  onTertiaryContainer = Color(0xFFFFDDB8),
  background = SurfaceDark,
  onBackground = OnSurfaceDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceContainerHighDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceCardDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  outlineVariant = OutlineVariantDark,
)

private fun ginkgoGoldLight() = lightColorScheme(
  primary = Color(0xFF9E5A00),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFFFDDB8),
  onPrimaryContainer = Color(0xFF341A00),
  secondary = Color(0xFF6B532B),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFF5E0BC),
  onSecondaryContainer = Color(0xFF251A04),
  tertiary = Color(0xFF246A5B),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFC6EFE4),
  onTertiaryContainer = Color(0xFF00211A),
  background = SurfaceLight,
  onBackground = OnSurfaceLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceContainerHighLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = SurfaceCardLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  outlineVariant = OutlineVariantLight,
)

private fun ginkgoGoldDark() = darkColorScheme(
  primary = Color(0xFFFFBA68),
  onPrimary = Color(0xFF542D00),
  primaryContainer = Color(0xFF784300),
  onPrimaryContainer = Color(0xFFFFDDB8),
  secondary = Color(0xFFD9C4A0),
  onSecondary = Color(0xFF3B2E13),
  secondaryContainer = Color(0xFF534323),
  onSecondaryContainer = Color(0xFFF5E0BC),
  tertiary = Color(0xFF8CD5C4),
  onTertiary = Color(0xFF00382E),
  tertiaryContainer = Color(0xFF005144),
  onTertiaryContainer = Color(0xFFC6EFE4),
  background = SurfaceDark,
  onBackground = OnSurfaceDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceContainerHighDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceCardDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  outlineVariant = OutlineVariantDark,
)

private fun lotusSakuraLight() = lightColorScheme(
  primary = Color(0xFFB33864),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFFFD9E3),
  onPrimaryContainer = Color(0xFF3E001B),
  secondary = Color(0xFF6A4B8A),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFEDD9FF),
  onSecondaryContainer = Color(0xFF260942),
  tertiary = Color(0xFF337357),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFC5F2DB),
  onTertiaryContainer = Color(0xFF002114),
  background = SurfaceLight,
  onBackground = OnSurfaceLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceContainerHighLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = SurfaceCardLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  outlineVariant = OutlineVariantLight,
)

private fun lotusSakuraDark() = darkColorScheme(
  primary = Color(0xFFFFB0C8),
  onPrimary = Color(0xFF650731),
  primaryContainer = Color(0xFF8C1D4A),
  onPrimaryContainer = Color(0xFFFFD9E3),
  secondary = Color(0xFFD6B9F8),
  onSecondary = Color(0xFF3C1F59),
  secondaryContainer = Color(0xFF533471),
  onSecondaryContainer = Color(0xFFEDD9FF),
  tertiary = Color(0xFF93D8B8),
  onTertiary = Color(0xFF003825),
  tertiaryContainer = Color(0xFF18513A),
  onTertiaryContainer = Color(0xFFC5F2DB),
  background = SurfaceDark,
  onBackground = OnSurfaceDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceContainerHighDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceCardDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  outlineVariant = OutlineVariantDark,
)

private fun libraryIndigoLight() = lightColorScheme(
  primary = Color(0xFF2952A3),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD8E2FF),
  onPrimaryContainer = Color(0xFF001A43),
  secondary = Color(0xFF1B6B7E),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFC3EFFA),
  onSecondaryContainer = Color(0xFF001F27),
  tertiary = Color(0xFF8D6014),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFFDEA8),
  onTertiaryContainer = Color(0xFF2E1A00),
  background = SurfaceLight,
  onBackground = OnSurfaceLight,
  surface = SurfaceLight,
  onSurface = OnSurfaceLight,
  surfaceVariant = SurfaceContainerHighLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = SurfaceCardLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
  outlineVariant = OutlineVariantLight,
)

private fun libraryIndigoDark() = darkColorScheme(
  primary = Color(0xFFAEC6FF),
  onPrimary = Color(0xFF002E6E),
  primaryContainer = Color(0xFF0A3C8B),
  onPrimaryContainer = Color(0xFFD8E2FF),
  secondary = Color(0xFF8AD2E5),
  onSecondary = Color(0xFF003641),
  secondaryContainer = Color(0xFF004E5E),
  onSecondaryContainer = Color(0xFFC3EFFA),
  tertiary = Color(0xFFF9BE6A),
  onTertiary = Color(0xFF4A2E00),
  tertiaryContainer = Color(0xFF6B4600),
  onTertiaryContainer = Color(0xFFFFDEA8),
  background = SurfaceDark,
  onBackground = OnSurfaceDark,
  surface = SurfaceDark,
  onSurface = OnSurfaceDark,
  surfaceVariant = SurfaceContainerHighDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceCardDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
  outlineVariant = OutlineVariantDark,
)

private fun resolvePaletteScheme(palette: AppThemePalette, dark: Boolean): ColorScheme = when (palette) {
  AppThemePalette.ZZU_CRIMSON -> if (dark) zzuCrimsonDark() else zzuCrimsonLight()
  AppThemePalette.MEIHU_TEAL -> if (dark) meihuTealDark() else meihuTealLight()
  AppThemePalette.GINKGO_GOLD -> if (dark) ginkgoGoldDark() else ginkgoGoldLight()
  AppThemePalette.LOTUS_SAKURA -> if (dark) lotusSakuraDark() else lotusSakuraLight()
  AppThemePalette.LIBRARY_INDIGO -> if (dark) libraryIndigoDark() else libraryIndigoLight()
}

private fun ColorScheme.withAppleSurfaceHierarchy(dark: Boolean): ColorScheme {
  return if (dark) {
    copy(
      background = SurfaceDark,
      surface = SurfaceDark,
      surfaceContainerLow = SurfaceCardDark,
      surfaceContainer = SurfaceContainerDark,
      surfaceContainerHigh = SurfaceContainerHighDark,
      outlineVariant = OutlineVariantDark,
    )
  } else {
    copy(
      background = SurfaceLight,
      surface = SurfaceLight,
      surfaceContainerLow = SurfaceCardLight,
      surfaceContainer = SurfaceContainerLight,
      surfaceContainerHigh = SurfaceContainerHighLight,
      outlineVariant = OutlineVariantLight,
    )
  }
}

@Composable
fun ZzuCampusTheme(
  palette: AppThemePalette = AppThemePalette.ZZU_CRIMSON,
  themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
  useDynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    ThemeModeOption.SYSTEM -> isSystemInDarkTheme()
    ThemeModeOption.LIGHT -> false
    ThemeModeOption.DARK -> true
  }

  val context = LocalContext.current
  val view = LocalView.current

  if (!view.isInEditMode) {
    SideEffect {
      val activity = context as? ComponentActivity ?: return@SideEffect
      val barStyle = if (isDark) {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
      } else {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
      }
      activity.enableEdgeToEdge(
        statusBarStyle = barStyle,
        navigationBarStyle = barStyle,
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        activity.window.isNavigationBarContrastEnforced = false
      }
    }
  }

  val colorScheme = when {
    useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      base.withAppleSurfaceHierarchy(isDark)
    }
    else -> resolvePaletteScheme(palette, isDark)
  }

  CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
    )
  }
}
