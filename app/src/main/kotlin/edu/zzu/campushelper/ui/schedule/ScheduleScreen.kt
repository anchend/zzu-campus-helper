package edu.zzu.campushelper.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.CourseColors
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

private val CourseColorNames = listOf("郑大红", "眉湖青", "荷园绿", "银杏金", "图书馆紫", "科教蓝")

@Composable
fun ScheduleScreen(
  currentWeek: Int,
  semesterStartDateIso: String,
  showWeekend: Boolean = true,
  showNonCurrentWeekCourses: Boolean = false,
  selectedCampus: ZzuCampus = ZzuCampus.MAIN,
  courses: List<CourseItem>,
  exams: List<ExamItem> = emptyList(),
  onWeekChange: (Int) -> Unit,
  onSetSemesterStartDate: (String) -> Unit,
  onToggleWeekend: (Boolean) -> Unit = {},
  onToggleNonCurrentWeekCourses: (Boolean) -> Unit = {},
  onSaveCourse: (CourseItem) -> Unit,
  onDeleteCourse: (String) -> Unit,
  onSaveExam: (ExamItem) -> Unit = {},
  onDeleteExam: (String) -> Unit = {},
  onClearCourses: () -> Unit,
  onRestoreSamples: () -> Unit,
  onOpenPortalImport: () -> Unit,
  onOpenExamImport: () -> Unit = {},
  onOpenSettings: () -> Unit,
  onCreateDdlFromCourse: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showSemesterDateDialog by remember { mutableStateOf(false) }
  var showExamManager by remember { mutableStateOf(false) }
  var showExamEditor by remember { mutableStateOf(false) }
  var editingExam by remember { mutableStateOf<ExamItem?>(null) }
  var editingCourse by remember { mutableStateOf<CourseItem?>(null) }
  var inspectedCourse by remember { mutableStateOf<CourseItem?>(null) }
  var showMenu by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val bottomNavClearance = LocalBottomNavClearance.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var todayDate by remember { mutableStateOf(LocalDate.now()) }
  var nowTime by remember { mutableStateOf(LocalTime.now()) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        todayDate = LocalDate.now()
        nowTime = LocalTime.now()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val todayDayOfWeek = todayDate.dayOfWeek.value
  val sessionAnchorWeek = remember { currentWeek.coerceIn(1, 25) }
  val realCurrentWeek = remember(semesterStartDateIso, todayDate) {
    ZzuScheduleMeta.computeRealCurrentWeek(semesterStartDateIso, todayDate)
  }
  val maxDisplayWeek = remember(courses, exams, semesterStartDateIso, sessionAnchorWeek, todayDate) {
    ZzuScheduleMeta.maxDisplayWeek(courses, exams, semesterStartDateIso, sessionAnchorWeek, todayDate)
  }
  val isViewingOtherWeek = realCurrentWeek != null && realCurrentWeek != currentWeek

  val weekDatesForCurrent = remember(semesterStartDateIso, currentWeek, sessionAnchorWeek, todayDate) {
    ZzuScheduleMeta.weekDatesOrFallback(semesterStartDateIso, currentWeek, sessionAnchorWeek, todayDate)
  }
  val weekExams = remember(exams, weekDatesForCurrent) {
    val dateSet = weekDatesForCurrent.toSet()
    exams.filter { it.parsedDate() in dateSet }
      .sortedWith(compareBy({ it.dateIso }, { it.startTime }))
  }
  val hasWeekendExamThisWeek = remember(weekExams) {
    weekExams.any { (it.parsedDate()?.dayOfWeek?.value ?: 1) >= 6 }
  }
  val soonExam = remember(exams, todayDate) {
    exams.filter {
      val d = it.daysUntil(todayDate)
      d != null && d in 0L..7L
    }.minWithOrNull(compareBy({ it.dateIso }, { it.startTime }))
  }

  val activeWeekCourses = remember(courses, currentWeek) {
    courses.filter { it.isActiveInWeek(currentWeek) }
  }
  val inactiveWeekCourses = remember(courses, currentWeek, showNonCurrentWeekCourses) {
    if (!showNonCurrentWeekCourses) {
      emptyList()
    } else {
      courses.filterNot { it.isActiveInWeek(currentWeek) }
    }
  }

  // Next class card strictly anchors to the REAL current week when configured, avoiding confusion while browsing ahead!
  val realWeekForNextCard = realCurrentWeek ?: currentWeek
  val realActiveCourses = remember(courses, realWeekForNextCard) {
    courses.filter { it.isActiveInWeek(realWeekForNextCard) }
  }
  val nextCourse = remember(realActiveCourses, todayDayOfWeek, nowTime) {
    findNextCourse(realActiveCourses, todayDayOfWeek, nowTime)
  }

  val dayToggleBg by animateColorAsState(
    targetValue = if (showWeekend) {
      MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.13f)
    } else {
      Color.Transparent
    },
    animationSpec = tween(180),
    label = "dayToggleBg",
  )
  val dayToggleFg by animateColorAsState(
    targetValue = if (showWeekend) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    animationSpec = tween(180),
    label = "dayToggleFg",
  )

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = bottomNavClearance),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(innerPadding)
        .padding(horizontal = 8.dp),
    ) {
      Spacer(Modifier.height(4.dp))

      // Floating Liquid Glass Top Control Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left: Week Switcher Glass Capsule
        LiquidGlassSurface(
          shape = CircleShape,
          elevation = if (isDark) 10.dp else 8.dp,
          blurRadius = 14.dp,
          modifier = Modifier.height(36.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxHeight()
              .padding(horizontal = 2.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .bounceClick(
                  pressedScale = 0.90f,
                  haptic = AppleHapticType.TICK,
                  onClick = { onWeekChange(currentWeek - 1) },
                ),
            ) {
              Icon(
                Icons.Rounded.ChevronLeft,
                contentDescription = "上一周",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
              )
            }
            Text(
              text = "第${currentWeek}周",
              style = MaterialTheme.typography.labelLarge.tabularNumbers(),
              fontWeight = FontWeight.Bold,
              color = if (isViewingOtherWeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier
                .clip(CircleShape)
                .bounceClick(
                  pressedScale = 0.95f,
                  haptic = AppleHapticType.TAP,
                  onClick = { showSemesterDateDialog = true },
                )
                .padding(horizontal = 4.dp, vertical = 5.dp),
            )
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .bounceClick(
                  pressedScale = 0.90f,
                  haptic = AppleHapticType.TICK,
                  onClick = { onWeekChange((currentWeek + 1).coerceAtMost(maxDisplayWeek)) },
                ),
            ) {
              Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "下一周",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Spacer(Modifier.width(4.dp))

        if (isViewingOtherWeek) {
          val targetRealWeek = realCurrentWeek
          // 1-Tap Return to Current Week Pill
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .height(32.dp)
              .clip(CircleShape)
              .bounceClick(
                pressedScale = 0.93f,
                haptic = AppleHapticType.CONFIRM,
                onClick = { onWeekChange(targetRealWeek) },
              ),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 8.dp),
            ) {
              Text(
                text = "回本周",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        } else {
          // Compact 7天 / 5天 Glass Pill
          LiquidGlassSurface(
            shape = CircleShape,
            elevation = if (isDark) 8.dp else 6.dp,
            blurRadius = 12.dp,
            modifier = Modifier
              .height(34.dp)
              .bounceClick(
                pressedScale = 0.94f,
                haptic = AppleHapticType.TICK,
                onClick = { onToggleWeekend(!showWeekend) },
              ),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxHeight()
                .background(dayToggleBg)
                .padding(horizontal = 8.dp),
            ) {
              Text(
                text = if (showWeekend) "7天" else "5天",
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                fontWeight = FontWeight.SemiBold,
                color = dayToggleFg,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }

        Spacer(Modifier.weight(1f))

        // Right: Unified Floating Liquid Glass Action Capsule
        LiquidGlassSurface(
          shape = CircleShape,
          elevation = if (isDark) 10.dp else 8.dp,
          blurRadius = 14.dp,
          modifier = Modifier.height(36.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxHeight()
              .padding(horizontal = 3.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .height(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.13f))
                .bounceClick(
                  pressedScale = 0.94f,
                  haptic = AppleHapticType.TAP,
                  onClick = onOpenPortalImport,
                )
                .padding(horizontal = 8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Rounded.CloudDownload,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp),
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(3.dp))
                Text(
                  text = "导入",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }

            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .bounceClick(
                  pressedScale = 0.90f,
                  haptic = AppleHapticType.TAP,
                  onClick = {
                    editingCourse = null
                    showAddDialog = true
                  },
                ),
            ) {
              Icon(
                Icons.Rounded.Add,
                contentDescription = "添加课程",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
              )
            }

            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .bounceClick(
                  pressedScale = 0.90f,
                  haptic = AppleHapticType.CONFIRM,
                  onClick = onOpenSettings,
                ),
            ) {
              Icon(
                Icons.Rounded.Settings,
                contentDescription = "偏好与工具中心",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(17.dp),
              )
            }

            Box {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .bounceClick(
                    pressedScale = 0.90f,
                    haptic = AppleHapticType.TAP,
                    onClick = { showMenu = true },
                  ),
              ) {
                Icon(
                  Icons.Rounded.MoreVert,
                  contentDescription = "课表更多选项",
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(18.dp),
                )
              }
              DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                if (isViewingOtherWeek) {
                  val targetRealWeek = realCurrentWeek
                  DropdownMenuItem(
                    text = { Text("回到真实本周（第${targetRealWeek}周）", fontWeight = FontWeight.SemiBold) },
                    onClick = {
                      showMenu = false
                      haptics.confirm()
                      onWeekChange(targetRealWeek)
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text("考试安排管理（共 ${exams.size} 场）") },
                  onClick = {
                    showMenu = false
                    haptics.tap()
                    showExamManager = true
                  },
                )
                DropdownMenuItem(
                  text = { Text("导入教务 / 文本考试安排") },
                  onClick = {
                    showMenu = false
                    haptics.tap()
                    onOpenExamImport()
                  },
                )
                DropdownMenuItem(
                  text = { Text("从教务系统 / 豫见郑大导入") },
                  onClick = {
                    showMenu = false
                    onOpenPortalImport()
                  },
                )
                DropdownMenuItem(
                  text = { Text(if (showWeekend) "切换为 5 天视图（隐藏周末）" else "切换为 7 天视图（含周末）") },
                  onClick = {
                    showMenu = false
                    haptics.tick()
                    onToggleWeekend(!showWeekend)
                  },
                )
                DropdownMenuItem(
                  text = {
                    Text(
                      if (showNonCurrentWeekCourses) {
                        "隐藏非本周课程占位"
                      } else {
                        "显示非本周课程（浅灰占位）"
                      },
                    )
                  },
                  onClick = {
                    showMenu = false
                    haptics.tick()
                    onToggleNonCurrentWeekCourses(!showNonCurrentWeekCourses)
                  },
                )
                DropdownMenuItem(
                  text = { Text("设置开学日期（自动算周次）") },
                  onClick = {
                    showMenu = false
                    showSemesterDateDialog = true
                  },
                )
                DropdownMenuItem(
                  text = { Text("恢复大二示例课表") },
                  onClick = {
                    showMenu = false
                    haptics.confirm()
                    onRestoreSamples()
                  },
                )
                DropdownMenuItem(
                  text = { Text("清空全部课程", color = MaterialTheme.colorScheme.error) },
                  onClick = {
                    showMenu = false
                    haptics.reject()
                    showClearConfirm = true
                  },
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      // Elevated Solid Next Class Strip (anchored to real current week)
      NextClassCard(
        nextCourse = nextCourse,
        todayDayOfWeek = todayDayOfWeek,
        activeCount = activeWeekCourses.size,
        isViewingOtherWeek = isViewingOtherWeek,
        viewingWeek = currentWeek,
        onClick = { course -> inspectedCourse = course },
        onEmptyClick = onOpenPortalImport,
      )

      Spacer(Modifier.height(8.dp))

      if (weekExams.isNotEmpty() || soonExam != null) {
        ExamAlertBanner(
          weekExams = weekExams,
          soonExam = soonExam,
          todayDate = todayDate,
          onOpenManager = { showExamManager = true },
          onJumpToExamWeek = { exam ->
            val targetWeek = exam.parsedDate()?.let {
              ZzuScheduleMeta.weekOfDate(semesterStartDateIso, it, sessionAnchorWeek, todayDate)
            }
            if (targetWeek != null) {
              haptics.confirm()
              onWeekChange(targetWeek)
            } else {
              showExamManager = true
            }
          },
        )
        Spacer(Modifier.height(8.dp))
      }

      // Full-bleed Timetable Grid extending smoothly behind the floating capsule nav bar
      TimetableGrid(
        activeCourses = activeWeekCourses,
        inactiveCourses = inactiveWeekCourses,
        allCourses = courses,
        weekExams = weekExams,
        resolvedWeekDates = weekDatesForCurrent,
        currentWeek = currentWeek,
        semesterStartDateIso = semesterStartDateIso,
        todayDate = todayDate,
        todayDayOfWeek = todayDayOfWeek,
        dayCount = if (showWeekend || hasWeekendExamThisWeek) 7 else 5,
        bottomClearance = bottomNavClearance,
        onCourseClick = { inspectedCourse = it },
        onExamClick = { exam ->
          haptics.tap()
          editingExam = exam
          showExamEditor = true
        },
        modifier = Modifier.weight(1f),
      )
    }
  }

  if (showExamManager) {
    ExamManagerDialog(
      exams = exams,
      semesterStartDateIso = semesterStartDateIso,
      todayDate = todayDate,
      fallbackCurrentWeek = sessionAnchorWeek,
      onDismiss = { showExamManager = false },
      onOpenImport = {
        showExamManager = false
        onOpenExamImport()
      },
      onAddNew = {
        showExamManager = false
        editingExam = null
        showExamEditor = true
      },
      onEdit = { exam ->
        showExamManager = false
        editingExam = exam
        showExamEditor = true
      },
      onDelete = { exam ->
        haptics.reject()
        onDeleteExam(exam.id)
        scope.launch {
          val res = snackbarHostState.showSnackbar(
            message = "已删除考试「${exam.courseName}」",
            actionLabel = "撤销",
            duration = SnackbarDuration.Short,
          )
          if (res == SnackbarResult.ActionPerformed) {
            haptics.confirm()
            onSaveExam(exam)
          }
        }
      },
      onJumpToWeek = { targetWeek ->
        haptics.confirm()
        onWeekChange(targetWeek)
      },
    )
  }

  if (showExamEditor) {
    ExamEditorDialog(
      initial = editingExam,
      todayDate = todayDate,
      onDismiss = {
        showExamEditor = false
        editingExam = null
      },
      onSave = { saved ->
        haptics.confirm()
        onSaveExam(saved)
        showExamEditor = false
        editingExam = null
      },
      onDelete = { deleted ->
        haptics.reject()
        onDeleteExam(deleted.id)
        showExamEditor = false
        editingExam = null
      },
    )
  }

  inspectedCourse?.let { course ->
    val isActiveThisWeek = course.isActiveInWeek(currentWeek)
    CourseDetailDialog(
      course = course,
      isActiveThisWeek = isActiveThisWeek,
      viewingWeek = currentWeek,
      onDismiss = { inspectedCourse = null },
      onCreateDdl = {
        haptics.confirm()
        val courseName = course.name
        inspectedCourse = null
        onCreateDdlFromCourse(courseName)
      },
      onEdit = {
        haptics.tap()
        inspectedCourse = null
        editingCourse = course
        showAddDialog = true
      },
      onDelete = {
        haptics.reject()
        val deleted = course
        onDeleteCourse(deleted.id)
        inspectedCourse = null
        scope.launch {
          val res = snackbarHostState.showSnackbar(
            message = "已删除「${deleted.name}」",
            actionLabel = "撤销",
            duration = SnackbarDuration.Short,
          )
          if (res == SnackbarResult.ActionPerformed) {
            haptics.confirm()
            onSaveCourse(deleted)
          }
        }
      },
    )
  }

  if (showAddDialog) {
    CourseEditorDialog(
      initial = editingCourse,
      selectedCampus = selectedCampus,
      onDismiss = { showAddDialog = false },
      onConfirm = { saved ->
        haptics.confirm()
        onSaveCourse(saved)
        showAddDialog = false
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("清空全部 ${courses.size} 门课程？", fontWeight = FontWeight.Bold) },
      text = { Text("清空后当前课表会被移除（您仍可随时重新从教务系统导入、从 JSON 备份恢复或恢复示例课表）。") },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          onClick = {
            haptics.reject()
            onClearCourses()
            showClearConfirm = false
          },
        ) {
          Text("清空课程")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
      },
    )
  }

  if (showSemesterDateDialog) {
    SemesterStartDateDialog(
      currentIso = semesterStartDateIso,
      currentWeek = currentWeek,
      onDismiss = { showSemesterDateDialog = false },
      onConfirm = { iso ->
        haptics.confirm()
        onSetSemesterStartDate(iso)
        showSemesterDateDialog = false
      },
    )
  }
}

internal fun findNextCourse(
  courses: List<CourseItem>,
  todayDayOfWeek: Int,
  nowTime: LocalTime,
): CourseItem? {
  if (courses.isEmpty()) return null
  val todayUpcoming = courses
    .filter { it.dayOfWeek == todayDayOfWeek }
    .filter {
      val end = ZzuScheduleMeta.slotFor(it.endPeriod).endTime
      end.isAfter(nowTime)
    }
    .minByOrNull { it.startPeriod }
  if (todayUpcoming != null) return todayUpcoming

  for (offset in 1..7) {
    val targetDay = ((todayDayOfWeek - 1 + offset) % 7) + 1
    val candidate = courses.filter { it.dayOfWeek == targetDay }.minByOrNull { it.startPeriod }
    if (candidate != null) return candidate
  }
  return courses.firstOrNull()
}

@Composable
private fun NextClassCard(
  nextCourse: CourseItem?,
  todayDayOfWeek: Int,
  activeCount: Int,
  isViewingOtherWeek: Boolean,
  viewingWeek: Int,
  onClick: (CourseItem) -> Unit,
  onEmptyClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val cardShape = RoundedCornerShape(18.dp)

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 0.dp else 4.dp,
        shape = cardShape,
        ambientColor = Color.Black.copy(alpha = 0.08f),
        spotColor = Color.Black.copy(alpha = 0.08f),
      )
      .clip(cardShape)
      .then(
        if (isDark) {
          Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), cardShape)
        } else {
          Modifier
        },
      )
      .bounceClick(
        pressedScale = 0.975f,
        haptic = AppleHapticType.TAP,
        onClick = {
          if (nextCourse != null) onClick(nextCourse) else onEmptyClick()
        },
      ),
    shape = cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 0.dp,
  ) {
    if (nextCourse == null) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          Icons.Rounded.School,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = if (isViewingOtherWeek) {
            "正预览第${viewingWeek}周（共${activeCount}节）· 本周暂无待上课程"
          } else {
            "本周暂无课程 · 点击导入教务课表或右上角 + 添加"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    } else {
      val dayPrefix = if (nextCourse.dayOfWeek == todayDayOfWeek) {
        "下节"
      } else {
        ZzuScheduleMeta.dayLabels.getOrElse(nextCourse.dayOfWeek - 1) { "周${nextCourse.dayOfWeek}" }
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Text(
            text = dayPrefix,
            fontSize = 10.sp,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
        Spacer(Modifier.width(8.dp))
        Text(
          text = "${nextCourse.name} · ${nextCourse.location}",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "${nextCourse.startPeriod}-${nextCourse.endPeriod}节 ${ZzuScheduleMeta.periodStartLabel(nextCourse.startPeriod)} · " +
            if (isViewingOtherWeek) "第${viewingWeek}周${activeCount}节" else "共${activeCount}节",
          fontSize = 10.5.sp,
          style = MaterialTheme.typography.labelSmall.tabularNumbers(),
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

private data class PlacedCourseBlock(
  val course: CourseItem,
  val isActive: Boolean,
  val laneIndex: Int,
  val laneCount: Int,
)

private fun layoutDayCourses(
  activeDayCourses: List<CourseItem>,
  inactiveDayCourses: List<CourseItem>,
): List<PlacedCourseBlock> {
  // Hide inactive placeholders that strictly collide with an active course in the exact same period range
  val visibleInactive = inactiveDayCourses
    .distinctBy { "${it.name}|${it.startPeriod}-${it.endPeriod}" }
    .filter { inactive ->
      activeDayCourses.none { active ->
        active.startPeriod <= inactive.endPeriod && active.endPeriod >= inactive.startPeriod
      }
    }
  val tagged = activeDayCourses.map { it to true } + visibleInactive.map { it to false }
  if (tagged.isEmpty()) return emptyList()
  val sorted = tagged.sortedWith(
    compareBy<Pair<CourseItem, Boolean>> { it.first.startPeriod }
      .thenByDescending { it.second }
      .thenByDescending { it.first.endPeriod },
  )
  val result = mutableListOf<PlacedCourseBlock>()
  var cluster = mutableListOf<Pair<CourseItem, Boolean>>()
  var clusterMaxEnd = -1

  fun flushCluster() {
    if (cluster.isEmpty()) return
    val laneEnds = mutableListOf<Int>()
    val assigned = mutableListOf<Triple<CourseItem, Boolean, Int>>()
    for ((c, active) in cluster) {
      var lane = laneEnds.indexOfFirst { it < c.startPeriod }
      if (lane == -1) {
        lane = laneEnds.size
        laneEnds.add(c.endPeriod)
      } else {
        laneEnds[lane] = c.endPeriod
      }
      assigned.add(Triple(c, active, lane))
    }
    val totalLanes = laneEnds.size.coerceAtLeast(1)
    for ((c, active, lane) in assigned) {
      result.add(PlacedCourseBlock(c, active, lane, totalLanes))
    }
    cluster = mutableListOf()
    clusterMaxEnd = -1
  }

  for (pair in sorted) {
    val c = pair.first
    if (cluster.isNotEmpty() && c.startPeriod > clusterMaxEnd) {
      flushCluster()
    }
    cluster.add(pair)
    if (c.endPeriod > clusterMaxEnd) clusterMaxEnd = c.endPeriod
  }
  flushCluster()
  return result
}

@Composable
private fun TimetableGrid(
  activeCourses: List<CourseItem>,
  inactiveCourses: List<CourseItem>,
  allCourses: List<CourseItem>,
  weekExams: List<ExamItem>,
  resolvedWeekDates: List<LocalDate>,
  currentWeek: Int,
  semesterStartDateIso: String,
  todayDate: LocalDate,
  todayDayOfWeek: Int,
  dayCount: Int,
  bottomClearance: Dp,
  onCourseClick: (CourseItem) -> Unit,
  onExamClick: (ExamItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val timeColumnWidth = 36.dp
  val verticalScroll = rememberScrollState()
  val weekDates = remember(semesterStartDateIso, currentWeek, weekExams, resolvedWeekDates) {
    ZzuScheduleMeta.weekDates(semesterStartDateIso, currentWeek)
      ?: resolvedWeekDates.takeIf { weekExams.isNotEmpty() }
  }
  val maxPeriod = remember(allCourses, weekExams) {
    ZzuScheduleMeta.maxDisplayPeriod(allCourses, weekExams)
  }
  val gridShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
  val cardSurface = MaterialTheme.colorScheme.surfaceContainerLow
  val cellHairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.22f else 0.30f)

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 0.dp else 6.dp,
        shape = gridShape,
        ambientColor = Color.Black.copy(alpha = 0.08f),
        spotColor = Color.Black.copy(alpha = 0.08f),
      )
      .clip(gridShape)
      .then(
        if (isDark) {
          Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f), gridShape)
        } else {
          Modifier
        },
      ),
    shape = gridShape,
    color = cardSurface,
    tonalElevation = 0.dp,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val dayColumnWidth = ((maxWidth - timeColumnWidth) / dayCount).coerceAtLeast(38.dp)
      val placedCourses = remember(activeCourses, inactiveCourses, dayCount) {
        (1..dayCount).flatMap { day ->
          layoutDayCourses(
            activeDayCourses = activeCourses.filter { it.dayOfWeek == day },
            inactiveDayCourses = inactiveCourses.filter { it.dayOfWeek == day },
          )
        }
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // Compact Day Header Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(cardSurface)
            .padding(top = 8.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.width(timeColumnWidth),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (weekDates != null) "${weekDates[0].monthValue}月" else "节次",
              fontSize = 10.sp,
              style = MaterialTheme.typography.labelSmall.tabularNumbers(),
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          Row(modifier = Modifier.fillMaxWidth()) {
            for (idx in 0 until dayCount) {
              val label = ZzuScheduleMeta.dayLabels[idx]
              val dateForCol = weekDates?.getOrNull(idx)
              val isToday = if (dateForCol != null) {
                dateForCol == todayDate
              } else {
                (idx + 1) == todayDayOfWeek
              }
              val dateNum = dateForCol?.dayOfMonth
              Box(
                modifier = Modifier.width(dayColumnWidth),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                  ) {
                    Text(
                      text = label,
                      fontSize = 11.sp,
                      lineHeight = 13.sp,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                      color = if (isToday) {
                        MaterialTheme.colorScheme.onPrimary
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                      maxLines = 1,
                    )
                    if (dateNum != null) {
                      Text(
                        text = "$dateNum",
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = if (isToday) {
                          MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        AppleHairlineDivider(startIndent = 8.dp, endIndent = 8.dp, alpha = 0.45f)

        BoxWithConstraints(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          val usableHeight = (maxHeight - bottomClearance).coerceAtLeast(360.dp)
          val periodHeight = (usableHeight / 10f).coerceIn(48.dp, 62.dp)

          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(verticalScroll),
          ) {
            Row(modifier = Modifier.fillMaxWidth()) {
              // Left Period Labels
              Column(modifier = Modifier.width(timeColumnWidth)) {
                for (period in 1..maxPeriod) {
                  Box(
                    modifier = Modifier
                      .width(timeColumnWidth)
                      .height(periodHeight)
                      .border(0.5.dp, cellHairline),
                    contentAlignment = Alignment.Center,
                  ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(
                        text = "$period",
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = ZzuScheduleMeta.periodStartLabel(period),
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                  }
                }
              }

              // Right Day Grid Canvas
              Box(
                modifier = Modifier
                  .width(dayColumnWidth * dayCount)
                  .height(periodHeight * maxPeriod),
              ) {
                Column {
                  for (period in 1..maxPeriod) {
                    Row {
                      for (day in 1..dayCount) {
                        val dateForCol = weekDates?.getOrNull(day - 1)
                        val isToday = if (dateForCol != null) {
                          dateForCol == todayDate
                        } else {
                          day == todayDayOfWeek
                        }
                        Box(
                          modifier = Modifier
                            .width(dayColumnWidth)
                            .height(periodHeight)
                            .background(
                              if (isToday) {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.08f else 0.045f)
                              } else {
                                Color.Transparent
                              },
                            )
                            .border(0.5.dp, cellHairline),
                        )
                      }
                    }
                  }
                }

                AppleHairlineDivider(
                  startIndent = 6.dp,
                  endIndent = 6.dp,
                  alpha = 0.72f,
                  modifier = Modifier.offset(y = periodHeight * 4),
                )
                AppleHairlineDivider(
                  startIndent = 6.dp,
                  endIndent = 6.dp,
                  alpha = 0.72f,
                  modifier = Modifier.offset(y = periodHeight * 8),
                )

                placedCourses.forEach { placed ->
                  val course = placed.course
                  val dayOffset = (course.dayOfWeek - 1).coerceIn(0, dayCount - 1)
                  val startP = course.startPeriod.coerceIn(1, maxPeriod)
                  val endP = course.endPeriod.coerceIn(startP, maxPeriod)
                  val span = (endP - startP + 1).coerceAtLeast(1)
                  val blockColor = if (placed.isActive) {
                    CourseColors[course.colorIndex.mod(CourseColors.size)]
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.55f else 0.78f)
                  }
                  val fgColor = if (placed.isActive) {
                    Color.White
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                  }
                  val innerSlotWidth = (dayColumnWidth - 2.dp) / placed.laneCount
                  val cardWidth = (innerSlotWidth - 1.5.dp).coerceAtLeast(18.dp)
                  val cardX = dayColumnWidth * dayOffset + 1.5.dp + innerSlotWidth * placed.laneIndex
                  val courseShape = RoundedCornerShape(10.dp)

                  Box(
                    modifier = Modifier
                      .offset(
                        x = cardX,
                        y = periodHeight * (startP - 1) + 2.dp,
                      )
                      .width(cardWidth)
                      .height(periodHeight * span - 4.dp)
                      .clip(courseShape)
                      .background(blockColor)
                      .then(
                        if (placed.isActive) {
                          Modifier.background(
                            brush = Brush.verticalGradient(
                              colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.14f),
                                0.45f to Color.Transparent,
                              ),
                            ),
                          )
                        } else {
                          Modifier.border(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            shape = courseShape,
                          )
                        },
                      )
                      .bounceClick(
                        pressedScale = 0.945f,
                        pressedAlpha = 0.90f,
                        haptic = AppleHapticType.TAP,
                        onClick = { onCourseClick(course) },
                      )
                      .padding(horizontal = 4.dp, vertical = 4.dp),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxHeight(),
                      verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = if (placed.isActive) course.name else "[非本周] ${course.name}",
                        color = fgColor,
                        fontSize = if (placed.laneCount > 1) 9.5.sp else 10.5.sp,
                        lineHeight = if (placed.laneCount > 1) 11.sp else 12.5.sp,
                        fontWeight = if (placed.isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = when {
                          span >= 3 -> 5
                          span == 2 -> 3
                          else -> 2
                        },
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "@${course.location}",
                        color = fgColor.copy(alpha = if (placed.isActive) 0.92f else 0.78f),
                        fontSize = if (placed.laneCount > 1) 8.5.sp else 9.5.sp,
                        lineHeight = if (placed.laneCount > 1) 10.sp else 11.sp,
                        maxLines = if (span >= 2) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }

                // Exact-time Exam Blocks overlaid at actual clock positions (never snapped to coarse periods)
                if (weekExams.isNotEmpty()) {
                  val totalGridHeight = periodHeight * maxPeriod
                  weekExams.forEach { exam ->
                    val examDate = exam.parsedDate() ?: return@forEach
                    val colIdx = resolvedWeekDates.indexOf(examDate)
                    if (colIdx !in 0 until dayCount) return@forEach
                    val startT = exam.parsedStartTime() ?: return@forEach
                    val endT = exam.parsedEndTime()?.takeIf { it.isAfter(startT) } ?: startT.plusHours(2)
                    val startPos = ZzuScheduleMeta.timeToGridPosition(startT, maxPeriod)
                    val endPos = ZzuScheduleMeta.timeToGridPosition(endT, maxPeriod)
                    val spanRows = maxOf(0.9f, endPos - startPos)
                    val examShape = RoundedCornerShape(10.dp)
                    val examCardWidth = (dayColumnWidth - 3.dp).coerceAtLeast(22.dp)
                    val cardHeight = (periodHeight * spanRows - 2.dp)
                      .coerceAtLeast(42.dp)
                      .coerceAtMost((totalGridHeight - 2.dp).coerceAtLeast(42.dp))
                    val maxTopY = (totalGridHeight - cardHeight - 1.dp).coerceAtLeast(1.dp)
                    val cardTopY = (periodHeight * startPos + 1.dp).coerceIn(1.dp, maxTopY)

                    Box(
                      modifier = Modifier
                        .offset(
                          x = dayColumnWidth * colIdx + 1.5.dp,
                          y = cardTopY,
                        )
                        .width(examCardWidth)
                        .height(cardHeight)
                        .clip(examShape)
                        .background(
                          brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFE53935), ExamAccentColor),
                          ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.55f), examShape)
                        .bounceClick(
                          pressedScale = 0.945f,
                          haptic = AppleHapticType.CONFIRM,
                          onClick = { onExamClick(exam) },
                        )
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    ) {
                      Box(
                        modifier = Modifier
                          .align(Alignment.TopEnd)
                          .clip(RoundedCornerShape(4.dp))
                          .background(Color.White.copy(alpha = 0.24f))
                          .padding(horizontal = 3.dp, vertical = 1.dp),
                      ) {
                        Text(
                          text = "考",
                          color = Color.White,
                          fontSize = 8.sp,
                          lineHeight = 9.sp,
                          fontWeight = FontWeight.ExtraBold,
                        )
                      }
                      Column(
                        modifier = Modifier
                          .fillMaxHeight()
                          .padding(end = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = exam.courseName,
                          color = Color.White,
                          fontSize = 10.sp,
                          lineHeight = 11.5.sp,
                          fontWeight = FontWeight.Bold,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = exam.timeRangeLabel(),
                          color = Color.White.copy(alpha = 0.94f),
                          fontSize = 8.5.sp,
                          lineHeight = 10.sp,
                          style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                          maxLines = 1,
                        )
                        val place = exam.locationWithSeat()
                        if (place.isNotBlank()) {
                          Text(
                            text = place,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 8.sp,
                            lineHeight = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            Spacer(Modifier.height(bottomClearance + 10.dp))
          }

          if (verticalScroll.value > 0) {
            Box(
              modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(14.dp)
                .background(
                  brush = Brush.verticalGradient(
                    colors = listOf(cardSurface, Color.Transparent),
                  ),
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CourseDetailDialog(
  course: CourseItem,
  isActiveThisWeek: Boolean,
  viewingWeek: Int,
  onDismiss: () -> Unit,
  onCreateDdl: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(course.name, fontWeight = FontWeight.Bold)
        if (!isActiveThisWeek) {
          Text(
            text = "第 $viewingWeek 周不上课（非本周课程占位）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailLine(Icons.Rounded.LocationOn, "上课地点：${course.location}")
        DetailLine(
          Icons.Rounded.Schedule,
          "${ZzuScheduleMeta.dayLabels.getOrElse(course.dayOfWeek - 1) { "周${course.dayOfWeek}" }} ${ZzuScheduleMeta.formatPeriodRange(course.startPeriod, course.endPeriod)}",
        )
        val weekText = course.weeksLabel.ifBlank {
          val parityTag = when (course.weekParity) {
            1 -> "（单周）"
            2 -> "（双周）"
            else -> ""
          }
          "第 ${course.startWeek}-${course.endWeek} 周$parityTag"
        }
        DetailLine(Icons.Rounded.School, "周次：$weekText · ${course.credit} 学分")
        if (course.teacher.isNotBlank()) {
          DetailLine(Icons.Rounded.PersonOutline, "授课教师：${course.teacher}")
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = onCreateDdl,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(6.dp))
          Text("记该课作业 / 考试 DDL")
        }
      }
    },
    confirmButton = {
      Button(onClick = onEdit) {
        Text("编辑")
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onDelete) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("删除", color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onDismiss) {
          Text("关闭")
        }
      }
    },
  )
}

@Composable
private fun DetailLine(icon: ImageVector, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(8.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium.tabularNumbers())
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseEditorDialog(
  initial: CourseItem?,
  selectedCampus: ZzuCampus,
  onDismiss: () -> Unit,
  onConfirm: (CourseItem) -> Unit,
) {
  val campusBuildings = remember(selectedCampus) { ZzuScheduleMeta.buildingsForCampus(selectedCampus) }
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var location by remember { mutableStateOf(initial?.location ?: "${campusBuildings.first()} ") }
  var teacher by remember { mutableStateOf(initial?.teacher ?: "") }
  var dayOfWeek by remember { mutableIntStateOf(initial?.dayOfWeek ?: 1) }
  var startPeriod by remember { mutableIntStateOf(initial?.startPeriod ?: 1) }
  var endPeriod by remember { mutableIntStateOf(initial?.endPeriod ?: 2) }
  var creditText by remember { mutableStateOf((initial?.credit ?: 3.0).toString()) }
  var weeksText by remember {
    mutableStateOf(
      initial?.weeksLabel?.ifBlank {
        if (initial.activeWeeks.isNotEmpty()) {
          ZzuScheduleMeta.formatActiveWeeksLabel(initial.activeWeeks)
        } else {
          val parityTag = when (initial.weekParity) {
            1 -> "(单)"
            2 -> "(双)"
            else -> ""
          }
          "${initial.startWeek}-${initial.endWeek}${parityTag}周"
        }
      } ?: "1-18周",
    )
  }
  var colorIndex by remember { mutableIntStateOf(initial?.colorIndex ?: 0) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "添加课程" else "编辑课程", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("课程名称") },
          placeholder = { Text("例如：数据结构与算法") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = location,
          onValueChange = { location = it },
          label = { Text("上课教室") },
          placeholder = { Text("例如：${campusBuildings.first()} 2-204") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = "${selectedCampus.label}常用教学楼快选：",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          campusBuildings.forEach { building ->
            AssistChip(
              onClick = { location = "$building " },
              label = { Text(building, fontSize = 11.sp) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = teacher,
            onValueChange = { teacher = it },
            label = { Text("教师（选填）") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = creditText,
            onValueChange = { creditText = it },
            label = { Text("学分") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(88.dp),
          )
        }
        OutlinedTextField(
          value = weeksText,
          onValueChange = { weeksText = it },
          label = { Text("上课周次") },
          placeholder = { Text("如 1-16周、2-16(双)周、1-13,15-16周") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("上课星期：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ZzuScheduleMeta.dayLabels.forEachIndexed { idx, label ->
            FilterChip(
              selected = dayOfWeek == idx + 1,
              onClick = { dayOfWeek = idx + 1 },
              label = { Text(label) },
            )
          }
        }
        Text("节次（1-12节）：第 $startPeriod - $endPeriod 节", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              val next = if (startPeriod >= 11) 1 else startPeriod + 2
              startPeriod = next
              endPeriod = (next + 1).coerceAtMost(12)
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("切换大节 (${startPeriod}-${endPeriod})")
          }
          OutlinedButton(
            onClick = {
              endPeriod = if (endPeriod >= 12 || endPeriod - startPeriod >= 3) startPeriod else endPeriod + 1
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("调节连堂节数")
          }
        }
        Text("卡片颜色：", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CourseColors.forEachIndexed { idx, color ->
            val colorName = CourseColorNames.getOrElse(idx) { "颜色${idx + 1}" }
            val isSelected = colorIndex == idx
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                  width = if (isSelected) 2.5.dp else 0.dp,
                  color = MaterialTheme.colorScheme.onSurface,
                  shape = CircleShape,
                )
                .semantics {
                  contentDescription = if (isSelected) "$colorName，已选中" else colorName
                  selected = isSelected
                }
                .clickable(role = Role.RadioButton) { colorIndex = idx },
            ) {
              if (isSelected) {
                Icon(
                  Icons.Rounded.Check,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank() && location.isNotBlank(),
        onClick = {
          val parsedWeeks = ZzuScheduleMeta.parseActiveWeeks(weeksText)
          val startW = (parsedWeeks.minOrNull() ?: initial?.startWeek ?: 1).coerceIn(1, 25)
          val endW = (parsedWeeks.maxOrNull() ?: initial?.endWeek ?: 18).coerceIn(startW, 25)
          val parity = if (parsedWeeks.size >= 2) {
            when {
              parsedWeeks.all { it % 2 == 1 } -> 1
              parsedWeeks.all { it % 2 == 0 } -> 2
              else -> 0
            }
          } else {
            initial?.weekParity ?: 0
          }
          onConfirm(
            CourseItem(
              id = initial?.id ?: UUID.randomUUID().toString(),
              name = name.trim(),
              location = location.trim(),
              teacher = teacher.trim(),
              dayOfWeek = dayOfWeek,
              startPeriod = startPeriod.coerceIn(1, 12),
              endPeriod = endPeriod.coerceIn(startPeriod.coerceIn(1, 12), 12),
              startWeek = startW,
              endWeek = endW,
              weekParity = parity,
              weeksLabel = if (parsedWeeks.isNotEmpty()) ZzuScheduleMeta.formatActiveWeeksLabel(parsedWeeks) else "",
              activeWeeks = parsedWeeks,
              credit = creditText.toDoubleOrNull()?.coerceIn(0.25, 20.0) ?: 3.0,
              colorIndex = colorIndex,
            ),
          )
        },
      ) {
        Text("保存")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("取消")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SemesterStartDateDialog(
  currentIso: String,
  currentWeek: Int,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val defaultMonday = remember(currentWeek) {
    LocalDate.now().with(DayOfWeek.MONDAY).minusWeeks((currentWeek - 1).coerceAtLeast(0).toLong()).toString()
  }
  var dateText by remember { mutableStateOf(currentIso.ifBlank { defaultMonday }) }
  var showCalendarPicker by remember { mutableStateOf(false) }
  val parsedDate = remember(dateText) { runCatching { LocalDate.parse(dateText.trim()) }.getOrNull() }
  val isValid = parsedDate != null

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("设置本学期第一周周一", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "选定第一周任意一天会自动对齐到该周周一，之后每次打开 App 都会按真实日期自动计算周次。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
          onClick = { showCalendarPicker = true },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("打开日历点选开学日期")
        }
        OutlinedTextField(
          value = dateText,
          onValueChange = { dateText = it },
          label = { Text("开学第一周日期 (YYYY-MM-DD)") },
          isError = !isValid,
          supportingText = if (parsedDate == null) {
            { Text("请使用 YYYY-MM-DD 格式，如 2026-09-07") }
          } else {
            val aligned = parsedDate.with(DayOfWeek.MONDAY)
            if (aligned != parsedDate) {
              { Text("将自动对齐到该周周一：$aligned") }
            } else null
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(enabled = isValid, onClick = { onConfirm(dateText.trim()) }) {
        Text("保存并计算周次")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )

  if (showCalendarPicker) {
    val initialMillis = (parsedDate ?: LocalDate.now())
      .atStartOfDay(ZoneOffset.UTC)
      .toInstant()
      .toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showCalendarPicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { millis ->
              val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
              dateText = picked.with(DayOfWeek.MONDAY).toString()
            }
            showCalendarPicker = false
          },
        ) {
          Text("选定该周")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCalendarPicker = false }) { Text("取消") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}
