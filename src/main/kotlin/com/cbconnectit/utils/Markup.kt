package com.cbconnectit.utils

/**
 * Escaping and plain-text helpers for the markup the backend renders itself: the sitemaps and the Crawler Pages.
 * Every piece of content (titles, descriptions, URLs) goes through one of these before it lands in XML or HTML.
 */
object Markup {

    private const val ELLIPSIS = "…"

    // A `<br>` in any spelling, with the newline that may sit next to it in the source: together they are one break
    private val htmlLineBreak = Regex("(?:\\r?\\n[ \\t]*)?<br\\s*/?>(?:[ \\t]*\\r?\\n)?", RegexOption.IGNORE_CASE)
    private val htmlLink = Regex("<a\\s[^>]*>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val markdownImage = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val markdownLink = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val markdownHeading = Regex("(?m)^\\s{0,3}#{1,6}\\s+")
    private val markdownQuote = Regex("(?m)^\\s{0,3}>\\s?")
    private val markdownEmphasis = Regex("\\*\\*|__|`+")
    private val blankLines = Regex("\\n\\s*\\n")
    private val whitespace = Regex("\\s+")

    /** Escapes text for an HTML text node or a double- or single-quoted attribute value. */
    fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    /** Escapes text for an XML text node or attribute value. */
    fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    /**
     * Makes serialized JSON safe to embed in an HTML `<script>` element: `<`, `>` and `&` only occur inside JSON
     * strings, where their unicode escapes mean the same, so a value can never close the script element.
     */
    fun scriptSafeJson(json: String): String = json
        .replace("<", "\\u003c")
        .replace(">", "\\u003e")
        .replace("&", "\\u0026")

    /**
     * Strips the Markdown the admin writes descriptions in (links, images, headings, quotes, bold and code
     * markers) down to readable text. Single `*` and `_` are kept: they show up in ordinary words too.
     * A stored `<br>` becomes a newline and an `<a>` its text; any other HTML is kept, for the caller to escape.
     */
    fun markdownToPlainText(markdown: String): String = markdown
        .replace(htmlLineBreak, "\n")
        .replace(htmlLink, "$1")
        .replace(markdownImage, "$1")
        .replace(markdownLink, "$1")
        .replace(markdownHeading, "")
        .replace(markdownQuote, "")
        .replace(markdownEmphasis, "")
        .trim()

    /** Splits Markdown into its paragraphs (separated by blank lines or `<br><br>`) as plain text, dropping empty ones. */
    fun markdownParagraphs(markdown: String): List<String> = markdown
        .replace(htmlLineBreak, "\n")
        .replace("\r\n", "\n")
        .split(blankLines)
        .map { markdownToPlainText(it) }
        .filter { it.isNotBlank() }

    /** Collapses [text] to one line and cuts it at a word boundary so it is at most [maxLength] characters long. */
    fun summarize(text: String, maxLength: Int): String {
        val singleLine = markdownToPlainText(text).replace(whitespace, " ").trim()
        if (singleLine.length <= maxLength) return singleLine

        val cut = singleLine.take(maxLength - ELLIPSIS.length)
        val wordBoundary = cut.lastIndexOf(' ').takeIf { it > maxLength / 2 } ?: cut.length
        return cut.take(wordBoundary).trimEnd(' ', ',', ';', ':', '.', '-') + ELLIPSIS
    }

    /** Returns [value] trimmed when it is an absolute http(s) URL, or null, so no `javascript:` URL is ever linked. */
    fun safeHttpUrl(value: String?): String? = value?.trim()?.takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }
}
