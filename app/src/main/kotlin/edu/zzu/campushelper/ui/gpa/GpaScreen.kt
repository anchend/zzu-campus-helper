package edu.zzu.campushelper.ui.gpa

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private enum class GpaSortOption(val label: String) {
  DEFAULT("默认顺序"),
  CREDIT_DESC("学分最高优先"),
  SCORE_DESC("分数从高到低"),
  BOOST_FIRST("冲档提分优先"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GpaScreen(
  courses: List<GpaCourse>,
  mode: GpaMode,
  priorCredits: Double,
  priorGpa: Double,
  onModeChange: (GpaMode) -> Unit,
  onUpdatePrior: (Double, Double) -> Unit,
  onScoreChange: (String, Int) -> Unit,
  onToggleLocked: (String) -> Unit,
  onSetAllLocked: (Boolean) -> Unit = {},
  onToggleCountInGpa: (String) -> Unit,
  onSaveCourse: (GpaCourse) -> Unit,
  onRestoreCourse: (GpaCourse) -> Unit,
  onRestoreCourses: (List<GpaCourse>) -> Unit = {},
  onDeleteCourse: (String) -> Unit,
  onClearAllCourses: () -> List<GpaCourse> = { emptyList() },
  onImportFromSchedule: () -> Unit,
  onOpenPortalImport: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingCourse by remember { mutableStateOf<GpaCourse?>(null) }
  var showPriorDialog by remember { mutableStateOf(false) }
  var showTargetDialog by remember { mutableStateOf(false) }
  var showBatchMenu by remember { mutableStateOf(false) }
  var showSortMenu by remember { mutableStateOf(false) }
  var selectedSemesterFilter by rememberSaveable { mutableStateOf<String?>(null) }
  var sortOptionName by rememberSaveable { mutableStateOf(GpaSortOption.DEFAULT.name) }
  val sortOption = remember(sortOptionName) {
    GpaSortOption.entries.firstOrNull { it.name == sortOptionName } ?: GpaSortOption.DEFAULT
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val bottomNavClearance = LocalBottomNavClearance.current
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val listState = rememberLazyListState()

  val semesterGroups = remember(courses, mode) {
    GpaCalculator.groupBySemester(courses, mode)
  }
  val hasMultipleSemesters = remember(semesterGroups) {
    semesterGroups.size > 1 || semesterGroups.any { it.semesterKey.isNotBlank() }
  }
  val activeSemesterKey = remember(selectedSemesterFilter, semesterGroups) {
    selectedSemesterFilter?.takeIf { key -> semesterGroups.any { it.semesterKey == key } }
  }

  val visibleCourses = remember(courses, activeSemesterKey, sortOption, mode) {
    val base = if (activeSemesterKey == null) {
      courses
    } else {
      courses.filter { it.semester.trim() == activeSemesterKey }
    }
    when (sortOption) {
      GpaSortOption.DEFAULT -> base
      GpaSortOption.CREDIT_DESC -> base.sortedByDescending { it.credit }
      GpaSortOption.SCORE_DESC -> base.sortedByDescending { it.score }
      GpaSortOption.BOOST_FIRST -> base.sortedWith(
        compareByDescending<GpaCourse> { GpaCalculator.nextZzuBracketHint(it.score, mode) != null && it.countInGpa }
          .thenByDescending { it.credit }
          .thenBy { it.score },
      )
    }
  }

  val totalSummary = remember(courses, mode, priorCredits, priorGpa) {
    GpaCalculator.summarize(courses, mode, priorCredits, priorGpa)
  }
  val activeViewSummary = remember(visibleCourses, mode, activeSemesterKey, totalSummary) {
    if (activeSemesterKey == null) {
      totalSummary
    } else {
      GpaCalculator.summarize(visibleCourses, mode, priorCredits = 0.0, priorGpa = 0.0)
    }
  }

  val knownSemesters = remember(semesterGroups) {
    semesterGroups.map { it.semesterKey }.filter { it.isNotBlank() }
  }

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
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
          top = statusBarTop + 12.dp,
          bottom = bottomNavClearance + 78.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "GPA 绩点模拟器",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "支持多学期分组、目标绩点反推与防误滑锁定",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(Modifier.width(8.dp))
            LiquidGlassSurface(
              shape = CircleShape,
              elevation = if (isDark) 10.dp else 8.dp,
              blurRadius = 14.dp,
              modifier = Modifier.height(40.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxHeight()
                  .padding(horizontal = 4.dp),
              ) {
                Box {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(34.dp)
                      .clip(CircleShape)
                      .bounceClick(
                        pressedScale = 0.90f,
                        haptic = AppleHapticType.TAP,
                        onClick = { showBatchMenu = true },
                      ),
                  ) {
                    Icon(
                      Icons.Rounded.MoreVert,
                      contentDescription = "成绩批量管理",
                      tint = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                  DropdownMenu(expanded = showBatchMenu, onDismissRequest = { showBatchMenu = false }) {
                    DropdownMenuItem(
                      text = { Text("目标 GPA 冲刺反推计算器") },
                      onClick = {
                        showBatchMenu = false
                        showTargetDialog = true
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("一键解锁全部课程（开启滑块模拟）") },
                      onClick = {
                        showBatchMenu = false
                        haptics.confirm()
                        onSetAllLocked(false)
                        scope.launch {
                          snackbarHostState.showSnackbar("已解锁全部课程，可拖动滑块模拟提分")
                        }
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("一键固定全部成绩（隐藏滑块防误触）") },
                      onClick = {
                        showBatchMenu = false
                        haptics.confirm()
                        onSetAllLocked(true)
                        scope.launch {
                          snackbarHostState.showSnackbar("已固定全部课程成绩")
                        }
                      },
                    )
                    if (priorCredits > 0.0) {
                      DropdownMenuItem(
                        text = { Text("一键清零历史基线（仅算列表内课程）") },
                        onClick = {
                          showBatchMenu = false
                          haptics.confirm()
                          onUpdatePrior(0.0, 0.0)
                          scope.launch {
                            snackbarHostState.showSnackbar("已清零历史已修学分基线")
                          }
                        },
                      )
                    }
                    if (courses.isNotEmpty()) {
                      DropdownMenuItem(
                        text = { Text("清空全部成绩列表", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                          showBatchMenu = false
                          haptics.reject()
                          val cleared = onClearAllCourses()
                          if (cleared.isNotEmpty()) {
                            scope.launch {
                              val res = snackbarHostState.showSnackbar(
                                message = "已清空 ${cleared.size} 门课程成绩",
                                actionLabel = "撤销",
                                duration = SnackbarDuration.Short,
                              )
                              if (res == SnackbarResult.ActionPerformed) {
                                haptics.confirm()
                                onRestoreCourses(cleared)
                              }
                            }
                          }
                        },
                      )
                    }
                  }
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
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
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }
        }

        // Hero GPA Dashboard
        item {
          val heroShape = RoundedCornerShape(24.dp)
          val primary = MaterialTheme.colorScheme.primary
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(
                elevation = if (isDark) 0.dp else 6.dp,
                shape = heroShape,
                ambientColor = primary.copy(alpha = 0.14f),
                spotColor = primary.copy(alpha = 0.12f),
              )
              .clip(heroShape)
              .border(
                width = 0.5.dp,
                color = primary.copy(alpha = if (isDark) 0.34f else 0.18f),
                shape = heroShape,
              ),
            shape = heroShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(
                  brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                      0.0f to primary.copy(alpha = if (isDark) 0.22f else 0.10f),
                      0.75f to Color.Transparent,
                    ),
                  ),
                )
                .padding(18.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
              ) {
                Column {
                  Text(
                    text = "预计累计总绩点",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(Modifier.height(2.dp))
                  Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                      text = "%.2f".format(totalSummary.cumulativeGpa),
                      style = MaterialTheme.typography.displaySmall.tabularNumbers(),
                      fontWeight = FontWeight.ExtraBold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                      text = "/ %.1f".format(mode.maxScale),
                      style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(bottom = 5.dp),
                    )
                  }
                }
                Column(horizontalAlignment = Alignment.End) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = primary,
                  ) {
                    Text(
                      text = if (activeSemesterKey != null) {
                        "${activeSemesterKey.ifBlank { "未分期" }} %.2f".format(activeViewSummary.semesterGpa)
                      } else {
                        "列表绩点 %.2f".format(totalSummary.semesterGpa)
                      },
                      style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = "加权均分 %.1f".format(activeViewSummary.weightedAverageScore),
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Spacer(Modifier.height(12.dp))
              AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.45f)
              Spacer(Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(
                    Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = primary,
                  )
                  Spacer(Modifier.width(7.dp))
                  Text(
                    text = totalSummary.standingHint,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                  shape = CircleShape,
                  color = primary.copy(alpha = if (isDark) 0.24f else 0.12f),
                  modifier = Modifier
                    .clip(CircleShape)
                    .bounceClick(
                      pressedScale = 0.94f,
                      haptic = AppleHapticType.TAP,
                      onClick = { showTargetDialog = true },
                    ),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  ) {
                    Icon(Icons.Rounded.Flag, null, tint = primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "目标反推",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = primary,
                    )
                  }
                }
              }
            }
          }
        }

        // Mode Switcher & Prior Baseline
        item {
          val cardShape = RoundedCornerShape(20.dp)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(
                elevation = if (isDark) 0.dp else 4.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.06f),
              )
              .then(
                if (isDark) {
                  Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), cardShape)
                } else {
                  Modifier
                },
              ),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "绩点算法切换",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GpaMode.entries.forEach { m ->
                  GpaModePill(
                    label = m.label,
                    selected = mode == m,
                    onClick = { onModeChange(m) },
                  )
                }
              }
              Text(
                text = mode.formulaHint,
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.42f)

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .bounceClick(
                    pressedScale = 0.985f,
                    haptic = AppleHapticType.TAP,
                    onClick = { showPriorDialog = true },
                  )
                  .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "历史已修成绩基线（若已导入全部学期可填 0）",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = "基线 ${GpaCalculator.formatCredit(priorCredits)} 学分 · GPA %.2f · 总计 ${GpaCalculator.formatCredit(totalSummary.totalCredits)} 学分".format(
                      priorGpa,
                    ),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                  Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "修改历史基线",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                  )
                }
              }
            }
          }
        }

        // Multi-Semester Breakdown Pills (auto-shown when grades carry semester tags)
        if (hasMultipleSemesters) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "按学期分组查看",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GpaModePill(
                  label = "全部 (${courses.size}门 · %.2f)".format(totalSummary.semesterGpa),
                  selected = activeSemesterKey == null,
                  onClick = { selectedSemesterFilter = null },
                )
                semesterGroups.forEach { group ->
                  GpaModePill(
                    label = "${group.displayLabel} (%.2f)".format(group.summary.semesterGpa),
                    selected = activeSemesterKey == group.semesterKey,
                    onClick = {
                      selectedSemesterFilter = if (activeSemesterKey == group.semesterKey) null else group.semesterKey
                    },
                  )
                }
              }
            }
          }
        }

        // Section Header + Tactile Import & Sort Controls
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (activeViewSummary.excludedCourseCount > 0) {
                  "课程明细 (${visibleCourses.size}门 · 计绩点${GpaCalculator.formatCredit(activeViewSummary.gpaCredits)}学分 · ${activeViewSummary.excludedCourseCount}门不计)"
                } else {
                  "课程明细 (${visibleCourses.size}门 · ${GpaCalculator.formatCredit(activeViewSummary.semesterCredits)}学分)"
                },
                style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
              )

              Box {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceContainerLow,
                  modifier = Modifier
                    .clip(CircleShape)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                    .bounceClick(
                      pressedScale = 0.94f,
                      haptic = AppleHapticType.TICK,
                      onClick = { showSortMenu = true },
                    ),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = sortOption.label,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                  GpaSortOption.entries.forEach { opt ->
                    DropdownMenuItem(
                      text = {
                        Text(
                          text = opt.label,
                          fontWeight = if (opt == sortOption) FontWeight.Bold else FontWeight.Normal,
                        )
                      },
                      onClick = {
                        sortOptionName = opt.name
                        showSortMenu = false
                      },
                    )
                  }
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                  .clip(CircleShape)
                  .bounceClick(
                    pressedScale = 0.95f,
                    haptic = AppleHapticType.TAP,
                    onClick = onOpenPortalImport,
                  ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                  Icon(
                    Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = "教务/豫见郑大导入成绩",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                }
              }

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                  .clip(CircleShape)
                  .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    shape = CircleShape,
                  )
                  .bounceClick(
                    pressedScale = 0.95f,
                    haptic = AppleHapticType.CONFIRM,
                    onClick = {
                      onImportFromSchedule()
                      scope.launch {
                        snackbarHostState.showSnackbar(
                          message = "已从课表同步未添加的课程",
                          duration = SnackbarDuration.Short,
                        )
                      }
                    },
                  ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                ) {
                  Icon(
                    Icons.Rounded.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text = "从课表导入",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }

        items(visibleCourses, key = { it.id }) { course ->
          GpaCourseSliderCard(
            course = course,
            mode = mode,
            showSemesterBadge = activeSemesterKey == null && course.semester.isNotBlank(),
            onEdit = {
              editingCourse = course
              showEditorDialog = true
            },
            onToggleLocked = {
              haptics.confirm()
              val willUnlock = course.isLocked
              onToggleLocked(course.id)
              scope.launch {
                snackbarHostState.showSnackbar(
                  message = if (willUnlock) "已解锁「${course.name}」，可拖动模拟分数" else "已固定「${course.name}」成绩，防止误滑",
                  duration = SnackbarDuration.Short,
                )
              }
            },
            onToggleCountInGpa = {
              haptics.tick()
              val willExclude = course.countInGpa
              onToggleCountInGpa(course.id)
              scope.launch {
                snackbarHostState.showSnackbar(
                  message = if (willExclude) "已将「${course.name}」设为不计绩点（如公选课）" else "已恢复「${course.name}」计入绩点",
                  duration = SnackbarDuration.Short,
                )
              }
            },
            onScoreChange = { newScore ->
              if (!course.isLocked && newScore != course.score) {
                haptics.tick()
                onScoreChange(course.id, newScore)
              }
            },
            onDelete = {
              haptics.reject()
              val deleted = course
              onDeleteCourse(deleted.id)
              scope.launch {
                val res = snackbarHostState.showSnackbar(
                  message = "已移除「${deleted.name}」",
                  actionLabel = "撤销",
                  duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                  haptics.confirm()
                  onRestoreCourse(deleted)
                }
              }
            },
          )
        }
      }

      if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8) {
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(statusBarTop + 18.dp)
            .background(
              brush = Brush.verticalGradient(
                colors = listOf(
                  MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                  Color.Transparent,
                ),
              ),
            ),
        )
      }

      LiquidGlassSurface(
        shape = CircleShape,
        elevation = if (isDark) 16.dp else 12.dp,
        blurRadius = 16.dp,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 18.dp, bottom = bottomNavClearance + 8.dp)
          .size(54.dp)
          .bounceClick(
            pressedScale = 0.91f,
            haptic = AppleHapticType.TAP,
            onClick = {
              editingCourse = null
              showEditorDialog = true
            },
          ),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        ) {
          Icon(
            Icons.Rounded.Add,
            contentDescription = "添加模拟课程",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }
  }

  if (showPriorDialog) {
    PriorBaselineDialog(
      priorCredits = priorCredits,
      priorGpa = priorGpa,
      maxScale = mode.maxScale,
      onDismiss = { showPriorDialog = false },
      onConfirm = { c, g ->
        haptics.confirm()
        onUpdatePrior(c, g)
        showPriorDialog = false
      },
    )
  }

  if (showTargetDialog) {
    TargetGpaCalculatorDialog(
      courses = courses,
      mode = mode,
      priorCredits = priorCredits,
      priorGpa = priorGpa,
      currentCumulativeGpa = totalSummary.cumulativeGpa,
      onDismiss = { showTargetDialog = false },
    )
  }

  if (showEditorDialog) {
    GpaCourseEditorDialog(
      initial = editingCourse,
      defaultSemester = activeSemesterKey.orEmpty(),
      knownSemesters = knownSemesters,
      onDismiss = { showEditorDialog = false },
      onConfirm = { saved ->
        haptics.confirm()
        onSaveCourse(saved)
        showEditorDialog = false
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetGpaCalculatorDialog(
  courses: List<GpaCourse>,
  mode: GpaMode,
  priorCredits: Double,
  priorGpa: Double,
  currentCumulativeGpa: Double,
  onDismiss: () -> Unit,
) {
  val defaultTarget = remember(mode, currentCumulativeGpa) {
    val candidate = if (mode == GpaMode.LINEAR_5) 4.20 else 3.60
    if (currentCumulativeGpa >= candidate) {
      (currentCumulativeGpa + 0.10).coerceAtMost(mode.maxScale)
    } else {
      candidate
    }
  }
  var targetText by remember { mutableStateOf("%.2f".format(defaultTarget)) }
  var futureCreditsText by remember { mutableStateOf("20.0") }

  val targetVal = targetText.toDoubleOrNull()?.coerceIn(0.0, mode.maxScale) ?: defaultTarget
  val futureVal = futureCreditsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val advice = remember(courses, mode, priorCredits, priorGpa, targetVal, futureVal) {
    GpaCalculator.calculateTargetAdvice(
      courses = courses,
      mode = mode,
      priorCredits = priorCredits,
      priorGpa = priorGpa,
      targetGpa = targetVal,
      futureCredits = futureVal,
    )
  }

  val presets = if (mode == GpaMode.LINEAR_5) {
    listOf("4.50 保研强线" to "4.50", "4.00 优秀奖学金" to "4.00", "3.50 良好" to "3.50")
  } else {
    listOf("3.70 保研强线" to "3.70", "3.50 校奖稳定" to "3.50", "3.20 良好进阶" to "3.20", "3.00 稳健达标" to "3.00")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("目标 GPA 冲刺反推器", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "基于当前已录入成绩与基线（当前累计 %.2f），反推未来待修学分需要考到多少绩点。".format(currentCumulativeGpa),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          presets.forEach { (label, valStr) ->
            AssistChip(
              onClick = { targetText = valStr },
              label = { Text(label) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = targetText,
            onValueChange = { targetText = it },
            label = { Text("目标总 GPA") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = futureCreditsText,
            onValueChange = { futureCreditsText = it },
            label = { Text("后续待修学分") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (advice.achievable) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
          } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = advice.message,
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            fontWeight = FontWeight.Medium,
            color = if (advice.achievable) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onErrorContainer
            },
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) { Text("知道了") }
    },
  )
}

@Composable
private fun GpaModePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val bg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = tween(170),
    label = "gpaModePillBg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.onPrimary
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    animationSpec = tween(170),
    label = "gpaModePillFg",
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .then(
        if (!selected && isDark) {
          Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), CircleShape)
        } else {
          Modifier
        },
      )
      .semantics { this.selected = selected }
      .bounceClick(
        pressedScale = 0.94f,
        haptic = AppleHapticType.TICK,
        role = Role.RadioButton,
        onClick = onClick,
      )
      .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.tabularNumbers(),
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = fg,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GpaCourseSliderCard(
  course: GpaCourse,
  mode: GpaMode,
  showSemesterBadge: Boolean = false,
  onEdit: () -> Unit,
  onToggleLocked: () -> Unit,
  onToggleCountInGpa: () -> Unit,
  onScoreChange: (Int) -> Unit,
  onDelete: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val point = GpaCalculator.coursePoint(course, mode)
  val nextBracketTip = remember(course.score, course.isLocked, course.countInGpa, mode) {
    if (course.isLocked || !course.countInGpa) null else GpaCalculator.nextZzuBracketHint(course.score, mode)
  }

  val cardShape = RoundedCornerShape(20.dp)
  val scoreBg = when {
    !course.countInGpa -> MaterialTheme.colorScheme.surfaceContainerHigh
    course.score >= 85 -> MaterialTheme.colorScheme.secondaryContainer
    course.score < 60 -> MaterialTheme.colorScheme.errorContainer
    else -> MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val scoreFg = when {
    !course.countInGpa -> MaterialTheme.colorScheme.onSurfaceVariant
    course.score >= 85 -> MaterialTheme.colorScheme.onSecondaryContainer
    course.score < 60 -> MaterialTheme.colorScheme.onErrorContainer
    else -> MaterialTheme.colorScheme.onSurface
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 0.dp else 4.dp,
        shape = cardShape,
        ambientColor = Color.Black.copy(alpha = 0.06f),
        spotColor = Color.Black.copy(alpha = 0.06f),
      )
      .then(
        if (isDark) {
          Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), cardShape)
        } else {
          Modifier
        },
      ),
    shape = cardShape,
    color = if (course.countInGpa) {
      MaterialTheme.colorScheme.surfaceContainerLow
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.72f else 0.84f)
    },
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .bounceClick(
              pressedScale = 0.98f,
              haptic = AppleHapticType.TAP,
              onClick = onEdit,
            )
            .padding(vertical = 2.dp),
        ) {
          Text(
            text = course.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (course.countInGpa) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(2.dp))
          val semPrefix = if (showSemesterBadge) "${course.semester} · " else ""
          Text(
            text = if (point != null) {
              "$semPrefix${GpaCalculator.formatCredit(course.credit)} 学分 · 单科绩点 %.2f".format(point)
            } else {
              "$semPrefix${GpaCalculator.formatCredit(course.credit)} 学分 · 不计入绩点"
            },
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = scoreBg,
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .bounceClick(
                pressedScale = 0.94f,
                haptic = AppleHapticType.TAP,
                onClick = onEdit,
              ),
          ) {
            Text(
              text = "${course.score} 分",
              style = MaterialTheme.typography.titleSmall.tabularNumbers(),
              fontWeight = FontWeight.Bold,
              color = scoreFg,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .bounceClick(
                pressedScale = 0.88f,
                haptic = AppleHapticType.NONE,
                onClick = onDelete,
              ),
          ) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "删除课程",
              modifier = Modifier.size(19.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = if (course.isLocked) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.11f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier
            .clip(CircleShape)
            .bounceClick(
              pressedScale = 0.94f,
              haptic = AppleHapticType.NONE,
              onClick = onToggleLocked,
            ),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
          ) {
            Icon(
              imageVector = if (course.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
              contentDescription = if (course.isLocked) "成绩已固定，点击解锁" else "可滑动模拟，点击固定",
              tint = if (course.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (course.isLocked) "已固定 · 防误滑" else "模拟中 · 可固定",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = if (course.isLocked) FontWeight.SemiBold else FontWeight.Medium,
              color = if (course.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = if (course.countInGpa) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.65f else 0.78f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier
            .clip(CircleShape)
            .border(
              width = 0.5.dp,
              color = if (course.countInGpa) {
                Color.Transparent
              } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
              },
              shape = CircleShape,
            )
            .bounceClick(
              pressedScale = 0.94f,
              haptic = AppleHapticType.NONE,
              onClick = onToggleCountInGpa,
            ),
        ) {
          Text(
            text = if (course.countInGpa) "计入绩点" else "不计绩点 · 选修",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (course.countInGpa) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
          )
        }
      }

      if (!course.isLocked) {
        Spacer(Modifier.height(4.dp))
        Slider(
          value = course.score.toFloat().coerceIn(0f, 100f),
          onValueChange = { onScoreChange(it.roundToInt()) },
          valueRange = 0f..100f,
          modifier = Modifier.padding(end = 6.dp),
        )

        if (nextBracketTip != null) {
          Text(
            text = "提分提示：$nextBracketTip",
            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
private fun PriorBaselineDialog(
  priorCredits: Double,
  priorGpa: Double,
  maxScale: Double,
  onDismiss: () -> Unit,
  onConfirm: (Double, Double) -> Unit,
) {
  var creditsText by remember { mutableStateOf(priorCredits.toString()) }
  var gpaText by remember { mutableStateOf(priorGpa.toString()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("设置历史已修成绩基线", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "若已从教务导入全部学期的成绩，请将已修学分填为 0（点击下方「清零基线」即可），避免重复计算。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = creditsText,
          onValueChange = { creditsText = it },
          label = { Text("已修总学分") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = gpaText,
          onValueChange = { gpaText = it },
          label = { Text("已有总 GPA（0 ~ %.1f）".format(maxScale)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val c = creditsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
          val g = gpaText.toDoubleOrNull()?.coerceIn(0.0, maxScale) ?: 0.0
          onConfirm(c, g)
        },
      ) {
        Text("确定")
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = { onConfirm(0.0, 0.0) }) { Text("清零基线") }
        TextButton(onClick = onDismiss) { Text("取消") }
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GpaCourseEditorDialog(
  initial: GpaCourse?,
  defaultSemester: String,
  knownSemesters: List<String>,
  onDismiss: () -> Unit,
  onConfirm: (GpaCourse) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var semesterText by remember { mutableStateOf(initial?.semester ?: defaultSemester) }
  var creditText by remember { mutableStateOf(GpaCalculator.formatCredit(initial?.credit ?: 3.0)) }
  var scoreText by remember { mutableStateOf((initial?.score ?: 85).toString()) }
  var countInGpa by remember { mutableStateOf(initial?.countInGpa ?: true) }
  var isLocked by remember { mutableStateOf(initial?.isLocked ?: false) }

  val quickLevels = listOf(
    "优/A (95)" to 95,
    "良/B (85)" to 85,
    "通过 (80)" to 80,
    "中/C (75)" to 75,
    "及格/D (65)" to 65,
    "不及格 (0)" to 0,
  )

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
          placeholder = { Text("例如：计算机组成原理") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = semesterText,
          onValueChange = { semesterText = it },
          label = { Text("学年学期（选填）") },
          placeholder = { Text("例如：2025-2026-1") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (knownSemesters.isNotEmpty()) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            knownSemesters.take(6).forEach { sem ->
              AssistChip(
                onClick = { semesterText = sem },
                label = { Text(sem) },
              )
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = creditText,
            onValueChange = { creditText = it },
            label = { Text("学分") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = scoreText,
            onValueChange = { scoreText = it },
            label = { Text("分数 (0-100)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text(
          text = "郑大五级/三级制快速填入：",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          quickLevels.forEach { (label, valScore) ->
            AssistChip(
              onClick = { scoreText = valScore.toString() },
              label = { Text(label) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("计入绩点 (GPA)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
              text = "公选/无绩点选修课可关闭此项",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = countInGpa, onCheckedChange = { countInGpa = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("固定成绩（禁止滑动修改）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
              text = "隐藏滑块，防止列表滚动时误改真实成绩",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = isLocked, onCheckedChange = { isLocked = it })
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = {
          onConfirm(
            GpaCourse(
              id = initial?.id ?: UUID.randomUUID().toString(),
              name = name.trim(),
              credit = creditText.toDoubleOrNull()?.coerceIn(0.25, 20.0) ?: (initial?.credit ?: 3.0),
              score = scoreText.toIntOrNull()?.coerceIn(0, 100) ?: (initial?.score ?: 85),
              isLocked = isLocked,
              countInGpa = countInGpa,
              officialGradePoint = initial?.officialGradePoint,
              semester = semesterText.trim(),
            ),
          )
        },
      ) {
        Text(if (initial == null) "添加" else "保存")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}
