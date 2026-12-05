package com.poznote.mobile.data

/**
 * Converts HTML stored by the old rich-text editor into Markdown. It runs once
 * when the local database is upgraded to the Markdown-only model of Poznote 7,
 * so an existing local note keeps its headings, lists, emphasis, links and
 * code blocks instead of turning into one plain paragraph.
 *
 * The converter covers the tags the built-in editor produced. A tag it does
 * not know is dropped, but its text is kept.
 */
object HtmlToMarkdown {

    private data class ListState(val ordered: Boolean, var counter: Int = 0)

    fun convert(html: String): String {
        if (html.isBlank()) return ""
        val source = html.replace(Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>"), "")
        val out = StringBuilder()
        val lists = ArrayDeque<ListState>()
        var inPre = false
        var preLang = ""
        var preBody = StringBuilder()
        var linkHref: String? = null
        var linkBody = StringBuilder()

        fun atBlankLine(): Boolean =
            out.length >= 2 && out[out.length - 1] == '\n' && out[out.length - 2] == '\n'

        fun trimSpaces() {
            while (out.isNotEmpty() && out.last() == ' ') out.setLength(out.length - 1)
        }

        fun newline() {
            trimSpaces()
            if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
        }

        fun blankLine() {
            newline()
            if (out.isNotEmpty() && !atBlankLine()) out.append('\n')
        }

        fun flushLink() {
            val href = linkHref ?: return
            out.append('[').append(linkBody.toString().trim()).append("](").append(href).append(')')
            linkHref = null
            linkBody = StringBuilder()
        }

        fun appendText(raw: String) {
            if (inPre) {
                preBody.append(decodeEntities(raw))
                return
            }
            val decoded = decodeEntities(raw)
            if (linkHref != null) {
                linkBody.append(decoded)
                return
            }
            var text = decoded.replace(Regex("[\\t\\r\\n ]+"), " ")
            if (text.isEmpty()) return
            if (out.isEmpty() || out.last() == '\n' || out.last() == ' ') text = text.trimStart()
            out.append(text)
        }

        for (match in Regex("(?s)<[^>]+>|[^<]+").findAll(source)) {
            val token = match.value
            if (!token.startsWith("<")) {
                appendText(token)
                continue
            }
            if (token.startsWith("<!--")) continue
            val endTag = token.startsWith("</")
            val name = Regex("^</?\\s*([a-zA-Z0-9]+)").find(token)
                ?.groupValues?.get(1)?.lowercase() ?: continue

            fun attr(key: String): String {
                val pattern = Regex(
                    "(?i)\\b" + Regex.escape(key) +
                        "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))",
                )
                val found = pattern.find(token) ?: return ""
                return found.groupValues[1]
                    .ifEmpty { found.groupValues[2] }
                    .ifEmpty { found.groupValues[3] }
            }

            if (inPre) {
                when {
                    name == "pre" && endTag -> {
                        blankLine()
                        out.append("```").append(preLang).append('\n')
                        out.append(preBody.toString().trim('\n'))
                        newline()
                        out.append("```")
                        blankLine()
                        inPre = false
                        preLang = ""
                        preBody = StringBuilder()
                    }
                    name == "code" && !endTag -> {
                        preLang = attr("class").substringAfter("language-", "").trim()
                    }
                    name == "br" && !endTag -> preBody.append('\n')
                }
                continue
            }

            when (name) {
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    if (endTag) {
                        blankLine()
                    } else {
                        blankLine()
                        out.append("#".repeat(name[1].digitToInt())).append(' ')
                    }
                }
                "p", "div", "section", "article", "header", "footer", "figure", "figcaption" -> {
                    if (endTag) blankLine()
                }
                "br" -> if (!endTag) newline()
                "hr" -> if (!endTag) {
                    blankLine()
                    out.append("---")
                    blankLine()
                }
                "strong", "b" -> out.append("**")
                "em", "i" -> out.append("*")
                "del", "s", "strike" -> out.append("~~")
                "pre" -> if (!endTag) {
                    blankLine()
                    inPre = true
                    preLang = ""
                    preBody = StringBuilder()
                }
                "code" -> out.append('`')
                "a" -> if (!endTag) {
                    flushLink()
                    linkHref = attr("href").takeIf { it.isNotBlank() }
                    linkBody = StringBuilder()
                } else {
                    flushLink()
                }
                "img" -> if (!endTag) {
                    val src = attr("src")
                    if (src.isNotBlank()) {
                        out.append("![").append(attr("alt")).append("](").append(src).append(')')
                    }
                }
                "ul", "ol" -> if (!endTag) {
                    newline()
                    lists.addLast(ListState(ordered = name == "ol"))
                } else {
                    lists.removeLastOrNull()
                    newline()
                }
                "li" -> if (!endTag) {
                    newline()
                    repeat((lists.size - 1).coerceAtLeast(0)) { out.append("  ") }
                    val state = lists.lastOrNull()
                    if (state?.ordered == true) {
                        state.counter += 1
                        out.append(state.counter).append(". ")
                    } else {
                        out.append("- ")
                    }
                } else {
                    newline()
                }
                "tr" -> newline()
                "td", "th" -> if (endTag) out.append(" | ")
            }
        }

        if (inPre) {
            blankLine()
            out.append("```").append(preLang).append('\n')
            out.append(preBody.toString().trim('\n'))
            newline()
            out.append("```")
        }
        flushLink()
        return cleanup(out.toString())
    }

    private fun cleanup(raw: String): String =
        raw.lineSequence()
            .map { line ->
                val trimmed = line.trimEnd()
                if (trimmed.endsWith(" |")) trimmed.dropLast(2).trimEnd() else trimmed
            }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    private fun decodeEntities(value: String): String {
        if (!value.contains('&')) return value
        val named = mapOf(
            "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
            "nbsp" to " ", "ndash" to "–", "mdash" to "—", "hellip" to "…",
            "laquo" to "«", "raquo" to "»", "copy" to "©", "reg" to "®", "trade" to "™",
        )
        return Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);").replace(value) { match ->
            val body = match.groupValues[1]
            when {
                body.startsWith("#x", ignoreCase = true) ->
                    body.drop(2).toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: match.value
                body.startsWith("#") ->
                    body.drop(1).toIntOrNull()?.let { String(Character.toChars(it)) } ?: match.value
                else -> named[body.lowercase()] ?: match.value
            }
        }
    }
}
