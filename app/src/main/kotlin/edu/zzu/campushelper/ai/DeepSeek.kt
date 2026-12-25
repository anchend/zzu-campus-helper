package edu.zzu.campushelper.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.net.URL
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

class KeyVault(context: Context) {
  private val file = AtomicFile(File(context.noBackupFilesDir, "ds.credential"))
  private val alias = "zzu.ai.v1"

  private fun store(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

  fun configured(): Boolean = file.baseFile.exists()

  fun save(key: String) {
    require(validCustomKey(key))
    val secret = store().getKey(alias, null) as? SecretKey
      ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
        init(
          KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build(),
        )
        generateKey()
      }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, secret)
    require(cipher.iv.size == 12)
    val bytes = cipher.iv + cipher.doFinal(key.toByteArray(Charsets.UTF_8))
    val out = file.startWrite()
    try {
      out.write(bytes)
      file.finishWrite(out)
    } catch (e: Exception) {
      file.failWrite(out)
      throw e
    }
    check(read() == key)
  }

  fun read(): String {
    val bytes = file.readFully()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, store().getKey(alias, null), GCMParameterSpec(128, bytes, 0, 12))
    return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
  }

  fun clear() {
    file.delete()
    store().deleteEntry(alias)
    check(!configured())
  }
}

fun validKey(value: String): Boolean = value.matches(Regex("sk-[a-zA-Z0-9_-]{12,240}"))

fun validCustomKey(value: String): Boolean =
  value.length in 8..256 && value.none { it.isWhitespace() || it.isISOControl() }

enum class AiProviderPreset(
  val label: String,
  val defaultBaseUrl: String,
  val defaultModel: String,
  val consoleUrl: String,
  val supportsThinkingParam: Boolean,
) {
  DEEPSEEK(
    label = "DeepSeek",
    defaultBaseUrl = "https://api.deepseek.com",
    defaultModel = "deepseek-flash",
    consoleUrl = "https://platform.deepseek.com/api_keys",
    supportsThinkingParam = true,
  ),
  OPENAI(
    label = "OpenAI",
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
    consoleUrl = "https://platform.openai.com/api-keys",
    supportsThinkingParam = false,
  ),
  SILICONFLOW(
    label = "硅基流动",
    defaultBaseUrl = "https://api.siliconflow.cn/v1",
    defaultModel = "deepseek-ai/DeepSeek-V3",
    consoleUrl = "https://cloud.siliconflow.cn/account/ak",
    supportsThinkingParam = false,
  ),
  OPENROUTER(
    label = "OpenRouter",
    defaultBaseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "openai/gpt-4o-mini",
    consoleUrl = "https://openrouter.ai/keys",
    supportsThinkingParam = false,
  ),
  CUSTOM(
    label = "自定义接口",
    defaultBaseUrl = "",
    defaultModel = "",
    consoleUrl = "",
    supportsThinkingParam = false,
  ),
}

data class AiEndpointConfig(
  val preset: AiProviderPreset = AiProviderPreset.DEEPSEEK,
  val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
  val customModel: String = "",
  val sendThinkingParam: Boolean = true,
) {
  fun resolvedEndpointUrl(): String = resolveChatCompletionsUrl(
    baseUrl.ifBlank { preset.defaultBaseUrl },
  )

  fun resolvedModel(pro: Boolean, hasPhoto: Boolean): String {
    val trimmed = customModel.trim()
    if (trimmed.isNotEmpty()) return trimmed
    return if (preset == AiProviderPreset.DEEPSEEK) {
      if (pro && !hasPhoto) "deepseek-v4-pro" else "deepseek-flash"
    } else {
      preset.defaultModel
    }
  }

  fun displayLabel(pro: Boolean, hasPhoto: Boolean): String {
    val m = resolvedModel(pro, hasPhoto)
    if (preset == AiProviderPreset.DEEPSEEK && customModel.isBlank()) {
      return if (pro && !hasPhoto) "DeepSeek V4 Pro" else "DeepSeek Flash"
    }
    return if (m.isNotBlank()) "${preset.label} · $m" else preset.label
  }

  fun isValidKey(key: String): Boolean =
    if (preset == AiProviderPreset.DEEPSEEK) validKey(key) else validCustomKey(key)

  fun isEndpointValid(): Boolean = runCatching { resolvedEndpointUrl() }.isSuccess &&
    (preset == AiProviderPreset.DEEPSEEK || resolvedModel(pro = false, hasPhoto = false).isNotBlank())
}

fun resolveChatCompletionsUrl(rawBaseUrl: String): String {
  val trimmed = rawBaseUrl.trim().trimEnd('/')
  require(trimmed.startsWith("https://", ignoreCase = true)) {
    "接口地址必须以 https:// 开头，以防 API Key 明文泄漏。"
  }
  val parsed = URL(trimmed)
  require(parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()) {
    "请输入有效的 HTTPS 接口域名。"
  }
  val cleanPath = parsed.path.orEmpty().trimEnd('/')
  if (cleanPath.endsWith("/chat/completions", ignoreCase = true)) {
    return trimmed
  }
  val query = parsed.query
  return if (!query.isNullOrBlank()) {
    val beforeQuery = trimmed.substringBefore('?').trimEnd('/')
    "$beforeQuery/chat/completions?$query"
  } else {
    "$trimmed/chat/completions"
  }
}

object DeepSeek {
  const val DEFAULT_ENDPOINT = "https://api.deepseek.com/chat/completions"

  fun pingPayload(
    model: String,
    includeThinkingParam: Boolean = false,
  ): String = buildJsonObject {
    put("model", model.trim().ifBlank { "deepseek-flash" })
    if (includeThinkingParam) {
      putJsonObject("thinking") { put("type", "disabled") }
    }
    put("max_tokens", 16)
    put("stream", false)
    putJsonArray("messages") {
      addJsonObject {
        put("role", "user")
        put("content", "ping")
      }
    }
  }.toString()

  fun payload(
    prompt: String,
    input: String,
    thinking: Boolean,
    stream: Boolean,
    chatHistory: List<Exchange>? = null,
    pro: Boolean = false,
    photo: ByteArray? = null,
    modelOverride: String? = null,
    includeThinkingParam: Boolean = true,
  ): String = buildJsonObject {
    val targetModel = modelOverride?.trim().takeIf { !it.isNullOrBlank() }
      ?: if (pro && photo == null) "deepseek-v4-pro" else "deepseek-flash"
    put("model", targetModel)
    if (includeThinkingParam) {
      putJsonObject("thinking") { put("type", if (thinking) "enabled" else "disabled") }
    }
    put("max_tokens", if (thinking) 8192 else 4096)
    put("stream", stream)
    if (chatHistory == null) {
      putJsonObject("response_format") { put("type", "json_object") }
    } else {
      putJsonArray("tools") { Skill.entries.forEach { add(it.functionSchema()) } }
    }
    putJsonArray("messages") {
      addJsonObject {
        put("role", "system")
        put("content", prompt)
      }
      for (turn in recentExchanges(chatHistory.orEmpty())) {
        addJsonObject {
          put("role", "user")
          put("content", turn.question)
        }
        addJsonObject {
          put("role", "assistant")
          put("content", turn.answer)
        }
      }
      addJsonObject {
        put("role", "user")
        if (photo == null) {
          put("content", input)
        } else {
          putJsonArray("content") {
            addJsonObject {
              put("type", "text")
              put("text", input)
            }
            addJsonObject {
              put("type", "image_url")
              putJsonObject("image_url") {
                put("url", "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(photo))
              }
            }
          }
        }
      }
    }
  }.toString()

  fun content(
    raw: String,
    stream: Boolean,
    tool: ToolCall? = null,
    onReasoningDelta: ((String) -> Unit)? = null,
  ): String {
    val choice = aiJson.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray?.firstOrNull()?.jsonObject
      ?: return ""
    if (choice["finish_reason"]?.jsonPrimitive?.contentOrNull == "length") {
      throw AssistantIssue("回复过长，请分批发送。")
    }
    val message = choice[if (stream) "delta" else "message"] as? JsonObject ?: return ""
    tool?.accept(message)
    val reasoningPiece = message["reasoning_content"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (reasoningPiece.isNotEmpty()) {
      onReasoningDelta?.invoke(reasoningPiece)
    }
    return message["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
  }

  fun failure(code: Int): AssistantIssue = AssistantIssue(
    when (code) {
      401, 403 -> "密钥无效或无权限，请在设置中重新填写。"
      402 -> "账户余额不足，请检查当前模型服务商账户。"
      404 -> "接口地址或模型名称不存在（404），请检查 Base URL 与模型名。"
      429 -> "请求过于频繁，请稍后再试。"
      in 500..599 -> "模型服务暂不可用，请稍后再试。"
      else -> "请求未成功（$code），请检查接口地址、模型名与密钥后重试。"
    },
  )

  suspend fun request(
    key: String,
    body: String,
    stream: Boolean,
    onText: ((String) -> Unit)? = null,
    tool: ToolCall? = null,
    onReasoning: ((String) -> Unit)? = null,
    progress: (Int) -> Unit = {},
    endpointUrl: String = DEFAULT_ENDPOINT,
    allowCustomKey: Boolean = false,
  ): String = withContext(Dispatchers.IO) {
    val keyValid = if (allowCustomKey) validCustomKey(key) else validKey(key)
    if (!keyValid) {
      throw AssistantIssue(
        if (allowCustomKey) {
          "已保存的 API Key 格式无效，请在 AI 设置中重新填写。"
        } else {
          "DeepSeek 官方接口需使用 sk- 开头的密钥；若使用其他服务商请在 AI 设置中切换服务商预设。"
        },
      )
    }
    val safeUrl = resolveChatCompletionsUrl(endpointUrl)
    val c = URL(safeUrl).openConnection() as HttpsURLConnection
    try {
      c.instanceFollowRedirects = false
      c.useCaches = false
      c.connectTimeout = 12000
      c.readTimeout = 60000
      c.requestMethod = "POST"
      c.setRequestProperty("Authorization", "Bearer $key")
      c.setRequestProperty("Content-Type", "application/json")
      c.doOutput = true
      c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
      if (c.responseCode != 200) throw failure(c.responseCode)
      val reasoningBuffer = StringBuilder()
      c.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
        if (!stream) {
          val text = content(
            raw = reader.readText(),
            stream = false,
            tool = tool,
            onReasoningDelta = { delta -> reasoningBuffer.append(delta) },
          )
          if (reasoningBuffer.isNotEmpty()) {
            onReasoning?.invoke(reasoningBuffer.toString())
          }
          text
        } else {
          buildString {
            var emittedAt = 0L
            var complete = false
            while (true) {
              ensureActive()
              val line = reader.readLine() ?: break
              if (!line.startsWith("data:")) continue
              val part = line.substringAfter(':').trim()
              if (part == "[DONE]") {
                complete = true
                break
              }
              append(
                content(
                  raw = part,
                  stream = true,
                  tool = tool,
                  onReasoningDelta = { delta ->
                    if (reasoningBuffer.length < 24000) {
                      reasoningBuffer.append(delta)
                    }
                  },
                ),
              )
              if (length > 64000) throw AssistantIssue("回复过长，请拆分输入。")
              progress(length + reasoningBuffer.length)
              val nowNs = System.nanoTime()
              if (nowNs - emittedAt > 75_000_000L) {
                emittedAt = nowNs
                if (reasoningBuffer.isNotEmpty()) onReasoning?.invoke(reasoningBuffer.toString())
                if (isNotEmpty()) onText?.invoke(toString())
              }
            }
            if (!complete) throw AssistantIssue("接收中断，未保留不完整的回答，请重试。")
            if (reasoningBuffer.isNotEmpty()) onReasoning?.invoke(reasoningBuffer.toString())
            if (isNotEmpty()) onText?.invoke(toString())
          }
        }
      }
    } finally {
      c.disconnect()
    }
  }
}
