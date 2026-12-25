package edu.zzu.campushelper.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import edu.zzu.campushelper.BuildConfig
import edu.zzu.campushelper.R
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.data.CampusIcsExporter
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.AppleSprings
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.defaultLiquidGlassStyle
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AppSettingsSheet(
  visible: Boolean,
  state: CampusDataState,
  onClose: () -> Unit,
  onOpenTheme: () -> Unit,
  onOpenAssistantSettings: () -> Unit,
  onToggleDdlReminder: (Boolean) -> Unit,
  onToggleClassReminder: (Boolean) -> Unit,
  onExportBackupJson: () -> String,
  onRestoreBackupJson: (String) -> Result<CampusDataState>,
  onShowMessage: (String) -> Unit,
  onSeedDemoData: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val isDark = LocalIsDarkTheme.current
  val haptics = rememberAppleHaptics()
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val prefs = remember { context.getSharedPreferences("app_settings", 0) }
  var startTab by remember { mutableIntStateOf(prefs.getInt("start", 0).coerceIn(0, 4)) }
  var showAbout by remember { mutableStateOf(false) }
  var showSponsorDialog by remember { mutableStateOf(false) }
  var selectedSponsor by remember { mutableStateOf(SponsorChannel.WECHAT) }
  var saveFeedback by remember { mutableStateOf<String?>(null) }
  var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
  var pendingNotificationTarget by remember { mutableStateOf<String?>(null) }
  var devModeEnabled by remember { mutableStateOf(prefs.getBoolean("dev_mode", false)) }
  var versionTapCount by remember { mutableIntStateOf(0) }
  var diagBytes by remember { mutableIntStateOf(AppLog.logBytes(context).toInt()) }

  LaunchedEffect(visible, devModeEnabled) {
    if (visible && devModeEnabled) {
      diagBytes = withContext(Dispatchers.IO) { AppLog.logBytes(context).toInt() }
    }
  }

  val version = remember {
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: BuildConfig.VERSION_NAME }
      .getOrDefault(BuildConfig.VERSION_NAME)
  }
  val versionCode = remember {
    runCatching {
      val info = context.packageManager.getPackageInfo(context.packageName, 0)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(BuildConfig.VERSION_CODE.toLong())
  }

  val exportDiagLogLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/plain"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val ok = withContext(Dispatchers.IO) {
          runCatching {
            val report = AppLog.exportDiagnosticReport(context, version, versionCode)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(report) } != null
          }.getOrDefault(false)
        }
        if (ok) {
          haptics.confirm()
          onShowMessage("已导出脱敏诊断日志")
        } else {
          haptics.reject()
          onShowMessage("诊断日志导出失败")
        }
      }
    }
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    val target = pendingNotificationTarget
    pendingNotificationTarget = null
    if (granted) {
      haptics.confirm()
      when (target) {
        "ddl" -> onToggleDdlReminder(true)
        "class" -> onToggleClassReminder(true)
      }
      onShowMessage("已开启本地系统通知提醒")
    } else {
      haptics.reject()
      onShowMessage("未授予通知权限，可在手机系统设置中开启")
    }
  }

  fun requestNotificationToggle(kind: String, enable: Boolean, applyToggle: (Boolean) -> Unit) {
    if (!enable) {
      haptics.tick()
      applyToggle(false)
      return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      pendingNotificationTarget = kind
      notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      haptics.confirm()
      applyToggle(true)
    }
  }

  val exportJsonLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val ok = withContext(Dispatchers.IO) {
          runCatching {
            val content = onExportBackupJson()
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) } != null
          }.getOrDefault(false)
        }
        if (ok) {
          haptics.confirm()
          onShowMessage("已导出全量 JSON 备份文件")
        } else {
          haptics.reject()
          onShowMessage("导出备份失败，请重试")
        }
      }
    }
  }

  val importJsonLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val text = withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          }.getOrNull()
        }
        if (text.isNullOrBlank()) {
          haptics.reject()
          onShowMessage("读取备份文件失败，请确认为郑大助手 JSON 备份")
        } else {
          pendingRestoreJson = text
        }
      }
    }
  }

  val exportIcsLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/calendar"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val ok = withContext(Dispatchers.IO) {
          runCatching {
            val ics = CampusIcsExporter.exportScheduleAndDdlsToIcs(state)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(ics) } != null
          }.getOrDefault(false)
        }
        if (ok) {
          haptics.confirm()
          onShowMessage("已导出 .ics 日历文件，可用系统日历打开导入")
        } else {
          haptics.reject()
          onShowMessage("导出 .ics 日历文件失败")
        }
      }
    }
  }

  BackHandler(enabled = visible) {
    haptics.tap()
    onClose()
  }

  var rawDragOffsetPx by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(visible) {
    if (!visible) rawDragOffsetPx = 0f
  }
  val animatedDragOffsetPx by animateFloatAsState(
    targetValue = rawDragOffsetPx,
    animationSpec = AppleSprings.Sheet,
    label = "appSettingsDragOffset",
  )
  val dismissThresholdPx = with(density) { 104.dp.toPx() }
  val groupedCardColor = if (isDark) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(animationSpec = tween(220)),
      exit = fadeOut(animationSpec = tween(170)),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = if (isDark) 0.52f else 0.28f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              haptics.tap()
              onClose()
            },
          ),
      )
    }

    AnimatedVisibility(
      visible = visible,
      modifier = Modifier.align(Alignment.BottomCenter),
      enter = slideInVertically(
        animationSpec = AppleSprings.SheetIntOffset,
        initialOffsetY = { it },
      ) + fadeIn(animationSpec = tween(190)),
      exit = slideOutVertically(
        animationSpec = AppleSprings.SheetIntOffset,
        targetOffsetY = { it },
      ) + fadeOut(animationSpec = tween(160)),
    ) {
      LiquidGlassSurface(
        shape = RoundedCornerShape(28.dp),
        style = defaultLiquidGlassStyle(elevated = true),
        elevation = 24.dp,
        blurRadius = 24.dp,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.86f)
          .navigationBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .offset { IntOffset(0, animatedDragOffsetPx.roundToInt().coerceAtLeast(0)) }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Draggable Grabber + Header
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                  rawDragOffsetPx = (rawDragOffsetPx + delta).coerceAtLeast(0f)
                },
                onDragStopped = { velocity ->
                  if (rawDragOffsetPx > dismissThresholdPx || velocity > 1400f) {
                    haptics.tap()
                    rawDragOffsetPx = 0f
                    onClose()
                  } else {
                    rawDragOffsetPx = 0f
                  }
                },
              ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              Box(
                modifier = Modifier
                  .width(38.dp)
                  .height(4.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("偏好与工具中心", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                  text = "外观配色、AI 助手、本地提醒与数据防丢备份",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(groupedCardColor)
                  .bounceClick(
                    pressedScale = 0.92f,
                    haptic = AppleHapticType.TAP,
                    onClick = onClose,
                  ),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭设置", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
              }
            }
          }

          // Group 1: Appearance & AI Assistant
          Surface(shape = RoundedCornerShape(20.dp), color = groupedCardColor, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
              AppleSettingRow(
                icon = Icons.Rounded.Palette,
                title = "个性主题外观",
                subtitle = "${state.themeMode.label} · " + if (state.useDynamicColor) "跟随壁纸动态取色" else state.themePalette.label,
                trailingText = "切换",
                onClick = onOpenTheme,
              )
              AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
              AppleSettingRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "AI 校园助手",
                subtitle = "DeepSeek / 自定义兼容接口、加密记录与本机工具权限",
                trailingText = "配置",
                onClick = onOpenAssistantSettings,
              )
            }
          }

          // Group 2: Default Startup Tab
          Surface(shape = RoundedCornerShape(20.dp), color = groupedCardColor, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("启动时默认打开页", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("课表", "DDL", "助手", "绩点", "干饭").forEachIndexed { idx, name ->
                  FilterChip(
                    selected = startTab == idx,
                    onClick = {
                      haptics.tick()
                      startTab = idx
                      prefs.edit().putInt("start", idx).apply()
                    },
                    label = { Text(name) },
                  )
                }
              }
            }
          }

          // Group 3: Pure Local System Notifications
          Surface(shape = RoundedCornerShape(20.dp), color = groupedCardColor, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                Text("纯本地通知提醒（零后台联网）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              }
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("DDL 临期早报提醒", style = MaterialTheme.typography.bodyMedium)
                  Text("每日 08:30 推送 3 天内紧急作业与考试提醒", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                  checked = state.ddlReminderEnabled,
                  onCheckedChange = { requestNotificationToggle("ddl", it, onToggleDdlReminder) },
                )
              }
              AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("课前 20 分钟上课提醒", style = MaterialTheme.typography.bodyMedium)
                  Text("上课前推送课程名称与教学楼教室号", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                  checked = state.classReminderEnabled,
                  onCheckedChange = { requestNotificationToggle("class", it, onToggleClassReminder) },
                )
              }
            }
          }

          // Group 4: Local Data Backup, Restore & .ics Calendar Export
          Surface(shape = RoundedCornerShape(20.dp), color = groupedCardColor, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
              AppleSettingRow(
                icon = Icons.Rounded.SaveAlt,
                title = "导出全量 JSON 备份",
                subtitle = "保存课表(${state.courses.size})、考试(${state.exams.size})、DDL(${state.ddls.size})、成绩(${state.gpaCourses.size})与食堂",
                trailingText = "导出",
                onClick = {
                  exportJsonLauncher.launch("ZzuCampus_Backup_${LocalDate.now()}.json")
                },
              )
              AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
              AppleSettingRow(
                icon = Icons.Rounded.Restore,
                title = "从 JSON 备份恢复数据",
                subtitle = "换机或重装后一键无损还原本地记录",
                trailingText = "导入",
                onClick = {
                  importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                },
              )
              AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
              AppleSettingRow(
                icon = Icons.Rounded.CalendarMonth,
                title = "导出课表·考试·DDL 到系统日历 (.ics)",
                subtitle = "生成标准 iCalendar 文件，支持手机原生负一屏提醒",
                trailingText = "生成",
                onClick = {
                  exportIcsLauncher.launch("ZzuCampus_Calendar_${LocalDate.now()}.ics")
                },
              )
            }
          }

          // Group 5: Sponsor & About
          Surface(shape = RoundedCornerShape(20.dp), color = groupedCardColor, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
              AppleSettingRow(
                icon = Icons.Rounded.Favorite,
                title = "请作者喝杯咖啡",
                subtitle = "自愿赞赏支持开源维护 · 微信与支付宝收款码",
                trailingText = "查看",
                onClick = {
                  saveFeedback = null
                  showSponsorDialog = true
                },
              )
              AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
              AppleSettingRow(
                icon = Icons.Rounded.Info,
                title = "关于郑大助手",
                subtitle = "v$version · 隐私声明、开源协议与 GitHub 仓库",
                trailingText = "详情",
                onClick = { showAbout = true },
              )
              AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
              AppleSettingRow(
                icon = Icons.Rounded.BugReport,
                title = "版本信息",
                subtitle = if (devModeEnabled) "开发者诊断模式已开启（点击关闭）" else "v$version ($versionCode) · 连点 7 次开启诊断工具",
                trailingText = if (devModeEnabled) "已开启" else "v$version",
                onClick = {
                  if (devModeEnabled) {
                    devModeEnabled = false
                    versionTapCount = 0
                    prefs.edit().putBoolean("dev_mode", false).apply()
                    haptics.tick()
                    onShowMessage("已关闭开发者诊断模式")
                  } else {
                    versionTapCount += 1
                    val left = 7 - versionTapCount
                    if (left <= 0) {
                      devModeEnabled = true
                      versionTapCount = 0
                      diagBytes = AppLog.logBytes(context).toInt()
                      prefs.edit().putBoolean("dev_mode", true).apply()
                      haptics.confirm()
                      onShowMessage("已开启开发者诊断模式")
                    } else if (left <= 3) {
                      haptics.tick()
                      onShowMessage("再点 $left 次开启开发者诊断模式")
                    }
                  }
                },
              )
            }
          }

          if (devModeEnabled) {
            Spacer(Modifier.height(10.dp))
            Text(
              "开发者诊断工具（纯本地脱敏）",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
            )
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = groupedCardColor,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                val kbText = String.format(java.util.Locale.US, "%.1f KB", diagBytes / 1024.0)
                AppleSettingRow(
                  icon = Icons.Rounded.Download,
                  title = "导出脱敏诊断日志",
                  subtitle = "当前本地日志 $kbText · 自动抹除密钥/Cookie/学号/手机号",
                  trailingText = ".log",
                  onClick = {
                    val date = LocalDate.now()
                    exportDiagLogLauncher.launch("zzu-campus-diag-$date.txt")
                  },
                )
                AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
                AppleSettingRow(
                  icon = Icons.Rounded.Share,
                  title = "通过系统分享诊断日志",
                  subtitle = "仅在主动点击时分享，绝不自动上传",
                  trailingText = "分享",
                  onClick = {
                    val report = AppLog.exportDiagnosticReport(context, version, versionCode)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "郑大助手诊断日志 v$version")
                      putExtra(Intent.EXTRA_TEXT, report)
                    }
                    runCatching {
                      context.startActivity(Intent.createChooser(sendIntent, "分享脱敏诊断日志"))
                    }.onFailure {
                      onShowMessage("无法打开系统分享面板")
                    }
                  },
                )
                AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
                AppleSettingRow(
                  icon = Icons.Rounded.DeleteOutline,
                  title = "清空本地诊断日志",
                  subtitle = "立即删除私有目录中的滚动日志文件",
                  trailingText = "清空",
                  onClick = {
                    AppLog.clearLogs(context)
                    diagBytes = 0
                    haptics.tick()
                    onShowMessage("已清空本地诊断日志")
                  },
                )
                if (BuildConfig.DEBUG && onSeedDemoData != null) {
                  AppleHairlineDivider(startIndent = 52.dp, endIndent = 14.dp)
                  AppleSettingRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "灌入 Debug 演示数据",
                    subtitle = "仅 Debug 包可见 · 写入虚构课表/考试/DDL/成绩用于截图",
                    trailingText = "灌入",
                    onClick = {
                      haptics.confirm()
                      onSeedDemoData()
                      onClose()
                    },
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(4.dp))
        }
      }
    }
  }

  // Backup Restore Confirmation Dialog
  pendingRestoreJson?.let { rawJson ->
    AlertDialog(
      onDismissRequest = { pendingRestoreJson = null },
      title = { Text("确认从备份文件恢复？", fontWeight = FontWeight.Bold) },
      text = {
        Text("恢复后将以备份文件中的课表、考试、DDL、GPA 成绩与食堂档口覆盖当前本机数据（本机 AI 密钥不受影响）。")
      },
      confirmButton = {
        Button(
          onClick = {
            val res = onRestoreBackupJson(rawJson)
            pendingRestoreJson = null
            res.onSuccess { restored ->
              haptics.confirm()
              onClose()
              onShowMessage("恢复成功：${restored.courses.size}门课 · ${restored.exams.size}场考试 · ${restored.ddls.size}项DDL · ${restored.gpaCourses.size}门成绩")
            }.onFailure { err ->
              haptics.reject()
              onShowMessage("恢复失败：${err.message ?: "无效的备份文件"}")
            }
          },
        ) {
          Text("确认覆盖恢复")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingRestoreJson = null }) { Text("取消") }
      },
    )
  }

  if (showAbout) {
    AlertDialog(
      onDismissRequest = { showAbout = false },
      title = { Text("关于郑大助手 v$version", fontWeight = FontWeight.Bold) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("郑大助手（ZzuCampus）是面向郑州大学主/南/北/东四校区学生的非官方个人开源项目，课表、成绩与作息请以学校教务处官方通知为准。")
          Text("100% 本地存储：课表、考试、成绩、DDL 与食堂记录均保存在手机本地沙盒中，无任何自有服务器。可选启用 AI 助手时，仅将你主动发送的文本或附件直连至你个人配置的模型服务商账户。")
          Text("本项目免费开源且无广告，赞赏完全自愿（不会为任何第三方 AI API 账户充值）。")
        }
      },
      confirmButton = {
        TextButton(onClick = { showAbout = false }) { Text("关闭") }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              showAbout = false
              saveFeedback = null
              showSponsorDialog = true
            },
          ) {
            Text("请喝咖啡")
          }
          TextButton(
            onClick = {
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/anchend/zzu-campus-helper")))
              }.onFailure {
                onShowMessage("未找到可用系统浏览器")
              }
            },
          ) {
            Text("GitHub ↗")
          }
        }
      },
    )
  }

  if (showSponsorDialog) {
    fun triggerSave(channel: SponsorChannel) {
      scope.launch {
        val result = try {
          withContext(Dispatchers.IO) {
            saveSponsorDrawableToGallery(context, channel.drawableRes, channel.fileName)
          }
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          "保存失败，请直接截屏保存"
        }
        if (selectedSponsor == channel) saveFeedback = result
      }
    }

    Dialog(
      onDismissRequest = { showSponsorDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.86f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { showSponsorDialog = false }
          .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {},
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth(0.86f)) {
            SponsorChannel.entries.forEachIndexed { idx, channel ->
              SegmentedButton(
                selected = selectedSponsor == channel,
                onClick = {
                  selectedSponsor = channel
                  saveFeedback = null
                },
                shape = SegmentedButtonDefaults.itemShape(idx, SponsorChannel.entries.size),
              ) {
                Text(channel.label)
              }
            }
          }

          Image(
            painter = painterResource(id = selectedSponsor.drawableRes),
            contentDescription = "${selectedSponsor.label}收款码",
            modifier = Modifier
              .fillMaxWidth(0.82f)
              .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.52f)
              .clip(RoundedCornerShape(20.dp))
              .combinedClickable(
                onClick = {},
                onLongClick = { triggerSave(selectedSponsor) },
              ),
            contentScale = ContentScale.Fit,
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilledTonalButton(onClick = { triggerSave(selectedSponsor) }) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("保存到相册")
            }
            TextButton(onClick = { showSponsorDialog = false }) {
              Text("关闭", color = Color.White)
            }
          }

          Text(
            text = saveFeedback ?: "长按图片或点击上方按钮保存到相册，亦可用另一台设备扫码",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "点击空白处关闭",
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    }
  }
}

@Composable
private fun AppleSettingRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  trailingText: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .bounceClick(
        pressedScale = 0.985f,
        haptic = AppleHapticType.TAP,
        onClick = onClick,
      )
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(30.dp)
        .clip(RoundedCornerShape(9.dp))
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
    Spacer(Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.width(6.dp))
    Text(
      text = trailingText,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary,
    )
    Icon(
      Icons.Rounded.ChevronRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
  }
}

private fun saveSponsorDrawableToGallery(
  context: Context,
  @DrawableRes drawableRes: Int,
  fileName: String,
): String {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
    return "当前系统版本请直接截屏保存收款码"
  }
  val bitmap = BitmapFactory.decodeResource(context.resources, drawableRes)
    ?: return "读取收款码图片失败"
  return try {
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZzuCampus")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
      ?: return "未能写入系统相册，请直接截屏保存"
    val ok = runCatching {
      resolver.openOutputStream(uri)?.use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
          error("Bitmap compress failed")
        }
      } ?: error("OutputStream unavailable")
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      check(resolver.update(uri, values, null, null) > 0)
      true
    }.getOrElse {
      runCatching { resolver.delete(uri, null, null) }
      false
    }
    if (ok) "已保存到系统相册（Pictures/ZzuCampus）" else "保存失败，请直接截屏保存"
  } finally {
    bitmap.recycle()
  }
}

private enum class SponsorChannel(
  val label: String,
  @param:DrawableRes val drawableRes: Int,
  val fileName: String,
) {
  WECHAT("微信赞赏", R.drawable.sponsor_wechat, "ZzuCampus_WeChat_Sponsor.png"),
  ALIPAY("支付宝赞赏", R.drawable.sponsor_alipay, "ZzuCampus_Alipay_Sponsor.png"),
}
