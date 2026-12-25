package edu.zzu.campushelper.ui.ddl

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import edu.zzu.campushelper.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DdlScreen(
  ddls: List<DdlItem>,
  scheduleCourseNames: List<String> = emptyList(),
  prefillCourseName: String? = null,
  onConsumePrefillCourse: () -> Unit = {},
  onSaveDdl: (DdlItem) -> Unit,
  onToggleDone: (String) -> Unit,
  onDeleteDdl: (String) -> Unit,
  onClearCompleted: () -> List<DdlItem> = { emptyList() },
  onRestoreDdls: (List<DdlItem>) -> Unit = {},
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
  val selectedCategory = remember(selectedCategoryName) {
    selectedCategoryName?.let { name -> DdlCategory.entries.firstOrNull { it.name == name } }
  }
  var showCompletedSection by rememberSaveable { mutableStateOf(true) }
  var editingItem by remember { mutableStateOf<DdlItem?>(null) }
  var editorPrefillCourse by remember { mutableStateOf("") }
  var showEditorDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val bottomNavClearance = LocalBottomNavClearance.current
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val listState = rememberLazyListState()
  val lifecycleOwner = LocalLifecycleOwner.current

  var today by remember { mutableStateOf(LocalDate.now()) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        today = LocalDate.now()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(prefillCourseName) {
    if (!prefillCourseName.isNullOrBlank()) {
      editingItem = null
      editorPrefillCourse = prefillCourseName
      showEditorDialog = true
      onConsumePrefillCourse()
    }
  }

  val activeDdls = remember(ddls) { ddls.filterNot { it.isDone } }
  val urgentCount = remember(activeDdls, today) { activeDdls.count { it.daysRemaining(today) <= 3 } }
  val doneCount = ddls.size - activeDdls.size

  val filteredActive = remember(ddls, selectedCategory, today) {
    ddls
      .filter { !it.isDone && (selectedCategory == null || it.category == selectedCategory) }
      .sortedWith(
        compareBy<DdlItem> { it.daysRemaining(today) }
          .thenBy { it.dueMinuteOfDay() }
          .thenBy { it.title },
      )
  }

  val filteredDone = remember(ddls, selectedCategory, today) {
    ddls
      .filter { it.isDone && (selectedCategory == null || it.category == selectedCategory) }
      .sortedByDescending { it.dueDateIso }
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
                text = "DDL 倒计时墙",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "点击任意卡片可编辑时刻与详情，作业与考试统一追踪",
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
                  onClick = onOpenSettings,
                ),
            ) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Settings,
                  contentDescription = "偏好与工具中心",
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }

          Spacer(Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatTile(
              label = "进行中",
              value = "${activeDdls.size}",
              accentColor = MaterialTheme.colorScheme.secondary,
              highlighted = false,
              modifier = Modifier.weight(1f),
            )
            StatTile(
              label = "3天内紧急",
              value = "$urgentCount",
              accentColor = MaterialTheme.colorScheme.primary,
              highlighted = urgentCount > 0,
              modifier = Modifier.weight(1f),
            )
            StatTile(
              label = "已完成",
              value = "$doneCount",
              accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              highlighted = false,
              modifier = Modifier.weight(1f),
            )
          }

          Spacer(Modifier.height(12.dp))

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            DdlFilterPill(
              label = "全部",
              selected = selectedCategory == null,
              onClick = { selectedCategoryName = null },
            )
            DdlCategory.entries.forEach { cat ->
              DdlFilterPill(
                label = cat.label,
                selected = selectedCategory == cat,
                onClick = {
                  selectedCategoryName = if (selectedCategory == cat) null else cat.name
                },
              )
            }
          }
        }

        if (filteredActive.isEmpty() && filteredDone.isEmpty()) {
          item {
            val emptyShape = RoundedCornerShape(20.dp)
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .shadow(
                  elevation = if (isDark) 0.dp else 4.dp,
                  shape = emptyShape,
                  ambientColor = Color.Black.copy(alpha = 0.06f),
                  spotColor = Color.Black.copy(alpha = 0.06f),
                )
                .then(
                  if (isDark) {
                    Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), emptyShape)
                  } else {
                    Modifier
                  },
                ),
              shape = emptyShape,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              tonalElevation = 0.dp,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.EventNote,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                  text = "当前分类下没有待办 DDL",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "点右下角 + 记录下一个实验报告或期末考试吧",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(filteredActive, key = { it.id }) { item ->
            DdlCard(
              item = item,
              daysRemaining = item.daysRemaining(today),
              onEdit = {
                editingItem = item
                editorPrefillCourse = ""
                showEditorDialog = true
              },
              onToggleDone = {
                if (item.isDone) haptics.tick() else haptics.confirm()
                onToggleDone(item.id)
              },
              onDelete = {
                haptics.reject()
                val deleted = item
                onDeleteDdl(deleted.id)
                scope.launch {
                  val res = snackbarHostState.showSnackbar(
                    message = "已删除「${deleted.title}」",
                    actionLabel = "撤销",
                    duration = SnackbarDuration.Short,
                  )
                  if (res == SnackbarResult.ActionPerformed) {
                    haptics.confirm()
                    onSaveDdl(deleted)
                  }
                }
              },
            )
          }

          if (filteredDone.isNotEmpty()) {
            item(key = "completed_header") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .clip(CircleShape)
                    .bounceClick(
                      pressedScale = 0.95f,
                      haptic = AppleHapticType.TICK,
                      onClick = { showCompletedSection = !showCompletedSection },
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                  Icon(
                    imageVector = if (showCompletedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "已完成 (${filteredDone.size})",
                    style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .clip(CircleShape)
                    .bounceClick(
                      pressedScale = 0.94f,
                      haptic = AppleHapticType.REJECT,
                      onClick = {
                        val removed = onClearCompleted()
                        if (removed.isNotEmpty()) {
                          scope.launch {
                            val res = snackbarHostState.showSnackbar(
                              message = "已清理 ${removed.size} 项已完成 DDL",
                              actionLabel = "撤销",
                              duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                              haptics.confirm()
                              onRestoreDdls(removed)
                            }
                          }
                        }
                      },
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                  Icon(
                    Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "清理已完成",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }

            if (showCompletedSection) {
              items(filteredDone, key = { it.id }) { item ->
                DdlCard(
                  item = item,
                  daysRemaining = item.daysRemaining(today),
                  onEdit = {
                    editingItem = item
                    editorPrefillCourse = ""
                    showEditorDialog = true
                  },
                  onToggleDone = {
                    haptics.tick()
                    onToggleDone(item.id)
                  },
                  onDelete = {
                    haptics.reject()
                    val deleted = item
                    onDeleteDdl(deleted.id)
                    scope.launch {
                      val res = snackbarHostState.showSnackbar(
                        message = "已删除「${deleted.title}」",
                        actionLabel = "撤销",
                        duration = SnackbarDuration.Short,
                      )
                      if (res == SnackbarResult.ActionPerformed) {
                        haptics.confirm()
                        onSaveDdl(deleted)
                      }
                    }
                  },
                )
              }
            }
          }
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
              editingItem = null
              editorPrefillCourse = ""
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
            contentDescription = "新增 DDL",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }
  }

  if (showEditorDialog) {
    DdlEditorDialog(
      initial = editingItem,
      prefillCourseName = editorPrefillCourse,
      scheduleCourseNames = scheduleCourseNames,
      today = today,
      onDismiss = { showEditorDialog = false },
      onConfirm = { saved ->
        haptics.confirm()
        onSaveDdl(saved)
        showEditorDialog = false
      },
    )
  }
}

@Composable
private fun DdlFilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val bg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    animationSpec = tween(170),
    label = "ddlPillBg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.onPrimary
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    animationSpec = tween(170),
    label = "ddlPillFg",
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .then(
        if (!selected) {
          Modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.40f else 0.55f),
            shape = CircleShape,
          )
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
      .padding(horizontal = 13.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = fg,
    )
  }
}

@Composable
private fun StatTile(
  label: String,
  value: String,
  accentColor: Color,
  highlighted: Boolean,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val shape = RoundedCornerShape(18.dp)
  val surfaceColor = if (highlighted) {
    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.10f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }

  Surface(
    modifier = modifier
      .shadow(
        elevation = if (isDark || highlighted) 0.dp else 4.dp,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.06f),
        spotColor = Color.Black.copy(alpha = 0.06f),
      )
      .then(
        if (isDark || highlighted) {
          Modifier.border(
            width = 0.5.dp,
            color = if (highlighted) {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
              MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            },
            shape = shape,
          )
        } else {
          Modifier
        },
      ),
    shape = shape,
    color = surfaceColor,
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 13.dp, horizontal = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
        fontWeight = FontWeight.Bold,
        color = accentColor,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
  val isDark = LocalIsDarkTheme.current
  val dueTime = item.effectiveDueTime()
  val cleanNote = item.displayNote()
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
      if (dueTime.isNotBlank()) "今天 $dueTime" else "今天截止",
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

  val cardShape = RoundedCornerShape(20.dp)
  val cardBg = if (item.isDone) {
    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.58f else 0.72f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark || item.isDone) 0.dp else 4.dp,
        shape = cardShape,
        ambientColor = Color.Black.copy(alpha = 0.06f),
        spotColor = Color.Black.copy(alpha = 0.06f),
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
        pressedScale = 0.98f,
        haptic = AppleHapticType.TAP,
        onClick = onEdit,
      ),
    shape = cardShape,
    color = cardBg,
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 10.dp, end = 14.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .bounceClick(
              pressedScale = 0.88f,
              haptic = AppleHapticType.NONE,
              onClick = onToggleDone,
            ),
        ) {
          Icon(
            imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (item.isDone) "标为未完成" else "标为已完成",
            tint = if (item.isDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(23.dp),
          )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Text(
                  text = item.category.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
              if (item.courseName.isNotBlank()) {
                Text(
                  text = item.courseName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = CircleShape, color = badgeBg) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (isOverdue) {
                  Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(13.dp),
                  )
                }
                Text(
                  text = badgeText,
                  style = MaterialTheme.typography.labelMedium.tabularNumbers(),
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
          if (cleanNote.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
              text = cleanNote,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp, alpha = 0.40f)

      val footerInfo = buildString {
        append("截止：${item.dueDateIso}")
        if (dueTime.isNotBlank()) append(" $dueTime")
        if (item.location.isNotBlank()) append(" · ${item.location}")
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 52.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = footerInfo,
          style = MaterialTheme.typography.labelSmall.tabularNumbers(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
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
            contentDescription = "删除 DDL",
            modifier = Modifier.size(19.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun DdlEditorDialog(
  initial: DdlItem?,
  prefillCourseName: String,
  scheduleCourseNames: List<String>,
  today: LocalDate,
  onDismiss: () -> Unit,
  onConfirm: (DdlItem) -> Unit,
) {
  var title by remember { mutableStateOf(initial?.title ?: "") }
  var courseName by remember { mutableStateOf(initial?.courseName ?: prefillCourseName) }
  var category by remember { mutableStateOf(initial?.category ?: DdlCategory.HOMEWORK) }
  var dueDateText by remember { mutableStateOf(initial?.dueDateIso ?: today.plusDays(3).toString()) }
  var dueTimeText by remember { mutableStateOf(initial?.effectiveDueTime().orEmpty()) }
  var locationText by remember { mutableStateOf(initial?.location.orEmpty()) }
  var note by remember { mutableStateOf(initial?.displayNote().orEmpty()) }
  var showCalendarPicker by remember { mutableStateOf(false) }

  val parsedDate = remember(dueDateText) {
    runCatching { LocalDate.parse(dueDateText.trim()) }.getOrNull()
  }
  val isValidDate = parsedDate != null
  val isValidTime = remember(dueTimeText) {
    val t = dueTimeText.trim()
    t.isEmpty() || (t.length == 5 && runCatching { LocalTime.parse(t) }.isSuccess)
  }
  val distinctCourses = remember(scheduleCourseNames) {
    scheduleCourseNames.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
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
        if (distinctCourses.isNotEmpty()) {
          Text(
            text = "从当前课表点选科目：",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            distinctCourses.forEach { name ->
              AssistChip(
                onClick = { courseName = name },
                label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }
        }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
          OutlinedTextField(
            value = dueDateText,
            onValueChange = { dueDateText = it },
            label = { Text("截止日期") },
            isError = !isValidDate,
            supportingText = if (!isValidDate) {
              { Text("格式 YYYY-MM-DD") }
            } else null,
            singleLine = true,
            modifier = Modifier.weight(1.45f),
          )
          OutlinedTextField(
            value = dueTimeText,
            onValueChange = { dueTimeText = it },
            label = { Text("时刻(选填)") },
            placeholder = { Text("23:59") },
            isError = !isValidTime,
            supportingText = if (!isValidTime) {
              { Text("如 22:00") }
            } else null,
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedButton(
          onClick = { showCalendarPicker = true },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(6.dp))
          Text("日历点选截止日期")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(0L to "今天", 1L to "明天", 3L to "3天后", 7L to "1周后", 14L to "2周后").forEach { (days, label) ->
            AssistChip(
              onClick = { dueDateText = today.plusDays(days).toString() },
              label = { Text(label) },
            )
          }
          listOf("09:00", "18:00", "22:00", "23:59").forEach { quickTime ->
            AssistChip(
              onClick = { dueTimeText = quickTime },
              label = { Text(quickTime) },
            )
          }
        }
        OutlinedTextField(
          value = locationText,
          onValueChange = { locationText = it },
          label = { Text(if (category == DdlCategory.EXAM) "考场 / 座位号（选填）" else "提交平台（选填，如学习通/雨课堂）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("备注要求（选填）") },
          placeholder = { Text("命名格式、携带证件或注意事项") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = title.isNotBlank() && isValidDate && isValidTime,
        onClick = {
          onConfirm(
            DdlItem(
              id = initial?.id ?: UUID.randomUUID().toString(),
              title = title.trim(),
              courseName = courseName.trim(),
              category = category,
              dueDateIso = dueDateText.trim(),
              dueTimeIso = dueTimeText.trim(),
              location = locationText.trim(),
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

  if (showCalendarPicker) {
    val initialMillis = (parsedDate ?: today)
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
              dueDateText = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
            }
            showCalendarPicker = false
          },
        ) {
          Text("选定日期")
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
