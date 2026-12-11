package com.example.linkloom

import com.example.linkloom.data.UrlKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 判重靠链接的「候选写法」匹配，规则错了会导致误报或漏报。
 */
class UrlKeyTest {

    @Test
    fun `结尾斜杠的两种写法互相匹配`() {
        val candidates = UrlKey.candidates("https://v.douyin.com/abc/")

        assertTrue("https://v.douyin.com/abc" in candidates)
        assertTrue("https://v.douyin.com/abc/" in candidates)
    }

    @Test
    fun `带追踪参数的链接也能匹配到不带参数的版本`() {
        val candidates = UrlKey.candidates(
            "https://www.xiaohongshu.com/discovery/item/66f0?source=share&xsec=1",
        )

        assertTrue("https://www.xiaohongshu.com/discovery/item/66f0" in candidates)
    }

    @Test
    fun `锚点会被剥掉`() {
        val candidates = UrlKey.candidates("https://example.com/a#section")

        assertTrue("https://example.com/a" in candidates)
    }

    @Test
    fun `原始写法始终保留，避免误伤`() {
        val raw = "https://example.com/a?b=1"
        val candidates = UrlKey.candidates(raw)

        assertEquals(raw, candidates.first())
    }

    @Test
    fun `空链接返回空候选，调用方直接跳过判重`() {
        assertTrue(UrlKey.candidates(null).isEmpty())
        assertTrue(UrlKey.candidates("   ").isEmpty())
    }

    @Test
    fun `候选列表不含重复项`() {
        val candidates = UrlKey.candidates("https://example.com/a")

        assertEquals(candidates.size, candidates.distinct().size)
    }
}
