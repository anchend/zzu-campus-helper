package edu.zzu.campushelper.ui.schedule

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.ui.theme.CourseColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

private val CourseColorNames = listOf("郑大红", "眉湖青", "荷园绿", "银杏金", "图书馆紫", "科教蓝")

@Composable
fun ScheduleScreen(
  currentWeek: Int,
  semesterStartDateIso: String,
  courses: List<CourseItem>,
  onWeekChange: (Int) -> Unit,
  onSetSemesterStartDate: (String) -> Unit,
  onSaveCourse: (CourseItem) -> Unit,
  onDeleteCourse: (String) -> Unit,
  onClearCourses: () -> Unit,
  onRestoreSamples: () -> Unit,
  onOpenPortalImport: () -> Unit,
  onOpenThemePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showSemesterDateDialog by remember { mutableStateOf(false) }
  var showWeekend by remember { mutableStateOf(true) }
  var editingCourse by remember { mutableStateOf<CourseItem?>(null) }
  var inspectedCourse by remember { mutableStateOf<CourseItem?>(null) }
  var showMenu by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val todayDayOfWeek = LocalDate.now().dayOfWeek.value // 1..7
  val nowTime = LocalTime.now()
  val activeWeekCourses = remember(courses, currentWeek) {
    courses.filter { it.isActiveInWeek(currentWeek) }
  }
  val nextCourse = remember(activeWeekCourses, todayDayOfWeek) {
    findNextCourse(activeWeekCourses, todayDayOfWeek, nowTime)
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingCourse = null
          showAddDialog = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "添加课程")
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(innerPadding)
        .padding(horizontal = 14.dp),
    ) {
      Spacer(Modifier.height(8.dp))

      // Header with Week Switcher
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "郑大主校区课表",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "本周共 ${activeWeekCourses.size} 门课" + if (semesterStartDateIso.isNotBlank()) " · 自动周次" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { onWeekChange(currentWeek - 1) },
              ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周", modifier = Modifier.size(20.dp))
              }
              Text(
                text = "第${currentWeek}周",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
              )
              IconButton(
                onClick = { onWeekChange(currentWeek + 1) },
              ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周", modifier = Modifier.size(20.dp))
              }
            }
          }
          Box {
            IconButton(onClick = onOpenThemePicker) {
              Icon(Icons.Rounded.Palette, contentDescription = "切换主题配色")
            }
          }
          Box {
            IconButton(onClick = { showMenu = true }) {
              Icon(Icons.Rounded.MoreVert, contentDescription = "课表更多选项")
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
              DropdownMenuItem(
                text = { Text("从教务系统 / 豫见郑大导入") },
                onClick = {
                  showMenu = false
                  onOpenPortalImport()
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
                  onRestoreSamples()
                },
              )
              DropdownMenuItem(
                text = { Text("清空全部课程", color = MaterialTheme.colorScheme.error) },
                onClick = {
                  showMenu = false
                  showClearConfirm = true
                },
              )
            }
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      // Quick Import & 5/7 Day Toggle Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onOpenPortalImport,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("导入郑大教务 / 豫见郑大课表", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        FilterChip(
          selected = showWeekend,
          onClick = { showWeekend = !showWeekend },
          label = { Text(if (showWeekend) "7天视图" else "5天视图", style = MaterialTheme.typography.labelSmall) },
        )
      }

      Spacer(Modifier.height(8.dp))

      // Next Class Banner
      NextClassCard(
        nextCourse = nextCourse,
        todayDayOfWeek = todayDayOfWeek,
        onClick = { course -> inspectedCourse = course },
      )

      Spacer(Modifier.height(10.dp))

      // Responsive Timetable Grid (fits screen width cleanly with zero hidden off-screen columns)
      TimetableGrid(
        courses = activeWeekCourses,
        todayDayOfWeek = todayDayOfWeek,
        dayCount = if (showWeekend) 7 else 5,
        onCourseClick = { inspectedCourse = it },
        modifier = Modifier.weight(1f),
      )
    }
  }

  inspectedCourse?.let { course ->
    CourseDetailDialog(
      course = course,
      onDismiss = { inspectedCourse = null },
      onEdit = {
        inspectedCourse = null
        editingCourse = course
        showAddDialog = true
      },
      onDelete = {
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
            onSaveCourse(deleted)
          }
        }
      },
    )
  }

  if (showAddDialog) {
    CourseEditorDialog(
      initial = editingCourse,
      onDismiss = { showAddDialog = false },
      onConfirm = { saved ->
        onSaveCourse(saved)
        showAddDialog = false
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("清空全部 ${courses.size} 门课程？", fontWeight = FontWeight.Bold) },
      text = { Text("清空后当前课表会被移除且无法自动恢复（仍可重新从教务系统导入或恢复示例课表）。") },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          onClick = {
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
      onDismiss = { showSemesterDateDialog = false },
      onConfirm = { iso ->
        onSetSemesterStartDate(iso)
        showSemesterDateDialog = false
      },
    )
  }
}

private fun findNextCourse(
  courses: List<CourseItem>,
  todayDayOfWeek: Int,
  nowTime: LocalTime,
): CourseItem? {
  if (courses.isEmpty()) return null
  val todayUpcoming = courses
    .filter { it.dayOfWeek == todayDayOfWeek }
    .filter {
      val end = ZzuScheduleMeta.periodSlots.firstOrNull { slot -> slot.period == it.endPeriod }?.endTime
      end == null || end.isAfter(nowTime)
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
  onClick: (CourseItem) -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (nextCourse != null) Modifier.clickable { onClick(nextCourse) } else Modifier),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.primaryContainer,
    ),
  ) {
    if (nextCourse == null) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          Icons.Rounded.School,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(10.dp))
        Text(
          text = "本周暂无课程安排，可点击上方导入教务课表或右下角 + 添加",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    } else {
      val dayPrefix = if (nextCourse.dayOfWeek == todayDayOfWeek) {
        "今日下节"
      } else {
        "最近一节 · ${ZzuScheduleMeta.dayLabels[nextCourse.dayOfWeek - 1]}"
      }
      Column(modifier = Modifier.padding(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary,
          ) {
            Text(
              text = dayPrefix,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Text(
            text = ZzuScheduleMeta.formatPeriodRange(nextCourse.startPeriod, nextCourse.endPeriod),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Medium,
          )
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = nextCourse.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Rounded.LocationOn,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = nextCourse.location,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          if (nextCourse.teacher.isNotBlank()) {
            Text(
              text = "  ·  ${nextCourse.teacher}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TimetableGrid(
  courses: List<CourseItem>,
  todayDayOfWeek: Int,
  dayCount: Int,
  onCourseClick: (CourseItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val timeColumnWidth = 40.dp
  val periodHeight = 62.dp
  val verticalScroll = rememberScrollState()

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 1.dp,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val dayColumnWidth = ((maxWidth - timeColumnWidth) / dayCount).coerceAtLeast(42.dp)
      val visibleCourses = remember(courses, dayCount) {
        courses.filter { it.dayOfWeek in 1..dayCount }
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // Day Header Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.width(timeColumnWidth),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "节次",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(modifier = Modifier.fillMaxWidth()) {
            for (idx in 0 until dayCount) {
              val label = ZzuScheduleMeta.dayLabels[idx]
              val isToday = (idx + 1) == todayDayOfWeek
              Box(
                modifier = Modifier.width(dayColumnWidth),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) {
                      MaterialTheme.colorScheme.onPrimary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Scrollable Period Rows + Positioned Course Cards (with bottom clearance for FAB)
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll),
        ) {
          Row(modifier = Modifier.fillMaxWidth()) {
            // Left Period Labels
            Column(modifier = Modifier.width(timeColumnWidth)) {
              for (period in 1..10) {
                Box(
                  modifier = Modifier
                    .width(timeColumnWidth)
                    .height(periodHeight)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                      text = "$period",
                      style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = ZzuScheduleMeta.periodStartLabel(period),
                      fontSize = 10.sp,
                      style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            // Right Day Grid Canvas
            Box(
              modifier = Modifier
                .width(dayColumnWidth * dayCount)
                .height(periodHeight * 10),
            ) {
              Column {
                for (period in 1..10) {
                  Row {
                    for (day in 1..dayCount) {
                      val isToday = day == todayDayOfWeek
                      Box(
                        modifier = Modifier
                          .width(dayColumnWidth)
                          .height(periodHeight)
                          .background(
                            if (isToday) {
                              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)
                            } else {
                              Color.Transparent
                            },
                          )
                          .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                      )
                    }
                  }
                }
              }

              visibleCourses.forEach { course ->
                val dayOffset = (course.dayOfWeek - 1).coerceIn(0, dayCount - 1)
                val startP = course.startPeriod.coerceIn(1, 10)
                val span = (course.endPeriod - course.startPeriod + 1).coerceAtLeast(1)
                val blockColor = CourseColors[course.colorIndex.mod(CourseColors.size)]

                Box(
                  modifier = Modifier
                    .offset(
                      x = dayColumnWidth * dayOffset + 1.5.dp,
                      y = periodHeight * (startP - 1) + 2.dp,
                    )
                    .width(dayColumnWidth - 3.dp)
                    .height(periodHeight * span - 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(blockColor)
                    .clickable { onCourseClick(course) }
                    .padding(4.dp),
                ) {
                  Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = course.name,
                      color = Color.White,
                      fontSize = 11.sp,
                      lineHeight = 14.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 3,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "@${course.location}",
                      color = Color.White,
                      fontSize = 10.sp,
                      lineHeight = 12.sp,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
          // Bottom clearance so FAB never overlaps periods 9-10
          Spacer(Modifier.height(88.dp))
        }
      }
    }
  }
}

@Composable
private fun CourseDetailDialog(
  course: CourseItem,
  onDismiss: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(course.name, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailLine(Icons.Rounded.LocationOn, "上课地点：${course.location}")
        DetailLine(
          Icons.Rounded.Schedule,
          "${ZzuScheduleMeta.dayLabels[course.dayOfWeek - 1]} ${ZzuScheduleMeta.formatPeriodRange(course.startPeriod, course.endPeriod)}",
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
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(8.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseEditorDialog(
  initial: CourseItem?,
  onDismiss: () -> Unit,
  onConfirm: (CourseItem) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var location by remember { mutableStateOf(initial?.location ?: "南核心教学楼 ") }
  var teacher by remember { mutableStateOf(initial?.teacher ?: "") }
  var dayOfWeek by remember { mutableIntStateOf(initial?.dayOfWeek ?: 1) }
  var startPeriod by remember { mutableIntStateOf(initial?.startPeriod ?: 1) }
  var endPeriod by remember { mutableIntStateOf(initial?.endPeriod ?: 2) }
  var creditText by remember { mutableStateOf((initial?.credit ?: 3.0).toString()) }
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
          placeholder = { Text("例如：南核心教学楼 2-204") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("主校区常用教学楼快选：", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ZzuScheduleMeta.mainCampusBuildings.forEach { building ->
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
        Text("节次（1-10节）：第 $startPeriod - $endPeriod 节", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              val next = if (startPeriod >= 9) 1 else startPeriod + 2
              startPeriod = next
              endPeriod = (next + 1).coerceAtMost(10)
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("切换大节 (${startPeriod}-${endPeriod})")
          }
          OutlinedButton(
            onClick = {
              endPeriod = if (endPeriod >= 10 || endPeriod - startPeriod >= 3) startPeriod else endPeriod + 1
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("调节连堂节数")
          }
        }
        Text("卡片颜色：", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
          onConfirm(
            CourseItem(
              id = initial?.id ?: UUID.randomUUID().toString(),
              name = name.trim(),
              location = location.trim(),
              teacher = teacher.trim(),
              dayOfWeek = dayOfWeek,
              startPeriod = startPeriod,
              endPeriod = endPeriod.coerceAtLeast(startPeriod),
              startWeek = initial?.startWeek ?: 1,
              endWeek = initial?.endWeek ?: 18,
              credit = creditText.toDoubleOrNull()?.coerceIn(0.5, 12.0) ?: 3.0,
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

@Composable
private fun SemesterStartDateDialog(
  currentIso: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var dateText by remember { mutableStateOf(currentIso.ifBlank { LocalDate.now().minusWeeks(14).toString() }) }
  val isValid = remember(dateText) { runCatching { LocalDate.parse(dateText.trim()) }.isSuccess }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("设置本学期第一周周一", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "填好后每次打开 App 都会按今天自动计算当前是第几周。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = dateText,
          onValueChange = { dateText = it },
          label = { Text("开学第一周日期 (YYYY-MM-DD)") },
          isError = !isValid,
          supportingText = if (!isValid) {
            { Text("请使用 YYYY-MM-DD 格式，如 2026-09-07") }
          } else null,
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
}
