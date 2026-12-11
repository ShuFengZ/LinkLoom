package com.example.linkloom.data

/**
 * 链接判重的归一化规则。
 *
 * 同一个视频/文章从不同人手里分享出来，链接可能差一个结尾斜杠，
 * 或者多带一串追踪参数（`?source=...`），但内容是同一条。
 * 数据库里存的是原始链接，所以这里把候选写法都列出来，查询时用 `IN` 一次性匹配，
 * 避免为了加一列 `urlKey` 而改表结构。
 */
object UrlKey {

    fun candidates(raw: String?): List<String> {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyList()

        val noFragment = trimmed.substringBefore("#")
        val noQuery = noFragment.substringBefore("?")
        val noTrailingSlash = noQuery.trimEnd('/')

        return listOf(
            trimmed,
            noQuery,
            noTrailingSlash,
            "$noTrailingSlash/",
        ).filter { it.isNotBlank() }.distinct()
    }
}
