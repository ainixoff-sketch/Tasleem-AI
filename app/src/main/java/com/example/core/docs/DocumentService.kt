package com.example.core.docs

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.Xml
import com.example.core.i18n.AppLanguage
import com.example.core.model.SupportedDocumentFormats
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

private const val TAG = "DocumentService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_EXTRACTED_CHARS = 160_000
private const val MAX_ZIP_ENTRIES = 500
private const val MAX_ENTRY_BYTES = 8 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

enum class DocumentTask(
  val title: String,
  val defaultPrompt: String,
) {
  SUMMARIZE(
    title = "Summarize",
    defaultPrompt = "Provide a clear executive summary, bulleted key takeaways, and action items strictly grounded in the document.",
  ),
  EXTRACT_TABLES(
    title = "Extract Tables",
    defaultPrompt = "Extract structured tables, metrics, figures, and key entities from the document using clean Markdown tables.",
  ),
  KEY_CLAUSES(
    title = "Key Insights",
    defaultPrompt = "Identify important obligations, dates, definitions, risks, or conclusions directly supported by the document.",
  ),
  QA(
    title = "Ask Document",
    defaultPrompt = "Answer the user's question strictly using evidence from the document. Explicitly note if any requested detail is absent.",
  ),
}

data class ParsedDocument(
  val uriString: String,
  val fileName: String,
  val extension: String,
  val mimeType: String,
  val sizeBytes: Long,
  val extractedText: String,
  val previewSnippet: String,
  val rawPdfBytes: ByteArray? = null,
) {
  val isPdfBinary: Boolean get() = rawPdfBytes != null && extension == "PDF"
}

sealed interface DocumentValidationResult {
  data class Valid(val document: ParsedDocument) : DocumentValidationResult
  data class Invalid(val reason: String) : DocumentValidationResult
}

data class DocumentStreamResult(
  val text: String,
  val modelUsed: String,
)

interface DocumentClient {
  suspend fun streamAnalyzeDocument(
    document: ParsedDocument,
    task: DocumentTask,
    customQuestion: String,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): DocumentStreamResult
}

object DocumentParserHelper {

  val supportedMimeTypes = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/plain",
    "text/csv",
    "text/comma-separated-values",
    "application/csv",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
  )

  suspend fun loadAndValidateDocument(context: Context, uri: Uri): DocumentValidationResult =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val meta = queryMeta(context, uri)
      val fileName = meta.first.ifBlank { "document" }
      val mimeType = resolver.getType(uri).orEmpty().lowercase()
      val ext = resolveExtension(fileName, mimeType)
        ?: return@withContext DocumentValidationResult.Invalid(
          "Unsupported file format ($fileName). Supported formats: PDF, DOCX, TXT, CSV, XLSX, PPTX."
        )

      val spec = SupportedDocumentFormats.firstOrNull { it.extension.equals(ext, ignoreCase = true) }
        ?: return@withContext DocumentValidationResult.Invalid("Unsupported extension .$ext.")
      val maxBytes = spec.maxSizeMb.toLong() * 1024L * 1024L

      if (meta.second > 0L && meta.second > maxBytes) {
        return@withContext DocumentValidationResult.Invalid(
          "$fileName exceeds the ${spec.maxSizeMb} MB limit for .$ext files."
        )
      }

      val bytes = try {
        resolver.openInputStream(uri)?.use { stream ->
          readBoundedBytes(stream, maxBytes)
        } ?: return@withContext DocumentValidationResult.Invalid("Unable to open selected file.")
      } catch (e: FileTooLargeException) {
        return@withContext DocumentValidationResult.Invalid(
          "$fileName exceeds the ${spec.maxSizeMb} MB size limit for .$ext files."
        )
      } catch (e: Exception) {
        Log.e(TAG, "Failed reading file $fileName", e)
        return@withContext DocumentValidationResult.Invalid(
          e.localizedMessage ?: "Failed to read selected file."
        )
      }

      if (bytes.isEmpty()) {
        return@withContext DocumentValidationResult.Invalid("Selected file is empty (0 bytes).")
      }

      return@withContext when (ext) {
        "PDF" -> parsePdfDocument(uri.toString(), fileName, mimeType, bytes)
        "TXT" -> parsePlainText(uri.toString(), fileName, ext, mimeType, bytes)
        "CSV" -> parseCsvText(uri.toString(), fileName, mimeType, bytes)
        "DOCX" -> parseDocxBytes(uri.toString(), fileName, mimeType, bytes)
        "XLSX" -> parseXlsxBytes(uri.toString(), fileName, mimeType, bytes)
        "PPTX" -> parsePptxBytes(uri.toString(), fileName, mimeType, bytes)
        else -> DocumentValidationResult.Invalid("Unsupported format .$ext.")
      }
    }

  internal fun resolveExtension(fileName: String, mimeType: String): String? {
    val extFromName = fileName.substringAfterLast('.', "").uppercase()
    if (extFromName in setOf("PDF", "DOCX", "TXT", "CSV", "XLSX", "PPTX")) {
      return extFromName
    }
    return when {
      mimeType == "application/pdf" -> "PDF"
      mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "DOCX"
      mimeType == "text/plain" -> "TXT"
      mimeType in setOf("text/csv", "text/comma-separated-values", "application/csv") -> "CSV"
      mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "XLSX"
      mimeType == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "PPTX"
      else -> null
    }
  }

  private fun parsePdfDocument(
    uriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val header = bytes.copyOfRange(0, minOf(8, bytes.size)).toString(StandardCharsets.US_ASCII)
    if (!header.startsWith("%PDF")) {
      return DocumentValidationResult.Invalid("$fileName does not appear to be a valid PDF file.")
    }
    val sizeKb = (bytes.size / 1024L).coerceAtLeast(1L)
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = "PDF",
        mimeType = mimeType.ifBlank { "application/pdf" },
        sizeBytes = bytes.size.toLong(),
        extractedText = "",
        previewSnippet = "PDF document ready (${sizeKb} KB) • Multimodal PDF understanding enabled.",
        rawPdfBytes = bytes,
      )
    )
  }

  internal fun parsePlainText(
    uriString: String,
    fileName: String,
    extension: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val text = bytes.toString(StandardCharsets.UTF_8).trim()
    if (text.isBlank()) {
      return DocumentValidationResult.Invalid("$fileName contains no readable text.")
    }
    val bounded = text.take(MAX_EXTRACTED_CHARS)
    val lineCount = bounded.lines().size
    val preview = bounded.lineSequence().take(4).joinToString("\n").take(320)
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = extension,
        mimeType = mimeType.ifBlank { "text/plain" },
        sizeBytes = bytes.size.toLong(),
        extractedText = bounded,
        previewSnippet = "$lineCount lines • $preview",
      )
    )
  }

  internal fun parseCsvText(
    uriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val raw = bytes.toString(StandardCharsets.UTF_8).trim()
    if (raw.isBlank()) {
      return DocumentValidationResult.Invalid("$fileName is an empty CSV file.")
    }
    val lines = raw.lines().filter { it.isNotBlank() }
    val bounded = lines.take(2500).joinToString("\n").take(MAX_EXTRACTED_CHARS)
    val preview = lines.take(4).joinToString("\n").take(320)
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = "CSV",
        mimeType = mimeType.ifBlank { "text/csv" },
        sizeBytes = bytes.size.toLong(),
        extractedText = bounded,
        previewSnippet = "${lines.size} rows • $preview",
      )
    )
  }

  internal fun parseDocxBytes(
    uriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val entries = readZipXmlEntries(bytes) { name ->
      name == "word/document.xml" || name.startsWith("word/header") || name.startsWith("word/footer")
    } ?: return DocumentValidationResult.Invalid("Unable to parse DOCX structure in $fileName.")

    val mainXml = entries["word/document.xml"]
      ?: return DocumentValidationResult.Invalid("$fileName is missing word/document.xml.")

    val builder = StringBuilder()
    extractXmlTextTags(mainXml, targetTags = setOf("t"), paragraphTag = "p", out = builder)
    val extracted = builder.toString().trim().take(MAX_EXTRACTED_CHARS)
    if (extracted.isBlank()) {
      return DocumentValidationResult.Invalid("No readable text found inside $fileName.")
    }
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = "DOCX",
        mimeType = mimeType.ifBlank { "application/vnd.openxmlformats-officedocument.wordprocessingml.document" },
        sizeBytes = bytes.size.toLong(),
        extractedText = extracted,
        previewSnippet = extracted.take(320),
      )
    )
  }

  internal fun parseXlsxBytes(
    uriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val entries = readZipXmlEntries(bytes) { name ->
      name == "xl/sharedStrings.xml" || (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
    } ?: return DocumentValidationResult.Invalid("Unable to parse XLSX workbook in $fileName.")

    val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseXlsxSharedStrings) ?: emptyList()
    val sheetKeys = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.sorted()
    if (sheetKeys.isEmpty()) {
      return DocumentValidationResult.Invalid("No worksheets found inside $fileName.")
    }

    val builder = StringBuilder()
    sheetKeys.forEachIndexed { idx, key ->
      val sheetXml = entries[key] ?: return@forEachIndexed
      if (builder.length < MAX_EXTRACTED_CHARS) {
        builder.appendLine("### Sheet ${idx + 1}")
        parseXlsxWorksheet(sheetXml, sharedStrings, builder)
        builder.appendLine()
      }
    }

    val extracted = builder.toString().trim().take(MAX_EXTRACTED_CHARS)
    if (extracted.isBlank()) {
      return DocumentValidationResult.Invalid("No cell values found inside $fileName.")
    }
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = "XLSX",
        mimeType = mimeType.ifBlank { "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" },
        sizeBytes = bytes.size.toLong(),
        extractedText = extracted,
        previewSnippet = "${sheetKeys.size} sheet(s) • ${extracted.take(260)}",
      )
    )
  }

  internal fun parsePptxBytes(
    uriString: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): DocumentValidationResult {
    val entries = readZipXmlEntries(bytes) { name ->
      name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
    } ?: return DocumentValidationResult.Invalid("Unable to parse PPTX presentation in $fileName.")

    val slideKeys = entries.keys.sortedBy { name ->
      name.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: Int.MAX_VALUE
    }
    if (slideKeys.isEmpty()) {
      return DocumentValidationResult.Invalid("No slides found inside $fileName.")
    }

    val builder = StringBuilder()
    slideKeys.forEachIndexed { idx, key ->
      val xmlBytes = entries[key] ?: return@forEachIndexed
      if (builder.length < MAX_EXTRACTED_CHARS) {
        builder.appendLine("### Slide ${idx + 1}")
        extractXmlTextTags(xmlBytes, targetTags = setOf("t"), paragraphTag = "p", out = builder)
        builder.appendLine()
      }
    }

    val extracted = builder.toString().trim().take(MAX_EXTRACTED_CHARS)
    if (extracted.isBlank()) {
      return DocumentValidationResult.Invalid("No readable slide text found inside $fileName.")
    }
    return DocumentValidationResult.Valid(
      ParsedDocument(
        uriString = uriString,
        fileName = fileName,
        extension = "PPTX",
        mimeType = mimeType.ifBlank { "application/vnd.openxmlformats-officedocument.presentationml.presentation" },
        sizeBytes = bytes.size.toLong(),
        extractedText = extracted,
        previewSnippet = "${slideKeys.size} slide(s) • ${extracted.take(260)}",
      )
    )
  }

  private fun readZipXmlEntries(
    zipBytes: ByteArray,
    filter: (String) -> Boolean,
  ): Map<String, ByteArray>? {
    return try {
      val result = linkedMapOf<String, ByteArray>()
      ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
        var count = 0
        var entry = zis.nextEntry
        while (entry != null && count < MAX_ZIP_ENTRIES) {
          count++
          if (!entry.isDirectory && filter(entry.name)) {
            result[entry.name] = readBoundedBytes(zis, MAX_ENTRY_BYTES.toLong())
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }
      result
    } catch (e: Exception) {
      Log.w(TAG, "Zip XML parse failed: ${e.message}")
      null
    }
  }

  private fun extractXmlTextTags(
    xmlBytes: ByteArray,
    targetTags: Set<String>,
    paragraphTag: String,
    out: StringBuilder,
  ) {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_CHARS) {
      when (event) {
        XmlPullParser.START_TAG -> {
          if (parser.name in targetTags) {
            val text = parser.nextText()
            if (text.isNotEmpty()) {
              out.append(text)
            }
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == paragraphTag && out.isNotEmpty() && !out.endsWith("\n")) {
            out.append('\n')
          }
        }
      }
      event = parser.next()
    }
  }

  private fun parseXlsxSharedStrings(xmlBytes: ByteArray): List<String> {
    val list = mutableListOf<String>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var current = StringBuilder()
    var inSi = false
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "si" -> {
              inSi = true
              current = StringBuilder()
            }
            "t" -> if (inSi) current.append(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "si" && inSi) {
            list.add(current.toString())
            inSi = false
          }
        }
      }
      event = parser.next()
    }
    return list
  }

  private fun parseXlsxWorksheet(
    xmlBytes: ByteArray,
    sharedStrings: List<String>,
    out: StringBuilder,
  ) {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var currentRow = mutableListOf<String>()
    var cellType: String? = null
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_CHARS) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "row" -> currentRow = mutableListOf()
            "c" -> cellType = parser.getAttributeValue(null, "t")
            "v" -> {
              val rawVal = parser.nextText()
              val resolved = if (cellType == "s") {
                val idx = rawVal.toIntOrNull()
                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else rawVal
              } else {
                rawVal
              }
              currentRow.add(resolved)
            }
            "t" -> if (cellType == "inlineStr") currentRow.add(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "row" && currentRow.isNotEmpty()) {
            out.appendLine(currentRow.joinToString(" | "))
          }
        }
      }
      event = parser.next()
    }
  }

  private class FileTooLargeException : Exception()

  private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray {
    val buffer = ByteArray(16 * 1024)
    val output = java.io.ByteArrayOutputStream()
    var total = 0L
    while (true) {
      val read = stream.read(buffer)
      if (read == -1) break
      total += read
      if (total > maxBytes) throw FileTooLargeException()
      output.write(buffer, 0, read)
    }
    return output.toByteArray()
  }

  private fun queryMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment ?: "document"
    var size = -1L
    try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
          if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
        }
      }
    } catch (_: Exception) {
      // Fallback to URI lastPathSegment & bounded stream read check
    }
    return name to size
  }
}

class FirebaseAiDocumentClient : DocumentClient {

  private fun buildSystemInstruction(task: DocumentTask, language: AppLanguage): Content {
    val instruction = buildString {
      appendLine("You are Tasleem AI Document Analysis Studio.")
      appendLine("Task Mode: ${task.title}.")
      appendLine("Language: Respond clearly in ${language.englishName} (${language.nativeName}) while preserving exact quotes, numbers, or tables when relevant.")
      appendLine("Grounding Rule: Answer strictly from the provided document content. Never fabricate clauses, numbers, or citations that are not present in the document.")
      append("Formatting: Use clear Markdown headings, bullet lists, and Markdown tables.")
    }
    return content { text(instruction) }
  }

  private fun createModel(
    modelName: String,
    level: ThinkingLevel,
    systemInstruction: Content,
  ): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = systemInstruction,
    )

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (model: GenerativeModel, modelName: String) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Document primary model ($PRIMARY_MODEL) timed out; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Document primary model ($PRIMARY_MODEL) transient failure; failing over", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
  }

  override suspend fun streamAnalyzeDocument(
    document: ParsedDocument,
    task: DocumentTask,
    customQuestion: String,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): DocumentStreamResult {
    val instruction = buildSystemInstruction(task, language)
    val primary by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction) }
    val fallback by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction) }

    val promptText = buildString {
      appendLine("Document: ${document.fileName} (.${document.extension})")
      appendLine("Task: ${task.defaultPrompt}")
      if (customQuestion.isNotBlank()) {
        appendLine()
        appendLine("User question: ${customQuestion.trim()}")
      }
      if (!document.isPdfBinary && document.extractedText.isNotBlank()) {
        appendLine()
        appendLine("--- DOCUMENT CONTENT ---")
        append(document.extractedText)
      }
    }

    val payload = content {
      val pdfBytes = document.rawPdfBytes
      if (pdfBytes != null) {
        inlineData(pdfBytes, "application/pdf")
      }
      text(promptText)
    }

    return runWithFallback(primary, fallback) { model, modelName ->
      val accumulated = StringBuilder()
      var emittedFirstToken = false
      model.generateContentStream(payload).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          if (!emittedFirstToken) {
            emittedFirstToken = true
            onFirstToken(modelName)
          }
          accumulated.append(delta)
          onChunk(accumulated.toString(), modelName)
        }
      }
      val finalText = accumulated.toString()
      if (finalText.isBlank()) {
        throw IllegalStateException("Gemini returned an empty document analysis.")
      }
      DocumentStreamResult(text = finalText, modelUsed = modelName)
    }
  }
}
