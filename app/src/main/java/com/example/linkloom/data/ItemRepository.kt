package com.example.linkloom.data

import androidx.room.withTransaction
import com.example.linkloom.data.local.ItemEntity
import com.example.linkloom.data.local.ItemTagCrossRef
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.local.LinkLoomDatabase
import com.example.linkloom.data.local.TagEntity
import com.example.linkloom.data.local.TagWithCount
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ItemStatus
import com.example.linkloom.data.model.LibraryCounts
import com.example.linkloom.data.model.ParsedShare
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * 收藏库唯一的数据出口。UI 只依赖这一层，不直接碰 DAO，
 * 方便以后接云同步时替换实现。
 */
class ItemRepository(private val db: LinkLoomDatabase) {

    private val itemDao = db.itemDao()
    private val tagDao = db.tagDao()

    // ---------- 查询 ----------

    fun observeAll(): Flow<List<ItemWithTags>> = itemDao.observeAll()

    fun observeByStatus(status: ItemStatus): Flow<List<ItemWithTags>> =
        itemDao.observeByStatus(status.name)

    fun observeByTag(tagId: Long): Flow<List<ItemWithTags>> = itemDao.observeByTag(tagId)

    fun search(keyword: String): Flow<List<ItemWithTags>> = itemDao.search(keyword.trim())

    fun observeItem(id: Long): Flow<ItemWithTags?> =
        itemDao.observeById(id).map { it.firstOrNull() }

    fun observeTags(): Flow<List<TagWithCount>> = tagDao.observeTagsWithCount()

    val counts: Flow<LibraryCounts> = combine(
        itemDao.countAll(),
        itemDao.countByStatus(ItemStatus.INBOX.name),
        itemDao.countByStatus(ItemStatus.READ.name),
        itemDao.countByStatus(ItemStatus.ARCHIVED.name),
    ) { total, inbox, read, archived ->
        LibraryCounts(total = total, inbox = inbox, read = read, archived = archived)
    }

    // ---------- 写入 ----------

    suspend fun saveParsed(parsed: ParsedShare, tagNames: List<String>): Long =
        db.withTransaction {
            val now = System.currentTimeMillis()
            val id = itemDao.insert(
                ItemEntity(
                    url = parsed.url,
                    title = parsed.title.ifBlank { defaultTitle(parsed.source) },
                    source = parsed.source.name,
                    excerpt = parsed.excerpt,
                    author = parsed.author,
                    note = parsed.note,
                    rawText = parsed.rawText,
                    status = ItemStatus.INBOX.name,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            attachTags(id, tagNames)
            id
        }

    suspend fun updateItem(item: ItemEntity, tagNames: List<String>) = db.withTransaction {
        itemDao.update(item.copy(updatedAt = System.currentTimeMillis()))
        itemDao.clearTags(item.id)
        attachTags(item.id, tagNames)
    }

    suspend fun setStatus(id: Long, status: ItemStatus) =
        itemDao.updateStatus(id, status.name, System.currentTimeMillis())

    suspend fun deleteItem(id: Long) = itemDao.deleteById(id)

    // ---------- 标签 ----------

    suspend fun createTag(name: String): Long {
        val clean = name.trim().removePrefix("#").trim()
        if (clean.isEmpty()) return -1L
        tagDao.findByName(clean)?.let { return it.id }
        val index = (tagDao.getAll().size) % TAG_COLORS
        return tagDao.insert(
            TagEntity(name = clean, colorIndex = index, createdAt = System.currentTimeMillis()),
        )
    }

    suspend fun renameTag(id: Long, name: String) {
        val clean = name.trim().removePrefix("#").trim()
        if (clean.isNotEmpty()) tagDao.rename(id, clean)
    }

    suspend fun deleteTag(id: Long) = tagDao.deleteById(id)

    // ---------- 导出 ----------

    /**
     * 导出全部收藏与标签为 JSON 文本，用户可以存到任意位置做备份。
     */
    suspend fun exportJson(): String {
        val items = itemDao.observeAll().first()
        val tags = tagDao.getAll()

        val root = JSONObject()
        root.put("app", "LinkLoom")
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("itemCount", items.size)

        val itemArray = JSONArray()
        items.forEach { withTags ->
            val o = JSONObject()
            o.put("url", withTags.item.url ?: JSONObject.NULL)
            o.put("title", withTags.item.title)
            o.put("source", withTags.item.source)
            o.put("excerpt", withTags.item.excerpt ?: JSONObject.NULL)
            o.put("note", withTags.item.note ?: JSONObject.NULL)
            o.put("author", withTags.item.author ?: JSONObject.NULL)
            o.put("status", withTags.item.status)
            o.put("createdAt", withTags.item.createdAt)
            val tagArray = JSONArray()
            withTags.tags.forEach { tagArray.put(it.name) }
            o.put("tags", tagArray)
            itemArray.put(o)
        }
        root.put("items", itemArray)

        val tagArray = JSONArray()
        tags.forEach { tag ->
            tagArray.put(JSONObject().put("name", tag.name).put("colorIndex", tag.colorIndex))
        }
        root.put("tags", tagArray)

        return root.toString(2)
    }

    // ---------- 内部 ----------

    private suspend fun attachTags(itemId: Long, names: List<String>) {
        val cleaned = names
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        if (cleaned.isEmpty()) return

        val refs = cleaned.map { name ->
            val existing = tagDao.findByName(name)
            val tagId = existing?.id ?: tagDao.insert(
                TagEntity(name = name, createdAt = System.currentTimeMillis()),
            )
            ItemTagCrossRef(itemId = itemId, tagId = tagId)
        }
        itemDao.insertCrossRefs(refs)
    }

    private fun defaultTitle(source: ItemSource): String = when (source) {
        ItemSource.DOUYIN -> "抖音视频"
        ItemSource.BILIBILI -> "B站视频"
        ItemSource.WECHAT -> "微信文章"
        ItemSource.XIAOHONGSHU -> "小红书笔记"
        ItemSource.MEITUAN -> "美团店铺"
        ItemSource.NOTE -> "一句话"
        ItemSource.WEB -> "未命名收藏"
    }

    companion object {
        const val TAG_COLORS = 8
    }
}
