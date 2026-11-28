package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 朝代字典表 (dynasties) — v0.4.0
 */
@Entity(
    tableName = "dynasties",
    foreignKeys = [
        ForeignKey(
            entity = EraEntity::class,
            parentColumns = ["id"],
            childColumns = ["era_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["era_id"], name = "idx_dyn_era")
    ]
)
data class DynastyEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "era_id")
    val eraId: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "start_year")
    val startYear: Int? = null,

    @ColumnInfo(name = "end_year")
    val endYear: Int? = null
)
