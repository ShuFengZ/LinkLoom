package com.example.linkloom

import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.domain.ShareParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 解析器是整个 App 的核心，这里用真实分享文案做回归测试。
 */
class ShareParserTest {

    @Test
    fun `抖音分享文本能剥掉噪声并提取作者`() {
        val raw = "7.43 复制打开抖音，看看【设计师阿伟的作品】3个让PPT瞬间高级的排版技巧 # PPT设计 # 职场技能 " +
            "https://v.douyin.com/iRNBho7q/ 复制此链接，打开Dou音搜索，直接观看视频！"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.DOUYIN, parsed.source)
        assertEquals("https://v.douyin.com/iRNBho7q/", parsed.url)
        assertEquals("3个让PPT瞬间高级的排版技巧", parsed.title)
        assertEquals("设计师阿伟", parsed.author)
        assertEquals(listOf("PPT设计", "职场技能", "抖音"), parsed.suggestedTags)
    }

    @Test
    fun `抖音文本没有话题时只带平台标签`() {
        val raw = "3.21 复制打开抖音，看看【小王的作品】这个收纳技巧太实用了 " +
            "https://v.douyin.com/abc123/ 复制此链接，打开Dou音搜索，直接观看视频！"

        val parsed = ShareParser.parse(raw)!!

        assertEquals("这个收纳技巧太实用了", parsed.title)
        assertEquals("小王", parsed.author)
        assertEquals(listOf("抖音"), parsed.suggestedTags)
    }

    @Test
    fun `B站标题里自带的方括号要保留`() {
        val raw = "【【硬核】半小时搞懂Transformer-哔哩哔哩】 https://b23.tv/AbCdEf"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.BILIBILI, parsed.source)
        assertEquals("【硬核】半小时搞懂Transformer", parsed.title)
        assertEquals(listOf("B站"), parsed.suggestedTags)
    }

    @Test
    fun `微信文章取链接前的文字作为标题`() {
        val raw = "这篇文章讲透了为什么会拖延 https://mp.weixin.qq.com/s/AbCdEfGhIjK"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.WECHAT, parsed.source)
        assertEquals("这篇文章讲透了为什么会拖延", parsed.title)
        assertEquals(listOf("公众号"), parsed.suggestedTags)
    }

    @Test
    fun `URL 紧跟中文时不能被一起吞掉`() {
        val raw = "看这个 https://b23.tv/xYz123。拍得真好"

        val parsed = ShareParser.parse(raw)!!

        assertEquals("https://b23.tv/xYz123", parsed.url)
        assertTrue(parsed.title.contains("拍得真好"))
    }

    @Test
    fun `没有链接时识别为一句话收藏`() {
        val raw = "真正的自由不是想做什么就做什么，而是不想做什么就可以不做什么。"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.NOTE, parsed.source)
        assertNull(parsed.url)
        assertEquals(raw, parsed.title)
        assertNull(parsed.excerpt)
    }

    @Test
    fun `长段落用首句做标题、全文做正文`() {
        val raw = "我们终其一生都在寻找那个和自己灵魂相近的人。后来才发现，唯一契合的只有自己，" +
            "人生的本质就是一个人活着，不要对别人心存太多期待。"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.NOTE, parsed.source)
        assertTrue(parsed.title.endsWith("。"))
        assertEquals(raw, parsed.excerpt)
    }

    @Test
    fun `抖音口令码不能混进标题`() {
        val raw = "4.84 复制打开抖音，看看【Suki讲粤语的作品】粤语万能词【冇】的用法，你知道吗？ # 粤语 # ... " +
            "https://v.douyin.com/DsMh0fSGzXM/ Q@k.CU JvS:/ :3pm 03/27"

        val parsed = ShareParser.parse(raw)!!

        assertEquals("粤语万能词【冇】的用法，你知道吗？", parsed.title)
        assertEquals("Suki讲粤语", parsed.author)
        assertEquals("https://v.douyin.com/DsMh0fSGzXM/", parsed.url)
        assertEquals(listOf("粤语", "抖音"), parsed.suggestedTags)
    }

    @Test
    fun `小红书新版分享取链接前的文字作为标题`() {
        val raw = "减肥期千万别去新疆 因为根本控制不住 https://xhslink.com/o/95tHgDRYZU0 " +
            "把这段话复制下来，打开【小红书】查看。"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.XIAOHONGSHU, parsed.source)
        assertEquals("https://xhslink.com/o/95tHgDRYZU0", parsed.url)
        assertEquals("减肥期千万别去新疆 因为根本控制不住", parsed.title)
        assertEquals(listOf("小红书"), parsed.suggestedTags)
    }

    @Test
    fun `小红书旧版分享能去掉发布提示和表情`() {
        val raw = "小明 发布了一篇小红书笔记，快来看吧！ \uD83D\uDE06 秋天一定要去的9个地方 " +
            "\uD83D\uDE06 http://xhslink.com/abc123，复制本条信息，打开【小红书】App查看精彩内容！"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.XIAOHONGSHU, parsed.source)
        assertEquals("秋天一定要去的9个地方", parsed.title)
    }

    @Test
    fun `小红书长链也能识别`() {
        val parsed = ShareParser.parse(
            "这家店真的绝了 https://www.xiaohongshu.com/discovery/item/66f0abc",
        )!!

        assertEquals(ItemSource.XIAOHONGSHU, parsed.source)
        assertEquals("这家店真的绝了", parsed.title)
    }

    @Test
    fun `美团分享能拆出店名地址和电话`() {
        val raw = "【客典客家菜（乐平嘉洲广场店）】快来试试这家餐厅吧！ " +
            "【地址：三水区乐平嘉洲广场L4-A-112】【电话：18088838373】@美团 http://dpurl.cn/4XSiUdIz"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.MEITUAN, parsed.source)
        assertEquals("客典客家菜（乐平嘉洲广场店）", parsed.title)
        assertEquals("地址：三水区乐平嘉洲广场L4-A-112\n电话：18088838373", parsed.note)
        assertEquals(listOf("美团"), parsed.suggestedTags)
    }

    @Test
    fun `美团分享没有店名时不留方括号噪声`() {
        val raw = "【地址：三水区乐平嘉洲广场】【电话：18088838373】快来试试这家餐厅吧！@美团 " +
            "http://dpurl.cn/abc123"

        val parsed = ShareParser.parse(raw)!!

        assertEquals(ItemSource.MEITUAN, parsed.source)
        assertEquals("三水区乐平嘉洲广场", parsed.note?.lines()?.first()?.removePrefix("地址："))
        assertTrue(parsed.title.isNotBlank())
    }

    @Test
    fun `空输入返回 null`() {
        assertNull(ShareParser.parse(null))
        assertNull(ShareParser.parse("   "))
    }
}
