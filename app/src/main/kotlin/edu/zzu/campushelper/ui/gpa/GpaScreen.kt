package edu.zzu.campushelper.ui.gpa

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.GpaCalculator
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.GpaMode
import kotlinx.coroutines.launch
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
  onAddCourse: (String, Double, Int) -> Unit,
  onRestoreCourse: (GpaCourse) -> Unit,
  onDeleteCourse: (String) -> Unit,
  onImportFromSchedule: () -> Unit,
  onOpenPortalImport: () -> Unit,
  onOpenThemePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var showPriorDialog by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val summary = remember(courses, mode, priorCredits, priorGpa) {
    GpaCalculator.summarize(courses, mode, priorCredits, priorGpa)
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "添加模拟课程")
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      contentPadding = PaddingValues(top = 10.dp, bottom = 92.dp),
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
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "拖动下方成绩滑块，实时测算本学期与累计总绩点",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onOpenThemePicker) {
            Icon(Icons.Rounded.Palette, contentDescription = "切换主题配色")
          }
        }
      }

      // Hero GPA Dashboard
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column {
                Text(
                  text = "预计累计总绩点",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                  Text(
                    text = "%.2f".format(summary.cumulativeGpa),
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "/ %.1f".format(mode.maxScale),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.padding(bottom = 6.dp),
                  )
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primary,
                ) {
                  Text(
                    text = "本学期 %.2f".format(summary.semesterGpa),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                  text = "加权均分 %.1f".format(summary.weightedAverageScore),
                  style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = summary.standingHint,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Mode Switcher & Prior Baseline
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "绩点算法切换",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              GpaMode.entries.forEach { m ->
                FilterChip(
                  selected = mode == m,
                  onClick = { onModeChange(m) },
                  label = { Text(m.label) },
                )
              }
            }
            Text(
              text = mode.formulaHint,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "历史已修成绩基线（如大一全年）",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "已修 %.1f 学分 · 已有 GPA %.2f · 总计 %.1f 学分".format(
                    priorCredits,
                    priorGpa,
                    summary.totalCredits,
                  ),
                  style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(onClick = { showPriorDialog = true }) {
                Icon(Icons.Rounded.Edit, contentDescription = "修改历史基线")
              }
            }
          }
        }
      }

      // Section Header + Import Buttons
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "本学期课程模拟 (${courses.size}门 · %.1f学分)".format(summary.semesterCredits),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
              onClick = onOpenPortalImport,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(5.dp))
              Text("教务/豫见郑大导入成绩", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
              onClick = onImportFromSchedule,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("从课表导入", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      items(courses, key = { it.id }) { course ->
        GpaCourseSliderCard(
          course = course,
          mode = mode,
          onScoreChange = { onScoreChange(course.id, it) },
          onDelete = {
            val deleted = course
            onDeleteCourse(deleted.id)
            scope.launch {
              val res = snackbarHostState.showSnackbar(
                message = "已移除「${deleted.name}」",
                actionLabel = "撤销",
                duration = SnackbarDuration.Short,
              )
              if (res == SnackbarResult.ActionPerformed) {
                onRestoreCourse(deleted)
              }
            }
          },
        )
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
        onUpdatePrior(c, g)
        showPriorDialog = false
      },
    )
  }

  if (showAddDialog) {
    AddGpaCourseDialog(
      onDismiss = { showAddDialog = false },
      onConfirm = { name, credit, score ->
        onAddCourse(name, credit, score)
        showAddDialog = false
      },
    )
  }
}

@Composable
private fun GpaCourseSliderCard(
  course: GpaCourse,
  mode: GpaMode,
  onScoreChange: (Int) -> Unit,
  onDelete: () -> Unit,
) {
  val point = GpaCalculator.scoreToPoint(course.score, mode)
  val nextBracketTip = remember(course.score, mode) {
    if (mode != GpaMode.ZZU_4_STEP) {
      null
    } else {
      val thresholds = listOf(60 to 1.0, 64 to 1.5, 68 to 2.0, 72 to 2.3, 75 to 2.7, 78 to 3.0, 82 to 3.3, 85 to 3.7, 90 to 4.0)
      val next = thresholds.firstOrNull { (threshold, _) -> course.score < threshold && threshold - course.score <= 3 }
      next?.let { (threshold, targetGp) -> "再提 ${threshold - course.score} 分冲到 $targetGp 档！" }
    }
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  ) {
    Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = course.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${course.credit} 学分 · 单科绩点 %.2f".format(point),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (course.score >= 85) {
              MaterialTheme.colorScheme.secondaryContainer
            } else if (course.score < 60) {
              MaterialTheme.colorScheme.errorContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
          ) {
            Text(
              text = "${course.score} 分",
              style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "删除课程",
              modifier = Modifier.size(20.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(4.dp))
      Slider(
        value = course.score.toFloat(),
        onValueChange = { onScoreChange(it.roundToInt()) },
        valueRange = 50f..100f,
        modifier = Modifier.padding(end = 8.dp),
      )

      if (nextBracketTip != null) {
        Text(
          text = "提分提示：$nextBracketTip",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Medium,
        )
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

@Composable
private fun AddGpaCourseDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, Double, Int) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var creditText by remember { mutableStateOf("3.0") }
  var scoreText by remember { mutableStateOf("85") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("添加模拟课程", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            label = { Text("预期分数") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = {
          onConfirm(
            name,
            creditText.toDoubleOrNull()?.coerceIn(0.5, 12.0) ?: 3.0,
            scoreText.toIntOrNull()?.coerceIn(0, 100) ?: 85,
          )
        },
      ) {
        Text("添加")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}
