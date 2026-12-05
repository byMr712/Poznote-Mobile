package com.poznote.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlToMarkdownTest {
    @Test
    fun headingsParagraphsAndEmphasis() {
        val markdown = HtmlToMarkdown.convert(
            "<h2>Что уже готово</h2><p>Заметки, <strong>папки</strong> и <em>пространства</em>.</p>",
        )
        assertEquals("## Что уже готово\n\nЗаметки, **папки** и *пространства*.", markdown)
    }

    @Test
    fun unorderedAndNestedLists() {
        val markdown = HtmlToMarkdown.convert(
            "<ul><li>Один</li><li>Два<ul><li>Вложенный</li></ul></li></ul>",
        )
        assertEquals("- Один\n- Два\n  - Вложенный", markdown)
    }

    @Test
    fun orderedListNumbersItems() {
        val markdown = HtmlToMarkdown.convert("<ol><li>Первый</li><li>Второй</li></ol>")
        assertEquals("1. Первый\n2. Второй", markdown)
    }

    @Test
    fun linksAndImages() {
        val markdown = HtmlToMarkdown.convert(
            """<p><a href="https://example.com">Сайт</a> <img src="/pic.png" alt="Схема"></p>""",
        )
        assertEquals("[Сайт](https://example.com) ![Схема](/pic.png)", markdown)
    }

    @Test
    fun fencedCodeKeepsLanguageAndBody() {
        val markdown = HtmlToMarkdown.convert(
            """<pre><code class="language-bash">./gradlew :app:assembleDebug
echo ok</code></pre>""",
        )
        assertEquals("```bash\n./gradlew :app:assembleDebug\necho ok\n```", markdown)
    }

    @Test
    fun entitiesAreDecoded() {
        assertEquals("A & B < C", HtmlToMarkdown.convert("<p>A &amp; B &lt; C</p>"))
    }

    @Test
    fun blankInputStaysEmpty() {
        assertEquals("", HtmlToMarkdown.convert(""))
    }
}
