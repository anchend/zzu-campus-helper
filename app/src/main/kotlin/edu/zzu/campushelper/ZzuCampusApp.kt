package edu.zzu.campushelper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.PortalImportMode
import edu.zzu.campushelper.ui.CampusViewModel
import edu.zzu.campushelper.ui.CampusViewModelFactory
import edu.zzu.campushelper.ui.canteen.CanteenScreen
import edu.zzu.campushelper.ui.canteen.MapShopImportOverlay
import edu.zzu.campushelper.ui.ddl.DdlScreen
import edu.zzu.campushelper.ui.gpa.GpaScreen
import edu.zzu.campushelper.ui.importer.PortalImportOverlay
import edu.zzu.campushelper.ui.schedule.ScheduleScreen
import edu.zzu.campushelper.ui.theme.ThemePickerSheet
import edu.zzu.campushelper.ui.theme.ZzuCampusTheme

private data class CampusTab(
  val label: String,
  val icon: ImageVector,
)

private val campusTabs = listOf(
  CampusTab("课表", Icons.Rounded.CalendarMonth),
  CampusTab("DDL", Icons.Rounded.EventAvailable),
  CampusTab("绩点", Icons.Rounded.Calculate),
  CampusTab("干饭", Icons.Rounded.RestaurantMenu),
)

@Composable
fun ZzuCampusApp(
  modifier: Modifier = Modifier,
  viewModel: CampusViewModel = viewModel(factory = CampusViewModelFactory(LocalContext.current)),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var portalImportMode by remember { mutableStateOf<PortalImportMode?>(null) }
  var showMapImport by remember { mutableStateOf(false) }
  var showThemePicker by remember { mutableStateOf(false) }

  ZzuCampusTheme(
    palette = state.themePalette,
    themeMode = state.themeMode,
    useDynamicColor = state.useDynamicColor,
  ) {
    Surface(
      modifier = modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
          modifier = Modifier.fillMaxSize(),
          bottomBar = {
            NavigationBar {
              campusTabs.forEachIndexed { index, tab ->
                NavigationBarItem(
                  selected = selectedTab == index,
                  onClick = { selectedTab = index },
                  icon = { Icon(tab.icon, contentDescription = tab.label) },
                  label = { Text(tab.label) },
                )
              }
            }
          },
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(bottom = innerPadding.calculateBottomPadding()),
          ) {
            when (selectedTab) {
              0 -> ScheduleScreen(
                currentWeek = state.currentWeek,
                semesterStartDateIso = state.semesterStartDateIso,
                courses = state.courses,
                onWeekChange = viewModel::setCurrentWeek,
                onSetSemesterStartDate = viewModel::setSemesterStartDate,
                onSaveCourse = viewModel::addOrUpdateCourse,
                onDeleteCourse = viewModel::deleteCourse,
                onClearCourses = viewModel::clearCourses,
                onRestoreSamples = viewModel::restoreSampleCourses,
                onOpenPortalImport = { portalImportMode = PortalImportMode.COURSES },
                onOpenThemePicker = { showThemePicker = true },
              )
              1 -> DdlScreen(
                ddls = state.ddls,
                onSaveDdl = viewModel::saveDdl,
                onToggleDone = viewModel::toggleDdlDone,
                onDeleteDdl = viewModel::deleteDdl,
                onOpenThemePicker = { showThemePicker = true },
              )
              2 -> GpaScreen(
                courses = state.gpaCourses,
                mode = state.gpaMode,
                priorCredits = state.priorCredits,
                priorGpa = state.priorGpa,
                onModeChange = viewModel::setGpaMode,
                onUpdatePrior = viewModel::updatePriorBaseline,
                onScoreChange = viewModel::updateGpaCourseScore,
                onAddCourse = viewModel::addGpaCourse,
                onRestoreCourse = viewModel::restoreGpaCourse,
                onDeleteCourse = viewModel::deleteGpaCourse,
                onImportFromSchedule = viewModel::importGpaCoursesFromSchedule,
                onOpenPortalImport = { portalImportMode = PortalImportMode.GRADES },
                onOpenThemePicker = { showThemePicker = true },
              )
              else -> CanteenScreen(
                spots = state.canteenSpots,
                recentDraws = state.recentDraws,
                onRecordDraw = viewModel::recordCanteenDraw,
                onAddCustomSpot = viewModel::addCustomCanteenSpot,
                onRestoreSpot = viewModel::restoreCanteenSpot,
                onDeleteSpot = viewModel::deleteCanteenSpot,
                onRestoreDefaults = viewModel::restoreDefaultCanteenSpots,
                onOpenMapImport = { showMapImport = true },
                onOpenThemePicker = { showThemePicker = true },
              )
            }
          }
        }

        // Full-screen in-window overlays (avoiding Dialog+WebView blank surface issues on Android OEMs)
        portalImportMode?.let { mode ->
          PortalImportOverlay(
            mode = mode,
            onDismiss = { portalImportMode = null },
            onImportCourses = viewModel::importCourses,
            onSemesterStartDetected = viewModel::setSemesterStartDate,
            onImportGrades = viewModel::importGpaCourses,
          )
        }

        if (showMapImport) {
          MapShopImportOverlay(
            onDismiss = { showMapImport = false },
            onImportSpots = viewModel::importCanteenSpots,
          )
        }

        if (showThemePicker) {
          ThemePickerSheet(
            currentPalette = state.themePalette,
            currentMode = state.themeMode,
            useDynamicColor = state.useDynamicColor,
            onSelectPalette = viewModel::setThemePalette,
            onSelectMode = viewModel::setThemeMode,
            onToggleDynamicColor = viewModel::setUseDynamicColor,
            onDismiss = { showThemePicker = false },
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ZzuCampusAppPreview() {
  ZzuCampusApp(
    viewModel = CampusViewModel(store = null, initialState = CampusDefaults.createInitialState()),
  )
}
