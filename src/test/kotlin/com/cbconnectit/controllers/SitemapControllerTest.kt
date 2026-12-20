package com.cbconnectit.controllers

import com.cbconnectit.domain.interfaces.IProjectDao
import com.cbconnectit.domain.interfaces.IServiceDao
import com.cbconnectit.instrumentation.EnvironmentInstrumentation.givenAnEnvironment
import com.cbconnectit.instrumentation.ProjectInstrumentation.givenAProject
import com.cbconnectit.instrumentation.ServiceInstrumentation.givenAService
import com.cbconnectit.modules.sitemap.SitemapController
import com.cbconnectit.modules.sitemap.SitemapControllerImpl
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.w3c.dom.Document
import java.time.LocalDateTime
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SITEMAP_NAMESPACE = "http://www.sitemaps.org/schemas/sitemap/0.9"

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SitemapControllerTest : BaseControllerTest() {

    private val projectDao: IProjectDao = mockk()
    private val serviceDao: IServiceDao = mockk()
    private val controller: SitemapController by lazy {
        SitemapControllerImpl(projectDao, serviceDao, givenAnEnvironment("https://cb-connect-it.com/"))
    }

    @BeforeEach
    override fun before() {
        super.before()
        clearMocks(projectDao, serviceDao)
    }

    // <editor-fold desc="Projects sitemap">
    @Test
    fun `projects sitemap lists every project's slug URL with its last update date`() {
        every { projectDao.getProjects() } returns listOf(
            givenAProject(title = "Time Tracker").copy(updatedAt = LocalDateTime.of(2026, 12, 1, 23, 59)),
            givenAProject(title = "Cooking App").copy(updatedAt = LocalDateTime.of(2025, 3, 4, 8, 0))
        )

        val xml = runBlocking { controller.getProjectsSitemap() }
        val document = parse(xml)

        assertEquals("urlset", document.documentElement.localName)
        assertEquals(SITEMAP_NAMESPACE, document.documentElement.namespaceURI)
        assertEquals(
            listOf("https://cb-connect-it.com/projects/cooking-app", "https://cb-connect-it.com/projects/time-tracker"),
            document.texts("loc")
        )
        assertEquals(listOf("2025-03-04", "2026-12-01"), document.texts("lastmod"))
    }

    @Test
    fun `projects sitemap is a valid empty urlset when there are no projects`() {
        every { projectDao.getProjects() } returns emptyList()

        val document = parse(runBlocking { controller.getProjectsSitemap() })

        assertEquals("urlset", document.documentElement.localName)
        assertEquals(0, document.getElementsByTagNameNS(SITEMAP_NAMESPACE, "url").length)
    }

    @Test
    fun `projects sitemap escapes its URLs`() {
        every { projectDao.getProjects() } returns listOf(givenAProject().copy(slug = "a&b"))

        val xml = runBlocking { controller.getProjectsSitemap() }

        assertTrue(xml.contains("<loc>https://cb-connect-it.com/projects/a%26b</loc>"))
        assertEquals(listOf("https://cb-connect-it.com/projects/a%26b"), parse(xml).texts("loc"))
    }
    // </editor-fold>

    // <editor-fold desc="Services sitemap">
    @Test
    fun `services sitemap lists top-level services only, dated by their newest sub-service`() {
        val subService = givenAService(name = "Kotlin Multiplatform").copy(updatedAt = LocalDateTime.of(2026, 11, 20, 10, 0))
        every { serviceDao.getServices() } returns listOf(
            givenAService(name = "App Development", subService = subService).copy(updatedAt = LocalDateTime.of(2026, 1, 1, 0, 0)),
            givenAService(name = "Consultancy").copy(updatedAt = LocalDateTime.of(2026, 6, 15, 12, 0))
        )

        val xml = runBlocking { controller.getServicesSitemap() }
        val document = parse(xml)

        assertEquals(
            listOf("https://cb-connect-it.com/services/app-development", "https://cb-connect-it.com/services/consultancy"),
            document.texts("loc")
        )
        assertEquals(listOf("2026-11-20", "2026-06-15"), document.texts("lastmod"))
        assertFalse(xml.contains("kotlin-multiplatform"))
    }
    // </editor-fold>

    private fun parse(xml: String): Document = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(xml.byteInputStream())

    private fun Document.texts(tag: String): List<String> {
        val nodes = getElementsByTagNameNS(SITEMAP_NAMESPACE, tag)
        return (0 until nodes.length).map { nodes.item(it).textContent }
    }
}
