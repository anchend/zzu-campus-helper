package edu.zzu.campushelper.ui.importer

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import edu.zzu.campushelper.data.PortalImportMode
import edu.zzu.campushelper.data.ZzuPortalImporter
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.ZzuScheduleMeta

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PortalImportOverlay(
  mode: PortalImportMode,
  hasSamplePriorBaseline: Boolean = false,
  onDismiss: () -> Unit,
  onImportCourses: (courses: List<CourseItem>, replaceExisting: Boolean) -> Unit = { _, _ -> },
  onSemesterStartDetected: (String) -> Unit = {},
  onImportGrades: (grades: List<GpaCourse>, replaceExisting: Boolean, clearPriorBaseline: Boolean) -> Unit = { _, _, _ -> },
  onImportExams: (exams: List<ExamItem>, replaceExisting: Boolean) -> Unit = { _, _ -> },
) {
  BackHandler {
    onDismiss()
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var urlInput by remember { mutableStateOf(ZzuPortalImporter.URL_ZZU_SECONDARY_PORTAL) }
  var pageProgress by remember { mutableIntStateOf(0) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var desktopMode by remember { mutableStateOf(false) }
  val trustedSslHosts = remember { mutableStateListOf<String>() }
  val pendingSslQueue = remember { mutableStateListOf<Pair<String, SslErrorHandler>>() }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  val consoleLogs = remember { mutableStateListOf<String>() }

  var pasteText by remember { mutableStateOf("") }
  var previewCourses by remember { mutableStateOf<List<CourseItem>?>(null) }
  var previewCourseSource by remember { mutableStateOf("") }
  var detectedSemesterStart by remember { mutableStateOf("") }
  val checkedCourseIds = remember { mutableStateMapOf<String, Boolean>() }
  var previewGrades by remember { mutableStateOf<List<GpaCourse>?>(null) }
  var previewExams by remember { mutableStateOf<List<ExamItem>?>(null) }
  var clearSamplePriorOnOverwrite by remember(hasSamplePriorBaseline) { mutableStateOf(hasSamplePriorBaseline) }

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current

  DisposableEffect(Unit) {
    onDispose {
      webViewRef?.stopLoading()
      webViewRef?.destroy()
      webViewRef = null
    }
  }

  fun navigateToUrl(raw: String) {
    focusManager.clearFocus()
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return
    val target = when {
      trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
      trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
      Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:(?!\d+(?:/|$))""").containsMatchIn(trimmed) -> {
        statusMessage = "安全拦截：仅支持访问 http:// 或 https:// 网页地址"
        return
      }
      else -> "https://$trimmed"
    }
    urlInput = target
    statusMessage = null
    webViewRef?.loadUrl(target)
  }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val text = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
      }.getOrNull()
      if (text.isNullOrBlank()) {
        statusMessage = "未能读取文件内容，请确认为 UTF-8 编码的 HTML/CSV/TXT 文件"
      } else {
        when (mode) {
          PortalImportMode.COURSES -> {
            val parsed = ZzuPortalImporter.parseCoursesFromTextOrHtml(text)
            if (parsed.isEmpty()) {
              statusMessage = "未在文件中识别出课程，请检查文件是否为教务课表网页或文本"
            } else {
              previewCourseSource = "本地文件解析"
              detectedSemesterStart = ""
              checkedCourseIds.clear()
              parsed.forEach { checkedCourseIds[it.id] = true }
              previewCourses = parsed
            }
          }
          PortalImportMode.GRADES -> {
            val parsed = ZzuPortalImporter.parseGradesFromTextOrHtml(text)
            if (parsed.isEmpty()) {
              statusMessage = "未在文件中识别出成绩，请检查文件是否包含课程名称、学分与成绩"
            } else {
              previewGrades = parsed
            }
          }
          PortalImportMode.EXAMS -> {
            val parsed = ZzuPortalImporter.parseExamsFromTextOrHtml(text)
            if (parsed.isEmpty()) {
              statusMessage = "未在文件中识别出考试安排，请确认包含科目名、日期（YYYY-MM-DD）与时间段（HH:mm-HH:mm）"
            } else {
              previewExams = parsed
            }
          }
        }
      }
    }
  }

  val titleText = when (mode) {
    PortalImportMode.COURSES -> "导入郑大教务 / 豫见郑大课表"
    PortalImportMode.GRADES -> "导入郑大教务 / 豫见郑大成绩"
    PortalImportMode.EXAMS -> "导入郑大教务 / 文本考试安排"
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      topBar = {
        TopAppBar(
          title = { Text(titleText, fontWeight = FontWeight.Bold) },
          navigationIcon = {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "关闭导入页")
            }
          },
          actions = {
            if (selectedTab == 0) {
              IconButton(
                onClick = {
                  CookieManager.getInstance().removeAllCookies(null)
                  CookieManager.getInstance().flush()
                  webViewRef?.clearCache(true)
                  webViewRef?.clearHistory()
                  webViewRef?.loadUrl(ZzuPortalImporter.URL_ZZU_SECONDARY_PORTAL)
                  statusMessage = "已清除内置浏览器的教务登录态（Cookie）与页面缓存"
                },
              ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "清除内置浏览器教务登录态")
              }
              IconButton(
                onClick = {
                  val target = urlInput.trim()
                  if (!target.startsWith("http://", ignoreCase = true) && !target.startsWith("https://", ignoreCase = true)) {
                    statusMessage = "仅支持在浏览器打开 http:// 或 https:// 网址"
                  } else {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                    }.onFailure {
                      statusMessage = "无法打开系统浏览器，请检查网址格式"
                    }
                  }
                },
              ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "用系统浏览器打开")
              }
            }
          },
        )
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("内置教务登录抓取") },
            icon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("文本粘贴 / 文件导入") },
            icon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp)) },
          )
        }

        statusMessage?.let { msg ->
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { statusMessage = null }) { Text("知道了") }
            }
          }
        }

        if (selectedTab == 0) {
          Column(modifier = Modifier.fillMaxSize()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                  onClick = { navigateToUrl(ZzuPortalImporter.URL_ZZU_SECONDARY_PORTAL) },
                  label = { Text("教务门户 (secondary-portal)") },
                )
                AssistChip(
                  onClick = { navigateToUrl(ZzuPortalImporter.URL_ZZU_STUDENT) },
                  label = { Text("学生端直达 (jwxt)") },
                )
                AssistChip(
                  onClick = { navigateToUrl(ZzuPortalImporter.URL_ZZU_EHALL) },
                  label = { Text("办事大厅 / 豫见郑大") },
                )
                AssistChip(
                  onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.let { wv ->
                      applyUserAgent(wv, desktopMode)
                      wv.reload()
                    }
                  },
                  label = { Text(if (desktopMode) "桌面版UA" else "手机版UA") },
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                IconButton(
                  onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() },
                ) {
                  Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "后退")
                }
                OutlinedTextField(
                  value = urlInput,
                  onValueChange = { urlInput = it },
                  singleLine = true,
                  placeholder = { Text("输入教务网址后按回车访问") },
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                  keyboardActions = KeyboardActions(onGo = { navigateToUrl(urlInput) }),
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = { navigateToUrl(urlInput) },
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "访问或刷新")
                }
              }
            }

            if (pageProgress in 1..99) {
              LinearProgressIndicator(
                progress = { pageProgress / 100f },
                modifier = Modifier.fillMaxWidth(),
              )
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            ) {
              PortalWebView(
                initialUrl = urlInput.ifBlank { ZzuPortalImporter.URL_ZZU_SECONDARY_PORTAL },
                desktopMode = desktopMode,
                onWebViewReady = { webViewRef = it },
                onUrlChanged = { urlInput = it },
                onProgressChanged = { pageProgress = it },
                onLoadError = { err -> statusMessage = err },
                onSslErrorPrompt = { host, handler ->
                  if (host in trustedSslHosts) {
                    handler.proceed()
                  } else {
                    pendingSslQueue.add(host to handler)
                  }
                },
                onConsoleError = { log ->
                  if (consoleLogs.size >= 8) consoleLogs.removeAt(0)
                  consoleLogs.add(log)
                },
                modifier = Modifier.fillMaxSize(),
              )
            }

            Surface(
              modifier = Modifier.fillMaxWidth(),
              tonalElevation = 4.dp,
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = {
                    val wv = webViewRef ?: return@OutlinedButton
                    val diagJs = """
                      (function() {
                        var bodyLen = document.body ? (document.body.innerText || '').trim().length : 0;
                        var tables = document.querySelectorAll('table').length;
                        var frames = document.querySelectorAll('iframe').length;
                        var payloads = (window.top && window.top.__ZZU_CAPTURED_COURSE_PAYLOADS__) ? window.top.__ZZU_CAPTURED_COURSE_PAYLOADS__ : [];
                        var urls = payloads.slice(-3).map(function(p){ return String(p.url || '').split('?')[0].split('/').slice(-2).join('/'); }).join(', ');
                        return '标题:' + (document.title || '无') + ' | 已拦截JSON:' + payloads.length + (urls ? ' (' + urls + ')' : '') + ' | 表格:' + tables + ' | iframe:' + frames + ' | 字数:' + bodyLen;
                      })();
                    """.trimIndent()
                    wv.evaluateJavascript(diagJs) { info ->
                      val clean = info?.trim('"').orEmpty()
                      val errTail = if (consoleLogs.isNotEmpty()) "\nJS日志：${consoleLogs.last()}" else ""
                      statusMessage = "页面诊断：$clean$errTail"
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("诊断")
                }
                Button(
                  onClick = {
                    val wv = webViewRef ?: return@Button
                    val js = when (mode) {
                      PortalImportMode.COURSES -> ZzuPortalImporter.COURSE_EXTRACT_JS
                      PortalImportMode.GRADES -> ZzuPortalImporter.GRADE_EXTRACT_JS
                      PortalImportMode.EXAMS -> ZzuPortalImporter.EXAM_EXTRACT_JS
                    }
                    wv.evaluateJavascript(js) { raw ->
                      when (mode) {
                        PortalImportMode.COURSES -> {
                          val res = ZzuPortalImporter.parseExtractedCoursesResult(raw.orEmpty())
                          if (res.courses.isEmpty()) {
                            statusMessage = "未检测到课表：请先登录并点开「我的课表」等课表渲染完成后再点提取（提示：刷新一次课表页可触发官方 JSON 精准抓取）。"
                          } else {
                            previewCourseSource = res.sourceLabel
                            detectedSemesterStart = res.semesterStartDateIso
                            checkedCourseIds.clear()
                            res.courses.forEach { checkedCourseIds[it.id] = true }
                            previewCourses = res.courses
                          }
                        }
                        PortalImportMode.GRADES -> {
                          val parsed = ZzuPortalImporter.parseExtractedGradesJson(raw.orEmpty())
                          if (parsed.isEmpty()) {
                            statusMessage = "未检测到成绩表：请先登录并点开「我的成绩」后再提取；或点左侧「诊断」查看页面状态，也可改用「文本粘贴/文件导入」。"
                          } else {
                            previewGrades = parsed
                          }
                        }
                        PortalImportMode.EXAMS -> {
                          val parsed = ZzuPortalImporter.parseExtractedExamsJson(raw.orEmpty())
                          if (parsed.isEmpty()) {
                            statusMessage = "未检测到考试表：请先登录教务并打开「我的考试 / 考试安排」后再提取，也可切到「文本粘贴/文件导入」直接粘贴考试通知。"
                          } else {
                            previewExams = parsed
                          }
                        }
                      }
                    }
                  },
                  modifier = Modifier.weight(1f),
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Icon(Icons.Rounded.Download, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = when (mode) {
                      PortalImportMode.COURSES -> "提取当前页课表"
                      PortalImportMode.GRADES -> "提取当前页成绩"
                      PortalImportMode.EXAMS -> "提取当前页考试"
                    },
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("适用于「豫见郑大」复制文本或电脑教务导出的文件", fontWeight = FontWeight.SemiBold)
                Text(
                  text = when (mode) {
                    PortalImportMode.COURSES ->
                      "每行一门课，支持网页复制或简写，例如：\n数据结构与算法  周一  1-2节  南核心教学楼2-204  王老师  4.0"
                    PortalImportMode.GRADES ->
                      "可直接复制「豫见郑大」或教务成绩单表格粘贴到下方，例如：\n数据结构与算法  4.0  89\n大学物理  3.5  良好"
                    PortalImportMode.EXAMS ->
                      "每行一场考试，支持直接复制教务考试表或群通知，例如：\n计算机网络  2027-01-06  14:30-16:30  南核心教学楼3-201  18号\n操作系统原理  2027/01/08  08:30~10:30  中核1-302  座位07"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            OutlinedButton(
              onClick = { filePickerLauncher.launch(arrayOf("text/*", "application/xhtml+xml", "*/*")) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.FolderOpen, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("从手机选择教务 HTML / CSV / TXT 文件")
            }

            OutlinedTextField(
              value = pasteText,
              onValueChange = { pasteText = it },
              label = {
                Text(
                  when (mode) {
                    PortalImportMode.COURSES -> "粘贴课表文本或 HTML"
                    PortalImportMode.GRADES -> "粘贴成绩单表格文本或 HTML"
                    PortalImportMode.EXAMS -> "粘贴考试安排表格、通知文本或 HTML"
                  },
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            )

            Button(
              enabled = pasteText.isNotBlank(),
              onClick = {
                when (mode) {
                  PortalImportMode.COURSES -> {
                    val parsed = ZzuPortalImporter.parseCoursesFromTextOrHtml(pasteText)
                    if (parsed.isEmpty()) {
                      statusMessage = "未解析出课程，请确认每行至少包含课程名与星期（如 周一 1-2节），或粘贴教务官方 JSON。"
                    } else {
                      previewCourseSource = "粘贴文本/JSON解析"
                      detectedSemesterStart = ""
                      checkedCourseIds.clear()
                      parsed.forEach { checkedCourseIds[it.id] = true }
                      previewCourses = parsed
                    }
                  }
                  PortalImportMode.GRADES -> {
                    val parsed = ZzuPortalImporter.parseGradesFromTextOrHtml(pasteText)
                    if (parsed.isEmpty()) {
                      statusMessage = "未解析出成绩，请确认每行包含课程名与分数/等级（如 88 或 良好）。"
                    } else {
                      previewGrades = parsed
                    }
                  }
                  PortalImportMode.EXAMS -> {
                    val parsed = ZzuPortalImporter.parseExamsFromTextOrHtml(pasteText)
                    if (parsed.isEmpty()) {
                      statusMessage = "未解析出考试安排，请确认每行包含科目名、日期（如 2027-01-06）与时间段（如 14:30-16:30）。"
                    } else {
                      previewExams = parsed
                    }
                  }
                }
              },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text("解析并预览导入结果", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  previewCourses?.let { list ->
    val selectedList = list.filter { checkedCourseIds[it.id] == true }
    AlertDialog(
      onDismissRequest = { previewCourses = null },
      title = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("已识别 ${list.size} 门课程（已选 ${selectedList.size} 门）", fontWeight = FontWeight.Bold)
          if (previewCourseSource.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = "来源：$previewCourseSource",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      },
      text = {
        LazyColumn(
          modifier = Modifier.height(300.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(list, key = { it.id }) { c ->
            val checked = checkedCourseIds[c.id] == true
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier
                .fillMaxWidth()
                .clickable { checkedCourseIds[c.id] = !checked },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { checkedCourseIds[c.id] = it },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(c.name, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = "${ZzuScheduleMeta.dayLabels.getOrElse(c.dayOfWeek - 1) { "周${c.dayOfWeek}" }} 第${c.startPeriod}-${c.endPeriod}节 · ${c.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  val weekDesc = c.weeksLabel.ifBlank {
                    val parityTxt = when (c.weekParity) {
                      1 -> "(单)"
                      2 -> "(双)"
                      else -> ""
                    }
                    if (c.startWeek == c.endWeek) "第${c.startWeek}周" else "第${c.startWeek}-${c.endWeek}${parityTxt}周"
                  }
                  Text(
                    text = weekDesc + if (c.teacher.isNotBlank()) " · ${c.teacher}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = selectedList.isNotEmpty(),
          onClick = {
            if (detectedSemesterStart.isNotBlank()) {
              onSemesterStartDetected(detectedSemesterStart)
            }
            onImportCourses(selectedList, true)
            previewCourses = null
            onDismiss()
          },
        ) {
          Text("覆盖当前课表")
        }
      },
      dismissButton = {
        Row {
          TextButton(
            enabled = selectedList.isNotEmpty(),
            onClick = {
              if (detectedSemesterStart.isNotBlank()) {
                onSemesterStartDetected(detectedSemesterStart)
              }
              onImportCourses(selectedList, false)
              previewCourses = null
              onDismiss()
            },
          ) {
            Text("追加导入")
          }
          TextButton(onClick = { previewCourses = null }) { Text("取消") }
        }
      },
    )
  }

  previewExams?.let { list ->
    AlertDialog(
      onDismissRequest = { previewExams = null },
      title = { Text("已识别 ${list.size} 场考试安排", fontWeight = FontWeight.Bold) },
      text = {
        LazyColumn(
          modifier = Modifier.height(260.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(list, key = { it.id }) { exam ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(exam.courseName, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "${exam.dateIso} ${exam.timeRangeLabel()}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                val place = exam.locationWithSeat()
                if (place.isNotBlank()) {
                  Text(
                    text = place,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onImportExams(list, true)
            previewExams = null
            onDismiss()
          },
        ) {
          Text("覆盖导入")
        }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              onImportExams(list, false)
              previewExams = null
              onDismiss()
            },
          ) {
            Text("追加导入")
          }
          TextButton(onClick = { previewExams = null }) { Text("取消") }
        }
      },
    )
  }

  previewGrades?.let { list ->
    val noGpaCount = list.count { !it.countInGpa }
    val semCount = list.mapNotNull { it.semester.takeIf(String::isNotBlank) }.distinct().size
    AlertDialog(
      onDismissRequest = { previewGrades = null },
      title = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = if (semCount > 0) {
              "已识别 ${list.size} 门成绩（含 $semCount 个学期）"
            } else {
              "已识别 ${list.size} 门成绩（默认锁定）"
            },
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (noGpaCount > 0) {
              "已自动识别 $noGpaCount 门不计绩点选修课 · 点任意行可切换是否计入绩点"
            } else {
              "点击任意课程行可切换「计入绩点 / 不计绩点（如公选课）」"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (hasSamplePriorBaseline) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { clearSamplePriorOnOverwrite = !clearSamplePriorOnOverwrite },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = clearSamplePriorOnOverwrite,
                  onCheckedChange = { clearSamplePriorOnOverwrite = it },
                )
                Text(
                  text = "覆盖导入时同步清零初始示例基线（42学分 / 3.45），避免干扰真实总 GPA",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }
          LazyColumn(
            modifier = Modifier.height(260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(list, key = { it.id }) { g ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    previewGrades = list.map {
                      if (it.id == g.id) it.copy(countInGpa = !it.countInGpa) else it
                    }
                  },
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(g.name, fontWeight = FontWeight.SemiBold)
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      if (g.semester.isNotBlank()) {
                        Text(
                          text = g.semester,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      Text(
                        text = "${g.credit} 学分",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (g.countInGpa) {
                          MaterialTheme.colorScheme.secondaryContainer
                        } else {
                          MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                      ) {
                        Text(
                          text = if (g.countInGpa) "计入绩点" else "不计绩点",
                          style = MaterialTheme.typography.labelSmall,
                          color = if (g.countInGpa) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                          } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                          },
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                      }
                    }
                  }
                  Text(
                    text = "${g.score} 分",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (g.countInGpa) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onImportGrades(list, true, hasSamplePriorBaseline && clearSamplePriorOnOverwrite)
            previewGrades = null
            onDismiss()
          },
        ) {
          Text("覆盖列表")
        }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              onImportGrades(list, false, false)
              previewGrades = null
              onDismiss()
            },
          ) {
            Text("追加导入")
          }
          TextButton(onClick = { previewGrades = null }) { Text("取消") }
        }
      },
    )
  }

  pendingSslQueue.firstOrNull()?.let { (host, _) ->
    AlertDialog(
      onDismissRequest = {
        pendingSslQueue.filter { it.first == host }.forEach { it.second.cancel() }
        pendingSslQueue.removeAll { it.first == host }
      },
      title = { Text("校内网站证书提示", fontWeight = FontWeight.Bold) },
      text = {
        Text("网站 $host 的 SSL 证书已过期或签发链不完整（高校教务系统常见现象）。是否信任该郑大域名并继续加载？")
      },
      confirmButton = {
        Button(
          onClick = {
            if (host !in trustedSslHosts) trustedSslHosts.add(host)
            pendingSslQueue.filter { it.first == host }.forEach { it.second.proceed() }
            pendingSslQueue.removeAll { it.first == host }
          },
        ) {
          Text("信任并继续加载")
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingSslQueue.filter { it.first == host }.forEach { it.second.cancel() }
            pendingSslQueue.removeAll { it.first == host }
          },
        ) {
          Text("取消")
        }
      },
    )
  }
}

private const val DESKTOP_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private const val MOBILE_UA =
  "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private fun applyUserAgent(webView: WebView, desktopMode: Boolean) {
  webView.settings.userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PortalWebView(
  initialUrl: String,
  desktopMode: Boolean,
  onWebViewReady: (WebView) -> Unit,
  onUrlChanged: (String) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onLoadError: (String) -> Unit,
  onSslErrorPrompt: (String, SslErrorHandler) -> Unit,
  onConsoleError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(AndroidColor.WHITE)
        isFocusable = true
        isFocusableInTouchMode = true

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        settings.databaseEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.javaScriptCanOpenWindowsAutomatically = true
        // Keep false so target="_blank" / window.open / SSO POST forms (e.g. secondary-portal -> student/home)
        // navigate natively inside this WebView with full Cookies, Referer and POST body preserved.
        settings.setSupportMultipleWindows(false)
        applyUserAgent(this, desktopMode)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
          override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString().orEmpty()
            return !(url.startsWith("http://") || url.startsWith("https://"))
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (!url.isNullOrBlank()) onUrlChanged(url)
            view?.evaluateJavascript(ZzuPortalImporter.NETWORK_SNIFFER_JS, null)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            if (!url.isNullOrBlank()) onUrlChanged(url)
            CookieManager.getInstance().flush()
            view?.evaluateJavascript(ZzuPortalImporter.NETWORK_SNIFFER_JS, null)
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            if (request?.isForMainFrame == true) {
              val desc = error?.description?.toString().orEmpty()
              // Ignore harmless redirect cancellations (normal during CAS/SSO login redirects)
              if (desc.contains("ERR_ABORTED", ignoreCase = true)) return
              onLoadError("页面加载失败：$desc（若不在校园网请先连校园网/VPN，或点右上角用系统浏览器打开）")
            }
          }

          override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?,
          ) {
            if (handler == null) return
            val failingUrl = error?.url.orEmpty()
            val host = runCatching { Uri.parse(failingUrl).host?.lowercase().orEmpty() }.getOrDefault("")
            if (host.isNotBlank() && (host == "zzu.edu.cn" || host.endsWith(".zzu.edu.cn"))) {
              onSslErrorPrompt(host, handler)
            } else {
              handler.cancel()
              onLoadError("安全拦截：${host.ifBlank { "未知站点" }} 证书校验失败")
            }
          }
        }
        webChromeClient = object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgressChanged(newProgress)
          }

          override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
            if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
              onConsoleError(consoleMessage.message().orEmpty().take(120))
            }
            return super.onConsoleMessage(consoleMessage)
          }
        }
        loadUrl(initialUrl)
        onWebViewReady(this)
      }
    },
    onRelease = { wv ->
      wv.stopLoading()
      wv.destroy()
    },
  )
}
