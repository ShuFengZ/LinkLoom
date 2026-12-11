package com.example.linkloom.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 列表多选状态。用 `remember { SelectionController() }` 由各页面持有一份。
 *
 * 只在「长按进入」后生效：未进入多选时点击卡片依旧是打开详情。
 */
class SelectionController {

    var active by mutableStateOf(false)
        private set

    var ids by mutableStateOf<Set<Long>>(emptySet())
        private set

    val count: Int get() = ids.size

    /** 长按某条进入多选 */
    fun start(id: Long) {
        active = true
        ids = setOf(id)
    }

    fun toggle(id: Long) {
        if (!active) return
        ids = if (id in ids) ids - id else ids + id
        if (ids.isEmpty()) active = false
    }

    fun selectAll(all: Collection<Long>) {
        ids = all.toSet()
        active = ids.isNotEmpty()
    }

    fun clear() {
        active = false
        ids = emptySet()
    }
}
