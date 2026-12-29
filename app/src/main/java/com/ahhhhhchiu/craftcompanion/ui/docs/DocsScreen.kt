package com.ahhhhhchiu.craftcompanion.ui.docs

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.api.CraftSearchHit
import com.ahhhhhchiu.craftcompanion.data.repo.BlockTreeUtils
import com.ahhhhhchiu.craftcompanion.data.repo.DocCardItem
import com.ahhhhhchiu.craftcompanion.data.repo.DocumentRepository
import com.ahhhhhchiu.craftcompanion.data.repo.PreviewSnippetLine
import com.ahhhhhchiu.craftcompanion.ui.components.McRefreshIndicator
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val FILTER_ALL = "__all__"
private const val FILTER_PINNED = "__pinned__"
private const val KEY_PREFIX_DOC = "doc:"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocsScreen(
    repository: DocumentRepository,
    config: CraftConfig,
    onOpenDocument: (docId: String, title: String) -> Unit,
    onGoToSettings: () -> Unit,
    isMultiSelect: Boolean = false,
    selectedDocIds: Set<String> = emptySet(),
    onEnterMultiSelect: (docId: String) -> Unit = {},
    onToggleDocSelection: (docId: String) -> Unit = {},
    onVisibleDocIdsChanged: (List<String>) -> Unit = {}
) {
    val palette = CraftTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pullState = rememberPullToRefreshState()
    val gridState = rememberLazyGridState()

    // 后台线程预解析完成的 @Immutable 卡片模型，主线程 120Hz 滚动零 JSON/日期解析
    val docCards by repository.docCardsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by repository.foldersFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedFilter by remember { mutableStateOf(FILTER_ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchingRemote by remember { mutableStateOf(false) }
    var remoteHits by remember { mutableStateOf<List<CraftSearchHit>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingLibrary by remember { mutableStateOf(false) }
    var isLoadingFolder by remember { mutableStateOf(false) }
    var folderError by remember { mutableStateOf<String?>(null) }
    var refreshError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(config.baseUrl, config.token) {
        if (config.baseUrl.isNotBlank()) {
            isLoadingLibrary = true
            val res = repository.refreshLibrary()
            isLoadingLibrary = false
            refreshError = res.exceptionOrNull()?.message
        }
    }

    LaunchedEffect(selectedFilter) {
        folderError = null
        if (config.baseUrl.isNotBlank() && selectedFilter != FILTER_ALL && selectedFilter != FILTER_PINNED) {
            isLoadingFolder = true
            val res = repository.refreshFolderDocs(selectedFilter)
            isLoadingFolder = false
            folderError = res.exceptionOrNull()?.message
        } else {
            isLoadingFolder = false
        }
    }

    LaunchedEffect(searchQuery, config.baseUrl) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            remoteHits = emptyList()
            isSearchingRemote = false
            return@LaunchedEffect
        }
        if (config.baseUrl.isBlank()) return@LaunchedEffect
        isSearchingRemote = true
        delay(350)
        val res = repository.searchRemote(q)
        remoteHits = res.getOrDefault(emptyList())
        isSearchingRemote = false
    }

    if (config.baseUrl.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            DocsSimpleCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "尚未连接 Craft 空间",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "前往设置完成 Craft 连接后，即可浏览、检索并离线轻编辑文档。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.coreBg)
                            .clickable(onClick = onGoToSettings)
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "前往设置",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.coreFg
                        )
                    }
                }
            }
        }
        return
    }

    val docsById = remember(docCards) { docCards.associateBy { it.docId } }

    val filteredDocs = remember(docCards, selectedFilter) {
        when (selectedFilter) {
            FILTER_ALL -> docCards
            FILTER_PINNED -> docCards.filter { it.isPinned }
            else -> docCards.filter { it.folderId == selectedFilter }
        }
    }
    val pinnedDocs = remember(filteredDocs, selectedFilter) {
        if (selectedFilter == FILTER_ALL) filteredDocs.filter { it.isPinned } else emptyList()
    }
    val restDocs = remember(filteredDocs, selectedFilter) {
        if (selectedFilter == FILTER_ALL) filteredDocs.filterNot { it.isPinned } else filteredDocs
    }

    LaunchedEffect(filteredDocs) {
        onVisibleDocIdsChanged(filteredDocs.map { it.docId })
    }

    // 仅在滑动静止时触发缩略预览拉取与批量落盘，确保滚动期间 0 写库、0 重组抖动
    LaunchedEffect(gridState, filteredDocs.size, selectedFilter, searchQuery) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        snapshotFlow {
            if (gridState.isScrollInProgress) {
                emptyList()
            } else {
                gridState.layoutInfo.visibleItemsInfo
                    .mapNotNull { info -> (info.key as? String)?.takeIf { it.startsWith(KEY_PREFIX_DOC) } }
                    .map { it.removePrefix(KEY_PREFIX_DOC) }
            }
        }
            .distinctUntilChanged()
            .collect { visibleIds ->
                if (visibleIds.isNotEmpty()) {
                    repository.ensurePreviewsLoaded(visibleIds)
                }
            }
    }

    val trimmedQuery = searchQuery.trim()
    val mergedSearchItems = remember(trimmedQuery, docCards, remoteHits, docsById) {
        if (trimmedQuery.isEmpty()) return@remember emptyList()
        val seen = mutableSetOf<String>()
        val result = mutableListOf<SearchResultDisplay>()
        remoteHits.forEach { hit ->
            val docId = hit.documentId
            if (docId.isNotBlank() && seen.add(docId)) {
                val doc = docsById[docId]
                result += SearchResultDisplay(
                    docId = docId,
                    title = doc?.title ?: "匹配文档",
                    snippet = hit.markdown,
                    timeLabel = hit.lastModifiedAt?.let { BlockTreeUtils.formatRelativeTime(it) }
                        ?: doc?.timeLabel.orEmpty(),
                    isCached = doc?.isCached == true
                )
            }
        }
        docCards.filter { it.title.contains(trimmedQuery, ignoreCase = true) }.forEach { doc ->
            if (seen.add(doc.docId)) {
                result += SearchResultDisplay(
                    docId = doc.docId,
                    title = doc.title,
                    snippet = "标题匹配",
                    timeLabel = doc.timeLabel,
                    isCached = doc.isCached
                )
            }
        }
        result
    }

    val maxGapPx = with(density) { 62.dp.toPx() }

    Column(modifier = Modifier.fillMaxSize()) {
        // 极简搜索框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(shape)
                    .background(palette.paper)
                    .border(0.7.dp, palette.border, shape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "搜索标题或正文…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = palette.textMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            color = palette.textPrimary
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (isSearchingRemote) {
                    CircularProgressIndicator(
                        strokeWidth = 1.6.dp,
                        color = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                } else if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(palette.callout)
                            .clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        // 横向文件夹筛选胶囊
        if (trimmedQuery.isEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item(key = FILTER_ALL) {
                    FolderChip(
                        label = "全部",
                        selected = selectedFilter == FILTER_ALL,
                        onClick = { selectedFilter = FILTER_ALL }
                    )
                }
                item(key = FILTER_PINNED) {
                    FolderChip(
                        label = "已置顶",
                        selected = selectedFilter == FILTER_PINNED,
                        onClick = { selectedFilter = FILTER_PINNED }
                    )
                }
                items(folders, key = { it.folderId }) { folder ->
                    FolderChip(
                        label = folder.name,
                        selected = selectedFilter == folder.folderId,
                        onClick = { selectedFilter = folder.folderId }
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (isRefreshing) return@PullToRefreshBox
                scope.launch {
                    isRefreshing = true
                    try {
                        val res = coroutineScope {
                            val job = async {
                                val r = repository.refreshLibrary()
                                if (selectedFilter != FILTER_ALL && selectedFilter != FILTER_PINNED) {
                                    repository.refreshFolderDocs(selectedFilter)
                                }
                                r
                            }
                            delay(780)
                            job.await()
                        }
                        refreshError = res.exceptionOrNull()?.message
                    } finally {
                        isRefreshing = false
                    }
                }
            },
            state = pullState,
            indicator = {
                val p = if (isRefreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1.25f)
                McRefreshIndicator(
                    pullFraction = p,
                    isRefreshing = isRefreshing,
                    gapHeightDp = 62.dp * p,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = if (isRefreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1.25f)
                        translationY = maxGapPx * p
                    },
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 4.dp,
                    bottom = 112.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                refreshError?.let { err ->
                    item(key = "docs_err", span = { GridItemSpan(maxLineSpan) }, contentType = "notice") {
                        Text(
                            text = "离线缓存视图（$err）",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                if (trimmedQuery.isNotEmpty()) {
                    if (mergedSearchItems.isEmpty() && !isSearchingRemote) {
                        item(key = "search_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                            DocsSimpleCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "未找到匹配内容",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "换个关键词试试",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = mergedSearchItems,
                            key = { "hit:${it.docId}" },
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = { "search_hit" }
                        ) { hit ->
                            SearchHitCard(
                                hit = hit,
                                onClick = { onOpenDocument(hit.docId, hit.title) }
                            )
                        }
                    }
                } else {
                    if (pinnedDocs.isNotEmpty()) {
                        item(key = "pinned_header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                            Text(
                                text = "已置顶",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(
                            items = pinnedDocs,
                            key = { "$KEY_PREFIX_DOC${it.docId}" },
                            contentType = { "doc_card" }
                        ) { doc ->
                            val isSelected = isMultiSelect && doc.docId in selectedDocIds
                            CraftMiniPreviewCard(
                                doc = doc,
                                isSelected = isSelected,
                                onClick = {
                                    if (isMultiSelect) {
                                        onToggleDocSelection(doc.docId)
                                    } else {
                                        onOpenDocument(doc.docId, doc.title)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (isMultiSelect) {
                                        onToggleDocSelection(doc.docId)
                                    } else {
                                        onEnterMultiSelect(doc.docId)
                                    }
                                }
                            )
                        }
                        if (restDocs.isNotEmpty()) {
                            item(key = "all_header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                                Text(
                                    text = "全部文档",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = palette.textMuted,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }

                    val showSkeleton = restDocs.isEmpty() && pinnedDocs.isEmpty() &&
                        (isLoadingFolder || (isLoadingLibrary && selectedFilter == FILTER_ALL))

                    if (showSkeleton) {
                        items(count = 6, key = { "skel_$it" }, contentType = { "skeleton" }) {
                            DocSkeletonCard()
                        }
                    } else if (restDocs.isEmpty() && pinnedDocs.isEmpty()) {
                        item(key = "docs_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (folderError != null) {
                                        Text(
                                            text = "分类加载失败",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = folderError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted
                                        )
                                    } else {
                                        Text(
                                            text = if (selectedFilter == FILTER_PINNED) "暂无置顶文档" else "该分类下暂无文档",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = if (selectedFilter == FILTER_PINNED) {
                                                "长按任意文档卡片后点击置顶，或在阅读页右上角置顶"
                                            } else {
                                                "下拉刷新以同步最新文档目录"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = restDocs,
                            key = { "$KEY_PREFIX_DOC${it.docId}" },
                            contentType = { "doc_card" }
                        ) { doc ->
                            val isSelected = isMultiSelect && doc.docId in selectedDocIds
                            CraftMiniPreviewCard(
                                doc = doc,
                                isSelected = isSelected,
                                onClick = {
                                    if (isMultiSelect) {
                                        onToggleDocSelection(doc.docId)
                                    } else {
                                        onOpenDocument(doc.docId, doc.title)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (isMultiSelect) {
                                        onToggleDocSelection(doc.docId)
                                    } else {
                                        onEnterMultiSelect(doc.docId)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SearchResultDisplay(
    val docId: String,
    val title: String,
    val snippet: String,
    val timeLabel: String,
    val isCached: Boolean
)

@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = CraftTheme.palette
    val bg = if (selected) palette.coreBg else palette.paper
    val fg = if (selected) palette.coreFg else palette.textSecondary

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                if (selected) Modifier else Modifier.border(0.6.dp, palette.border, CircleShape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * Craft 官方风格极致纯净纵长微缩纸面卡片：
 * 去除星标、时间与状态绿点等视觉噪音，仅保留标题 + 微缩装饰正文 + 底部柔光渐隐遮罩。
 * 长按卡片进入多选模式，选中态仅以强调色高亮边框区分。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CraftMiniPreviewCard(
    doc: DocCardItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = CraftTheme.palette
    val shape = RoundedCornerShape(16.dp)
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "card_select_scale"
    )
    val borderWidth = if (isSelected) 1.8.dp else 0.75.dp
    val borderColor = if (isSelected) palette.accent else palette.border

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(214.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(palette.paper)
            .border(borderWidth, borderColor, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            val snippets = doc.snippets
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                when {
                    snippets == null -> {
                        Spacer(
                            Modifier
                                .fillMaxWidth(0.9f)
                                .height(4.5.dp)
                                .clip(CircleShape)
                                .background(palette.callout)
                        )
                        Spacer(
                            Modifier
                                .fillMaxWidth(0.74f)
                                .height(4.5.dp)
                                .clip(CircleShape)
                                .background(palette.callout)
                        )
                        Spacer(
                            Modifier
                                .fillMaxWidth(0.56f)
                                .height(4.5.dp)
                                .clip(CircleShape)
                                .background(palette.callout)
                        )
                    }
                    snippets.isEmpty() -> {
                        Text(
                            text = "空白文档",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                            color = palette.textMuted
                        )
                    }
                    else -> {
                        snippets.forEach { line ->
                            MiniSnippetRow(line)
                        }
                    }
                }
            }
        }

        // 纯净底部柔光渐隐遮罩
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(30.dp)
                .background(
                    Brush.verticalGradient(
                        0f to palette.paper.copy(alpha = 0f),
                        0.65f to palette.paper.copy(alpha = 0.90f),
                        1f to palette.paper
                    )
                )
        )
    }
}

/**
 * 与真实卡片 1:1 等高（214dp）的双列微缩纸面骨架屏卡片。
 */
@Composable
private fun DocSkeletonCard() {
    val palette = CraftTheme.palette
    val shape = RoundedCornerShape(16.dp)
    val pulse = rememberInfiniteTransition(label = "doc_skel_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820),
            repeatMode = RepeatMode.Reverse
        ),
        label = "doc_skel_alpha"
    )
    val barColor = palette.callout.copy(alpha = alpha)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(214.dp)
            .clip(shape)
            .background(palette.paper)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(
                Modifier
                    .fillMaxWidth(0.84f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Spacer(
                Modifier
                    .fillMaxWidth(0.55f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Spacer(Modifier.height(2.dp))
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor.copy(alpha = alpha * 0.72f))
            )
            Spacer(Modifier.height(2.dp))
            listOf(0.95f, 0.88f, 0.72f, 0.82f, 0.48f).forEach { w ->
                Spacer(
                    Modifier
                        .fillMaxWidth(w)
                        .height(5.5.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun MiniSnippetRow(line: PreviewSnippetLine) {
    val palette = CraftTheme.palette
    when (line.kind) {
        "callout" -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.callout)
                    .padding(horizontal = 5.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 7.5.sp,
                        lineHeight = 10.5.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        "heading" -> {
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
        "code" -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.canvas.copy(alpha = 0.9f))
                    .padding(horizontal = 5.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 7.sp,
                        lineHeight = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = palette.textSecondary.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        "bullet" -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(2.dp)
                        .clip(CircleShape)
                        .background(palette.textMuted.copy(alpha = 0.8f))
                )
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 7.5.sp,
                        lineHeight = 10.5.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        "task" -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.5.dp)
                        .size(5.5.dp)
                        .border(0.6.dp, palette.textMuted.copy(alpha = 0.6f), RoundedCornerShape(1.5.dp))
                )
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 7.5.sp,
                        lineHeight = 10.5.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        else -> {
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 7.5.sp,
                    lineHeight = 10.5.sp
                ),
                color = palette.textSecondary.copy(alpha = 0.76f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchHitCard(
    hit: SearchResultDisplay,
    onClick: () -> Unit
) {
    val palette = CraftTheme.palette
    val (emoji, cleanTitle) = remember(hit.title) { BlockTreeUtils.extractLeadingEmoji(hit.title) }
    val snippetAnnotated = remember(hit.snippet, palette.accent, palette.accentSoft) {
        MarkdownRender.parseSearchSnippet(
            raw = hit.snippet,
            highlightColor = palette.accent,
            highlightBg = palette.accentSoft
        )
    }

    DocsSimpleCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = emoji ?: "📄", fontSize = 14.sp)
                    Text(
                        text = cleanTitle.ifBlank { hit.title },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hit.isCached) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(palette.success)
                        )
                    }
                    if (hit.timeLabel.isNotBlank()) {
                        Text(
                            text = hit.timeLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = palette.textMuted
                        )
                    }
                }
            }
            if (snippetAnnotated.isNotEmpty()) {
                Text(
                    text = snippetAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    ),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DocsSimpleCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = CraftTheme.palette
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.paper)
            .border(0.75.dp, palette.border, shape)
    ) {
        content()
    }
}
