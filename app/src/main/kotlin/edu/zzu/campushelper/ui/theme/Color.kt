package edu.zzu.campushelper.ui.theme

import androidx.compose.ui.graphics.Color

// 郑大红 (ZZU Crimson) + 眉湖青 (Meihu Teal) + 银杏暖金 (Ginkgo Gold)
val ZzuCrimson = Color(0xFF9B1B30)
val ZzuCrimsonDark = Color(0xFFFFB2B9)
val ZzuCrimsonContainer = Color(0xFFFFDADB)
val ZzuOnCrimsonContainer = Color(0xFF40000D)

val MeihuTeal = Color(0xFF15616D)
val MeihuTealDark = Color(0xFF8BD0DC)
val MeihuTealContainer = Color(0xFFCCEFF5)
val MeihuOnTealContainer = Color(0xFF001F25)

val GinkgoGold = Color(0xFFA66000)
val GinkgoGoldDark = Color(0xFFFFBA69)
val GinkgoGoldContainer = Color(0xFFFFDDB8)
val GinkgoOnGoldContainer = Color(0xFF361D00)

// Apple-style Light Elevation Hierarchy (#F2F2F7 canvas -> #FFFFFF elevated cards)
val SurfaceLight = Color(0xFFF2F2F7)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceContainerLight = Color(0xFFF7F7FA)
val SurfaceContainerHighLight = Color(0xFFEAEAF0)
val OnSurfaceLight = Color(0xFF1C1C1E)
val OnSurfaceVariantLight = Color(0xFF636366)
val OutlineVariantLight = Color(0xFFC6C6C8)

// Apple-style Dark Elevation Hierarchy (#000000 canvas -> #1C1C1E / #2C2C2E stepped charcoal)
val SurfaceDark = Color(0xFF000000)
val SurfaceCardDark = Color(0xFF1C1C1E)
val SurfaceContainerDark = Color(0xFF242426)
val SurfaceContainerHighDark = Color(0xFF2C2C2E)
val OnSurfaceDark = Color(0xFFF2F2F7)
val OnSurfaceVariantDark = Color(0xFF98989D)
val OutlineVariantDark = Color(0xFF3A3A3C)

// Course block palette (refined contrast across light & dark surfaces)
val CourseColors = listOf(
  Color(0xFFA62138), // 郑大红
  Color(0xFF146B78), // 眉湖青
  Color(0xFF2A7A4B), // 荷园绿
  Color(0xFFC26A0A), // 银杏金
  Color(0xFF635199), // 图书馆紫
  Color(0xFF2158D6), // 科教蓝
)
