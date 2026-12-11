package edu.zzu.campushelper.ui.apple

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Apple-inspired physical spring motion specifications:
 * fast, crisp, responsive, with controlled minimal overshoot.
 */
object AppleSprings {
  val Snappy: SpringSpec<Float> = spring(
    dampingRatio = 0.84f,
    stiffness = 620f,
  )

  val Fluid: SpringSpec<Float> = spring(
    dampingRatio = 0.85f,
    stiffness = 430f,
  )

  val FluidDp: SpringSpec<Dp> = spring(
    dampingRatio = 0.84f,
    stiffness = 440f,
  )

  val FluidIntOffset: SpringSpec<IntOffset> = spring(
    dampingRatio = 0.88f,
    stiffness = 440f,
  )

  val Sheet: SpringSpec<Float> = spring(
    dampingRatio = 0.88f,
    stiffness = 380f,
  )

  val SheetDp: SpringSpec<Dp> = spring(
    dampingRatio = 0.88f,
    stiffness = 380f,
  )

  val SheetIntOffset: SpringSpec<IntOffset> = spring(
    dampingRatio = 0.88f,
    stiffness = 380f,
  )

  val BouncePress: SpringSpec<Float> = spring(
    dampingRatio = 0.68f,
    stiffness = 780f,
  )
}

/**
 * Replaces the heavy default Material gray ripple with tactile spring micro-scaling,
 * subtle press dimming, and native Apple-style haptic feedback.
 */
@Composable
fun Modifier.bounceClick(
  enabled: Boolean = true,
  pressedScale: Float = 0.965f,
  pressedAlpha: Float = 0.88f,
  haptic: AppleHapticType = AppleHapticType.TAP,
  role: Role? = null,
  onClick: () -> Unit,
): Modifier {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val haptics = rememberAppleHaptics()

  val scale by animateFloatAsState(
    targetValue = if (enabled && isPressed) pressedScale else 1f,
    animationSpec = AppleSprings.BouncePress,
    label = "appleBounceScale",
  )
  val alpha by animateFloatAsState(
    targetValue = if (enabled && isPressed) pressedAlpha else 1f,
    animationSpec = AppleSprings.Snappy,
    label = "appleBounceAlpha",
  )

  return this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
      this.alpha = alpha
    }
    .clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      role = role,
      onClick = {
        haptics.perform(haptic)
        onClick()
      },
    )
}
