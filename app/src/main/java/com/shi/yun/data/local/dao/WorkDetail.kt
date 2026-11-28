package com.shi.yun.data.local.dao

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.shi.yun.data.local.entity.AuthorEntity
import com.shi.yun.data.local.entity.CipaiEntity
import com.shi.yun.data.local.entity.ContentComponentEntity
import com.shi.yun.data.local.entity.GenreEntity
import com.shi.yun.data.local.entity.QupaiEntity
import com.shi.yun.data.local.entity.TagEntity
import com.shi.yun.data.local.entity.WorkAuthorEntity
import com.shi.yun.data.local.entity.WorkCipaiEntity
import com.shi.yun.data.local.entity.WorkGenreEntity
import com.shi.yun.data.local.entity.WorkQupaiEntity
import com.shi.yun.data.local.entity.WorkTagEntity
import com.shi.yun.data.local.entity.WorksEntity

/**
 * 作品完整详情组合 POJO (v0.4.0)
 *
 * 包含作品本体、附属内容组件、作者、体裁、词牌、曲牌与标签。
 */
data class WorkDetail(
    @Embedded
    val work: WorksEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "work_id"
    )
    val components: List<ContentComponentEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkAuthorEntity::class,
            parentColumn = "work_id",
            entityColumn = "author_id"
        )
    )
    val authors: List<AuthorEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkGenreEntity::class,
            parentColumn = "work_id",
            entityColumn = "genre_id"
        )
    )
    val genres: List<GenreEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkCipaiEntity::class,
            parentColumn = "work_id",
            entityColumn = "cipai_id"
        )
    )
    val cipais: List<CipaiEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkQupaiEntity::class,
            parentColumn = "work_id",
            entityColumn = "qupai_id"
        )
    )
    val qupais: List<QupaiEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = WorkTagEntity::class,
            parentColumn = "work_id",
            entityColumn = "tag_id"
        )
    )
    val tags: List<TagEntity>
)
