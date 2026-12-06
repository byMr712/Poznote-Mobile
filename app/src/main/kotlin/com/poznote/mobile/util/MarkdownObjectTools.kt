package com.poznote.mobile.util

/** Removes or rewrites the Markdown/HTML object a note shows inline. */
object MarkdownObjectTools {
    private val imageMarkdown = Regex("""!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
    private val htmlImage = Regex("""(?is)<img\b[^>]*>""")
    private val srcAttribute = Regex("""(?is)\bsrc\s*=\s*["']([^"']*)["']""")

    /** Removes the image whose source is [src] (Markdown or HTML form). */
    fun removeImage(content: String, src: String): String? {
        if (src.isBlank()) return null
        var removed = false
        var result = imageMarkdown.replace(content) { match ->
            if (match.groupValues[2].trim() == src) {
                removed = true
                ""
            } else {
                match.value
            }
        }
        if (removed) return tidy(result)
        result = htmlImage.replace(content) { match ->
            val imageSrc = srcAttribute.find(match.value)?.groupValues?.get(1)?.trim()
            if (imageSrc == src) {
                removed = true
                ""
            } else {
                match.value
            }
        }
        return if (removed) tidy(result) else null
    }

    /** Replaces the source of every image that pointed at [oldSrc]. */
    fun replaceImageSource(content: String, oldSrc: String, newSrc: String): String? {
        if (oldSrc.isBlank()) return null
        var replaced = false
        var result = content.replace("]($oldSrc", "]($newSrc")
        if (result != content) replaced = true
        listOf("\"$oldSrc\"", "'$oldSrc'").forEach { quoted ->
            val updated = result.replace(quoted, quoted.first() + newSrc + quoted.first())
            if (updated != result) {
                replaced = true
                result = updated
            }
        }
        return if (replaced) result else null
    }

    /** Removes the line that holds an attachment, an embed or a link. */
    fun removeLineContaining(content: String, needle: String): String? {
        if (needle.isBlank()) return null
        val lines = content.split("\n").toMutableList()
        val index = lines.indexOfFirst { it.contains(needle) }
        if (index < 0) return null
        lines.removeAt(index)
        return tidy(lines.joinToString("\n"))
    }

    /**
     * Removes an HTML block (the opening and closing tag may sit on different
     * lines) that starts with [openingNeedle].
     */
    fun removeHtmlBlock(content: String, openingNeedle: String): String? {
        if (openingNeedle.isBlank()) return null
        val lines = content.split("\n").toMutableList()
        val start = lines.indexOfFirst { it.contains(openingNeedle) }
        if (start < 0) return null
        var end = start
        while (end < lines.size && !lines[end].contains("</div>", ignoreCase = true)) {
            end += 1
        }
        if (end >= lines.size) end = start
        repeat(end - start + 1) { lines.removeAt(start) }
        return tidy(lines.joinToString("\n"))
    }

    /** Removes `![[Title]]` / `![[Title#Section]]` on a line of its own. */
    fun removeWikiEmbed(content: String, title: String): String? {
        if (title.isBlank()) return null
        val lines = content.split("\n").toMutableList()
        val index = lines.indexOfFirst { line ->
            val match = Regex("""^\s*!\[\[([^\]|#]+)(?:#[^\]|]*)?(?:\|[^\]]*)?\]\]\s*$""").find(line)
            match != null && match.groupValues[1].trim() == title.trim()
        }
        if (index < 0) return null
        lines.removeAt(index)
        return tidy(lines.joinToString("\n"))
    }

    private fun tidy(content: String): String =
        content
            .replace(Regex("""(?m)^[ \t]+$"""), "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trimStart('\n')
}
