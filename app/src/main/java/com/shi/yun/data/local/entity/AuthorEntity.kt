package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 作者标准化实体表 (authors) — v0.4.0
 */
@Entity(
    tableName = "authors",
    foreignKeys = [
        ForeignKey(
            entity = EraEntity::class,
            parentColumns = ["id"],
            childColumns = ["era_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = DynastyEntity::class,
            parentColumns = ["id"],
            childColumns = ["dynasty_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dynasty_id"], name = "idx_authors_dynasty"),
        Index(value = ["name"], name = "idx_authors_name")
    ]
)
data class AuthorEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "era_id")
    val eraId: String? = null,

    @ColumnInfo(name = "dynasty_id")
    val dynastyId: String? = null,

    @ColumnInfo(name = "birth_year")
    val birthYear: Int? = null,

    @ColumnInfo(name = "death_year")
    val deathYear: Int? = null,

    @ColumnInfo(name = "zi")
    val zi: String? = null,

    @ColumnInfo(name = "hao")
    val hao: String? = null,

    @ColumnInfo(name = "birthplace")
    val birthplace: String? = null,

    @ColumnInfo(name = "intro")
    val intro: String? = null,

    @ColumnInfo(name = "biography")
    val biography: String? = null
)
