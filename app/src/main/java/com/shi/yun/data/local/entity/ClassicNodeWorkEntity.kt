package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * 典籍目录节点与作品挂载表 (classic_node_works) — v0.4.0
 */
@Entity(
    tableName = "classic_node_works",
    primaryKeys = ["node_id", "work_id"],
    foreignKeys = [
        ForeignKey(
            entity = ClassicNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["node_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class ClassicNodeWorkEntity(
    @ColumnInfo(name = "node_id")
    val nodeId: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
