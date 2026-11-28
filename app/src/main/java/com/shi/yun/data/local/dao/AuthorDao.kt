package com.shi.yun.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import com.shi.yun.data.local.entity.AuthorEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 作者基础档案及收录作品数轻量投影
 */
data class AuthorWithWorkCount(
    @Embedded val author: AuthorEntity,
    @ColumnInfo(name = "workCount") val workCount: Int,
)

/**
 * 作者详情与作品关联查询数据访问对象 (AuthorDao) — v0.4.0
 */
@Dao
interface AuthorDao {

    @Query("SELECT * FROM authors WHERE id = :authorId")
    suspend fun getAuthorById(authorId: String): AuthorEntity?

    @Query(
        """
        SELECT a.*, COUNT(wa.work_id) AS workCount
        FROM authors a
        LEFT JOIN dynasties d ON a.dynasty_id = d.id
        LEFT JOIN work_authors wa ON a.id = wa.author_id
        WHERE (:eraId IS NULL OR a.era_id = :eraId OR d.era_id = :eraId)
        GROUP BY a.id
        ORDER BY workCount DESC, a.name ASC
        """
    )
    suspend fun getAuthorsWithWorkCount(eraId: String?): List<AuthorWithWorkCount>

    @Query(
        """
        SELECT w.*
        FROM works w
        INNER JOIN work_authors wa ON w.id = wa.work_id
        WHERE wa.author_id = :authorId
        ORDER BY w.sort_order ASC, w.id ASC
        """
    )
    suspend fun getWorksByAuthorId(authorId: String): List<WorksEntity>

    @Query(
        """
        SELECT * FROM authors
        WHERE name LIKE '%' || :query || '%'
        ORDER BY CASE WHEN name = :query THEN 0 ELSE 1 END, length(name) ASC
        LIMIT :limit
        """
    )
    suspend fun searchAuthors(query: String, limit: Int = 3): List<AuthorEntity>
}
