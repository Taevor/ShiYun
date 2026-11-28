package com.shi.yun.data.local.mapper

import com.shi.yun.data.local.dao.CollectionWorkItem
import com.shi.yun.data.local.entity.CollectionEntity
import com.shi.yun.data.model.Anthology
import com.shi.yun.data.model.AnthologyItem
import com.shi.yun.data.model.AnthologyWorkItem
import com.shi.yun.data.model.Work

/**
 * 诗云 v0.4.0 选本映射器
 *
 * 将 [CollectionEntity] 与 [CollectionWorkItem] 映射为现有选本领域模型 [Anthology] / [AnthologyItem] / [AnthologyWorkItem]。
 *
 * 字段对照与缺省说明：
 * - `Anthology.id` ← `CollectionEntity.id`
 * - `Anthology.code` ← `CollectionEntity.id`（v0.4.0 `collections` 表已移除独立 `book_code` 列）
 * - `Anthology.name` ← `CollectionEntity.name`
 * - `Anthology.compiler` ← `CollectionEntity.compiler`（为空时默认 `""`）
 * - `Anthology.dynasty` ← `""`（v0.4.0 `collections` 表未单设编选朝代列）
 * - `Anthology.targetCount` ← 由调用方传入选本实际篇目数量（`CollectionEntity` 本体不冗余存储数量）
 * - `Anthology.editionNote` ← 优先 `CollectionEntity.intro`，为空时回退 `CollectionEntity.category` 或 `""`（v0.4.0 已移除 `anthology_book_versions` 表）
 * - `Anthology.description` ← `CollectionEntity.intro`（为空时默认 `""`）
 * - `AnthologyItem.id` ← 合成稳定 ID `"${collectionId}_${work.id}_${itemOrder}"`（v0.4.0 `collection_works` 使用 `(collection_id, work_id)` 复合主键）
 * - `AnthologyItem.orderIndex` ← `CollectionWorkItem.itemOrder`
 * - `AnthologyItem.volume` ← `CollectionWorkItem.sectionName`（为空时默认 `""`）
 */
object CollectionMapper {

    fun toDomain(
        entity: CollectionEntity,
        itemCount: Int = 0
    ): Anthology {
        val cleanIntro = entity.intro?.trim()?.takeIf { it.isNotEmpty() } ?: ""
        val cleanCategory = entity.category?.trim()?.takeIf { it.isNotEmpty() } ?: ""
        val effectiveEditionNote = cleanIntro.ifEmpty { cleanCategory }

        return Anthology(
            id = entity.id,
            code = entity.id,
            name = entity.name,
            compiler = entity.compiler?.trim() ?: "",
            dynasty = "",
            targetCount = itemCount,
            editionNote = effectiveEditionNote,
            description = cleanIntro
        )
    }

    fun toAnthologyItem(
        collectionId: String,
        item: CollectionWorkItem
    ): AnthologyItem {
        return AnthologyItem(
            id = "${collectionId}_${item.work.id}_${item.itemOrder}",
            anthologyId = collectionId,
            workId = item.work.id,
            orderIndex = item.itemOrder,
            volume = item.sectionName?.trim() ?: ""
        )
    }

    fun toAnthologyWorkItem(
        collectionId: String,
        item: CollectionWorkItem,
        work: Work
    ): AnthologyWorkItem {
        return AnthologyWorkItem(
            item = toAnthologyItem(collectionId, item),
            work = work
        )
    }
}
