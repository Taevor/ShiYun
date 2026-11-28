package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.shi.yun.data.local.entity.CipaiEntity
import com.shi.yun.data.local.entity.DynastyEntity
import com.shi.yun.data.local.entity.EraEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.QupaiEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 分类字典与分维度检索数据访问对象 (CategoryDao) — v0.4.0
 */
@Dao
interface CategoryDao {

    @Query("SELECT * FROM eras ORDER BY sort_order ASC")
    suspend fun getEras(): List<EraEntity>

    @Query("SELECT * FROM eras ORDER BY sort_order ASC")
    suspend fun getAllEras(): List<EraEntity>

    @Query("SELECT * FROM dynasties ORDER BY era_id ASC, sort_order ASC")
    suspend fun getAllDynasties(): List<DynastyEntity>

    @Query("SELECT * FROM genres WHERE level = :level ORDER BY sort_order ASC")
    suspend fun getGenres(level: Int = 1): List<GenreEntity>

    @Query("SELECT * FROM genres WHERE parent_id = :parentId ORDER BY sort_order ASC")
    suspend fun getGenres(parentId: String): List<GenreEntity>

    @Query("SELECT * FROM genres WHERE level = 1 ORDER BY sort_order ASC")
    suspend fun getPrimaryGenres(): List<GenreEntity>

    @Query("SELECT * FROM genres WHERE parent_id = :parentId ORDER BY sort_order ASC")
    suspend fun getSecondaryGenres(parentId: String): List<GenreEntity>

    @Query("SELECT * FROM cipais ORDER BY name ASC")
    suspend fun getAllCipais(): List<CipaiEntity>

    @Query("SELECT * FROM cipais WHERE id = :cipaiId")
    suspend fun getCipaiById(cipaiId: String): CipaiEntity?

    @Query("SELECT * FROM cipais WHERE name = :name LIMIT 1")
    suspend fun getCipaiByName(name: String): CipaiEntity?

    @Query("SELECT * FROM qupais ORDER BY name ASC")
    suspend fun getAllQupais(): List<QupaiEntity>

    @Query(
        """
        SELECT w.*
        FROM works w
        INNER JOIN dynasties d ON w.dynasty_id = d.id
        WHERE d.era_id = :eraId
        ORDER BY w.sort_order ASC, w.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getWorksByEra(
        eraId: String,
        limit: Int,
        offset: Int
    ): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM works w
        INNER JOIN dynasties d ON w.dynasty_id = d.id
        WHERE d.era_id = :eraId
        ORDER BY w.sort_order ASC, w.id ASC
        """
    )
    suspend fun getWorksByEraId(eraId: String): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM works w
        WHERE w.dynasty_id = :dynastyId
        ORDER BY w.sort_order ASC, w.id ASC
        """
    )
    suspend fun getWorksByDynastyId(dynastyId: String): List<WorksEntity>

    @Query(
        """
        SELECT DISTINCT w.*
        FROM works w
        INNER JOIN work_genres wg ON w.id = wg.work_id
        WHERE w.dynasty_id = :dynastyId
        ORDER BY w.sort_order ASC, w.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getWorksByDynastyPaged(
        dynastyId: String,
        limit: Int,
        offset: Int
    ): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM work_genres wg
        INNER JOIN works w ON wg.work_id = w.id
        WHERE wg.genre_id = :genreId
        ORDER BY w.sort_order ASC, w.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getWorksByGenrePaged(
        genreId: String,
        limit: Int,
        offset: Int
    ): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM work_cipais wc
        INNER JOIN works w ON wc.work_id = w.id
        WHERE wc.cipai_id = :cipaiId
        ORDER BY w.sort_order ASC, w.id ASC
        """
    )
    suspend fun getWorksByCipai(cipaiId: String): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM work_cipais wc
        INNER JOIN works w ON wc.work_id = w.id
        WHERE wc.cipai_id = :cipaiId
        ORDER BY w.sort_order ASC, w.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getWorksByCipaiPaged(
        cipaiId: String,
        limit: Int,
        offset: Int
    ): List<WorksEntity>

    @Query(
        """
        SELECT w.*
        FROM work_qupais wq
        INNER JOIN works w ON wq.work_id = w.id
        WHERE wq.qupai_id = :qupaiId
        ORDER BY w.sort_order ASC, w.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getWorksByQupaiPaged(
        qupaiId: String,
        limit: Int,
        offset: Int
    ): List<WorksEntity>
}
