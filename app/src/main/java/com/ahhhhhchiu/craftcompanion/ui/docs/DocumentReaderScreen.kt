package com.ahhhhhchiu.craftcompanion.ui.docs

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.repo.BlockTreeUtils
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.data.repo.DiscoveredSubPage
import com.ahhhhhchiu.craftcompanion.data.repo.DocumentRepository
import com.ahhhhhchiu.craftcompanion.ui.components.McRefreshIndicator
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DocNavEntry(
    val docId: String,
    val title: String
)

private sealed interface EditorSheetMode {
    data class EditDocTitle(val currentTitle: String) : EditorSheetMode
    data class EditBlock(val block: CraftBlock) : EditorSheetMode
    data class InsertAfter(val siblingBlock: CraftBlock) : EditorSheetMode
    data object AppendEnd : EditorSheetMode
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentReaderScreen(
    docStack: List<DocNavEntry>,
    documentRepository: DocumentRepository,
    captureRepository: CaptureRepository,
    onPopBack: () -> Unit,
    onPushSubPage: (docId: String, title: String) -> Unit,
    onUpdateCurrentTitle: (newTitle: String) -> Unit = {}
) {
    val current = docStack.lastOrNull() ?: return
    val isSubPage = docStack.size > 1
    val palette = CraftTheme.palette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    val listState = rememberLazyListState()

    BackHandler(onBack = onPopBack)

    val docsList by documentRepository.docsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isPinned = remember(docsList, current.docId) {
        docsList.firstOrNull { it.docId == current.docId }?.isPinned == true
    }

    val cachedBlock by remember(current.docId) {
        documentRepository.observeDocument(current.docId)
    }.collectAsStateWithLifecycle(initialValue = null)

    var isRefreshing by remember { mutableStateOf(false) }
    var syncNotice by remember { mutableStateOf<String?>(null) }
    var editorMode by remember { mutableStateOf<EditorSheetMode?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var tableSubPages by remember(current.docId) { mutableStateOf<Map<String, DiscoveredSubPage>>(emptyMap()) }
    val expandedToggles = remember(current.docId) { mutableStateMapOf<String, Boolean>() }

    val showHeaderDivider by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }

    fun showToast(msg: String) {
        toastMessage = msg
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1800)
            toastMessage = null
        }
    }

    fun openExternalUrl(rawUrl: String) {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
        }
    }

    // SWR：打开立即渲染缓存，后台静默拉取最新完整块树
    LaunchedEffect(current.docId) {
        val res = documentRepository.refreshDocument(current.docId)
        syncNotice = res.exceptionOrNull()?.message
    }

    // 文档含表格时，静默通过 GET /blocks/search 发现表格单元格内的嵌套子页面 ID
    val hasTable = remember(cachedBlock) { cachedBlock?.let(BlockTreeUtils::hasTableBlock) == true }
    LaunchedEffect(current.docId, hasTable) {
        if (hasTable) {
            tableSubPages = documentRepository.discoverTableSubPages(current.docId)
        }
    }

    val rawTitle = cachedBlock?.title?.takeIf { it.isNotBlank() }
        ?: cachedBlock?.markdown?.takeIf { it.isNotBlank() }
        ?: current.title
    val editableTitle = remember(rawTitle, cachedBlock?.listStyle) {
        BlockTreeUtils.stripPageTitlePrefix(rawTitle, cachedBlock?.listStyle).ifBlank { rawTitle }
    }
    val (titleEmoji, cleanTitle) = remember(editableTitle) { BlockTreeUtils.extractLeadingEmoji(editableTitle) }
    val maxGapPx = with(density) { 62.dp.toPx() }
    val selectedBlockId = (editorMode as? EditorSheetMode.EditBlock)?.block?.id
    val isEditingDocTitle = editorMode is EditorSheetMode.EditDocTitle
    val parentDocId = if (docStack.size > 1) docStack[docStack.lastIndex - 1].docId else null

    // 全屏无卡片纯净纸面（最大化阅读宽度与视觉呼吸感）
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 极简顶栏无缝融入全屏纸面，滚动后出现极细分割线
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.paper)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onPopBack)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "返回",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (isSubPage) "返回上级" else "文档",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textSecondary
                        )
                    }

                    if (!isSubPage) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        documentRepository.togglePin(current.docId)
                                        showToast(if (!isPinned) "已置顶到文档库" else "已取消置顶")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (isPinned) "取消置顶" else "置顶",
                                tint = if (isPinned) Color(0xFFF59E0B) else palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (showHeaderDivider) {
                    HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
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
                                val job = async { documentRepository.refreshDocument(current.docId) }
                                delay(780)
                                job.await()
                            }
                            syncNotice = res.exceptionOrNull()?.message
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = if (isRefreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1.25f)
                            translationY = maxGapPx * p
                        },
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 10.dp,
                        bottom = 84.dp
                    )
                ) {
                    // 文档大标题与元信息（出版级层级）
                    item(key = "doc_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (isEditingDocTitle) {
                                            Modifier
                                                .background(palette.accentSoft)
                                                .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        editorMode = EditorSheetMode.EditDocTitle(editableTitle)
                                    }
                                    .padding(horizontal = if (isEditingDocTitle) 8.dp else 0.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                titleEmoji?.let { emoji ->
                                    Text(text = emoji, fontSize = 23.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                                Text(
                                    text = cleanTitle.ifBlank { editableTitle },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 24.sp,
                                        lineHeight = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = palette.textPrimary
                                )
                            }
                            if (syncNotice != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.warning)
                                    )
                                    Text(
                                        text = "离线缓存视图（$syncNotice）",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }

                    val children = cachedBlock?.content.orEmpty()
                    if (cachedBlock == null) {
                        item(key = "loading_skeleton") {
                            ReaderSkeletonContent()
                        }
                    } else if (children.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                text = "这篇文档还是空的。",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                color = palette.textMuted,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    } else {
                        // 预先计算顶层有序列表连续序号
                        val numberedIndices = HashMap<String, Int>()
                        var counter = 0
                        children.forEach { child ->
                            if (child.listStyle == "numbered") {
                                counter++
                                numberedIndices[child.id] = counter
                            } else {
                                counter = 0
                            }
                        }

                        children.forEach { block ->
                            item(key = "blk_${block.id}") {
                                CraftBlockNode(
                                    block = block,
                                    depth = 0,
                                    orderedIndex = numberedIndices[block.id],
                                    selectedBlockId = selectedBlockId,
                                    tableSubPages = tableSubPages,
                                    expandedToggles = expandedToggles,
                                    onEditBlock = { target ->
                                        editorMode = EditorSheetMode.EditBlock(target)
                                    },
                                    onToggleTask = { target ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            val res = documentRepository.toggleTaskBlock(current.docId, target)
                                            if (res.isFailure) {
                                                showToast("同步失败：${res.exceptionOrNull()?.message}")
                                            }
                                        }
                                    },
                                    onCopyCode = { code ->
                                        clipboard.setText(AnnotatedString(code))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showToast("已复制代码内容")
                                    },
                                    onOpenUrl = ::openExternalUrl,
                                    onOpenSubPage = { subId, subTitle ->
                                        onPushSubPage(subId, subTitle)
                                    }
                                )
                            }
                        }
                    }

                }
            }
        }

        // 右下角悬浮单层圆形 + 按钮（随时随地唤起末尾续写，不再沉在长文档底部）
        val addInteraction = remember { MutableInteractionSource() }
        val isAddPressed by addInteraction.collectIsPressedAsState()
        val addScale by animateFloatAsState(
            targetValue = if (isAddPressed) 0.92f else 1f,
            animationSpec = spring(stiffness = 600f),
            label = "reader_fab_scale"
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 16.dp)
                .size(46.dp)
                .scale(addScale)
                .shadow(
                    elevation = if (palette.isDark) 6.dp else 8.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.22f)
                )
                .clip(CircleShape)
                .background(palette.coreBg)
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        editorMode = EditorSheetMode.AppendEnd
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "续写段落",
                tint = palette.coreFg,
                modifier = Modifier.size(19.dp)
            )
        }

        // 轻提示 Toast
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
        ) {
            Box(
                modifier = Modifier
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(palette.coreBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                    color = palette.coreFg
                )
            }
        }
    }

    // 100% 不透明纯净纸面单块轻编辑弹卡
    editorMode?.let { mode ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editorMode = null },
            sheetState = sheetState,
            containerColor = palette.paper,
            contentColor = palette.textPrimary
        ) {
            BlockEditorSheetContent(
                mode = mode,
                onDismiss = { editorMode = null },
                onSwitchToInsertAfter = { siblingBlock ->
                    editorMode = EditorSheetMode.InsertAfter(siblingBlock)
                },
                onBackToEdit = { siblingBlock ->
                    editorMode = EditorSheetMode.EditBlock(siblingBlock)
                },
                onSave = { text ->
                    scope.launch {
                        when (mode) {
                            is EditorSheetMode.EditDocTitle -> {
                                val sanitized = BlockTreeUtils.sanitizeSingleLineTitle(text)
                                val previousTitle = current.title
                                editorMode = null
                                if (sanitized.isNotEmpty()) {
                                    onUpdateCurrentTitle(sanitized)
                                }
                                val res = documentRepository.updateDocumentTitle(
                                    docId = current.docId,
                                    newTitle = text,
                                    parentDocId = parentDocId
                                )
                                if (res.isSuccess) {
                                    showToast("已保存")
                                } else {
                                    onUpdateCurrentTitle(previousTitle)
                                    showToast("保存失败：${res.exceptionOrNull()?.message}")
                                }
                            }
                            is EditorSheetMode.EditBlock -> {
                                editorMode = null
                                val res = documentRepository.updateBlockText(current.docId, mode.block, text)
                                showToast(
                                    if (res.isSuccess) "已保存" else "保存失败：${res.exceptionOrNull()?.message}"
                                )
                            }
                            is EditorSheetMode.InsertAfter -> {
                                editorMode = null
                                val res = documentRepository.insertBlockAfter(current.docId, mode.siblingBlock.id, text)
                                showToast(
                                    if (res.isSuccess) "已在下方插入" else "插入失败：${res.exceptionOrNull()?.message}"
                                )
                            }
                            EditorSheetMode.AppendEnd -> {
                                editorMode = null
                                val ok = captureRepository.enqueueFormattedMarkdown(text, targetPageId = current.docId)
                                if (ok) showToast("已记录，正在后台同步")
                            }
                        }
                    }
                },
                onDelete = { blockId ->
                    scope.launch {
                        editorMode = null
                        val res = documentRepository.deleteBlock(current.docId, blockId)
                        showToast(
                            if (res.isSuccess) "已删除" else "删除失败：${res.exceptionOrNull()?.message}"
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun CraftBlockNode(
    block: CraftBlock,
    depth: Int,
    orderedIndex: Int?,
    selectedBlockId: String?,
    tableSubPages: Map<String, DiscoveredSubPage>,
    expandedToggles: MutableMap<String, Boolean>,
    onEditBlock: (CraftBlock) -> Unit,
    onToggleTask: (CraftBlock) -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSubPage: (docId: String, title: String) -> Unit
) {
    val palette = CraftTheme.palette
    val indentDp = ((depth + block.indentationLevel).coerceAtMost(4) * 16).dp
    val isSelected = selectedBlockId != null && selectedBlockId == block.id

    // 根据块类型设计清晰的出版级垂直节奏
    val topGap = when {
        block.textStyle == "h1" -> 22.dp
        block.textStyle == "h2" -> 18.dp
        block.textStyle == "h3" -> 14.dp
        block.textStyle == "h4" -> 10.dp
        block.decorations.contains("callout") || block.type == "code" || block.type == "table" -> 8.dp
        block.type == "page" || block.type == "richUrl" || block.type == "image" -> 8.dp
        block.listStyle != null && block.listStyle != "none" -> 4.dp
        else -> 6.dp
    }
    val bottomGap = when (block.textStyle) {
        "h1" -> 4.dp
        "h2" -> 3.dp
        "h3" -> 2.dp
        else -> 4.dp
    }

    val editableModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .then(
            if (isSelected) {
                Modifier
                    .background(palette.accentSoft)
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            } else {
                Modifier
            }
        )
        .clickable { onEditBlock(block) }
        .padding(horizontal = if (isSelected) 6.dp else 0.dp, vertical = 2.dp)

    val isSubPageBlock = block.type == "page" ||
        block.textStyle == "page" ||
        block.textStyle == "card" ||
        (block.type == "text" && block.listStyle != "toggle" && block.content.isNotEmpty())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp, top = topGap, bottom = bottomGap)
    ) {
        when {
            isSubPageBlock -> {
                val rawSubTitle = block.title?.takeIf { it.isNotBlank() }
                    ?: block.markdown.ifBlank { "子页面" }
                val (emoji, cleanSubTitle) = remember(rawSubTitle) { BlockTreeUtils.extractLeadingEmoji(rawSubTitle) }
                val subPreview = remember(block.content) {
                    block.content.firstOrNull { it.markdown.isNotBlank() }?.let {
                        MarkdownRender.stripBlockPrefix(
                            it.markdown,
                            isCallout = it.decorations.contains("callout"),
                            isQuote = it.decorations.contains("quote")
                        ).replace("**", "").trim()
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.callout.copy(alpha = 0.72f))
                        .border(0.6.dp, palette.border, RoundedCornerShape(14.dp))
                        .clickable { onOpenSubPage(block.id, rawSubTitle) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (emoji != null) {
                            Text(text = emoji, fontSize = 18.sp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.paper)
                                    .border(0.5.dp, palette.border, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cleanSubTitle.ifBlank { rawSubTitle },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subPreview.isNullOrBlank()) {
                                Text(
                                    text = subPreview,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            block.type == "line" -> {
                HorizontalDivider(
                    color = palette.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            block.type == "code" -> {
                val codeText = block.rawCode ?: block.markdown
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val lang = block.language?.takeIf { it.isNotBlank() } ?: "CODE"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.canvas.copy(alpha = 0.82f))
                        .border(0.6.dp, palette.border, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lang.uppercase(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textMuted
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.paper)
                                .clickable { onCopyCode(codeText) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "复制",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "复制",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = palette.textSecondary
                            )
                        }
                    }
                    HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
                    Text(
                        text = codeText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(13.dp)
                    )
                }
            }

            block.type == "richUrl" -> {
                val url = block.url.orEmpty()
                val title = block.title?.takeIf { it.isNotBlank() } ?: url.ifBlank { "网页链接" }
                val desc = block.description.orEmpty()
                val host = remember(url) { runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("") }

                // 样式 A：全周细描边 Rich Link 卡片（无 border-left）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.canvas.copy(alpha = 0.65f))
                        .border(0.7.dp, palette.border, RoundedCornerShape(14.dp))
                        .clickable(enabled = url.isNotBlank()) { onOpenUrl(url) }
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.paper)
                            .border(0.5.dp, palette.border, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (desc.isNotBlank()) {
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = palette.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            block.type == "image" -> {
                val imgUrl = block.url.orEmpty()
                if (imgUrl.isNotBlank()) {
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = block.altText ?: "图片",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.callout)
                            .clickable { onOpenUrl(imgUrl) }
                    )
                }
            }

            block.type == "table" -> {
                val rows = remember(block.markdown) { MarkdownRender.parseMarkdownTable(block.markdown) }
                if (rows.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(0.6.dp, palette.border, RoundedCornerShape(12.dp))
                            .horizontalScroll(rememberScrollState())
                    ) {
                        rows.forEachIndexed { rowIdx, cells ->
                            val isHeaderRow = rowIdx == 0
                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Min)
                                    .background(if (isHeaderRow) palette.callout else palette.paper)
                            ) {
                                cells.forEachIndexed { colIdx, cell ->
                                    val cellWidth = if (colIdx == 0) 156.dp else 168.dp
                                    val subPage = if (!isHeaderRow && tableSubPages.isNotEmpty()) {
                                        tableSubPages[BlockTreeUtils.normalizeCellTitleKey(cell)]
                                    } else {
                                        null
                                    }

                                    if (subPage != null) {
                                        Row(
                                            modifier = Modifier
                                                .width(cellWidth)
                                                .fillMaxHeight()
                                                .clickable { onOpenSubPage(subPage.id, subPage.title) }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.callout)
                                                    .border(0.5.dp, palette.border, RoundedCornerShape(6.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Description,
                                                    contentDescription = "子页面",
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                val parsedTitle = remember(cell, palette.accent, palette.callout, palette.textPrimary) {
                                                    MarkdownRender.parseInline(
                                                        raw = cell,
                                                        accentColor = palette.accent,
                                                        codeBgColor = palette.callout,
                                                        codeTextColor = palette.textPrimary,
                                                        onOpenUrl = onOpenUrl
                                                    )
                                                }
                                                Text(
                                                    text = parsedTitle,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 17.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = palette.textPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!subPage.preview.isNullOrBlank()) {
                                                    Text(
                                                        text = subPage.preview,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = 11.sp,
                                                            lineHeight = 14.5.sp
                                                        ),
                                                        color = palette.textMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        val parsedCell = remember(cell, palette.accent, palette.callout, palette.textPrimary) {
                                            MarkdownRender.parseInline(
                                                raw = cell,
                                                accentColor = palette.accent,
                                                codeBgColor = palette.callout,
                                                codeTextColor = palette.textPrimary,
                                                onOpenUrl = onOpenUrl
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(cellWidth)
                                                .fillMaxHeight()
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = parsedCell,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 18.sp,
                                                    fontWeight = if (isHeaderRow) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = palette.textPrimary
                                            )
                                        }
                                    }

                                    if (colIdx < cells.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(0.6.dp)
                                                .fillMaxHeight()
                                                .background(palette.divider)
                                        )
                                    }
                                }
                            }
                            if (rowIdx < rows.lastIndex) {
                                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                            }
                        }
                    }
                }
            }

            else -> {
                val isCallout = block.decorations.contains("callout")
                val isQuote = block.decorations.contains("quote")
                val isTask = block.listStyle == "task"
                val isBullet = block.listStyle == "bullet"
                val isNumbered = block.listStyle == "numbered"
                val isToggle = block.listStyle == "toggle"
                val cleanText = remember(block.markdown, isCallout, isQuote) {
                    MarkdownRender.stripBlockPrefix(block.markdown, isCallout = isCallout, isQuote = isQuote)
                }
                val annotated = remember(cleanText, palette.accent, palette.callout, palette.textPrimary) {
                    MarkdownRender.parseInline(
                        raw = cleanText,
                        accentColor = palette.accent,
                        codeBgColor = palette.callout,
                        codeTextColor = palette.textPrimary,
                        onOpenUrl = onOpenUrl
                    )
                }
                val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 25.5.sp
                )

                when {
                    isCallout -> {
                        Box(
                            modifier = editableModifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.callout)
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 21.5.sp
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }

                    isQuote -> {
                        Row(
                            modifier = editableModifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 3.dp)
                                    .background(palette.textMuted.copy(alpha = 0.42f), CircleShape)
                            )
                            Text(
                                text = annotated,
                                style = bodyStyle.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 15.sp,
                                    lineHeight = 24.5.sp
                                ),
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    isTask -> {
                        val isDone = block.taskInfo?.state == "done"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isDone) palette.accent else Color.Transparent)
                                    .border(
                                        width = 1.3.dp,
                                        color = if (isDone) palette.accent else palette.textMuted.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(5.dp)
                                    )
                                    .clickable { onToggleTask(block) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已完成",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Box(modifier = editableModifier.weight(1f)) {
                                Text(
                                    text = annotated,
                                    style = bodyStyle.copy(
                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = palette.textPrimary.copy(alpha = if (isDone) 0.46f else 1f)
                                )
                            }
                        }
                    }

                    isToggle -> {
                        val expanded = expandedToggles[block.id] ?: false
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "展开/折叠",
                                    tint = palette.textMuted,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(18.dp)
                                        .clickable { expandedToggles[block.id] = !expanded }
                                )
                                Box(modifier = editableModifier.weight(1f)) {
                                    Text(
                                        text = annotated,
                                        style = bodyStyle.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary
                                    )
                                }
                            }
                            if (expanded && block.content.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                var subNum = 0
                                Column {
                                    block.content.forEach { child ->
                                        val childOrder = if (child.listStyle == "numbered") ++subNum else { subNum = 0; null }
                                        CraftBlockNode(
                                            block = child,
                                            depth = depth + 1,
                                            orderedIndex = childOrder,
                                            selectedBlockId = selectedBlockId,
                                            tableSubPages = tableSubPages,
                                            expandedToggles = expandedToggles,
                                            onEditBlock = onEditBlock,
                                            onToggleTask = onToggleTask,
                                            onCopyCode = onCopyCode,
                                            onOpenUrl = onOpenUrl,
                                            onOpenSubPage = onOpenSubPage
                                        )
                                    }
                                }
                            }
                        }
                    }

                    isNumbered -> {
                        Row(
                            modifier = editableModifier,
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${orderedIndex ?: 1}.",
                                style = bodyStyle.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary,
                                modifier = Modifier.width(22.dp)
                            )
                            Text(
                                text = annotated,
                                style = bodyStyle,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    isBullet -> {
                        Row(
                            modifier = editableModifier,
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 10.5.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(palette.textMuted)
                            )
                            Text(
                                text = annotated,
                                style = bodyStyle,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    else -> {
                        val headingStyle = when (block.textStyle) {
                            "h1" -> MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            )
                            "h2" -> MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.15).sp
                            )
                            "h3" -> MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            "h4" -> MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            "caption" -> MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            )
                            else -> bodyStyle
                        }
                        if (annotated.isNotBlank()) {
                            Box(modifier = editableModifier) {
                                Text(
                                    text = annotated,
                                    style = headingStyle,
                                    color = if (block.textStyle == "caption") palette.textSecondary else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSkeletonContent() {
    val palette = CraftTheme.palette
    val pulse = rememberInfiniteTransition(label = "reader_skel_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reader_skel_alpha"
    )
    val barColor = palette.callout.copy(alpha = alpha)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(barColor.copy(alpha = alpha * 0.78f))
        )
        Spacer(Modifier.height(6.dp))
        Spacer(
            Modifier
                .fillMaxWidth(0.46f)
                .height(16.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(barColor)
        )
        listOf(0.96f, 0.88f, 0.92f, 0.64f).forEach { w ->
            Spacer(
                Modifier
                    .fillMaxWidth(w)
                    .height(11.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Spacer(Modifier.height(8.dp))
        Spacer(
            Modifier
                .fillMaxWidth(0.38f)
                .height(16.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(barColor)
        )
        listOf(0.90f, 0.82f, 0.56f).forEach { w ->
            Spacer(
                Modifier
                    .fillMaxWidth(w)
                    .height(11.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun BlockEditorSheetContent(
    mode: EditorSheetMode,
    onDismiss: () -> Unit,
    onSwitchToInsertAfter: (siblingBlock: CraftBlock) -> Unit,
    onBackToEdit: (siblingBlock: CraftBlock) -> Unit,
    onSave: (String) -> Unit,
    onDelete: (blockId: String) -> Unit
) {
    val palette = CraftTheme.palette
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }

    val isTitleMode = mode is EditorSheetMode.EditDocTitle
    val initialText = remember(mode) {
        when (mode) {
            is EditorSheetMode.EditDocTitle -> mode.currentTitle
            is EditorSheetMode.EditBlock -> BlockTreeUtils.stripEditableWrappers(
                markdown = mode.block.markdown,
                isCallout = mode.block.decorations.contains("callout")
            )
            else -> ""
        }
    }
    var fieldValue by remember(mode) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(initialText.length)
            )
        )
    }
    var confirmDelete by remember(mode) { mutableStateOf(false) }

    val sheetTitle = remember(mode) {
        when (mode) {
            is EditorSheetMode.EditDocTitle -> "编辑文档标题"
            is EditorSheetMode.EditBlock -> {
                val b = mode.block
                when {
                    b.decorations.contains("callout") -> "编辑提示块"
                    b.decorations.contains("quote") -> "编辑引用"
                    b.listStyle == "task" -> "编辑待办项"
                    b.listStyle == "bullet" -> "编辑列表项"
                    b.listStyle == "numbered" -> "编辑编号项"
                    b.textStyle in setOf("h1", "h2", "h3", "h4") -> "编辑标题"
                    else -> "编辑正文"
                }
            }
            is EditorSheetMode.InsertAfter -> "在下方插入"
            EditorSheetMode.AppendEnd -> "末尾续写"
        }
    }
    val canSave = fieldValue.text.isNotBlank()

    LaunchedEffect(mode) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 顶栏：干净无底粗体标题 + 无底关闭图标（插入态额外显示无底返回）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mode is EditorSheetMode.InsertAfter) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onBackToEdit(mode.siblingBlock) },
                        contentAlignment = Alignment.Center
                    ) {
                        val arrowColor = palette.textPrimary
                        Canvas(modifier = Modifier.size(14.dp)) {
                            val p = Path().apply {
                                moveTo(size.width * 0.68f, size.height * 0.14f)
                                lineTo(size.width * 0.26f, size.height * 0.50f)
                                lineTo(size.width * 0.68f, size.height * 0.86f)
                            }
                            drawPath(
                                path = p,
                                color = arrowColor,
                                style = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary
                )
            }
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

        // 去嵌套灰框：直接在纯净纸面上舒展输入
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(
                    top = if (isTitleMode) 6.dp else 2.dp,
                    bottom = if (isTitleMode) 18.dp else 14.dp
                )
        ) {
            if (fieldValue.text.isEmpty()) {
                Text(
                    text = when (mode) {
                        is EditorSheetMode.EditDocTitle -> "输入文档标题…"
                        is EditorSheetMode.EditBlock -> "输入内容…"
                        else -> "写下新段落…"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 25.sp
                    ),
                    color = palette.textMuted
                )
            }
            BasicTextField(
                value = fieldValue,
                onValueChange = { incoming ->
                    fieldValue = if (isTitleMode && (incoming.text.contains('\n') || incoming.text.contains('\r'))) {
                        val cleaned = incoming.text.replace(Regex("[\\r\\n]+"), " ")
                        incoming.copy(
                            text = cleaned,
                            selection = TextRange(
                                incoming.selection.start.coerceAtMost(cleaned.length),
                                incoming.selection.end.coerceAtMost(cleaned.length)
                            )
                        )
                    } else {
                        incoming
                    }
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 25.sp,
                    color = palette.textPrimary
                ),
                cursorBrush = SolidColor(palette.accent),
                singleLine = isTitleMode,
                minLines = if (isTitleMode) 1 else 4,
                maxLines = if (isTitleMode) 1 else 8,
                keyboardOptions = if (isTitleMode) {
                    KeyboardOptions(imeAction = ImeAction.Done)
                } else {
                    KeyboardOptions.Default
                },
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (isTitleMode && canSave) {
                            onSave(fieldValue.text)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)

        // 方案 A 极简工具栏：左侧无底次要动作 + 默认低调灰垃圾桶（点击才显红确认），右侧全场唯一主按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (mode) {
                is EditorSheetMode.EditDocTitle -> {
                    Text(
                        text = "支持开头添加 Emoji 图标",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                is EditorSheetMode.EditBlock -> {
                    if (confirmDelete) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "取消",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { confirmDelete = false }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.errorSoft)
                                    .clickable { onDelete(mode.block.id) }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "确认删除",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.error
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSwitchToInsertAfter(mode.block) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "下方插一段",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = palette.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(palette.divider)
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        confirmDelete = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除该段落",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                EditorSheetMode.AppendEnd -> {
                    Text(
                        text = "离线可写，自动同步",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                is EditorSheetMode.InsertAfter -> {
                    Spacer(Modifier.width(1.dp))
                }
            }

            val primaryLabel = if (mode is EditorSheetMode.InsertAfter) "插入" else "保存"
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (canSave) palette.coreBg else palette.callout)
                    .clickable(enabled = canSave) { onSave(fieldValue.text) }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (canSave) palette.coreFg else palette.textMuted
                )
            }
        }
    }
}
