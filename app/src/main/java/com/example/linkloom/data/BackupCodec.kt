package com.example.linkloom.data

import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ItemStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份文件里的一条收藏。字段全部按「可能缺失」处理，
 * 这样旧版本导出的备份也能导入。
 */
data class BackupItem(
    val url: String?,
    val title: String,
    val source: ItemSource,
    val excerpt: String?,
    val note: String?,
    val author: String?,
    val rawText: String?,
    val status: ItemStatus,
    val createdAt: Long,
    val tags: List<String>,
)

/**
 * 收藏库与 JSON 备份之间的编解码。
 *
 * 单独抽出来是因为导入要能容错（字段缺失、类型异常、版本过新），
 * 这些规则值得脱离 Room 单独测试。
 */
object BackupCodec {

    const val SCHEMA_VERSION = 1

    fun encode(items: List<ItemWithTags>, exportedAt: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("app", "LinkLoom")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", exportedAt)
        root.put("itemCount", items.size)

        val itemArray = JSONArray()
        items.forEach { entry ->
            val tags = JSONArray()
            entry.tags.forEach { tags.put(it.name) }

            val o = JSONObject()
            o.put("url", entry.item.url ?: JSONObject.NULL)
            o.put("title", entry.item.title)
            o.put("source", entry.item.source)
            o.put("excerpt", entry.item.excerpt ?: JSONObject.NULL)
            o.put("note", entry.item.note ?: JSONObject.NULL)
            o.put("author", entry.item.author ?: JSONObject.NULL)
            o.put("rawText", entry.item.rawText ?: JSONObject.NULL)
            o.put("status", entry.item.status)
            o.put("createdAt", entry.item.createdAt)
            o.put("tags", tags)
            itemArray.put(o)
        }
        root.put("items", itemArray)

        val tagArray = JSONArray()
        items.asSequence()
            .flatMap { it.tags.asSequence() }
            .distinctBy { it.name.lowercase() }
            .forEach { tag ->
                tagArray.put(
                    JSONObject()
                        .put("name", tag.name)
                        .put("colorIndex", tag.colorIndex),
                )
            }
        root.put("tags", tagArray)

        return root.toString(2)
    }

    /**
     * @throws IllegalArgumentException 文件不是 JSON、缺少 items、或来自更新版本
     */
    fun decode(text: String): List<BackupItem> {
        val root = runCatching { JSONObject(text) }.getOrElse {
            throw IllegalArgumentException("文件内容不是有效的 JSON")
        }

        val array = root.optJSONArray("items")
            ?: throw IllegalArgumentException("缺少 items 字段，这可能不是 LinkLoom 的备份文件")

        val version = root.optInt("schemaVersion", 1)
        require(version <= SCHEMA_VERSION) {
            "备份来自更新的版本（schema $version），请先升级 App"
        }

        val result = mutableListOf<BackupItem>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            result += o.toBackupItem()
        }
        return result
    }

    private fun JSONObject.toBackupItem(): BackupItem {
        val tags = mutableListOf<String>()
        optJSONArray("tags")?.let { arr ->
            for (i in 0 until arr.length()) {
                val name = arr.optString(i).trim()
                if (name.isNotEmpty()) tags += name
            }
        }

        return BackupItem(
            url = stringOrNull("url"),
            title = optString("title").trim().ifBlank { "未命名收藏" },
            source = ItemSource.fromName(stringOrNull("source")),
            excerpt = stringOrNull("excerpt"),
            note = stringOrNull("note"),
            author = stringOrNull("author"),
            rawText = stringOrNull("rawText"),
            status = ItemStatus.fromName(stringOrNull("status")),
            createdAt = optLong("createdAt", System.currentTimeMillis()),
            tags = tags,
        )
    }

    /** 兼容 null / 缺失 / 空串三种「没值」的写法 */
    private fun JSONObject.stringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() }
    }
}
