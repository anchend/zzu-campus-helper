package edu.zzu.campushelper.core

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Local diagnostic logger with mandatory PII/secret sanitization and rolling file storage.
 *
 * - `d` / `i` write to logcat only to avoid flooding the rolling window.
 * - `w` / `e` / uncaught crashes write sanitized lines to app-private storage (`files/diag/`).
 * - Never uploads automatically; exported only on explicit user action.
 */
object AppLog {
  private const val DIAG_DIR = "diag"
  private const val ACTIVE_LOG = "zzu_diag.log"
  private const val ARCHIVE_LOG = "zzu_diag.log.1"
  private const val MAX_FILE_BYTES = 512L * 1024L
  private const val RETENTION_DAYS = 7L

  private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
    .withZone(ZoneId.systemDefault())

  private val lock = Any()
  @Volatile
  private var diagDir: File? = null
  @Volatile
  private var crashHandlerInstalled = false

  private val bearerRegex = Regex("""(?i)(Authorization\s*[:=]\s*Bearer\s+|Bearer\s+)[A-Za-z0-9._\-+/=]{8,}""")
  private val apiKeyRegex = Regex("""\bsk-[A-Za-z0-9_\-]{12,}\b""")
  private val providerKeyRegex = Regex("""\b(AIza|gsk_|hf_|pplx-|xai-|gh[pousr]_|github_pat_)[A-Za-z0-9_\-]{16,}\b""")
  private val jwtRegex = Regex("""\beyJ[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}\b""")
  private val cookieRegex = Regex("""(?i)((?:Set-)?Cookie\s*[:=]\s*)[^\r\n;]{4,}""")
  private val phoneRegex = Regex("""(?<!\d)1[3-9]\d{9}(?!\d)""")
  private val studentIdRegex = Regex("""(?<!\d)20\d{8,11}(?!\d)""")

  fun init(context: Context) {
    if (diagDir != null && crashHandlerInstalled) return
    val dir = File(context.applicationContext.filesDir, DIAG_DIR)
    synchronized(lock) {
      if (!dir.exists()) dir.mkdirs()
      if (diagDir == null) {
        diagDir = dir
        pruneExpiredLocked(dir)
      }
    }
    installCrashHandler()
  }

  fun sanitize(raw: String): String {
    if (raw.isBlank()) return raw
    var out = raw
    out = bearerRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
    out = apiKeyRegex.replace(out, "sk-[REDACTED]")
    out = providerKeyRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
    out = jwtRegex.replace(out, "[JWT_REDACTED]")
    out = cookieRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
    out = studentIdRegex.replace(out, "[STUDENT_ID]")
    out = phoneRegex.replace(out, "[PHONE]")
    return out
  }

  fun d(tag: String, message: String) {
    runCatching { Log.d(tag, sanitize(message)) }
  }

  fun i(tag: String, message: String) {
    runCatching { Log.i(tag, sanitize(message)) }
  }

  fun w(tag: String, message: String, throwable: Throwable? = null) {
    val safe = sanitize(message)
    runCatching {
      if (throwable != null) Log.w(tag, safe, throwable) else Log.w(tag, safe)
    }
    appendDisk("W", tag, safe, throwable)
  }

  fun e(tag: String, message: String, throwable: Throwable? = null) {
    val safe = sanitize(message)
    runCatching {
      if (throwable != null) Log.e(tag, safe, throwable) else Log.e(tag, safe)
    }
    appendDisk("E", tag, safe, throwable)
  }

  fun logBytes(context: Context): Long {
    val dir = resolveDir(context)
    synchronized(lock) {
      return listOf(File(dir, ACTIVE_LOG), File(dir, ARCHIVE_LOG))
        .filter { it.exists() }
        .sumOf { it.length() }
    }
  }

  fun clearLogs(context: Context) {
    val dir = resolveDir(context)
    synchronized(lock) {
      File(dir, ACTIVE_LOG).delete()
      File(dir, ARCHIVE_LOG).delete()
    }
  }

  fun exportDiagnosticReport(context: Context, versionName: String, versionCode: Long): String {
    val dir = resolveDir(context)
    val header = buildString {
      appendLine("=== 郑大助手（ZzuCampus）本地诊断日志 ===")
      appendLine("导出时间: ${timeFormatter.format(Instant.now())}")
      appendLine("应用版本: $versionName ($versionCode)")
      appendLine("系统环境: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
      appendLine("隐私声明: 以下内容仅存储在设备本地，写入前已自动脱敏密钥/Token/Cookie/学号/手机号。")
      appendLine("==========================================")
      appendLine()
    }
    val body = synchronized(lock) {
      val sb = StringBuilder()
      val archive = File(dir, ARCHIVE_LOG)
      val active = File(dir, ACTIVE_LOG)
      if (archive.exists()) {
        sb.appendLine("--- 归档日志 (${archive.length()} bytes) ---")
        sb.append(archive.readText(Charsets.UTF_8))
        sb.appendLine()
      }
      if (active.exists()) {
        sb.appendLine("--- 当前日志 (${active.length()} bytes) ---")
        sb.append(active.readText(Charsets.UTF_8))
      }
      if (sb.isEmpty()) "(暂无异常或警告日志记录)" else sb.toString()
    }
    return header + body
  }

  private fun installCrashHandler() {
    if (crashHandlerInstalled) return
    synchronized(lock) {
      if (crashHandlerInstalled) return
      val previous = Thread.getDefaultUncaughtExceptionHandler()
      Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        runCatching {
          appendDisk("CRASH", "Uncaught/${thread.name}", "Application crashed", throwable)
        }
        previous?.uncaughtException(thread, throwable)
      }
      crashHandlerInstalled = true
    }
  }

  private fun resolveDir(context: Context): File {
    return diagDir ?: File(context.applicationContext.filesDir, DIAG_DIR).also {
      if (!it.exists()) it.mkdirs()
      diagDir = it
    }
  }

  private fun appendDisk(level: String, tag: String, safeMessage: String, throwable: Throwable?) {
    val dir = diagDir ?: return
    val timestamp = timeFormatter.format(Instant.now())
    val line = buildString {
      append(timestamp).append(' ').append(level).append('/').append(tag).append(": ").append(safeMessage)
      if (throwable != null) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        append('\n').append(sanitize(sw.toString().trimEnd()))
      }
      append('\n')
    }
    synchronized(lock) {
      runCatching {
        if (!dir.exists()) dir.mkdirs()
        val active = File(dir, ACTIVE_LOG)
        if (active.exists() && active.length() + line.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
          val archive = File(dir, ARCHIVE_LOG)
          if (archive.exists()) archive.delete()
          active.renameTo(archive)
        }
        active.appendText(line, Charsets.UTF_8)
      }
    }
  }

  private fun pruneExpiredLocked(dir: File) {
    val cutoffMillis = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETENTION_DAYS)
    listOf(File(dir, ACTIVE_LOG), File(dir, ARCHIVE_LOG)).forEach { file ->
      if (file.exists() && file.lastModified() < cutoffMillis) {
        file.delete()
      }
    }
  }
}
