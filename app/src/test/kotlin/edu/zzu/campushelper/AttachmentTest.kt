package edu.zzu.campushelper.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AttachmentTest {
  private fun archive(vararg parts: Pair<String, String>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
      for ((key, value) in parts) {
        zip.putNextEntry(ZipEntry(key))
        zip.write(value.toByteArray())
        zip.closeEntry()
      }
    }
    return out.toByteArray()
  }

  @Test
  fun extractsOfficeText() {
    val word = """<w:document xmlns:w="urn:w"><w:p><w:t>作业</w:t><w:t>一</w:t></w:p><w:p><w:t>周三</w:t></w:p></w:document>"""
    assertEquals("作业一\n周三", extractText("docx", archive("word/document.xml" to word)))
    val ppt = archive("ppt/slides/slide10.xml" to "<p><t>B</t></p>", "ppt/slides/slide2.xml" to "<p><t>A</t></p>")
    assertEquals("第 2 张幻灯片\nA\n\n第 10 张幻灯片\nB", extractText("pptx", ppt))
  }

  @Test
  fun rejectsMalformedInput() {
    assertThrows(AssistantIssue::class.java) { extractText("docx", archive("word/document.xml" to "<!DOCTYPE doc><doc/>")) }
    assertThrows(AssistantIssue::class.java) { extractText("txt", byteArrayOf(1, 0)) }
    assertThrows(AssistantIssue::class.java) { ByteArray(16).inputStream().readLimited(15) }
    assertThrows(AssistantIssue::class.java) { prepareDocument("空白", "  ") }
  }

  @Test
  fun previewLimitsAndKeyGuard() {
    val doc = prepareDocument("x", "测".repeat(25000))
    assertEquals(TEXT_LIMIT, doc.text.length)
    assertTrue(doc.warning.isNotBlank())
    assertThrows(AssistantIssue::class.java) { attachmentInput("总结", Attachment("a", "sk-" + "x".repeat(24))) }
    assertEquals("通知", extractText("txt", "\uFEFF通知".toByteArray()))
  }

  @Test
  fun onlyReviewedTextSent() {
    val doc = Attachment("隐私文件名", "已编辑")
    val text = attachmentInput("总结", doc)
    assertFalse(text.contains(doc.name))
    assertTrue(text.contains(doc.text))
    val history = listOf(Exchange("总结", "好"))
    assertFalse(DeepSeek.payload("提示", "移除后", false, false, history).contains("已编辑"))
  }

  @Test
  fun photoUsesFlashAndIsRemovedFromFollowUp() {
    val msg = Json.parseToJsonElement(DeepSeek.payload("提示", "图片", false, true, emptyList(), true, byteArrayOf(1, 2, 3))).jsonObject
    assertEquals("deepseek-flash", msg.getValue("model").jsonPrimitive.content)
    val content = msg.getValue("messages").jsonArray.last().jsonObject.getValue("content").jsonArray
    assertEquals("data:image/jpeg;base64,AQID", content.last().jsonObject.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content)
    assertFalse("image_url" in DeepSeek.payload("提示", "下一条", false, true, listOf(Exchange("图片", "好")), true))
  }

  @Test
  fun clearDropsAttachment() {
    val session = Conversation()
    session.attachment = Attachment("a", "test")
    session.clear()
    assertNull(session.attachment)
  }
}
