package com.example.linkloom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.ui.screens.DetailScreen
import com.example.linkloom.ui.screens.HomeScreen
import com.example.linkloom.ui.screens.SaveDraftScreen
import com.example.linkloom.ui.screens.SearchScreen
import com.example.linkloom.ui.screens.SourcesScreen
import com.example.linkloom.ui.screens.TagItemsScreen
import com.example.linkloom.ui.screens.TagsScreen
import com.example.linkloom.ui.theme.LinkLoomTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as LinkLoomApplication).repository
        setContent {
            LinkLoomTheme {
                LinkLoomRoot(repository = repository)
            }
        }
    }
}

@Composable
fun LinkLoomRoot(repository: ItemRepository) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var openTagId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openTagName by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var composerOpen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = detailId != null || composerOpen || openTagId != null) {
        when {
            detailId != null -> detailId = null
            composerOpen -> composerOpen = false
            else -> {
                openTagId = null
                openTagName = null
            }
        }
    }

    val detail = detailId
    val tagId = openTagId

    when {
        detail != null -> DetailScreen(
            itemId = detail,
            repository = repository,
            onBack = { detailId = null },
        )

        composerOpen -> SaveDraftScreen(
            initialText = "",
            repository = repository,
            onDismiss = { composerOpen = false },
            onSaved = { composerOpen = false },
        )

        tagId != null -> TagItemsScreen(
            repository = repository,
            tagId = tagId,
            tagName = openTagName ?: "标签",
            onBack = {
                openTagId = null
                openTagName = null
            },
            onItemClick = { detailId = it },
        )

        else -> MainTabs(
            repository = repository,
            tabIndex = tabIndex,
            onTabChange = { tabIndex = it },
            onItemClick = { detailId = it },
            onTagClick = { id, name ->
                openTagId = id
                openTagName = name
            },
            onAdd = { composerOpen = true },
        )
    }
}

@Composable
private fun MainTabs(
    repository: ItemRepository,
    tabIndex: Int,
    onTabChange: (Int) -> Unit,
    onItemClick: (Long) -> Unit,
    onTagClick: (Long, String) -> Unit,
    onAdd: () -> Unit,
) {
    // 页面进入多选时通知这里，把 FAB 收起来，否则会盖住批量操作栏
    var selecting by remember { mutableStateOf(false) }

    LaunchedEffect(tabIndex) { selecting = false }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                NavigationBarItem(
                    selected = tabIndex == 0,
                    onClick = { onTabChange(0) },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("全部") },
                )
                NavigationBarItem(
                    selected = tabIndex == 1,
                    onClick = { onTabChange(1) },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("平台") },
                )
                NavigationBarItem(
                    selected = tabIndex == 2,
                    onClick = { onTabChange(2) },
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                    label = { Text("标签") },
                )
                NavigationBarItem(
                    selected = tabIndex == 3,
                    onClick = { onTabChange(3) },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("搜索") },
                )
            }
        },
        floatingActionButton = {
            if (!selecting) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加收藏")
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (tabIndex) {
                0 -> HomeScreen(
                    repository = repository,
                    onItemClick = onItemClick,
                    onSelectionChange = { selecting = it },
                )
                1 -> SourcesScreen(
                    repository = repository,
                    onItemClick = onItemClick,
                    onSelectionChange = { selecting = it },
                )
                2 -> TagsScreen(repository = repository, onTagClick = { tag ->
                    onTagClick(tag.id, tag.name)
                })
                else -> SearchScreen(repository = repository, onItemClick = onItemClick)
            }
        }
    }
}
