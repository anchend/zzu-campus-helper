package edu.zzu.campushelper.ai

import edu.zzu.campushelper.model.CampusDataState
import java.time.LocalDateTime

private val ordinal = Regex(
  """第([一二两三四五六七八九十]|[0-9]{1,2})(?:门|节|个|条|堂)(?:课)?|最后一(?:门|节|个|条|堂)(?:课)?|first|second|third|last""",
)
private val question = Regex(
  """(?:请问|那|帮我看看)?(?:上面|刚才|其中)?(?:@|这门课|它)?(?:在|是|的|要|会|从)*(?:几点(?:钟)?(?:下课|结束|开始|上课)?|什么时候(?:结束|下课|开始|上课)|在哪(?:里|儿)?(?:上课|上)?|哪[个间栋]教室|教室|地点|上课地点|是什么课|什么课|呢)""",
)
private val english = Regex(
  """(?:when does (?:the )?(?:@|it)(?: one| class)? (?:end|start)|where is (?:the )?(?:@|it)(?: one| class)?)""",
)

// Only resolve unambiguous references to the last schedule. No local row goes into messages.
fun Answer.scheduleFollowUp(text: String, now: LocalDateTime, state: CampusDataState): Answer? {
  val previous = query ?: return null
  val q = text.trim().lowercase().trimEnd('?', '？', '。', '!', '！', '.', '啊', '呀')
  val refined = when (q) {
    "那后天呢", "后天呢", "那后天", "后天" -> previous.copy(date = now.toLocalDate().plusDays(2).toString(), days = 1)
    "那明天呢", "明天呢", "那明天", "明天" -> previous.copy(date = now.toLocalDate().plusDays(1).toString(), days = 1)
    "只看下午的课", "下午呢", "只看下午" -> previous.copy(from = "12:00", until = "18:00")
    "只看上午的课", "上午呢", "只看上午" -> previous.copy(from = "00:00", until = "12:00")
    "全天呢", "看全天" -> previous.copy(from = "", until = "")
    else -> null
  }
  if (refined != null) return AssistantLogic.answer(Skill.SCHEDULE, refined, state, now)
  val normalized = ordinal.replace(q, "@")
  if (!question.matches(normalized) && !english.matches(normalized) && normalized != "@") return null
  val match = ordinal.find(q)
  val index = when (match?.value) {
    null -> selected ?: if (classes.size == 1) 0 else return copy(heading = "想问哪一门课？请告诉我序号。", rows = emptyList())
    "first" -> 0
    "second" -> 1
    "third" -> 2
    "last" -> classes.lastIndex
    else -> if (match.value.startsWith("最后")) {
      classes.lastIndex
    } else {
      val n = match.groupValues[1].replace("两", "二")
      n.toIntOrNull()?.minus(1) ?: "一二三四五六七八九十".indexOf(n)
    }
  }
  val hit = classes.getOrNull(index)
    ?: return copy(heading = "上次找到 ${classes.size} 门课，没有对应的序号。", rows = emptyList(), selected = null)
  val place = hit.place.ifBlank { "课表未填写教室" }
  val heading = when {
    Regex("下课|结束|end$").containsMatchIn(q) -> "${hit.until} 下课"
    Regex("开始|几点上课|start$").containsMatchIn(q) -> "${hit.from} 上课"
    Regex("哪|地点|教室|where").containsMatchIn(q) -> place
    else -> "${hit.from}–${hit.until}  ${hit.name}"
  }
  return copy(
    heading = heading,
    rows = listOf("${hit.date} · ${hit.name}\n${hit.from}–${hit.until}  $place"),
    selected = index,
  )
}

fun Answer.followUpChips(): List<String> = buildList {
  if (classes.isNotEmpty()) {
    add(if (classes.size == 1 || selected != null) "在哪上课？" else "第一门在哪上课？")
    add(if (classes.size == 1 || selected != null) "几点下课？" else "第二门几点结束？")
  }
  add("那后天呢？")
  add(if (query?.from == "12:00") "看全天" else "只看下午的课")
}
