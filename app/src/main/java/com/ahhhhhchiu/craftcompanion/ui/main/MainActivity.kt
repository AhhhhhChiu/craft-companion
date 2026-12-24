package com.ahhhhhchiu.craftcompanion.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.CraftCompanionApp
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.OutboxItemEntity
import com.ahhhhhchiu.craftcompanion.data.local.OutboxStatus
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.ui.capture.QuickCaptureActivity
import com.ahhhhhchiu.craftcompanion.ui.settings.SettingsScreen
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftCompanionTheme
import com.ahhhhhchiu.craftcompanion.ui.theme.LinearPalette
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val repo = (application as CraftCompanionApp).container.captureRepository
        val startOnSettings = intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true

        setContent {
            CraftCompanionTheme {
                MainShell(
                    repository = repo,
                    initialTab = if (startOnSettings) 1 else 0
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
    initialTab: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var showOutboxSheet by remember { mutableStateOf(false) }

    val config by repository.configFlow.collectAsStateWithLifecycle(initialValue = CraftConfig())
    val activeOutbox by repository.activeOutboxFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        containerColor = LinearPalette.Background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LinearPalette.Background)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = LinearPalette.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedTab == 0) "Inbox 队列" else "设置",
                            style = MaterialTheme.typography.titleLarge,
                            color = LinearPalette.TextPrimary
                        )
                    }

                    if (selectedTab == 0 && config.isConfigured) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.triggerImmediateSync()
                                    repository.refreshInbox()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "刷新 Inbox",
                                tint = LinearPalette.TextSecondary
                            )
                        }
                    }
                }

                if (activeOutbox.isNotEmpty()) {
                    OutboxStatusBanner(
                        items = activeOutbox,
                        onClick = { showOutboxSheet = true }
                    )
                }

                HorizontalDivider(color = LinearPalette.Border, thickness = 0.5.dp)
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = LinearPalette.Surface,
                tonalElevation = 0.dp,
                modifier = Modifier.navigationBarsPadding()
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Inbox, contentDescription = "Inbox") },
                    label = { Text("Inbox") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = LinearPalette.Accent,
                        selectedTextColor = LinearPalette.TextPrimary,
                        unselectedIconColor = LinearPalette.TextMuted,
                        unselectedTextColor = LinearPalette.TextMuted,
                        indicatorColor = LinearPalette.AccentSoft
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "设置") },
                    label = { Text("设置") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = LinearPalette.Accent,
                        selectedTextColor = LinearPalette.TextPrimary,
                        unselectedIconColor = LinearPalette.TextMuted,
                        unselectedTextColor = LinearPalette.TextMuted,
                        indicatorColor = LinearPalette.AccentSoft
                    )
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        context.startActivity(Intent(context, QuickCaptureActivity::class.java))
                    },
                    containerColor = LinearPalette.Accent,
                    contentColor = Color(0xFF0B0C10),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "极速记录")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> InboxScreen(
                    repository = repository,
                    config = config,
                    activeOutbox = activeOutbox,
                    onGoToSettings = { selectedTab = 1 }
                )
                1 -> SettingsScreen(repository = repository)
            }
        }
    }

    if (showOutboxSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOutboxSheet = false },
            containerColor = LinearPalette.Surface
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

@Composable
private fun OutboxStatusBanner(
    items: List<OutboxItemEntity>,
    onClick: () -> Unit
) {
    val failedCount = items.count { it.status == OutboxStatus.FAILED }
    val pendingCount = items.size - failedCount
    val isError = failedCount > 0
    val accent = if (isError) LinearPalette.Error else LinearPalette.Warning
    val bg = if (isError) Color(0x1AEF5350) else Color(0x1AF5A623)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                color = accent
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
private fun InboxScreen(
    repository: CaptureRepository,
    config: CraftConfig,
    activeOutbox: List<OutboxItemEntity>,
    onGoToSettings: () -> Unit
) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "尚未连接 Craft 空间",
                style = MaterialTheme.typography.titleMedium,
                color = LinearPalette.TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "先在设置页填入 Craft API Base URL、Token 与默认 Inbox ID，即可开启 3 秒极速采集与离线同步。",
                style = MaterialTheme.typography.bodySmall,
                color = LinearPalette.TextSecondary
            )
            Spacer(Modifier.height(16.dp))
            Surface(
                onClick = onGoToSettings,
                shape = RoundedCornerShape(10.dp),
                color = LinearPalette.Accent
            ) {
                Text(
                    text = "前往设置",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF0B0C10),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
        return
    }

    val remoteBlocks = remember(cachedBlock) {
        cachedBlock?.content.orEmpty().filter { it.markdown.isNotBlank() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        refreshError?.let { err ->
            item(key = "refresh_error") {
                Text(
                    text = "离线缓存视图（刷新失败：$err）",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinearPalette.TextMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }

        if (activeOutbox.isNotEmpty()) {
            item(key = "section_outbox") {
                Text(
                    text = "本地队列（待同步）",
                    style = MaterialTheme.typography.labelMedium,
                    color = LinearPalette.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                )
            }
            items(activeOutbox, key = { "outbox_${it.id}" }) { item ->
                OutboxItemCard(item)
            }
        }

        item(key = "section_remote") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (activeOutbox.isNotEmpty()) 10.dp else 0.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cachedBlock?.markdown?.ifBlank { "Inbox" } ?: "Inbox",
                    style = MaterialTheme.typography.labelMedium,
                    color = LinearPalette.TextSecondary
                )
                Text(
                    text = "${remoteBlocks.size} 条",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinearPalette.TextMuted
                )
            }
        }

        if (remoteBlocks.isEmpty()) {
            item(key = "empty_remote") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LinearPalette.Surface,
                    border = BorderStroke(1.dp, LinearPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Inbox 目前很干净。点右下角 +、桌面「Craft 速记」图标或下拉状态栏磁贴，随时记录想法。",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearPalette.TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(remoteBlocks, key = { it.id }) { block ->
                InboxBlockCard(block)
            }
        }
    }
}

@Composable
private fun OutboxItemCard(item: OutboxItemEntity) {
    val isFailed = item.status == OutboxStatus.FAILED
    val dotColor = if (isFailed) LinearPalette.Error else LinearPalette.Warning

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LinearPalette.SurfaceElevated,
        border = BorderStroke(1.dp, LinearPalette.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.markdown,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LinearPalette.TextPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            item.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = LinearPalette.Error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InboxBlockCard(block: CraftBlock) {
    val isCallout = block.decorations.contains("callout")
    val displayText = block.markdown
        .removePrefix("<callout>")
        .removeSuffix("</callout>")
        .trim()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isCallout) Color(0x147E86FF) else LinearPalette.Surface,
        border = BorderStroke(
            1.dp,
            if (isCallout) Color(0x387E86FF) else LinearPalette.Border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = displayText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isCallout) LinearPalette.TextSecondary else LinearPalette.TextPrimary,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "离线发件箱 (${items.size})",
                style = MaterialTheme.typography.titleMedium,
                color = LinearPalette.TextPrimary
            )
            TextButton(onClick = onRetryAll) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = LinearPalette.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("全部重试", color = LinearPalette.Accent)
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LinearPalette.SurfaceElevated,
                    border = BorderStroke(1.dp, LinearPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.markdown,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LinearPalette.TextPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "状态：${item.status} · 重试 ${item.retryCount} 次" +
                                    (item.lastError?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.status == OutboxStatus.FAILED) LinearPalette.Error else LinearPalette.TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRetryItem(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "重试",
                                tint = LinearPalette.Accent
                            )
                        }
                        IconButton(onClick = { onDeleteItem(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除",
                                tint = LinearPalette.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
