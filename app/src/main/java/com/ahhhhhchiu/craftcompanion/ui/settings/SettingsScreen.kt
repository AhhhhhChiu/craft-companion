package com.ahhhhhchiu.craftcompanion.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.ui.theme.LinearPalette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repository: CaptureRepository,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedConfig by repository.configFlow.collectAsStateWithLifecycle(initialValue = CraftConfig())

    var baseUrl by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var inboxDocId by remember { mutableStateOf("") }
    var initialized by remember { mutableStateOf(false) }

    var showToken by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showImportBox by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    LaunchedEffect(savedConfig) {
        if (!initialized && (savedConfig.baseUrl.isNotBlank() || savedConfig.token.isNotBlank() || savedConfig.inboxDocId.isNotBlank())) {
            baseUrl = savedConfig.baseUrl
            token = savedConfig.token
            inboxDocId = savedConfig.inboxDocId
            initialized = true
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = LinearPalette.Accent,
        unfocusedBorderColor = LinearPalette.Border,
        focusedTextColor = LinearPalette.TextPrimary,
        unfocusedTextColor = LinearPalette.TextPrimary,
        focusedLabelColor = LinearPalette.Accent,
        unfocusedLabelColor = LinearPalette.TextSecondary,
        cursorColor = LinearPalette.Accent,
        focusedContainerColor = LinearPalette.Surface,
        unfocusedContainerColor = LinearPalette.Surface
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "连接配置",
            style = MaterialTheme.typography.titleLarge,
            color = LinearPalette.TextPrimary
        )
        Text(
            text = "纯端侧直连 Craft Connections API，凭据仅保存于本机私有存储且禁止系统云备份。",
            style = MaterialTheme.typography.bodySmall,
            color = LinearPalette.TextSecondary
        )

        OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("Craft API Base URL") },
            placeholder = { Text("https://connect.craft.do/links/<id>/api/v1") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("Bearer Token（可选）") },
            placeholder = { Text("pdk_...") },
            singleLine = true,
            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showToken = !showToken }) {
                    Icon(
                        imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "切换 Token 可见性",
                        tint = LinearPalette.TextSecondary
                    )
                }
            },
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = inboxDocId,
            onValueChange = { inboxDocId = it },
            label = { Text("默认 Inbox 文档 ID") },
            placeholder = { Text("Craft 根块 ID（rootBlockId）") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    val cfg = CraftConfig(baseUrl, token, inboxDocId).normalized()
                    baseUrl = cfg.baseUrl
                    token = cfg.token
                    inboxDocId = cfg.inboxDocId
                    initialized = true
                    scope.launch {
                        repository.saveConfig(cfg)
                        repository.triggerImmediateSync()
                        Toast.makeText(context, "配置已保存", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LinearPalette.Accent,
                    contentColor = Color(0xFF0B0C10)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("保存配置")
            }

            OutlinedButton(
                onClick = {
                    val cfg = CraftConfig(baseUrl, token, inboxDocId).normalized()
                    testing = true
                    testMessage = null
                    scope.launch {
                        val result = repository.testConnection(cfg)
                        testing = false
                        testMessage = result.fold(
                            onSuccess = {
                                true to "HTTP ${it.httpCode} · ${it.spaceName} · ${it.inboxTitle}"
                            },
                            onFailure = {
                                false to (it.message ?: "连接失败")
                            }
                        )
                    }
                },
                enabled = !testing,
                border = BorderStroke(1.dp, LinearPalette.Border),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (testing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LinearPalette.Accent
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("测试连通性", color = LinearPalette.TextPrimary)
            }
        }

        testMessage?.let { (ok, msg) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (ok) Color(0x1A3ECF8E) else Color(0x1AEF5350),
                border = BorderStroke(
                    1.dp,
                    if (ok) Color(0x553ECF8E) else Color(0x55EF5350)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) LinearPalette.Success else LinearPalette.Error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) LinearPalette.Success else LinearPalette.Error
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // 配置导入/导出
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LinearPalette.Surface,
            border = BorderStroke(1.dp, LinearPalette.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "配置迁移（JSON）",
                    style = MaterialTheme.typography.titleMedium,
                    color = LinearPalette.TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val jsonStr = SettingsStore.exportJson(
                                CraftConfig(baseUrl, token, inboxDocId)
                            )
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("CraftCompanionConfig", jsonStr))
                            Toast.makeText(context, "配置 JSON 已复制到剪贴板", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, LinearPalette.Border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = LinearPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("导出 JSON", color = LinearPalette.TextPrimary)
                    }

                    OutlinedButton(
                        onClick = { showImportBox = !showImportBox },
                        border = BorderStroke(1.dp, LinearPalette.Border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = LinearPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("导入 JSON", color = LinearPalette.TextPrimary)
                    }
                }

                if (showImportBox) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text("粘贴配置 JSON") },
                        minLines = 3,
                        maxLines = 6,
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            SettingsStore.importJson(importText).fold(
                                onSuccess = { cfg ->
                                    baseUrl = cfg.baseUrl
                                    token = cfg.token
                                    inboxDocId = cfg.inboxDocId
                                    initialized = true
                                    showImportBox = false
                                    importText = ""
                                    scope.launch {
                                        repository.saveConfig(cfg)
                                        repository.triggerImmediateSync()
                                        Toast.makeText(context, "JSON 导入并保存成功", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        "解析失败：${err.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LinearPalette.SurfaceElevated,
                            contentColor = LinearPalette.TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("确认导入并保存")
                    }
                }
            }
        }

        // 小米 / HyperOS 后台建议
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LinearPalette.Surface,
            border = BorderStroke(1.dp, LinearPalette.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "后台无限制（小米 HyperOS 建议）",
                        style = MaterialTheme.typography.titleMedium,
                        color = LinearPalette.TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "若希望断网恢复后无需打开 App 即自动补发离线队列，可将本应用设为电池无限制。",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearPalette.TextSecondary
                    )
                }
                Spacer(Modifier.width(10.dp))
                IconButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .background(LinearPalette.SurfaceElevated, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = "应用详情设置",
                        tint = LinearPalette.Accent
                    )
                }
            }
        }
    }
}
