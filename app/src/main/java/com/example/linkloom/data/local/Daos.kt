package com.example.linkloom.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    @Transaction
    @Query("SELECT * FROM items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ItemWithTags>>

    @Transaction
    @Query("SELECT * FROM items WHERE status = :status ORDER BY createdAt DESC")
    fun observeByStatus(status: String): Flow<List<ItemWithTags>>

    @Transaction
    @Query(
        """
        SELECT items.* FROM items
        INNER JOIN item_tags ON items.id = item_tags.itemId
        WHERE item_tags.tagId = :tagId
        ORDER BY items.createdAt DESC
        """
    )
    fun observeByTag(tagId: Long): Flow<List<ItemWithTags>>

    @Transaction
    @Query("SELECT * FROM items WHERE id = :id")
    fun observeById(id: Long): Flow<List<ItemWithTags>>

    /**
     * 只查 id，不涉及 @Relation —— 避免 `@Transaction + suspend + @Relation`
     * 这个组合在 Room 生成代码里触发 checkNotNull 失败。
     */
    @Query(
        """
        SELECT id FROM items
        WHERE status = :status AND id != :excludeId
        ORDER BY RANDOM()
        LIMIT 1
        """
    )
    suspend fun randomIdByStatus(status: String, excludeId: Long): Long?

    /**
     * 判重查询：传入原始链接的若干种写法，命中任意一个即视为重复。
     * 同样用 Flow 版本，避开 `@Transaction + suspend + @Relation` 的坑。
     */
    @Transaction
    @Query("SELECT * FROM items WHERE url IN (:urls)")
    fun observeByUrls(urls: List<String>): Flow<List<ItemWithTags>>

    @Transaction
    @Query("SELECT * FROM items WHERE source = :source ORDER BY createdAt DESC")
    fun observeBySource(source: String): Flow<List<ItemWithTags>>

    @Query("SELECT source, COUNT(*) AS itemCount FROM items GROUP BY source")
    fun observeSourceCounts(): Flow<List<SourceCount>>

    // ---------- 批量操作 ----------

    @Query("UPDATE items SET status = :status, updatedAt = :now WHERE id IN (:ids)")
    suspend fun updateStatusByIds(ids: List<Long>, status: String, now: Long)

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /**
     * 标题 / 摘句 / 备注 / 作者 / 标签名 全字段模糊匹配。
     * keyword 为空字符串时返回全部，方便搜索页复用同一个 Flow。
     */
    @Transaction
    @Query(
        """
        SELECT DISTINCT items.* FROM items
        LEFT JOIN item_tags ON items.id = item_tags.itemId
        LEFT JOIN tags ON tags.id = item_tags.tagId
        WHERE :keyword = ''
           OR items.title LIKE '%' || :keyword || '%'
           OR IFNULL(items.excerpt, '') LIKE '%' || :keyword || '%'
           OR IFNULL(items.note, '') LIKE '%' || :keyword || '%'
           OR IFNULL(items.author, '') LIKE '%' || :keyword || '%'
           OR IFNULL(tags.name, '') LIKE '%' || :keyword || '%'
        ORDER BY items.createdAt DESC
        """
    )
    fun search(keyword: String): Flow<List<ItemWithTags>>

    @Query("SELECT COUNT(*) FROM items")
    fun countAll(): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE status = :status")
    fun countByStatus(status: String): Flow<Int>

    @Query("SELECT * FROM items ORDER BY createdAt DESC")
    suspend fun getAll(): List<ItemEntity>

    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE items SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, now: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRefs(refs: List<ItemTagCrossRef>)

    @Query("DELETE FROM item_tags WHERE itemId = :itemId")
    suspend fun clearTags(itemId: Long)
}

@Dao
interface TagDao {

    @Query(
        """
        SELECT tags.id AS id,
               tags.name AS name,
               tags.colorIndex AS colorIndex,
               COUNT(item_tags.itemId) AS itemCount
        FROM tags
        LEFT JOIN item_tags ON tags.id = item_tags.tagId
        GROUP BY tags.id, tags.name, tags.colorIndex
        ORDER BY itemCount DESC, tags.name ASC
        """
    )
    fun observeTagsWithCount(): Flow<List<TagWithCount>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: Long): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: Long)
}
