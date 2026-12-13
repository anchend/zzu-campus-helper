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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
  onToggleCountInGpa: (String) -> Unit,
  onSaveCourse: (GpaCourse) -> Unit,
  onRestoreCourse: (GpaCourse) -> Unit,
  onDeleteCourse: (String) -> Unit,
  onImportFromSchedule: () -> Unit,
  onOpenPortalImport: () -> Unit,
  onOpenThemePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingCourse by remember { mutableStateOf<GpaCourse?>(null) }
  var showPriorDialog by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val bottomNavClearance = LocalBottomNavClearance.current
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val listState = rememberLazyListState()

  val summary = remember(courses, mode, priorCredits, priorGpa) {
    GpaCalculator.summarize(courses, mode, priorCredits, priorGpa)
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
                text = "导入成绩自动固定防误滑，模拟课程可滑动测算",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(Modifier.width(10.dp))
            LiquidGlassSurface(
              shape = CircleShape,
              elevation = if (isDark) 10.dp else 8.dp,
              blurRadius = 14.dp,
              modifier = Modifier
                .size(40.dp)
                .bounceClick(
                  pressedScale = 0.92f,
                  haptic = AppleHapticType.CONFIRM,
                  onClick = onOpenThemePicker,
                ),
            ) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Palette,
                  contentDescription = "切换主题配色",
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        // Hero GPA Dashboard (solid elevated Apple surface with subtle top primary tint — zero glass-on-glass)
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
                      text = "%.2f".format(summary.cumulativeGpa),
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
                      text = "本学期 %.2f".format(summary.semesterGpa),
                      style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = "加权均分 %.1f".format(summary.weightedAverageScore),
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Spacer(Modifier.height(12.dp))
              AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.45f)
              Spacer(Modifier.height(10.dp))

              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.AutoMirrored.Rounded.TrendingUp,
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                  tint = primary,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                  text = summary.standingHint,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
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
                    text = "历史已修成绩基线（如大一全年）",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = "已修 ${GpaCalculator.formatCredit(priorCredits)} 学分 · 已有 GPA %.2f · 总计 ${GpaCalculator.formatCredit(summary.totalCredits)} 学分".format(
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

        // Section Header + Tactile Import Pills
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = if (summary.excludedCourseCount > 0) {
                "本学期课程 (${courses.size}门 · 计绩点${GpaCalculator.formatCredit(summary.gpaCredits)}学分 · ${summary.excludedCourseCount}门不计绩点)"
              } else {
                "本学期课程 (${courses.size}门 · ${GpaCalculator.formatCredit(summary.semesterCredits)}学分)"
              },
              style = MaterialTheme.typography.titleMedium.tabularNumbers(),
              color = MaterialTheme.colorScheme.onBackground,
            )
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

        items(courses, key = { it.id }) { course ->
          GpaCourseSliderCard(
            course = course,
            mode = mode,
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

      // Subtle Top Edge Fade under transparent status bar when scrolled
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

      // Floating Liquid Glass Add Button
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

  if (showEditorDialog) {
    GpaCourseEditorDialog(
      initial = editingCourse,
      onDismiss = { showEditorDialog = false },
      onConfirm = { saved ->
        haptics.confirm()
        onSaveCourse(saved)
        showEditorDialog = false
      },
    )
  }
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
          Text(
            text = if (point != null) {
              "${GpaCalculator.formatCredit(course.credit)} 学分 · 单科绩点 %.2f".format(point)
            } else {
              "${GpaCalculator.formatCredit(course.credit)} 学分 · 不计入绩点"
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

      // Status & quick toggles: Lock (fixed imported grade) + Count in GPA (elective toggle)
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
          text = "填入大一等已结课的总学分和当前绩点（填 0 表示仅看本学期）。",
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
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GpaCourseEditorDialog(
  initial: GpaCourse?,
  onDismiss: () -> Unit,
  onConfirm: (GpaCourse) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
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
