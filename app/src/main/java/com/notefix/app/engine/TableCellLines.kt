package com.notefix.app.engine

/**
 * Structured representation of one logical line inside a table cell so nested and
 * wrapped bullet/numbered lists render with consistent hanging indentation across
 * the in-app Compose preview, PDF/PNG exports, and HTML output.
 */
data class TableCellLine(
    val depth: Int,
    val marker: String?,
    val markerBold: Boolean,
    val isOrdered: Boolean,
    val content: List<InlineSpan>,
)

private val TABLE_BULLET_GLYPHS = listOf("•", "◦", "▪")
private val TABLE_ORDERED_REGEX = Regex("^(\\d+[.)]|[a-zA-Z][.)])\\s+")
private val TABLE_BULLET_REGEX = Regex("^([-*•◦▪])\\s+")

internal fun bulletGlyphForTableDepth(depth: Int): String =
    TABLE_BULLET_GLYPHS[depth.coerceIn(0, TABLE_BULLET_GLYPHS.lastIndex)]

internal fun hasStructuredTableCellLines(spans: List<InlineSpan>): Boolean {
    val lines = parseTableCellLines(spans)
    return lines.any { it.marker != null || it.depth > 0 }
}

/**
 * Splits a table cell's [InlineSpan] sequence on newlines and extracts list markers
 * (`•`, `◦`, `▪`, `-`, `*`, `1.`, `a)`) plus nesting depth from leading spaces/tabs.
 */
fun parseTableCellLines(spans: List<InlineSpan>): List<TableCellLine> {
    val rawLines = splitSpansByNewline(spans)
    return rawLines.map { lineSpans -> classifyTableCellLine(lineSpans) }
}

private fun splitSpansByNewline(spans: List<InlineSpan>): List<List<InlineSpan>> {
    val lines = mutableListOf<MutableList<InlineSpan>>(mutableListOf())
    for (span in spans) {
        if (span.text.isEmpty()) continue
        val parts = span.text.split('\n')
        for (i in parts.indices) {
            if (i > 0) {
                lines.add(mutableListOf())
            }
            if (parts[i].isNotEmpty()) {
                lines.last().add(span.copy(text = parts[i]))
            }
        }
    }
    return lines
}

private fun classifyTableCellLine(rawLine: List<InlineSpan>): TableCellLine {
    if (rawLine.isEmpty()) {
        return TableCellLine(depth = 0, marker = null, markerBold = false, isOrdered = false, content = emptyList())
    }

    // 1. Measure and strip leading whitespace across initial spans (outside code spans)
    var indentCols = 0
    val afterIndent = mutableListOf<InlineSpan>()
    var consumingIndent = true
    for (span in rawLine) {
        if (!consumingIndent) {
            afterIndent.add(span)
            continue
        }
        if (span.code) {
            consumingIndent = false
            afterIndent.add(span)
            continue
        }
        var idx = 0
        while (idx < span.text.length && (span.text[idx] == ' ' || span.text[idx] == '\t')) {
            indentCols += if (span.text[idx] == '\t') 2 else 1
            idx++
        }
        if (idx < span.text.length) {
            consumingIndent = false
            afterIndent.add(span.copy(text = span.text.substring(idx)))
        }
    }

    val depth = (indentCols / 2).coerceIn(0, 4)
    val first = afterIndent.firstOrNull()
        ?: return TableCellLine(depth = depth, marker = null, markerBold = false, isOrdered = false, content = emptyList())

    if (first.code) {
        return TableCellLine(depth = depth, marker = null, markerBold = false, isOrdered = false, content = afterIndent)
    }

    // Build flat prefix string (up to ~12 chars, stopping at code span) to catch markers split
    // across bold boundaries like `**1.** Item` or `**-** Item`
    val prefixBuilder = StringBuilder()
    for (span in afterIndent) {
        if (span.code || prefixBuilder.length >= 12) break
        prefixBuilder.append(span.text)
    }
    val prefix = prefixBuilder.toString()

    // 2. Check bullet markers (`- `, `* `, `• `, `◦ `, `▪ `)
    val bulletMatch = TABLE_BULLET_REGEX.find(prefix)
    if (bulletMatch != null) {
        val rawMarker = bulletMatch.groupValues[1]
        val displayMarker = when (rawMarker) {
            "-", "*" -> bulletGlyphForTableDepth(depth)
            else -> rawMarker
        }
        val markerBold = first.bold
        val content = dropLeadingChars(afterIndent, bulletMatch.value.length)
        return TableCellLine(
            depth = depth,
            marker = displayMarker,
            markerBold = markerBold,
            isOrdered = false,
            content = content,
        )
    }

    // 3. Check ordered markers (`1. `, `2) `, `a. `)
    val orderedMatch = TABLE_ORDERED_REGEX.find(prefix)
    if (orderedMatch != null) {
        val markerText = orderedMatch.groupValues[1]
        val markerBold = first.bold
        val content = dropLeadingChars(afterIndent, orderedMatch.value.length)
        return TableCellLine(
            depth = depth,
            marker = markerText,
            markerBold = markerBold,
            isOrdered = true,
            content = content,
        )
    }

    return TableCellLine(depth = depth, marker = null, markerBold = false, isOrdered = false, content = afterIndent)
}

private fun dropLeadingChars(spans: List<InlineSpan>, count: Int): List<InlineSpan> {
    var remaining = count
    val out = mutableListOf<InlineSpan>()
    for (span in spans) {
        if (remaining <= 0) {
            out.add(span)
            continue
        }
        if (span.text.length <= remaining) {
            remaining -= span.text.length
        } else {
            out.add(span.copy(text = span.text.substring(remaining)))
            remaining = 0
        }
    }
    return out
}
