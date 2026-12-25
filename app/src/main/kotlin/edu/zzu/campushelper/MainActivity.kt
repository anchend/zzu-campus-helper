package edu.zzu.campushelper

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.ViewModelProvider
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.reminder.CampusReminderScheduler
import edu.zzu.campushelper.ui.CampusViewModel
import edu.zzu.campushelper.ui.CampusViewModelFactory
import edu.zzu.campushelper.widget.CampusWidgetUpdater

class MainActivity : ComponentActivity() {

  private lateinit var campusViewModel: CampusViewModel
  private val deepLinkTab = mutableIntStateOf(-1)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    AppLog.init(applicationContext)

    campusViewModel = ViewModelProvider(
      this,
      CampusViewModelFactory(applicationContext) { persistedState ->
        CampusWidgetUpdater.refreshAll(applicationContext)
        CampusReminderScheduler.sync(applicationContext, persistedState)
      },
    )[CampusViewModel::class.java]

    extractTabFromIntent(intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
    }

    setContent {
      ZzuCampusApp(
        viewModel = campusViewModel,
        externalRequestedTab = deepLinkTab.intValue,
        onConsumeExternalTab = { deepLinkTab.intValue = -1 },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractTabFromIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    CampusWidgetUpdater.refreshAll(applicationContext)
  }

  override fun onStop() {
    if (::campusViewModel.isInitialized) {
      campusViewModel.flushSaveNow()
    }
    super.onStop()
  }

  private fun extractTabFromIntent(intent: Intent?) {
    if (intent?.hasExtra(EXTRA_OPEN_TAB) == true) {
      val requested = intent.getIntExtra(EXTRA_OPEN_TAB, -1)
      if (requested in 0..4) {
        deepLinkTab.intValue = requested
      }
      intent.removeExtra(EXTRA_OPEN_TAB)
    }
  }

  companion object {
    const val EXTRA_OPEN_TAB = "extra_open_tab"
  }
}
