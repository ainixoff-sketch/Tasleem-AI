package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TasleemThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface MarkdownBlock {
  data class Heading(val level: Int, val text: String) : MarkdownBlock
  data class Paragraph(val text: String) : MarkdownBlock
  data class BulletItem(val text: String) : MarkdownBlock
  data class NumberedItem(val number: String, val text: String) : MarkdownBlock
  data class BlockQuote(val text: String) : MarkdownBlock
  data class CodeBlock(val language: String, val code: String) : MarkdownBlock
  data class MathBlock(val expression: String) : MarkdownBlock
  data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
}

object MarkdownParser {
  private val numberedRegex = Regex("""^(\d+)[.)]\s+(.*)$""")
  private val tableSeparatorRegex = Regex("""^\|?(\s*:?-+:?\s*\|)+\s*:?-+:?\s*\|?$""")

  fun parse(markdown: String): List<MarkdownBlock> {
    if (markdown.isBlank()) return emptyList()
    val lines = markdown.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
      val line = lines[i]
      val trimmed = line.trim()

      if (trimmed.isEmpty()) {
        i++
        continue
      }

      // Fenced code block
      if (trimmed.startsWith("```")) {
        val lang = trimmed.removePrefix("```").trim()
        val codeLines = mutableListOf<String>()
        i++
        while (i < lines.size && !lines[i].trim().startsWith("```")) {
          codeLines.add(lines[i])
          i++
        }
        if (i < lines.size) i++
        blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
        continue
      }

      // Display math block ($$ ... $$)
      if (trimmed.startsWith("$$")) {
        if (trimmed.length > 4 && trimmed.endsWith("$$")) {
          blocks.add(MarkdownBlock.MathBlock(trimmed.removePrefix("$$").removeSuffix("$$").trim()))
          i++
        } else {
          val mathLines = mutableListOf<String>()
          val firstRemainder = trimmed.removePrefix("$$").trim()
          if (firstRemainder.isNotEmpty()) mathLines.add(firstRemainder)
          i++
          while (i < lines.size && !lines[i].trim().endsWith("$$")) {
            mathLines.add(lines[i])
            i++
          }
          if (i < lines.size) {
            val endRemainder = lines[i].trim().removeSuffix("$$").trim()
            if (endRemainder.isNotEmpty()) mathLines.add(endRemainder)
            i++
          }
          blocks.add(MarkdownBlock.MathBlock(mathLines.joinToString("\n")))
        }
        continue
      }

      // Markdown pipe table
      if (trimmed.contains("|") && i + 1 < lines.size && tableSeparatorRegex.matches(lines[i + 1].trim())) {
        val headers = splitTableRow(trimmed)
        i += 2
        val rows = mutableListOf<List<String>>()
        while (i < lines.size) {
          val rowTrimmed = lines[i].trim()
          if (rowTrimmed.isEmpty() || !rowTrimmed.contains("|")) break
          rows.add(splitTableRow(rowTrimmed))
          i++
        }
        blocks.add(MarkdownBlock.TableBlock(headers = headers, rows = rows))
        continue
      }

      // Headings
      when {
        trimmed.startsWith("### ") -> {
          blocks.add(MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
          i++; continue
        }
        trimmed.startsWith("## ") -> {
          blocks.add(MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
          i++; continue
        }
        trimmed.startsWith("# ") -> {
          blocks.add(MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
          i++; continue
        }
      }

      // Blockquote
      if (trimmed.startsWith("> ")) {
        val quoteLines = mutableListOf<String>()
        while (i < lines.size && lines[i].trim().startsWith(">")) {
          quoteLines.add(lines[i].trim().removePrefix(">").trim())
          i++
        }
        blocks.add(MarkdownBlock.BlockQuote(quoteLines.joinToString(" ")))
        continue
      }

      // Bullet list
      if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
        blocks.add(MarkdownBlock.BulletItem(trimmed.drop(2).trim()))
        i++
        continue
      }

      // Numbered list
      val numberedMatch = numberedRegex.matchEntire(trimmed)
      if (numberedMatch != null) {
        blocks.add(
          MarkdownBlock.NumberedItem(
            number = numberedMatch.groupValues[1],
            text = numberedMatch.groupValues[2],
          )
        )
        i++
        continue
      }

      // Paragraph
      val paraLines = mutableListOf<String>()
      while (i < lines.size) {
        val cur = lines[i].trim()
        if (
          cur.isEmpty() ||
          cur.startsWith("```") ||
          cur.startsWith("$$") ||
          cur.startsWith("#") ||
          cur.startsWith("> ") ||
          cur.startsWith("- ") ||
          cur.startsWith("* ") ||
          numberedRegex.matches(cur) ||
          (cur.contains("|") && i + 1 < lines.size && tableSeparatorRegex.matches(lines[i + 1].trim()))
        ) {
          break
        }
        paraLines.add(cur)
        i++
      }
      if (paraLines.isNotEmpty()) {
        blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(" ")))
      } else {
        i++
      }
    }
    return blocks
  }

  private fun splitTableRow(row: String): List<String> =
    row.trim()
      .removePrefix("|")
      .removeSuffix("|")
      .split("|")
      .map { it.trim() }

  fun formatMathSymbols(raw: String): String =
    raw
      .replace("\\int", "∫")
      .replace("\\sum", "∑")
      .replace("\\prod", "∏")
      .replace("\\sqrt", "√")
      .replace("\\pi", "π")
      .replace("\\theta", "θ")
      .replace("\\alpha", "α")
      .replace("\\beta", "β")
      .replace("\\lambda", "λ")
      .replace("\\infty", "∞")
      .replace("\\times", "×")
      .replace("\\cdot", "·")
      .replace("\\div", "÷")
      .replace("\\pm", "±")
      .replace("\\leq", "≤")
      .replace("\\geq", "≥")
      .replace("\\neq", "≠")
      .replace("\\approx", "≈")
      .replace("\\rightarrow", "→")
      .replace("\\to", "→")
      .replace("\\left", "")
      .replace("\\right", "")
      .replace("^2", "²")
      .replace("^3", "³")
      .trim()
}

@Composable
fun MarkdownMessageContent(
  text: String,
  modifier: Modifier = Modifier,
) {
  val blocks = remember(text) { MarkdownParser.parse(text) }

  SelectionContainer {
    Column(
      modifier = modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      blocks.forEach { block ->
        when (block) {
          is MarkdownBlock.Heading -> {
            val style = when (block.level) {
              1 -> MaterialTheme.typography.titleLarge
              2 -> MaterialTheme.typography.titleMedium
              else -> MaterialTheme.typography.titleSmall
            }
            Text(
              text = buildInlineMarkdown(block.text),
              style = style,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          is MarkdownBlock.Paragraph -> {
            Text(
              text = buildInlineMarkdown(block.text),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          is MarkdownBlock.BulletItem -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "•",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = buildInlineMarkdown(block.text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is MarkdownBlock.NumberedItem -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "${block.number}.",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = buildInlineMarkdown(block.text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is MarkdownBlock.BlockQuote -> {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                  RoundedCornerShape(10.dp),
                )
                .padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
              Box(
                modifier = Modifier
                  .width(4.dp)
                  .fillMaxHeight()
                  .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = buildInlineMarkdown(block.text),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          is MarkdownBlock.CodeBlock -> {
            CodeBlockCard(language = block.language, code = block.code)
          }

          is MarkdownBlock.MathBlock -> {
            MathBlockCard(expression = block.expression)
          }

          is MarkdownBlock.TableBlock -> {
            MarkdownTableCard(headers = block.headers, rows = block.rows)
          }
        }
      }
    }
  }
}

@Composable
private fun buildInlineMarkdown(raw: String): AnnotatedString {
  val primary = MaterialTheme.colorScheme.primary
  val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
  val codeFg = MaterialTheme.colorScheme.secondary

  return remember(raw, primary, codeBg, codeFg) {
    buildAnnotatedString {
      var idx = 0
      while (idx < raw.length) {
        when {
          // Inline code `...`
          raw[idx] == '`' -> {
            val end = raw.indexOf('`', idx + 1)
            if (end != -1) {
              withStyle(
                SpanStyle(
                  fontFamily = JetBrainsMonoFontFamily,
                  background = codeBg,
                  color = codeFg,
                  fontWeight = FontWeight.Medium,
                )
              ) {
                append(" ${raw.substring(idx + 1, end)} ")
              }
              idx = end + 1
            } else {
              append(raw[idx]); idx++
            }
          }
          // Inline math $...$
          raw[idx] == '$' && (idx + 1 < raw.length && raw[idx + 1] != ' ') -> {
            val end = raw.indexOf('$', idx + 1)
            if (end != -1 && end > idx + 1) {
              withStyle(
                SpanStyle(
                  fontFamily = JetBrainsMonoFontFamily,
                  color = primary,
                  fontWeight = FontWeight.SemiBold,
                )
              ) {
                append(MarkdownParser.formatMathSymbols(raw.substring(idx + 1, end)))
              }
              idx = end + 1
            } else {
              append(raw[idx]); idx++
            }
          }
          // Bold **...**
          raw.startsWith("**", idx) -> {
            val end = raw.indexOf("**", idx + 2)
            if (end != -1) {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(raw.substring(idx + 2, end))
              }
              idx = end + 2
            } else {
              append("**"); idx += 2
            }
          }
          // Italic *...*
          raw[idx] == '*' -> {
            val end = raw.indexOf('*', idx + 1)
            if (end != -1 && end > idx + 1) {
              withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(raw.substring(idx + 1, end))
              }
              idx = end + 1
            } else {
              append('*'); idx++
            }
          }
          else -> {
            append(raw[idx])
            idx++
          }
        }
      }
    }
  }
}

@Composable
private fun CodeBlockCard(
  language: String,
  code: String,
) {
  val ext = TasleemThemeTokens.extended
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  var copied by remember { mutableStateOf(false) }

  val codeBg = if (ext.isDark) Color(0xFF070B16) else Color(0xFF13182A)
  val headerBg = if (ext.isDark) Color(0xFF10172B) else Color(0xFF1D243E)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = codeBg,
    border = BorderStroke(1.dp, ext.cardBorder),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(headerBg)
          .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = language.ifBlank { "code" }.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF94A3B8),
        )
        IconButton(
          onClick = {
            clipboard.setText(AnnotatedString(code))
            copied = true
            scope.launch {
              delay(1500)
              copied = false
            }
          },
          modifier = Modifier.size(30.dp),
        ) {
          Icon(
            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = "Copy code",
            tint = if (copied) Color(0xFF4ADE80) else Color(0xFFCBD5E1),
            modifier = Modifier.size(16.dp),
          )
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(12.dp),
      ) {
        Text(
          text = highlightCodeSyntax(code),
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
        )
      }
    }
  }
}

private val codeKeywords = setOf(
  "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
  "if", "else", "when", "for", "while", "return", "suspend", "import", "package",
  "private", "public", "override", "true", "false", "null", "def", "async", "await",
  "const", "let", "function", "export", "from", "try", "catch", "throw", "new",
)

private val tokenRegex = Regex("""(//[^\n]*|#[^\n]*|"[^"\n]*"|'[^'\n]*'|\b\d+(\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)""")

private fun highlightCodeSyntax(code: String): AnnotatedString {
  val baseColor = Color(0xFFE2E8F0)
  val keywordColor = Color(0xFFC084FC)
  val stringColor = Color(0xFF6EE7B7)
  val commentColor = Color(0xFF64748B)
  val numberColor = Color(0xFF60A5FA)

  return buildAnnotatedString {
    var lastEnd = 0
    for (match in tokenRegex.findAll(code)) {
      if (match.range.first > lastEnd) {
        withStyle(SpanStyle(color = baseColor)) {
          append(code.substring(lastEnd, match.range.first))
        }
      }
      val token = match.value
      val style = when {
        token.startsWith("//") || token.startsWith("#") -> SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
        token.startsWith("\"") || token.startsWith("'") -> SpanStyle(color = stringColor)
        token.first().isDigit() -> SpanStyle(color = numberColor)
        token in codeKeywords -> SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
        else -> SpanStyle(color = baseColor)
      }
      withStyle(style) { append(token) }
      lastEnd = match.range.last + 1
    }
    if (lastEnd < code.length) {
      withStyle(SpanStyle(color = baseColor)) {
        append(code.substring(lastEnd))
      }
    }
  }
}

@Composable
private fun MathBlockCard(expression: String) {
  val ext = TasleemThemeTokens.extended
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
    border = BorderStroke(1.dp, ext.cardBorderHighlight),
  ) {
    Row(
      modifier = Modifier
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Functions,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = MarkdownParser.formatMathSymbols(expression),
        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun MarkdownTableCard(
  headers: List<String>,
  rows: List<List<String>>,
) {
  val ext = TasleemThemeTokens.extended
  val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, ext.cardBorder),
  ) {
    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
      // Header Row
      Row(
        modifier = Modifier
          .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f))
          .height(IntrinsicSize.Min),
      ) {
        for (c in 0 until colCount) {
          Text(
            text = headers.getOrElse(c) { "" },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
              .widthIn(min = 104.dp, max = 220.dp)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          )
          if (c < colCount - 1) {
            VerticalDivider(color = ext.cardBorder)
          }
        }
      }
      HorizontalDivider(color = ext.cardBorder)

      // Data Rows
      rows.forEachIndexed { rIdx, row ->
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
          for (c in 0 until colCount) {
            Text(
              text = buildInlineMarkdown(row.getOrElse(c) { "" }),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier
                .widthIn(min = 104.dp, max = 220.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            )
            if (c < colCount - 1) {
              VerticalDivider(color = ext.cardBorder)
            }
          }
        }
        if (rIdx < rows.lastIndex) {
          HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
        }
      }
    }
  }
}
