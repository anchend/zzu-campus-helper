package edu.zzu.campushelper

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.zzu.campushelper.ai.AssistantScreen
import edu.zzu.campushelper.data.CampusDefaults
import edu.zzu.campushelper.data.PortalImportMode
import edu.zzu.campushelper.debug.DebugHooks
import edu.zzu.campushelper.ui.AppSettingsSheet
import edu.zzu.campushelper.ui.CampusViewModel
import edu.zzu.campushelper.ui.CampusViewModelFactory
import edu.zzu.campushelper.ui.apple.AmbientPageBackground
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.AppleSprings
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.backdropBlurIfSupported
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.canteen.CanteenScreen
import edu.zzu.campushelper.ui.canteen.MapShopImportOverlay
import edu.zzu.campushelper.ui.ddl.DdlScreen
import edu.zzu.campushelper.ui.gpa.GpaScreen
import edu.zzu.campushelper.ui.importer.PortalImportOverlay
import edu.zzu.campushelper.ui.schedule.ScheduleScreen
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.ThemePickerSheet
import edu.zzu.campushelper.ui.theme.ZzuCampusTheme
import kotlinx.coroutines.launch

private data class CampusTab(
  val label: String,
  val icon: ImageVector,
)

private val campusTabs = listOf(
  CampusTab("课表", Icons.Rounded.CalendarMonth),
  CampusTab("DDL", Icons.Rounded.EventAvailable),
  CampusTab("助手", Icons.Rounded.AutoAwesome),
  CampusTab("绩点", Icons.Rounded.Calculate),
  CampusTab("干饭", Icons.Rounded.RestaurantMenu),
)

private val FloatingNavBarHeight = 62.dp
private val FloatingNavBarBottomMargin = 10.dp

@Composable
fun ZzuCampusApp(
  modifier: Modifier = Modifier,
  viewModel: CampusViewModel = viewModel(factory = CampusViewModelFactory(LocalContext.current)),
  externalRequestedTab: Int = -1,
  onConsumeExternalTab: () -> Unit = {},
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val loadWarning by viewModel.loadWarning.collectAsStateWithLifecycle()
  val ctx = LocalContext.current
  var selectedTab by rememberSaveable {
    mutableIntStateOf(ctx.getSharedPreferences("app_settings", 0).getInt("start", 0).coerceIn(0, 4))
  }
  var portalImportMode by remember { mutableStateOf<PortalImportMode?>(null) }
  var showMapImport by remember { mutableStateOf(false) }
  var showThemePicker by remember { mutableStateOf(false) }
  var showSettings by remember { mutableStateOf(false) }
  var openAI by remember { mutableStateOf(false) }
  var prefillDdlCourseName by remember { mutableStateOf<String?>(null) }

  val globalSnackbarHost = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()

  LaunchedEffect(externalRequestedTab) {
    if (externalRequestedTab in 0..4) {
      selectedTab = externalRequestedTab
      onConsumeExternalTab()
    }
  }

  LaunchedEffect(loadWarning) {
    val warn = loadWarning
    if (!warn.isNullOrBlank()) {
      globalSnackbarHost.showSnackbar(message = warn, duration = SnackbarDuration.Long)
      viewModel.dismissLoadWarning()
    }
  }

  val scheduleCourseNames = remember(state.courses) {
    state.courses.map { it.name }.distinct()
  }

  ZzuCampusTheme(
    palette = state.themePalette,
    themeMode = state.themeMode,
    useDynamicColor = state.useDynamicColor,
  ) {
    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomNavClearance = navBarInsetBottom + FloatingNavBarHeight + FloatingNavBarBottomMargin + 12.dp
    val density = LocalDensity.current

    val anyGlassSheetVisible = showSettings || showThemePicker
    val backdropScale by animateFloatAsState(
      targetValue = if (anyGlassSheetVisible) 0.985f else 1f,
      animationSpec = AppleSprings.Sheet,
      label = "glassSheetBackdropScale",
    )
    val backdropBlurDp by animateDpAsState(
      targetValue = if (anyGlassSheetVisible) 10.dp else 0.dp,
      animationSpec = AppleSprings.SheetDp,
      label = "glassSheetBackdropBlur",
    )
    val backdropBlurPx = with(density) { backdropBlurDp.toPx() }

    CompositionLocalProvider(LocalBottomNavClearance provides bottomNavClearance) {
      Box(modifier = modifier.fillMaxSize()) {
        // Main app layer (receives subtle depth scale + API 31+ RenderEffect blur whenever Settings or Theme sheet opens)
        AmbientPageBackground(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = backdropScale
              scaleY = backdropScale
            }
            .backdropBlurIfSupported(backdropBlurPx),
        ) {
          AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
              val direction = if (targetState > initialState) 1 else -1
              (fadeIn(animationSpec = tween(210)) +
                slideInHorizontally(
                  animationSpec = AppleSprings.FluidIntOffset,
                  initialOffsetX = { (it * 0.05f * direction).toInt() },
                )) togetherWith
                (fadeOut(animationSpec = tween(150)) +
                  slideOutHorizontally(
                    animationSpec = AppleSprings.FluidIntOffset,
                    targetOffsetX = { (-it * 0.04f * direction).toInt() },
                  ))
            },
            label = "campusTabContent",
          ) { tab ->
            when (tab) {
              0 -> ScheduleScreen(
                currentWeek = state.currentWeek,
                semesterStartDateIso = state.semesterStartDateIso,
                showWeekend = state.showWeekend,
                showNonCurrentWeekCourses = state.showNonCurrentWeekCourses,
                selectedCampus = state.selectedCampus,
                courses = state.courses,
                exams = state.exams,
                onWeekChange = viewModel::setCurrentWeek,
                onSetSemesterStartDate = viewModel::setSemesterStartDate,
                onToggleWeekend = viewModel::setShowWeekend,
                onToggleNonCurrentWeekCourses = viewModel::setShowNonCurrentWeekCourses,
                onSaveCourse = viewModel::addOrUpdateCourse,
                onDeleteCourse = viewModel::deleteCourse,
                onSaveExam = viewModel::upsertExam,
                onDeleteExam = viewModel::deleteExam,
                onClearCourses = viewModel::clearCourses,
                onRestoreSamples = viewModel::restoreSampleCourses,
                onOpenPortalImport = { portalImportMode = PortalImportMode.COURSES },
                onOpenExamImport = { portalImportMode = PortalImportMode.EXAMS },
                onOpenSettings = {
                  haptics.confirm()
                  showSettings = true
                },
                onCreateDdlFromCourse = { courseName ->
                  prefillDdlCourseName = courseName
                  selectedTab = 1
                },
              )

              1 -> DdlScreen(
                ddls = state.ddls,
                scheduleCourseNames = scheduleCourseNames,
                prefillCourseName = prefillDdlCourseName,
                onConsumePrefillCourse = { prefillDdlCourseName = null },
                onSaveDdl = viewModel::saveDdl,
                onToggleDone = viewModel::toggleDdlDone,
                onDeleteDdl = viewModel::deleteDdl,
                onClearCompleted = viewModel::clearCompletedDdls,
                onRestoreDdls = viewModel::restoreDdls,
                onOpenSettings = {
                  haptics.confirm()
                  showSettings = true
                },
              )

              2 -> AssistantScreen(
                state = state,
                onAdd = viewModel::addAssistantTask,
                openAI = openAI,
                onOpened = { openAI = false },
                onOpenAppSettings = {
                  haptics.confirm()
                  showSettings = true
                },
              )

              3 -> GpaScreen(
                courses = state.gpaCourses,
                mode = state.gpaMode,
                priorCredits = state.priorCredits,
                priorGpa = state.priorGpa,
                onModeChange = viewModel::setGpaMode,
                onUpdatePrior = viewModel::updatePriorBaseline,
                onScoreChange = viewModel::updateGpaCourseScore,
                onToggleLocked = viewModel::toggleGpaCourseLocked,
                onSetAllLocked = viewModel::setAllGpaCoursesLocked,
                onToggleCountInGpa = viewModel::toggleGpaCourseCountInGpa,
                onSaveCourse = viewModel::saveGpaCourse,
                onRestoreCourse = viewModel::restoreGpaCourse,
                onRestoreCourses = viewModel::restoreGpaCourses,
                onDeleteCourse = viewModel::deleteGpaCourse,
                onClearAllCourses = viewModel::clearGpaCourses,
                onImportFromSchedule = viewModel::importGpaCoursesFromSchedule,
                onOpenPortalImport = { portalImportMode = PortalImportMode.GRADES },
                onOpenSettings = {
                  haptics.confirm()
                  showSettings = true
                },
              )

              else -> CanteenScreen(
                selectedCampus = state.selectedCampus,
                spots = state.canteenSpots,
                recentDraws = state.recentDraws,
                excludeRecentDraws = state.excludeRecentCanteenDraws,
                onSelectCampus = viewModel::setSelectedCampus,
                onToggleExcludeRecentDraws = viewModel::setExcludeRecentCanteenDraws,
                onRecordDraw = viewModel::recordCanteenDraw,
                onSaveSpot = viewModel::saveCanteenSpot,
                onRestoreSpot = viewModel::restoreCanteenSpot,
                onDeleteSpot = viewModel::deleteCanteenSpot,
                onRestoreDefaults = viewModel::restoreDefaultCanteenSpots,
                onOpenMapImport = { showMapImport = true },
                onOpenSettings = {
                  haptics.confirm()
                  showSettings = true
                },
              )
            }
          }

          // Soft bottom edge-fade mist behind the floating capsule
          val hideBottomNavForChatIme = selectedTab == 2 && WindowInsets.ime.getBottom(density) > 0
          if (!hideBottomNavForChatIme) {
            Box(
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomNavClearance + 22.dp)
                .background(
                  brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                      0.0f to Color.Transparent,
                      0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.42f),
                      1.0f to MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                    ),
                  ),
                ),
            )

            FloatingLiquidNavBar(
              selectedTab = selectedTab,
              onSelectTab = { index ->
                if (selectedTab != index) {
                  selectedTab = index
                }
              },
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = FloatingNavBarBottomMargin),
            )
          }

          SnackbarHost(
            hostState = globalSnackbarHost,
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = bottomNavClearance),
          )
        }

        // Unified Liquid Glass Preferences & Tools Center Sheet
        AppSettingsSheet(
          visible = showSettings,
          state = state,
          onClose = { showSettings = false },
          onOpenTheme = {
            showSettings = false
            showThemePicker = true
          },
          onOpenAssistantSettings = {
            showSettings = false
            openAI = true
            selectedTab = 2
          },
          onToggleDdlReminder = viewModel::setDdlReminderEnabled,
          onToggleClassReminder = viewModel::setClassReminderEnabled,
          onExportBackupJson = viewModel::exportBackupJson,
          onRestoreBackupJson = viewModel::restoreFromBackupJson,
          onShowMessage = { msg ->
            scope.launch {
              globalSnackbarHost.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            }
          },
          onSeedDemoData = {
            DebugHooks.buildDemoStateOrNull()?.let { demo ->
              viewModel.replaceAllState(demo)
              scope.launch {
                globalSnackbarHost.showSnackbar(
                  message = "已灌入 Debug 演示数据（含课表、考试与 DDL）",
                  duration = SnackbarDuration.Short,
                )
              }
            }
          },
        )

        // In-window spring Liquid Glass Theme Picker Sheet
        ThemePickerSheet(
          visible = showThemePicker,
          currentPalette = state.themePalette,
          currentMode = state.themeMode,
          useDynamicColor = state.useDynamicColor,
          onSelectPalette = viewModel::setThemePalette,
          onSelectMode = viewModel::setThemeMode,
          onToggleDynamicColor = viewModel::setUseDynamicColor,
          onDismiss = { showThemePicker = false },
        )

        // Full-screen in-window WebView overlays
        portalImportMode?.let { mode ->
          PortalImportOverlay(
            mode = mode,
            hasSamplePriorBaseline = state.hasSamplePriorBaseline,
            onDismiss = { portalImportMode = null },
            onImportCourses = viewModel::importCourses,
            onSemesterStartDetected = viewModel::setSemesterStartDate,
            onImportGrades = viewModel::importGpaCourses,
            onImportExams = viewModel::importExams,
          )
        }

        if (showMapImport) {
          MapShopImportOverlay(
            initialCampus = state.selectedCampus,
            onDismiss = { showMapImport = false },
            onImportSpots = viewModel::importCanteenSpots,
            onCampusSelected = viewModel::setSelectedCampus,
          )
        }
      }
    }
  }
}

@Composable
private fun FloatingLiquidNavBar(
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val primary = MaterialTheme.colorScheme.primary
  val activePillFill = if (isDark) {
    primary.copy(alpha = 0.24f)
  } else {
    primary.copy(alpha = 0.13f)
  }
  val activePillBorder = if (isDark) {
    Color.White.copy(alpha = 0.16f)
  } else {
    Color.White.copy(alpha = 0.72f)
  }

  LiquidGlassSurface(
    shape = CircleShape,
    elevation = if (isDark) 18.dp else 14.dp,
    blurRadius = 20.dp,
    modifier = modifier
      .fillMaxWidth()
      .height(FloatingNavBarHeight),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(5.dp),
    ) {
      val slotWidth = maxWidth / campusTabs.size
      val indicatorOffset by animateDpAsState(
        targetValue = slotWidth * selectedTab,
        animationSpec = AppleSprings.FluidDp,
        label = "floatingNavActivePillOffset",
      )

      Box(
        modifier = Modifier
          .offset(x = indicatorOffset)
          .width(slotWidth)
          .fillMaxHeight()
          .clip(CircleShape)
          .background(activePillFill)
          .border(width = 0.5.dp, color = activePillBorder, shape = CircleShape),
      )

      Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        campusTabs.forEachIndexed { index, tab ->
          val isSelected = selectedTab == index
          val contentColor by animateColorAsState(
            targetValue = if (isSelected) {
              primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.85f else 0.78f)
            },
            animationSpec = tween(durationMillis = 180),
            label = "navItemColor",
          )
          val iconScale by animateFloatAsState(
            targetValue = if (isSelected) 1.08f else 1f,
            animationSpec = AppleSprings.Snappy,
            label = "navItemIconScale",
          )

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(CircleShape)
              .semantics { selected = isSelected }
              .bounceClick(
                pressedScale = 0.94f,
                pressedAlpha = 0.90f,
                haptic = AppleHapticType.TICK,
                role = Role.Tab,
                onClick = { onSelectTab(index) },
              ),
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = tab.label,
              tint = contentColor,
              modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                  scaleX = iconScale
                  scaleY = iconScale
                },
            )
            Text(
              text = tab.label,
              color = contentColor,
              fontSize = 10.5.sp,
              lineHeight = 12.5.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
          }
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
