package edu.zzu.campushelper.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.zzu.campushelper.model.DdlItem
import edu.zzu.campushelper.ui.apple.AppleHairlineDivider
import edu.zzu.campushelper.ui.apple.AppleHapticType
import edu.zzu.campushelper.ui.apple.AppleSprings
import edu.zzu.campushelper.ui.apple.LiquidGlassSurface
import edu.zzu.campushelper.ui.apple.bounceClick
import edu.zzu.campushelper.ui.apple.rememberAppleHaptics
import edu.zzu.campushelper.ui.theme.LocalBottomNavClearance
import edu.zzu.campushelper.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun ModeBar(
  tools: Boolean,
  busy: Boolean,
  onMode: (Boolean) -> Unit,
  onSettings: () -> Unit,
  onOpenAppSettings: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val primary = MaterialTheme.colorScheme.primary
  val labels = listOf("自由询问", "校园工具")
  val selectedIdx = if (tools) 1 else 0

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Apple Liquid Glass Sliding Segmented Switcher
    LiquidGlassSurface(
      shape = CircleShape,
      elevation = if (isDark) 12.dp else 8.dp,
      blurRadius = 16.dp,
      modifier = Modifier
        .weight(1f)
        .height(40.dp),
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(4.dp),
      ) {
        val slotWidth = maxWidth / 2
        val thumbOffset by animateDpAsState(
          targetValue = slotWidth * selectedIdx,
          animationSpec = AppleSprings.FluidDp,
          label = "aiModeSegmentOffset",
        )
        Box(
          modifier = Modifier
            .offset(x = thumbOffset)
            .width(slotWidth)
            .fillMaxHeight()
            .clip(CircleShape)
            .background(primary.copy(alpha = if (isDark) 0.26f else 0.14f))
            .border(
              width = 0.5.dp,
              color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.78f),
              shape = CircleShape,
            ),
        )
        Row(modifier = Modifier.fillMaxSize()) {
          labels.forEachIndexed { idx, title ->
            val active = selectedIdx == idx
            val textColor by animateColorAsState(
              targetValue = if (active) primary else MaterialTheme.colorScheme.onSurfaceVariant,
              animationSpec = tween(160),
              label = "aiModeTextColor",
            )
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .semantics { selected = active }
                .bounceClick(
                  enabled = !busy,
                  pressedScale = 0.95f,
                  haptic = AppleHapticType.TICK,
                  role = Role.Tab,
                  onClick = { if (!active) onMode(idx == 1) },
                ),
            ) {
              Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
              )
            }
          }
        }
      }
    }

    // Unified Liquid Glass AI Config + Global App Settings capsule
    LiquidGlassSurface(
      shape = CircleShape,
      elevation = if (isDark) 10.dp else 8.dp,
      blurRadius = 14.dp,
      modifier = Modifier.height(40.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxHeight()
          .padding(horizontal = 4.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(primary.copy(alpha = if (isDark) 0.22f else 0.12f))
            .bounceClick(
              enabled = !busy,
              pressedScale = 0.93f,
              haptic = AppleHapticType.TAP,
              onClick = onSettings,
            )
            .padding(horizontal = 10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Rounded.Tune,
              contentDescription = "AI 密钥与模型配置",
              tint = primary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "AI设置",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = primary,
            )
          }
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .bounceClick(
              enabled = !busy,
              pressedScale = 0.90f,
              haptic = AppleHapticType.CONFIRM,
              onClick = onOpenAppSettings,
            ),
        ) {
          Icon(
            Icons.Rounded.AutoAwesome,
            contentDescription = "全局偏好设置",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun Welcome(onChoose: (String) -> Unit) {
  val isDark = LocalIsDarkTheme.current
  val colors = MaterialTheme.colorScheme
  val hour = LocalTime.now().hour
  val groups = remember(hour) { presets(hour) }
  var page by remember { mutableIntStateOf(0) }
  val heroShape = RoundedCornerShape(24.dp)

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 0.dp else 6.dp,
        shape = heroShape,
        ambientColor = colors.primary.copy(alpha = 0.12f),
        spotColor = colors.primary.copy(alpha = 0.10f),
      )
      .clip(heroShape)
      .border(
        width = 0.5.dp,
        color = colors.primary.copy(alpha = if (isDark) 0.34f else 0.18f),
        shape = heroShape,
      ),
    shape = heroShape,
    color = colors.surfaceContainerLow,
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to colors.primary.copy(alpha = if (isDark) 0.20f else 0.09f),
              0.8f to Color.Transparent,
            ),
          ),
        )
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = if (isDark) 0.24f else 0.12f)),
        ) {
          Icon(Icons.Rounded.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = when (hour) {
              in 6..10 -> "早上好"
              in 11..13 -> "中午好"
              in 14..17 -> "下午好"
              else -> "晚上好"
            } + "，今天想问点什么？",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "查课表、提通知、排复习、筛食堂均在本机私密计算",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
          )
        }
      }

      AppleHairlineDivider(startIndent = 0.dp, endIndent = 0.dp, alpha = 0.42f)

      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "点选预设卡片，可修改后再发送",
          modifier = Modifier.weight(1f),
          style = MaterialTheme.typography.labelMedium,
          color = colors.onSurfaceVariant,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .clip(CircleShape)
            .bounceClick(
              pressedScale = 0.93f,
              haptic = AppleHapticType.TICK,
              onClick = { page = (page + 1) % groups.size },
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(14.dp), tint = colors.primary)
          Spacer(Modifier.width(4.dp))
          Text("换一组", style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.SemiBold)
        }
      }

      groups[page].forEach { item ->
        val itemShape = RoundedCornerShape(16.dp)
        Surface(
          shape = itemShape,
          color = colors.surfaceContainerHigh.copy(alpha = if (isDark) 0.65f else 0.72f),
          modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .bounceClick(
              pressedScale = 0.98f,
              haptic = AppleHapticType.TAP,
              onClick = { onChoose(item.prompt) },
            ),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(item.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Icon(Icons.Rounded.NorthWest, null, modifier = Modifier.size(16.dp), tint = colors.primary)
          }
        }
      }
    }
  }
}

@Composable
private fun Turn(
  question: String,
  answer: String,
  reasoning: String = "",
  isStreaming: Boolean = false,
) {
  val isDark = LocalIsDarkTheme.current
  val context = LocalContext.current
  val colors = MaterialTheme.colorScheme
  var expandReasoning by remember(isStreaming) { mutableStateOf(isStreaming) }
  var copied by remember { mutableStateOf(false) }

  LaunchedEffect(copied) {
    if (copied) {
      delay(1500)
      copied = false
    }
  }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // User question bubble
    Surface(
      modifier = Modifier
        .align(Alignment.End)
        .padding(start = 36.dp),
      color = colors.primary,
      shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
    ) {
      SelectionContainer {
        Text(
          text = question,
          color = colors.onPrimary,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    // Optional collapsible DeepSeek Thinking card
    if (reasoning.isNotBlank()) {
      val thinkShape = RoundedCornerShape(16.dp)
      Surface(
        shape = thinkShape,
        color = colors.surfaceContainerLow,
        modifier = Modifier
          .fillMaxWidth()
          .border(
            width = 0.5.dp,
            color = colors.outlineVariant.copy(alpha = 0.45f),
            shape = thinkShape,
          ),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .bounceClick(
                pressedScale = 0.99f,
                haptic = AppleHapticType.TICK,
                onClick = { expandReasoning = !expandReasoning },
              )
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.Psychology,
              contentDescription = null,
              tint = colors.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (isStreaming && answer.isEmpty()) "正在深度思考..." else "深度思考过程（${reasoning.length} 字）",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = colors.primary,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = if (expandReasoning) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = colors.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
          AnimatedVisibility(visible = expandReasoning) {
            Column {
              AppleHairlineDivider(startIndent = 12.dp, endIndent = 12.dp, alpha = 0.35f)
              SelectionContainer {
                Text(
                  text = reasoning,
                  style = MaterialTheme.typography.bodySmall,
                  lineHeight = 19.sp,
                  color = colors.onSurfaceVariant,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }
        }
      }
    }

    // Assistant answer card
    if (answer.isEmpty()) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    } else {
      val ansShape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)
      Surface(
        shape = ansShape,
        color = colors.surfaceContainerLow,
        modifier = Modifier
          .fillMaxWidth()
          .shadow(
            elevation = if (isDark) 0.dp else 3.dp,
            shape = ansShape,
            ambientColor = Color.Black.copy(alpha = 0.05f),
            spotColor = Color.Black.copy(alpha = 0.05f),
          )
          .then(
            if (isDark) {
              Modifier.border(0.5.dp, colors.outlineVariant.copy(alpha = 0.35f), ansShape)
            } else {
              Modifier
            },
          ),
      ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
          MarkdownContent(text = answer)
          if (!isStreaming) {
            Spacer(Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clip(CircleShape)
                  .bounceClick(
                    pressedScale = 0.92f,
                    haptic = AppleHapticType.TICK,
                    onClick = {
                      copyTextToClipboard(context, "AI助手回复", answer)
                      copied = true
                    },
                  )
                  .padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Icon(
                  imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                  contentDescription = "复制回复",
                  tint = if (copied) colors.primary else colors.onSurfaceVariant,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = if (copied) "已复制" else "复制",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (copied) colors.primary else colors.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ChatPane(
  session: Conversation,
  model: String,
  providerLabel: String = "DeepSeek",
  persistChat: Boolean = true,
  enabled: Boolean,
  busy: Boolean,
  info: String,
  partial: String,
  partialReasoning: String,
  onAdd: (DdlItem) -> Boolean,
  settings: () -> Unit,
  onOpenAppSettings: () -> Unit,
  report: (String) -> Unit,
  tools: () -> Unit,
  resetInfo: () -> Unit,
  send: () -> Unit,
  cancel: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val colors = MaterialTheme.colorScheme
  val haptics = rememberAppleHaptics()
  val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val list = rememberLazyListState()
  val history = session.history
  val draft = session.draft
  var reading by remember { mutableStateOf(false) }
  val doc = session.attachment
  val match = remember(draft) { suggestedSkill(draft) }
  var confirm by remember { mutableStateOf(false) }

  if (confirm) {
    AlertDialog(
      onDismissRequest = { confirm = false },
      title = { Text("清空当前对话？", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          if (persistChat) {
            "本机加密保存的对话历史与输入框草稿将一并彻底清除（可节省后续追问 Token 费用）。"
          } else {
            "本机内存中的对话记录与输入框草稿将一并清空（可节省后续追问 Token 费用）。"
          },
        )
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.reject()
            session.clear()
            resetInfo()
            confirm = false
          },
        ) {
          Text("清空对话")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirm = false }) { Text("取消") }
      },
    )
  }

  LaunchedEffect(history.size, busy, keyboard) {
    if (busy || history.isNotEmpty()) {
      list.scrollToItem(if (busy) history.size else history.lastIndex)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .imePadding()
      .padding(horizontal = 16.dp)
      .padding(bottom = if (keyboard) 8.dp else LocalBottomNavClearance.current),
  ) {
    Spacer(Modifier.height(6.dp))
    ModeBar(
      tools = false,
      busy = busy || reading,
      onMode = { if (it) tools() },
      onSettings = settings,
      onOpenAppSettings = onOpenAppSettings,
    )

    if (!keyboard || history.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (enabled) "$model · 本机工具已就绪" else "$model · 未配置 API Key",
          modifier = Modifier.weight(1f),
          style = MaterialTheme.typography.labelMedium,
          color = if (enabled) colors.primary else colors.onSurfaceVariant,
        )
        if (history.isNotEmpty()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(CircleShape)
              .bounceClick(
                enabled = !busy && !reading,
                pressedScale = 0.93f,
                haptic = AppleHapticType.TAP,
                onClick = { confirm = true },
              )
              .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(15.dp), tint = colors.onSurfaceVariant)
            Spacer(Modifier.width(3.dp))
            Text("清空对话", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
          }
        } else if (!enabled) {
          TextButton(onClick = settings, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
            Text("填写 Key", style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      state = list,
      contentPadding = PaddingValues(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      items(history) { turn ->
        val result = turn.local
        if (result == null) {
          Turn(question = turn.question, answer = turn.answer, reasoning = turn.reasoning)
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Turn(
              question = turn.question,
              answer = "**本机已执行 · ${turn.skill?.title}**\n${result.heading}",
              reasoning = turn.reasoning,
            )
            result.rows.forEach { rowText ->
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                modifier = Modifier
                  .fillMaxWidth()
                  .border(
                    width = 0.5.dp,
                    color = colors.outlineVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                  ),
              ) {
                Text(
                  text = rowText,
                  style = MaterialTheme.typography.bodyMedium,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            result.drafts.forEachIndexed { i, d ->
              DraftPanel(d, onAdd, turn.editors[i])
            }
          }
        }
      }

      if (busy) {
        item {
          Turn(
            question = draft,
            answer = partial,
            reasoning = partialReasoning,
            isStreaming = true,
          )
        }
      } else if (doc != null && draft.isEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("附件已就绪，可直接点发送或选用快捷提问：", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            listOf("整理重点和易错点", "从附件提取作业和截止时间，生成待办草稿", "根据材料出三道自测题").forEach { prompt ->
              SuggestionChip(
                onClick = {
                  session.draft = prompt
                  resetInfo()
                },
                label = { Text(prompt) },
              )
            }
          }
        }
      } else if (history.isEmpty() && draft.isEmpty()) {
        item {
          Welcome { chosen ->
            session.draft = chosen
            resetInfo()
          }
        }
      } else if (history.isEmpty()) {
        item {
          Text("已填入预设提问，可直接点发送或补充细节。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
      } else if (draft.isEmpty()) {
        item {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val suggestions = when (history.lastOrNull()?.skill) {
              Skill.SCHEDULE -> history.last().local?.followUpChips().orEmpty()
              Skill.PLAN -> listOf("改成晚上", "缩短到一小时", "分三天安排")
              Skill.FOOD -> listOf("预算降到 12 元", "换成不辣的", "想吃面")
              Skill.TASK, Skill.NOTICE -> listOf("改到明晚九点", "推迟一天")
              Skill.GPA -> listOf("目标改成 3.6", "哪些课程提分最划算？")
              null -> listOf("举个例子", "简单点说", "下一步怎么做？")
            }
            suggestions.forEach { q ->
              SuggestionChip(
                onClick = {
                  session.draft = q
                  resetInfo()
                },
                label = { Text(q) },
              )
            }
          }
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (reading) {
        Text("正在本机解析附件文字…", style = MaterialTheme.typography.labelSmall, color = colors.primary)
      }
      if (doc != null) {
        AttachmentBar(doc, busy || reading) {
          session.attachment = null
          resetInfo()
        }
      }
      if (info.isNotEmpty()) {
        Text(info, color = colors.error, style = MaterialTheme.typography.bodySmall)
      }
      if (match != null && !busy) {
        Text(
          text = "直接发送即可自动调用本机「${match.title}」工具",
          style = MaterialTheme.typography.labelSmall,
          color = colors.primary,
        )
      }

      // Elevated Liquid Glass Composer Strip
      LiquidGlassSurface(
        shape = RoundedCornerShape(26.dp),
        elevation = if (isDark) 14.dp else 10.dp,
        blurRadius = 18.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AttachmentButton(session, busy, reading, { reading = it }, report)
          OutlinedTextField(
            value = if (busy) "" else draft,
            onValueChange = {
              session.draft = it.take(5000)
              resetInfo()
            },
            modifier = Modifier.weight(1f),
            enabled = !busy,
            maxLines = if (keyboard) 3 else 5,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = colors.primary.copy(alpha = 0.45f),
              unfocusedBorderColor = Color.Transparent,
              disabledBorderColor = Color.Transparent,
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
            ),
            placeholder = {
              Text(
                text = when {
                  busy -> "正在生成回答…"
                  doc != null -> "提问附件或直接点发送"
                  history.isEmpty() -> "问课表、提通知、聊学习…"
                  else -> "继续追问（如：那后天呢？）"
                },
                style = MaterialTheme.typography.bodyMedium,
              )
            },
          )
          val canTrigger = !reading && (busy || !enabled || draft.isNotBlank() || doc != null)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(
                if (canTrigger) colors.primary else colors.surfaceContainerHighest,
              )
              .bounceClick(
                enabled = canTrigger,
                pressedScale = 0.90f,
                haptic = AppleHapticType.CONFIRM,
                onClick = if (busy) cancel else if (enabled) send else settings,
              ),
          ) {
            when {
              busy -> Icon(Icons.Rounded.Stop, "停止回答", tint = colors.onPrimary, modifier = Modifier.size(20.dp))
              !enabled -> Icon(Icons.Rounded.Key, "配置密钥", tint = colors.onPrimary, modifier = Modifier.size(19.dp))
              else -> Icon(Icons.Rounded.ArrowUpward, "发送", tint = colors.onPrimary, modifier = Modifier.size(20.dp))
            }
          }
        }
      }

      if (!keyboard) {
        Text(
          text = "由个人 $providerLabel Key 直连驱动 · 课表与成绩仅在本机运算不上传",
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          style = MaterialTheme.typography.labelSmall,
          color = colors.onSurfaceVariant,
        )
      }
    }
  }
}
