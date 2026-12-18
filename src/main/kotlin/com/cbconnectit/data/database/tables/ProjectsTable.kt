package com.cbconnectit.data.database.tables

import com.cbconnectit.data.database.tables.Constants.bigTextSize
import com.cbconnectit.data.database.tables.Constants.normalTextSize
import com.cbconnectit.domain.models.project.Project
import com.cbconnectit.utils.Slugs
import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime

object ProjectsTable : UUIDTable() {
    val title = varchar("title", normalTextSize)
    val slug = varchar("slug", Slugs.MAX_LENGTH).uniqueIndex()
    val shortDescription = varchar("short_description", bigTextSize)
    val description = text("description")
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)
    val updatedAt = datetime("updated_at").defaultExpression(CurrentDateTime)
}

fun ResultRow.toProject() = Project(
    id = this[ProjectsTable.id].value,
    title = this[ProjectsTable.title],
    slug = this[ProjectsTable.slug],
    shortDescription = this[ProjectsTable.shortDescription],
    description = this[ProjectsTable.description],
    createdAt = this[ProjectsTable.createdAt],
    updatedAt = this[ProjectsTable.updatedAt]
)

fun Iterable<ResultRow>.toProjects() = this.map { it.toProject() }
fun Iterable<ResultRow>.toProject() = this.firstOrNull()?.toProject()
