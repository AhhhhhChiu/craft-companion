package com.ahhhhhchiu.craftcompanion.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.AppLogoStyle
import com.ahhhhhchiu.craftcompanion.data.local.DefaultStartTab
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.data.local.ThemeMode
import com.ahhhhhchiu.craftcompanion.data.local.UiPreferences
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureFormatter
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.ui.components.CraftLogoBadge
import com.ahhhhhchiu.craftcompanion.ui.theme.AppIconManager
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface ConnectionStatus {
    data object Unconfigured : ConnectionStatus
    data object Checking : ConnectionStatus
    data class Connected(val inboxTitle: String) : ConnectionStatus
    data class Unreachable(val reason: String) : ConnectionStatus
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: CaptureRepository,
    uiPrefs: UiPreferences,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val palette = CraftTheme.palette
    val savedConfig by repository.configFlow.collectAsStateWithLifecycle(initialValue = CraftConfig())

    var status by remember { mutableStateOf<ConnectionStatus>(ConnectionStatus.Unconfigured) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }

    // 静默探测连接状态，无需在主界面暴露任何调试按钮
    LaunchedEffect(savedConfig.baseUrl, savedConfig.token, savedConfig.inboxDocId) {
        if (!savedConfig.isConfigured) {
            status = ConnectionStatus.Unconfigured
            return@LaunchedEffect
        }
        status = ConnectionStatus.Checking
        status = repository.testConnection(savedConfig).fold(
            onSuccess = { ConnectionStatus.Connected(it.inboxTitle.ifBlank { "Inbox" }) },
            onFailure = { ConnectionStatus.Unreachable(it.message ?: "暂未连通") }
        )
    }

    val displayDomain = remember(savedConfig.baseUrl) {
        CaptureFormatter.extractDisplayDomain(savedConfig.baseUrl)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 一、外观（三档可视化缩略图 + 底栏液态玻璃开关）
        SettingsSection(title = "外观") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePreviewCard(
                    label = "系统",
                    mode = ThemeMode.SYSTEM,
                    selected = uiPrefs.themeMode == ThemeMode.SYSTEM,
                    onClick = { scope.launch { repository.setThemeMode(ThemeMode.SYSTEM) } },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    label = "浅色",
                    mode = ThemeMode.LIGHT,
                    selected = uiPrefs.themeMode == ThemeMode.LIGHT,
                    onClick = { scope.launch { repository.setThemeMode(ThemeMode.LIGHT) } },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    label = "深色",
                    mode = ThemeMode.DARK,
                    selected = uiPrefs.themeMode == ThemeMode.DARK,
                    onClick = { scope.launch { repository.setThemeMode(ThemeMode.DARK) } },
                    modifier = Modifier.weight(1f)
                )
            }
            GroupDivider()
            // 应用图标配色切换（同步顶栏徽标、主/副桌面图标与小组件）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "应用图标",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "同步顶栏与桌面图标",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppLogoStyle.entries.forEach { item ->
                        val selected = uiPrefs.logoStyle == item
                        LogoStyleCard(
                            style = item,
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        repository.setLogoStyle(item)
                                        AppIconManager.applyLauncherIcon(context, item)
                                        Toast.makeText(
                                            context,
                                            "已切换为「${item.label}」图标",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            GroupDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch { repository.setLiquidGlassEnabled(!uiPrefs.liquidGlassEnabled) }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "底栏液态玻璃",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "导航栏磨砂折射效果",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = uiPrefs.liquidGlassEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { repository.setLiquidGlassEnabled(enabled) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.paper,
                        uncheckedTrackColor = palette.textMuted.copy(alpha = 0.35f),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            GroupDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "默认启动页",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "打开应用时优先展示的页面",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.callout)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        DefaultStartTab.INBOX to "Inbox",
                        DefaultStartTab.DOCS to "文档"
                    ).forEach { (tab, label) ->
                        val selected = uiPrefs.defaultStartTab == tab
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) palette.paper else Color.Transparent)
                                .clickable {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch { repository.setDefaultStartTab(tab) }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.textPrimary else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 二、Craft 连接（方案 A：平时仅展示一行清爽状态摘要，点击弹层编辑）
        SettingsSection(title = "Craft 连接") {
            val dotColor = when (status) {
                is ConnectionStatus.Connected -> palette.success
                is ConnectionStatus.Checking -> palette.accent
                is ConnectionStatus.Unreachable -> palette.warning
                ConnectionStatus.Unconfigured -> palette.textMuted
            }
            val primaryLabel = when (val s = status) {
                is ConnectionStatus.Connected -> "已连接 · ${s.inboxTitle}"
                ConnectionStatus.Checking -> "正在检查连接..."
                is ConnectionStatus.Unreachable -> "已配置 · 暂未连通"
                ConnectionStatus.Unconfigured -> "未连接 Craft"
            }
            val secondaryLabel = when {
                !savedConfig.isConfigured -> "轻点填写 API 地址与 Token"
                status is ConnectionStatus.Unreachable -> (status as ConnectionStatus.Unreachable).reason
                displayDomain.isNotBlank() -> displayDomain
                else -> savedConfig.baseUrl
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEditSheet = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (status is ConnectionStatus.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(9.dp),
                                strokeWidth = 1.5.dp,
                                color = palette.accent
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = secondaryLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 15.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "编辑连接",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 三、数据与系统
        SettingsSection(title = "数据与系统") {
            ActionRow(
                title = "导出配置 JSON",
                subtitle = "复制到剪贴板，方便换机迁移",
                onClick = {
                    val jsonStr = SettingsStore.exportJson(savedConfig)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("CraftletConfig", jsonStr))
                    Toast.makeText(context, "配置 JSON 已复制到剪贴板", Toast.LENGTH_SHORT).show()
                }
            )
            GroupDivider()
            ActionRow(
                title = "导入配置 JSON",
                subtitle = "从 JSON 文本快速导入",
                onClick = { showImportSheet = true }
            )

            GroupDivider()
            ActionRow(
                title = "HyperOS 后台无限制",
                subtitle = "保障断网恢复后自动补发",
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }
            )
        }

        Text(
            text = "凭据仅保存在本机私有存储中，已禁用系统云备份。",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }

    if (showEditSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = sheetState,
            containerColor = palette.paper,
            contentColor = palette.textPrimary
        ) {
            ConnectionEditSheet(
                initialConfig = savedConfig,
                onCancel = { showEditSheet = false },
                onVerifyAndSave = { cfg ->
                    repository.testConnection(cfg).onSuccess { result ->
                        repository.saveConfig(cfg)
                        repository.triggerImmediateSync()
                        status = ConnectionStatus.Connected(result.inboxTitle.ifBlank { "Inbox" })
                        showEditSheet = false
                        Toast.makeText(context, "已验证并保存", Toast.LENGTH_SHORT).show()
                    }
                },
                onForceSave = { cfg ->
                    repository.saveConfig(cfg)
                    repository.triggerImmediateSync()
                    showEditSheet = false
                    Toast.makeText(context, "已保存配置", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    if (showImportSheet) {
        val importSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState = importSheetState,
            containerColor = palette.paper,
            contentColor = palette.textPrimary
        ) {
            ImportJsonSheetContent(
                onDismiss = { showImportSheet = false },
                onImport = { cfg ->
                    showImportSheet = false
                    scope.launch {
                        repository.saveConfig(cfg)
                        repository.triggerImmediateSync()
                        Toast.makeText(context, "已导入并保存", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
private fun ImportJsonSheetContent(
    onDismiss: () -> Unit,
    onImport: (CraftConfig) -> Unit
) {
    val palette = CraftTheme.palette
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var rawText by remember { mutableStateOf("") }

    val validationResult = remember(rawText) {
        if (rawText.isBlank()) null else SettingsStore.importJson(rawText)
    }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 顶栏：干净无底粗体标题 + 无底关闭图标
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "导入配置",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = palette.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = "粘贴已导出的 JSON 配置，校验通过后覆盖当前连接。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )

        Spacer(Modifier.height(6.dp))

        // 等宽 JSON 粘贴区（轻描边便于识别代码输入框）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.canvas.copy(alpha = 0.65f))
                .border(0.7.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            if (rawText.isEmpty()) {
                Text(
                    text = "{\n  \"baseUrl\": \"https://connect.craft.do/...\",\n  \"token\": \"pdk_...\",\n  \"inboxDocId\": \"...\"\n}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = palette.textMuted
                )
            }
            BasicTextField(
                value = rawText,
                onValueChange = { rawText = it },
                textStyle = TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textPrimary
                ),
                cursorBrush = SolidColor(palette.accent),
                minLines = 5,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        // 实时校验状态提示
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 12.dp)
        ) {
            validationResult?.fold(
                onSuccess = {
                    Text(
                        text = "✓ 配置格式有效，可直接导入",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.success
                    )
                },
                onFailure = { err ->
                    Text(
                        text = err.message ?: "JSON 格式有误，请检查括号或引号",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.error
                    )
                }
            ) ?: Spacer(Modifier.height(16.dp))
        }

        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)

        // 底部工具栏：左侧无底蓝字从剪贴板粘贴，右侧唯一实心主按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isBlank()) {
                            Toast.makeText(context, "剪贴板为空", Toast.LENGTH_SHORT).show()
                        } else {
                            rawText = clip
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "从剪贴板粘贴",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.accent
                )
            }

            val parsedCfg = validationResult?.getOrNull()
            val canImport = parsedCfg != null
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (canImport) palette.coreBg else palette.callout)
                    .clickable(enabled = canImport) { parsedCfg?.let(onImport) }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "导入并保存",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (canImport) palette.coreFg else palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun ConnectionEditSheet(
    initialConfig: CraftConfig,
    onCancel: () -> Unit,
    onVerifyAndSave: suspend (CraftConfig) -> Result<*>,
    onForceSave: suspend (CraftConfig) -> Unit
) {
    val palette = CraftTheme.palette
    val scope = rememberCoroutineScope()

    var baseUrl by remember(initialConfig) { mutableStateOf(initialConfig.baseUrl) }
    var token by remember(initialConfig) { mutableStateOf(initialConfig.token) }
    var inboxDocId by remember(initialConfig) { mutableStateOf(initialConfig.inboxDocId) }
    var showToken by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 标准原生 Sheet 顶部导航：取消 / 标题 / 完成
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "取消",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !verifying, onClick = onCancel)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
            Text(
                text = "Craft 连接",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !verifying) {
                        val cfg = CraftConfig(baseUrl, token, inboxDocId).normalized()
                        verifying = true
                        errorMsg = null
                        scope.launch {
                            val res = onVerifyAndSave(cfg)
                            verifying = false
                            res.onFailure {
                                errorMsg = it.message ?: "连接失败，请检查地址与 Token"
                            }
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                if (verifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.8.dp,
                        color = palette.accent
                    )
                }
                Text(
                    text = if (verifying) "验证中…" else "完成",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }
        }

        // 内联 3 行干净输入组
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.callout)
        ) {
            InlineFieldRow(
                label = "API Base URL",
                value = baseUrl,
                placeholder = "https://connect.craft.do/links/<id>/api/v1",
                onValueChange = { baseUrl = it; errorMsg = null }
            )
            GroupDivider()
            InlineFieldRow(
                label = "Bearer Token（可选）",
                value = token,
                placeholder = "pdk_...",
                isPassword = !showToken,
                onValueChange = { token = it; errorMsg = null },
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showToken = !showToken }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "切换 Token 可见性",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            )
            GroupDivider()
            InlineFieldRow(
                label = "默认 Inbox 文档 ID",
                value = inboxDocId,
                placeholder = "Craft 根块 ID（rootBlockId）",
                onValueChange = { inboxDocId = it; errorMsg = null }
            )
        }

        // 校验失败提示 + 低调兜底「仍然保存」
        errorMsg?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.errorSoft)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = palette.error,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.error,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "仍然保存",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val cfg = CraftConfig(baseUrl, token, inboxDocId).normalized()
                            scope.launch { onForceSave(cfg) }
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        Text(
            text = "点击「完成」时自动验证连通性并保存",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = CraftTheme.palette
    val shape = RoundedCornerShape(18.dp)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.paper)
                .border(0.6.dp, palette.border, shape)
        ) {
            content()
        }
    }
}

@Composable
private fun GroupDivider() {
    val palette = CraftTheme.palette
    HorizontalDivider(
        color = palette.divider,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 16.dp)
    )
}

@Composable
private fun InlineFieldRow(
    label: String,
    value: String,
    placeholder: String,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = CraftTheme.palette

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontSize = 13.5.sp,
                            color = palette.textMuted.copy(alpha = 0.7f),
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                    textStyle = TextStyle(
                        fontSize = 13.5.sp,
                        color = palette.textPrimary,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = CraftTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CraftTheme.palette
    val previewShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(previewShape)
                .border(
                    width = if (selected) 2.dp else 0.8.dp,
                    color = if (selected) palette.accent else palette.border,
                    shape = previewShape
                )
        ) {
            when (mode) {
                ThemeMode.SYSTEM -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFFF3F4F6))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFF18181B))
                        )
                    }
                }
                ThemeMode.LIGHT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF3F4F6))
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x26000000))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White)
                        )
                    }
                }
                ThemeMode.DARK -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF18181B))
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x38FFFFFF))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF2B2B30))
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.accent else palette.textSecondary
        )
    }
}

@Composable
private fun LogoStyleCard(
    style: AppLogoStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CraftTheme.palette
    val ringShape = RoundedCornerShape(15.dp)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(ringShape)
                .border(
                    width = if (selected) 2.dp else 0.8.dp,
                    color = if (selected) palette.accent else Color.Transparent,
                    shape = ringShape
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            CraftLogoBadge(
                style = style,
                badgeSize = 46.dp,
                cornerRadius = 12.dp
            )
        }
        Text(
            text = style.label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.accent else palette.textSecondary
        )
    }
}
