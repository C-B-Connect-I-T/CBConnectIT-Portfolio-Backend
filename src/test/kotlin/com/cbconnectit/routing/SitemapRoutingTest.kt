package com.cbconnectit.routing

import com.cbconnectit.modules.sitemap.SitemapController
import com.cbconnectit.modules.sitemap.sitemapRouting
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.routing.*
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SITEMAP_XML = """<?xml version="1.0" encoding="UTF-8"?><urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"></urlset>"""

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SitemapRoutingTest : BaseRoutingTest() {

    private val sitemapController: SitemapController = mockk()

    @BeforeAll
    fun setup() {
        koinModules = module {
            single { sitemapController }
        }
        moduleList = {
            routing {
                sitemapRouting(sitemapController)
            }
        }
    }

    @BeforeEach
    fun clearMocks() {
        io.mockk.clearMocks(sitemapController)
    }

    @Test
    fun `the projects sitemap is served from the root as cacheable XML`() = withBaseTestApplication {
        coEvery { sitemapController.getProjectsSitemap() } returns SITEMAP_XML

        val response = client.get("/sitemap-projects.xml")

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Application.Xml))
        assertEquals("UTF-8", response.contentType()?.charset()?.name())
        assertEquals("public, max-age=3600", response.headers[HttpHeaders.CacheControl])
        assertEquals(SITEMAP_XML, response.bodyAsText())
    }

    @Test
    fun `the services sitemap is served from the root as cacheable XML`() = withBaseTestApplication {
        coEvery { sitemapController.getServicesSitemap() } returns SITEMAP_XML

        val response = client.get("/sitemap-services.xml")

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Application.Xml))
        assertEquals("public, max-age=3600", response.headers[HttpHeaders.CacheControl])
        assertEquals(SITEMAP_XML, response.bodyAsText())
    }

    @Test
    fun `sitemaps need no authentication`() = withBaseTestApplication {
        coEvery { sitemapController.getProjectsSitemap() } returns SITEMAP_XML

        val response = client.get("/sitemap-projects.xml") { header("X-Client-Type", "web") }

        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun `an unknown sitemap name is not found`() = withBaseTestApplication {
        val response = client.get("/sitemap-tags.xml")

        assertEquals(HttpStatusCode.NotFound, response.status)
    }
}
