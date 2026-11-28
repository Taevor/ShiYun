package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 选本与作品关联表 (collection_works) — v0.4.0
 */
@Entity(
    tableName = "collection_works",
    primaryKeys = ["collection_id", "work_id"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["collection_id", "item_order"], name = "idx_cw_order")
    ]
)
data class CollectionWorkEntity(
    @ColumnInfo(name = "collection_id")
    val collectionId: String,

    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "section_name")
    val sectionName: String? = null,

    @ColumnInfo(name = "item_order")
    val itemOrder: Int
)
