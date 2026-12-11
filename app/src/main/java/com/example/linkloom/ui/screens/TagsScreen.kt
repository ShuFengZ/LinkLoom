package com.example.linkloom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.local.TagWithCount
import com.example.linkloom.ui.components.EmptyState
import com.example.linkloom.ui.components.TagCountRow
import kotlinx.coroutines.launch

@Composable
fun TagsScreen(
    repository: ItemRepository,
    onTagClick: (TagWithCount) -> Unit,
) {
    val tags by repository.observeTags().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var showCreate by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<TagWithCount?>(null) }
    var renameTarget by remember { mutableStateOf<TagWithCount?>(null) }
    var deleteTarget by remember { mutableStateOf<TagWithCount?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "标签",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (tags.isEmpty()) "用标签把收藏分门别类" else "${tags.size} 个标签",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            FilledTonalIconButton(onClick = { showCreate = true }) {
                Icon(Icons.Default.Add, contentDescription = "新建标签")
            }
        }

        if (tags.isEmpty()) {
            EmptyState(
                title = "还没有标签",
                subtitle = "保存收藏时随手写上标签，之后就能按主题翻回来。",
                icon = Icons.Default.Star,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(tags, key = { it.id }) { tag ->
                    TagCountRow(
                        tag = tag,
                        onClick = { onTagClick(tag) },
                        onLongClick = { actionTarget = tag },
                    )
                }
            }
            Text(
                text = "长按标签可以删除",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 26.dp, top = 4.dp),
            )
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建标签") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("例如：职场技能") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = name.trim()
                        if (value.isNotEmpty()) {
                            scope.launch { repository.createTag(value) }
                        }
                        showCreate = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("取消") }
            },
        )
    }

    actionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(target.name) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            renameTarget = target
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("重命名") }
                    TextButton(
                        onClick = {
                            deleteTarget = target
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("删除标签") }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionTarget = null }) { Text("取消") }
            },
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名标签") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = name.trim()
                        if (value.isNotEmpty()) {
                            scope.launch { repository.renameTag(target.id, value) }
                        }
                        renameTarget = null
                    },
                    enabled = name.isNotBlank(),
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("取消") }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除标签「${target.name}」？") },
            text = { Text("标签下的 ${target.itemCount} 条收藏不会被删除，只是不再带这个标签。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { repository.deleteTag(target.id) }
                        deleteTarget = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }
}
