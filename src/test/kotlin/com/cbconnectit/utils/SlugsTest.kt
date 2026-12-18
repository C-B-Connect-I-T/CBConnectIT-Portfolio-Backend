package com.cbconnectit.utils

import org.junit.jupiter.api.Test
import java.util.*
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SlugsTest {

    // <editor-fold desc="canonicalize">
    @Test
    fun `canonicalize lowercases and joins words with single hyphens`() {
        assertEquals("kotlin-multiplatform-app", Slugs.canonicalize("  Kotlin   Multiplatform -- App! ", "project"))
    }

    @Test
    fun `canonicalize folds diacritics to ASCII`() {
        assertEquals("cafe-coordinatie-uber-ete", Slugs.canonicalize("Café Coördinatie Über Été", "project"))
    }

    @Test
    fun `canonicalize keeps digits`() {
        assertEquals("android-14-ios-17", Slugs.canonicalize("Android 14 & iOS 17", "project"))
    }

    @Test
    fun `canonicalize falls back when nothing usable is left`() {
        assertEquals("tag", Slugs.canonicalize("#++", "tag"))
        assertEquals("tag", Slugs.canonicalize("   ", "tag"))
    }

    @Test
    fun `canonicalize falls back for a reserved slug`() {
        assertEquals("service", Slugs.canonicalize("Overview", "service", reserved = setOf("overview")))
    }

    @Test
    fun `canonicalize caps the length and drops a trailing hyphen left by the cut`() {
        val title = "a".repeat(Slugs.MAX_LENGTH - 1) + " bcd"
        val slug = Slugs.canonicalize(title, "project")

        assertEquals("a".repeat(Slugs.MAX_LENGTH - 1), slug)
        assertTrue(slug.length <= Slugs.MAX_LENGTH)
    }
    // </editor-fold>

    // <editor-fold desc="withNumericSuffix">
    @Test
    fun `withNumericSuffix appends the suffix`() {
        assertEquals("my-project-2", Slugs.withNumericSuffix("my-project", 2, "project"))
    }

    @Test
    fun `withNumericSuffix shortens a long base so the result stays within the maximum length`() {
        val slug = Slugs.withNumericSuffix("a".repeat(Slugs.MAX_LENGTH), 12, "project")

        assertEquals(Slugs.MAX_LENGTH, slug.length)
        assertTrue(slug.endsWith("-12"))
    }
    // </editor-fold>

    // <editor-fold desc="generateUnique">
    @Test
    fun `generateUnique returns the readable base when it is free`() {
        assertEquals("my-project", Slugs.generateUnique("My Project", "project") { false })
    }

    @Test
    fun `generateUnique adds the first free numeric suffix on collision`() {
        val taken = setOf("my-project", "my-project-2")

        assertEquals("my-project-3", Slugs.generateUnique("My Project", "project") { it in taken })
    }
    // </editor-fold>

    // <editor-fold desc="findBySlugOrId">
    @Test
    fun `findBySlugOrId uses the id for a UUID and skips the slug lookup`() {
        val id = UUID.randomUUID()
        var slugLookups = 0

        val result = findBySlugOrId(id.toString(), { if (it == id) "by-id" else null }, { slugLookups++; "by-slug" })

        assertEquals("by-id", result)
        assertEquals(0, slugLookups)
    }

    @Test
    fun `findBySlugOrId uses the slug for anything that is not a UUID`() {
        val result = findBySlugOrId("my-project", { "by-id" }, { if (it == "my-project") "by-slug" else null })

        assertEquals("by-slug", result)
    }

    @Test
    fun `findBySlugOrId falls back to the slug when a UUID-like identifier is no id`() {
        val result = findBySlugOrId("1-2-3-4-5", { null }, { if (it == "1-2-3-4-5") "by-slug" else null })

        assertEquals("by-slug", result)
    }

    @Test
    fun `findBySlugOrId returns null when neither lookup matches`() {
        assertNull(findBySlugOrId<String>(UUID.randomUUID().toString(), { null }, { null }))
    }
    // </editor-fold>
}
