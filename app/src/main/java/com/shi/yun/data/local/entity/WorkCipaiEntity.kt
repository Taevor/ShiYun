package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 作品与词牌关联表 (work_cipais) — v0.4.0
 */
@Entity(
    tableName = "work_cipais",
    primaryKeys = ["work_id", "cipai_id"],
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CipaiEntity::class,
            parentColumns = ["id"],
            childColumns = ["cipai_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["cipai_id"], name = "idx_wc_cipai")
    ]
)
data class WorkCipaiEntity(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "cipai_id")
    val cipaiId: String
)
