package edu.zzu.campushelper.ai

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

private const val MAX_OCR_PDF_PAGES = 10

fun readAttachment(resolver: ContentResolver, uri: Uri): Attachment {
  if (uri.scheme != "content") throw AssistantIssue("请从系统文件选择器打开。")
  val mime = resolver.getType(uri).orEmpty()
  val name = resolver.query(
    uri,
    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
    null,
    null,
    null,
  )?.use { cursor ->
    if (!cursor.moveToFirst()) return@use null
    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
    if (sizeIdx >= 0 && cursor.getLong(sizeIdx) > FILE_LIMIT) {
      throw AssistantIssue("请选择 10 MB 以内的文件。")
    }
    cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      .takeIf { it >= 0 }
      ?.let { cursor.getString(it) }
  }?.substringAfterLast('/')?.takeLast(120) ?: "附件"

  val ext = name.substringAfterLast('.', "").lowercase()
  if (ext == "pdf" || mime == "application/pdf") {
    val fd = resolver.openFileDescriptor(uri, "r")
      ?: throw AssistantIssue("请先将 PDF 下载到手机本机。")
    fd.use { pfd ->
      if (pfd.statSize !in 1L..FILE_LIMIT.toLong()) {
        throw AssistantIssue("请选择本机 10 MB 以内的 PDF 文件。")
      }
      PdfRenderer(pfd).use { pdf ->
        val out = StringBuilder()
        var pageIndex = 0
        var emptyPages = 0
        var ocrUsedPages = 0
        val maxPages = if (Build.VERSION.SDK_INT >= 35) 100 else MAX_OCR_PDF_PAGES
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
          while (pageIndex < pdf.pageCount && pageIndex < maxPages && out.length < TEXT_LIMIT) {
            val displayPageNum = pageIndex + 1
            pdf.openPage(pageIndex++).use { page ->
              var content = if (Build.VERSION.SDK_INT >= 35) {
                page.textContents.joinToString("\n") { part -> part.text }.trim()
              } else {
                ""
              }
              if (content.isBlank() && ocrUsedPages < MAX_OCR_PDF_PAGES) {
                content = ocrPdfPage(page, recognizer)
                if (content.isNotBlank()) ocrUsedPages++
              }
              if (content.isBlank()) {
                emptyPages++
              } else {
                out.appendLine("第 $displayPageNum 页").appendLine(content)
              }
            }
          }
        } finally {
          recognizer.close()
        }
        val warning = buildString {
          if (pageIndex < pdf.pageCount) append("仅读取前 $pageIndex 页。")
          if (ocrUsedPages > 0) append("已通过本机离线 OCR 识别 $ocrUsedPages 页。")
          if (emptyPages > 0) append("${emptyPages} 页未识别出文字。")
        }
        return prepareDocument(name, out.toString(), warning)
      }
    }
  }

  val bytes = resolver.openInputStream(uri)?.use { it.readLimited(FILE_LIMIT) }
    ?: throw AssistantIssue("无法读取文件。")
  if (mime.startsWith("image/") || ext in listOf("png", "jpg", "jpeg", "webp", "heic", "heif")) {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
      ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
        val max = maxOf(info.size.width, info.size.height)
        if (max > 2048) {
          decoder.setTargetSize(
            maxOf(1, info.size.width * 2048 / max),
            maxOf(1, info.size.height * 2048 / max),
          )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
      }
    } else {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
      opts.inJustDecodeBounds = false
      while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 2048) {
        opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
      }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        ?: throw AssistantIssue("无法打开图片。")
    }
    return try {
      val compressed = ByteArrayOutputStream()
      check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, compressed))
      val ocr = runCatching {
        val client = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
          Tasks.await(client.process(InputImage.fromBitmap(bitmap, 0))).text
        } finally {
          client.close()
        }
      }.getOrDefault("")
      Attachment(
        name = name,
        text = ocr.take(TEXT_LIMIT),
        warning = if (ocr.length > TEXT_LIMIT) "仅保留前 $TEXT_LIMIT 字。" else "",
        photo = compressed.toByteArray(),
      )
    } finally {
      bitmap.recycle()
    }
  }
  return prepareDocument(name, extractText(ext, bytes))
}

private fun ocrPdfPage(
  page: PdfRenderer.Page,
  recognizer: com.google.mlkit.vision.text.TextRecognizer,
): String = runCatching {
  val rawW = page.width.coerceAtLeast(1)
  val rawH = page.height.coerceAtLeast(1)
  val scale = (1600f / maxOf(rawW, rawH)).coerceIn(1f, 2.5f)
  val targetW = (rawW * scale).toInt().coerceIn(64, 2200)
  val targetH = (rawH * scale).toInt().coerceIn(64, 2200)
  val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
  try {
    Canvas(bmp).drawColor(Color.WHITE)
    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0))).text.trim()
  } finally {
    bmp.recycle()
  }
}.getOrDefault("")
