package edu.zzu.campushelper.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay

private sealed interface MdBlock {
  data class Heading(val level: Int, val text: String) : MdBlock
  data class Bullet(val prefix: String, val text: String) : MdBlock
  data class Quote(val text: String) : MdBlock
  data class CodeFence(val lang: String, val code: String) : MdBlock
  data class Paragraph(val text: String) : MdBlock
  data object Rule : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
  val lines = raw.replace("\r\n", "\n").split("\n")
  val blocks = mutableListOf<MdBlock>()
  var inCode = false
  var codeLang = ""
  val codeBuf = StringBuilder()
  val paraBuf = StringBuilder()

  fun flushPara() {
    if (paraBuf.isNotEmpty()) {
      blocks += MdBlock.Paragraph(paraBuf.toString().trimEnd())
      paraBuf.clear()
    }
  }

  for (line in lines) {
    val trimmed = line.trim()
    if (trimmed.startsWith("```")) {
      if (!inCode) {
        flushPara()
        inCode = true
        codeLang = trimmed.removePrefix("```").trim()
        codeBuf.clear()
      } else {
        blocks += MdBlock.CodeFence(codeLang, codeBuf.toString().trimEnd('\n'))
        inCode = false
        codeLang = ""
        codeBuf.clear()
      }
      continue
    }
    if (inCode) {
      codeBuf.appendLine(line)
      continue
    }
    if (trimmed.isEmpty()) {
      flushPara()
      continue
    }
    if (trimmed == "---" || trimmed == "***") {
      flushPara()
      blocks += MdBlock.Rule
      continue
    }
    val headingMatch = HEADING_REGEX.matchEntire(trimmed)
    if (headingMatch != null) {
      flushPara()
      blocks += MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim())
      continue
    }
    if (trimmed.startsWith("> ") || trimmed == ">") {
      flushPara()
      blocks += MdBlock.Quote(trimmed.removePrefix(">").trim())
      continue
    }
    val bulletMatch = BULLET_REGEX.matchEntire(line)
    if (bulletMatch != null) {
      flushPara()
      val marker = bulletMatch.groupValues[1].trim()
      val displayPrefix = if (marker == "-" || marker == "*") "•" else marker
      blocks += MdBlock.Bullet(displayPrefix, bulletMatch.groupValues[2].trim())
      continue
    }
    if (paraBuf.isNotEmpty()) paraBuf.append('\n')
    paraBuf.append(line)
  }
  if (inCode && codeBuf.isNotEmpty()) {
    blocks += MdBlock.CodeFence(codeLang, codeBuf.toString().trimEnd('\n'))
  }
  flushPara()
  return blocks
}

private val HEADING_REGEX = Regex("""^(#{1,4})\s+(.+)$""")
private val BULLET_REGEX = Regex("""^\s*([-*•]|\d+\.)\s+(.+)$""")
private val INLINE_TOKEN_REGEX = Regex("""`([^`]+)`|\*\*([^*]+)\*\*|\*([^*]+)\*""")

private fun renderInlineMarkdown(
  text: String,
  codeBg: Color,
  codeColor: Color,
): AnnotatedString = buildAnnotatedString {
  var cursor = 0
  for (match in INLINE_TOKEN_REGEX.findAll(text)) {
    if (match.range.first > cursor) {
      append(text.substring(cursor, match.range.first))
    }
    val inlineCode = match.groupValues[1]
    val boldText = match.groupValues[2]
    val italicText = match.groupValues[3]
    when {
      inlineCode.isNotEmpty() -> withStyle(
        SpanStyle(
          fontFamily = FontFamily.Monospace,
          background = codeBg,
          color = codeColor,
          fontSize = 13.sp,
        ),
      ) {
        append(" $inlineCode ")
      }
      boldText.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(boldText)
      }
      italicText.isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
        append(italicText)
      }
    }
    cursor = match.range.last + 1
  }
  if (cursor < text.length) {
    append(text.substring(cursor))
  }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun MarkdownContent(
  text: String,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val primary = MaterialTheme.colorScheme.primary
  val onSurface = MaterialTheme.colorScheme.onSurface
  val inlineCodeBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.72f else 0.85f)
  val blocks = remember(text) { parseMarkdownBlocks(text) }

  SelectionContainer(modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      blocks.forEach { block ->
        when (block) {
          is MdBlock.Heading -> {
            val style = when (block.level) {
              1 -> MaterialTheme.typography.titleLarge
              2 -> MaterialTheme.typography.titleMedium
              else -> MaterialTheme.typography.titleSmall
            }
            Text(
              text = renderInlineMarkdown(block.text, inlineCodeBg, primary),
              style = style,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
          }

          is MdBlock.Bullet -> {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
              Text(
                text = block.prefix,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = primary,
                modifier = Modifier.padding(end = 8.dp, top = 1.dp),
              )
              Text(
                text = renderInlineMarkdown(block.text, inlineCodeBg, primary),
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 22.sp,
                color = onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is MdBlock.Quote -> {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(primary.copy(alpha = if (isDark) 0.14f else 0.07f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Box(
                modifier = Modifier
                  .width(3.dp)
                  .height(18.dp)
                  .clip(CircleShape)
                  .background(primary),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = renderInlineMarkdown(block.text, inlineCodeBg, primary),
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          is MdBlock.CodeFence -> {
            val context = LocalContext.current
            var copied by remember { mutableStateOf(false) }
            LaunchedEffect(copied) {
              if (copied) {
                delay(1500)
                copied = false
              }
            }
            val codeShape = RoundedCornerShape(14.dp)
            Surface(
              shape = codeShape,
              color = if (isDark) Color(0xFF16171B) else Color(0xFFF3F4F8),
              modifier = Modifier
                .fillMaxWidth()
                .border(
                  width = 0.5.dp,
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                  shape = codeShape,
                ),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = block.lang.ifBlank { "code" },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .clip(CircleShape)
                      .bounceClick(
                        pressedScale = 0.92f,
                        haptic = AppleHapticType.TICK,
                        onClick = {
                          copyTextToClipboard(context, "代码片段", block.code)
                          copied = true
                        },
                      )
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                  ) {
                    Icon(
                      imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                      contentDescription = "复制代码",
                      tint = if (copied) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = if (copied) "已复制" else "复制",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (copied) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.35f)
                Text(
                  text = block.code,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 12.5.sp,
                  lineHeight = 18.sp,
                  color = onSurface,
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
                )
              }
            }
          }

          is MdBlock.Paragraph -> {
            Text(
              text = renderInlineMarkdown(block.text, inlineCodeBg, primary),
              style = MaterialTheme.typography.bodyMedium,
              lineHeight = 23.sp,
              color = onSurface,
            )
          }

          MdBlock.Rule -> {
            AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.45f)
          }
        }
      }
    }
  }
}
