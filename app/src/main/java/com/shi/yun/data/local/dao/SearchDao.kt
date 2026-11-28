package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.shi.yun.data.local.entity.WorksSearchEntity

/**
 * 全文检索数据访问对象 (SearchDao) — v0.4.0
 *
 * 基于普通表 `works_search` 执行 LIKE 模糊查询，兼容全部 Android 系统原生 SQLite。
 */
@Dao
interface SearchDao {

    @Query(
        """
        SELECT * FROM works_search
        WHERE title LIKE '%' || :query || '%'
           OR author_name LIKE '%' || :query || '%'
           OR content LIKE '%' || :query || '%'
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchWorks(
        query: String,
        limit: Int = 100,
        offset: Int = 0
    ): List<WorksSearchEntity>

    @Query(
        """
        SELECT COUNT(*) FROM works_search
        WHERE title LIKE '%' || :query || '%'
           OR author_name LIKE '%' || :query || '%'
           OR content LIKE '%' || :query || '%'
        """
    )
    suspend fun countWorks(query: String): Int
}
