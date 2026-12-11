package edu.zzu.campushelper.ui.apple

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

enum class AppleHapticType {
  NONE,
  TICK,
  TAP,
  CONFIRM,
  REJECT,
}

@Immutable
class AppleHaptics(private val view: View) {

  /** Subtle crisp tick for tab switching, week stepping, and segmented controls. */
  fun tick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      HapticFeedbackConstants.TEXT_HANDLE_MOVE
    } else {
      HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(constant)
  }

  /** Light tactile tap for cards, buttons, and glass controls. */
  fun tap() {
    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
  }

  /** Crisp confirmation pulse for saving, opening sheets, or toggling key settings. */
  fun confirm() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      HapticFeedbackConstants.CONFIRM
    } else {
      HapticFeedbackConstants.VIRTUAL_KEY
    }
    view.performHapticFeedback(constant)
  }

  /** Distinct rejection/destructive pulse for delete or clear confirmations. */
  fun reject() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      HapticFeedbackConstants.REJECT
    } else {
      HapticFeedbackConstants.LONG_PRESS
    }
    view.performHapticFeedback(constant)
  }

  fun perform(type: AppleHapticType) {
    when (type) {
      AppleHapticType.NONE -> Unit
      AppleHapticType.TICK -> tick()
      AppleHapticType.TAP -> tap()
      AppleHapticType.CONFIRM -> confirm()
      AppleHapticType.REJECT -> reject()
    }
  }
}

@Composable
fun rememberAppleHaptics(): AppleHaptics {
  val view = LocalView.current
  return remember(view) { AppleHaptics(view) }
}
