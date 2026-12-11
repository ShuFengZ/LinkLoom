package com.example.linkloom.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 收藏列表里的时间显示：近 7 天用相对时间，更早用日期。
 */
fun formatRelativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - millis).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        diff < 172_800_000L -> "昨天"
        diff < 604_800_000L -> "${diff / 86_400_000L} 天前"
        else -> formatDate(millis)
    }
}

fun formatDate(millis: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val current = Calendar.getInstance()
    val sameYear = target.get(Calendar.YEAR) == current.get(Calendar.YEAR)
    val pattern = if (sameYear) "M月d日" else "yyyy年M月d日"
    return SimpleDateFormat(pattern, Locale.CHINA).format(Date(millis))
}

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(millis))
