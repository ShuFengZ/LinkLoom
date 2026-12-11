package com.example.linkloom.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.local.ItemWithTags
import com.example.linkloom.data.model.ItemStatus
import com.example.linkloom.data.model.LibraryCounts
import com.example.linkloom.ui.components.AddTagDialog
import com.example.linkloom.ui.components.BatchActionBar
import com.example.linkloom.ui.components.DailyReviewCard
import com.example.linkloom.ui.components.EmptyState
import com.example.linkloom.ui.components.ItemCard
import com.example.linkloom.ui.components.SelectionController
import com.example.linkloom.ui.components.SelectionTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FilterOption(val status: ItemStatus?, val label: String)

private const val PREFS_DAILY_REVIEW = "linkloom_daily_review"
private const val KEY_DAILY_DATE = "daily_date"
private const val KEY_DAILY_ID = "daily_id"

private val FILTERS = listOf(
    FilterOption(null, "全部"),
    FilterOption(ItemStatus.INBOX, "未读"),
    FilterOption(ItemStatus.READ, "已读"),
    FilterOption(ItemStatus.ARCHIVED, "归档"),
)

@Composable
fun HomeScreen(
    repository: ItemRepository,
    onItemClick: (Long) -> Unit,
    onSelectionChange: (Boolean) -> Unit = {},
) {
    var selectedFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val filter = selectedFilter?.let { ItemStatus.fromName(it) }

    val entriesFlow = remember(filter) {
        if (filter == null) repository.observeAll() else repository.observeByStatus(filter)
    }
    val entries by entriesFlow.collectAsState(initial = emptyList())
    val counts by repository.counts.collectAsState(initial = LibraryCounts())

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val json = repository.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("无法写入所选位置")
                }
            }
            Toast.makeText(
                context,
                if (result.isSuccess) "备份已导出" else "导出失败：${result.exceptionOrNull()?.message}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选文件")
                }
                repository.importBackup(text)
            }
            result.onSuccess { r ->
                val message = when {
                    r.total == 0 -> "备份里没有收藏"
                    r.skipped > 0 -> "已导入 ${r.imported} 条，跳过 ${r.skipped} 条重复"
                    else -> "已导入 ${r.imported} 条"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }.onFailure { e ->
                Toast.makeText(context, "导入失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    var menuOpen by remember { mutableStateOf(false) }

    // ---------- 今日回顾 ----------
    // 每天固定推一条（跨天或换一条时才重新抽），未读优先，归档不参与。
    val dailyPrefs = remember {
        context.getSharedPreferences(PREFS_DAILY_REVIEW, Context.MODE_PRIVATE)
    }
    var dailyReview by remember { mutableStateOf<ItemWithTags?>(null) }

    suspend fun loadDailyReview(replace: Boolean) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
        val savedDate = dailyPrefs.getString(KEY_DAILY_DATE, null)
        val savedId = dailyPrefs.getLong(KEY_DAILY_ID, -1L)

        val reused = if (!replace && savedDate == today && savedId > 0) {
            repository.loadItem(savedId)
        } else {
            null
        }

        val picked = reused ?: repository.pickRandomReview(
            excludeId = if (replace) savedId else -1L,
        )

        // 抽不到（例如库里只剩当前这一条）就保留原卡片，不要把它清空
        if (picked == null) return

        dailyReview = picked
        dailyPrefs.edit()
            .putString(KEY_DAILY_DATE, today)
            .putLong(KEY_DAILY_ID, picked.item.id)
            .apply()
    }

    LaunchedEffect(counts.total) {
        if (counts.total == 0) {
            dailyReview = null
            return@LaunchedEffect
        }
        if (dailyReview == null) {
            runCatching { loadDailyReview(replace = false) }
                .onFailure { e ->
                    Toast.makeText(context, "回顾加载失败：${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    // ---------- 多选 ----------
    val selection = remember { SelectionController() }
    var showTagDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = selection.active) { selection.clear() }

    // 多选时隐藏 FAB，否则它会压在批量操作栏的「删除」上
    LaunchedEffect(selection.active) { onSelectionChange(selection.active) }

    fun runBatch(action: suspend (List<Long>) -> Unit, messageFor: (Int) -> String) {
        val ids = selection.ids.toList()
        val picked = ids.size
        scope.launch {
            runCatching { action(ids) }
                .onSuccess {
                    Toast.makeText(context, messageFor(picked), Toast.LENGTH_SHORT).show()
                    selection.clear()
                }
                .onFailure { e ->
                    Toast.makeText(context, "操作失败：${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    // 选中的全是已读时，按钮反过来变成「标为未读」
    val selectedEntries = entries.filter { it.item.id in selection.ids }
    val allSelectedRead = selectedEntries.isNotEmpty() &&
        selectedEntries.all { ItemStatus.fromName(it.item.status) == ItemStatus.READ }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selection.active) {
            SelectionTopBar(
                count = selection.count,
                onClose = { selection.clear() },
                onSelectAll = { selection.selectAll(entries.map { it.item.id }) },
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LinkLoom",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (counts.total == 0) {
                            "把散落在抖音、B站、微信里的好东西收进来"
                        } else {
                            "共 ${counts.total} 条 · ${counts.inbox} 条待读"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "备份与恢复",
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("导出备份") },
                            enabled = counts.total > 0,
                            onClick = {
                                menuOpen = false
                                val stamp =
                                    SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
                                exportLauncher.launch("LinkLoom-$stamp.json")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("从备份恢复") },
                            onClick = {
                                menuOpen = false
                                importLauncher.launch(arrayOf("*/*"))
                            },
                        )
                    }
                }
            }
        }

        if (!selection.active) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(FILTERS.size) { index ->
                    val option = FILTERS[index]
                    FilterChip(
                        selected = (option.status == null && selectedFilter == null) ||
                            (option.status != null && option.status.name == selectedFilter),
                        onClick = { selectedFilter = option.status?.name },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            // 只在「全部」视图下显示，避免和筛选结果对照不上
            if (filter == null && dailyReview != null) {
                DailyReviewCard(
                    entry = dailyReview,
                    onOpen = onItemClick,
                    onRefresh = {
                        scope.launch {
                            runCatching { loadDailyReview(replace = true) }
                                .onFailure { e ->
                                    Toast.makeText(
                                        context,
                                        "换一条失败：${e.message}",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (entries.isEmpty()) {
                EmptyState(
                    title = if (filter == null) "还没有收藏" else "这个筛选下没有内容",
                    subtitle = "在抖音、小红书、B站、微信或美团点分享，选中 LinkLoom 就能收进来。",
                    icon = Icons.Default.Star,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(entries, key = { it.item.id }) { entry ->
                        ItemCard(
                            entry = entry,
                            onClick = {
                                if (selection.active) {
                                    selection.toggle(entry.item.id)
                                } else {
                                    onItemClick(entry.item.id)
                                }
                            },
                            onLongClick = { selection.start(entry.item.id) },
                            selected = entry.item.id in selection.ids,
                        )
                    }
                }
            }
        }

        if (selection.active) {
            BatchActionBar(
                markLabel = if (allSelectedRead) "未读" else "已读",
                onMark = {
                    val target = if (allSelectedRead) ItemStatus.INBOX else ItemStatus.READ
                    runBatch(
                        action = { ids -> repository.setStatusFor(ids, target) },
                        messageFor = { n ->
                            if (allSelectedRead) "已标为未读 $n 条" else "已标为已读 $n 条"
                        },
                    )
                },
                onAddTag = { showTagDialog = true },
                onArchive = {
                    runBatch(
                        action = { ids -> repository.setStatusFor(ids, ItemStatus.ARCHIVED) },
                        messageFor = { n -> "已归档 $n 条" },
                    )
                },
                onDelete = { showDeleteConfirm = true },
            )
        }
    }

    if (showTagDialog) {
        AddTagDialog(
            onDismiss = { showTagDialog = false },
            onConfirm = { name ->
                runBatch(
                    action = { ids -> repository.addTagTo(ids, name) },
                    messageFor = { n -> "已给 $n 条加上 #$name" },
                )
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除选中的 ${selection.count} 条？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        runBatch(
                            action = { ids -> repository.deleteItems(ids) },
                            messageFor = { n -> "已删除 $n 条" },
                        )
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}
