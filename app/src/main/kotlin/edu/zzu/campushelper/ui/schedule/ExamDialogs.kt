package edu.zzu.campushelper.ui.schedule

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.tabularNumbers
import java.time.LocalDate
import java.util.UUID

internal val ExamAccentColor = Color(0xFFD84315)

@Composable
internal fun ExamAlertBanner(
  weekExams: List<ExamItem>,
  soonExam: ExamItem?,
  todayDate: LocalDate,
  onOpenManager: () -> Unit,
  onJumpToExamWeek: (ExamItem) -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val displayText = when {
    weekExams.isNotEmpty() -> {
      val first = weekExams.first()
      val dateTag = first.dateIso.takeLast(5)
      val seatTag = first.seatNumber.takeIf { it.isNotBlank() }?.let { " · 座$it" }.orEmpty()
      "本周 ${weekExams.size} 场考试 · ${first.courseName} ($dateTag ${first.startTime}$seatTag)"
    }
    soonExam != null -> {
      val days = soonExam.daysUntil(todayDate) ?: 0L
      val tag = when (days) {
        0L -> "今天开考"
        1L -> "明天开考"
        else -> "还有 ${days} 天"
      }
      "临考提醒 · ${soonExam.courseName}（$tag · ${soonExam.startTime}）"
    }
    else -> return
  }

  val shape = RoundedCornerShape(14.dp)
  Surface(
    shape = shape,
    color = ExamAccentColor.copy(alpha = if (isDark) 0.22f else 0.11f),
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .border(0.75.dp, ExamAccentColor.copy(alpha = if (isDark) 0.42f else 0.28f), shape)
      .bounceClick(
        pressedScale = 0.985f,
        haptic = AppleHapticType.TAP,
        onClick = {
          if (weekExams.isEmpty() && soonExam != null) {
            onJumpToExamWeek(soonExam)
          } else {
            onOpenManager()
          }
        },
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(ExamAccentColor),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "考",
          color = Color.White,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        text = displayText,
        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
        fontWeight = FontWeight.SemiBold,
        color = if (isDark) Color(0xFFFFAB91) else Color(0xFFBF360C),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = "管理",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (isDark) Color(0xFFFFCCBC) else ExamAccentColor,
      )
    }
  }
}

@Composable
internal fun ExamManagerDialog(
  exams: List<ExamItem>,
  semesterStartDateIso: String,
  todayDate: LocalDate,
  fallbackCurrentWeek: Int? = null,
  onDismiss: () -> Unit,
  onOpenImport: () -> Unit = {},
  onAddNew: () -> Unit,
  onEdit: (ExamItem) -> Unit,
  onDelete: (ExamItem) -> Unit,
  onJumpToWeek: (Int) -> Unit,
) {
  val sorted = remember(exams) {
    exams.sortedWith(compareBy({ it.dateIso }, { it.startTime }))
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.EventNote,
            contentDescription = null,
            tint = ExamAccentColor,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "考试安排 (${exams.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = onOpenImport,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text("导入", maxLines = 1, softWrap = false)
          }
          TextButton(
            onClick = onAddNew,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(2.dp))
            Text("添加", maxLines = 1, softWrap = false)
          }
        }
      }
    },
    text = {
      if (sorted.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "还没有录入考试安排。",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            "添加后会自动按真实起止时刻画在课表网格里（不强行吸附到节次），并自动将周次扩展至期末考试周。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 380.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          sorted.forEach { exam ->
            val days = exam.daysUntil(todayDate)
            val weekNum = exam.parsedDate()?.let {
              ZzuScheduleMeta.weekOfDate(semesterStartDateIso, it, fallbackCurrentWeek, todayDate)
            }
            val badgeText = when {
              days == null -> "待定"
              days < 0L -> "已结束"
              days == 0L -> "今天"
              days == 1L -> "明天"
              else -> "剩${days}天"
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = exam.courseName,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                      shape = CircleShape,
                      color = if (days != null && days in 0L..7L) {
                        ExamAccentColor.copy(alpha = 0.16f)
                      } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                      },
                    ) {
                      Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        fontWeight = FontWeight.SemiBold,
                        color = if (days != null && days in 0L..7L) ExamAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = "${exam.dateIso} ${exam.timeRangeLabel()}" + (weekNum?.let { " · 第${it}周" }.orEmpty()),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  val place = exam.locationWithSeat()
                  if (place.isNotBlank()) {
                    Text(
                      text = place,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (exam.note.isNotBlank()) {
                    Text(
                      text = exam.note,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                if (weekNum != null) {
                  IconButton(
                    onClick = {
                      onJumpToWeek(weekNum)
                      onDismiss()
                    },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(
                      Icons.Rounded.Schedule,
                      contentDescription = "跳转到该周课表",
                      modifier = Modifier.size(18.dp),
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                IconButton(onClick = { onEdit(exam) }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Rounded.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onDelete(exam) }, modifier = Modifier.size(34.dp)) {
                  Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("完成") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExamEditorDialog(
  initial: ExamItem?,
  todayDate: LocalDate,
  onDismiss: () -> Unit,
  onSave: (ExamItem) -> Unit,
  onDelete: ((ExamItem) -> Unit)? = null,
) {
  var courseName by remember(initial) { mutableStateOf(initial?.courseName ?: "") }
  var dateIso by remember(initial) { mutableStateOf(initial?.dateIso ?: todayDate.plusDays(3).toString()) }
  var startTime by remember(initial) { mutableStateOf(initial?.startTime ?: "14:30") }
  var endTime by remember(initial) { mutableStateOf(initial?.endTime ?: "16:30") }
  var location by remember(initial) { mutableStateOf(initial?.location ?: "") }
  var seatNumber by remember(initial) { mutableStateOf(initial?.seatNumber ?: "") }
  var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "新增考试安排" else "编辑考试安排", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = courseName,
          onValueChange = { courseName = it; errorText = null },
          label = { Text("考试科目 *") },
          placeholder = { Text("如：计算机网络") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = dateIso,
          onValueChange = { dateIso = it; errorText = null },
          label = { Text("考试日期 (YYYY-MM-DD) *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("今天" to 0L, "明天" to 1L, "3天后" to 3L, "7天后" to 7L).forEach { (label, offset) ->
            val target = todayDate.plusDays(offset).toString()
            FilterChip(
              selected = dateIso == target,
              onClick = { dateIso = target; errorText = null },
              label = { Text(label) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = startTime,
            onValueChange = { startTime = it; errorText = null },
            label = { Text("开考 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endTime,
            onValueChange = { endTime = it; errorText = null },
            label = { Text("结束 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("考场教室") },
            placeholder = { Text("南核 3-201") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = seatNumber,
            onValueChange = { seatNumber = it },
            label = { Text("座位号") },
            placeholder = { Text("18号") },
            singleLine = true,
            modifier = Modifier.weight(0.9f),
          )
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("备注（闭卷/证件/计算器等）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (errorText != null) {
          Text(
            text = errorText!!,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanName = courseName.trim()
          val parsedDate = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
          val parsedStart = ZzuScheduleMeta.parseFlexibleLocalTime(startTime)
          val parsedEnd = ZzuScheduleMeta.parseFlexibleLocalTime(endTime)
          when {
            cleanName.isBlank() -> errorText = "请填写考试科目名称"
            parsedDate == null -> errorText = "日期格式应为 YYYY-MM-DD"
            parsedStart == null || parsedEnd == null -> errorText = "时间格式应为 HH:mm（如 08:30 或 14:30）"
            !parsedEnd.isAfter(parsedStart) -> errorText = "结束时间必须晚于开考时间"
            else -> {
              onSave(
                ExamItem(
                  id = initial?.id ?: "exam_${UUID.randomUUID().toString().take(8)}",
                  courseName = cleanName,
                  dateIso = parsedDate.toString(),
                  startTime = "%02d:%02d".format(parsedStart.hour, parsedStart.minute),
                  endTime = "%02d:%02d".format(parsedEnd.hour, parsedEnd.minute),
                  location = location.trim(),
                  seatNumber = seatNumber.trim(),
                  note = note.trim(),
                ),
              )
            }
          }
        },
      ) {
        Text("保存")
      }
    },
    dismissButton = {
      Row {
        if (initial != null && onDelete != null) {
          TextButton(onClick = { onDelete(initial) }) {
            Text("删除", color = MaterialTheme.colorScheme.error)
          }
        }
        TextButton(onClick = onDismiss) { Text("取消") }
      }
    },
  )
}
