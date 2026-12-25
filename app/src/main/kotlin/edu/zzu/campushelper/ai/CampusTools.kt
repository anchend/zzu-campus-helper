package edu.zzu.campushelper.ai

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

val Skill.permission: String?
  get() = when (this) {
    Skill.SCHEDULE, Skill.PLAN -> "courses"
    Skill.FOOD -> "food"
    Skill.GPA -> "grades"
    else -> null
  }

fun Skill.canUse(options: Set<String>): Boolean = permission == null || permission in options

// Only parameter descriptions leave the device. Local results are rendered locally on device.
fun Skill.functionSchema(): JsonObject = buildJsonObject {
  put("type", "function")
  putJsonObject("function") {
    put("name", name)
    put(
      "description",
      title + "。" + instructions + when (this@functionSchema) {
        Skill.TASK -> "单条提醒填写 title、date、time。例：明晚九点提交报告，title 为提交报告，time 为 21:00。多条请使用 NOTICE。"
        Skill.NOTICE -> "提取到 tasks 数组，每项必须包含 title。"
        else -> ""
      },
    )
    putJsonObject("parameters") {
      put("type", "object")
      putJsonArray("required") {
        when (this@functionSchema) {
          Skill.TASK -> {
            add("title")
            add("date")
            add("time")
          }
          Skill.NOTICE -> add("tasks")
          Skill.SCHEDULE -> add("date")
          Skill.PLAN -> {
            add("date")
            add("steps")
          }
          else -> Unit
        }
      }
      putJsonObject("properties") {
        fun field(key: String, type: String = "string", hint: String = "") {
          putJsonObject(key) {
            put("type", type)
            if (hint.isNotBlank()) put("description", hint)
          }
        }
        when (this@functionSchema) {
          Skill.TASK -> {
            field("title", hint = "要做的事，不能留空")
            field("course")
            field("date", hint = "YYYY-MM-DD，未知留空")
            field("time", hint = "HH:mm，未知留空")
            field("category", hint = "作业/实验/考试/竞赛考证")
            field("note")
          }
          Skill.NOTICE -> putJsonObject("tasks") {
            put("type", "array")
            put("minItems", 1)
            putJsonObject("items") {
              put("type", "object")
              putJsonArray("required") { add("title") }
              putJsonObject("properties") {
                field("title")
                field("course")
                field("date", hint = "YYYY-MM-DD，未知留空")
                field("time", hint = "HH:mm，未知留空")
                field("category", hint = "作业/实验/考试/竞赛考证")
                field("note")
              }
            }
          }
          Skill.SCHEDULE, Skill.PLAN -> {
            field("date", hint = "起始日期 YYYY-MM-DD")
            field("days", "integer")
            field("from", hint = "HH:mm")
            field("until", hint = "HH:mm")
            if (this@functionSchema == Skill.SCHEDULE) {
              field("keyword")
            } else {
              putJsonObject("steps") {
                put("type", "array")
                putJsonObject("items") {
                  put("type", "object")
                  putJsonArray("required") {
                    add("title")
                    add("minutes")
                  }
                  putJsonObject("properties") {
                    field("title")
                    field("minutes", "integer")
                  }
                }
              }
            }
          }
          Skill.GPA -> {
            field("target", "number")
            field("keyword")
            field("tip")
          }
          Skill.FOOD -> {
            field("budget", "integer")
            for (key in listOf("likes", "avoid")) {
              putJsonObject(key) {
                put("type", "array")
                putJsonObject("items") { put("type", "string") }
              }
            }
          }
        }
      }
    }
  }
}

class ToolCall {
  private var name = ""
  private val args = StringBuilder()
  private var seen = false

  fun accept(message: JsonObject) {
    val calls = message["tool_calls"] as? JsonArray ?: return
    for ((idx, element) in calls.withIndex()) {
      val call = element.jsonObject
      if (idx != 0 || (call["index"]?.jsonPrimitive?.intOrNull ?: 0) != 0) {
        throw AssistantIssue("这次涉及多项操作，请分开提问。")
      }
      seen = true
      val fn = call["function"]?.jsonObject ?: continue
      name += fn["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
      args.append(fn["arguments"]?.jsonPrimitive?.contentOrNull.orEmpty())
      if (args.length > 32000 || name.length > 40) {
        throw AssistantIssue("请求过长，请分开提问。")
      }
    }
  }

  fun resolve(options: Set<String>): Pair<Skill, IntentData>? {
    if (!seen) return null
    val skill = Skill.entries.firstOrNull { it.name == name }
      ?: throw AssistantIssue("没有匹配的校园工具，请换个说法。")
    if (!skill.canUse(options)) {
      throw AssistantIssue("请在助手设置中允许「${skill.title}」访问对应本机数据，再重试。")
    }
    val raw = args.toString()
    val parsed = interpret(raw)
    if (skill == Skill.TASK && parsed.tasks.isEmpty()) {
      val draft = aiJson.decodeFromString(Draft.serializer(), raw)
      if (draft.title.isBlank()) throw AssistantIssue("未识别到待办名称，请说明要做的事和截止时间。")
      return skill to IntentData(tasks = listOf(draft))
    }
    return skill to parsed
  }
}
