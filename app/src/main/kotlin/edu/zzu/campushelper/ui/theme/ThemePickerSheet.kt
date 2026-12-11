package edu.zzu.campushelper.ui.theme

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.AppThemePalette
import edu.zzu.campushelper.model.ThemeModeOption
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.AppleSprings
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.defaultLiquidGlassStyle
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import kotlin.math.roundToInt

@Composable
fun ThemePickerSheet(
  visible: Boolean = true,
  currentPalette: AppThemePalette,
  currentMode: ThemeModeOption,
  useDynamicColor: Boolean,
  onSelectPalette: (AppThemePalette) -> Unit,
  onSelectMode: (ThemeModeOption) -> Unit,
  onToggleDynamicColor: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val haptics = rememberAppleHaptics()
  val density = LocalDensity.current

  BackHandler(enabled = visible) {
    haptics.tap()
    onDismiss()
  }

  var rawDragOffsetPx by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(visible) {
    if (!visible) rawDragOffsetPx = 0f
  }
  val animatedDragOffsetPx by animateFloatAsState(
    targetValue = rawDragOffsetPx,
    animationSpec = AppleSprings.Sheet,
    label = "themeSheetDragOffset",
  )
  val dismissThresholdPx = with(density) { 104.dp.toPx() }

  // Solid elevated inner group surface (strictly avoids glass-on-glass inside the glass sheet shell)
  val groupedCardColor = if (isDark) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // Progressive dimmed scrim
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(animationSpec = tween(220)),
      exit = fadeOut(animationSpec = tween(170)),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = if (isDark) 0.52f else 0.28f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              haptics.tap()
              onDismiss()
            },
          ),
      )
    }

    // Spring-animated floating Liquid Glass Sheet container
    AnimatedVisibility(
      visible = visible,
      modifier = Modifier.align(Alignment.BottomCenter),
      enter = slideInVertically(
        animationSpec = AppleSprings.SheetIntOffset,
        initialOffsetY = { it },
      ) + fadeIn(animationSpec = tween(190)),
      exit = slideOutVertically(
        animationSpec = AppleSprings.SheetIntOffset,
        targetOffsetY = { it },
      ) + fadeOut(animationSpec = tween(160)),
    ) {
      LiquidGlassSurface(
        shape = RoundedCornerShape(28.dp),
        style = defaultLiquidGlassStyle(elevated = true),
        elevation = 24.dp,
        blurRadius = 24.dp,
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .offset { IntOffset(0, animatedDragOffsetPx.roundToInt().coerceAtLeast(0)) }
          // Consume empty-area taps inside the sheet so they never pass through to the dismiss scrim
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Draggable Grabber + Header region (keeps verticalScroll on palettes free from gesture conflict)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                  rawDragOffsetPx = (rawDragOffsetPx + delta).coerceAtLeast(0f)
                },
                onDragStopped = { velocity ->
                  if (rawDragOffsetPx > dismissThresholdPx || velocity > 1400f) {
                    haptics.tap()
                    rawDragOffsetPx = 0f
                    onDismiss()
                  } else {
                    rawDragOffsetPx = 0f
                  }
                },
              ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Apple Grabber Handle
            Box(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .width(38.dp)
                  .height(4.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)),
              )
            }

            // Header with close button
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "个性主题外观",
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                  text = "为你的郑大校园日常选一套顺眼的配色方案",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(groupedCardColor)
                  .bounceClick(
                    pressedScale = 0.92f,
                    haptic = AppleHapticType.TAP,
                    onClick = onDismiss,
                  ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "关闭主题选择",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          // Light / Dark / System Segmented Control (Apple style)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "外观模式",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            AppleModeSegmentedControl(
              currentMode = currentMode,
              onSelectMode = onSelectMode,
            )
          }

          // 5 ZZU-inspired Color Palettes in one solid grouped Apple card
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "郑大专属配色",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = groupedCardColor,
              tonalElevation = 0.dp,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                AppThemePalette.entries.forEachIndexed { idx, palette ->
                  val isSelected = !useDynamicColor && currentPalette == palette
                  val swatchColor = Color(palette.previewColorHex)
                  val rowBg by animateColorAsState(
                    targetValue = if (isSelected) {
                      MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.08f)
                    } else {
                      Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "paletteRowBg",
                  )

                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .background(rowBg)
                      .semantics {
                        contentDescription = "${palette.label}，${palette.subtitle}"
                        selected = isSelected
                      }
                      .bounceClick(
                        pressedScale = 0.985f,
                        pressedAlpha = 0.92f,
                        haptic = AppleHapticType.TICK,
                        role = Role.RadioButton,
                        onClick = {
                          onToggleDynamicColor(false)
                          onSelectPalette(palette)
                        },
                      )
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                          width = if (isSelected) 2.dp else 0.5.dp,
                          color = if (isSelected) {
                            Color.White.copy(alpha = 0.85f)
                          } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                          },
                          shape = CircleShape,
                        ),
                      contentAlignment = Alignment.Center,
                    ) {
                      androidx.compose.animation.AnimatedVisibility(
                        visible = isSelected,
                        enter = scaleIn(AppleSprings.Snappy) + fadeIn(tween(140)),
                        exit = scaleOut(AppleSprings.Snappy) + fadeOut(tween(120)),
                      ) {
                        Icon(
                          Icons.Rounded.Check,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(17.dp),
                        )
                      }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = palette.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = palette.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (isSelected) {
                      Text(
                        text = "使用中",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }

                  if (idx < AppThemePalette.entries.lastIndex) {
                    AppleHairlineDivider(startIndent = 58.dp, endIndent = 14.dp)
                  }
                }
              }
            }
          }

          // Android 12+ Material You Dynamic Color
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = groupedCardColor,
              tonalElevation = 0.dp,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "跟随壁纸动态取色 (Material You)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "开启后自动提取手机桌面壁纸主色",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                  checked = useDynamicColor,
                  onCheckedChange = { enabled ->
                    haptics.confirm()
                    onToggleDynamicColor(enabled)
                  },
                )
              }
            }
          }

          Spacer(Modifier.height(4.dp))
        }
      }
    }
  }
}

@Composable
private fun AppleModeSegmentedControl(
  currentMode: ThemeModeOption,
  onSelectMode: (ThemeModeOption) -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val entries = ThemeModeOption.entries
  val selectedIdx = entries.indexOf(currentMode).coerceAtLeast(0)

  val trackColor = if (isDark) {
    Color.Black.copy(alpha = 0.36f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
  }
  val thumbColor = if (isDark) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    Color.White
  }

  // Concentric geometry: outer 14.dp - padding 3.dp = inner thumb 11.dp
  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .height(40.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(trackColor)
      .padding(3.dp),
  ) {
    val slotWidth = maxWidth / entries.size
    val thumbOffset by animateDpAsState(
      targetValue = slotWidth * selectedIdx,
      animationSpec = AppleSprings.FluidDp,
      label = "themeModeThumbOffset",
    )

    Box(
      modifier = Modifier
        .offset(x = thumbOffset)
        .width(slotWidth)
        .fillMaxHeight()
        .clip(RoundedCornerShape(11.dp))
        .background(thumbColor)
        .border(
          width = 0.5.dp,
          color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
          shape = RoundedCornerShape(11.dp),
        ),
    )

    Row(modifier = Modifier.fillMaxSize()) {
      entries.forEach { mode ->
        val isSelected = mode == currentMode
        val labelColor by animateColorAsState(
          targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSurface
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          animationSpec = tween(160),
          label = "modeSegmentColor",
        )

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(11.dp))
            .semantics { selected = isSelected }
            .bounceClick(
              pressedScale = 0.96f,
              haptic = AppleHapticType.TICK,
              role = Role.RadioButton,
              onClick = { onSelectMode(mode) },
            ),
        ) {
          Text(
            text = mode.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
          )
        }
      }
    }
  }
}
