package com.example.linkloom.domain

import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ParsedShare

/**
 * 把「从抖音 / B站 / 微信分享过来的那段乱七八糟的文本」拆成结构化收藏。
 *
 * 三个平台吐出来的文案长这样：
 *   抖音：`7.43 复制打开抖音，看看【某某的作品】标题 # 话题 https://v.douyin.com/xxx/ 复制此链接，打开Dou音搜索，直接观看视频！`
 *   B站 ：`【标题-哔哩哔哩】 https://b23.tv/xxx`
 *   微信：`文章标题 https://mp.weixin.qq.com/s/xxx`
 *
 * 纯本地正则，零网络请求，所以短链（v.douyin.com / b23.tv）不会被展开。
 */
object ShareParser {

    /** 只匹配 RFC 3986 允许的 URL 字符，避免把紧跟其后的中文一起吃进去 */
    private val URL_REGEX = Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""")

    /** URL 后面经常粘着中文标点，需要从尾部剥掉 */
    private const val URL_TRAILING = "，。、；：！？）】》」』,.;:!?)]}\"'…"

    private val ZERO_WIDTH = Regex("[\u200B-\u200D\uFEFF]")

    /** 抖音分享文案里的固定噪声 */
    private val DOUYIN_NOISE = listOf(
        Regex("""^\s*\d+(?:\.\d+)?\s*"""),
        Regex("""复制打开抖音[，,]?\s*看看"""),
        Regex("""复制此链接[，,]?\s*打开\s*[Dd]ou\s*音(?:搜索)?[，,]?\s*直接观看视频[！!]?"""),
        Regex("""打开\s*[Dd]ou\s*音搜索[，,]?"""),
        Regex("""复制此链接[，,]?"""),
        Regex("""直接观看视频[！!]?"""),
        // 抖音口令码，形如 Q@k.CU / JvS:/ / :3pm
        Regex("""\b[A-Za-z0-9]{1,3}@[A-Za-z0-9]+\.[A-Za-z]{2,4}\b"""),
        Regex("""\b[A-Za-z0-9]{2,8}:/"""),
        Regex(""":\d{1,2}\s?(?:am|pm)\b"""),
    )

    /** 小红书分享文案里的固定噪声 */
    private val XIAOHONGSHU_NOISE = listOf(
        // 旧版格式：`<用户名> 发布了一篇小红书笔记，快来看吧！`
        Regex("""^.*?发布了一篇小红书笔记[，,]?\s*快来看吧[！!]?"""),
        Regex("""把这段话复制下来[，,]?\s*打开\s*【?小红书】?\s*(?:App)?\s*查看[。.]?"""),
        Regex("""复制本条信息[，,]?\s*打开\s*【?小红书】?\s*(?:App)?\s*查看精彩内容[！!]?"""),
        Regex("""打开\s*【?小红书】?\s*(?:App)?\s*查看"""),
    )

    /** 美团 / 大众点评分享里的固定文案 */
    private val MEITUAN_NOISE = listOf(
        Regex("""@美团\s*"""),
        Regex("""快来试试这家餐厅吧[！!]?"""),
        Regex("""【[^】]{0,60}】"""),
    )

    /** 各平台通用噪声 */
    private val GENERIC_NOISE = listOf(
        Regex("""^分享(?:一篇文章|一个链接|链接|网页)[：:]?\s*"""),
        Regex("""^网页链接[：:]?\s*"""),
        Regex("""^链接[：:]?\s*"""),
    )

    private val BILIBILI_SUFFIX = Regex("""\s*[-_—]\s*(?:哔哩哔哩|[Bb]ilibili)\s*$""")

    private val HASHTAG = Regex("""#\s*([^#\s]{1,24})""")

    /** 中文方括号里的字段，美团/点评用它塞店名、地址、电话 */
    private val BRACKET = Regex("""【([^】]{1,60})】""")

    private const val NOTE_SHORT_THRESHOLD = 60
    private const val NOTE_TITLE_MAX = 40
    private const val TITLE_MAX = 120

    /**
     * 解析失败或输入为空返回 null，调用方据此直接结束。
     */
    fun parse(input: String?): ParsedShare? {
        if (input.isNullOrBlank()) return null
        val raw = input.replace(ZERO_WIDTH, " ").trim()
        if (raw.isEmpty()) return null

        val urls = extractUrls(raw)
        return if (urls.isEmpty()) parseNote(raw) else parseLink(raw, urls)
    }

    // ---------- 有链接 ----------

    private fun parseLink(raw: String, urls: List<String>): ParsedShare {
        val url = urls.first()
        val source = detectSource(url)

        // 抖音、小红书、美团都把口令/提示语堆在链接后面，
        // 而标题一定在链接之前 —— 直接截断比事后逐条清洗可靠。
        var text = if (
            source == ItemSource.DOUYIN ||
            source == ItemSource.XIAOHONGSHU ||
            source == ItemSource.MEITUAN
        ) {
            val cut = raw.indexOf(url)
            if (cut > 0) raw.substring(0, cut) else raw
        } else {
            raw
        }

        // 再摘掉残余的 URL，剩下的才是标题候选
        urls.forEach { text = text.replace(it, " ") }
        text = text.replace(Regex("\\s+"), " ").trim()

        var author: String? = null
        var note: String? = null
        val tags = mutableListOf<String>()

        when (source) {
            ItemSource.DOUYIN -> {
                Regex("""【(.+?)的作品】""").find(text)?.let { match ->
                    author = match.groupValues[1].trim().ifBlank { null }
                    text = text.replace(match.value, " ")
                }
                tags += collectHashtags(text)
                text = stripNoise(text, DOUYIN_NOISE)
            }

            ItemSource.BILIBILI -> {
                // 贪婪匹配，才能吃掉标题里自带的【】（如「【硬核】xxx」）
                Regex("""【(.*)】""").find(text)?.let { match ->
                    text = match.groupValues[1]
                }
                text = text.replace(BILIBILI_SUFFIX, " ")
            }

            ItemSource.XIAOHONGSHU -> {
                tags += collectHashtags(text)
                text = stripNoise(text, XIAOHONGSHU_NOISE)
            }

            ItemSource.MEITUAN -> {
                // 美团/点评的分享是结构化的：【店名】【地址：…】【电话：…】
                val brackets = BRACKET.findAll(text).map { it.groupValues[1].trim() }.toList()
                val place = brackets.firstOrNull {
                    !it.startsWith("地址") && !it.startsWith("电话")
                }
                val address = fieldValue(brackets, "地址")
                    ?: Regex("""地址[:：]\s*([^【】]+)""").find(text)?.groupValues?.get(1)?.trim()
                val phone = fieldValue(brackets, "电话")
                    ?: Regex("""电话[:：]\s*([0-9\-+ ]{5,20})""").find(text)?.groupValues?.get(1)?.trim()

                note = buildList {
                    if (!address.isNullOrBlank()) add("地址：$address")
                    if (!phone.isNullOrBlank()) add("电话：$phone")
                }.joinToString("\n").ifBlank { null }

                text = if (!place.isNullOrBlank()) {
                    place
                } else {
                    stripNoise(text, MEITUAN_NOISE)
                }
            }

            else -> {
                text = stripNoise(text, GENERIC_NOISE)
            }
        }

        val title = cleanupTitle(text).ifBlank { defaultTitle(source) }

        val platform = platformTag(source)
        if (platform != null && tags.none { it.equals(platform, ignoreCase = true) }) {
            tags += platform
        }

        return ParsedShare(
            url = url,
            title = title,
            source = source,
            excerpt = null,
            author = author,
            suggestedTags = tags.distinct(),
            rawText = raw,
            note = note,
        )
    }

    // ---------- 没有链接（一句话） ----------

    private fun parseNote(raw: String): ParsedShare {
        val oneLine = raw.replace(Regex("\\s+"), " ").trim()

        val title: String
        val excerpt: String?
        if (oneLine.length <= NOTE_SHORT_THRESHOLD) {
            title = oneLine
            excerpt = null
        } else {
            val firstSentence = splitSentences(oneLine).firstOrNull()?.trim().orEmpty()
            val base = firstSentence.ifBlank { oneLine }
            title = if (base.length > NOTE_TITLE_MAX) {
                base.take(NOTE_TITLE_MAX).trimEnd() + "…"
            } else {
                base
            }
            excerpt = oneLine
        }

        return ParsedShare(
            url = null,
            title = title,
            source = ItemSource.NOTE,
            excerpt = excerpt,
            author = null,
            suggestedTags = collectHashtags(raw),
            rawText = raw,
        )
    }

    // ---------- 工具 ----------

    fun extractUrls(text: String): List<String> =
        URL_REGEX.findAll(text)
            .map { trimUrl(it.value) }
            .filter { it.length > 10 }
            .distinct()
            .toList()

    fun detectSource(url: String): ItemSource {
        val host = url.substringAfter("://", "")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
            .lowercase()
        return when {
            host.endsWith("douyin.com") -> ItemSource.DOUYIN
            host.endsWith("bilibili.com") || host == "b23.tv" -> ItemSource.BILIBILI
            host.endsWith("weixin.qq.com") -> ItemSource.WECHAT
            host.endsWith("xhslink.com") || host.endsWith("xiaohongshu.com") -> ItemSource.XIAOHONGSHU
            host.endsWith("dpurl.cn") || host.endsWith("meituan.com") ||
                host.endsWith("dianping.com") -> ItemSource.MEITUAN
            else -> ItemSource.WEB
        }
    }

    fun collectHashtags(text: String): List<String> =
        HASHTAG.findAll(text)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim() }
            // 抖音话题被截断时会留下 "# ..."，这种纯符号不该变成标签
            .filter { it.isNotEmpty() && it.any { ch -> ch.isLetterOrDigit() } }
            .distinct()
            .toList()

    private fun trimUrl(raw: String): String {
        var url = raw
        while (url.isNotEmpty() && url.last() in URL_TRAILING) {
            url = url.dropLast(1)
        }
        return url
    }

    private fun stripNoise(text: String, patterns: List<Regex>): String {
        var result = text
        patterns.forEach { result = result.replace(it, " ") }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * 从「地址：xxx」这类字段里取值，兼容全角/半角冒号。
     */
    private fun fieldValue(brackets: List<String>, key: String): String? {
        val raw = brackets.firstOrNull { it.startsWith(key) } ?: return null
        val value = when {
            raw.contains("：") -> raw.substringAfter("：")
            raw.contains(":") -> raw.substringAfter(":")
            else -> raw.removePrefix(key)
        }
        return value.trim().takeIf { it.isNotEmpty() }
    }

    private fun cleanupTitle(text: String): String {
        var t = text
            .replace(HASHTAG, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart(::isEdgeFiller)
            .trimEnd(::isEdgeFiller)
            .trim()
        // 只清除句读和分隔符，保留标题本身可能带的【】等括号
        t = t.trim { ch ->
            ch.isWhitespace() || ch in "，。、；：,.;:—–·|/\\"
        }
        if (t.length > TITLE_MAX) {
            t = t.take(TITLE_MAX).trimEnd() + "…"
        }
        return t
    }

    /**
     * 首尾的空白、emoji、零宽连接符。用 Char 判断而不是正则，
     * 避免代理对范围误伤全角标点。
     */
    private fun isEdgeFiller(ch: Char): Boolean =
        ch.isWhitespace() || ch.isSurrogate() || ch == '\uFE0F' || ch == '\u200D'

    private fun splitSentences(text: String): List<String> =
        text.split(Regex("""(?<=[。！？!?])""")).filter { it.isNotBlank() }

    private fun defaultTitle(source: ItemSource): String = when (source) {
        ItemSource.DOUYIN -> "抖音视频"
        ItemSource.BILIBILI -> "B站视频"
        ItemSource.WECHAT -> "微信文章"
        ItemSource.XIAOHONGSHU -> "小红书笔记"
        ItemSource.MEITUAN -> "美团店铺"
        ItemSource.NOTE -> "一句话"
        ItemSource.WEB -> "网页收藏"
    }

    private fun platformTag(source: ItemSource): String? = when (source) {
        ItemSource.DOUYIN -> "抖音"
        ItemSource.BILIBILI -> "B站"
        ItemSource.WECHAT -> "公众号"
        ItemSource.XIAOHONGSHU -> "小红书"
        ItemSource.MEITUAN -> "美团"
        ItemSource.NOTE, ItemSource.WEB -> null
    }
}
