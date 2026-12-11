package com.example.linkloom.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.data.model.ItemStatus
import com.example.linkloom.ui.components.EditableTagChip
import com.example.linkloom.ui.components.ScreenTopBar
import com.example.linkloom.ui.components.SourceBadge
import com.example.linkloom.ui.components.TagPill
import com.example.linkloom.ui.components.sourceColor
import com.example.linkloom.ui.util.formatDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    itemId: Long,
    repository: ItemRepository,
    onBack: () -> Unit,
) {
    val entry by repository.observeItem(itemId).collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var editing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    var draftTitle by remember { mutableStateOf("") }
    var draftExcerpt by remember { mutableStateOf("") }
    var draftNote by remember { mutableStateOf("") }
    var draftTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagInput by remember { mutableStateOf("") }

    val current = entry
    if (current == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }
        return
    }

    val item = current.item
    val source = ItemSource.fromName(item.source)
    val status = ItemStatus.fromName(item.status)
    val accent = sourceColor(source)

    fun beginEdit() {
        draftTitle = item.title
        draftExcerpt = item.excerpt.orEmpty()
        draftNote = item.note.orEmpty()
        draftTags = current.tags.map { it.name }
        tagInput = ""
        editing = true
    }

    fun commitEdit() {
        scope.launch {
            repository.updateItem(
                item.copy(
                    title = draftTitle.trim().ifBlank { item.title },
                    excerpt = draftExcerpt.trim().ifBlank { null },
                    note = draftNote.trim().ifBlank { null },
                ),
                draftTags,
            )
            editing = false
        }
    }

    fun addTagFromInput() {
        val name = tagInput.trim().removePrefix("#").trim()
        if (name.isNotEmpty() && draftTags.none { it.equals(name, ignoreCase = true) }) {
            draftTags = draftTags + name
        }
        tagInput = ""
    }

    fun openUrl() {
        val url = item.url ?: return
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(context, "没有可以打开这个链接的应用", Toast.LENGTH_SHORT).show()
            }
    }

    /** 把整条收藏整理成可以直接发人的纯文本 */
    fun copyToClipboard() {
        val text = buildString {
            append(item.title)
            item.excerpt?.takeIf { it.isNotBlank() && it != item.title }?.let {
                append("\n").append(it)
            }
            item.note?.takeIf { it.isNotBlank() }?.let {
                append("\n").append(it)
            }
            item.url?.takeIf { it.isNotBlank() }?.let {
                append("\n").append(it)
            }
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("LinkLoom", text))
        // Android 13 起系统自带复制提示，不再重复弹 Toast
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ScreenTopBar(
            title = if (editing) "编辑收藏" else "收藏详情",
            onBack = { if (editing) editing = false else onBack() },
            actions = {
                if (editing) {
                    TextButton(onClick = { commitEdit() }) { Text("保存") }
                } else {
                    IconButton(onClick = { beginEdit() }) {
                        Icon(Icons.Default.Edit, contentDescription = "编辑")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("复制全部内容") },
                                onClick = {
                                    menuOpen = false
                                    copyToClipboard()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (status == ItemStatus.INBOX) "标记为已读" else "标记为未读")
                                },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        repository.setStatus(
                                            item.id,
                                            if (status == ItemStatus.INBOX) ItemStatus.READ else ItemStatus.INBOX,
                                        )
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (status == ItemStatus.ARCHIVED) "取消归档" else "归档")
                                },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        repository.setStatus(
                                            item.id,
                                            if (status == ItemStatus.ARCHIVED) ItemStatus.READ else ItemStatus.ARCHIVED,
                                        )
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除这条收藏") },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                },
                            )
                        }
                    }
                }
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(source)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (status) {
                        ItemStatus.INBOX -> MaterialTheme.colorScheme.primary
                        ItemStatus.READ -> MaterialTheme.colorScheme.onSurfaceVariant
                        ItemStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatDateTime(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (editing) {
                SectionLabel("标题")
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    minLines = 1,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                SectionLabel("摘句 / 原文")
                OutlinedTextField(
                    value = draftExcerpt,
                    onValueChange = { draftExcerpt = it },
                    minLines = 2,
                    maxLines = 8,
                    placeholder = { Text("值得记住的那句话") },
                    modifier = Modifier.fillMaxWidth(),
                )

                SectionLabel("备注")
                OutlinedTextField(
                    value = draftNote,
                    onValueChange = { draftNote = it },
                    minLines = 3,
                    maxLines = 10,
                    placeholder = { Text("为什么收藏它、以后怎么用") },
                    modifier = Modifier.fillMaxWidth(),
                )

                SectionLabel("标签")
                if (draftTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        draftTags.forEach { name ->
                            EditableTagChip(
                                name = name,
                                onRemove = { draftTags = draftTags - name },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        singleLine = true,
                        placeholder = { Text("输入新标签") },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { addTagFromInput() },
                        enabled = tagInput.isNotBlank(),
                    ) { Text("添加") }
                }
            } else {
                // 长按任意文字即可选中复制
                SelectionContainer {
                    Column {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 16.dp),
                        )

                        val excerpt = item.excerpt
                        if (!excerpt.isNullOrBlank() && excerpt != item.title) {
                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Min)
                                    .padding(top = 16.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accent.copy(alpha = 0.45f)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = excerpt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val note = item.note
                        if (!note.isNullOrBlank()) {
                            SectionLabel("备注")
                            Column {
                                note.split("\n").filter { it.isNotBlank() }
                                    .forEachIndexed { index, line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(
                                                top = if (index == 0) 0.dp else 6.dp,
                                            ),
                                        )
                                    }
                            }
                        }

                        if (current.tags.isNotEmpty()) {
                            SectionLabel("标签")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                current.tags.forEach { TagPill(it) }
                            }
                        }

                        val url = item.url
                        if (!url.isNullOrBlank()) {
                            SectionLabel("原文链接")
                            Text(
                                text = url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { openUrl() },
                            )
                        }

                        val raw = item.rawText
                        if (!raw.isNullOrBlank() && raw != item.title && raw != excerpt) {
                            SectionLabel("原始分享")
                            Text(
                                text = raw,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (!editing && !item.url.isNullOrBlank()) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = { openUrl() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Text("打开原文")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这条收藏？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            repository.deleteItem(item.id)
                            onBack()
                        }
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 7.dp),
    )
}
