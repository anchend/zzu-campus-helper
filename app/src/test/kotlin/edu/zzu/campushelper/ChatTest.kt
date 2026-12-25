package edu.zzu.campushelper.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTest {
  private val history = (1..8).map { Exchange("问题$it", "答案$it") }

  @Test
  fun chatPreservesRolesAndOrder() {
    val data = Json.parseToJsonElement(DeepSeek.payload("说明", "追问", false, true, history)).jsonObject
    assertFalse("response_format" in data)
    val messages = data.getValue("messages").jsonArray
    assertEquals(14, messages.size)
    assertEquals(
      listOf("system", "user", "assistant", "user"),
      messages.take(4).map { it.jsonObject.getValue("role").jsonPrimitive.content },
    )
    assertEquals("问题3", messages[1].jsonObject.getValue("content").jsonPrimitive.content)
    assertEquals("追问", messages.last().jsonObject.getValue("content").jsonPrimitive.content)
  }

  @Test
  fun toolsKeepJsonAndChatStartsInText() {
    val tools = DeepSeek.payload("说明", "问题", false, false)
    assertTrue("json_object" in tools)
    assertFalse("response_format" in DeepSeek.payload("说明", "问题", false, false, emptyList()))
  }

  @Test
  fun contextRetainsWholeRecentTurns() {
    assertEquals(history.takeLast(6), recentExchanges(history))
    val last = Exchange("问题", "好".repeat(11998))
    assertEquals(listOf(last), recentExchanges(history + last))
  }

  @Test
  fun routerOnlySuggestsRelevantTools() {
    assertEquals(Skill.SCHEDULE, suggestedSkill("明天下午有什么课？"))
    assertEquals(Skill.PLAN, suggestedSkill("结合课表安排复习"))
    assertEquals(Skill.TASK, suggestedSkill("提醒我晚上查课表"))
    assertEquals(Skill.GPA, suggestedSkill("算一下gpa"))
    assertEquals(Skill.NOTICE, suggestedSkill("各位同学请注意"))
    assertEquals(Skill.FOOD, suggestedSkill("中午吃啥"))
    assertNull(suggestedSkill("解释一下递归"))
  }

  @Test
  fun presetsAdaptAndSecretsAreBlocked() {
    assertEquals(4, listOf(7, 12, 19, 23).map { presets(it).first().first() }.distinct().size)
    assertEquals(9, presets(8).flatten().distinct().size)
    assertTrue(looksLikeKey("请查看 sk-" + "a".repeat(30)))
    assertFalse(looksLikeKey("解释一下 sk- 前缀"))
  }
}
