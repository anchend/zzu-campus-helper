package edu.zzu.campushelper.ai

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException
import java.time.LocalDateTime

private fun Skill.icon(): ImageVector = when (this) {
  Skill.NOTICE -> Icons.Rounded.Forum
  Skill.TASK -> Icons.AutoMirrored.Rounded.PlaylistAdd
  Skill.SCHEDULE -> Icons.Rounded.CalendarMonth
  Skill.PLAN -> Icons.Rounded.AutoStories
  Skill.GPA -> Icons.Rounded.Calculate
  Skill.FOOD -> Icons.Rounded.RestaurantMenu
}

private fun messageFor(e: Exception): String = when (e) {
  is AssistantIssue -> e.message.orEmpty()
  is SocketTimeoutException -> "请求超时，请稍后再试。"
  is IOException -> "连接失败，请检查网络与 API 密钥。"
  is GeneralSecurityException -> "本机加密密钥不可用，请重新保存 API Key。"
  else -> "无法解析结果，请补充具体需求或缩短内容后重试。"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
  state: CampusDataState,
  onAdd: (DdlItem) -> Boolean,
  openAI: Boolean,
  onOpened: () -> Unit,
  onOpenAppSettings: () -> Unit = {},
) {
  val ctx = LocalContext.current
  val session = viewModel<Conversation>()
  var partial by remember { mutableStateOf("") }
  var partialReasoning by remember { mutableStateOf("") }
  val vault = remember { KeyVault(ctx) }
  val chatStore = remember { ChatHistoryStore(ctx) }
  val prefs = remember { ctx.getSharedPreferences("ai_options", 0) }
  val focus = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  val scroll = rememberScrollState()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  val colors = MaterialTheme.colorScheme

  var options by remember { mutableStateOf(prefs.all.filterValues { it == true }.keys.toSet()) }
  var persistChat by remember { mutableStateOf(prefs.getBoolean("persist_chat", true)) }
  var historyHydrated by remember { mutableStateOf(false) }
  fun option(name: String, active: Boolean) {
    prefs.edit().putBoolean(name, active).apply()
    options = if (active) options + name else options - name
  }
  fun setPersistChat(active: Boolean) {
    prefs.edit().putBoolean("persist_chat", active).apply()
    persistChat = active
    if (!active) {
      scope.launch(Dispatchers.IO) { chatStore.clear() }
    } else if (session.history.isNotEmpty()) {
      val snapshot = session.history
      scope.launch(Dispatchers.IO) { chatStore.save(snapshot) }
    }
  }

  LaunchedEffect(Unit) {
    if (persistChat && session.history.isEmpty()) {
      val loaded = withContext(Dispatchers.IO) { chatStore.load() }
      if (loaded.isNotEmpty() && session.history.isEmpty()) {
        session.history = loaded
      }
    }
    historyHydrated = true
  }

  LaunchedEffect(session.history, persistChat, historyHydrated) {
    if (!historyHydrated) return@LaunchedEffect
    val snapshot = session.history
    withContext(Dispatchers.IO) {
      if (persistChat && snapshot.isNotEmpty()) {
        chatStore.save(snapshot)
      } else {
        chatStore.clear()
      }
    }
  }

  var endpointConfig by remember {
    val savedPresetName = prefs.getString("provider_preset", AiProviderPreset.DEEPSEEK.name)
    val preset = AiProviderPreset.entries.firstOrNull { it.name == savedPresetName } ?: AiProviderPreset.DEEPSEEK
    val savedBaseUrl = prefs.getString("custom_base_url", preset.defaultBaseUrl) ?: preset.defaultBaseUrl
    val savedModel = prefs.getString("custom_model", "") ?: ""
    val savedThinkingParam = prefs.getBoolean("custom_thinking_param", preset.supportsThinkingParam)
    mutableStateOf(
      AiEndpointConfig(
        preset = preset,
        baseUrl = savedBaseUrl,
        customModel = savedModel,
        sendThinkingParam = savedThinkingParam,
      ),
    )
  }

  fun saveEndpointConfig(cfg: AiEndpointConfig) {
    prefs.edit()
      .putString("provider_preset", cfg.preset.name)
      .putString("custom_base_url", cfg.baseUrl.trim())
      .putString("custom_model", cfg.customModel.trim())
      .putBoolean("custom_thinking_param", cfg.sendThinkingParam)
      .apply()
    endpointConfig = cfg
  }

  var hasKey by remember { mutableStateOf(vault.configured()) }
  var storedKeyMatchesDeepSeek by remember { mutableStateOf(true) }
  LaunchedEffect(hasKey) {
    storedKeyMatchesDeepSeek = if (!hasKey) {
      false
    } else {
      withContext(Dispatchers.IO) {
        runCatching { validKey(vault.read()) }.getOrDefault(false)
      }
    }
  }
  var settings by remember { mutableStateOf(false) }
  var skill by remember { mutableStateOf(Skill.NOTICE) }
  var input by remember { mutableStateOf("") }
  var answer by remember { mutableStateOf<Answer?>(null) }
  var info by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var chars by remember { mutableIntStateOf(0) }
  var request by remember { mutableStateOf<Job?>(null) }
  var revision by remember { mutableIntStateOf(0) }

  val allowed = skill.permission
  val latestState by rememberUpdatedState(state)
  val enabled = hasKey && "enabled" in options && endpointConfig.isEndpointValid()
  val pro = "pro" in options
  val model = endpointConfig.displayLabel(pro = pro, hasPhoto = false)
  val canRead = allowed == null || allowed in options

  fun openSettings() {
    focus.clearFocus()
    info = ""
    answer = null
    settings = true
  }

  fun runTask(block: suspend () -> Unit) {
    info = ""
    chars = 0
    busy = true
    request = scope.launch {
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        info = messageFor(e)
      } finally {
        busy = false
      }
    }
  }

  LaunchedEffect(openAI) {
    if (openAI) {
      openSettings()
      onOpened()
    }
  }

  if (settings) {
    var key by remember { mutableStateOf("") }
    var draftPreset by remember(settings) { mutableStateOf(endpointConfig.preset) }
    var draftBaseUrl by remember(settings) { mutableStateOf(endpointConfig.baseUrl) }
    var draftModel by remember(settings) { mutableStateOf(endpointConfig.customModel) }
    var draftThinkingParam by remember(settings) { mutableStateOf(endpointConfig.sendThinkingParam) }
    val draftConfig = AiEndpointConfig(
      preset = draftPreset,
      baseUrl = draftBaseUrl,
      customModel = draftModel,
      sendThinkingParam = draftThinkingParam,
    )
    val keyOk = draftConfig.isValidKey(key)
    val canReuseStoredKey = hasKey && key.isBlank() &&
      (draftPreset != AiProviderPreset.DEEPSEEK || storedKeyMatchesDeepSeek)
    val storedKeyMismatchError = if (
      hasKey && key.isBlank() && draftPreset == AiProviderPreset.DEEPSEEK && !storedKeyMatchesDeepSeek
    ) {
      "当前本机保存的是自定义服务商密钥（非 sk- 开头），切回 DeepSeek 请粘贴新的 sk- 密钥。"
    } else {
      null
    }
    val endpointUrlError = remember(draftBaseUrl, draftPreset) {
      val effectiveUrl = draftBaseUrl.ifBlank { draftPreset.defaultBaseUrl }
      if (effectiveUrl.isBlank()) {
        "请填写以 https:// 开头的 OpenAI 兼容接口地址"
      } else {
        runCatching { resolveChatCompletionsUrl(effectiveUrl) }.exceptionOrNull()?.message
      }
    }
    val modelMissingError = if (draftPreset != AiProviderPreset.DEEPSEEK && draftConfig.resolvedModel(pro, false).isBlank()) {
      "请填写要调用的模型名称（如 gpt-4o-mini、qwen-plus、claude-3-5-sonnet）"
    } else {
      null
    }
    val finishAndClose: () -> Unit = {
      focus.clearFocus()
      if (key.isNotBlank() && keyOk && endpointUrlError == null && modelMissingError == null) {
        runTask {
          withContext(Dispatchers.IO) { vault.save(key) }
          storedKeyMatchesDeepSeek = validKey(key)
          if (hasKey) session.clear()
          hasKey = true
          key = ""
          saveEndpointConfig(draftConfig)
          option("enabled", true)
          haptics.confirm()
          settings = false
          info = ""
        }
      } else {
        if (endpointUrlError == null && modelMissingError == null && storedKeyMismatchError == null && draftConfig != endpointConfig) {
          saveEndpointConfig(draftConfig)
        }
        settings = false
        info = ""
      }
    }
    BackHandler {
      if (!busy) finishAndClose() else request?.cancel()
    }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = LocalBottomNavClearance.current + 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiquidGlassSurface(
          shape = CircleShape,
          elevation = if (isDark) 10.dp else 6.dp,
          blurRadius = 14.dp,
          modifier = Modifier
            .size(38.dp)
            .bounceClick(
              enabled = !busy,
              pressedScale = 0.90f,
              haptic = AppleHapticType.TAP,
              onClick = finishAndClose,
            ),
        ) {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回助手", modifier = Modifier.size(19.dp))
          }
        }
        Column {
          Text("AI 助手与密钥配置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text("Android Keystore 硬件加密 · 零中转服务器直连", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
      }

      Panel {
        Text("服务商与模型接口（支持自定义）", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
          text = "默认 DeepSeek，也可一键切换或自定义任意 OpenAI 兼容服务商（如 OpenAI、硅基流动、OpenRouter、阿里云百炼、中转站等）。密钥仅在本机硬件加密保存，不参与云备份。",
          style = MaterialTheme.typography.bodySmall,
          color = colors.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AiProviderPreset.entries.forEach { preset ->
            FilterChip(
              selected = draftPreset == preset,
              enabled = !busy,
              onClick = {
                haptics.tick()
                draftPreset = preset
                if (preset != AiProviderPreset.CUSTOM) {
                  draftBaseUrl = preset.defaultBaseUrl
                  draftModel = if (preset == AiProviderPreset.DEEPSEEK) "" else preset.defaultModel
                }
                draftThinkingParam = preset.supportsThinkingParam
                info = ""
              },
              label = { Text(preset.label) },
            )
          }
        }
        if (draftPreset != AiProviderPreset.DEEPSEEK) {
          OutlinedTextField(
            value = draftBaseUrl,
            onValueChange = {
              draftBaseUrl = it.trim().take(256)
              info = ""
            },
            singleLine = true,
            enabled = !busy,
            label = { Text("Base URL（OpenAI 兼容，需 HTTPS）") },
            placeholder = { Text("https://api.openai.com/v1") },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = draftModel,
            onValueChange = {
              draftModel = it.trim().take(128)
              info = ""
            },
            singleLine = true,
            enabled = !busy,
            label = { Text("模型名称 (model)") },
            placeholder = { Text(draftPreset.defaultModel.ifBlank { "如 gpt-4o-mini / qwen-plus / deepseek-chat" }) },
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          OutlinedTextField(
            value = draftModel,
            onValueChange = {
              draftModel = it.trim().take(128)
              info = ""
            },
            singleLine = true,
            enabled = !busy,
            label = { Text("自定义模型名（留空默认 Flash / V4 Pro）") },
            placeholder = { Text("留空自动选择，或填 deepseek-chat / deepseek-reasoner") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = key,
          onValueChange = {
            key = it.trim().take(256)
            info = ""
          },
          singleLine = true,
          label = { Text(if (hasKey) "已加密保存 · 输入新 API Key 可替换" else "${draftPreset.label} API Key") },
          placeholder = { Text(if (draftPreset == AiProviderPreset.DEEPSEEK) "sk-…" else "粘贴服务商 API Key") },
          visualTransformation = PasswordVisualTransformation(),
          enabled = !busy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            enabled = !busy && endpointUrlError == null && modelMissingError == null && (keyOk || canReuseStoredKey),
            onClick = {
              focus.clearFocus()
              runTask {
                if (key.isNotBlank()) {
                  withContext(Dispatchers.IO) { vault.save(key) }
                  storedKeyMatchesDeepSeek = validKey(key)
                  if (hasKey) session.clear()
                  hasKey = true
                  key = ""
                } else if (draftConfig.preset != endpointConfig.preset) {
                  session.clear()
                }
                saveEndpointConfig(draftConfig)
                option("enabled", true)
                haptics.confirm()
                info = "已保存「${draftConfig.displayLabel(pro, false)}」配置并启用 AI 助手。"
              }
            },
          ) {
            Text(if (canReuseStoredKey) "保存配置" else "保存并启用")
          }
          OutlinedButton(
            enabled = !busy && endpointUrlError == null && modelMissingError == null && (keyOk || canReuseStoredKey),
            onClick = {
              focus.clearFocus()
              runTask {
                val token = key.ifBlank { withContext(Dispatchers.IO) { vault.read() } }
                val body = DeepSeek.pingPayload(
                  model = draftConfig.resolvedModel(pro, hasPhoto = false),
                  includeThinkingParam = draftConfig.sendThinkingParam,
                )
                DeepSeek.request(
                  key = token,
                  body = body,
                  stream = false,
                  endpointUrl = draftConfig.resolvedEndpointUrl(),
                  allowCustomKey = draftConfig.preset != AiProviderPreset.DEEPSEEK,
                )
                haptics.confirm()
                info = if (key.isBlank()) "已保存的 Key 连接测试成功！" else "连接测试成功，请点击「保存并启用」。"
              }
            },
          ) {
            Text("测试连接")
          }
        }
        if (endpointUrlError != null) {
          Text(endpointUrlError, color = colors.error, style = MaterialTheme.typography.bodySmall)
        } else if (modelMissingError != null) {
          Text(modelMissingError, color = colors.error, style = MaterialTheme.typography.bodySmall)
        } else if (storedKeyMismatchError != null) {
          Text(storedKeyMismatchError, color = colors.error, style = MaterialTheme.typography.bodySmall)
        } else if (key.isNotEmpty() && !keyOk) {
          Text(
            if (draftPreset == AiProviderPreset.DEEPSEEK) "请粘贴以 sk- 开头的完整 DeepSeek API Key。" else "请输入长度 8–256 且不含空格的完整 API Key。",
            color = colors.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (info.isNotEmpty()) Text(info, color = colors.primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.38f)
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (draftPreset.consoleUrl.isNotBlank()) {
            TextButton(
              onClick = {
                runCatching {
                  ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(draftPreset.consoleUrl)))
                }.onFailure { info = "请访问 ${draftPreset.consoleUrl} 申请密钥。" }
              },
            ) {
              Text("前往 ${draftPreset.label} 申请密钥 ↗")
            }
          }
          Spacer(Modifier.weight(1f))
          if (hasKey) {
            TextButton(
              enabled = !busy,
              onClick = {
                runTask {
                  withContext(Dispatchers.IO) { vault.clear() }
                  session.clear()
                  key = ""
                  hasKey = false
                  storedKeyMatchesDeepSeek = false
                  option("enabled", false)
                  haptics.reject()
                  info = "本机密钥已彻底清除。"
                }
              },
            ) {
              Text("清除密钥", color = colors.error)
            }
          }
        }
      }

      Panel {
        Text("模型与推理偏好", fontWeight = FontWeight.Bold)
        val modelToggles = buildList {
          add("enabled" to "启用 AI 助手")
          if (draftPreset == AiProviderPreset.DEEPSEEK && draftModel.isBlank()) {
            add("pro" to "使用 V4 Pro 旗舰模型（默认 Flash 更省钱且支持看图）")
          }
          add("thinking" to "深度思考模式（展示推理过程，耗时与 Token 略增）")
          add("stream" to "流式输出（边生成边阅读）")
        }
        modelToggles.forEachIndexed { idx, (name, label) ->
          Toggle(label, name in options, !busy && (name != "enabled" || hasKey)) {
            haptics.tick()
            if (name == "enabled" && !it) session.clear()
            option(name, it)
          }
          if (idx < modelToggles.lastIndex) {
            AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
          }
        }
        if (draftPreset != AiProviderPreset.DEEPSEEK) {
          AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
          Toggle(
            text = "请求体附带 thinking 参数（仅 DeepSeek 兼容接口需要）",
            checked = draftThinkingParam,
            enabled = !busy,
          ) {
            haptics.tick()
            draftThinkingParam = it
            val updated = draftConfig.copy(sendThinkingParam = it)
            if (endpointUrlError == null && modelMissingError == null && storedKeyMismatchError == null) {
              saveEndpointConfig(updated)
            }
          }
        }
        AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
        Toggle(
          text = "本机加密保存聊天记录（不进云备份，最多 50 轮，关闭即清除）",
          checked = persistChat,
          enabled = !busy,
        ) {
          haptics.tick()
          setPersistChat(it)
        }
      }

      Panel {
        Text("本机数据工具授权", fontWeight = FontWeight.Bold)
        Text(
          text = "模型仅输出查询条件，真实课表、成绩与食堂列表始终在手机本地查询展示，不会自动上传云端。",
          style = MaterialTheme.typography.bodySmall,
          color = colors.onSurfaceVariant,
        )
        val permToggles = listOf(
          "courses" to "允许查询本机课表与学习空档排期",
          "grades" to "允许计算本机 GPA 提分收益",
          "food" to "允许筛选本机四校区食堂与抽签记录",
        )
        permToggles.forEachIndexed { idx, (name, label) ->
          Toggle(label, name in options, !busy) {
            haptics.tick()
            option(name, it)
          }
          if (idx < permToggles.lastIndex) {
            AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
          }
        }
      }

      Button(onClick = finishAndClose, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Text("完成并返回助手", fontWeight = FontWeight.Bold)
      }
    }
    return
  }

  if (!session.tools) {
    ChatPane(
      session = session,
      model = endpointConfig.displayLabel(pro = pro, hasPhoto = session.attachment?.photo != null),
      providerLabel = endpointConfig.preset.label,
      persistChat = persistChat,
      enabled = enabled && (endpointConfig.preset != AiProviderPreset.DEEPSEEK || storedKeyMatchesDeepSeek),
      busy = busy,
      info = info,
      partial = partial,
      partialReasoning = partialReasoning,
      onAdd = onAdd,
      settings = ::openSettings,
      onOpenAppSettings = onOpenAppSettings,
      report = { info = it },
      tools = {
        focus.clearFocus()
        info = ""
        session.tools = true
      },
      resetInfo = { info = "" },
      send = {
        focus.clearFocus()
        val doc = session.attachment
        val source = session.draft.trim().ifEmpty {
          if (doc?.photo != null) "请解读这张图片并整理要点。" else "请总结附件的重点，并列出需要注意的事项。"
        }
        if (looksLikeKey(source)) {
          info = "内容包含疑似 API 密钥，已自动拦截防泄漏。"
        } else {
          val stream = "stream" in options
          partial = ""
          partialReasoning = ""
          runTask {
            val now = LocalDateTime.now()
            val last = session.history.lastOrNull()
            val followUp = if (doc == null && last?.skill == Skill.SCHEDULE && Skill.SCHEDULE.canUse(options)) {
              last.local?.scheduleFollowUp(source, now, latestState)
            } else {
              null
            }
            if (followUp != null) {
              session.history = session.history + Exchange(source, "已在本机零流量回答课表追问。", followUp, Skill.SCHEDULE)
              session.draft = ""
              return@runTask
            }
            val token = withContext(Dispatchers.IO) { vault.read() }
            val tool = ToolCall()
            val body = withContext(Dispatchers.Default) {
              DeepSeek.payload(
                prompt = chatPrompt(now),
                input = attachmentInput(source, doc),
                thinking = "thinking" in options,
                stream = stream,
                chatHistory = session.history,
                pro = pro,
                photo = doc?.photo,
                modelOverride = endpointConfig.resolvedModel(pro, hasPhoto = doc?.photo != null),
                includeThinkingParam = endpointConfig.sendThinkingParam,
              )
            }
            var finalReasoning = ""
            val raw = DeepSeek.request(
              key = token,
              body = body,
              stream = stream,
              onText = { partial = it },
              tool = tool,
              onReasoning = { r ->
                finalReasoning = r
                partialReasoning = r
              },
              endpointUrl = endpointConfig.resolvedEndpointUrl(),
              allowCustomKey = endpointConfig.preset != AiProviderPreset.DEEPSEEK,
            ).trim()
            val action = tool.resolve(options)
            val turn = if (action != null) {
              val (selected, data) = action
              val local = AssistantLogic.answer(selected, data, latestState, now)
              Exchange(
                question = source,
                answer = "已在手机本地展示「${selected.title}」结果，具体隐私数据未上传云端。",
                local = local,
                skill = selected,
                reasoning = finalReasoning,
              )
            } else {
              if (raw.isBlank()) throw AssistantIssue("没有收到有效回答，请重试。")
              Exchange(question = source, answer = raw, reasoning = finalReasoning)
            }
            session.history = session.history + turn
            session.draft = ""
            partial = ""
            partialReasoning = ""
          }
        }
      },
      cancel = { request?.cancel() },
    )
    return
  }

  // Dedicated "校园工具" Structured Mode
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .imePadding()
      .verticalScroll(scroll)
      .padding(horizontal = 16.dp)
      .padding(bottom = LocalBottomNavClearance.current + 18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Spacer(Modifier.height(2.dp))
    ModeBar(
      tools = true,
      busy = busy,
      onMode = {
        if (!it) {
          focus.clearFocus()
          info = ""
          session.tools = false
        }
      },
      onSettings = ::openSettings,
      onOpenAppSettings = onOpenAppSettings,
    )

    // 6 Tactile Apple Tool Grid Cards
    Panel {
      Text("选择定向校园工具", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
      Skill.entries.chunked(3).forEach { group ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          group.forEach { item ->
            val active = item == skill
            val tileShape = RoundedCornerShape(16.dp)
            Surface(
              shape = tileShape,
              color = if (active) colors.primary else colors.surfaceContainerHigh.copy(alpha = if (isDark) 0.65f else 0.75f),
              contentColor = if (active) colors.onPrimary else colors.onSurface,
              modifier = Modifier
                .weight(1f)
                .clip(tileShape)
                .bounceClick(
                  enabled = !busy,
                  pressedScale = 0.94f,
                  haptic = AppleHapticType.TICK,
                  onClick = {
                    if (skill != item) {
                      skill = item
                      input = ""
                      answer = null
                      info = ""
                    }
                  },
                ),
            ) {
              Column(
                modifier = Modifier.padding(vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(item.icon(), null, Modifier.size(21.dp))
                Text(item.title, fontSize = 12.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
              }
            }
          }
        }
      }
    }

    Panel {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = if (skill == Skill.NOTICE) "粘贴班级群 / 学习通通知" else skill.title,
          modifier = Modifier.weight(1f),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        TextButton(
          enabled = !busy,
          onClick = {
            haptics.tick()
            input = skill.example
            answer = null
            info = ""
          },
        ) {
          Text("填入示例")
        }
      }
      OutlinedTextField(
        value = input,
        onValueChange = {
          input = it.take(5000)
          answer = null
          info = ""
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
        minLines = 3,
        maxLines = 7,
        placeholder = { Text(skill.example) },
        shape = RoundedCornerShape(14.dp),
      )
      Text(
        text = "输入文本由所选模型解析为结构化参数，请先隐去姓名、学号、密码等隐私。",
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSurfaceVariant,
      )
      if (!enabled || !canRead) {
        Button(onClick = ::openSettings, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
          Text(
            when {
              !hasKey -> "先配置 AI 服务商与 API Key"
              !enabled -> "前往开启 AI 助手"
              else -> "前往授权读取本机" + when (allowed) {
                "grades" -> "成绩"
                "food" -> "食堂记录"
                else -> "课表"
              }
            },
          )
        }
      } else if (busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick = { request?.cancel() }) {
          Text("正在解析${if (chars > 0) " · 已接收 $chars 字符" else ""} · 点击取消")
        }
      } else {
        Button(
          modifier = Modifier.fillMaxWidth(),
          enabled = input.isNotBlank(),
          shape = RoundedCornerShape(14.dp),
          onClick = {
            focus.clearFocus()
            answer = null
            val source = input.trim()
            if (looksLikeKey(source)) {
              info = "内容包含疑似 API 密钥，已阻止发送。"
              return@Button
            }
            val now = LocalDateTime.now()
            val stream = "stream" in options
            runTask {
              val token = withContext(Dispatchers.IO) { vault.read() }
              val raw = DeepSeek.request(
                key = token,
                body = DeepSeek.payload(
                  prompt = skill.prompt(now),
                  input = source,
                  thinking = "thinking" in options,
                  stream = stream,
                  pro = pro,
                  modelOverride = endpointConfig.resolvedModel(pro, hasPhoto = false),
                  includeThinkingParam = endpointConfig.sendThinkingParam,
                ),
                stream = stream,
                progress = { chars = it },
                endpointUrl = endpointConfig.resolvedEndpointUrl(),
                allowCustomKey = endpointConfig.preset != AiProviderPreset.DEEPSEEK,
              )
              val data = interpret(raw)
              revision++
              answer = AssistantLogic.answer(skill, data, state, now)
              haptics.confirm()
              delay(100)
              scroll.animateScrollTo(minOf(scroll.maxValue, scroll.viewportSize / 2))
            }
          },
        ) {
          Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("智能解析并本机运算", fontWeight = FontWeight.Bold)
        }
      }
      if (info.isNotBlank()) Text(info, color = colors.error, style = MaterialTheme.typography.bodySmall)
    }

    answer?.let { result ->
      key(revision) {
        Text(result.heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.primary)
        result.rows.forEach { row -> Panel { Text(row, style = MaterialTheme.typography.bodyMedium) } }
        result.drafts.forEach { draft -> DraftPanel(draft, onAdd) }
        Text("AI 解析可能存在偏差，请核对日期要求后再确认写入。", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
  val isDark = LocalIsDarkTheme.current
  val shape = RoundedCornerShape(20.dp)
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 0.dp else 4.dp,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.06f),
        spotColor = Color.Black.copy(alpha = 0.06f),
      )
      .then(
        if (isDark) {
          Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), shape)
        } else {
          Modifier
        },
      ),
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      content = content,
    )
  }
}

@Composable
private fun Toggle(
  text: String,
  checked: Boolean,
  enabled: Boolean,
  change: (Boolean) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.width(8.dp))
    Switch(checked = checked, onCheckedChange = change, enabled = enabled)
  }
}

@Composable
internal fun DraftPanel(
  initial: Draft,
  onAdd: (DdlItem) -> Boolean,
  editor: DraftEditor? = null,
) {
  val holder = editor ?: remember(initial) { DraftEditor(initial) }
  var d by holder::value
  var saved by holder::saved
  var error by remember { mutableStateOf(false) }
  val haptics = rememberAppleHaptics()

  Panel {
    if (saved) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
          text = "已写入 DDL 倒计时墙 · ${d.title}",
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }
    } else {
      var showTypes by remember { mutableStateOf(false) }
      Box {
        TextButton(onClick = { showTypes = true }) {
          Text("待确认草稿 · ${d.category}", fontWeight = FontWeight.Bold)
          Icon(Icons.Rounded.ArrowDropDown, "修改分类")
        }
        DropdownMenu(expanded = showTypes, onDismissRequest = { showTypes = false }) {
          DdlCategory.entries.forEach { category ->
            DropdownMenuItem(
              text = { Text(category.label) },
              onClick = {
                d = d.copy(category = category.label)
                showTypes = false
              },
            )
          }
        }
      }
      OutlinedTextField(
        value = d.title,
        onValueChange = { d = d.copy(title = it) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("任务名称") },
      )
      OutlinedTextField(
        value = d.course,
        onValueChange = { d = d.copy(course = it) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("关联科目（选填）") },
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = d.date,
          onValueChange = { d = d.copy(date = it) },
          modifier = Modifier.weight(1.5f),
          singleLine = true,
          label = { Text("截止日期") },
          placeholder = { Text("YYYY-MM-DD") },
        )
        OutlinedTextField(
          value = d.time,
          onValueChange = { d = d.copy(time = it) },
          modifier = Modifier.weight(1f),
          singleLine = true,
          label = { Text("具体时刻") },
          placeholder = { Text("HH:mm") },
        )
      }
      OutlinedTextField(
        value = d.note,
        onValueChange = { d = d.copy(note = it) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("备注要求") },
      )
      if (!d.valid()) {
        Text(
          text = "请补全任务名称与合法日期（YYYY-MM-DD），时间选填 HH:mm（如 22:00）。",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (error) {
        Text(
          text = "DDL 中已存在同名同日同科目的待办，请检查避免重复添加。",
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Button(
        enabled = d.valid(),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        onClick = {
          val ok = onAdd(d.item())
          saved = ok
          error = !ok
          if (ok) haptics.confirm() else haptics.reject()
        },
      ) {
        Text("确认加入 DDL 倒计时墙", fontWeight = FontWeight.Bold)
      }
    }
  }
}
