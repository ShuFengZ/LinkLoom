package com.example.linkloom.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String? = null,
    val title: String,
    val source: String,
    val excerpt: String? = null,
    val note: String? = null,
    val author: String? = null,
    /** 原始分享文本，用于回溯「当初是从哪句话看到它的」 */
    val rawText: String? = null,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val colorIndex: Int = 0,
    val createdAt: Long,
)

@Entity(
    tableName = "item_tags",
    primaryKeys = ["itemId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("itemId"), Index("tagId")],
)
data class ItemTagCrossRef(
    val itemId: Long,
    val tagId: Long,
)

/**
 * 一条收藏带上它全部标签。
 */
data class ItemWithTags(
    @Embedded val item: ItemEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ItemTagCrossRef::class,
            parentColumn = "itemId",
            entityColumn = "tagId",
        ),
    )
    val tags: List<TagEntity>,
)

/**
 * 标签 + 该标签下的收藏数量。
 */
data class TagWithCount(
    val id: Long,
    val name: String,
    val colorIndex: Int,
    val itemCount: Int,
)

/**
 * 来源平台 + 该平台下的收藏数量。
 */
data class SourceCount(
    val source: String,
    val itemCount: Int,
)
