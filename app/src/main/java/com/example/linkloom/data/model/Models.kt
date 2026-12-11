package com.example.linkloom.data.model

/**
 * 收藏来源平台。NOTE 表示用户只存了一句话，没有链接。
 */
enum class ItemSource(val label: String) {
    DOUYIN("抖音"),
    BILIBILI("B站"),
    WECHAT("微信"),
    XIAOHONGSHU("小红书"),
    MEITUAN("美团"),
    WEB("网页"),
    NOTE("摘句");

    companion object {
        fun fromName(name: String?): ItemSource =
            entries.firstOrNull { it.name == name } ?: WEB
    }
}

/**
 * 收藏的阅读状态，用来避免收藏夹变成「垃圾场」。
 */
enum class ItemStatus(val label: String) {
    INBOX("未读"),
    READ("已读"),
    ARCHIVED("归档");

    companion object {
        fun fromName(name: String?): ItemStatus =
            entries.firstOrNull { it.name == name } ?: INBOX
    }
}

/**
 * 一次收藏解析的结果。UI 拿它做预览，用户确认后才落库。
 */
data class ParsedShare(
    val url: String?,
    val title: String,
    val source: ItemSource,
    val excerpt: String?,
    val author: String?,
    val suggestedTags: List<String>,
    val rawText: String,
    /** 解析出的结构化补充信息，例如美团的地址与电话 */
    val note: String? = null,
)

/**
 * 首页统计信息。
 */
data class LibraryCounts(
    val total: Int = 0,
    val inbox: Int = 0,
    val read: Int = 0,
    val archived: Int = 0,
)

/**
 * 从 JSON 备份恢复的结果。
 */
data class ImportResult(
    /** 实际写入的条数 */
    val imported: Int,
    /** 因重复被跳过的条数 */
    val skipped: Int,
    /** 备份文件里的总条数 */
    val total: Int,
)
