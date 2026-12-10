package edu.zzu.campushelper.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import edu.zzu.campushelper.model.AppThemePalette
import edu.zzu.campushelper.model.ThemeModeOption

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
  surfaceVariant = SurfaceContainerLight,
  onSurfaceVariant = OnSurfaceVariantLight,
  surfaceContainerLow = Color.White,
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
  surfaceVariant = SurfaceContainerDark,
  onSurfaceVariant = OnSurfaceVariantDark,
  surfaceContainerLow = SurfaceContainerDark,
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
  background = Color(0xFFF5FAFA),
  onBackground = Color(0xFF171D1E),
  surface = Color(0xFFF5FAFA),
  onSurface = Color(0xFF171D1E),
  surfaceVariant = Color(0xFFE7F0F1),
  onSurfaceVariant = Color(0xFF3F484A),
  surfaceContainerLow = Color.White,
  surfaceContainer = Color(0xFFECF3F4),
  surfaceContainerHigh = Color(0xFFE2ECEE),
  outlineVariant = Color(0xFFBFC8CA),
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
  background = Color(0xFF0F1415),
  onBackground = Color(0xFFDFE3E4),
  surface = Color(0xFF0F1415),
  onSurface = Color(0xFFDFE3E4),
  surfaceVariant = Color(0xFF1B2223),
  onSurfaceVariant = Color(0xFFBFC8CA),
  surfaceContainerLow = Color(0xFF171D1E),
  surfaceContainer = Color(0xFF1B2223),
  surfaceContainerHigh = Color(0xFF252D2E),
  outlineVariant = Color(0xFF3F484A),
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
  background = Color(0xFFFCF9F4),
  onBackground = Color(0xFF1F1B16),
  surface = Color(0xFFFCF9F4),
  onSurface = Color(0xFF1F1B16),
  surfaceVariant = Color(0xFFF3ECE2),
  onSurfaceVariant = Color(0xFF504538),
  surfaceContainerLow = Color.White,
  surfaceContainer = Color(0xFFF5EFE6),
  surfaceContainerHigh = Color(0xFFEDE5DA),
  outlineVariant = Color(0xFFD5C4B2),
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
  background = Color(0xFF17130E),
  onBackground = Color(0xFFEBE1D6),
  surface = Color(0xFF17130E),
  onSurface = Color(0xFFEBE1D6),
  surfaceVariant = Color(0xFF241E17),
  onSurfaceVariant = Color(0xFFD5C4B2),
  surfaceContainerLow = Color(0xFF1F1A14),
  surfaceContainer = Color(0xFF241E17),
  surfaceContainerHigh = Color(0xFF2E271E),
  outlineVariant = Color(0xFF504538),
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
  background = Color(0xFFFDF8FA),
  onBackground = Color(0xFF201A1C),
  surface = Color(0xFFFDF8FA),
  onSurface = Color(0xFF201A1C),
  surfaceVariant = Color(0xFFF4EBF0),
  onSurfaceVariant = Color(0xFF524349),
  surfaceContainerLow = Color.White,
  surfaceContainer = Color(0xFFF6EEF2),
  surfaceContainerHigh = Color(0xFFEEE3E8),
  outlineVariant = Color(0xFFD8C1CA),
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
  background = Color(0xFF161114),
  onBackground = Color(0xFFECE0E4),
  surface = Color(0xFF161114),
  onSurface = Color(0xFFECE0E4),
  surfaceVariant = Color(0xFF231B20),
  onSurfaceVariant = Color(0xFFD8C1CA),
  surfaceContainerLow = Color(0xFF1E171B),
  surfaceContainer = Color(0xFF231B20),
  surfaceContainerHigh = Color(0xFF2D2329),
  outlineVariant = Color(0xFF524349),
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
  background = Color(0xFFF7F9FD),
  onBackground = Color(0xFF1A1C21),
  surface = Color(0xFFF7F9FD),
  onSurface = Color(0xFF1A1C21),
  surfaceVariant = Color(0xFFE9EEF7),
  onSurfaceVariant = Color(0xFF444752),
  surfaceContainerLow = Color.White,
  surfaceContainer = Color(0xFFEDF1F9),
  surfaceContainerHigh = Color(0xFFE3E8F2),
  outlineVariant = Color(0xFFC4C8D6),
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
  background = Color(0xFF111318),
  onBackground = Color(0xFFE2E3EB),
  surface = Color(0xFF111318),
  onSurface = Color(0xFFE2E3EB),
  surfaceVariant = Color(0xFF1C2029),
  onSurfaceVariant = Color(0xFFC4C8D6),
  surfaceContainerLow = Color(0xFF181B23),
  surfaceContainer = Color(0xFF1C2029),
  surfaceContainerHigh = Color(0xFF262B36),
  outlineVariant = Color(0xFF444752),
)

private fun resolvePaletteScheme(palette: AppThemePalette, dark: Boolean): ColorScheme = when (palette) {
  AppThemePalette.ZZU_CRIMSON -> if (dark) zzuCrimsonDark() else zzuCrimsonLight()
  AppThemePalette.MEIHU_TEAL -> if (dark) meihuTealDark() else meihuTealLight()
  AppThemePalette.GINKGO_GOLD -> if (dark) ginkgoGoldDark() else ginkgoGoldLight()
  AppThemePalette.LOTUS_SAKURA -> if (dark) lotusSakuraDark() else lotusSakuraLight()
  AppThemePalette.LIBRARY_INDIGO -> if (dark) libraryIndigoDark() else libraryIndigoLight()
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

  val colorScheme = when {
    useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    else -> resolvePaletteScheme(palette, isDark)
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
