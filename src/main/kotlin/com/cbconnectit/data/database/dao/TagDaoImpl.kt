package com.cbconnectit.data.database.dao

import com.cbconnectit.data.database.tables.TagsTable
import com.cbconnectit.data.database.tables.toTag
import com.cbconnectit.data.database.tables.toTags
import com.cbconnectit.data.dto.requests.tag.InsertNewTag
import com.cbconnectit.data.dto.requests.tag.UpdateTag
import com.cbconnectit.domain.interfaces.ITagDao
import com.cbconnectit.domain.models.tag.Tag
import com.cbconnectit.utils.Slugs
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import java.util.*

private const val SLUG_FALLBACK = "tag"

class TagDaoImpl : ITagDao {
    override fun getTagById(id: UUID): Tag? =
        TagsTable.selectAll().where { TagsTable.id eq id }.toTag()

    override fun getTagBySlug(slug: String): Tag? =
        TagsTable.selectAll().where { TagsTable.slug eq slug }.toTag()

    override fun getTags(query: String): List<Tag> =
        TagsTable.selectAll().where {
            TagsTable.name.lowerCase() like "%${query.lowercase()}%"
        }.toTags()

    override fun insertTag(insertNewTag: InsertNewTag): Tag? {
        val tagId = TagsTable.insertAndGetId {
            it[name] = insertNewTag.name
            it[slug] = Slugs.generateUnique(insertNewTag.name, fallback = SLUG_FALLBACK) { candidate ->
                !TagsTable.select(TagsTable.id).where { TagsTable.slug eq candidate }.empty()
            }
        }.value

        return getTagById(tagId)
    }

    override fun updateTag(id: UUID, updateTag: UpdateTag): Tag? {
        TagsTable.update({ TagsTable.id eq id }) {
            // The slug is immutable (Canonical Slug): renaming a tag keeps its slug.
            it[name] = updateTag.name
            it[updatedAt] = CurrentDateTime
        }

        return getTagById(id)
    }

    override fun deleteTag(id: UUID): Boolean =
        TagsTable.deleteWhere { TagsTable.id eq id } > 0

    override fun tagUnique(name: String): Boolean =
        TagsTable.selectAll().where { TagsTable.name eq name }.empty()

    override fun getListOfExistingTagIds(tagIds: List<UUID>): List<UUID> =
        TagsTable.selectAll().where { TagsTable.id inList tagIds }.map { it[TagsTable.id].value }
}
