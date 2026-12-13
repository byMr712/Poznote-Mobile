package com.poznote.mobile.util

import org.json.JSONArray
import org.json.JSONObject

data class TableData(
    val rows: List<List<String>>,
    val alignments: List<String>,
) {
    fun normalized(): TableData {
        val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val safeRows = if (rows.isEmpty()) listOf(List(columns) { "" }) else rows
        val padded = safeRows.map { row ->
            List(columns) { index -> row.getOrElse(index) { "" } }
        }
        val safeAlignments = List(columns) { index ->
            alignments.getOrElse(index) { "" }.let { value ->
                if (value == "left" || value == "center" || value == "right") value else ""
            }
        }
        return TableData(padded, safeAlignments)
    }

    companion object {
        fun fromJson(raw: String): TableData? = runCatching {
            val root = JSONObject(raw)
            val rowsJson = root.optJSONArray("rows") ?: JSONArray()
            val rows = buildList {
                for (r in 0 until rowsJson.length()) {
                    val rowJson = rowsJson.optJSONArray(r) ?: continue
                    add(buildList {
                        for (c in 0 until rowJson.length()) {
                            add(rowJson.optString(c).orEmpty())
                        }
                    })
                }
            }
            val alignJson = root.optJSONArray("aligns") ?: JSONArray()
            val aligns = buildList {
                for (c in 0 until alignJson.length()) {
                    add(alignJson.optString(c).orEmpty())
                }
            }
            TableData(rows, aligns).normalized()
        }.getOrNull()
    }
}

object MarkdownTableTools {
    private val separatorCell = Regex("^:?-{3,}:?$")
    private val columnWidthsLine = Regex("""^ {0,3}<!--\s*col-widths:.*?-->\s*$""", RegexOption.IGNORE_CASE)
    private val blockIdLine = Regex("""^ {0,3}\^[A-Za-z0-9-]{1,64}\s*$""")

    fun replaceAt(source: String, startLine: Int, tableIndex: Int, data: TableData): String? {
        val lines = source.split("\n").toMutableList()
        var start = startLine
        if (start !in lines.indices || !isTableStart(lines, start)) {
            start = findTableStart(lines, tableIndex) ?: return null
        }
        var end = start
        while (end < lines.size && lines[end].trim().let { it.isNotEmpty() && it.contains("|") }) {
            end++
        }
        if (end <= start + 1) return null
        val rendered = render(data) ?: return null
        val prefix = lines.subList(0, start)
        val suffix = lines.subList(end, lines.size)
        return (prefix + rendered + suffix).joinToString("\n")
    }

    fun removeAt(source: String, startLine: Int, tableIndex: Int): String? {
        val lines = source.split("\n").toMutableList()
        var start = startLine
        if (start !in lines.indices || !isTableStart(lines, start)) {
            start = findTableStart(lines, tableIndex) ?: return null
        }
        var end = start
        while (end < lines.size && lines[end].trim().let { it.isNotEmpty() && it.contains("|") }) {
            end++
        }
        if (end <= start + 1) return null
        // The column widths belong to this table; do not leave the comment
        // behind as visible text once the table is gone (Poznote 7.1).
        val removeStart = if (start > 0 && columnWidthsLine.matches(lines[start - 1])) start - 1 else start
        // A table can be named by a "^id" line right below it (Poznote 7.3).
        // Leaving that line would make it name the previous block instead.
        val removeEnd = if (end < lines.size && blockIdLine.matches(lines[end])) end + 1 else end
        val prefix = lines.subList(0, removeStart)
        val suffix = lines.subList(removeEnd, lines.size)
        return (prefix + suffix).joinToString("\n")
    }

    /** The Markdown source of a table, used when one is created from a toolbar. */
    fun renderMarkdown(data: TableData): String = render(data)?.joinToString("\n").orEmpty()

    private fun isTableStart(lines: List<String>, index: Int): Boolean {
        if (index !in lines.indices || index + 1 !in lines.indices) return false
        if (!lines[index].contains("|")) return false
        return isSeparator(lines[index + 1])
    }

    private fun isSeparator(line: String): Boolean {
        val cells = line.trim().trim('|').split("|").map { it.trim() }
        return cells.isNotEmpty() && cells.all { separatorCell.matches(it) }
    }

    private fun findTableStart(lines: List<String>, tableIndex: Int): Int? {
        if (tableIndex < 0) return null
        var seen = 0
        for (i in lines.indices) {
            if (isTableStart(lines, i)) {
                if (seen == tableIndex) return i
                seen++
            }
        }
        return null
    }

    private fun render(data: TableData): List<String>? {
        val normalized = data.normalized()
        val columns = normalized.rows.firstOrNull()?.size ?: return null
        if (columns == 0) return null

        fun escape(value: String): String = value
            .replace("\\", "\\\\")
            .replace("|", "\\|")
            .replace("\r", "")
            .replace("\n", "<br>")

        fun row(values: List<String>): String =
            "| " + values.joinToString(" | ") { escape(it) } + " |"

        val separator = normalized.alignments.map { alignment ->
            when (alignment) {
                "left" -> ":---"
                "center" -> ":---:"
                "right" -> "---:"
                else -> "---"
            }
        }

        return buildList {
            add(row(normalized.rows.first()))
            add(row(separator))
            for (index in 1 until normalized.rows.size) {
                add(row(normalized.rows[index]))
            }
        }
    }
}

object HtmlTableTools {
    private val tableRegex = Regex("(?is)<table\\b[^>]*>.*?</table>")

    fun replaceAt(source: String, tableIndex: Int, data: TableData): String? {
        val match = tableRegex.findAll(source).toList().getOrNull(tableIndex) ?: return null
        return source.replaceRange(match.range, render(data))
    }

    fun removeAt(source: String, tableIndex: Int): String? {
        val match = tableRegex.findAll(source).toList().getOrNull(tableIndex) ?: return null
        return source.replaceRange(match.range, "")
    }

    fun render(data: TableData): String {
        val normalized = data.normalized()
        val columns = normalized.rows.firstOrNull()?.size ?: 0

        fun escape(value: String): String = value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("\r", "")
            .replace("\n", "<br>")

        fun alignmentStyle(index: Int): String {
            val alignment = normalized.alignments.getOrElse(index) { "" }
            return if (alignment.isNotEmpty()) " style=\"text-align: $alignment;\"" else ""
        }

        val html = StringBuilder("<table>")
        if (normalized.rows.isNotEmpty()) {
            html.append("<thead><tr>")
            for (c in 0 until columns) {
                html.append("<th").append(alignmentStyle(c)).append(">")
                    .append(escape(normalized.rows[0][c]))
                    .append("</th>")
            }
            html.append("</tr></thead>")
        }
        if (normalized.rows.size > 1) {
            html.append("<tbody>")
            for (r in 1 until normalized.rows.size) {
                html.append("<tr>")
                for (c in 0 until columns) {
                    html.append("<td").append(alignmentStyle(c)).append(">")
                        .append(escape(normalized.rows[r][c]))
                        .append("</td>")
                }
                html.append("</tr>")
            }
            html.append("</tbody>")
        }
        html.append("</table>")
        return html.toString()
    }
}
