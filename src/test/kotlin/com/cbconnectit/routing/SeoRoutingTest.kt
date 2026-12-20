package com.cbconnectit.routing

import com.cbconnectit.modules.seo.SeoController
import com.cbconnectit.modules.seo.SeoPage
import com.cbconnectit.modules.seo.seoRouting
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.routing.*
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FOUND_HTML = "<!DOCTYPE html><html lang=\"en\"><head><title>Found</title></head><body></body></html>"
private const val NOT_FOUND_HTML = "<!DOCTYPE html><html lang=\"en\"><head><meta name=\"robots\" content=\"noindex\"></head></html>"

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeoRoutingTest : BaseRoutingTest() {

    private val seoController: SeoController = mockk()

    @BeforeAll
    fun setup() {
        koinModules = module {
            single { seoController }
        }
        moduleList = {
            routing {
                seoRouting(seoController)
            }
        }
    }

    @BeforeEach
    fun clearMocks() {
        io.mockk.clearMocks(seoController)
    }

    // <editor-fold desc="Project pages">
    @Test
    fun `a known project slug returns its crawler page as cacheable HTML`() = withBaseTestApplication {
        coEvery { seoController.getProjectPage("time-tracker") } returns SeoPage.Found(FOUND_HTML)

        val response = client.get("/seo/projects/time-tracker")

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Text.Html))
        assertEquals("UTF-8", response.contentType()?.charset()?.name())
        assertEquals("public, max-age=3600", response.headers[HttpHeaders.CacheControl])
        assertEquals(FOUND_HTML, response.bodyAsText())
    }

    @Test
    fun `an unknown project slug returns 404 with the not-found page`() = withBaseTestApplication {
        coEvery { seoController.getProjectPage("missing") } returns SeoPage.NotFound(NOT_FOUND_HTML)

        val response = client.get("/seo/projects/missing")

        assertEquals(HttpStatusCode.NotFound, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Text.Html))
        assertNull(response.headers[HttpHeaders.CacheControl])
        assertEquals(NOT_FOUND_HTML, response.bodyAsText())
    }
    // </editor-fold>

    // <editor-fold desc="Service pages">
    @Test
    fun `a known service slug returns its crawler page`() = withBaseTestApplication {
        coEvery { seoController.getServicePage("app-development") } returns SeoPage.Found(FOUND_HTML)

        val response = client.get("/seo/services/app-development")

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Text.Html))
        assertEquals(FOUND_HTML, response.bodyAsText())
        coVerify(exactly = 0) { seoController.getProjectPage(any()) }
    }

    @Test
    fun `an unknown service slug returns 404`() = withBaseTestApplication {
        coEvery { seoController.getServicePage("missing") } returns SeoPage.NotFound(NOT_FOUND_HTML)

        val response = client.get("/seo/services/missing")

        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals(NOT_FOUND_HTML, response.bodyAsText())
    }
    // </editor-fold>

    @Test
    fun `only project and service pages exist under seo`() = withBaseTestApplication {
        assertEquals(HttpStatusCode.NotFound, client.get("/seo/tags/kotlin").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/seo/projects").status)
    }
}
