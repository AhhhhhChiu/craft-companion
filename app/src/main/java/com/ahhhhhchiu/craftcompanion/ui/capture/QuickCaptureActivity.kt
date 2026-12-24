package com.ahhhhhchiu.craftcompanion.ui.capture

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.CraftCompanionApp
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureFormatter
import com.ahhhhhchiu.craftcompanion.data.repo.SharedPayload
import com.ahhhhhchiu.craftcompanion.ui.main.MainActivity
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftCompanionTheme
import com.ahhhhhchiu.craftcompanion.ui.theme.LinearPalette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class QuickCaptureActivity : ComponentActivity() {

    private var sharedPayloadState = mutableStateOf<SharedPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        val repo = (application as CraftCompanionApp).container.captureRepository

        setContent {
            CraftCompanionTheme {
                val config by repo.configFlow.collectAsStateWithLifecycle(initialValue = null)
                val sharedPayload by sharedPayloadState
                val scope = rememberCoroutineScope()

                QuickCaptureOverlay(
                    isConfigured = config?.isConfigured ?: true,
                    sharedPayload = sharedPayload,
                    onDismiss = { finish() },
                    onOpenSettings = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                        )
                        finish()
                    },
                    onSubmitNote = { text ->
                        scope.launch {
                            val ok = repo.enqueueNote(text)
                            if (ok) {
                                Toast.makeText(
                                    this@QuickCaptureActivity,
                                    "已入本地队列",
                                    Toast.LENGTH_SHORT
                                ).show()
                                finish()
                            }
                        }
                    },
                    onSubmitShare = { payload, note ->
                        scope.launch {
                            val ok = repo.enqueueShare(
                                title = payload.title,
                                url = payload.url,
                                note = note
                            )
                            if (ok) {
                                Toast.makeText(
                                    this@QuickCaptureActivity,
                                    "分享已入队列",
                                    Toast.LENGTH_SHORT
                                ).show()
                                finish()
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            sharedPayloadState.value = CaptureFormatter.parseSharedText(subject, text)
        } else {
            sharedPayloadState.value = null
        }
    }
}

@Composable
private fun QuickCaptureOverlay(
    isConfigured: Boolean,
    sharedPayload: SharedPayload?,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitNote: (String) -> Unit,
    onSubmitShare: (SharedPayload, String) -> Unit
) {
    var inputText by remember(sharedPayload) {
        mutableStateOf(
            if (sharedPayload != null && sharedPayload.url == null) {
                sharedPayload.rawText
            } else {
                ""
            }
        )
    }
    var submitting by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayLabel = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }

    LaunchedEffect(sharedPayload) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val isShareWithUrl = sharedPayload?.url != null
    val canSubmit = !submitting && (isShareWithUrl || inputText.isNotBlank())

    fun submit() {
        if (!canSubmit) return
        submitting = true
        if (isShareWithUrl) {
            onSubmitShare(sharedPayload!!, inputText)
        } else {
            onSubmitNote(inputText)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(18.dp),
            color = LinearPalette.Surface,
            border = BorderStroke(1.dp, LinearPalette.Border),
            tonalElevation = 0.dp,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = LinearPalette.Accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isShareWithUrl) "分享至 Inbox" else "极速写入 Inbox",
                            style = MaterialTheme.typography.labelMedium,
                            color = LinearPalette.TextSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = todayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = LinearPalette.TextMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = LinearPalette.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (!isConfigured) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x22F5A623))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "尚未配置 API，内容将先暂存本地队列",
                            style = MaterialTheme.typography.bodySmall,
                            color = LinearPalette.Warning
                        )
                        Text(
                            text = "去配置 →",
                            style = MaterialTheme.typography.labelMedium,
                            color = LinearPalette.Warning
                        )
                    }
                }

                if (isShareWithUrl) {
                    val share = sharedPayload!!
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LinearPalette.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        if (share.title.isNotBlank()) {
                            Text(
                                text = share.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LinearPalette.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = LinearPalette.Accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = share.url.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = LinearPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isShareWithUrl) {
                                "补充一行批注（可选，直接发送也行）..."
                            } else {
                                "记下灵感、链接或一句话..."
                            },
                            style = TextStyle(
                                fontSize = 16.sp,
                                lineHeight = 23.sp,
                                color = LinearPalette.TextMuted
                            )
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                            color = LinearPalette.TextPrimary
                        ),
                        cursorBrush = SolidColor(LinearPalette.Accent),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() })
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "本地优先 · 离线自动重放",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearPalette.TextMuted
                    )

                    Surface(
                        onClick = { submit() },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(10.dp),
                        color = if (canSubmit) LinearPalette.Accent else LinearPalette.SurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "发送",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canSubmit) Color(0xFF0B0C10) else LinearPalette.TextMuted
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "发送",
                                tint = if (canSubmit) Color(0xFF0B0C10) else LinearPalette.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
