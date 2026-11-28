package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.shi.yun.data.local.entity.CollectionEntity

/**
 * 选本数据访问对象 (CollectionDao) — v0.4.0
 */
@Dao
interface CollectionDao {

    @Query(
        """
        SELECT * FROM collections
        WHERE (:category IS NULL OR category = :category)
        ORDER BY sort_order ASC
        """
    )
    suspend fun getCollections(category: String? = null): List<CollectionEntity>

    @Query(
        """
        SELECT w.*, cw.section_name, cw.item_order
        FROM collection_works cw
        INNER JOIN works w ON cw.work_id = w.id
        WHERE cw.collection_id = :collectionId
        ORDER BY cw.item_order ASC
        """
    )
    suspend fun getWorksByCollectionId(collectionId: String): List<CollectionWorkItem>

    @Query("SELECT * FROM collections WHERE id = :collectionId")
    suspend fun getCollectionById(collectionId: String): CollectionEntity?
}
