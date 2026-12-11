package com.example.linkloom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.ui.components.EmptyState
import com.example.linkloom.ui.components.ItemCard
import com.example.linkloom.ui.components.ScreenTopBar

@Composable
fun TagItemsScreen(
    repository: ItemRepository,
    tagId: Long,
    tagName: String,
    onBack: () -> Unit,
    onItemClick: (Long) -> Unit,
) {
    val entries by remember(tagId) { repository.observeByTag(tagId) }
        .collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar(
            title = "#$tagName",
            subtitle = "${entries.size} 条收藏",
            onBack = onBack,
        )

        if (entries.isEmpty()) {
            EmptyState(
                title = "这个标签下还没有内容",
                subtitle = "保存收藏时可以给它打上这个标签。",
                icon = Icons.Default.Star,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(entries, key = { it.item.id }) { entry ->
                    ItemCard(entry = entry, onClick = { onItemClick(entry.item.id) })
                }
            }
        }
    }
}
