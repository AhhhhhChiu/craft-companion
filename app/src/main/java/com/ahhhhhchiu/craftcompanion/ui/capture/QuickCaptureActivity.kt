package com.ahhhhhchiu.craftcompanion.ui.capture

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahhhhhchiu.craftcompanion.CraftCompanionApp
import com.ahhhhhchiu.craftcompanion.data.local.UiPreferences
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureFormatter
import com.ahhhhhchiu.craftcompanion.data.repo.SharedPayload
import com.ahhhhhchiu.craftcompanion.ui.main.MainActivity
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftCompanionTheme
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

class QuickCaptureActivity : ComponentActivity() {

    private var sharedPayloadState = mutableStateOf<SharedPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        disableWindowTransition()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        val repo = (application as CraftCompanionApp).container.captureRepository

        setContent {
            val uiPrefs by repo.uiPrefsFlow.collectAsStateWithLifecycle(initialValue = UiPreferences())

            CraftCompanionTheme(themeMode = uiPrefs.themeMode) {
                val config by repo.configFlow.collectAsStateWithLifecycle(initialValue = null)
                val sharedPayload by sharedPayloadState
                val scope = rememberCoroutineScope()

                QuickCaptureOverlay(
                    isConfigured = config?.isConfigured ?: true,
                    sharedPayload = sharedPayload,
                    onRemoveShareLink = {
                        sharedPayloadState.value = null
                    },
                    onDismiss = { finishWithoutTransition() },
                    onOpenSettings = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                        )
                        finishWithoutTransition()
                    },
                    onSubmitNote = { text, onDone, onFailed ->
                        scope.launch {
                            val ok = repo.enqueueNote(text)
                            if (ok) {
                                Toast.makeText(
                                    this@QuickCaptureActivity,
                                    "已记录",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDone()
                            } else {
                                onFailed()
                            }
                        }
                    },
                    onSubmitShare = { payload, note, onDone, onFailed ->
                        scope.launch {
                            val ok = repo.enqueueShare(
                                title = payload.title,
                                url = payload.url,
                                note = note
                            )
                            if (ok) {
                                Toast.makeText(
                                    this@QuickCaptureActivity,
                                    "已保存分享",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDone()
                            } else {
                                onFailed()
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

    override fun finish() {
        super.finish()
        disableWindowTransition()
    }

    private fun finishWithoutTransition() {
        finish()
    }

    private fun disableWindowTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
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
    onRemoveShareLink: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitNote: (String, onDone: () -> Unit, onFailed: () -> Unit) -> Unit,
    onSubmitShare: (SharedPayload, String, onDone: () -> Unit, onFailed: () -> Unit) -> Unit
) {
    val palette = CraftTheme.palette
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }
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
    val submitGate = remember { AtomicBoolean(false) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayBadge = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日"))
    }

    LaunchedEffect(Unit) {
        visible = true
    }

    fun dismissSmoothly() {
        if (!visible) return
        keyboardController?.hide()
        visible = false
        scope.launch {
            delay(140)
            onDismiss()
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) 0.36f else 0f,
        animationSpec = tween(durationMillis = 170),
        label = "capture_scrim_alpha"
    )

    val isShareWithUrl = sharedPayload?.url != null
    val canSubmit = !submitting && (isShareWithUrl || inputText.isNotBlank())

    fun submit() {
        if (submitting || (!isShareWithUrl && inputText.isBlank())) return
        if (!submitGate.compareAndSet(false, true)) return
        submitting = true
        val finishAnim = { dismissSmoothly() }
        val resetSubmit = {
            submitting = false
            submitGate.set(false)
        }
        if (isShareWithUrl) {
            onSubmitShare(sharedPayload!!, inputText, finishAnim, resetSubmit)
        } else {
            onSubmitNote(inputText, finishAnim, resetSubmit)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { dismissSmoothly() }
            )
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
            ) + fadeIn(animationSpec = tween(durationMillis = 150)),
            exit = slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 140)
            ) + fadeOut(animationSpec = tween(durationMillis = 130))
        ) {
            // 100% 纯净不透明纸面速记卡
            LaunchedEffect(sharedPayload) {
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
            }

            val cardShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (palette.isDark) 24.dp else 18.dp,
                        shape = cardShape,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.28f)
                    )
                    .clip(cardShape)
                    .background(palette.paper)
                    .border(0.6.dp, palette.border, cardShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "🗂", fontSize = 14.sp)
                        Text(
                            text = if (isShareWithUrl) "分享至 Inbox" else "写入 Inbox",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = todayBadge,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.callout)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(palette.callout)
                            .clickable(onClick = { dismissSmoothly() }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (!isConfigured) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.warningSoft)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "尚未配置 API，内容将暂存本机",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warning
                        )
                        Text(
                            text = "去配置 →",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning
                        )
                    }
                }

                // 样式 A：Craft Rich Link 卡片
                if (isShareWithUrl) {
                    val share = sharedPayload!!
                    val displayDomain = remember(share.url) {
                        CaptureFormatter.extractDisplayDomain(share.url)
                    }
                    val linkShape = RoundedCornerShape(16.dp)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(linkShape)
                            .background(palette.callout)
                            .border(0.6.dp, palette.divider, linkShape)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val iconBoxShape = RoundedCornerShape(11.dp)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(iconBoxShape)
                                .background(palette.paper)
                                .border(0.5.dp, palette.divider, iconBoxShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NorthEast,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = share.title.ifBlank { displayDomain },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$displayDomain · 网页链接",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onRemoveShareLink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "移除链接",
                                tint = palette.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isShareWithUrl) {
                                "补充一行批注（可选）..."
                            } else {
                                "记下想法，回车即存..."
                            },
                            style = TextStyle(
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = palette.textMuted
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
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = palette.textPrimary
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() })
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (canSubmit) palette.coreBg else palette.callout)
                            .clickable(enabled = canSubmit) { submit() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "发送",
                            tint = if (canSubmit) palette.coreFg else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
