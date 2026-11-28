package com.shi.yun.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.shi.yun.data.local.entity.CipaiEntity
import com.shi.yun.data.local.entity.ContentComponentEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.QupaiEntity
import com.shi.yun.data.local.entity.TagEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 作品与详情数据访问对象 (WorkDao) — v0.4.0
 */
@Dao
interface WorkDao {

    @Query("SELECT * FROM works WHERE id = :workId")
    suspend fun getWorkById(workId: String): WorksEntity?

    @Query("SELECT * FROM content_components WHERE work_id = :workId ORDER BY component_type ASC, sort_order ASC")
    suspend fun getComponentsByWorkId(workId: String): List<ContentComponentEntity>

    @Query(
        """
        SELECT a.*, wa.role, wa.sort_order
        FROM work_authors wa
        INNER JOIN authors a ON wa.author_id = a.id
        WHERE wa.work_id = :workId
        ORDER BY wa.sort_order ASC
        """
    )
    suspend fun getAuthorsByWorkId(workId: String): List<WorkAuthorInfo>

    @Transaction
    @Query("SELECT * FROM works WHERE id = :workId")
    suspend fun getWorkWithAuthors(workId: String): WorkWithAuthors?

    @Query(
        """
        SELECT g.*
        FROM work_genres wg
        INNER JOIN genres g ON wg.genre_id = g.id
        WHERE wg.work_id = :workId
        ORDER BY g.level ASC, g.sort_order ASC
        """
    )
    suspend fun getGenresByWorkId(workId: String): List<GenreEntity>

    @Query(
        """
        SELECT c.*
        FROM work_cipais wc
        INNER JOIN cipais c ON wc.cipai_id = c.id
        WHERE wc.work_id = :workId
        """
    )
    suspend fun getCipaisByWorkId(workId: String): List<CipaiEntity>

    @Query(
        """
        SELECT q.*
        FROM work_qupais wq
        INNER JOIN qupais q ON wq.qupai_id = q.id
        WHERE wq.work_id = :workId
        """
    )
    suspend fun getQupaisByWorkId(workId: String): List<QupaiEntity>

    @Query(
        """
        SELECT t.*
        FROM work_tags wt
        INNER JOIN tags t ON wt.tag_id = t.id
        WHERE wt.work_id = :workId
        ORDER BY t.sort_order ASC
        """
    )
    suspend fun getTagsByWorkId(workId: String): List<TagEntity>

    @Query("SELECT * FROM works ORDER BY sort_order ASC, id ASC LIMIT :limit OFFSET :offset")
    suspend fun getWorksPaged(limit: Int, offset: Int): List<WorksEntity>

    @Transaction
    @Query("SELECT * FROM works WHERE id = :workId")
    suspend fun getWorkDetail(workId: String): WorkDetail?

    @Query(
        """
        SELECT wa.work_id, a.name
        FROM work_authors wa
        INNER JOIN authors a ON wa.author_id = a.id
        ORDER BY wa.sort_order ASC
        """
    )
    suspend fun getAllWorkAuthorNames(): List<WorkAuthorNameRow>
}

data class WorkAuthorNameRow(
    @ColumnInfo(name = "work_id")
    val workId: String,
    @ColumnInfo(name = "name")
    val name: String
)
