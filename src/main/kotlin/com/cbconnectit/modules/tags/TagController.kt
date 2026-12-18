package com.cbconnectit.modules.tags

import com.cbconnectit.data.dto.requests.tag.InsertNewTag
import com.cbconnectit.data.dto.requests.tag.TagDto
import com.cbconnectit.data.dto.requests.tag.UpdateTag
import com.cbconnectit.domain.interfaces.ITagDao
import com.cbconnectit.domain.models.tag.toDto
import com.cbconnectit.plugins.dbTransactionalQuery
import com.cbconnectit.plugins.statuspages.ErrorDuplicateEntity
import com.cbconnectit.plugins.statuspages.ErrorFailedCreate
import com.cbconnectit.plugins.statuspages.ErrorFailedDelete
import com.cbconnectit.plugins.statuspages.ErrorFailedUpdate
import com.cbconnectit.plugins.statuspages.ErrorInvalidParameters
import com.cbconnectit.plugins.statuspages.ErrorNotFound
import com.cbconnectit.utils.findBySlugOrId
import java.util.*

class TagControllerImpl(
    private val tagDao: ITagDao
) : TagController {

    override suspend fun getTags(query: String): List<TagDto> = dbTransactionalQuery {
        tagDao.getTags(query).map { it.toDto() }
    }

    override suspend fun getTagByIdentifier(tagIdentifier: String): TagDto = dbTransactionalQuery {
        findBySlugOrId(tagIdentifier, tagDao::getTagById, tagDao::getTagBySlug)?.toDto() ?: throw ErrorNotFound
    }

    override suspend fun postTag(insertNewTag: InsertNewTag): TagDto = dbTransactionalQuery {
        if (!insertNewTag.isValid) throw ErrorInvalidParameters

        val tagUnique = tagDao.tagUnique(insertNewTag.name)
        if (!tagUnique) throw ErrorDuplicateEntity

        tagDao.insertTag(insertNewTag)?.toDto() ?: throw ErrorFailedCreate
    }

    override suspend fun updateTagById(tagId: UUID, updateTag: UpdateTag): TagDto = dbTransactionalQuery {
        if (!updateTag.isValid) throw ErrorInvalidParameters

        val tagUnique = tagDao.tagUnique(updateTag.name)
        if (!tagUnique) throw ErrorDuplicateEntity

        tagDao.updateTag(tagId, updateTag)?.toDto() ?: throw ErrorFailedUpdate
    }

    override suspend fun deleteTagById(tagId: UUID) = dbTransactionalQuery {
        val deleted = tagDao.deleteTag(tagId)
        if (!deleted) throw ErrorFailedDelete
    }
}

interface TagController {
    suspend fun getTags(query: String): List<TagDto>
    suspend fun getTagByIdentifier(tagIdentifier: String): TagDto

    suspend fun postTag(insertNewTag: InsertNewTag): TagDto
    suspend fun updateTagById(tagId: UUID, updateTag: UpdateTag): TagDto
    suspend fun deleteTagById(tagId: UUID)
}
