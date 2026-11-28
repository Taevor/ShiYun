package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 典籍树状目录节点表 (classic_nodes) — v0.4.0
 */
@Entity(
    tableName = "classic_nodes",
    foreignKeys = [
        ForeignKey(
            entity = ClassicEntity::class,
            parentColumns = ["id"],
            childColumns = ["classic_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ClassicNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["classic_id"], name = "idx_cn_classic"),
        Index(value = ["parent_id"], name = "idx_cn_parent")
    ]
)
data class ClassicNodeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "classic_id")
    val classicId: String,

    @ColumnInfo(name = "parent_id")
    val parentId: String? = null,

    @ColumnInfo(name = "node_type", defaultValue = "'SECTION'")
    val nodeType: String = "SECTION",

    @ColumnInfo(name = "node_title")
    val nodeTitle: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
