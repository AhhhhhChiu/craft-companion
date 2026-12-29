package com.ahhhhhchiu.craftcompanion.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.CraftCompanionApp
import com.ahhhhhchiu.craftcompanion.R
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.OutboxItemEntity
import com.ahhhhhchiu.craftcompanion.data.local.OutboxStatus
import com.ahhhhhchiu.craftcompanion.data.local.ThemeMode
import com.ahhhhhchiu.craftcompanion.data.local.UiPreferences
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureFormatter
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.data.repo.DocumentRepository
import com.ahhhhhchiu.craftcompanion.ui.capture.QuickCaptureActivity
import com.ahhhhhchiu.craftcompanion.ui.components.CraftBottomNavBar
import com.ahhhhhchiu.craftcompanion.ui.components.CraftDocsActionBar
import com.ahhhhhchiu.craftcompanion.ui.components.CraftLogoBadge
import com.ahhhhhchiu.craftcompanion.ui.components.McRefreshIndicator
import com.ahhhhhchiu.craftcompanion.ui.docs.DocNavEntry
import com.ahhhhhchiu.craftcompanion.ui.docs.DocsScreen
import com.ahhhhhchiu.craftcompanion.ui.docs.DocumentReaderScreen
import com.ahhhhhchiu.craftcompanion.ui.settings.SettingsScreen
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftCompanionTheme
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as CraftCompanionApp).container
        val repo = container.captureRepository
        val docRepo = container.documentRepository
        val startOnSettings = intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true
        val initialPrefs = runBlocking { container.settingsStore.getUiPreferences() }

        setContent {
            val uiPrefs by repo.uiPrefsFlow.collectAsStateWithLifecycle(initialValue = initialPrefs)
            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiPrefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            CraftCompanionTheme(themeMode = uiPrefs.themeMode) {
                MainShell(
                    repository = repo,
                    documentRepository = docRepo,
                    uiPrefs = uiPrefs,
                    initialTab = if (startOnSettings) 2 else initialPrefs.defaultStartTab.tabIndex
                )
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "open_settings"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    repository: CaptureRepository,
    documentRepository: DocumentRepository,
    uiPrefs: UiPreferences,
    initialTab: Int
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val palette = CraftTheme.palette
    val hazeState = remember { HazeState() }

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var showOutboxSheet by remember { mutableStateOf(false) }
    var readerStack by remember { mutableStateOf<List<DocNavEntry>>(emptyList()) }

    var isDocMultiSelect by remember { mutableStateOf(false) }
    var selectedDocIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var visibleDocIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeletingDocs by remember { mutableStateOf(false) }

    val config by repository.configFlow.collectAsStateWithLifecycle(initialValue = CraftConfig())
    val activeOutbox by repository.activeOutboxFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val allDocCards by documentRepository.docCardsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val selectedDocs = remember(allDocCards, selectedDocIds) {
        allDocCards.filter { it.docId in selectedDocIds }
    }
    val allSelectedPinned = remember(selectedDocs) {
        selectedDocs.isNotEmpty() && selectedDocs.all { it.isPinned }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab != 1 && isDocMultiSelect) {
            isDocMultiSelect = false
            selectedDocIds = emptySet()
        }
    }

    BackHandler(enabled = selectedTab == 1 && isDocMultiSelect && readerStack.isEmpty()) {
        isDocMultiSelect = false
        selectedDocIds = emptySet()
    }

    val appName = stringResource(R.string.app_name)
    val topTitle = when (selectedTab) {
        0 -> appName
        1 -> "文档"
        else -> "设置"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (uiPrefs.liquidGlassEnabled) {
                        Modifier.hazeSource(state = hazeState)
                    } else {
                        Modifier
                    }
                )
        ) {
            // 极简顶栏（固定 44dp 高度，3 个 Tab 像素级等高，多选态切换为上下文操作栏）
            val showMultiSelectHeader = selectedTab == 1 && isDocMultiSelect
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showMultiSelectHeader) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(palette.paper)
                                .clickable {
                                    isDocMultiSelect = false
                                    selectedDocIds = emptySet()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "退出多选",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "已选 ${selectedDocIds.size} 项",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary
                        )
                    }

                    val allVisibleSelected = visibleDocIds.isNotEmpty() && visibleDocIds.all { it in selectedDocIds }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accentSoft)
                            .clickable(enabled = visibleDocIds.isNotEmpty()) {
                                selectedDocIds = if (allVisibleSelected) {
                                    emptySet()
                                } else {
                                    visibleDocIds.toSet()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (allVisibleSelected) "取消全选" else "全选",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CraftLogoBadge(style = uiPrefs.logoStyle)
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Tab 丝滑交叉淡入切换
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 190)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 140))
                },
                label = "main_tab_transition",
                modifier = Modifier.weight(1f)
            ) { tab ->
                when (tab) {
                    0 -> InboxPaperScreen(
                        repository = repository,
                        config = config,
                        activeOutbox = activeOutbox,
                        onOpenOutboxSheet = { showOutboxSheet = true },
                        onGoToSettings = { selectedTab = 2 }
                    )
                    1 -> DocsScreen(
                        repository = documentRepository,
                        config = config,
                        onOpenDocument = { docId, title ->
                            readerStack = listOf(DocNavEntry(docId, title))
                        },
                        onGoToSettings = { selectedTab = 2 },
                        isMultiSelect = isDocMultiSelect,
                        selectedDocIds = selectedDocIds,
                        onEnterMultiSelect = { docId ->
                            isDocMultiSelect = true
                            selectedDocIds = setOf(docId)
                        },
                        onToggleDocSelection = { docId ->
                            val next = if (docId in selectedDocIds) {
                                selectedDocIds - docId
                            } else {
                                selectedDocIds + docId
                            }
                            selectedDocIds = next
                            if (next.isEmpty()) {
                                isDocMultiSelect = false
                            }
                        },
                        onVisibleDocIdsChanged = { visibleDocIds = it }
                    )
                    else -> SettingsScreen(
                        repository = repository,
                        uiPrefs = uiPrefs
                    )
                }
            }
        }

        // 悬浮液态玻璃底栏（多选模式下原地平滑替换为同等尺寸的操作胶囊）
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            if (selectedTab == 1 && isDocMultiSelect) {
                CraftDocsActionBar(
                    selectedCount = selectedDocIds.size,
                    allPinned = allSelectedPinned,
                    hazeState = hazeState,
                    liquidGlassEnabled = uiPrefs.liquidGlassEnabled,
                    onCopyTitle = {
                        val text = selectedDocs.joinToString("\n") { it.title }
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(
                            context,
                            if (selectedDocs.size == 1) "已复制标题" else "已复制 ${selectedDocs.size} 个标题",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onCopyId = {
                        val text = selectedDocs.joinToString("\n") { it.docId }
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(
                            context,
                            if (selectedDocs.size == 1) "已复制文档 ID" else "已复制 ${selectedDocs.size} 个文档 ID",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onCopyTitleAndId = {
                        val text = selectedDocs.joinToString("\n\n") { "${it.title}\n${it.docId}" }
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(
                            context,
                            "已复制标题与 ID（${selectedDocs.size} 项）",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onTogglePin = {
                        val targetPinned = !allSelectedPinned
                        val ids = selectedDocIds.toList()
                        scope.launch {
                            documentRepository.setPinnedBatch(ids, targetPinned)
                            Toast.makeText(
                                context,
                                if (targetPinned) "已置顶 ${ids.size} 篇文档" else "已取消置顶 ${ids.size} 篇文档",
                                Toast.LENGTH_SHORT
                            ).show()
                            isDocMultiSelect = false
                            selectedDocIds = emptySet()
                        }
                    },
                    onDelete = { showDeleteConfirm = true }
                )
            } else {
                CraftBottomNavBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onQuickCapture = {
                        context.startActivity(
                            Intent(context, QuickCaptureActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                            }
                        )
                    },
                    hazeState = hazeState,
                    liquidGlassEnabled = uiPrefs.liquidGlassEnabled
                )
            }
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { if (!isDeletingDocs) showDeleteConfirm = false },
                containerColor = palette.paper,
                title = {
                    Text(
                        text = "删除 ${selectedDocIds.size} 篇文档？",
                        color = palette.textPrimary
                    )
                },
                text = {
                    Text(
                        text = "将通过 Craft API 把所选文档移至废纸篓，并清除本地缓存。",
                        color = palette.textSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !isDeletingDocs,
                        onClick = {
                            val ids = selectedDocIds.toList()
                            isDeletingDocs = true
                            scope.launch {
                                val res = documentRepository.deleteDocuments(ids)
                                isDeletingDocs = false
                                showDeleteConfirm = false
                                res.onSuccess {
                                    Toast.makeText(context, "已删除 ${ids.size} 篇文档", Toast.LENGTH_SHORT).show()
                                    isDocMultiSelect = false
                                    selectedDocIds = emptySet()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        "删除失败：${err.message ?: "请检查网络或 API 权限"}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    ) {
                        Text(
                            text = if (isDeletingDocs) "删除中..." else "确认删除",
                            color = palette.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isDeletingDocs,
                        onClick = { showDeleteConfirm = false }
                    ) {
                        Text("取消", color = palette.textSecondary)
                    }
                }
            )
        }

        // 全屏专注阅读与单块轻编辑层（自然滑入覆盖底栏）
        AnimatedVisibility(
            visible = readerStack.isNotEmpty(),
            enter = slideInHorizontally(initialOffsetX = { it / 3 }) + fadeIn(tween(180)),
            exit = slideOutHorizontally(targetOffsetX = { it / 3 }) + fadeOut(tween(160))
        ) {
            DocumentReaderScreen(
                docStack = readerStack,
                documentRepository = documentRepository,
                captureRepository = repository,
                onPopBack = {
                    readerStack = if (readerStack.size > 1) readerStack.dropLast(1) else emptyList()
                },
                onPushSubPage = { subId, subTitle ->
                    readerStack = readerStack + DocNavEntry(subId, subTitle)
                },
                onUpdateCurrentTitle = { newTitle ->
                    if (readerStack.isNotEmpty()) {
                        readerStack = readerStack.dropLast(1) + readerStack.last().copy(title = newTitle)
                    }
                }
            )
        }
    }

    if (showOutboxSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOutboxSheet = false },
            containerColor = palette.paper,
            contentColor = palette.textPrimary
        ) {
            OutboxDetailSheet(
                items = activeOutbox,
                onRetryAll = { scope.launch { repository.retryAllFailed() } },
                onRetryItem = { id -> scope.launch { repository.retryItem(id) } },
                onDeleteItem = { id -> scope.launch { repository.deleteOutboxItem(id) } }
            )
        }
    }
}

private data class DisplayInboxEntry(
    val key: String,
    val markdown: String,
    val isPending: Boolean,
    val isFailed: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxPaperScreen(
    repository: CaptureRepository,
    config: CraftConfig,
    activeOutbox: List<OutboxItemEntity>,
    onOpenOutboxSheet: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val palette = CraftTheme.palette
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    var isRefreshing by remember { mutableStateOf(false) }

    val blockFlow = remember(config.inboxDocId) {
        if (config.inboxDocId.isBlank()) flowOf(null)
        else repository.observeCachedBlock(config.inboxDocId)
    }
    val cachedBlock by blockFlow.collectAsStateWithLifecycle(initialValue = null)
    var refreshError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(config.baseUrl, config.token, config.inboxDocId) {
        if (config.isConfigured) {
            repository.triggerImmediateSync()
            refreshError = repository.refreshInbox().exceptionOrNull()?.message
        }
    }

    if (!config.isConfigured) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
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
                        text = "前往设置填入 Craft API Base URL、Token 与默认 Inbox ID，即可开启极速采集与离线同步。",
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

    val allRemoteBlocks = remember(cachedBlock) {
        cachedBlock?.content.orEmpty().filter { it.markdown.isNotBlank() }
    }
    val callouts = remember(allRemoteBlocks) {
        allRemoteBlocks.filter { it.decorations.contains("callout") }
    }
    val remoteEntries = remember(allRemoteBlocks) {
        allRemoteBlocks.filterNot { it.decorations.contains("callout") }
    }

    val mergedEntries = remember(remoteEntries, activeOutbox) {
        val remoteNormalizedSet = remoteEntries.map { it.markdown.trim() }.toSet()
        val list = mutableListOf<DisplayInboxEntry>()
        remoteEntries.forEach { block ->
            list += DisplayInboxEntry(
                key = "remote_${block.id}",
                markdown = block.markdown,
                isPending = false,
                isFailed = false
            )
        }
        activeOutbox.forEach { item ->
            val trimmed = item.markdown.trim()
            if (trimmed !in remoteNormalizedSet || item.status == OutboxStatus.FAILED) {
                list += DisplayInboxEntry(
                    key = "outbox_${item.id}",
                    markdown = item.markdown,
                    isPending = item.status != OutboxStatus.FAILED,
                    isFailed = item.status == OutboxStatus.FAILED
                )
            }
        }
        list
    }

    val stalledOrFailed = remember(activeOutbox) {
        activeOutbox.filter { it.status == OutboxStatus.FAILED || it.retryCount > 0 }
    }

    val maxGapDp = 62.dp
    val rawPull = if (isRefreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1.25f)
    val smoothPull by animateFloatAsState(
        targetValue = rawPull,
        animationSpec = if (rawPull > 0f && !isRefreshing) {
            spring(dampingRatio = 1f, stiffness = 2000f)
        } else {
            spring(dampingRatio = 0.82f, stiffness = 360f)
        },
        label = "inbox_pull_gap"
    )
    val gapHeightDp = maxGapDp * smoothPull
    val contentOffsetPx = with(LocalDensity.current) { gapHeightDp.toPx() }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (isRefreshing) return@PullToRefreshBox
            scope.launch {
                isRefreshing = true
                try {
                    repository.triggerImmediateSync()
                    // 确保至少展示 780ms 完整红盒薯条波浪蹦跶动画
                    val result = coroutineScope {
                        val refreshJob = async { repository.refreshInbox() }
                        delay(780)
                        refreshJob.await()
                    }
                    refreshError = result.exceptionOrNull()?.message
                } finally {
                    isRefreshing = false
                }
            }
        },
        state = pullState,
        indicator = {
            McRefreshIndicator(
                pullFraction = smoothPull,
                isRefreshing = isRefreshing,
                gapHeightDp = gapHeightDp,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = contentOffsetPx
                },
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 4.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "outbox_banner_slot") {
                AnimatedVisibility(
                    visible = stalledOrFailed.isNotEmpty(),
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 400f)) + fadeIn(),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    OutboxStatusBanner(
                        items = stalledOrFailed,
                        onClick = onOpenOutboxSheet
                    )
                }
            }

            refreshError?.let { err ->
                item(key = "refresh_error") {
                    Text(
                        text = "离线缓存视图（$err）",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            item(key = "inbox_paper_card") {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = "🗂", fontSize = 16.sp)
                                Text(
                                    text = cachedBlock?.markdown?.removePrefix("🗂")?.trim()?.ifBlank { "Inbox" }
                                        ?: "Inbox",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = "${mergedEntries.size} 条",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }

                        callouts.forEach { callout ->
                            val text = callout.markdown
                                .removePrefix("<callout>")
                                .removeSuffix("</callout>")
                                .trim()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.callout)
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        if (mergedEntries.isEmpty()) {
                            Text(
                                text = "Inbox 目前很干净。点右下角 +、桌面「Craft 速记」图标或下拉控制中心磁贴，随时记录想法。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                mergedEntries.forEach { entry ->
                                    UnifiedInboxEntryRow(
                                        entry = entry,
                                        onFailedClick = onOpenOutboxSheet
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedInboxEntryRow(
    entry: DisplayInboxEntry,
    onFailedClick: () -> Unit
) {
    val palette = CraftTheme.palette
    val parsed = remember(entry.markdown) { CaptureFormatter.parseEntry(entry.markdown) }

    val pulseTransition = rememberInfiniteTransition(label = "entry_sync_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760),
            repeatMode = RepeatMode.Reverse
        ),
        label = "entry_dot_alpha"
    )

    val dotTargetColor = when {
        entry.isFailed -> palette.error
        entry.isPending -> palette.accent
        else -> palette.textMuted
    }
    val dotColor by animateColorAsState(
        targetValue = dotTargetColor,
        animationSpec = tween(durationMillis = 280),
        label = "entry_dot_color"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (entry.isPending) 0.72f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "entry_text_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (entry.isFailed) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onFailedClick)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(5.dp)
                .graphicsLayer {
                    alpha = if (entry.isPending) pulseAlpha else 1f
                }
                .clip(CircleShape)
                .background(dotColor)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                parsed.dateBadge?.let { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textSecondary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.callout)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                    )
                }
                Text(
                    text = parsed.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary.copy(alpha = textAlpha)
                )
            }

            AnimatedVisibility(
                visible = entry.isFailed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Text(
                    text = "同步失败 · 点击重试",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.error,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun PaperCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = CraftTheme.palette
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (palette.isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.25f else 0.04f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.25f else 0.06f)
            )
            .clip(shape)
            .background(palette.paper)
            .border(0.6.dp, palette.border, shape)
    ) {
        content()
    }
}

@Composable
private fun OutboxStatusBanner(
    items: List<OutboxItemEntity>,
    onClick: () -> Unit
) {
    val palette = CraftTheme.palette
    val failedCount = items.count { it.status == OutboxStatus.FAILED }
    val pendingCount = items.size - failedCount
    val isError = failedCount > 0
    val accent = if (isError) palette.error else palette.warning
    val bg = if (isError) palette.errorSoft else palette.warningSoft

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildString {
                    if (pendingCount > 0) append("待同步 $pendingCount 条")
                    if (pendingCount > 0 && failedCount > 0) append(" · ")
                    if (failedCount > 0) append("失败 $failedCount 条")
                },
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = "查看详情",
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
    }
}

@Composable
private fun OutboxDetailSheet(
    items: List<OutboxItemEntity>,
    onRetryAll: () -> Unit,
    onRetryItem: (Long) -> Unit,
    onDeleteItem: (Long) -> Unit
) {
    val palette = CraftTheme.palette

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "待同步 (${items.size})",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            TextButton(onClick = onRetryAll) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("全部重试", color = palette.accent)
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.callout,
                    border = BorderStroke(0.5.dp, palette.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.markdown,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (item.status == OutboxStatus.FAILED) {
                                    "同步失败" + (item.lastError?.let { " · $it" } ?: "")
                                } else {
                                    "等待网络恢复 · 已重试 ${item.retryCount} 次"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.status == OutboxStatus.FAILED) palette.error else palette.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRetryItem(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "重试",
                                tint = palette.accent
                            )
                        }
                        IconButton(onClick = { onDeleteItem(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除",
                                tint = palette.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
