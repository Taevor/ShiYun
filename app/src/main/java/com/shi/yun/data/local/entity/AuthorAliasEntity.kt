package com.shi.yun.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 作者异名字典表 (author_aliases) — v0.4.0
 */
@Entity(
    tableName = "author_aliases",
    foreignKeys = [
        ForeignKey(
            entity = AuthorEntity::class,
            parentColumns = ["id"],
            childColumns = ["author_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["alias_name"], name = "idx_aa_name"),
        Index(value = ["author_id", "alias_name", "alias_type"], unique = true, name = "idx_aa_unique")
    ]
)
data class AuthorAliasEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "author_id")
    val authorId: String,

    @ColumnInfo(name = "alias_name")
    val aliasName: String,

    @ColumnInfo(name = "alias_type")
    val aliasType: String
)
