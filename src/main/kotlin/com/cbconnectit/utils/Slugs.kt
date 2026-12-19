package com.cbconnectit.utils

import java.text.Normalizer
import java.util.*

/**
 * Canonical Slug rules (see CONTEXT.md and ADR-0003): lowercase ASCII, diacritics folded, every run of other
 * characters turned into one hyphen, at most [MAX_LENGTH] characters, and a numeric suffix (`-2`, `-3`, ...)
 * only when the readable base is taken. A slug is generated once, on create, and never changes afterwards.
 */
object Slugs {
    const val MAX_LENGTH = 80
    private const val FIRST_SUFFIX = 2

    private val nonAlphanumeric = Regex("[^a-z0-9]+")
    private val edgeHyphens = Regex("(^-+|-+$)")
    private val diacritics = Regex("\\p{M}+")

    /**
     * Turns [text] into its readable base slug. Falls back to [fallback] (for example `project`) when nothing
     * usable is left or when the result is one of the [reserved] words that would clash with a route.
     */
    fun canonicalize(text: String, fallback: String, reserved: Set<String> = emptySet()): String {
        val slug = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(diacritics, "")
            .lowercase(Locale.ROOT)
            .replace(nonAlphanumeric, "-")
            .replace(edgeHyphens, "")
            .take(MAX_LENGTH)
            .replace(edgeHyphens, "")

        return if (slug.isBlank() || slug in reserved) fallback else slug
    }

    /** Appends `-[suffix]` to [baseSlug], shortening the base first so the result stays within [MAX_LENGTH]. */
    fun withNumericSuffix(baseSlug: String, suffix: Int, fallback: String): String {
        val suffixPart = "-$suffix"
        val prefix = baseSlug
            .take((MAX_LENGTH - suffixPart.length).coerceAtLeast(1))
            .replace(edgeHyphens, "")
            .ifBlank { fallback }
        return "$prefix$suffixPart"
    }

    /**
     * Generates a slug for [text] that [isTaken] reports as free: the readable base first, then `base-2`,
     * `base-3`, ... Run it in the same transaction as the insert; the unique index catches any race.
     */
    fun generateUnique(
        text: String,
        fallback: String,
        reserved: Set<String> = emptySet(),
        isTaken: (String) -> Boolean
    ): String {
        val baseSlug = canonicalize(text, fallback, reserved)
        var candidate = baseSlug
        var suffix = FIRST_SUFFIX

        while (isTaken(candidate)) {
            candidate = withNumericSuffix(baseSlug, suffix++, fallback)
        }

        return candidate
    }
}

/**
 * Resolves a path identifier that is either an id (UUID) or a Canonical Slug. An identifier that parses as a
 * UUID is tried as an id first and, when no entity has that id, as a slug, so a slug that happens to look like
 * a UUID still resolves.
 */
fun <T> findBySlugOrId(identifier: String, findById: (UUID) -> T?, findBySlug: (String) -> T?): T? {
    val byId = runCatching { UUID.fromString(identifier) }.getOrNull()?.let(findById)
    return byId ?: findBySlug(identifier)
}
