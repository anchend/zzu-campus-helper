package edu.zzu.campushelper.ui.ddl

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DdlScreen(
  ddls: List<DdlItem>,
  onSaveDdl: (DdlItem) -> Unit,
  onToggleDone: (String) -> Unit,
  onDeleteDdl: (String) -> Unit,
  onOpenThemePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedCategory by remember { mutableStateOf<DdlCategory?>(null) }
  var editingItem by remember { mutableStateOf<DdlItem?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val today = remember { LocalDate.now() }

  val activeDdls = remember(ddls) { ddls.filterNot { it.isDone } }
  val urgentCount = remember(activeDdls, today) { activeDdls.count { it.daysRemaining(today) <= 3 } }
  val doneCount = ddls.size - activeDdls.size

  val filtered = remember(ddls, selectedCategory, today) {
    ddls
      .filter { selectedCategory == null || it.category == selectedCategory }
      .sortedWith(compareBy<DdlItem> { it.isDone }.thenBy { it.daysRemaining(today) })
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingItem = null
          showEditorDialog = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "新增 DDL")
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
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "DDL 倒计时墙",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "点击任意卡片可编辑详情，作业与考试统一追踪",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onOpenThemePicker) {
            Icon(Icons.Rounded.Palette, contentDescription = "切换主题配色")
          }
        }
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatTile(
            label = "进行中",
            value = "${activeDdls.size}",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          StatTile(
            label = "3天内紧急",
            value = "$urgentCount",
            containerColor = if (urgentCount > 0) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (urgentCount > 0) {
              MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
          )
          StatTile(
            label = "已完成",
            value = "$doneCount",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text("全部") },
          )
          DdlCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.label) },
            )
          }
        }
      }

      if (filtered.isEmpty()) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.EventNote,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.height(8.dp))
              Text("当前分类下没有待办 DDL", fontWeight = FontWeight.Medium)
              Text(
                "点右下角 + 记录下一个实验报告或期末考试吧",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(filtered, key = { it.id }) { item ->
          DdlCard(
            item = item,
            daysRemaining = item.daysRemaining(today),
            onEdit = {
              editingItem = item
              showEditorDialog = true
            },
            onToggleDone = { onToggleDone(item.id) },
            onDelete = {
              val deleted = item
              onDeleteDdl(deleted.id)
              scope.launch {
                val res = snackbarHostState.showSnackbar(
                  message = "已删除「${deleted.title}」",
                  actionLabel = "撤销",
                  duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                  onSaveDdl(deleted)
                }
              }
            },
          )
        }
      }
    }
  }

  if (showEditorDialog) {
    DdlEditorDialog(
      initial = editingItem,
      today = today,
      onDismiss = { showEditorDialog = false },
      onConfirm = { saved ->
        onSaveDdl(saved)
        showEditorDialog = false
      },
    )
  }
}

@Composable
private fun StatTile(
  label: String,
  value: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = containerColor,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        color = contentColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = 0.85f),
      )
    }
  }
}

@Composable
private fun DdlCard(
  item: DdlItem,
  daysRemaining: Long,
  onEdit: () -> Unit,
  onToggleDone: () -> Unit,
  onDelete: () -> Unit,
) {
  val isOverdue = !item.isDone && daysRemaining < 0
  val (badgeBg, badgeFg, badgeText) = when {
    item.isDone -> Triple(
      MaterialTheme.colorScheme.surfaceContainerHigh,
      MaterialTheme.colorScheme.onSurfaceVariant,
      "已完成",
    )
    isOverdue -> Triple(
      MaterialTheme.colorScheme.errorContainer,
      MaterialTheme.colorScheme.onErrorContainer,
      "逾期 ${-daysRemaining} 天",
    )
    daysRemaining == 0L -> Triple(
      MaterialTheme.colorScheme.primary,
      MaterialTheme.colorScheme.onPrimary,
      "今天截止",
    )
    daysRemaining <= 3L -> Triple(
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
      "剩 $daysRemaining 天",
    )
    daysRemaining <= 7L -> Triple(
      MaterialTheme.colorScheme.tertiaryContainer,
      MaterialTheme.colorScheme.onTertiaryContainer,
      "剩 $daysRemaining 天",
    )
    else -> Triple(
      MaterialTheme.colorScheme.secondaryContainer,
      MaterialTheme.colorScheme.onSecondaryContainer,
      "剩 $daysRemaining 天",
    )
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onEdit() },
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (item.isDone) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f)
      } else {
        MaterialTheme.colorScheme.surfaceContainerLow
      },
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (item.isDone) 0.dp else 1.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.Top,
    ) {
      IconButton(onClick = onToggleDone) {
        Icon(
          imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
          contentDescription = if (item.isDone) "标为未完成" else "标为已完成",
          tint = if (item.isDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        )
      }
      Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = item.category.label,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            if (item.courseName.isNotBlank()) {
              Text(
                text = item.courseName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Surface(shape = RoundedCornerShape(10.dp), color = badgeBg) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (isOverdue) {
                Icon(
                  Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  tint = badgeFg,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = badgeFg,
              )
            }
          }
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
          color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        if (item.note.isNotBlank()) {
          Spacer(Modifier.height(3.dp))
          Text(
            text = item.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "截止日期：${item.dueDateIso}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "删除 DDL",
              modifier = Modifier.size(20.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DdlEditorDialog(
  initial: DdlItem?,
  today: LocalDate,
  onDismiss: () -> Unit,
  onConfirm: (DdlItem) -> Unit,
) {
  var title by remember { mutableStateOf(initial?.title ?: "") }
  var courseName by remember { mutableStateOf(initial?.courseName ?: "") }
  var category by remember { mutableStateOf(initial?.category ?: DdlCategory.HOMEWORK) }
  var dueDateText by remember { mutableStateOf(initial?.dueDateIso ?: today.plusDays(3).toString()) }
  var note by remember { mutableStateOf(initial?.note ?: "") }

  val isValidDate = remember(dueDateText) {
    runCatching { LocalDate.parse(dueDateText.trim()) }.isSuccess
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "新增 DDL 倒计时" else "编辑 DDL 倒计时", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("任务标题") },
          placeholder = { Text("例如：数据结构实验三报告") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = courseName,
          onValueChange = { courseName = it },
          label = { Text("关联科目（选填）") },
          placeholder = { Text("例如：数据结构与算法") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("分类：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          DdlCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat.label) },
            )
          }
        }
        OutlinedTextField(
          value = dueDateText,
          onValueChange = { dueDateText = it },
          label = { Text("截止日期 (YYYY-MM-DD)") },
          isError = !isValidDate,
          supportingText = if (!isValidDate) {
            { Text("请使用 YYYY-MM-DD 格式，例如 $today") }
          } else null,
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(1L to "明天", 3L to "3天后", 7L to "1周后", 14L to "2周后").forEach { (days, label) ->
            AssistChip(
              onClick = { dueDateText = today.plusDays(days).toString() },
              label = { Text(label) },
            )
          }
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("备注（选填）") },
          placeholder = { Text("提交平台、注意事项等") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = title.isNotBlank() && isValidDate,
        onClick = {
          onConfirm(
            DdlItem(
              id = initial?.id ?: UUID.randomUUID().toString(),
              title = title.trim(),
              courseName = courseName.trim(),
              category = category,
              dueDateIso = dueDateText.trim(),
              note = note.trim(),
              isDone = initial?.isDone ?: false,
            ),
          )
        },
      ) {
        Text(if (initial == null) "添加" else "保存")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("取消")
      }
    },
  )
}
