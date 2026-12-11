package com.example.linkloom.data

import androidx.room.withTransaction
import com.example.linkloom.data.local.ItemEntity
import com.example.linkloom.data.local.ItemTagCrossRef
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.local.LinkLoomDatabase
import com.example.linkloom.data.local.SourceCount
import com.example.linkloom.data.local.TagEntity
import com.example.linkloom.data.local.TagWithCount
import com.example.linkloom.data.model.ImportResult
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ItemStatus
import com.example.linkloom.data.model.LibraryCounts
import com.example.linkloom.data.model.ParsedShare
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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

    fun observeBySource(source: ItemSource): Flow<List<ItemWithTags>> =
        itemDao.observeBySource(source.name)

    fun observeSourceCounts(): Flow<List<SourceCount>> = itemDao.observeSourceCounts()

    fun search(keyword: String): Flow<List<ItemWithTags>> = itemDao.search(keyword.trim())

    fun observeItem(id: Long): Flow<ItemWithTags?> =
        itemDao.observeById(id).map { it.firstOrNull() }

    suspend fun loadItem(id: Long): ItemWithTags? =
        itemDao.observeById(id).first().firstOrNull()

    /**
     * 查这条链接是不是已经收藏过。返回已有的那条，没有则 null。
     */
    suspend fun findDuplicate(url: String?): ItemWithTags? {
        val candidates = UrlKey.candidates(url)
        if (candidates.isEmpty()) return null
        return itemDao.observeByUrls(candidates).first().firstOrNull()
    }

    /**
     * 抽一条用于「今日回顾」：优先未读，未读抽不到就退到已读；归档不参与回顾。
     *
     * 分两步查询：先用纯 SQL 随机取一个 id（不碰 @Relation），再用 Flow 取完整对象。
     * 直接对 `@Transaction + suspend + @Relation` 的 DAO 方法做随机查询会让 Room
     * 生成的代码抛 `Required value was null.`。
     *
     * @param excludeId 刚看过的那条，换一条时避免重复
     */
    suspend fun pickRandomReview(excludeId: Long = -1L): ItemWithTags? {
        val id = itemDao.randomIdByStatus(ItemStatus.INBOX.name, excludeId)
            ?: itemDao.randomIdByStatus(ItemStatus.READ.name, excludeId)
            ?: return null
        return loadItem(id)
    }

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

    // ---------- 批量操作 ----------

    suspend fun setStatusFor(ids: Collection<Long>, status: ItemStatus) {
        if (ids.isEmpty()) return
        itemDao.updateStatusByIds(ids.toList(), status.name, System.currentTimeMillis())
    }

    suspend fun deleteItems(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        itemDao.deleteByIds(ids.toList())
    }

    suspend fun addTagTo(ids: Collection<Long>, name: String) {
        val clean = name.trim().removePrefix("#").trim()
        if (ids.isEmpty() || clean.isEmpty()) return
        db.withTransaction {
            ids.forEach { attachTags(it, listOf(clean)) }
        }
    }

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
        return BackupCodec.encode(items)
    }

    /**
     * 从备份恢复。重复的条目会被跳过 —— 判重依据是「链接 + 标题 + 收藏时间」，
     * 所以同一份备份导入两次不会产生副本，但同一链接在不同时间收藏两次仍会保留两条。
     *
     * @throws IllegalArgumentException 文件不是有效的备份
     */
    suspend fun importBackup(text: String): ImportResult {
        // 先解析再开事务：解析失败时不用碰数据库
        val backupItems = BackupCodec.decode(text)

        return db.withTransaction {
            val existing = itemDao.getAll()
            val seen = existing
                .map { dedupeKey(it.url, it.title, it.createdAt) }
                .toMutableSet()

            var imported = 0
            var skipped = 0

            backupItems.forEach { backup ->
                val key = dedupeKey(backup.url, backup.title, backup.createdAt)
                if (!seen.add(key)) {
                    skipped++
                    return@forEach
                }

                val id = itemDao.insert(
                    ItemEntity(
                        url = backup.url,
                        title = backup.title,
                        source = backup.source.name,
                        excerpt = backup.excerpt,
                        note = backup.note,
                        author = backup.author,
                        rawText = backup.rawText,
                        status = backup.status.name,
                        createdAt = backup.createdAt,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                attachTags(id, backup.tags)
                imported++
            }

            ImportResult(imported = imported, skipped = skipped, total = backupItems.size)
        }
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

    private fun dedupeKey(url: String?, title: String, createdAt: Long): String =
        "${url.orEmpty()}|$title|$createdAt"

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
