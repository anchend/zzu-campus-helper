package edu.zzu.campushelper.ai

import edu.zzu.campushelper.model.CampusArea
import edu.zzu.campushelper.model.CampusDataState
import edu.zzu.campushelper.model.CanteenSpot
import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.DdlCategory
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.ZzuCampus
import edu.zzu.campushelper.ui.CampusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class AssistantTest {
  private val clock = LocalDateTime.parse("2026-12-20T14:20")
  private val course = CourseItem("1", "大学物理", "南2", dayOfWeek = 1, startPeriod = 1, endPeriod = 2, activeWeeks = listOf(2))
  private val s = CampusDataState(semesterStartDateIso = "2026-12-14", courses = listOf(course))

  private fun run(skill: Skill, json: String, state: CampusDataState = s) =
    AssistantLogic.answer(skill, interpret(json), state, clock)

  @Test
  fun localOrdinalAndTimeFollowUps() {
    val day = clock.toLocalDate().plusDays(2)
    val hits = listOf("14:00", "16:10").mapIndexed { i, t ->
      ClassHit(day, LocalTime.parse(t), LocalTime.parse(if (i == 0) "15:50" else "18:00"), "科目$i", "教室$i")
    }
    val base = Answer("课表", classes = hits, query = IntentData(date = "2026-12-21", from = "12:00", until = "18:00"))
    fun follow(q: String) = base.scheduleFollowUp(q, clock, s)
    assertEquals("18:00 下课", follow("When does the second one end")!!.heading)
    assertEquals("18:00 下课", follow("第二门几点结束？")!!.heading)
    assertEquals("教室1", follow("第二门几点结束？")!!.scheduleFollowUp("在哪上课？", clock, s)!!.heading)
    assertTrue("没有对应" in follow("第三门呢")!!.heading)
    assertNull(follow("第二门课怎么复习？"))
    assertEquals("12:00", follow("那后天呢？")!!.query!!.from)
    assertEquals(day.toString(), follow("那后天呢？")!!.query!!.date)
    assertFalse("教室1" in DeepSeek.payload("说明", "追问", false, false, listOf(Exchange("问", "本机结果", base, Skill.SCHEDULE))))
  }

  @Test
  fun multipleDraftsNeedReview() {
    val drafts = run(
      Skill.NOTICE,
      """{"tasks":[{"title":"物理","category":"实验","date":"2026-12-23","time":"22:00","note":"学习通"},{"title":"英语"}]}""",
    ).drafts
    assertEquals(2, drafts.size)
    assertFalse(drafts.last().valid())
    assertEquals(DdlCategory.LAB, drafts.first().item().category)
    assertEquals("22:00", drafts.first().item().dueTimeIso)
    assertTrue(drafts.first().item().note.contains("22:00"))
    assertTrue(drafts.first().item().note.contains("学习通"))
    assertFalse(drafts.last().copy(date = "2027-02-29").valid())
    assertFalse(drafts.first().copy(time = "24:00").valid())
  }

  @Test
  fun onlyExplicitAddWritesOnce() {
    val vm = CampusViewModel(null, s)
    val draft = run(Skill.TASK, """{"tasks":[{"title":"期末","date":"2026-12-24","category":"考试"}]}""").drafts.single()
    assertTrue(vm.state.value.ddls.isEmpty())
    assertTrue(vm.addAssistantTask(draft.item()))
    assertFalse(vm.addAssistantTask(draft.item()))
    assertEquals(DdlCategory.EXAM, vm.state.value.ddls.single().category)
  }

  @Test
  fun calendarUsesActualWeekAndHandlesPeriod11To12Safely() {
    val lateCourse = CourseItem("2", "通识晚课", "北核101", dayOfWeek = 1, startPeriod = 11, endPeriod = 12, activeWeeks = listOf(2))
    val stateWithLate = s.copy(courses = listOf(course, lateCourse))
    val answer = run(Skill.SCHEDULE, """{"date":"2026-12-21","days":8}""", stateWithLate)
    assertEquals(2, answer.rows.size)
    assertTrue(answer.rows.first().contains("大学物理"))
    assertTrue(answer.rows.last().contains("通识晚课"))
    assertTrue(run(Skill.SCHEDULE, """{"date":"2026-12-21","from":"12:00","until":"18:00"}""", stateWithLate).rows.isEmpty())
  }

  @Test
  fun planLeavesBufferAndExplainsOverflow() {
    val a = run(
      Skill.PLAN,
      """{"date":"2026-12-21","from":"08:00","until":"11:30","steps":[{"title":"复习","minutes":60},{"title":"错题","minutes":60}]}""",
    )
    assertEquals("11:00", a.drafts.single().time)
    assertTrue(a.drafts.single().note.contains("10:00"))
    assertTrue(a.rows.any { it.contains("时间不足") })
  }

  @Test
  fun gradeGainExcludesElective() {
    val data = s.copy(gpaCourses = listOf(GpaCourse("a", "数学", 3.0, 84), GpaCourse("b", "其他", 10.0, 59, countInGpa = false)))
    val a = run(Skill.GPA, """{"target":3.6}""", data)
    assertTrue(a.rows.any { it.contains("84 → 85") && it.contains("0.500") })
    assertFalse(a.rows.any { it.contains("其他") })
  }

  @Test
  fun foodRespectsCampusPriceAndAvoidance() {
    val x = CanteenSpot("1", "面条", CampusArea.HEYUAN, "牛肉面", 14, "二楼")
    val data = s.copy(
      canteenSpots = listOf(
        x,
        x.copy(name = "辣面"),
        x.copy(name = "贵面", avgPrice = 25),
        x.copy(name = "外地面", area = CampusArea.entries.first { it.campus != ZzuCampus.MAIN }),
      ),
    )
    val a = run(Skill.FOOD, """{"budget":15,"likes":["面"],"avoid":["辣"]}""", data)
    assertEquals(2, a.rows.size)
    assertTrue(a.rows.first().contains("面条"))
  }

  @Test
  fun requestNeverIncludesCampusState() {
    val payload = DeepSeek.payload(Skill.SCHEDULE.prompt(clock), "明天有什么课", false, true)
    assertTrue(payload.contains("deepseek-flash"))
    assertTrue(payload.contains("disabled"))
    assertFalse(payload.contains("大学物理"))
    assertFalse(payload.contains("南2"))
  }

  @Test
  fun responseFormatsReasoningDeltaAndErrors() {
    assertEquals("{}", DeepSeek.content("""{"choices":[{"message":{"content":"{}"}}]}""", false))
    var capturedReasoning = ""
    assertEquals(
      "abc",
      DeepSeek.content(
        """{"choices":[{"delta":{"content":"abc","reasoning_content":"先算周次"}}]}""",
        true,
        onReasoningDelta = { capturedReasoning += it },
      ),
    )
    assertEquals("先算周次", capturedReasoning)
    assertTrue(runCatching { DeepSeek.content("""{"choices":[{"finish_reason":"length"}]}""", true) }.isFailure)
    assertTrue(runCatching { interpret("""{"error":"x"}""") }.isFailure)
    assertTrue(DeepSeek.failure(402).message!!.contains("余额"))
    assertFalse(validKey("sk-abc\n"))
  }
}
