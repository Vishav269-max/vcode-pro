package com.vcodepro.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Small, dependency-free Markdown renderer for assistant replies (headings, lists, code, bold, inline code). */
private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class ListItem(val marker: String, val text: String, val ordered: Boolean) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data object Rule : MdBlock
}

private fun parseBlocks(source: String): List<MdBlock> {
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = ArrayList<MdBlock>()
    val paragraph = StringBuilder()
    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MdBlock.Paragraph(paragraph.toString().trim())
            paragraph.clear()
        }
    }
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                flushParagraph()
                val language = trimmed.removePrefix("```").trim().substringBefore(' ')
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i].trimEnd())
                    i++
                }
                blocks += MdBlock.Code(language, code.toString())
            }
            trimmed.isEmpty() -> flushParagraph()
            Regex("^#{1,6}\\s+").containsMatchIn(trimmed) -> {
                flushParagraph()
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                blocks += MdBlock.Heading(level, trimmed.drop(level).trim())
            }
            Regex("^[-*+]\\s+").containsMatchIn(trimmed) -> {
                flushParagraph()
                blocks += MdBlock.ListItem("•", trimmed.drop(2).trim(), ordered = false)
            }
            Regex("^\\d{1,2}[.)]\\s+").containsMatchIn(trimmed) -> {
                flushParagraph()
                val marker = trimmed.takeWhile { it.isDigit() } + "."
                blocks += MdBlock.ListItem(marker, trimmed.dropWhile { it.isDigit() }.drop(1).trim(), ordered = true)
            }
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                flushParagraph()
                blocks += MdBlock.Rule
            }
            else -> {
                if (paragraph.isNotEmpty()) paragraph.append(' ')
                paragraph.append(trimmed)
            }
        }
        i++
    }
    flushParagraph()
    return blocks
}

@Composable
private fun rememberMarkdownBlocks(text: String): List<MdBlock> = remember(text) { parseBlocks(text) }

@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = VcTheme.colors.text,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val c = VcTheme.colors
    val blocks = rememberMarkdownBlocks(text)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = inlineMarkdown(block.text, c),
                        style = headingStyle.copy(color = color),
                    )
                }
                is MdBlock.Paragraph -> Text(
                    text = inlineMarkdown(block.text, c),
                    style = style.copy(color = color),
                )
                is MdBlock.ListItem -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.Top,
                ) {
                    Text(
                        text = block.marker,
                        style = style.copy(fontWeight = FontWeight.Bold, color = if (block.ordered) c.accent else color),
                        modifier = Modifier.widthIn(min = if (block.ordered) 24.dp else 16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = inlineMarkdown(block.text, c),
                        style = style.copy(color = color),
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.Code -> CodeBlock(block.language, block.code)
                MdBlock.Rule -> HorizontalDivider(thickness = 1.dp, color = c.border)
            }
        }
    }
}

@Composable
private fun CodeBlock(language: String, code: String) {
    val c = VcTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = c.surfaceRaised,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(Modifier.padding(vertical = 10.dp)) {
            if (language.isNotBlank()) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                    color = c.textMuted,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 4.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = code.ifEmpty { "(empty block)" },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = VcMono,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    ),
                    color = c.text,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun inlineMarkdown(text: String, colors: VcColors = VcTheme.colors): AnnotatedString =
    remember(text, colors) {
        val builder = AnnotatedString.Builder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    builder.withStyle(
                        SpanStyle(
                            fontFamily = VcMono,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onAccentSoft,
                            background = colors.accentSoft,
                        )
                    ) { append(text.substring(i + 1, end)) }
                    i = end + 1
                    continue
                }
            }
            if (ch == '*' && i + 1 < text.length && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    builder.withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.text)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            builder.append(ch)
            i++
        }
        builder.toAnnotatedString()
    }
