package edu.zzu.campushelper.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolTest {
  private fun reply(name: String, args: String, stream: Boolean = false, index: Int = 0) = buildJsonObject {
    putJsonArray("choices") {
      addJsonObject {
        putJsonObject(if (stream) "delta" else "message") {
          putJsonArray("tool_calls") {
            addJsonObject {
              put("index", index)
              putJsonObject("function") {
                put("name", name)
                put("arguments", args)
              }
            }
          }
        }
      }
    }
  }.toString()

  @Test
  fun flatSingleTask() {
    val tool = ToolCall()
    DeepSeek.content(reply("TASK", """{"title":"提交 TEST","date":"2026-12-21","time":"21:00"}"""), false, tool)
    val draft = tool.resolve(emptySet())!!.second.tasks.single()
    assertTrue(draft.valid())
    assertEquals("21:00", draft.time)
    assertEquals("提交 TEST", draft.title)
    assertTrue("\"required\":[\"title\",\"date\",\"time\"]" in Skill.TASK.functionSchema().toString())
  }

  @Test
  fun proIsOptIn() {
    assertTrue("deepseek-flash" in DeepSeek.payload("说明", "测试", false, false))
    assertTrue("deepseek-v4-pro" in DeepSeek.payload("说明", "测试", false, false, pro = true))
  }

  @Test
  fun streamReassemblesBeforeExecuting() {
    val tool = ToolCall()
    DeepSeek.content(reply("SCHEDULE", "{\"date\":", true), true, tool)
    DeepSeek.content(reply("", "\"2026-12-21\"}", true), true, tool)
    val (skill, data) = tool.resolve(setOf("courses"))!!
    assertEquals(Skill.SCHEDULE, skill)
    assertEquals("2026-12-21", data.date)
  }

  @Test
  fun gatedBeforeLocalAccess() {
    for (skill in listOf(Skill.SCHEDULE, Skill.PLAN, Skill.GPA, Skill.FOOD)) {
      val tool = ToolCall()
      DeepSeek.content(reply(skill.name, "{}"), false, tool)
      assertThrows(AssistantIssue::class.java) { tool.resolve(emptySet()) }
    }
  }

  @Test
  fun rejectUnknownOrMultipleFunctions() {
    val tool = ToolCall()
    DeepSeek.content(reply("DELETE", "{}"), false, tool)
    assertThrows(AssistantIssue::class.java) { tool.resolve(emptySet()) }
    assertThrows(AssistantIssue::class.java) { DeepSeek.content(reply("TASK", "{}", true, 1), true, ToolCall()) }
  }

  @Test
  fun plainAnswerAndTaskDraft() {
    val tool = ToolCall()
    assertEquals("你好", DeepSeek.content("""{"choices":[{"message":{"content":"你好"}}]}""", false, tool))
    assertNull(tool.resolve(emptySet()))
    DeepSeek.content(reply("TASK", """{"tasks":[{"title":"提交报告"}]}"""), false, tool)
    assertFalse(tool.resolve(emptySet())!!.second.tasks.single().valid())
  }

  @Test
  fun historyNeverIncludesLocalRowsOrDrafts() {
    val local = Answer("私密标题", listOf("私密课表"), listOf(Draft(title = "私密草稿")))
    val body = DeepSeek.payload("说明", "那后天呢", false, false, listOf(Exchange("明天有课吗", "已本机查询", local, Skill.SCHEDULE)))
    assertFalse("私密" in body)
    assertTrue("明天有课吗" in body)
    assertEquals(6, Json.parseToJsonElement(body).jsonObject.getValue("tools").jsonArray.size)
    assertFalse("tools" in DeepSeek.payload("说明", "解析", false, false))
  }
}
