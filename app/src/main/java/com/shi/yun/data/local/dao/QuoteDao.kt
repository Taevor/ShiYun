package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.shi.yun.data.local.entity.QuoteEntity

/**
 * 名句数据访问对象 (QuoteDao) — v0.4.0
 */
@Dao
interface QuoteDao {

    @Query("SELECT * FROM quotes ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomQuote(): QuoteEntity?

    @Query("SELECT * FROM quotes ORDER BY sort_order ASC, id ASC LIMIT :limit OFFSET :offset")
    suspend fun getQuotesPaged(limit: Int, offset: Int): List<QuoteEntity>

    @Query("SELECT * FROM quotes WHERE work_id = :workId ORDER BY sort_order ASC")
    suspend fun getQuotesByWorkId(workId: String): List<QuoteEntity>
}
