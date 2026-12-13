package com.example.core.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.example.core.i18n.AppLanguage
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

private const val TAG = "VisionService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_DIMENSION_PX = 1536
private const val MAX_TOTAL_PAYLOAD_BYTES = 18 * 1024 * 1024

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

enum class VisionTask(
  val title: String,
  val subtitle: String,
  val defaultPrompt: String,
) {
  UNDERSTAND(
    title = "Understand",
    subtitle = "Scene, objects & details",
    defaultPrompt = "Analyze the attached image(s) thoroughly. Describe key elements, context, and actionable insights clearly.",
  ),
  OCR(
    title = "OCR Text",
    subtitle = "Printed & handwritten text",
    defaultPrompt = "Extract all visible printed and handwritten text from the image(s) accurately. Preserve structure, headings, and tables using Markdown.",
  ),
  DIAGRAM(
    title = "Diagram",
    subtitle = "Charts, math & flows",
    defaultPrompt = "Explain the diagram, chart, wireframe, or mathematical content shown. Break down flows, labels, data trends, and formulas step by step.",
  ),
  COMPARE(
    title = "Compare",
    subtitle = "Side-by-side differences",
    defaultPrompt = "Compare the attached images side by side. Highlight key similarities, differences, quality/design trade-offs, and a clear summary table.",
  ),
}

data class SelectedVisionImage(
  val id: String = UUID.randomUUID().toString(),
  val uri: Uri,
  val displayName: String,
  val bitmap: Bitmap,
  val encodedSizeBytes: Int,
)

data class VisionStreamResult(
  val text: String,
  val modelUsed: String,
)

interface VisionClient {
  suspend fun streamAnalyzeImages(
    images: List<Bitmap>,
    task: VisionTask,
    customPrompt: String,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): VisionStreamResult
}

object ImageDecoderHelper {
  fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "captured_images").apply { mkdirs() }
    val imageFile = File(dir, "tasleem_cam_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
  }

  suspend fun decodeBitmapSafely(
    context: Context,
    uri: Uri,
    fallbackLabel: String = "Image",
  ): SelectedVisionImage? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val displayName = queryDisplayName(context, uri) ?: fallbackLabel

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    } ?: return@withContext null

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      return@withContext null
    }

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > MAX_DIMENSION_PX || bounds.outHeight / sampleSize > MAX_DIMENSION_PX) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }

    val decoded = resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return@withContext null

    val oriented = applyExifOrientation(context, uri, decoded)
    val scaled = scaleDownIfNeeded(oriented, MAX_DIMENSION_PX)
    if (scaled !== oriented && oriented !== decoded) {
      oriented.recycle()
    }
    if (scaled !== decoded) {
      decoded.recycle()
    }

    val baos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 88, baos)
    val encodedBytes = baos.size()
    if (encodedBytes > MAX_TOTAL_PAYLOAD_BYTES) {
      scaled.recycle()
      return@withContext null
    }

    SelectedVisionImage(
      uri = uri,
      displayName = displayName,
      bitmap = scaled,
      encodedSizeBytes = encodedBytes,
    )
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    if (uri.scheme == "file") return uri.lastPathSegment
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    } catch (_: Exception) {
      uri.lastPathSegment
    }
  }

  private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    val orientation = try {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        ExifInterface(stream).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: Exception) {
      ExifInterface.ORIENTATION_NORMAL
    }

    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= maxDim && height <= maxDim) return bitmap
    val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
    val targetW = (width * ratio).toInt().coerceAtLeast(1)
    val targetH = (height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }
}

class FirebaseAiVisionClient : VisionClient {

  private fun buildSystemInstruction(task: VisionTask, language: AppLanguage): Content {
    val instruction = buildString {
      appendLine("You are Tasleem AI Image Analysis Studio.")
      appendLine("Task Mode: ${task.title} (${task.subtitle}).")
      appendLine("Language: Respond clearly in ${language.englishName} (${language.nativeName}) unless extracted OCR text requires preserving original scripts verbatim.")
      appendLine("Guidelines: Be faithful strictly to what is visible in the provided image(s). Never invent unreadable text or hidden details; flag blurry or ambiguous regions honestly.")
      append("Formatting: Use clean Markdown headings, bullet lists, tables, and fenced blocks where helpful.")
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
      Log.w(TAG, "Vision primary model ($PRIMARY_MODEL) timed out; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Vision primary model ($PRIMARY_MODEL) transient failure; failing over", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
  }

  override suspend fun streamAnalyzeImages(
    images: List<Bitmap>,
    task: VisionTask,
    customPrompt: String,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): VisionStreamResult {
    require(images.isNotEmpty()) { "Select at least one image to analyze." }
    val instruction = buildSystemInstruction(task, language)
    val primary by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction) }
    val fallback by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction) }

    val promptText = buildString {
      appendLine(task.defaultPrompt)
      if (customPrompt.isNotBlank()) {
        appendLine()
        append("User question: ").append(customPrompt.trim())
      }
    }

    val multimodalContent = content {
      images.forEach { bmp -> image(bmp) }
      text(promptText)
    }

    return runWithFallback(primary, fallback) { model, modelName ->
      val accumulated = StringBuilder()
      var emittedFirstToken = false
      model.generateContentStream(multimodalContent).collect { chunk ->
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
        throw IllegalStateException("Gemini Vision returned an empty analysis.")
      }
      VisionStreamResult(text = finalText, modelUsed = modelName)
    }
  }
}
