package edu.zzu.campushelper

import edu.zzu.campushelper.ai.AiEndpointConfig
import edu.zzu.campushelper.ai.AiProviderPreset
import edu.zzu.campushelper.ai.AssistantLogic
import edu.zzu.campushelper.ai.ChatHistoryStore
import edu.zzu.campushelper.ai.DeepSeek
import edu.zzu.campushelper.ai.Exchange
import edu.zzu.campushelper.ai.IntentData
import edu.zzu.campushelper.ai.Skill
import edu.zzu.campushelper.ai.looksLikeKey
import edu.zzu.campushelper.ai.resolveChatCompletionsUrl
import edu.zzu.campushelper.ai.validCustomKey
import edu.zzu.campushelper.core.AppLog
import edu.zzu.campushelper.data.CampusIcsExporter
import edu.zzu.campushelper.data.CampusLocalStore
import edu.zzu.campushelper.data.ZzuPortalImporter
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.ZzuScheduleMeta
import edu.zzu.campushelper.reminder.CampusReminderScheduler
import edu.zzu.campushelper.ui.CampusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class P0AndExamFeaturesTest {

  @Test
  fun appLogSanitizesSecretsAndPersonalIdentifiers() {
    val raw = """
      Authorization: Bearer abcdef1234567890
      key=sk-1234567890abcdef1234
      Cookie: JSESSIONID=xyz987654321
      jwt=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTYifQ.signaturePart123
      student=202401020304 phone=13812345678
    """.trimIndent()

    val safe = AppLog.sanitize(raw)
    assertFalse(safe.contains("abcdef1234567890"))
    assertFalse(safe.contains("1234567890abcdef1234"))
    assertFalse(safe.contains("JSESSIONID=xyz987654321"))
    assertFalse(safe.contains("eyJhbGciOiJIUzI1NiJ9"))
    assertFalse(safe.contains("202401020304"))
    assertFalse(safe.contains("13812345678"))
    assertTrue(safe.contains("[REDACTED]"))
    assertTrue(safe.contains("[JWT_REDACTED]"))
    assertTrue(safe.contains("[STUDENT_ID]"))
    assertTrue(safe.contains("[PHONE]"))
  }

  @Test
  fun exactTimeToGridPositionDoesNotSnapToCoarsePeriods() {
    // Period 5 is 14:00-14:50 (index 4..5), so 14:30 is 4 + 30/50 = 4.6
    val startPos = ZzuScheduleMeta.timeToGridPosition(LocalTime.of(14, 30), maxPeriods = 10)
    // Period 7 is 16:10-17:00 (index 6..7), so 16:30 is 6 + 20/50 = 6.4
    val endPos = ZzuScheduleMeta.timeToGridPosition(LocalTime.of(16, 30), maxPeriods = 10)
    assertEquals(4.6f, startPos, 0.01f)
    assertEquals(6.4f, endPos, 0.01f)
    // 14:30-16:30 spans 1.8 rows rather than 3 full periods
    assertEquals(1.8f, endPos - startPos, 0.02f)
  }

  @Test
  fun maxDisplayWeekAutoExtendsToFinalExamWeek() {
    val semesterStart = "2026-09-07" // Week 1 Monday
    val courses = listOf(
      CourseItem(
        id = "c1",
        name = "计算机网络",
        teacher = "林教授",
        location = "南核 3-204",
        dayOfWeek = 1,
        startPeriod = 1,
        endPeriod = 2,
        weeksLabel = "1-18周",
        activeWeeks = (1..18).toList(),
      ),
    )
    // Week 20 Tuesday (19 weeks + 1 day after 2026-09-07)
    val examDate = LocalDate.of(2026, 9, 7).plusWeeks(19).plusDays(1)
    val exam = ExamItem(
      id = "e1",
      courseName = "计算机网络期末考",
      dateIso = examDate.toString(),
      startTime = "14:30",
      endTime = "16:30",
      location = "南核 3-201",
      seatNumber = "18号",
    )
    assertEquals(20, ZzuScheduleMeta.weekOfDate(semesterStart, examDate))
    assertEquals(20, ZzuScheduleMeta.maxDisplayWeek(courses, listOf(exam), semesterStart))
  }

  @Test
  fun examReminderSchedulesEveAndOneHourTriggers() {
    val exam = ExamItem(
      id = "e1",
      courseName = "操作系统",
      dateIso = "2027-01-10",
      startTime = "14:30",
      endTime = "16:30",
      location = "中核 1-302",
      seatNumber = "07号",
    )
    val state = CampusDataState(exams = listOf(exam))

    // Day before at 18:00 -> next trigger should be eve 20:00
    val eveTrigger = CampusReminderScheduler.findNextExamTrigger(
      state = state,
      now = LocalDateTime.of(2027, 1, 9, 18, 0),
    )
    assertNotNull(eveTrigger)
    assertTrue(eveTrigger!!.isDayBeforeEve)
    assertEquals(LocalDateTime.of(2027, 1, 9, 20, 0), eveTrigger.remindAt)

    // Exam morning at 10:00 -> next trigger should be 13:30 (1h before 14:30)
    val oneHourTrigger = CampusReminderScheduler.findNextExamTrigger(
      state = state,
      now = LocalDateTime.of(2027, 1, 10, 10, 0),
    )
    assertNotNull(oneHourTrigger)
    assertFalse(oneHourTrigger!!.isDayBeforeEve)
    assertEquals(LocalDateTime.of(2027, 1, 10, 13, 30), oneHourTrigger.remindAt)
  }

  @Test
  fun examBackupRoundTripAndAiScheduleInclusion() {
    val exam = ExamItem(
      id = "e1",
      courseName = "机器学习",
      dateIso = "2026-12-16",
      startTime = "14:30",
      endTime = "16:30",
      location = "信息工程学院楼 402",
      seatNumber = "12号",
    )
    val original = CampusDataState(
      semesterStartDateIso = "2026-09-07",
      exams = listOf(exam),
    )
    val encoded = CampusLocalStore.encodeBackupJson(original)
    val restored = CampusLocalStore.decodeBackupJson(encoded).getOrThrow()
    assertEquals(1, restored.exams.size)
    assertEquals("机器学习", restored.exams.first().courseName)
    assertEquals("12号", restored.exams.first().seatNumber)

    val answer = AssistantLogic.answer(
      skill = Skill.SCHEDULE,
      d = IntentData(date = "2026-12-16", days = 1),
      s = restored,
      now = LocalDateTime.of(2026, 12, 15, 10, 0),
    )
    assertTrue(answer.rows.any { it.contains("机器学习") && it.contains("14:30") && it.contains("座位 12号") })
  }

  @Test
  fun customAiProviderUrlNormalizationAndPayloadCompatibility() {
    assertEquals(
      "https://api.openai.com/v1/chat/completions",
      resolveChatCompletionsUrl("https://api.openai.com/v1/"),
    )
    assertEquals(
      "https://proxy.example.com/v1/chat/completions",
      resolveChatCompletionsUrl("https://proxy.example.com/v1/chat/completions"),
    )
    assertTrue(runCatching { resolveChatCompletionsUrl("http://insecure.example.com/v1") }.isFailure)

    assertTrue(validCustomKey("gsk_custom_provider_token_123456"))
    assertFalse(validCustomKey("short"))
    assertFalse(validCustomKey("has space in token"))

    val customCfg = AiEndpointConfig(
      preset = AiProviderPreset.CUSTOM,
      baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
      customModel = "qwen-plus",
      sendThinkingParam = false,
    )
    assertTrue(customCfg.isEndpointValid())
    assertEquals("自定义接口 · qwen-plus", customCfg.displayLabel(pro = false, hasPhoto = false))

    val payload = DeepSeek.payload(
      prompt = "测试",
      input = "你好",
      thinking = false,
      stream = false,
      modelOverride = customCfg.resolvedModel(pro = false, hasPhoto = false),
      includeThinkingParam = customCfg.sendThinkingParam,
    )
    assertTrue(payload.contains("\"model\":\"qwen-plus\""))
    assertFalse(payload.contains("\"thinking\""))
  }

  @Test
  fun chatHistoryStoreSanitizesSecretsAndCapsTurns() {
    val turns = (1..60).map { idx ->
      Exchange(
        question = "问题$idx sk-secretKey1234567890",
        answer = "回答$idx 联系 13812345678",
        reasoning = "思考$idx",
      )
    }
    val encoded = ChatHistoryStore.encodeExchanges(turns)
    assertFalse(encoded.contains("secretKey1234567890"))
    assertFalse(encoded.contains("13812345678"))
    val decoded = ChatHistoryStore.decodeExchanges(encoded)
    assertEquals(ChatHistoryStore.MAX_SAVED_TURNS, decoded.size)
    assertTrue(decoded.first().question.startsWith("问题11"))
    assertTrue(decoded.last().question.startsWith("问题60"))
  }

  @Test
  fun portalExamImporterParsesTextAndHtmlTables() {
    val text = """
      计算机网络  2027-01-06  14:30-16:30  南核心教学楼3-201  18号  闭卷
      操作系统原理 | 2027/01/08 08:30~10:30 | 中核1-302 | 座位07
      <tr><td>高等数学</td><td>2027年1月10日 09:00-11:00</td><td>北核2-105</td><td>座号23</td></tr>
    """.trimIndent()
    val parsed = ZzuPortalImporter.parseExamsFromTextOrHtml(text)
    assertEquals(3, parsed.size)
    assertEquals("计算机网络", parsed[0].courseName)
    assertEquals("2027-01-06", parsed[0].dateIso)
    assertEquals("14:30", parsed[0].startTime)
    assertEquals("16:30", parsed[0].endTime)
    assertEquals("18号", parsed[0].seatNumber)

    assertEquals("操作系统原理", parsed[1].courseName)
    assertEquals("2027-01-08", parsed[1].dateIso)
    assertEquals("07", parsed[1].seatNumber)

    assertEquals("高等数学", parsed[2].courseName)
    assertEquals("2027-01-10", parsed[2].dateIso)
    assertEquals("23", parsed[2].seatNumber)
  }

  @Test
  fun auditFixesCoverProviderKeysQueryUrlsFallbackWeeksAndIcsExams() {
    // 1. Third-party provider keys redacted & blocked from accidental chat send
    val geminiKey = "AIzaSyD1234567890abcdefGHIJKLMN"
    val groqKey = "gsk_1234567890abcdefghijklmn"
    val ghKey = "github_pat_1234567890abcdefghijklmnop"
    assertTrue(looksLikeKey("帮我看看 $geminiKey"))
    assertTrue(looksLikeKey("key=$groqKey"))
    assertTrue(looksLikeKey(ghKey))
    val sanitized = AppLog.sanitize("gemini=$geminiKey groq=$groqKey gh=$ghKey")
    assertFalse(sanitized.contains("SyD1234567890"))
    assertFalse(sanitized.contains("1234567890abcdefghijklmn"))

    // 2. Query-string URL resolution & plain pingPayload without json_object/tools
    assertEquals(
      "https://example.openai.azure.com/openai/deployments/gpt-4o/chat/completions?api-version=2024-08-01-preview",
      resolveChatCompletionsUrl("https://example.openai.azure.com/openai/deployments/gpt-4o?api-version=2024-08-01-preview"),
    )
    assertEquals(
      "https://example.openai.azure.com/openai/deployments/gpt-4o/chat/completions?api-version=2024-08-01-preview",
      resolveChatCompletionsUrl("https://example.openai.azure.com/openai/deployments/gpt-4o/chat/completions?api-version=2024-08-01-preview"),
    )
    val ping = DeepSeek.pingPayload(model = "deepseek-reasoner", includeThinkingParam = false)
    assertFalse(ping.contains("response_format"))
    assertFalse(ping.contains("tools"))
    assertTrue(ping.contains("\"model\":\"deepseek-reasoner\""))

    // 3. Flexible time parsing, invalid date rejection & evening exam maxDisplayPeriod
    val flexExam = ExamItem(
      id = "e_evening",
      courseName = "形势与政策",
      dateIso = "2027-01-09",
      startTime = "8:30",
      endTime = "21：15",
      location = "南核 1-102",
      seatNumber = "05号",
    )
    assertEquals(LocalTime.of(8, 30), flexExam.parsedStartTime())
    assertEquals(LocalTime.of(21, 15), flexExam.parsedEndTime())
    assertEquals(11, ZzuScheduleMeta.maxDisplayPeriod(emptyList(), listOf(flexExam)))
    assertTrue(
      ZzuPortalImporter.parseExamsFromTextOrHtml("错误日期课  2027-02-31  14：30-16：30  南核101").isEmpty(),
    )
    assertEquals(
      1,
      ZzuPortalImporter.parseExamsFromTextOrHtml("离散数学  2027-01-09  8：30-10：30  南核101").size,
    )

    // 4. Fallback week dates when semesterStartDateIso is unconfigured & ViewModel auto-anchor
    val today = LocalDate.of(2026, 12, 25) // Friday of week 15
    val examWeek19Sat = LocalDate.of(2027, 1, 23) // Saturday 4 weeks later -> week 19
    assertEquals(19, ZzuScheduleMeta.weekOfDate("", examWeek19Sat, fallbackCurrentWeek = 15, today = today))
    val week19Dates = ZzuScheduleMeta.weekDatesOrFallback("", week = 19, anchorCurrentWeek = 15, today = today)
    assertTrue(examWeek19Sat in week19Dates)
    val vm = CampusViewModel(store = null, initialState = CampusDataState(currentWeek = 15, semesterStartDateIso = ""))
    vm.upsertExam(flexExam)
    assertTrue(vm.state.value.semesterStartDateIso.isNotBlank())

    // 5. Same-day multiple exams both trigger evening reminder
    val morningExam = ExamItem("m1", "高数", "2027-01-10", "08:30", "10:30", "南核201")
    val afternoonExam = ExamItem("m2", "线代", "2027-01-10", "14:30", "16:30", "南核202")
    val dueEve = CampusReminderScheduler.resolveDueExamReminders(
      state = CampusDataState(exams = listOf(morningExam, afternoonExam)),
      now = LocalDateTime.of(2027, 1, 9, 20, 1),
    )
    assertEquals(2, dueEve.size)

    // 6. ICS export includes exams
    val ics = CampusIcsExporter.exportScheduleAndDdlsToIcs(
      CampusDataState(semesterStartDateIso = "2026-09-07", exams = listOf(flexExam)),
    )
    assertTrue(ics.contains("UID:zzucampus-exam-e_evening@zzu.edu.cn"))
    assertTrue(ics.contains("SUMMARY:[考试] 形势与政策"))
    assertTrue(ics.contains("TRIGGER:-PT1H"))
  }
}
