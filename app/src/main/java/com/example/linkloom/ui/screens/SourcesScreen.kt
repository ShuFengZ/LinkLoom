package com.example.linkloom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.model.ItemSource
import com.example.linkloom.ui.components.EmptyState
import com.example.linkloom.ui.components.ItemCard
import com.example.linkloom.ui.components.sourceColor
import kotlinx.coroutines.flow.flowOf

@Composable
fun SourcesScreen(
    repository: ItemRepository,
    onItemClick: (Long) -> Unit,
) {
    val counts by repository.observeSourceCounts().collectAsState(initial = emptyList())

    // 固定按 ItemSource 声明顺序排列，避免每次刷新顺序跳动
    val ordered = remember(counts) {
        counts.sortedBy { entry ->
            ItemSource.entries.indexOfFirst { it.name == entry.source }
        }
    }

    var selected by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(ordered) {
        val available = ordered.map { it.source }
        if (selected == null || selected !in available) {
            selected = available.firstOrNull()
        }
    }

    val entriesFlow = remember(selected) {
        selected?.let { ItemSource.fromName(it) }
            ?.let { repository.observeBySource(it) }
            ?: flowOf(emptyList())
    }
    val entries by entriesFlow.collectAsState(initial = emptyList())

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp),
        ) {
            Text(
                text = "平台",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (ordered.isEmpty()) {
                    "按来源翻收藏，找东西更快"
                } else {
                    "${ordered.size} 个来源 · 共 ${ordered.sumOf { it.itemCount }} 条"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        if (ordered.isEmpty()) {
            EmptyState(
                title = "还没有收藏",
                subtitle = "从抖音、小红书、美团分享一条进来，这里就会出现对应的平台。",
                icon = Icons.Default.Star,
            )
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ordered, key = { it.source }) { entry ->
                    val source = ItemSource.fromName(entry.source)
                    FilterChip(
                        selected = selected == source.name,
                        onClick = { selected = source.name },
                        label = { Text("${source.label} ${entry.itemCount}") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sourceColor(source)),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            if (entries.isEmpty()) {
                EmptyState(
                    title = "这个平台还没有内容",
                    subtitle = "换一个平台看看，或者分享一条新的进来。",
                    icon = Icons.Default.Star,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(entries, key = { it.item.id }) { entry ->
                        ItemCard(
                            entry = entry,
                            onClick = { onItemClick(entry.item.id) },
                        )
                    }
                }
            }
        }
    }
}
