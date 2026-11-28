package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 历史时代字典表 (eras) — v0.4.0
 */
@Entity(tableName = "eras")
data class EraEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "start_year")
    val startYear: Int? = null,

    @ColumnInfo(name = "end_year")
    val endYear: Int? = null
)
