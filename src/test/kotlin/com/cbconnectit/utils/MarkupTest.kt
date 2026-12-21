package com.cbconnectit.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class MarkupTest {

    // <editor-fold desc="Escaping">
    @Test
    fun `escapeHtml escapes every character that can break out of text or an attribute`() {
        assertEquals("&lt;script&gt;alert(&quot;x&quot;) &amp; &#39;y&#39;&lt;/script&gt;", Markup.escapeHtml("<script>alert(\"x\") & 'y'</script>"))
    }

    @Test
    fun `escapeXml escapes the five predefined entities`() {
        assertEquals("a &amp; b &lt;c&gt; &quot;d&quot; &apos;e&apos;", Markup.escapeXml("a & b <c> \"d\" 'e'"))
    }

    @Test
    fun `scriptSafeJson keeps a value from closing the script element`() {
        val json = """{"name":"</script><script>alert(1)</script> & co"}"""

        val safe = Markup.scriptSafeJson(json)

        assertFalse(safe.contains("</script>"))
        assertEquals("""{"name":"\u003c/script\u003e\u003cscript\u003ealert(1)\u003c/script\u003e \u0026 co"}""", safe)
    }
    // </editor-fold>

    // <editor-fold desc="Markdown">
    @Test
    fun `markdownToPlainText strips links, images, headings, quotes and bold markers`() {
        val markdown = "## Intro\n> Built with **Kotlin** and `Ktor`, see [the repo](https://github.com/x) ![logo](https://x/logo.png)"

        assertEquals("Intro\nBuilt with Kotlin and Ktor, see the repo logo", Markup.markdownToPlainText(markdown))
    }

    @Test
    fun `markdownToPlainText reduces HTML links to their text`() {
        val html = "On <a href=\"https://a.com#b\">Compose HTML</a> and <A HREF='https://b.com' target=_blank>Next.js</A>, <abbr>c</abbr>"

        assertEquals("On Compose HTML and Next.js, <abbr>c</abbr>", Markup.markdownToPlainText(html))
    }

    @Test
    fun `markdownToPlainText keeps single underscores and asterisks inside words`() {
        assertEquals("snake_case and 2*3", Markup.markdownToPlainText("snake_case and 2*3"))
    }

    @Test
    fun `markdownParagraphs splits on blank lines and drops empty paragraphs`() {
        val markdown = "First line\nstill first\r\n\r\n  \n\n**Second**\n\n\n"

        assertEquals(listOf("First line\nstill first", "Second"), Markup.markdownParagraphs(markdown))
    }

    @Test
    fun `markdownParagraphs reads a double br in any spelling as a paragraph break`() {
        listOf("<br><br>", "<br/><br/>", "<br /><br />", "<BR><Br />", "<br>\n<br>", "\r\n<br>\r\n<br>\r\n", "<br> <br>").forEach { breaks ->
            assertEquals(listOf("First", "Second"), Markup.markdownParagraphs("First${breaks}Second"), "for $breaks")
        }
    }

    @Test
    fun `markdownParagraphs reads a single br as a line break, also next to a newline`() {
        listOf("<br>", "<br/>", "<BR />", "<br>\n", "<br>\r\n", "\n<br>").forEach { lineBreak ->
            assertEquals(listOf("First\nSecond"), Markup.markdownParagraphs("First${lineBreak}Second"), "for $lineBreak")
        }
    }

    @Test
    fun `markdownParagraphs keeps other HTML as text`() {
        assertEquals(listOf("<b>a</b> <brand> <br onclick=x>"), Markup.markdownParagraphs("<b>a</b> <brand> <br onclick=x>"))
    }
    // </editor-fold>

    // <editor-fold desc="summarize">
    @Test
    fun `summarize keeps short text as one line`() {
        assertEquals("An app for tracking time.", Markup.summarize("An app\nfor   tracking **time**.", 160))
    }

    @Test
    fun `summarize turns a br into a space`() {
        assertEquals("One. Two. Three.", Markup.summarize("One.<br><br>Two.<br />Three.", 160))
    }

    @Test
    fun `summarize cuts long text at a word boundary and adds an ellipsis`() {
        val summary = Markup.summarize("one two three four five six seven eight nine ten", 20)

        assertEquals("one two three four…", summary)
        assertTrue(summary.length <= 20)
    }
    // </editor-fold>

    // <editor-fold desc="safeHttpUrl">
    @Test
    fun `safeHttpUrl only accepts absolute http and https URLs`() {
        assertEquals("https://github.com/x", Markup.safeHttpUrl("  https://github.com/x "))
        assertEquals("http://example.com", Markup.safeHttpUrl("http://example.com"))
        assertNull(Markup.safeHttpUrl("javascript:alert(1)"))
        assertNull(Markup.safeHttpUrl("/relative/path"))
        assertNull(Markup.safeHttpUrl(null))
    }
    // </editor-fold>

    // <editor-fold desc="SiteUrls">
    @Test
    fun `SiteUrls builds the frontend's slug URLs from CLIENT_URL without a double slash`() {
        val siteUrls = SiteUrls("https://cb-connect-it.com/")

        assertEquals("https://cb-connect-it.com", siteUrls.home)
        assertEquals("https://cb-connect-it.com/projects/time-tracker", siteUrls.project("time-tracker"))
        assertEquals("https://cb-connect-it.com/services/app-development", siteUrls.service("app-development"))
    }

    @Test
    fun `SiteUrls percent-encodes a slug that is not URL-safe`() {
        assertEquals("http://localhost:8081/projects/a%20b%2Fc", SiteUrls("http://localhost:8081").project("a b/c"))
    }
    // </editor-fold>
}
