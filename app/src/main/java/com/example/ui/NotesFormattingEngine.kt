package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

// ==========================================
// 1. ADAPTIVE NOTE COLOR PALETTE
// ==========================================

data class NoteColorOption(
    val name: String,
    val hex: String,
    val pastelColor: Color,
    val accentColor: Color
)

val NOTE_COLOR_OPTIONS = listOf(
    NoteColorOption("Sunbeam", "#FFF59D", Color(0xFFFFF59D), Color(0xFFD97706)),
    NoteColorOption("Apricot", "#FFCC80", Color(0xFFFFCC80), Color(0xFFEA580C)),
    NoteColorOption("Sage", "#C8E6C9", Color(0xFFC8E6C9), Color(0xFF16A34A)),
    NoteColorOption("Sky", "#B3E5FC", Color(0xFFB3E5FC), Color(0xFF0284C7)),
    NoteColorOption("Lavender", "#E1BEE7", Color(0xFFE1BEE7), Color(0xFF9333EA)),
    NoteColorOption("Coral", "#FFAB91", Color(0xFFFFAB91), Color(0xFFE11D48)),
    NoteColorOption("Mint", "#B2DFDB", Color(0xFFB2DFDB), Color(0xFF0D9488)),
    NoteColorOption("Rose", "#F8BBD0", Color(0xFFF8BBD0), Color(0xFFDB2777)),
    NoteColorOption("Slate", "#CFD8DC", Color(0xFFCFD8DC), Color(0xFF475569)),
    NoteColorOption("Paper", "#FFFFFF", Color(0xFFFFFFFF), Color(0xFF6366F1))
)

// Backward-compatible alias
val NOTE_CARD_COLORS: List<Pair<Color, String>> = NOTE_COLOR_OPTIONS.map { it.pastelColor to it.hex }

val COVER_PRESETS = listOf("preset_1", "preset_2", "preset_3", "preset_4", "preset_5", "preset_6")

data class ResolvedNoteThemeColors(
    val accentBar: Color,
    val cardTint: Color,
    val editorHeaderTint: Color,
    val chipTint: Color,
    val borderTint: Color,
    val colorName: String
)

fun resolveNoteThemeColors(
    hex: String?,
    isDarkTheme: Boolean,
    surfaceColor: Color
): ResolvedNoteThemeColors {
    val matched = NOTE_COLOR_OPTIONS.firstOrNull { it.hex.equals(hex, ignoreCase = true) }
    val accent = matched?.accentColor ?: run {
        try {
            if (!hex.isNullOrBlank()) Color(android.graphics.Color.parseColor(hex)) else Color(0xFFD97706)
        } catch (_: Exception) {
            Color(0xFFD97706)
        }
    }
    val pastel = matched?.pastelColor ?: accent
    val isNeutralPaper = hex.equals("#FFFFFF", ignoreCase = true)

    val cardTint = when {
        isNeutralPaper -> surfaceColor
        isDarkTheme -> Color(
            red = (surfaceColor.red * 0.88f + accent.red * 0.12f).coerceIn(0f, 1f),
            green = (surfaceColor.green * 0.88f + accent.green * 0.12f).coerceIn(0f, 1f),
            blue = (surfaceColor.blue * 0.88f + accent.blue * 0.12f).coerceIn(0f, 1f),
            alpha = 1f
        )
        else -> Color(
            red = (surfaceColor.red * 0.78f + pastel.red * 0.22f).coerceIn(0f, 1f),
            green = (surfaceColor.green * 0.78f + pastel.green * 0.22f).coerceIn(0f, 1f),
            blue = (surfaceColor.blue * 0.78f + pastel.blue * 0.22f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    val editorHeaderTint = when {
        isNeutralPaper -> surfaceColor
        isDarkTheme -> Color(
            red = (surfaceColor.red * 0.84f + accent.red * 0.16f).coerceIn(0f, 1f),
            green = (surfaceColor.green * 0.84f + accent.green * 0.16f).coerceIn(0f, 1f),
            blue = (surfaceColor.blue * 0.84f + accent.blue * 0.16f).coerceIn(0f, 1f),
            alpha = 1f
        )
        else -> Color(
            red = (surfaceColor.red * 0.72f + pastel.red * 0.28f).coerceIn(0f, 1f),
            green = (surfaceColor.green * 0.72f + pastel.green * 0.28f).coerceIn(0f, 1f),
            blue = (surfaceColor.blue * 0.72f + pastel.blue * 0.28f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    return ResolvedNoteThemeColors(
        accentBar = accent,
        cardTint = cardTint,
        editorHeaderTint = editorHeaderTint,
        chipTint = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
        borderTint = accent.copy(alpha = if (isDarkTheme) 0.34f else 0.26f),
        colorName = matched?.name ?: "Custom"
    )
}

// ==========================================
// 2. BUILT-IN NOTE TEMPLATES
// ==========================================

data class NoteTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val cardColorHex: String,
    val defaultTitle: String,
    val contentBuilder: () -> String
)

fun currentFriendlyDateStamp(): String =
    SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date())

fun currentFriendlyDateTimeStamp(): String =
    SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date())

val BUILT_IN_NOTE_TEMPLATES: List<NoteTemplate> = listOf(
    NoteTemplate(
        id = "blank",
        name = "Blank Note",
        subtitle = "Clean canvas to write freely",
        icon = Icons.Default.Description,
        cardColorHex = "#FFFFFF",
        defaultTitle = "",
        contentBuilder = { "" }
    ),
    NoteTemplate(
        id = "meeting",
        name = "Meeting Notes",
        subtitle = "Agenda, key points & action items",
        icon = Icons.Default.Groups,
        cardColorHex = "#B3E5FC",
        defaultTitle = "Meeting — ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date())}",
        contentBuilder = {
            """
# Meeting Overview
• **Date:** ${currentFriendlyDateStamp()}
• **Attendees:** 

## Agenda
1. 
2. 

## Key Decisions
> ==Highlight key takeaways here==

---

## Action Items
[ ] Follow up on main deliverable
[ ] Share summary notes
            """.trimIndent()
        }
    ),
    NoteTemplate(
        id = "daily_journal",
        name = "Daily Reflection",
        subtitle = "Gratitude, focus & evening check-in",
        icon = Icons.Default.AutoStories,
        cardColorHex = "#FFF59D",
        defaultTitle = "Journal — ${SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())}",
        contentBuilder = {
            """
# ${currentFriendlyDateStamp()}

> What matters most today?

## Top 3 Priorities
[ ] 
[ ] 
[ ] 

## Grateful For
• 
• 

---

## Evening Thoughts
            """.trimIndent()
        }
    ),
    NoteTemplate(
        id = "checklist",
        name = "Quick Checklist",
        subtitle = "Tap-to-check tasks or shopping items",
        icon = Icons.Default.Checklist,
        cardColorHex = "#C8E6C9",
        defaultTitle = "Checklist",
        contentBuilder = {
            """
## Must Do
[ ] 
[ ] 
[ ] 

## Optional / Later
[ ] 
            """.trimIndent()
        }
    ),
    NoteTemplate(
        id = "study",
        name = "Study & Summary",
        subtitle = "Concepts, definitions & code snippets",
        icon = Icons.Default.School,
        cardColorHex = "#E1BEE7",
        defaultTitle = "Study Notes",
        contentBuilder = {
            """
# Topic Title

## Core Concept
==Key definition or formula==

## Important Points
• **Point 1:** 
• **Point 2:** 

## Quick Example
```
Add formula, command, or snippet here
```

## Review Questions
[ ] Can I explain this in my own words?
            """.trimIndent()
        }
    ),
    NoteTemplate(
        id = "project_brief",
        name = "Project Plan",
        subtitle = "Goal, milestones & timeline table",
        icon = Icons.Default.RocketLaunch,
        cardColorHex = "#FFCC80",
        defaultTitle = "Project Plan",
        contentBuilder = {
            """
# Project Goal
> Summarize the outcome in one clear sentence.

## Milestones
<table border="1" style="border-collapse: collapse; width: 100%;">
  <thead>
    <tr style="background-color: #f2f2f2;">
      <th style="padding: 8px; text-align: left;">Phase</th>
      <th style="padding: 8px; text-align: left;">Target</th>
      <th style="padding: 8px; text-align: left;">Status</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td style="padding: 8px;">Phase 1</td>
      <td style="padding: 8px;">Week 1</td>
      <td style="padding: 8px;">In Progress</td>
    </tr>
    <tr>
      <td style="padding: 8px;">Phase 2</td>
      <td style="padding: 8px;">Week 2</td>
      <td style="padding: 8px;">Planned</td>
    </tr>
  </tbody>
</table>

## Next Steps
[ ] Finalize scope
[ ] Review timeline
            """.trimIndent()
        }
    )
)

// ==========================================
// 3. NOTE STATS & CHECKLIST UTILITIES
// ==========================================

data class NoteStats(
    val wordCount: Int,
    val charCount: Int,
    val readTimeMinutes: Int,
    val checkedTasks: Int,
    val totalTasks: Int
)

fun computeNoteStats(title: String, content: String): NoteStats {
    val cleanBody = convertNoteToCleanPlainText("", content)
    val combined = "$title $cleanBody".trim()
    val words = if (combined.isBlank()) 0 else combined.split(Regex("\\s+")).count { it.isNotBlank() }
    val chars = cleanBody.length
    val readTime = if (words == 0) 0 else maxOf(1, (words + 179) / 180)

    var checked = 0
    var unchecked = 0
    content.lines().forEach { line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("[x]", ignoreCase = true) -> checked++
            trimmed.startsWith("[ ]") -> unchecked++
        }
    }
    return NoteStats(
        wordCount = words,
        charCount = chars,
        readTimeMinutes = readTime,
        checkedTasks = checked,
        totalTasks = checked + unchecked
    )
}

fun hasChecklistItems(content: String): Boolean =
    content.lines().any {
        val t = it.trimStart()
        t.startsWith("[ ]") || t.startsWith("[x]", ignoreCase = true)
    }

fun toggleCheckboxAtLine(content: String, lineIndex: Int): String {
    val lines = content.split("\n").toMutableList()
    if (lineIndex !in lines.indices) return content
    val line = lines[lineIndex]
    val leadingSpaces = line.takeWhile { it == ' ' || it == '\t' }
    val rest = line.drop(leadingSpaces.length)
    lines[lineIndex] = when {
        rest.startsWith("[ ]") -> leadingSpaces + "[x]" + rest.drop(3)
        rest.startsWith("[x]", ignoreCase = true) -> leadingSpaces + "[ ]" + rest.drop(3)
        else -> leadingSpaces + "[ ] " + rest
    }
    return lines.joinToString("\n")
}

fun toggleCheckboxAtCursor(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val cursor = value.selection.start.coerceIn(0, text.length)
    val lineIndex = text.substring(0, cursor).count { it == '\n' }
    val updated = toggleCheckboxAtLine(text, lineIndex)
    val delta = updated.length - text.length
    val newCursor = (cursor + delta).coerceIn(0, updated.length)
    return TextFieldValue(text = updated, selection = TextRange(newCursor))
}

fun findAllMatchRanges(text: String, query: String): List<IntRange> {
    if (query.isBlank()) return emptyList()
    val results = mutableListOf<IntRange>()
    var idx = text.indexOf(query, startIndex = 0, ignoreCase = true)
    while (idx != -1) {
        results.add(idx until (idx + query.length))
        idx = text.indexOf(query, startIndex = idx + maxOf(1, query.length), ignoreCase = true)
    }
    return results
}

// ==========================================
// 4. HTML TABLE PARSER & VISUAL ENGINE
// ==========================================

data class HtmlCellInfo(
    val text: String,
    val originalStartIdx: Int,
    val originalEndIdx: Int
)

data class ParsedTableData(
    val headers: List<String>,
    val rows: List<List<String>>
)

fun extractHtmlTableRows(html: String): List<List<HtmlCellInfo>> {
    val rows = mutableListOf<List<HtmlCellInfo>>()
    var lastIdx = 0
    while (true) {
        val trStart = html.indexOf("<tr", lastIdx)
        if (trStart == -1) break
        val trEnd = html.indexOf("</tr>", trStart)
        if (trEnd == -1) break

        val trContent = html.substring(trStart, trEnd)
        val cells = mutableListOf<HtmlCellInfo>()
        var cellIdx = 0
        while (true) {
            val thStart = trContent.indexOf("<th", cellIdx)
            val tdStart = trContent.indexOf("<td", cellIdx)
            val start = when {
                thStart != -1 && tdStart != -1 -> minOf(thStart, tdStart)
                thStart != -1 -> thStart
                tdStart != -1 -> tdStart
                else -> -1
            }
            if (start == -1) break

            val isHeader = start == thStart
            val tagEnd = trContent.indexOf(">", start)
            if (tagEnd == -1) break
            val closeTag = if (isHeader) "</th>" else "</td>"
            val end = trContent.indexOf(closeTag, tagEnd)
            if (end == -1) break

            val cellText = trContent.substring(tagEnd + 1, end).trim()
            val absStart = trStart + tagEnd + 1
            val absEnd = trStart + end
            cells.add(HtmlCellInfo(cellText, absStart, absEnd))
            cellIdx = end + closeTag.length
        }
        if (cells.isNotEmpty()) rows.add(cells)
        lastIdx = trEnd + 5
    }
    return rows
}

fun parseAndFormatHtmlTable(html: String): Pair<String, List<Int>> {
    val rows = extractHtmlTableRows(html)
    if (rows.isEmpty()) return Pair("", emptyList())

    val numCols = rows.maxOf { it.size }
    val colWidths = IntArray(numCols) { 0 }
    for (row in rows) {
        for (colIdx in 0 until numCols) {
            val cellText = row.getOrNull(colIdx)?.text ?: ""
            if (cellText.length > colWidths[colIdx]) colWidths[colIdx] = cellText.length
        }
    }
    for (i in colWidths.indices) {
        colWidths[i] = maxOf(colWidths[i] + 2, 10)
    }

    val sb = StringBuilder()
    val mapping = ArrayList<Int>()
    fun appendMapped(str: String, origIdx: Int) {
        str.forEach { ch ->
            sb.append(ch)
            mapping.add(origIdx)
        }
    }

    appendMapped("┌", 0)
    for (colIdx in 0 until numCols) {
        appendMapped("─".repeat(colWidths[colIdx]), 0)
        if (colIdx < numCols - 1) appendMapped("┬", 0)
    }
    appendMapped("┐\n", 0)

    rows.forEachIndexed { rowIdx, row ->
        appendMapped("│", row.firstOrNull()?.originalStartIdx ?: 0)
        for (colIdx in 0 until numCols) {
            val cellInfo = row.getOrNull(colIdx)
            val cellText = cellInfo?.text ?: ""
            val cellStart = cellInfo?.originalStartIdx ?: 0
            val cellEnd = cellInfo?.originalEndIdx ?: 0
            val totalPad = colWidths[colIdx] - cellText.length
            val leftPad = totalPad / 2
            val rightPad = totalPad - leftPad

            appendMapped(" ".repeat(leftPad), cellStart)
            cellText.forEachIndexed { charIdx, ch ->
                sb.append(ch)
                mapping.add(cellStart + charIdx)
            }
            appendMapped(" ".repeat(rightPad), cellEnd)
            appendMapped("│", cellEnd)
        }
        val endLineOrigIdx = row.lastOrNull()?.originalEndIdx ?: 0
        appendMapped("\n", endLineOrigIdx)

        if (rowIdx < rows.size - 1) {
            appendMapped("├", endLineOrigIdx)
            for (colIdx in 0 until numCols) {
                appendMapped("─".repeat(colWidths[colIdx]), endLineOrigIdx)
                if (colIdx < numCols - 1) appendMapped("┼", endLineOrigIdx)
            }
            appendMapped("┤\n", endLineOrigIdx)
        }
    }

    val lastRowOrigIdx = rows.lastOrNull()?.lastOrNull()?.originalEndIdx ?: 0
    appendMapped("└", lastRowOrigIdx)
    for (colIdx in 0 until numCols) {
        appendMapped("─".repeat(colWidths[colIdx]), lastRowOrigIdx)
        if (colIdx < numCols - 1) appendMapped("┴", lastRowOrigIdx)
    }
    appendMapped("┘", (html.length - 1).coerceAtLeast(0))

    return Pair(sb.toString(), mapping)
}

fun buildHtmlTableMarkup(rows: Int, cols: Int): String {
    val safeRows = rows.coerceIn(1, 50)
    val safeCols = cols.coerceIn(1, 26)
    val sb = StringBuilder()
    sb.append("\n<table border=\"1\" style=\"border-collapse: collapse; width: 100%;\">\n")
    sb.append("  <thead>\n")
    sb.append("    <tr style=\"background-color: #f2f2f2;\">\n")
    for (c in 1..safeCols) {
        sb.append("      <th style=\"padding: 8px; text-align: left;\">Header $c</th>\n")
    }
    sb.append("    </tr>\n")
    sb.append("  </thead>\n")
    sb.append("  <tbody>\n")
    val dataRows = maxOf(1, safeRows - 1)
    var counter = 1
    for (r in 1..dataRows) {
        sb.append("    <tr>\n")
        for (c in 1..safeCols) {
            sb.append("      <td style=\"padding: 8px;\">Data $counter</td>\n")
            counter++
        }
        sb.append("    </tr>\n")
    }
    sb.append("  </tbody>\n")
    sb.append("</table>\n")
    return sb.toString()
}

fun transformContentGlobally(
    original: String,
    isDarkTheme: Boolean = false,
    accentColor: Color = Color(0xFF7C3AED),
    searchRanges: List<IntRange> = emptyList(),
    activeSearchRange: IntRange? = null
): Pair<AnnotatedString, List<Int>> {
    val builder = AnnotatedString.Builder()
    val mapping = ArrayList<Int>()

    val len = original.length
    var i = 0

    var activeAlignment: TextAlign? = null
    val currentAlignmentHolder = arrayOf<TextAlign?>(null)
    var lineStartTransformed = 0
    var atLineStart = true
    var currentHeadingLevel = 0 // 0=none, 1=H1, 2=H2, 3=H3
    var currentLineQuote = false
    var inCodeBlock = false

    // Running inline style state (O(N) instead of O(N^2)!)
    var activeBold = false
    var activeItalic = false
    var activeUnderline = false
    var activeStrike = false
    var activeHighlight = false
    var activeInlineCode = false

    val highlightBg = if (isDarkTheme) Color(0xFFCA8A04).copy(alpha = 0.42f) else Color(0xFFFDE047).copy(alpha = 0.65f)
    val codeBg = if (isDarkTheme) Color(0xFFFFFFFF).copy(alpha = 0.11f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    val codeFg = if (isDarkTheme) Color(0xFF93C5FD) else Color(0xFF4338CA)
    val quoteFg = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
    val searchMatchBg = if (isDarkTheme) Color(0xFFEAB308).copy(alpha = 0.35f) else Color(0xFFFEF08A)
    val activeSearchBg = if (isDarkTheme) Color(0xFFF97316).copy(alpha = 0.72f) else Color(0xFFFB923C).copy(alpha = 0.75f)

    fun commitLine() {
        val lineEndTransformed = builder.length
        val alignment = currentAlignmentHolder[0]
        if (alignment != null && lineEndTransformed > lineStartTransformed) {
            builder.addStyle(ParagraphStyle(textAlign = alignment), lineStartTransformed, lineEndTransformed)
        }
        lineStartTransformed = lineEndTransformed
    }

    while (i < len) {
        // 1. HTML Table Block
        if (!inCodeBlock && original.startsWith("<table", i)) {
            val tableEnd = original.indexOf("</table>", i)
            if (tableEnd != -1) {
                val tableHtml = original.substring(i, tableEnd + 8)
                val (visualTable, tableMapping) = parseAndFormatHtmlTable(tableHtml)
                commitLine()
                val tableStartTransformed = builder.length
                visualTable.forEachIndexed { charIdx, ch ->
                    builder.append(ch)
                    mapping.add(i + tableMapping[charIdx])
                }
                val tableEndTransformed = builder.length
                builder.addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, background = codeBg),
                    tableStartTransformed,
                    tableEndTransformed
                )
                builder.addStyle(ParagraphStyle(textAlign = TextAlign.Left), tableStartTransformed, tableEndTransformed)
                i = tableEnd + 8
                lineStartTransformed = tableEndTransformed
                atLineStart = false
                continue
            }
        }

        // 2. Code fence ```
        if (atLineStart && original.startsWith("```", i)) {
            inCodeBlock = !inCodeBlock
            // Hide fence markers on the line cleanly
            val fenceEnd = original.indexOf('\n', i).let { if (it == -1) len else it }
            i = fenceEnd
            if (i < len && original[i] == '\n') {
                builder.append('\n')
                mapping.add(i)
                commitLine()
                currentAlignmentHolder[0] = activeAlignment
                currentHeadingLevel = 0
                currentLineQuote = false
                atLineStart = true
                i++
            }
            continue
        }

        // 3. Line-start block prefixes (Headings, Quotes, Dividers)
        if (atLineStart && !inCodeBlock) {
            if (original.startsWith("### ", i)) {
                currentHeadingLevel = 3
                atLineStart = false
                i += 4
                continue
            } else if (original.startsWith("## ", i)) {
                currentHeadingLevel = 2
                atLineStart = false
                i += 3
                continue
            } else if (original.startsWith("# ", i)) {
                currentHeadingLevel = 1
                atLineStart = false
                i += 2
                continue
            } else if (original.startsWith("> ", i)) {
                currentLineQuote = true
                val barStart = builder.length
                builder.append("▎ ")
                mapping.add(i)
                mapping.add(i + 1)
                builder.addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold), barStart, builder.length)
                atLineStart = false
                i += 2
                continue
            } else if (original.startsWith("---", i)) {
                val afterTriple = i + 3
                val isStandaloneDivider = afterTriple == len || original[afterTriple] == '\n'
                if (isStandaloneDivider) {
                    val divStart = builder.length
                    val rule = "──────────────"
                    rule.forEachIndexed { idx, ch ->
                        builder.append(ch)
                        mapping.add((i + (idx % 3)).coerceAtMost(len - 1))
                    }
                    builder.addStyle(SpanStyle(color = accentColor.copy(alpha = 0.5f)), divStart, builder.length)
                    atLineStart = false
                    i += 3
                    continue
                }
            }
        }

        // 4. Alignment tags
        if (!inCodeBlock) {
            if (original.startsWith("<div align=\"center\">", i)) {
                activeAlignment = TextAlign.Center
                currentAlignmentHolder[0] = TextAlign.Center
                i += 20
                continue
            }
            if (original.startsWith("<div align=\"right\">", i)) {
                activeAlignment = TextAlign.Right
                currentAlignmentHolder[0] = TextAlign.Right
                i += 19
                continue
            }
            if (original.startsWith("<div align=\"left\">", i)) {
                activeAlignment = TextAlign.Left
                currentAlignmentHolder[0] = TextAlign.Left
                i += 18
                continue
            }
            if (original.startsWith("</div>", i)) {
                activeAlignment = null
                i += 6
                continue
            }

            // 5. Checkboxes
            if (original.startsWith("[ ]", i)) {
                val boxStart = builder.length
                builder.append("☐")
                mapping.add(i)
                builder.addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold), boxStart, builder.length)
                atLineStart = false
                i += 3
                continue
            }
            if (original.startsWith("[x]", i) || original.startsWith("[X]", i)) {
                val boxStart = builder.length
                builder.append("☑")
                mapping.add(i)
                builder.addStyle(SpanStyle(color = Color(0xFF16A34A), fontWeight = FontWeight.Bold), boxStart, builder.length)
                atLineStart = false
                i += 3
                continue
            }

            // 6. Inline Markdown / HTML tags
            if (original.startsWith("**", i)) { activeBold = !activeBold; i += 2; continue }
            if (original.startsWith("~~", i)) { activeStrike = !activeStrike; i += 2; continue }
            if (original.startsWith("==", i)) { activeHighlight = !activeHighlight; i += 2; continue }
            if (original.startsWith("`", i)) { activeInlineCode = !activeInlineCode; i += 1; continue }
            if (original.startsWith("*", i)) { activeItalic = !activeItalic; i += 1; continue }
            if (original.startsWith("<u>", i)) { activeUnderline = true; i += 3; continue }
            if (original.startsWith("</u>", i)) { activeUnderline = false; i += 4; continue }
        }

        // Normal character
        val ch = original[i]
        val startStyle = builder.length
        builder.append(ch)
        mapping.add(i)
        val endStyle = builder.length

        if (ch == '\n') {
            commitLine()
            currentAlignmentHolder[0] = activeAlignment
            currentHeadingLevel = 0
            currentLineQuote = false
            atLineStart = true
        } else {
            atLineStart = false
            // Apply heading / quote / code block style
            when (currentHeadingLevel) {
                1 -> builder.addStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold), startStyle, endStyle)
                2 -> builder.addStyle(SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold), startStyle, endStyle)
                3 -> builder.addStyle(SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = accentColor), startStyle, endStyle)
            }
            if (currentLineQuote) {
                builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = quoteFg), startStyle, endStyle)
            }
            if (inCodeBlock || activeInlineCode) {
                builder.addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, background = codeBg, color = codeFg),
                    startStyle,
                    endStyle
                )
            }
            if (activeBold) builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), startStyle, endStyle)
            if (activeItalic) builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), startStyle, endStyle)
            if (activeUnderline) builder.addStyle(SpanStyle(textDecoration = TextDecoration.Underline), startStyle, endStyle)
            if (activeStrike) builder.addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), startStyle, endStyle)
            if (activeHighlight) builder.addStyle(SpanStyle(background = highlightBg), startStyle, endStyle)

            // Find-in-Note highlight overlay
            if (activeSearchRange != null && i in activeSearchRange) {
                builder.addStyle(SpanStyle(background = activeSearchBg, fontWeight = FontWeight.Bold), startStyle, endStyle)
            } else if (searchRanges.isNotEmpty() && searchRanges.any { i in it }) {
                builder.addStyle(SpanStyle(background = searchMatchBg), startStyle, endStyle)
            }
        }
        i++
    }

    commitLine()
    return Pair(builder.toAnnotatedString(), mapping)
}

class MarkdownVisualTransformation(
    private val isDarkTheme: Boolean = false,
    private val accentColor: Color = Color(0xFF7C3AED),
    private val searchRanges: List<IntRange> = emptyList(),
    private val activeSearchRange: IntRange? = null
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val (transformedAnnotatedString, mapping) = transformContentGlobally(
            original = original,
            isDarkTheme = isDarkTheme,
            accentColor = accentColor,
            searchRanges = searchRanges,
            activeSearchRange = activeSearchRange
        )

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                if (offset >= original.length) return transformedAnnotatedString.length
                val index = mapping.indexOfFirst { it >= offset }
                return (if (index == -1) transformedAnnotatedString.length else index)
                    .coerceIn(0, transformedAnnotatedString.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0 || mapping.isEmpty()) return 0
                if (offset >= mapping.size) return (mapping.last() + 1).coerceAtMost(original.length)
                return mapping[offset].coerceIn(0, original.length)
            }
        }
        return TransformedText(transformedAnnotatedString, offsetMapping)
    }
}

fun parseMarkdownToAnnotatedString(
    original: String,
    isDarkTheme: Boolean = false,
    accentColor: Color = Color(0xFF7C3AED)
): AnnotatedString = transformContentGlobally(
    original = original,
    isDarkTheme = isDarkTheme,
    accentColor = accentColor
).first

// ==========================================
// 5. READ PREVIEW BLOCK PARSER
// ==========================================

sealed class NoteReadBlock {
    data class Heading(val level: Int, val text: String) : NoteReadBlock()
    data class Checklist(val lineIndex: Int, val checked: Boolean, val text: String) : NoteReadBlock()
    data class Bullet(val text: String) : NoteReadBlock()
    data class Numbered(val numberLabel: String, val text: String) : NoteReadBlock()
    data class Quote(val text: String) : NoteReadBlock()
    object Divider : NoteReadBlock()
    data class CodeBlock(val code: String) : NoteReadBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : NoteReadBlock()
    data class Paragraph(val text: String, val align: TextAlign = TextAlign.Start) : NoteReadBlock()
}

fun parseReadModeBlocks(content: String): List<NoteReadBlock> {
    if (content.isBlank()) return emptyList()
    val blocks = mutableListOf<NoteReadBlock>()
    val lines = content.split("\n")
    var idx = 0
    val numberRegex = Regex("^(\\d+\\.)\\s+(.*)$")

    while (idx < lines.size) {
        val rawLine = lines[idx]
        val trimmed = rawLine.trim()

        // HTML table block (may span multiple lines)
        if (trimmed.startsWith("<table")) {
            val sb = StringBuilder(rawLine)
            while (!sb.contains("</table>") && idx + 1 < lines.size) {
                idx++
                sb.append("\n").append(lines[idx])
            }
            val parsedRows = extractHtmlTableRows(sb.toString())
            if (parsedRows.isNotEmpty()) {
                val headers = parsedRows.first().map { it.text }
                val dataRows = parsedRows.drop(1).map { r -> r.map { it.text } }
                blocks.add(NoteReadBlock.Table(headers, dataRows))
            }
            idx++
            continue
        }

        // Fenced code block ```
        if (trimmed.startsWith("```")) {
            val codeLines = mutableListOf<String>()
            idx++
            while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                codeLines.add(lines[idx])
                idx++
            }
            blocks.add(NoteReadBlock.CodeBlock(codeLines.joinToString("\n")))
            idx++
            continue
        }

        if (trimmed.isEmpty()) {
            idx++
            continue
        }

        when {
            trimmed == "---" -> blocks.add(NoteReadBlock.Divider)
            trimmed.startsWith("### ") -> blocks.add(NoteReadBlock.Heading(3, trimmed.drop(4)))
            trimmed.startsWith("## ") -> blocks.add(NoteReadBlock.Heading(2, trimmed.drop(3)))
            trimmed.startsWith("# ") -> blocks.add(NoteReadBlock.Heading(1, trimmed.drop(2)))
            trimmed.startsWith("[ ]") -> blocks.add(NoteReadBlock.Checklist(idx, false, trimmed.drop(3).trimStart()))
            trimmed.startsWith("[x]", ignoreCase = true) -> blocks.add(NoteReadBlock.Checklist(idx, true, trimmed.drop(3).trimStart()))
            trimmed.startsWith("• ") -> blocks.add(NoteReadBlock.Bullet(trimmed.drop(2)))
            trimmed.startsWith("- ") -> blocks.add(NoteReadBlock.Bullet(trimmed.drop(2)))
            trimmed.startsWith("> ") -> blocks.add(NoteReadBlock.Quote(trimmed.drop(2)))
            else -> {
                val numMatch = numberRegex.find(trimmed)
                if (numMatch != null) {
                    blocks.add(NoteReadBlock.Numbered(numMatch.groupValues[1], numMatch.groupValues[2]))
                } else {
                    val align = when {
                        trimmed.contains("<div align=\"center\">") -> TextAlign.Center
                        trimmed.contains("<div align=\"right\">") -> TextAlign.Right
                        trimmed.contains("<div align=\"left\">") -> TextAlign.Left
                        else -> TextAlign.Start
                    }
                    val cleaned = trimmed
                        .replace("<div align=\"center\">", "")
                        .replace("<div align=\"right\">", "")
                        .replace("<div align=\"left\">", "")
                        .replace("</div>", "")
                    blocks.add(NoteReadBlock.Paragraph(cleaned, align))
                }
            }
        }
        idx++
    }
    return blocks
}

// ==========================================
// 6. CLEAN PLAIN-TEXT EXPORT & SHARE
// ==========================================

fun convertNoteToCleanPlainText(title: String, content: String): String {
    val sb = StringBuilder()
    if (title.isNotBlank()) {
        sb.append(title.trim()).append("\n")
        sb.append("─".repeat(minOf(title.trim().length, 32))).append("\n\n")
    }

    var body = content
    // Replace HTML tables with clean visual tables
    while (true) {
        val tStart = body.indexOf("<table")
        if (tStart == -1) break
        val tEnd = body.indexOf("</table>", tStart)
        if (tEnd == -1) break
        val tableText = parseAndFormatHtmlTable(body.substring(tStart, tEnd + 8)).first
        body = body.substring(0, tStart) + tableText + body.substring(tEnd + 8)
    }

    body = body
        .replace("<div align=\"center\">", "")
        .replace("<div align=\"right\">", "")
        .replace("<div align=\"left\">", "")
        .replace("</div>", "")
        .replace("<u>", "")
        .replace("</u>", "")
        .replace("**", "")
        .replace("~~", "")
        .replace("==", "")
        .replace("```", "")
        .replace("`", "")
        .replace("[ ]", "☐")
        .replace("[x]", "☑")
        .replace("[X]", "☑")
        .lines()
        .joinToString("\n") { line ->
            val t = line.trimStart()
            when {
                t.startsWith("### ") -> t.drop(4)
                t.startsWith("## ") -> t.drop(3)
                t.startsWith("# ") -> t.drop(2)
                t.startsWith("> ") -> "“${t.drop(2)}”"
                t == "---" -> "──────────────"
                else -> line.replace("*", "")
            }
        }

    sb.append(body.trim())
    return sb.toString().trim()
}

fun shareNoteAsCleanText(context: Context, title: String, content: String) {
    val cleanText = convertNoteToCleanPlainText(title, content)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "TrackWise Note" })
        putExtra(Intent.EXTRA_TEXT, cleanText)
    }
    context.startActivity(Intent.createChooser(intent, "Share Note"))
}
