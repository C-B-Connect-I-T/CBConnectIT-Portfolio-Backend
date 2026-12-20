package com.cbconnectit.plugins

import com.cbconnectit.modules.auth.AuthController
import com.cbconnectit.modules.auth.authRouting
import com.cbconnectit.modules.companies.CompanyController
import com.cbconnectit.modules.companies.companyRouting
import com.cbconnectit.modules.experiences.ExperienceController
import com.cbconnectit.modules.experiences.experienceRouting
import com.cbconnectit.modules.jobPositions.JobPositionController
import com.cbconnectit.modules.jobPositions.jobPositionRouting
import com.cbconnectit.modules.links.LinkController
import com.cbconnectit.modules.links.linkRouting
import com.cbconnectit.modules.mediafile.MediaFileController
import com.cbconnectit.modules.mediafile.mediaFileRouting
import com.cbconnectit.modules.projects.ProjectController
import com.cbconnectit.modules.projects.projectRouting
import com.cbconnectit.modules.seo.SeoController
import com.cbconnectit.modules.seo.seoRouting
import com.cbconnectit.modules.services.ServiceController
import com.cbconnectit.modules.services.serviceRouting
import com.cbconnectit.modules.sitemap.SitemapController
import com.cbconnectit.modules.sitemap.sitemapRouting
import com.cbconnectit.modules.tags.TagController
import com.cbconnectit.modules.tags.tagRouting
import com.cbconnectit.modules.testimonials.TestimonialController
import com.cbconnectit.modules.testimonials.testimonialRouting
import com.cbconnectit.modules.users.UserController
import com.cbconnectit.modules.users.userRouting
import io.ktor.server.application.*
import io.ktor.server.http.content.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import org.koin.ktor.ext.inject
import java.io.File

fun Application.configureRouting() {
    val authController by inject<AuthController>()
    val userController by inject<UserController>()
    val tagController by inject<TagController>()
    val linkController by inject<LinkController>()
    val serviceController by inject<ServiceController>()
    val projectController by inject<ProjectController>()
    val jobPositionController by inject<JobPositionController>()
    val companyController by inject<CompanyController>()
    val testimonialController by inject<TestimonialController>()
    val experienceController by inject<ExperienceController>()
    val mediaFileController by inject<MediaFileController>()
    val sitemapController by inject<SitemapController>()
    val seoController by inject<SeoController>()
    val json by inject<Json>()

    routing {
        // Serve uploaded media files
        staticFiles("/api/uploads", File("uploads"))

        authRouting(authController)

        // Served from the site root through nginx, not under /api: the project and service sitemaps and the
        // Crawler Pages that nginx sends crawler user agents to.
        sitemapRouting(sitemapController)
        seoRouting(seoController)

        route("api/v1") {
            userRouting(userController)
            tagRouting(tagController)
            linkRouting(linkController)
            serviceRouting(json, serviceController)
            projectRouting(json, projectController)
            jobPositionRouting(jobPositionController)
            companyRouting(companyController)
            testimonialRouting(json, testimonialController)
            experienceRouting(experienceController)
            mediaFileRouting(json, mediaFileController)
        }
    }
}
