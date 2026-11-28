package com.shi.yun.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.shi.yun.data.local.entity.ClassicEntity
import com.shi.yun.data.local.entity.ClassicNodeEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 古籍典籍与目录树数据访问对象 (ClassicDao) — v0.4.0
 */
@Dao
interface ClassicDao {

    @Query("SELECT * FROM classics ORDER BY siku_category ASC, sort_order ASC")
    suspend fun getAllClassics(): List<ClassicEntity>

    @Query("SELECT * FROM classic_nodes WHERE classic_id = :classicId AND parent_id IS NULL ORDER BY sort_order ASC")
    suspend fun getRootNodes(classicId: String): List<ClassicNodeEntity>

    @Query("SELECT * FROM classic_nodes WHERE parent_id = :parentId ORDER BY sort_order ASC")
    suspend fun getChildNodes(parentId: String): List<ClassicNodeEntity>

    @Query(
        """
        SELECT w.*
        FROM classic_node_works cnw
        INNER JOIN works w ON cnw.work_id = w.id
        WHERE cnw.node_id = :nodeId
        ORDER BY cnw.sort_order ASC
        """
    )
    suspend fun getWorksByNodeId(nodeId: String): List<WorksEntity>

    @Query(
        """
        WITH RECURSIVE node_tree AS (
            SELECT id, classic_id, parent_id, node_type, node_title, sort_order, 0 AS depth
            FROM classic_nodes
            WHERE classic_id = :classicId AND parent_id IS NULL
            UNION ALL
            SELECT c.id, c.classic_id, c.parent_id, c.node_type, c.node_title, c.sort_order, nt.depth + 1
            FROM classic_nodes c
            INNER JOIN node_tree nt ON c.parent_id = nt.id
        )
        SELECT id, classic_id, parent_id, node_type, node_title, sort_order
        FROM node_tree
        ORDER BY depth ASC, sort_order ASC
        """
    )
    suspend fun getClassicNodeTree(classicId: String): List<ClassicNodeEntity>
}
