package edu.zzu.campushelper.ai

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AttachmentButton(
  session: Conversation,
  busy: Boolean,
  reading: Boolean,
  loading: (Boolean) -> Unit,
  report: (String) -> Unit,
) {
  val resolver = LocalContext.current.contentResolver
  val scope = rememberCoroutineScope()
  val haptics = rememberAppleHaptics()
  val isDark = LocalIsDarkTheme.current
  var preview by remember { mutableStateOf<Attachment?>(null) }
  var menu by remember { mutableStateOf(false) }

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      scope.launch {
        loading(true)
        report("")
        try {
          preview = withContext(Dispatchers.IO) { readAttachment(resolver, uri) }
        } catch (e: CancellationException) {
          throw e
        } catch (e: AssistantIssue) {
          report(e.message.orEmpty())
        } catch (_: Exception) {
          report("读取失败，请检查文件是否损坏、加密或尚未下载。")
        } finally {
          loading(false)
        }
      }
    }
  }

  Box {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(42.dp)
        .clip(CircleShape)
        .border(
          width = 0.5.dp,
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.65f),
          shape = CircleShape,
        )
        .bounceClick(
          enabled = !busy && !reading,
          pressedScale = 0.90f,
          haptic = AppleHapticType.TAP,
          onClick = { menu = true },
        ),
    ) {
      if (reading) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
      } else {
        Icon(
          Icons.Rounded.AttachFile,
          contentDescription = "添加附件",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuItem(
        text = { Text("照片或截图（离线OCR / 看图）") },
        leadingIcon = { Icon(Icons.Rounded.Image, null) },
        onClick = {
          menu = false
          picker.launch(arrayOf("image/*"))
        },
      )
      DropdownMenuItem(
        text = { Text("文档或代码（10 MB 以内）") },
        leadingIcon = { Icon(Icons.Rounded.Description, null) },
        onClick = {
          menu = false
          picker.launch(arrayOf("*/*"))
        },
      )
      Text(
        text = "支持 PDF（含扫描件 OCR）、DOCX、PPTX、TXT、MD、CSV、代码",
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

  preview?.let { doc ->
    var text by remember(doc) { mutableStateOf(doc.text) }
    val blocked = remember(text) { looksLikeKey(text) }
    val photo = doc.photo
    AlertDialog(
      onDismissRequest = { preview = null },
      title = { Text("核对本机附件", fontWeight = FontWeight.Bold) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(doc.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
          if (photo != null) {
            val bitmap = remember(photo) {
              BitmapFactory.decodeByteArray(
                photo,
                0,
                photo.size,
                BitmapFactory.Options().apply { inSampleSize = 2 },
              )
            }
            if (bitmap != null) {
              Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "照片预览",
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 180.dp)
                  .clip(RoundedCornerShape(12.dp)),
              )
            }
            Text(
              text = "「仅用文字」可编辑识别结果后发送；「用图片」会将压缩图发给 Flash 看图（修改文字不会遮挡原图）。",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (doc.warning.isNotBlank()) {
            Text(doc.warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
          }
          if (photo == null || doc.text.isNotBlank()) {
            OutlinedTextField(
              value = text,
              onValueChange = { text = it.take(TEXT_LIMIT) },
              modifier = Modifier.fillMaxWidth(),
              minLines = 3,
              maxLines = 7,
              label = { Text("待发送文字 · ${text.length} 字") },
            )
          } else {
            Text("未识别出文字，可点击「用图片」让 Flash 直接看图。")
          }
          if (blocked || (looksLikeKey(doc.text) && photo != null)) {
            Text(
              text = "检测到疑似 API 密钥，请先删除敏感文字或重新选择打码后的图片。",
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          Text(
            text = "点发送后才会交给 DeepSeek；移除前每次追问都会附带并计费，请先隐去学号姓名等隐私。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (photo != null) {
            TextButton(
              enabled = !looksLikeKey(doc.text),
              onClick = {
                haptics.confirm()
                session.attachment = doc.copy(text = "")
                preview = null
              },
            ) {
              Text("用图片")
            }
          }
          if (doc.text.isNotBlank()) {
            Button(
              enabled = text.isNotBlank() && !blocked,
              onClick = {
                haptics.confirm()
                session.attachment = Attachment(doc.name, text.trim())
                preview = null
              },
            ) {
              Text(if (photo != null) "仅用文字" else "添加文字")
            }
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { preview = null }) { Text("取消") }
      },
    )
  }
}

@Composable
fun AttachmentBar(
  doc: Attachment,
  busy: Boolean,
  remove: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.35f else 0.22f),
        shape = RoundedCornerShape(16.dp),
      ),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = doc.name,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = (if (doc.photo != null) "图片 · DeepSeek Flash" else "${doc.text.length} 字文档") + " · 每次发送均会附带",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(enabled = !busy, onClick = remove) {
        Icon(Icons.Rounded.Close, contentDescription = "移除附件", modifier = Modifier.size(18.dp))
      }
    }
  }
}
