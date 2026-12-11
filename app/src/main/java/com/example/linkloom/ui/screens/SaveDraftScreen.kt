package com.example.linkloom.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.domain.ShareParser
import com.example.linkloom.ui.components.EditableTagChip
import com.example.linkloom.ui.components.ScreenTopBar
import com.example.linkloom.ui.components.SourceBadge
import com.example.linkloom.ui.util.formatRelativeTime
import kotlinx.coroutines.launch

/**
 * 「保存」页：手动添加收藏和系统分享进来都用这一个界面。
 * 上半部分是原文，下半部分是实时解析出的预览，用户可以改标题和标签后再落库。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveDraftScreen(
    initialText: String,
    repository: ItemRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    headerTitle: String = "添加收藏",
) {
    var raw by rememberSaveable { mutableStateOf(initialText) }
    val parsed = remember(raw) { ShareParser.parse(raw) }

    var title by remember(parsed) { mutableStateOf(parsed?.title.orEmpty()) }
    var tags by remember(parsed) { mutableStateOf(parsed?.suggestedTags.orEmpty()) }
    var tagInput by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    // 判重：链接变化时重新查一次，命中就提示（不阻止保存）
    var duplicate by remember { mutableStateOf<ItemWithTags?>(null) }
    LaunchedEffect(parsed?.url) {
        duplicate = runCatching { repository.findDuplicate(parsed?.url) }.getOrNull()
    }

    val scope = rememberCoroutineScope()

    fun addTagFromInput() {
        val name = tagInput.trim().removePrefix("#").trim()
        if (name.isNotEmpty() && tags.none { it.equals(name, ignoreCase = true) }) {
            tags = tags + name
        }
        tagInput = ""
    }

    fun save() {
        val p = parsed ?: return
        if (saving) return
        saving = true
        scope.launch {
            repository.saveParsed(
                p.copy(title = title.trim().ifBlank { p.title }),
                tags,
            )
            saving = false
            onSaved()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ScreenTopBar(
            title = headerTitle,
            onBack = onDismiss,
            subtitle = parsed?.let { "识别为${it.source.label}" },
            actions = {
                TextButton(
                    onClick = { save() },
                    enabled = parsed != null && !saving,
                ) { Text("保存") }
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 28.dp),
        ) {
            OutlinedTextField(
                value = raw,
                onValueChange = { raw = it },
                minLines = 4,
                maxLines = 8,
                placeholder = { Text("粘贴分享内容，或者直接写下一句想记住的话") },
                modifier = Modifier.fillMaxWidth(),
            )

            if (parsed == null) {
                Text(
                    text = "粘贴后会自动识别平台、剥掉「复制打开抖音」这类噪声。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                )
            } else {
                val dup = duplicate
                if (dup != null) {
                    DuplicateNotice(
                        entry = dup,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SourceBadge(parsed.source)
                            val author = parsed.author
                            if (!author.isNullOrBlank()) {
                                Text(
                                    text = author,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "预览",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Text(
                            text = "标题",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            minLines = 1,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        val excerpt = parsed.excerpt
                        if (!excerpt.isNullOrBlank() && excerpt != title) {
                            Text(
                                text = "正文",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                            )
                            Text(
                                text = excerpt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val note = parsed.note
                        if (!note.isNullOrBlank()) {
                            Text(
                                text = "备注",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                            )
                            Column {
                                note.split("\n").filter { it.isNotBlank() }
                                    .forEachIndexed { index, line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                top = if (index == 0) 0.dp else 4.dp,
                                            ),
                                        )
                                    }
                            }
                        }

                        val url = parsed.url
                        if (!url.isNullOrBlank()) {
                            Text(
                                text = "链接",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                            )
                            Text(
                                text = url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Text(
                            text = "标签",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                        )
                        if (tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(bottom = 8.dp),
                            ) {
                                tags.forEach { name ->
                                    EditableTagChip(
                                        name = name,
                                        onRemove = { tags = tags - name },
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = tagInput,
                                onValueChange = { tagInput = it },
                                singleLine = true,
                                placeholder = { Text("加个标签") },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = { addTagFromInput() },
                                enabled = tagInput.isNotBlank(),
                            ) { Text("添加") }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 已收藏提示。只提醒不拦截 —— 用户有可能确实想再存一份。
 */
@Composable
private fun DuplicateNotice(entry: ItemWithTags, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "这条已经收藏过了",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = "${formatRelativeTime(entry.item.createdAt)} · ${entry.item.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}
