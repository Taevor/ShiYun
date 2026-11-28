package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 作品与曲牌关联表 (work_qupais) — v0.4.0
 */
@Entity(
    tableName = "work_qupais",
    primaryKeys = ["work_id", "qupai_id"],
    foreignKeys = [
        ForeignKey(
            entity = WorksEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = QupaiEntity::class,
            parentColumns = ["id"],
            childColumns = ["qupai_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["qupai_id"], name = "idx_wq_qupai")
    ]
)
data class WorkQupaiEntity(
    @ColumnInfo(name = "work_id")
    val workId: String,

    @ColumnInfo(name = "qupai_id")
    val qupaiId: String
)
