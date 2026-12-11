package com.example.linkloom

import com.example.linkloom.data.BackupCodec
import com.example.linkloom.data.local.ItemEntity
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.local.TagEntity
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备份是数据安全的兜底，容错规则必须测到。
 */
class BackupCodecTest {

    private fun sampleItem() = ItemWithTags(
        item = ItemEntity(
            id = 1,
            url = "https://v.douyin.com/abc/",
            title = "粤语万能词【冇】的用法",
            source = ItemSource.DOUYIN.name,
            excerpt = null,
            note = null,
            author = "Suki讲粤语",
            rawText = "原始分享文本",
            status = ItemStatus.INBOX.name,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
        ),
        tags = listOf(
            TagEntity(id = 1, name = "粤语", colorIndex = 0, createdAt = 0),
        ),
    )

    @Test
    fun `导出再导入字段保持一致`() {
        val json = BackupCodec.encode(listOf(sampleItem()))

        val decoded = BackupCodec.decode(json)

        assertEquals(1, decoded.size)
        val item = decoded.single()
        assertEquals("https://v.douyin.com/abc/", item.url)
        assertEquals("粤语万能词【冇】的用法", item.title)
        assertEquals(ItemSource.DOUYIN, item.source)
        assertEquals("Suki讲粤语", item.author)
        assertEquals("原始分享文本", item.rawText)
        assertEquals(ItemStatus.INBOX, item.status)
        assertEquals(1_700_000_000_000L, item.createdAt)
        assertEquals(listOf("粤语"), item.tags)
    }

    @Test
    fun `美团备注的多行内容能完整还原`() {
        val entry = ItemWithTags(
            item = ItemEntity(
                url = "http://dpurl.cn/abc",
                title = "客典客家菜",
                source = ItemSource.MEITUAN.name,
                note = "地址：三水区乐平嘉洲广场\n电话：18088838373",
                status = ItemStatus.READ.name,
                createdAt = 1_700_000_000_001L,
                updatedAt = 1_700_000_000_001L,
            ),
            tags = emptyList(),
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(listOf(entry))).single()

        assertEquals("地址：三水区乐平嘉洲广场\n电话：18088838373", decoded.note)
        assertEquals(ItemStatus.READ, decoded.status)
    }

    @Test
    fun `缺少可选字段时用默认值兜底`() {
        val item = BackupCodec.decode("""{"items":[{"title":"只有标题"}]}""").single()

        assertEquals("只有标题", item.title)
        assertNull(item.url)
        assertEquals(ItemSource.WEB, item.source)
        assertEquals(ItemStatus.INBOX, item.status)
        assertTrue(item.tags.isEmpty())
    }

    @Test
    fun `标题为空时回退为未命名收藏`() {
        val item = BackupCodec.decode("""{"items":[{"title":"   "}]}""").single()

        assertEquals("未命名收藏", item.title)
    }

    @Test
    fun `非 JSON 内容抛出可读异常`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("这不是 JSON")
        }

        assertTrue(e.message.orEmpty().contains("JSON"))
    }

    @Test
    fun `缺少 items 字段时拒绝导入`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("""{"app":"LinkLoom","schemaVersion":1}""")
        }

        assertTrue(e.message.orEmpty().contains("items"))
    }

    @Test
    fun `更新版本的备份拒绝导入`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("""{"schemaVersion":99,"items":[]}""")
        }

        assertTrue(e.message.orEmpty().contains("升级"))
    }

    @Test
    fun `空备份能解析成空列表`() {
        assertTrue(BackupCodec.decode("""{"schemaVersion":1,"items":[]}""").isEmpty())
    }
}
