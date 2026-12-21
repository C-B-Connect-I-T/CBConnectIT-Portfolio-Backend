package com.cbconnectit.controllers

import com.cbconnectit.domain.interfaces.IProjectDao
import com.cbconnectit.domain.interfaces.IServiceDao
import com.cbconnectit.domain.models.link.Link
import com.cbconnectit.domain.models.link.LinkType
import com.cbconnectit.domain.models.mediafile.MediaFile
import com.cbconnectit.domain.models.mediafile.MediaType
import com.cbconnectit.domain.models.tag.Tag
import com.cbconnectit.instrumentation.EnvironmentInstrumentation.givenAnEnvironment
import com.cbconnectit.instrumentation.ProjectInstrumentation.givenAProject
import com.cbconnectit.instrumentation.ServiceInstrumentation.givenAService
import com.cbconnectit.modules.seo.SeoController
import com.cbconnectit.modules.seo.SeoControllerImpl
import com.cbconnectit.modules.seo.SeoPage
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeoControllerTest : BaseControllerTest() {

    private val projectDao: IProjectDao = mockk()
    private val serviceDao: IServiceDao = mockk()
    private val controller: SeoController by lazy {
        SeoControllerImpl(projectDao, serviceDao, givenAnEnvironment())
    }

    @BeforeEach
    override fun before() {
        super.before()
        clearMocks(projectDao, serviceDao)
    }

    // <editor-fold desc="Project pages">
    @Test
    fun `a project page carries title, description, canonical, Open Graph, Twitter and JSON-LD`() {
        every { projectDao.getProjectBySlug("time-tracker") } returns givenATimeTracker()

        val page = runBlocking { controller.getProjectPage("time-tracker") }

        assertIs<SeoPage.Found>(page)
        val html = page.html
        assertTrue(html.startsWith("<!DOCTYPE html><html lang=\"en\">"))
        assertTrue(html.contains("<title>Time Tracker | C.B. Connect I.T.</title>"))
        assertTrue(html.contains("<meta name=\"description\" content=\"Track your hours from your phone.\">"))
        assertTrue(html.contains("<link rel=\"canonical\" href=\"https://cb-connect-it.com/projects/time-tracker\">"))
        assertTrue(html.contains("<meta property=\"og:url\" content=\"https://cb-connect-it.com/projects/time-tracker\">"))
        assertTrue(html.contains("<meta property=\"og:title\" content=\"Time Tracker | C.B. Connect I.T.\">"))
        assertTrue(html.contains("<meta property=\"og:image\" content=\"https://cb-connect-it.com/api/uploads/banner.png\">"))
        assertTrue(html.contains("<meta property=\"og:image:alt\" content=\"The app on a phone\">"))
        assertTrue(html.contains("<meta name=\"twitter:card\" content=\"summary_large_image\">"))

        val jsonLd = html.jsonLdBlocks()
        assertEquals(listOf("CreativeWork", "BreadcrumbList"), jsonLd.map { it.string("@type") })
        assertEquals("https://cb-connect-it.com/projects/time-tracker", jsonLd.first().string("url"))
        assertEquals("Kotlin, Android", jsonLd.first().string("keywords"))
    }

    @Test
    fun `a project page shows the visible content without Markdown markers`() {
        every { projectDao.getProjectBySlug("time-tracker") } returns givenATimeTracker()

        val html = runBlocking { controller.getProjectPage("time-tracker") }.html

        assertTrue(html.contains("<h1>Time Tracker</h1>"))
        assertTrue(html.contains("<p>Built with Kotlin.</p><p>Second paragraph<br>on two lines.</p>"))
        assertTrue(html.contains("<li>Kotlin</li><li>Android</li>"))
        assertTrue(html.contains("<a href=\"https://github.com/example/time-tracker\" rel=\"nofollow noopener\">Github: https://github.com/example/time-tracker</a>"))
        assertFalse(html.contains("javascript:"))
        assertTrue(html.contains("<a href=\"https://cb-connect-it.com/projects\">Projects</a>"))
    }

    @Test
    fun `a project page escapes user content everywhere`() {
        every { projectDao.getProjectBySlug("evil") } returns givenAProject().copy(
            title = "</title><script>alert(\"x\")</script>",
            slug = "evil",
            shortDescription = "\"><img src=x onerror=alert(1)>",
            description = "</script><script>alert(2)</script>"
        )

        val html = runBlocking { controller.getProjectPage("evil") }.html

        assertFalse(html.contains("<script>alert"))
        assertFalse(html.contains("<img src=x"))
        assertTrue(html.contains("<title>&lt;/title&gt;&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt; | C.B. Connect I.T.</title>"))
        // JSON-LD keeps the title intact for parsers while it cannot close its script element
        assertEquals("</title><script>alert(\"x\")</script>", html.jsonLdBlocks().first().string("name"))
    }

    @Test
    fun `a project page turns stored br tags into line breaks and still escapes other HTML`() {
        every { projectDao.getProjectBySlug("time-tracker") } returns givenATimeTracker().copy(
            shortDescription = "Track<br>your hours.",
            description = "First.<br><br>Second,<br/>on two lines. <img src=x onerror=alert(1)>"
        )

        val html = runBlocking { controller.getProjectPage("time-tracker") }.html

        assertTrue(html.contains("<p>Track<br>your hours.</p>"))
        assertTrue(html.contains("<p>First.</p><p>Second,<br>on two lines. &lt;img src=x onerror=alert(1)&gt;</p>"))
        assertTrue(html.contains("<meta name=\"description\" content=\"Track your hours.\">"))
        assertFalse(html.contains("&lt;br"))
    }

    @Test
    fun `an unknown project slug gives a noindex not-found page`() {
        every { projectDao.getProjectBySlug("missing") } returns null

        val page = runBlocking { controller.getProjectPage("missing") }

        assertIs<SeoPage.NotFound>(page)
        assertTrue(page.html.contains("<meta name=\"robots\" content=\"noindex\">"))
    }

    @Test
    fun `a project page is looked up by slug only`() {
        every { projectDao.getProjectBySlug(any()) } returns null
        val id = "a63a20c4-14dd-4e11-9e87-5ab361a51f65"

        val page = runBlocking { controller.getProjectPage(id) }

        assertIs<SeoPage.NotFound>(page)
        verify(exactly = 0) { projectDao.getProjectById(any()) }
    }
    // </editor-fold>

    // <editor-fold desc="Service pages">
    @Test
    fun `a service page shows the service and its sub-services`() {
        val subService = givenAService(name = "Kotlin Multiplatform").copy(description = "One codebase.")
        every { serviceDao.getServices() } returns listOf(
            givenAService(name = "App Development", subService = subService).copy(shortDescription = "Native and multiplatform apps.")
        )

        val page = runBlocking { controller.getServicePage("app-development") }

        assertIs<SeoPage.Found>(page)
        val html = page.html
        assertTrue(html.contains("<title>App Development | C.B. Connect I.T.</title>"))
        assertTrue(html.contains("<meta name=\"description\" content=\"Native and multiplatform apps.\">"))
        assertTrue(html.contains("<link rel=\"canonical\" href=\"https://cb-connect-it.com/services/app-development\">"))
        assertTrue(html.contains("<meta name=\"twitter:card\" content=\"summary\">"))
        assertTrue(html.contains("<h1>App Development</h1>"))
        assertTrue(html.contains("<section><h2>Kotlin Multiplatform</h2><p>One codebase.</p></section>"))
        assertEquals(listOf("Service", "BreadcrumbList"), html.jsonLdBlocks().map { it.string("@type") })
    }

    @Test
    fun `a service page turns stored br tags into line breaks in every text`() {
        val subService = givenAService(name = "Kotlin Multiplatform")
            .copy(shortDescription = "Sub<br>short.", description = "Sub one.<br><br>Sub two.", extraInfo = "Sub<br>extra.")
        every { serviceDao.getServices() } returns listOf(
            givenAService(name = "App Development", subService = subService).copy(
                shortDescription = "Short<br>text.",
                bannerDescription = "Banner.<br><br>More.",
                description = "One.<BR /><BR />Two.",
                extraInfo = "Extra<br>info."
            )
        )

        val html = runBlocking { controller.getServicePage("app-development") }.html

        assertTrue(html.contains("<p>Short<br>text.</p>"))
        assertTrue(html.contains("<p>Banner.</p><p>More.</p><p>One.</p><p>Two.</p><p>Extra<br>info.</p>"))
        assertTrue(html.contains("<p>Sub<br>short.</p><p>Sub one.</p><p>Sub two.</p><p>Sub<br>extra.</p>"))
        assertFalse(html.contains("&lt;br", ignoreCase = true))
    }

    @Test
    fun `a service page shows only the text of HTML links and escapes what is inside them`() {
        every { serviceDao.getServices() } returns listOf(
            givenAService(name = "App Development")
                .copy(description = "Built on <a href=\"https://a.com\">Compose</a> and <a href=\"x\"><script>alert(1)</script></a>.")
        )

        val html = runBlocking { controller.getServicePage("app-development") }.html

        assertTrue(html.contains("<p>Built on Compose and &lt;script&gt;alert(1)&lt;/script&gt;.</p>"))
    }

    @Test
    fun `a sub-service has no page of its own`() {
        val subService = givenAService(name = "Kotlin Multiplatform")
        every { serviceDao.getServices() } returns listOf(givenAService(name = "App Development", subService = subService))

        val page = runBlocking { controller.getServicePage("kotlin-multiplatform") }

        assertIs<SeoPage.NotFound>(page)
    }

    @Test
    fun `an unknown service slug gives a not-found page`() {
        every { serviceDao.getServices() } returns emptyList()

        assertIs<SeoPage.NotFound>(runBlocking { controller.getServicePage("missing") })
    }
    // </editor-fold>

    private fun givenATimeTracker() = givenAProject(title = "Time Tracker").copy(
        shortDescription = "Track your hours from your phone.",
        description = "Built with **Kotlin**.\n\nSecond paragraph\non two lines.",
        bannerImage = MediaFile(url = "https://cb-connect-it.com/api/uploads/banner.png", mediaType = MediaType.BANNER, altText = "The app on a phone"),
        image = MediaFile(url = "https://cb-connect-it.com/api/uploads/image.png"),
        tags = listOf(Tag(name = "Kotlin", slug = "kotlin"), Tag(name = "Android", slug = "android")),
        links = listOf(
            Link(url = "https://github.com/example/time-tracker", type = LinkType.Github),
            Link(url = "javascript:alert(1)")
        )
    )

    private fun String.jsonLdBlocks(): List<JsonObject> =
        Regex("<script type=\"application/ld\\+json\">(.*?)</script>").findAll(this)
            .map { Json.parseToJsonElement(it.groupValues[1]).jsonObject }
            .toList()

    private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content
}
