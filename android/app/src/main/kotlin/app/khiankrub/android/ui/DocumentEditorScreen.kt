// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.PopupProperties
import app.khiankrub.android.FontCatalogEntry
import app.khiankrub.android.FontManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import uniffi.khiankrub_ffi.DocumentSession
import uniffi.khiankrub_ffi.EditorState
import uniffi.khiankrub_ffi.InputContext
import uniffi.khiankrub_ffi.PageSizeInfo
import uniffi.khiankrub_ffi.SelectedObjectInfo
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private data class PageBitmapEntry(
    val rev: Long,
    val scaleBucket: Int,
    val dark: Boolean,
    val frontBitmap: Bitmap,
    val prevBitmap: Bitmap?,
    val spareBitmap: Bitmap?,
    val imageBitmap: ImageBitmap,
)

private data class PageRenderTarget(
    val rev: Long,
    val scale: Float,
    val scaleBucket: Int,
    val dark: Boolean,
    val focusPage: Int,
)

private data class ViewportSnap(
    val widthPx: Float,
    val zoom: Float,
    val dark: Boolean,
    val fallbackPage: Int,
)

private sealed interface MouseDragOp {
    data class Start(val pageIdx: Int, val xPt: Float, val yPt: Float) : MouseDragOp
    data class Extend(val pageIdx: Int, val xPt: Float, val yPt: Float) : MouseDragOp
    data object End : MouseDragOp
}

private class LastMouseClickState(
    var timeMs: Long = 0L,
    var pageIdx: Int = -1,
    var pos: Offset = Offset.Zero,
)

private fun computeRenderScale(
    pageSize: PageSizeInfo,
    containerWidthPx: Float,
    horizontalMarginPx: Float,
    userZoom: Float,
): Pair<Float, Int> {
    val fitScale = ((containerWidthPx - horizontalMarginPx).coerceAtLeast(100f)) / pageSize.widthPt.coerceAtLeast(1f)
    val displayScale = fitScale * userZoom
    val maxScaleByPixels = (2100f / max(pageSize.widthPt, pageSize.heightPt).coerceAtLeast(1f)).coerceIn(1.0f, 3.0f)
    val steppedRenderScale = ((displayScale * 4f).roundToInt() / 4f).coerceIn(0.5f, maxScaleByPixels)
    val renderBucket = (steppedRenderScale * 100f).roundToInt()
    return steppedRenderScale to renderBucket
}

private fun obtainBackBuffer(cur: PageBitmapEntry?, w: Int, h: Int): Bitmap {
    val reusable = cur?.spareBitmap
    return if (reusable != null && reusable.isMutable && reusable.width == w && reusable.height == h) {
        reusable
    } else {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    }
}

private fun keepMatchingBuffer(bmp: Bitmap?, w: Int, h: Int): Bitmap? =
    if (bmp != null && bmp.isMutable && bmp.width == w && bmp.height == h) bmp else null

private fun renderFullPageTripleBuffered(
    session: DocumentSession,
    pageIdx: Int,
    scale: Float,
    scaleBucket: Int,
    dark: Boolean,
    cur: PageBitmapEntry?,
): PageBitmapEntry? = runCatching {
    val diff = session.renderPageDiff(pageIdx.toUInt(), scale, dark, 0uL)
    val w = diff.width.toInt().coerceAtLeast(1)
    val h = diff.fullPageHeightPx.toInt().coerceAtLeast(1)
    val target = obtainBackBuffer(cur, w, h)
    target.copyPixelsFromBuffer(ByteBuffer.wrap(diff.rgbaPixels))
    target.prepareToDraw()
    PageBitmapEntry(
        rev = diff.rev.toLong(),
        scaleBucket = scaleBucket,
        dark = dark,
        frontBitmap = target,
        prevBitmap = keepMatchingBuffer(cur?.frontBitmap, w, h),
        spareBitmap = keepMatchingBuffer(cur?.prevBitmap, w, h),
        imageBitmap = target.asImageBitmap(),
    )
}.getOrNull()

private fun renderDiffPageTripleBuffered(
    session: DocumentSession,
    pageIdx: Int,
    scale: Float,
    scaleBucket: Int,
    dark: Boolean,
    cur: PageBitmapEntry,
    srcCopyPaint: Paint,
): PageBitmapEntry? = runCatching {
    val diff = session.renderPageDiff(
        pageIdx.toUInt(),
        scale,
        dark,
        cur.rev.toULong(),
    )
    val w = diff.width.toInt().coerceAtLeast(1)
    val fullH = diff.fullPageHeightPx.toInt().coerceAtLeast(1)
    if (cur.frontBitmap.width != w || cur.frontBitmap.height != fullH) {
        return@runCatching renderFullPageTripleBuffered(
            session = session,
            pageIdx = pageIdx,
            scale = scale,
            scaleBucket = scaleBucket,
            dark = dark,
            cur = cur,
        )
    }
    if (diff.unchanged || diff.height == 0u || diff.rgbaPixels.isEmpty()) {
        return@runCatching cur.copy(rev = diff.rev.toLong())
    }
    val bh = diff.height.toInt().coerceAtLeast(1)
    val yOff = diff.yOffsetPx.toInt()
    val target = obtainBackBuffer(cur, w, fullH)
    if (yOff == 0 && bh == fullH) {
        target.copyPixelsFromBuffer(ByteBuffer.wrap(diff.rgbaPixels))
    } else {
        val canvas = android.graphics.Canvas(target)
        canvas.drawBitmap(cur.frontBitmap, 0f, 0f, srcCopyPaint)
        val bandBmp = Bitmap.createBitmap(w, bh, Bitmap.Config.ARGB_8888)
        bandBmp.copyPixelsFromBuffer(ByteBuffer.wrap(diff.rgbaPixels))
        canvas.drawBitmap(bandBmp, 0f, yOff.toFloat(), srcCopyPaint)
        bandBmp.recycle()
    }
    target.prepareToDraw()
    PageBitmapEntry(
        rev = diff.rev.toLong(),
        scaleBucket = scaleBucket,
        dark = dark,
        frontBitmap = target,
        prevBitmap = keepMatchingBuffer(cur.frontBitmap, w, fullH),
        spareBitmap = keepMatchingBuffer(cur.prevBitmap, w, fullH),
        imageBitmap = target.asImageBitmap(),
    )
}.getOrNull()

private data class QueuedImeItem(
    val op: EditorInputView.ImeEditOp,
    val ackCount: Int,
)

private data class OptimisticFormat(
    val baseRev: ULong,
    val fontName: String? = null,
    val fontSize: Float? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val strike: Boolean? = null,
    val textColorHex: String? = null,
    val align: String? = null,
    val lineSpacing: Float? = null,
)

private enum class ActiveSheet {
    NONE,
    FONT_FAMILY,
    FONT_SIZE,
    TEXT_COLOR,
    ALIGNMENT,
    LINE_SPACING,
    NUMBERING,
    OBJECT_SIZE,
    OBJECT_WRAP,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCoroutinesApi::class)
@Composable
fun DocumentEditorScreen(
    session: DocumentSession,
    documentTitle: String,
    initialState: EditorState,
    onBackHome: () -> Unit,
    onSave: () -> Unit,
    onSaveAs: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit,
    onShareDocx: () -> Unit,
    onSharePdf: () -> Unit,
    onPickPicture: () -> Unit,
    onImportFont: () -> Unit,
    onOpenLicenses: () -> Unit,
    onDirtyRecoverySnapshot: () -> Unit,
    externalRefreshTick: Int,
    initialUserZoom: Float = 1.0f,
    initialDarkPage: Boolean = false,
    initialIsViewOnly: Boolean = false,
    onUiStateChanged: (userZoom: Float, darkPage: Boolean, isViewOnly: Boolean) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val density = LocalDensity.current
    val config = LocalConfiguration.current

    val hasHardwareKeyboard =
        config.keyboard == Configuration.KEYBOARD_QWERTY &&
            config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
    val isCompactHeight = config.screenHeightDp < 500

    var state by remember(session) { mutableStateOf(initialState) }
    var userZoom by remember(session) { mutableFloatStateOf(initialUserZoom) }
    var darkPage by remember(session) { mutableStateOf(initialDarkPage) }
    var isViewOnly by remember(session) { mutableStateOf(initialIsViewOnly) }
    var externalKeyboardMode by remember(session) { mutableStateOf(hasHardwareKeyboard) }
    var initializedHwCheck by remember(session) { mutableStateOf(false) }

    LaunchedEffect(userZoom, darkPage, isViewOnly) {
        onUiStateChanged(userZoom, darkPage, isViewOnly)
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    // Read ONLY inside Canvas draw scope so 530ms caret blink triggers zero recompositions!
    val caretBlinkState = remember { mutableStateOf(true) }
    var imeView by remember { mutableStateOf<EditorInputView?>(null) }
    var fontCatalog by remember { mutableStateOf(FontManager.peekCatalog()) }
    var optimisticFmt by remember(session) { mutableStateOf<OptimisticFormat?>(null) }

    val activeOpt = optimisticFmt?.takeIf { it.baseRev == state.rev }
    val effFontName = activeOpt?.fontName ?: state.fontName ?: "TH Sarabun New"
    val effFontSize = activeOpt?.fontSize ?: state.fontSize
    val effBold = activeOpt?.bold ?: state.bold
    val effItalic = activeOpt?.italic ?: state.italic
    val effUnderline = activeOpt?.underline ?: state.underline
    val effStrike = activeOpt?.strike ?: state.strike
    val effColorHex = activeOpt?.textColorHex ?: state.textColorHex ?: "auto"
    val effAlign = activeOpt?.align ?: state.align
    val effSpacing = activeOpt?.lineSpacing ?: state.lineSpacing

    fun updateOptimisticFmt(transform: (OptimisticFormat) -> OptimisticFormat) {
        val base = optimisticFmt?.takeIf { it.baseRev == state.rev } ?: OptimisticFormat(baseRev = state.rev)
        optimisticFmt = transform(base)
    }

    fun openSheetFast(sheet: ActiveSheet) {
        imeView?.flushComposingNow()
        if (sheet == ActiveSheet.FONT_FAMILY) {
            fontCatalog = FontManager.peekCatalog()
        }
        if (isCompactHeight) {
            imeView?.hideKeyboard()
        }
        activeSheet = if (activeSheet == sheet) ActiveSheet.NONE else sheet
    }

    LaunchedEffect(hasHardwareKeyboard) {
        if (!initializedHwCheck) {
            initializedHwCheck = true
            if (hasHardwareKeyboard) externalKeyboardMode = true
        } else {
            externalKeyboardMode = hasHardwareKeyboard
            if (hasHardwareKeyboard && !isViewOnly) {
                snackbarHostState.showSnackbar("ตรวจพบคีย์บอร์ดภายนอก · ซ่อนคีย์บอร์ดบนจอแล้ว")
            }
        }
    }

    LaunchedEffect(imeView, isViewOnly, externalKeyboardMode) {
        imeView?.let { v ->
            v.applyInputMode(
                readOnly = isViewOnly,
                suppressSoftKeyboard = isViewOnly || externalKeyboardMode,
            )
            if (!isViewOnly && externalKeyboardMode) {
                v.post { v.focusWithoutSoftKeyboard() }
            }
        }
        if (isViewOnly) {
            activeSheet = ActiveSheet.NONE
            imeView?.post { imeView?.focusWithoutSoftKeyboard() }
        }
    }

    val pageBitmaps = remember(session) { mutableStateMapOf<Int, PageBitmapEntry>() }
    val srcCopyPaint = remember {
        Paint().apply {
            isFilterBitmap = false
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
        }
    }
    val listState = rememberLazyListState()
    val sessionDispatcher = remember(session) { Dispatchers.Default.limitedParallelism(1) }
    val renderSemaphore = remember(session) { Semaphore(2) }
    val dragChannel = remember(session) { Channel<Triple<Boolean, Int, Offset>>(Channel.CONFLATED) }
    val mouseDragChannel = remember(session) { Channel<MouseDragOp>(Channel.UNLIMITED) }
    var mouseContextMenu by remember { mutableStateOf<Offset?>(null) }
    var viewportCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val lastMouseClick = remember(session) { LastMouseClickState() }

    val defaultWidthPx = remember(config.screenWidthDp, density.density) {
        (config.screenWidthDp * density.density).roundToInt().coerceAtLeast(320)
    }
    var viewportWidthPxInt by remember { mutableIntStateOf(defaultWidthPx) }
    var viewportHeightPxInt by remember { mutableIntStateOf(600) }
    val horizontalMarginPx = with(density) { 24.dp.toPx() }

    // Pre-group selection rects once per state revision instead of filtering inside LazyColumn items
    val selRectsByPage = remember(state.rev, state.selectionRects) {
        if (state.selectionRects.isEmpty()) emptyMap()
        else state.selectionRects.groupBy { it.page.toInt() }
    }

    var displayedWordCount by remember(session) { mutableStateOf(initialState.wordCount) }

    val editQueueLock = remember(session) { Any() }
    val editQueue = remember(session) { ArrayDeque<QueuedImeItem>() }
    val editSignal = remember(session) { Channel<Unit>(Channel.CONFLATED) }

    fun hasPendingEdits(): Boolean = synchronized(editQueueLock) {
        editQueue.isNotEmpty()
    }

    fun drainEditQueueOnWorker(): Pair<EditorState?, Int> {
        var lastState: EditorState? = null
        var totalAcked = 0
        while (true) {
            val item = synchronized(editQueueLock) {
                if (editQueue.isEmpty()) null else editQueue.removeFirst()
            } ?: break
            totalAcked += item.ackCount
            val op = item.op
            val nextSt = runCatching {
                session.applyImeEdit(
                    op.replaceSelection,
                    op.deleteBeforeUtf16.toUInt(),
                    op.deleteAfterUtf16.toUInt(),
                    op.insertText,
                    op.anchorAdjustUtf16,
                    op.focusAdjustUtf16,
                )
            }.getOrNull()
            if (nextSt != null) {
                lastState = nextSt
            }
        }
        return lastState to totalAcked
    }

    suspend fun commitStateAtomically(
        st: EditorState,
        ackedImeOps: Int = 0,
        forceImeRestart: Boolean = false,
    ) {
        val inputCtx = runCatching { session.getInputContext(4096u) }.getOrNull()
        val snap = withContext(Dispatchers.Main.immediate) {
            ViewportSnap(
                widthPx = viewportWidthPxInt.toFloat(),
                zoom = userZoom,
                dark = darkPage,
                fallbackPage = state.selectedObject?.page?.toInt()
                    ?: state.caret?.page?.toInt()
                    ?: listState.firstVisibleItemIndex,
            )
        }
        val focusPage = st.selectedObject?.page?.toInt()
            ?: st.caret?.page?.toInt()
            ?: st.selectionRects.firstOrNull()?.page?.toInt()
            ?: snap.fallbackPage
        val curEntry = if (focusPage in st.pages.indices) {
            withContext(Dispatchers.Main.immediate) { pageBitmaps[focusPage] }
        } else {
            null
        }
        val patchedEntry = if (curEntry != null && focusPage in st.pages.indices) {
            val (targetScale, targetBucket) = computeRenderScale(
                pageSize = st.pages[focusPage],
                containerWidthPx = snap.widthPx,
                horizontalMarginPx = horizontalMarginPx,
                userZoom = snap.zoom,
            )
            if (curEntry.scaleBucket == targetBucket &&
                curEntry.dark == snap.dark &&
                curEntry.rev != st.rev.toLong()
            ) {
                withContext(Dispatchers.Default) {
                    renderDiffPageTripleBuffered(
                        session = session,
                        pageIdx = focusPage,
                        scale = targetScale,
                        scaleBucket = targetBucket,
                        dark = snap.dark,
                        cur = curEntry,
                        srcCopyPaint = srcCopyPaint,
                    )
                }
            } else {
                null
            }
        } else {
            null
        }
        withContext(Dispatchers.Main.immediate) {
            Snapshot.withMutableSnapshot {
                state = st
                if (patchedEntry != null) {
                    val latestCur = pageBitmaps[focusPage]
                    if (latestCur == null ||
                        latestCur.scaleBucket != patchedEntry.scaleBucket ||
                        latestCur.dark != patchedEntry.dark ||
                        latestCur.rev <= patchedEntry.rev
                    ) {
                        pageBitmaps[focusPage] = patchedEntry
                    }
                }
            }
            imeView?.onSessionCommitted(inputCtx, ackedImeOps, forceImeRestart)
        }
    }

    fun enqueueImeEdit(op: EditorInputView.ImeEditOp) {
        if (isViewOnly) return
        val isPureInsert = op.replaceSelection &&
            op.deleteBeforeUtf16 == 0 &&
            op.deleteAfterUtf16 == 0 &&
            op.insertText.isNotEmpty() &&
            op.anchorAdjustUtf16 == 0 &&
            op.focusAdjustUtf16 == 0
        val isPureBackspace = op.replaceSelection &&
            op.deleteBeforeUtf16 > 0 &&
            op.deleteAfterUtf16 == 0 &&
            op.insertText.isEmpty() &&
            op.anchorAdjustUtf16 == 0 &&
            op.focusAdjustUtf16 == 0

        synchronized(editQueueLock) {
            val prev = editQueue.lastOrNull()
            if (prev != null &&
                isPureInsert &&
                prev.op.replaceSelection &&
                prev.op.deleteBeforeUtf16 == 0 &&
                prev.op.deleteAfterUtf16 == 0 &&
                prev.op.insertText.isNotEmpty() &&
                prev.op.anchorAdjustUtf16 == 0 &&
                prev.op.focusAdjustUtf16 == 0 &&
                prev.op.insertText.length + op.insertText.length <= 256
            ) {
                editQueue[editQueue.lastIndex] = QueuedImeItem(
                    op = prev.op.copy(insertText = prev.op.insertText + op.insertText),
                    ackCount = prev.ackCount + 1,
                )
            } else if (prev != null &&
                isPureBackspace &&
                prev.op.replaceSelection &&
                prev.op.deleteBeforeUtf16 > 0 &&
                prev.op.deleteAfterUtf16 == 0 &&
                prev.op.insertText.isEmpty() &&
                prev.op.anchorAdjustUtf16 == 0 &&
                prev.op.focusAdjustUtf16 == 0 &&
                prev.op.deleteBeforeUtf16 + op.deleteBeforeUtf16 <= 512
            ) {
                editQueue[editQueue.lastIndex] = QueuedImeItem(
                    op = prev.op.copy(deleteBeforeUtf16 = prev.op.deleteBeforeUtf16 + op.deleteBeforeUtf16),
                    ackCount = prev.ackCount + 1,
                )
            } else {
                editQueue.addLast(QueuedImeItem(op = op, ackCount = 1))
            }
        }
        editSignal.trySend(Unit)
    }

    LaunchedEffect(session) {
        for (sig in editSignal) {
            var (st, totalAcked) = withContext(sessionDispatcher) {
                drainEditQueueOnWorker()
            }
            while (hasPendingEdits()) {
                val (newer, moreAcked) = withContext(sessionDispatcher) {
                    drainEditQueueOnWorker()
                }
                totalAcked += moreAcked
                if (newer != null) st = newer
            }
            if (st != null) {
                commitStateAtomically(st, ackedImeOps = totalAcked, forceImeRestart = false)
            } else if (totalAcked > 0) {
                val ctx = withContext(Dispatchers.Default) {
                    runCatching { session.getInputContext(4096u) }.getOrNull()
                }
                imeView?.onSessionCommitted(ctx, totalAcked, forceRestart = false)
            }
        }
    }

    fun dispatchSessionOp(
        messageOnError: Boolean = false,
        forceImeRestart: Boolean = true,
        onCommitted: ((EditorState) -> Unit)? = null,
        block: () -> EditorState,
    ) {
        scope.launch(sessionDispatcher) {
            val (_, acked) = drainEditQueueOnWorker()
            runCatching(block)
                .onSuccess { st ->
                    commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = forceImeRestart)
                    if (onCommitted != null) {
                        withContext(Dispatchers.Main.immediate) { onCommitted(st) }
                    }
                }
                .onFailure { err ->
                    val ctx = runCatching { session.getInputContext(4096u) }.getOrNull()
                    withContext(Dispatchers.Main.immediate) {
                        optimisticFmt = null
                        imeView?.onSessionCommitted(ctx, acked, forceRestart = true)
                    }
                    if (messageOnError) {
                        snackbarHostState.showSnackbar(err.message ?: "ไม่สามารถทำคำสั่งนี้ได้")
                    }
                }
        }
    }

    fun flushThenRun(action: () -> Unit) {
        imeView?.flushComposingNow()
        if (!hasPendingEdits()) {
            action()
        } else {
            scope.launch(sessionDispatcher) {
                val (st, acked) = drainEditQueueOnWorker()
                if (st != null) {
                    commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = false)
                }
                withContext(Dispatchers.Main.immediate) {
                    action()
                }
            }
        }
    }

    LaunchedEffect(session) {
        for ((isStart, targetPage, pt) in dragChannel) {
            val (st, acked) = withContext(sessionDispatcher) {
                val (_, drained) = drainEditQueueOnWorker()
                val next = runCatching { session.dragSelectionHandle(isStart, targetPage.toUInt(), pt.x, pt.y) }.getOrNull()
                next to drained
            }
            if (st != null) commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = false)
        }
    }

    LaunchedEffect(session) {
        var queuedOp: MouseDragOp? = null
        while (true) {
            var op = queuedOp ?: mouseDragChannel.receive()
            queuedOp = null
            if (op is MouseDragOp.Extend) {
                while (true) {
                    val peek = mouseDragChannel.tryReceive().getOrNull() ?: break
                    if (peek is MouseDragOp.Extend) {
                        op = peek
                    } else {
                        queuedOp = peek
                        break
                    }
                }
            }
            when (val current = op) {
                is MouseDragOp.Start -> {
                    val (st, acked) = withContext(sessionDispatcher) {
                        val (_, drained) = drainEditQueueOnWorker()
                        val next = runCatching {
                            session.tapAt(current.pageIdx.toUInt(), current.xPt, current.yPt, false)
                        }.getOrNull()
                        next to drained
                    }
                    if (st != null) commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = false)
                }
                is MouseDragOp.Extend -> {
                    val (st, acked) = withContext(sessionDispatcher) {
                        val (_, drained) = drainEditQueueOnWorker()
                        val next = runCatching {
                            session.tapAt(current.pageIdx.toUInt(), current.xPt, current.yPt, true)
                        }.getOrNull()
                        next to drained
                    }
                    if (st != null) commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = false)
                }
                is MouseDragOp.End -> {
                    val (st, acked) = withContext(sessionDispatcher) {
                        val (_, drained) = drainEditQueueOnWorker()
                        runCatching { session.getState() }.getOrNull() to drained
                    }
                    if (st != null) {
                        commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = true)
                        withContext(Dispatchers.Main.immediate) {
                            when {
                                isViewOnly -> imeView?.hideKeyboard()
                                externalKeyboardMode || st.selectedObject != null -> imeView?.focusWithoutSoftKeyboard()
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(externalRefreshTick) {
        if (externalRefreshTick > 0) {
            fontCatalog = FontManager.peekCatalog()
            val (refreshed, acked) = withContext(sessionDispatcher) {
                val (_, drained) = drainEditQueueOnWorker()
                runCatching { session.getState() }.getOrNull() to drained
            }
            if (refreshed != null) commitStateAtomically(refreshed, ackedImeOps = acked, forceImeRestart = true)
        }
    }

    LaunchedEffect(state.rev) {
        delay(1400L)
        val wc = withContext(Dispatchers.Default) {
            runCatching { session.refreshWordCount() }.getOrNull()
        }
        if (wc != null) displayedWordCount = wc
    }

    LaunchedEffect(showInfoDialog) {
        if (showInfoDialog) {
            val wc = withContext(Dispatchers.Default) {
                runCatching { session.refreshWordCount() }.getOrNull()
            }
            if (wc != null) displayedWordCount = wc
        }
    }

    LaunchedEffect(state.rev, state.dirty) {
        if (state.dirty) {
            delay(5000L)
            onDirtyRecoverySnapshot()
        }
    }

    LaunchedEffect(state.rev, state.hasSelection) {
        caretBlinkState.value = true
        while (!state.hasSelection) {
            delay(530L)
            caretBlinkState.value = !caretBlinkState.value
        }
    }

    fun runCmd(id: String, params: JSONObject = JSONObject(), messageOnError: Boolean = true) {
        val allowedInViewOnly = id.startsWith("caret.") || id.startsWith("select.") || id == "edit.copy"
        if (isViewOnly && !allowedInViewOnly) return
        imeView?.flushComposingNow()
        val jsonStr = params.toString()
        val needsImeRestart = !id.startsWith("format.") &&
            !id.startsWith("para.") &&
            !id.startsWith("arrange.") &&
            !id.startsWith("picture.")
        dispatchSessionOp(messageOnError = messageOnError, forceImeRestart = needsImeRestart) {
            session.runCommand(id, jsonStr)
        }
    }

    fun copySelectionToClipboard() {
        imeView?.flushComposingNow()
        scope.launch(sessionDispatcher) {
            val (_, acked) = drainEditQueueOnWorker()
            val fullText = runCatching { session.getSelectedText() }.getOrDefault("")
            runCatching { session.runCommand("edit.copy", "{}") }
            val ctx = runCatching { session.getInputContext(4096u) }.getOrNull()
            withContext(Dispatchers.Main.immediate) {
                if (acked > 0) imeView?.onSessionCommitted(ctx, acked, forceRestart = false)
                if (fullText.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KhianKrub", fullText))
                }
            }
            if (fullText.isNotEmpty()) {
                snackbarHostState.showSnackbar("คัดลอกข้อความแล้ว")
            }
        }
    }

    fun cutSelectionToClipboard() {
        if (isViewOnly) return
        imeView?.flushComposingNow()
        scope.launch(sessionDispatcher) {
            val (_, acked) = drainEditQueueOnWorker()
            val fullText = runCatching { session.getSelectedText() }.getOrDefault("")
            val st = runCatching { session.runCommand("edit.cut", "{}") }.getOrNull()
            if (fullText.isNotEmpty()) {
                withContext(Dispatchers.Main.immediate) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KhianKrub", fullText))
                }
            }
            if (st != null) {
                commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = true)
            } else {
                val ctx = runCatching { session.getInputContext(4096u) }.getOrNull()
                withContext(Dispatchers.Main.immediate) {
                    imeView?.onSessionCommitted(ctx, acked, forceRestart = true)
                }
            }
        }
    }

    fun pasteFromClipboard() {
        if (isViewOnly) return
        imeView?.flushComposingNow()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        val clipText = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } else {
            ""
        }
        if (clipText.isNotEmpty()) {
            runCmd("edit.paste", JSONObject().put("text", clipText))
        } else {
            runCmd("edit.paste", JSONObject())
        }
    }

    val imeHost = remember(session) {
        object : EditorInputView.Host {
            override fun onApplyImeEdit(op: EditorInputView.ImeEditOp) {
                enqueueImeEdit(op)
            }

            override fun onBackspaceAtStart() {
                if (isViewOnly) return
                dispatchSessionOp(forceImeRestart = true) { session.backspace() }
            }

            override fun onDeleteForwardAtEnd() {
                if (isViewOnly) return
                runCmd("text.delete", messageOnError = false)
            }

            override fun onEnterKey() {
                if (isViewOnly) return
                dispatchSessionOp(forceImeRestart = true) { session.newParagraph() }
            }

            override fun onLineBreakKey() {
                runCmd("text.lineBreak", messageOnError = false)
            }

            override fun onPageBreakKey() {
                runCmd("text.pageBreak", messageOnError = false)
            }

            override fun onTabKey() {
                runCmd("text.tab", messageOnError = false)
            }

            override fun onBackTabKey() {
                runCmd("text.backTab", messageOnError = false)
            }

            override fun onNavigateCommand(cmdId: String, extend: Boolean) {
                runCmd(cmdId, JSONObject().put("extend", extend), messageOnError = false)
            }

            override fun onFormatCommand(cmdId: String) {
                when (cmdId) {
                    "format.bold" -> updateOptimisticFmt { it.copy(bold = !effBold) }
                    "format.italic" -> updateOptimisticFmt { it.copy(italic = !effItalic) }
                    "format.underline" -> updateOptimisticFmt { it.copy(underline = !effUnderline) }
                }
                runCmd(cmdId, messageOnError = false)
            }

            override fun onUndoShortcut() {
                runCmd("edit.undo", messageOnError = false)
            }

            override fun onRedoShortcut() {
                runCmd("edit.redo", messageOnError = false)
            }

            override fun onSaveShortcut() {
                if (!isViewOnly) flushThenRun(onSave)
            }

            override fun onFindShortcut() {
                imeView?.flushComposingNow()
                showFindBar = true
            }

            override fun onCopyShortcut() = copySelectionToClipboard()
            override fun onCutShortcut() = cutSelectionToClipboard()
            override fun onPasteShortcut() = pasteFromClipboard()
            override fun onSelectAllShortcut() = runCmd("select.all", messageOnError = false)

            override fun onEscapeKey() {
                when {
                    mouseContextMenu != null -> mouseContextMenu = null
                    activeSheet != ActiveSheet.NONE -> activeSheet = ActiveSheet.NONE
                    showFindBar -> {
                        scope.launch(sessionDispatcher) { runCatching { session.findText("", true) } }
                        showFindBar = false
                    }
                    state.hasSelection -> runCmd("select.collapse", messageOnError = false)
                }
            }

            override fun readInputContext(): InputContext? =
                runCatching { session.getInputContext(4096u) }.getOrNull()
        }
    }

    BackHandler(enabled = mouseContextMenu != null || activeSheet != ActiveSheet.NONE) {
        if (mouseContextMenu != null) {
            mouseContextMenu = null
        } else {
            activeSheet = ActiveSheet.NONE
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = if (darkPage) KhianKrubColors.CanvasDark else KhianKrubColors.CanvasLight,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = KhianKrubColors.BandNavy,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                    navigationIcon = {
                        IconButton(onClick = {
                            imeView?.flushComposingNow()
                            if (state.dirty || hasPendingEdits()) showDiscardDialog = true else onBackHome()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "กลับ")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = documentTitle + if (state.dirty) " •" else "",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val modePrefix = when {
                                isViewOnly -> "อ่านอย่างเดียว · "
                                externalKeyboardMode -> "คีย์บอร์ดนอก · "
                                else -> ""
                            }
                            Text(
                                text = "${modePrefix}หน้า ${((state.caret?.page ?: 0u) + 1u)}/${state.pageCount} · $displayedWordCount คำ",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isViewOnly) KhianKrubColors.BandGold else Color.White.copy(alpha = 0.8f),
                            )
                        }
                    },
                    actions = {
                        if (isViewOnly) {
                            IconButton(onClick = { isViewOnly = false }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "สลับเป็นโหมดแก้ไข",
                                    tint = KhianKrubColors.BandGold,
                                )
                            }
                            if (state.dirty) {
                                IconButton(onClick = { flushThenRun(onSave) }) {
                                    Icon(Icons.Default.Save, contentDescription = "บันทึก", tint = KhianKrubColors.BandGold)
                                }
                            }
                        } else {
                            IconButton(onClick = {
                                imeView?.flushComposingNow()
                                isViewOnly = true
                            }) {
                                Icon(Icons.Default.Visibility, contentDescription = "โหมดอ่านอย่างเดียว")
                            }
                            IconButton(
                                onClick = { runCmd("edit.undo") },
                                enabled = state.canUndo,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "เลิกทำ")
                            }
                            IconButton(
                                onClick = { runCmd("edit.redo") },
                                enabled = state.canRedo,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "ทำซ้ำ")
                            }
                            IconButton(onClick = { flushThenRun(onSave) }) {
                                Icon(Icons.Default.Save, contentDescription = "บันทึก", tint = KhianKrubColors.BandGold)
                            }
                        }
                        Box {
                            IconButton(onClick = {
                                activeSheet = ActiveSheet.NONE
                                showOverflowMenu = !showOverflowMenu
                            }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "เพิ่มเติม")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                properties = PopupProperties(focusable = false),
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isViewOnly) "สลับเป็นโหมดแก้ไข" else "โหมดอ่านอย่างเดียว (View Only)") },
                                    leadingIcon = {
                                        Icon(
                                            if (isViewOnly) Icons.Default.Edit else Icons.Default.Visibility,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        imeView?.flushComposingNow()
                                        isViewOnly = !isViewOnly
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("ใช้คีย์บอร์ดภายนอก (ซ่อนคีย์บอร์ดบนจอ)") },
                                    leadingIcon = {
                                        Icon(
                                            if (externalKeyboardMode) Icons.Default.Check else Icons.Default.KeyboardHide,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        imeView?.flushComposingNow()
                                        isViewOnly = false
                                        externalKeyboardMode = !externalKeyboardMode
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("บันทึกเป็นไฟล์ใหม่ (.docx)…") },
                                    leadingIcon = { Icon(Icons.Default.SaveAs, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; flushThenRun(onSaveAs) },
                                )
                                DropdownMenuItem(
                                    text = { Text("ส่งออกเป็น PDF…") },
                                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; flushThenRun(onExportPdf) },
                                )
                                DropdownMenuItem(
                                    text = { Text("พิมพ์เอกสาร…") },
                                    leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; flushThenRun(onPrint) },
                                )
                                DropdownMenuItem(
                                    text = { Text("แชร์เป็น PDF") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; flushThenRun(onSharePdf) },
                                )
                                DropdownMenuItem(
                                    text = { Text("แชร์เป็น Word (.docx)") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; flushThenRun(onShareDocx) },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (isViewOnly) "ค้นหาในเอกสาร" else "ค้นหาและแทนที่") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; showFindBar = !showFindBar },
                                )
                                if (!isViewOnly) {
                                    DropdownMenuItem(
                                        text = { Text("แทรกรูปภาพ…") },
                                        leadingIcon = { Icon(Icons.Default.Image, contentDescription = null) },
                                        onClick = { showOverflowMenu = false; flushThenRun(onPickPicture) },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (darkPage) "หน้ากระดาษสว่าง" else "หน้ากระดาษโหมดมืด") },
                                    leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; darkPage = !darkPage },
                                )
                                DropdownMenuItem(
                                    text = { Text("เพิ่มฟอนต์ (.ttf / .otf)…") },
                                    leadingIcon = { Icon(Icons.Default.FontDownload, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; onImportFont() },
                                )
                                DropdownMenuItem(
                                    text = { Text("ข้อมูลเอกสาร & นับคำ") },
                                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; showInfoDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("เกี่ยวกับ & สัญญาอนุญาต") },
                                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; onOpenLicenses() },
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    if (isViewOnly) {
                        ReaderBottomBar(
                            currentPage = (state.caret?.page ?: 0u).toInt() + 1,
                            pageCount = state.pageCount.toInt(),
                            userZoom = userZoom,
                            darkPage = darkPage,
                            onExitViewOnly = { isViewOnly = false },
                            onToggleFind = { showFindBar = !showFindBar },
                            onToggleDarkPage = { darkPage = !darkPage },
                            onZoomOut = { userZoom = (userZoom - 0.15f).coerceIn(0.6f, 3.5f) },
                            onZoomReset = { userZoom = 1.0f },
                            onZoomIn = { userZoom = (userZoom + 0.15f).coerceIn(0.6f, 3.5f) },
                        )
                    } else {
                        FormattingBottomBar(
                            fontName = effFontName,
                            fontSize = effFontSize,
                            bold = effBold,
                            italic = effItalic,
                            underline = effUnderline,
                            strike = effStrike,
                            align = effAlign,
                            isBulleted = state.isBulleted,
                            isNumbered = state.isNumbered,
                            userZoom = userZoom,
                            externalKeyboardMode = externalKeyboardMode,
                            onZoomOut = { userZoom = (userZoom - 0.15f).coerceIn(0.6f, 3.5f) },
                            onZoomReset = { userZoom = 1.0f },
                            onZoomIn = { userZoom = (userZoom + 0.15f).coerceIn(0.6f, 3.5f) },
                            onToggleSoftKeyboard = { isCurrentlyImeOpen ->
                                activeSheet = ActiveSheet.NONE
                                if (isCurrentlyImeOpen) {
                                    imeView?.hideKeyboard()
                                } else if (externalKeyboardMode) {
                                    externalKeyboardMode = false
                                    imeView?.applyInputMode(readOnly = false, suppressSoftKeyboard = false)
                                    imeView?.showKeyboard()
                                } else {
                                    imeView?.showKeyboard()
                                }
                            },
                            onToggleExternalKeyboard = {
                                activeSheet = ActiveSheet.NONE
                                externalKeyboardMode = !externalKeyboardMode
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (externalKeyboardMode) {
                                            "เปิดโหมดคีย์บอร์ดภายนอก · ซ่อนคีย์บอร์ดบนจอแล้ว"
                                        } else {
                                            "เปิดใช้คีย์บอร์ดบนจอปกติ"
                                        }
                                    )
                                }
                            },
                            onOpenFontSheet = { openSheetFast(ActiveSheet.FONT_FAMILY) },
                            onOpenSizeSheet = { openSheetFast(ActiveSheet.FONT_SIZE) },
                            onToggleBold = {
                                updateOptimisticFmt { it.copy(bold = !effBold) }
                                runCmd("format.bold")
                            },
                            onToggleItalic = {
                                updateOptimisticFmt { it.copy(italic = !effItalic) }
                                runCmd("format.italic")
                            },
                            onToggleUnderline = {
                                updateOptimisticFmt { it.copy(underline = !effUnderline) }
                                runCmd("format.underline")
                            },
                            onToggleStrike = {
                                updateOptimisticFmt { it.copy(strike = !effStrike) }
                                runCmd("format.strikethrough")
                            },
                            onOpenColorSheet = { openSheetFast(ActiveSheet.TEXT_COLOR) },
                            onOpenAlignSheet = { openSheetFast(ActiveSheet.ALIGNMENT) },
                            onToggleThaiDistribute = {
                                updateOptimisticFmt { it.copy(align = "thaiDistribute") }
                                runCmd("para.thaiDistribute")
                            },
                            onToggleBullets = { runCmd("para.bullets") },
                            onOpenNumberingSheet = { openSheetFast(ActiveSheet.NUMBERING) },
                            onIndent = { runCmd("para.indent") },
                            onOutdent = { runCmd("para.outdent") },
                            onOpenLineSpacingSheet = { openSheetFast(ActiveSheet.LINE_SPACING) },
                            onInsertPicture = { flushThenRun(onPickPicture) },
                            onPageBreak = { runCmd("text.pageBreak") },
                            onToggleThaiDigits = { runCmd("format.thaiDigits") },
                        )
                    }
                }
            },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (showFindBar) {
                    FindReplaceBar(
                        readOnly = isViewOnly,
                        onFind = { query, forward ->
                            scope.launch(sessionDispatcher) {
                                val (_, acked) = drainEditQueueOnWorker()
                                runCatching {
                                    val res = session.findText(query, forward)
                                    val st = session.getState()
                                    res to st
                                }.onSuccess { (res, st) ->
                                    commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = true)
                                    if (query.isNotEmpty() && res.count == 0u) {
                                        snackbarHostState.showSnackbar("ไม่พบ \"$query\"")
                                    }
                                }
                            }
                        },
                        onReplaceAll = { query, replacement ->
                            scope.launch(sessionDispatcher) {
                                val (_, acked) = drainEditQueueOnWorker()
                                runCatching {
                                    val count = session.replaceAll(query, replacement)
                                    val st = session.getState()
                                    count to st
                                }.onSuccess { (count, st) ->
                                    commitStateAtomically(st, ackedImeOps = acked, forceImeRestart = true)
                                    snackbarHostState.showSnackbar("แทนที่แล้ว $count ตำแหน่ง")
                                }
                            }
                        },
                        onClose = {
                            scope.launch(sessionDispatcher) { runCatching { session.findText("", true) } }
                            showFindBar = false
                            if (isViewOnly || externalKeyboardMode) {
                                imeView?.focusWithoutSoftKeyboard()
                            }
                        },
                    )
                }

                // Missing font subtle banner if document uses uninstalled fonts
                val fallbackShown = state.fontShownAs
                if (activeOpt?.fontName == null &&
                    !fallbackShown.isNullOrBlank() &&
                    state.fontName != null &&
                    !fallbackShown.equals(state.fontName, ignoreCase = true)
                ) {
                    Surface(
                        color = Color(0xFFFEF3C7),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "ไม่มีฟอนต์ \"${state.fontName}\" (แสดงด้วย $fallbackShown แทน)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "เพิ่มฟอนต์",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = KhianKrubColors.BandNavy,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clickable { onImportFont() },
                            )
                        }
                    }
                }

                // Single-pass Box (NO SubcomposeLayout / BoxWithConstraints!) — height changes from
                // keyboard opening/closing never trigger recomposition of the document viewport!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .onGloballyPositioned { viewportCoords = it }
                        .onSizeChanged { sz ->
                            if (sz.width > 0 && sz.width != viewportWidthPxInt) {
                                viewportWidthPxInt = sz.width
                            }
                            if (sz.height > 0 && sz.height != viewportHeightPxInt) {
                                viewportHeightPxInt = sz.height
                            }
                        }
                ) {
                    val containerWidthPx = viewportWidthPxInt.toFloat()

                    val hScrollState = rememberScrollState()
                    val pageCoordsMap = remember(session) { HashMap<Int, LayoutCoordinates>() }
                    var lastCommittedZoom by remember { mutableFloatStateOf(userZoom) }
                    var lastCommittedWidthPx by remember { mutableFloatStateOf(containerWidthPx) }
                    var pinchFocalPair by remember { mutableStateOf<Pair<Float, Float>?>(null) }
                    var pendingFocalAdjust by remember { mutableStateOf<Pair<Float, Float>?>(null) }

                    val maxZoomedPageWidthPx = state.pages.maxOfOrNull { p ->
                        val pageFitScale = ((containerWidthPx - horizontalMarginPx).coerceAtLeast(100f)) / p.widthPt.coerceAtLeast(1f)
                        p.widthPt * pageFitScale * userZoom
                    } ?: (containerWidthPx - horizontalMarginPx)
                    val totalContentWidthPx = max(containerWidthPx, maxZoomedPageWidthPx + horizontalMarginPx)
                    val totalContentWidthDp = with(density) { totalContentWidthPx.toDp() }

                    SideEffect {
                        if (userZoom != lastCommittedZoom) {
                            val prevW = lastCommittedWidthPx.coerceAtLeast(1f)
                            val (prevFx, newFx) = pinchFocalPair ?: (containerWidthPx / 2f to containerWidthPx / 2f)
                            val anchorRatio = ((hScrollState.value + prevFx) / prevW).coerceIn(0f, 1f)
                            pendingFocalAdjust = anchorRatio to newFx
                            lastCommittedZoom = userZoom
                            lastCommittedWidthPx = totalContentWidthPx
                            pinchFocalPair = null
                        } else if (abs(totalContentWidthPx - lastCommittedWidthPx) > 1f) {
                            lastCommittedWidthPx = totalContentWidthPx
                        }
                    }

                    LaunchedEffect(hScrollState.maxValue, totalContentWidthPx, pendingFocalAdjust) {
                        val pending = pendingFocalAdjust ?: return@LaunchedEffect
                        val (anchorRatio, focalX) = pending
                        val expectedMax = (totalContentWidthPx - containerWidthPx).roundToInt().coerceAtLeast(0)
                        if (abs(hScrollState.maxValue - expectedMax) <= 2) {
                            val target = (anchorRatio * totalContentWidthPx - focalX)
                                .coerceIn(0f, hScrollState.maxValue.toFloat())
                            hScrollState.scrollTo(target.roundToInt())
                            pendingFocalAdjust = null
                        }
                    }

                    // Hidden native IME / hardware-keyboard proxy view
                    AndroidView(
                        factory = { ctx ->
                            EditorInputView(ctx).also { v ->
                                v.host = imeHost
                                v.syncInitialIfNeeded(runCatching { session.getInputContext(4096u) }.getOrNull())
                                v.applyInputMode(
                                    readOnly = isViewOnly,
                                    suppressSoftKeyboard = isViewOnly || externalKeyboardMode,
                                )
                                imeView = v
                            }
                        },
                        update = { v ->
                            v.host = imeHost
                            v.applyInputMode(
                                readOnly = isViewOnly,
                                suppressSoftKeyboard = isViewOnly || externalKeyboardMode,
                            )
                        },
                        modifier = Modifier.size(1.dp),
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(containerWidthPx) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var wasPinching = false
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed >= 2) {
                                            wasPinching = true
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val centroid = event.calculateCentroid(useCurrent = true)
                                            if (zoom.isFinite() && abs(zoom - 1f) > 0.001f) {
                                                val newZoom = (userZoom * zoom).coerceIn(0.6f, 3.5f)
                                                if (abs(newZoom - userZoom) > 0.0005f) {
                                                    val prevX = if (centroid.x.isFinite()) centroid.x - pan.x else containerWidthPx / 2f
                                                    val newX = if (centroid.x.isFinite()) centroid.x else containerWidthPx / 2f
                                                    pinchFocalPair = prevX to newX
                                                    userZoom = newZoom
                                                }
                                            } else if (pan.x.isFinite() && pan.x != 0f) {
                                                hScrollState.dispatchRawDelta(-pan.x)
                                            }
                                            if (pan.y.isFinite() && pan.y != 0f) {
                                                listState.dispatchRawDelta(-pan.y)
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (wasPinching) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .horizontalScroll(hScrollState),
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .width(totalContentWidthDp)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            items(state.pages.size, key = { it }) { pageIdx ->
                                val pageSize = state.pages[pageIdx]
                                val fitScale = ((containerWidthPx - horizontalMarginPx).coerceAtLeast(100f)) / pageSize.widthPt.coerceAtLeast(1f)
                                val displayScale = fitScale * userZoom
                                val (steppedRenderScale, renderBucket) = computeRenderScale(
                                    pageSize = pageSize,
                                    containerWidthPx = containerWidthPx,
                                    horizontalMarginPx = horizontalMarginPx,
                                    userZoom = userZoom,
                                )

                                val pageSelRects = selRectsByPage[pageIdx].orEmpty()
                                val pageCaret = state.caret?.takeIf { it.page.toInt() == pageIdx }
                                val primaryFocusPage = state.selectedObject?.page?.toInt()
                                    ?: state.caret?.page?.toInt()
                                    ?: state.selectionRects.firstOrNull()?.page?.toInt()
                                    ?: -1

                                val renderTarget = PageRenderTarget(
                                    rev = state.rev.toLong(),
                                    scale = steppedRenderScale,
                                    scaleBucket = renderBucket,
                                    dark = darkPage,
                                    focusPage = primaryFocusPage,
                                )
                                val currentTarget by rememberUpdatedState(renderTarget)

                                LaunchedEffect(pageIdx) {
                                    val targetChannel = Channel<PageRenderTarget>(Channel.CONFLATED)
                                    launch {
                                        snapshotFlow { currentTarget }.collect { t ->
                                            targetChannel.trySend(t)
                                        }
                                    }

                                    fun publishPageEntry(entry: PageBitmapEntry) {
                                        val latestCur = pageBitmaps[pageIdx]
                                        if (latestCur == null ||
                                            latestCur.scaleBucket != entry.scaleBucket ||
                                            latestCur.dark != entry.dark ||
                                            latestCur.rev <= entry.rev
                                        ) {
                                            pageBitmaps[pageIdx] = entry
                                        }
                                        if (pageBitmaps.size > 6) {
                                            val farthestKey = pageBitmaps.keys.maxByOrNull { k -> abs(k - pageIdx) }
                                            if (farthestKey != null && farthestKey != pageIdx) {
                                                pageBitmaps.remove(farthestKey)
                                            }
                                        }
                                    }

                                    for (initialReq in targetChannel) {
                                        var req = initialReq
                                        while (true) {
                                            val newer = targetChannel.tryReceive().getOrNull() ?: break
                                            req = newer
                                        }

                                        val cur = pageBitmaps[pageIdx]
                                        if (cur != null &&
                                            cur.rev >= req.rev &&
                                            cur.scaleBucket == req.scaleBucket &&
                                            cur.dark == req.dark
                                        ) {
                                            continue
                                        }

                                        // Same zoom & dark mode, newer revision: use Rust layout-diff strip
                                        // (instant 0ms no-op if page unchanged, or exact seamless band patch).
                                        if (cur != null &&
                                            cur.scaleBucket == req.scaleBucket &&
                                            cur.dark == req.dark &&
                                            cur.rev != req.rev
                                        ) {
                                            if (req.focusPage != -1 && req.focusPage != pageIdx) {
                                                delay(140L)
                                                while (true) {
                                                    val newer = targetChannel.tryReceive().getOrNull() ?: break
                                                    req = newer
                                                }
                                            }
                                            val curLatest = pageBitmaps[pageIdx]
                                            if (curLatest != null &&
                                                curLatest.scaleBucket == req.scaleBucket &&
                                                curLatest.dark == req.dark
                                            ) {
                                                if (curLatest.rev >= req.rev) continue
                                                val patched = withContext(Dispatchers.Default) {
                                                    renderDiffPageTripleBuffered(
                                                        session = session,
                                                        pageIdx = pageIdx,
                                                        scale = req.scale,
                                                        scaleBucket = req.scaleBucket,
                                                        dark = req.dark,
                                                        cur = curLatest,
                                                        srcCopyPaint = srcCopyPaint,
                                                    )
                                                }
                                                if (patched != null) {
                                                    publishPageEntry(patched)
                                                    continue
                                                }
                                            }
                                        }

                                        // Debounce pinch-zoom slightly before full rasterization
                                        if (cur != null && cur.scaleBucket != req.scaleBucket && cur.dark == req.dark) {
                                            delay(65L)
                                            while (true) {
                                                val newer = targetChannel.tryReceive().getOrNull() ?: break
                                                req = newer
                                            }
                                        }

                                        val curBeforeFull = pageBitmaps[pageIdx]
                                        val fullEntry = renderSemaphore.withPermit {
                                            withContext(Dispatchers.Default) {
                                                renderFullPageTripleBuffered(
                                                    session = session,
                                                    pageIdx = pageIdx,
                                                    scale = req.scale,
                                                    scaleBucket = req.scaleBucket,
                                                    dark = req.dark,
                                                    cur = curBeforeFull,
                                                )
                                            }
                                        }
                                        if (fullEntry != null) {
                                            publishPageEntry(fullEntry)
                                        }
                                    }
                                }

                                val cached = pageBitmaps[pageIdx]
                                val boxWdp = with(density) { (pageSize.widthPt * displayScale).toDp() }
                                val boxHdp = with(density) { (pageSize.heightPt * displayScale).toDp() }

                                DisposableEffect(pageIdx) {
                                    onDispose { pageCoordsMap.remove(pageIdx) }
                                }

                                val curDisplayScale by rememberUpdatedState(displayScale)
                                val curIsViewOnly by rememberUpdatedState(isViewOnly)
                                val curExternalKeyboardMode by rememberUpdatedState(externalKeyboardMode)
                                val curHasSelection by rememberUpdatedState(state.hasSelection)
                                val curSelectedObject by rememberUpdatedState(state.selectedObject)
                                val curViewportCoords by rememberUpdatedState(viewportCoords)
                                val curViewportWidthPx by rememberUpdatedState(viewportWidthPxInt.toFloat())
                                val curViewportHeightPx by rememberUpdatedState(viewportHeightPxInt.toFloat())
                                val curUserZoom by rememberUpdatedState(userZoom)

                                Box(
                                    modifier = Modifier
                                        .size(width = boxWdp, height = boxHdp)
                                        .onGloballyPositioned { coords -> pageCoordsMap[pageIdx] = coords }
                                        .shadow(3.dp, RoundedCornerShape(2.dp))
                                        .background(if (darkPage) Color(0xFF20222A) else Color.White)
                                        .pointerInput(pageIdx, displayScale, isViewOnly, externalKeyboardMode) {
                                            detectTapGestures(
                                                onTap = { offset ->
                                                    mouseContextMenu = null
                                                    activeSheet = ActiveSheet.NONE
                                                    val xPt = offset.x / displayScale
                                                    val yPt = offset.y / displayScale
                                                    imeView?.flushComposingNow()
                                                    if (!isViewOnly || state.hasSelection || state.selectedObject != null) {
                                                        dispatchSessionOp(
                                                            forceImeRestart = true,
                                                            onCommitted = { st ->
                                                                when {
                                                                    isViewOnly -> imeView?.hideKeyboard()
                                                                    st.selectedObject != null -> imeView?.focusWithoutSoftKeyboard()
                                                                    externalKeyboardMode -> imeView?.focusWithoutSoftKeyboard()
                                                                    else -> imeView?.showKeyboard()
                                                                }
                                                            },
                                                        ) {
                                                            session.tapAt(pageIdx.toUInt(), xPt, yPt, false)
                                                        }
                                                    } else {
                                                        imeView?.hideKeyboard()
                                                    }
                                                },
                                                onDoubleTap = { offset ->
                                                    mouseContextMenu = null
                                                    activeSheet = ActiveSheet.NONE
                                                    val xPt = offset.x / displayScale
                                                    val yPt = offset.y / displayScale
                                                    imeView?.flushComposingNow()
                                                    dispatchSessionOp(
                                                        forceImeRestart = true,
                                                        onCommitted = { st ->
                                                            when {
                                                                isViewOnly -> imeView?.hideKeyboard()
                                                                st.selectedObject != null -> imeView?.focusWithoutSoftKeyboard()
                                                                externalKeyboardMode -> imeView?.focusWithoutSoftKeyboard()
                                                                else -> imeView?.showKeyboard()
                                                            }
                                                        },
                                                    ) {
                                                        session.selectWordAt(pageIdx.toUInt(), xPt, yPt)
                                                    }
                                                },
                                                onLongPress = { offset ->
                                                    mouseContextMenu = null
                                                    activeSheet = ActiveSheet.NONE
                                                    val xPt = offset.x / displayScale
                                                    val yPt = offset.y / displayScale
                                                    imeView?.flushComposingNow()
                                                    dispatchSessionOp(
                                                        forceImeRestart = true,
                                                        onCommitted = { st ->
                                                            if (isViewOnly) {
                                                                imeView?.hideKeyboard()
                                                            } else if (st.selectedObject != null || externalKeyboardMode) {
                                                                imeView?.focusWithoutSoftKeyboard()
                                                            }
                                                        },
                                                    ) {
                                                        session.selectWordAt(pageIdx.toUInt(), xPt, yPt)
                                                    }
                                                },
                                            )
                                        }
                                        // Inner pointerInput runs BEFORE detectTapGestures & LazyColumn in Main pass,
                                        // and AFTER child handles (SelectionHandleDot / SelectedObjectOverlay):
                                        // 1) Mouse left-click + drag selects text smoothly across lines & pages
                                        // 2) Secondary button (right-click) opens Cut/Copy/Paste context menu at pointer
                                        // 3) Touch events are completely untouched!
                                        .pointerInput(pageIdx) {
                                            val dragSlopPx = 4.dp.toPx()
                                            val doubleClickSlopPx = 14.dp.toPx()
                                            val autoScrollEdgePx = 36.dp.toPx()
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                                    val first = event.changes.firstOrNull() ?: continue
                                                    if (first.isConsumed) continue

                                                    // Right-click (Mouse secondary button / trackpad 2-finger click / stylus secondary)
                                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                                        event.changes.forEach { it.consume() }
                                                        activeSheet = ActiveSheet.NONE
                                                        val localPos = first.position
                                                        val pCoords = pageCoordsMap[pageIdx]
                                                        val vpCoords = curViewportCoords
                                                        val anchorInVp = if (vpCoords != null && pCoords != null && vpCoords.isAttached && pCoords.isAttached) {
                                                            vpCoords.localPositionOf(pCoords, localPos)
                                                        } else {
                                                            Offset(curViewportWidthPx / 2f, curViewportHeightPx / 3f)
                                                        }
                                                        mouseContextMenu = anchorInVp

                                                        if (!curHasSelection && curSelectedObject == null && !curIsViewOnly) {
                                                            val scale = curDisplayScale.coerceAtLeast(0.1f)
                                                            val xPt = localPos.x / scale
                                                            val yPt = localPos.y / scale
                                                            imeView?.flushComposingNow()
                                                            dispatchSessionOp(
                                                                forceImeRestart = true,
                                                                onCommitted = { st ->
                                                                    when {
                                                                        curIsViewOnly -> imeView?.hideKeyboard()
                                                                        st.selectedObject != null || curExternalKeyboardMode -> imeView?.focusWithoutSoftKeyboard()
                                                                    }
                                                                },
                                                            ) {
                                                                session.tapAt(pageIdx.toUInt(), xPt, yPt, false)
                                                            }
                                                        }

                                                        while (true) {
                                                            val next = awaitPointerEvent(PointerEventPass.Main)
                                                            next.changes.forEach { it.consume() }
                                                            if (next.type == PointerEventType.Release || next.changes.none { it.pressed }) {
                                                                break
                                                            }
                                                        }
                                                        continue
                                                    }

                                                    // Mouse primary button: Click, Double-Click, Shift+Click, and Click-and-Drag Selection
                                                    if (event.type == PointerEventType.Press &&
                                                        first.type == PointerType.Mouse &&
                                                        event.buttons.isPrimaryPressed &&
                                                        !event.buttons.isSecondaryPressed
                                                    ) {
                                                        first.consume()
                                                        mouseContextMenu = null
                                                        activeSheet = ActiveSheet.NONE

                                                        val downId = first.id
                                                        val downPos = first.position
                                                        val shiftHeld = event.keyboardModifiers.isShiftPressed
                                                        val startScale = curDisplayScale.coerceAtLeast(0.1f)
                                                        val startXPt = downPos.x / startScale
                                                        val startYPt = downPos.y / startScale
                                                        var dragged = false

                                                        while (true) {
                                                            val next = awaitPointerEvent(PointerEventPass.Main)
                                                            val change = next.changes.firstOrNull { it.id == downId } ?: break
                                                            if (next.buttons.isSecondaryPressed) {
                                                                next.changes.forEach { it.consume() }
                                                                if (dragged) mouseDragChannel.trySend(MouseDragOp.End)
                                                                break
                                                            }
                                                            if (!change.pressed || !next.buttons.isPrimaryPressed) {
                                                                change.consume()
                                                                if (dragged) {
                                                                    mouseDragChannel.trySend(MouseDragOp.End)
                                                                } else {
                                                                    imeView?.flushComposingNow()
                                                                    val now = System.currentTimeMillis()
                                                                    val isDoubleClick = !shiftHeld &&
                                                                        lastMouseClick.pageIdx == pageIdx &&
                                                                        (now - lastMouseClick.timeMs) <= 400L &&
                                                                        (downPos - lastMouseClick.pos).getDistance() <= doubleClickSlopPx
                                                                    lastMouseClick.timeMs = if (isDoubleClick) 0L else now
                                                                    lastMouseClick.pageIdx = pageIdx
                                                                    lastMouseClick.pos = downPos

                                                                    if (isDoubleClick) {
                                                                        dispatchSessionOp(
                                                                            forceImeRestart = true,
                                                                            onCommitted = { st ->
                                                                                when {
                                                                                    curIsViewOnly -> imeView?.hideKeyboard()
                                                                                    st.selectedObject != null || curExternalKeyboardMode -> imeView?.focusWithoutSoftKeyboard()
                                                                                    else -> imeView?.showKeyboard()
                                                                                }
                                                                            },
                                                                        ) {
                                                                            session.selectWordAt(pageIdx.toUInt(), startXPt, startYPt)
                                                                        }
                                                                    } else if (!curIsViewOnly || curHasSelection || curSelectedObject != null || shiftHeld) {
                                                                        dispatchSessionOp(
                                                                            forceImeRestart = true,
                                                                            onCommitted = { st ->
                                                                                when {
                                                                                    curIsViewOnly -> imeView?.hideKeyboard()
                                                                                    st.selectedObject != null || curExternalKeyboardMode -> imeView?.focusWithoutSoftKeyboard()
                                                                                    else -> imeView?.showKeyboard()
                                                                                }
                                                                            },
                                                                        ) {
                                                                            session.tapAt(pageIdx.toUInt(), startXPt, startYPt, shiftHeld)
                                                                        }
                                                                    } else {
                                                                        imeView?.hideKeyboard()
                                                                    }
                                                                }
                                                                break
                                                            }

                                                            change.consume()
                                                            val curPos = change.position
                                                            if (!dragged && (curPos - downPos).getDistance() >= dragSlopPx) {
                                                                dragged = true
                                                                imeView?.flushComposingNow()
                                                                if (!shiftHeld) {
                                                                    mouseDragChannel.trySend(MouseDragOp.Start(pageIdx, startXPt, startYPt))
                                                                }
                                                            }
                                                            if (dragged) {
                                                                val liveScale = curDisplayScale.coerceAtLeast(0.1f)
                                                                val srcCoords = pageCoordsMap[pageIdx]
                                                                val (targetPage, targetXPt, targetYPt) = mapPointerAcrossPages(
                                                                    sourceCoords = srcCoords,
                                                                    localPos = curPos,
                                                                    fallbackPageIdx = pageIdx,
                                                                    allPageCoords = pageCoordsMap,
                                                                    displayScale = liveScale,
                                                                )
                                                                mouseDragChannel.trySend(MouseDragOp.Extend(targetPage, targetXPt, targetYPt))

                                                                val vpCoords = curViewportCoords
                                                                if (vpCoords != null && srcCoords != null && vpCoords.isAttached && srcCoords.isAttached) {
                                                                    val vpPos = vpCoords.localPositionOf(srcCoords, curPos)
                                                                    if (vpPos.y < autoScrollEdgePx) {
                                                                        listState.dispatchRawDelta(-16f)
                                                                    } else if (vpPos.y > curViewportHeightPx - autoScrollEdgePx) {
                                                                        listState.dispatchRawDelta(16f)
                                                                    }
                                                                    if (curUserZoom > 1.02f) {
                                                                        if (vpPos.x < autoScrollEdgePx) {
                                                                            hScrollState.dispatchRawDelta(-16f)
                                                                        } else if (vpPos.x > curViewportWidthPx - autoScrollEdgePx) {
                                                                            hScrollState.dispatchRawDelta(16f)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    val bmp = cached?.imageBitmap
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "หน้า ${pageIdx + 1}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    // Exact Caret & Selection Highlight overlay (100% frame-locked to Vello glyphs)
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        for (r in pageSelRects) {
                                            drawRect(
                                                color = KhianKrubColors.SelectionBlue,
                                                topLeft = Offset(r.x * displayScale, r.y * displayScale),
                                                size = Size(r.width * displayScale, r.height * displayScale),
                                            )
                                        }
                                        if (!isViewOnly && !state.hasSelection && pageCaret != null && caretBlinkState.value) {
                                            drawRect(
                                                color = if (darkPage) Color(0xFF93C5FD) else KhianKrubColors.CaretBlue,
                                                topLeft = Offset(pageCaret.x * displayScale, pageCaret.y * displayScale),
                                                size = Size(
                                                    (pageCaret.width * displayScale).coerceAtLeast(2.dp.toPx()),
                                                    pageCaret.height * displayScale,
                                                ),
                                            )
                                        }
                                    }

                                    // Selected picture / shape / chart resize & move overlay
                                    val pageSelectedObj = state.selectedObject?.takeIf { it.page.toInt() == pageIdx }
                                    if (!isViewOnly && pageSelectedObj != null) {
                                        SelectedObjectOverlay(
                                            obj = pageSelectedObj,
                                            stateRev = state.rev.toLong(),
                                            pageWidthPt = pageSize.widthPt,
                                            pageHeightPt = pageSize.heightPt,
                                            displayScale = displayScale,
                                            darkPage = darkPage,
                                            pageCoordsProvider = { pageCoordsMap[pageIdx] },
                                            onCommitBounds = { wPt, hPt, xPt, yPt, lockAspect ->
                                                dispatchSessionOp(forceImeRestart = false) {
                                                    session.resizeSelectedObject(
                                                        wPt,
                                                        hPt,
                                                        xPt,
                                                        yPt,
                                                        if (xPt != null && yPt != null) pageIdx.toUInt() else null,
                                                        lockAspect,
                                                    )
                                                }
                                            },
                                        )
                                    }

                                    // Draggable selection handles
                                    if (state.hasSelection && state.selectedObject == null && state.selectionRects.isNotEmpty()) {
                                        val firstGlobal = state.selectionRects.first()
                                        val lastGlobal = state.selectionRects.last()
                                        if (firstGlobal.page.toInt() == pageIdx) {
                                            SelectionHandleDot(
                                                isStartHandle = true,
                                                xPx = firstGlobal.x * displayScale,
                                                yPx = (firstGlobal.y + firstGlobal.height) * displayScale,
                                                lineHeightPx = (firstGlobal.height * displayScale).coerceAtLeast(with(density) { 14.dp.toPx() }),
                                                pageIdx = pageIdx,
                                                allPageCoords = pageCoordsMap,
                                                displayScale = displayScale,
                                                onDragStart = {
                                                    scope.launch(sessionDispatcher) { runCatching { session.beginSelectionDrag(true) } }
                                                },
                                                onDragToPage = { targetPage, xPt, yPt ->
                                                    dragChannel.trySend(Triple(true, targetPage, Offset(xPt, yPt)))
                                                },
                                                onDragEnd = {
                                                    scope.launch(sessionDispatcher) { runCatching { session.endSelectionDrag() } }
                                                },
                                            )
                                        }
                                        if (lastGlobal.page.toInt() == pageIdx) {
                                            SelectionHandleDot(
                                                isStartHandle = false,
                                                xPx = (lastGlobal.x + lastGlobal.width) * displayScale,
                                                yPx = (lastGlobal.y + lastGlobal.height) * displayScale,
                                                lineHeightPx = (lastGlobal.height * displayScale).coerceAtLeast(with(density) { 14.dp.toPx() }),
                                                pageIdx = pageIdx,
                                                allPageCoords = pageCoordsMap,
                                                displayScale = displayScale,
                                                onDragStart = {
                                                    scope.launch(sessionDispatcher) { runCatching { session.beginSelectionDrag(false) } }
                                                },
                                                onDragToPage = { targetPage, xPt, yPt ->
                                                    dragChannel.trySend(Triple(false, targetPage, Offset(xPt, yPt)))
                                                },
                                                onDragEnd = {
                                                    scope.launch(sessionDispatcher) { runCatching { session.endSelectionDrag() } }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (abs(userZoom - 1.0f) > 0.04f && !state.hasSelection) {
                        Surface(
                            color = KhianKrubColors.BandNavyDark.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = 14.dp)
                                .clickable { userZoom = 1.0f },
                        ) {
                            Text(
                                text = "${(userZoom * 100).roundToInt()}% · พอดีจอ",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }

                    val selObj = state.selectedObject
                    if (selObj != null && !isViewOnly) {
                        val objPageSize = state.pages.getOrNull(selObj.page.toInt())
                        val objPageW = objPageSize?.widthPt ?: 595f
                        val objPageH = objPageSize?.heightPt ?: 842f
                        fun applyObjectScale(factor: Float) {
                            val next = computeScaledObjectBounds(selObj, objPageW, objPageH, factor)
                            dispatchSessionOp(forceImeRestart = false) {
                                session.resizeSelectedObject(
                                    next.width,
                                    next.height,
                                    if (selObj.isFloating) next.x else null,
                                    if (selObj.isFloating) next.y else null,
                                    if (selObj.isFloating) selObj.page else null,
                                    true,
                                )
                            }
                        }
                        Surface(
                            color = KhianKrubColors.BandNavyDark,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 8.dp, end = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selObj.canResize) {
                                    IconButton(
                                        onClick = { applyObjectScale(0.90f) },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "ย่อรูป 10%", tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .padding(horizontal = 2.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { activeSheet = ActiveSheet.OBJECT_SIZE },
                                    ) {
                                        Text(
                                            text = "${formatPtCm(selObj.width)}×${formatPtCm(selObj.height)} ซม.",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { applyObjectScale(1.10f) },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "ขยายรูป 10%", tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { runCmd("arrange.rotate", JSONObject().put("direction", "right")) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Default.RotateRight, contentDescription = "หมุน 90°", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                IconButton(
                                    onClick = { activeSheet = ActiveSheet.OBJECT_WRAP },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Default.Layers, contentDescription = "การจัดวางรูป", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                IconButton(
                                    onClick = { copySelectionToClipboard() },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "คัดลอกรูป", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        activeSheet = ActiveSheet.NONE
                                        dispatchSessionOp(forceImeRestart = false) { session.backspace() }
                                    },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "ลบรูป", tint = Color(0xFFFCA5A5), modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    } else if (state.hasSelection && selObj == null) {
                        Surface(
                            color = KhianKrubColors.BandNavyDark,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!isViewOnly) {
                                    IconButton(onClick = { cutSelectionToClipboard() }) {
                                        Icon(Icons.Default.ContentCut, contentDescription = "ตัด", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { copySelectionToClipboard() }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "คัดลอก", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                if (!isViewOnly) {
                                    IconButton(onClick = { pasteFromClipboard() }) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = "วาง", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { runCmd("select.all") }) {
                                    Icon(Icons.Default.SelectAll, contentDescription = "เลือกทั้งหมด", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    val menuAnchor = mouseContextMenu
                    if (menuAnchor != null) {
                        MouseContextMenuOverlay(
                            anchorPx = menuAnchor,
                            viewportWidthPx = viewportWidthPxInt.toFloat(),
                            viewportHeightPx = viewportHeightPxInt.toFloat(),
                            isViewOnly = isViewOnly,
                            hasSelection = state.hasSelection,
                            selectedObject = state.selectedObject,
                            canUndo = state.canUndo,
                            canRedo = state.canRedo,
                            onDismiss = { mouseContextMenu = null },
                            onCut = {
                                mouseContextMenu = null
                                cutSelectionToClipboard()
                            },
                            onCopy = {
                                mouseContextMenu = null
                                copySelectionToClipboard()
                            },
                            onPaste = {
                                mouseContextMenu = null
                                pasteFromClipboard()
                            },
                            onSelectAll = {
                                mouseContextMenu = null
                                runCmd("select.all")
                            },
                            onDelete = {
                                mouseContextMenu = null
                                dispatchSessionOp(forceImeRestart = true) { session.backspace() }
                            },
                            onUndo = {
                                mouseContextMenu = null
                                runCmd("edit.undo")
                            },
                            onRedo = {
                                mouseContextMenu = null
                                runCmd("edit.redo")
                            },
                            onObjectSize = {
                                mouseContextMenu = null
                                activeSheet = ActiveSheet.OBJECT_SIZE
                            },
                            onObjectWrap = {
                                mouseContextMenu = null
                                activeSheet = ActiveSheet.OBJECT_WRAP
                            },
                            onObjectRotate = {
                                mouseContextMenu = null
                                runCmd("arrange.rotate", JSONObject().put("direction", "right"))
                            },
                        )
                    }
                }
            }
        }

        // Instant in-window bottom sheet overlay (zero Dialog Window creation, zero IME focus thrashing!)
        if (activeSheet != ActiveSheet.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { activeSheet = ActiveSheet.NONE },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { /* consume tap inside sheet */ },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .padding(top = 10.dp, bottom = 4.dp)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                        when (activeSheet) {
                            ActiveSheet.FONT_FAMILY -> FontPickerSheet(
                                currentFont = effFontName,
                                catalog = fontCatalog,
                                onSelect = { family ->
                                    updateOptimisticFmt { it.copy(fontName = family) }
                                    activeSheet = ActiveSheet.NONE
                                    runCmd("format.font", JSONObject().put("name", family))
                                },
                                onImportFont = {
                                    activeSheet = ActiveSheet.NONE
                                    onImportFont()
                                },
                                onClose = { activeSheet = ActiveSheet.NONE },
                            )
                            ActiveSheet.FONT_SIZE -> FontSizePickerSheet(
                                currentSize = effFontSize ?: 16f,
                                onSelect = { size ->
                                    updateOptimisticFmt { it.copy(fontSize = size) }
                                    activeSheet = ActiveSheet.NONE
                                    runCmd("format.size", JSONObject().put("size", size.toDouble()))
                                },
                            )
                            ActiveSheet.TEXT_COLOR -> TextColorPickerSheet(
                                currentHex = effColorHex,
                                onSelect = { hex ->
                                    updateOptimisticFmt { it.copy(textColorHex = hex) }
                                    activeSheet = ActiveSheet.NONE
                                    runCmd("format.color", JSONObject().put("color", hex))
                                },
                            )
                            ActiveSheet.ALIGNMENT -> AlignmentPickerSheet(
                                currentAlign = effAlign,
                                onSelect = { alignKey, cmd ->
                                    updateOptimisticFmt { it.copy(align = alignKey) }
                                    activeSheet = ActiveSheet.NONE
                                    runCmd(cmd)
                                },
                            )
                            ActiveSheet.LINE_SPACING -> LineSpacingPickerSheet(
                                currentSpacing = effSpacing,
                                onSelect = { spacingVal, cmd ->
                                    updateOptimisticFmt { it.copy(lineSpacing = spacingVal) }
                                    activeSheet = ActiveSheet.NONE
                                    runCmd(cmd)
                                },
                            )
                            ActiveSheet.NUMBERING -> NumberingPickerSheet(
                                onSelect = { kind ->
                                    activeSheet = ActiveSheet.NONE
                                    runCmd("para.numbering", JSONObject().put("kind", kind))
                                },
                                onTurnOff = {
                                    activeSheet = ActiveSheet.NONE
                                    runCmd("para.numbering", JSONObject().put("off", true))
                                },
                            )
                            ActiveSheet.OBJECT_SIZE -> {
                                val obj = state.selectedObject
                                if (obj != null) {
                                    val pSize = state.pages.getOrNull(obj.page.toInt())
                                    val pW = pSize?.widthPt ?: 595f
                                    val pH = pSize?.heightPt ?: 842f
                                    ObjectSizePickerSheet(
                                        obj = obj,
                                        pageWidthPt = pW,
                                        pageHeightPt = pH,
                                        onScaleRelative = { factor ->
                                            val next = computeScaledObjectBounds(obj, pW, pH, factor)
                                            dispatchSessionOp(forceImeRestart = false) {
                                                session.resizeSelectedObject(
                                                    next.width,
                                                    next.height,
                                                    if (obj.isFloating) next.x else null,
                                                    if (obj.isFloating) next.y else null,
                                                    if (obj.isFloating) obj.page else null,
                                                    true,
                                                )
                                            }
                                        },
                                        onSelectPageWidthFraction = { fraction ->
                                            activeSheet = ActiveSheet.NONE
                                            val next = computePageWidthObjectBounds(obj, pW, pH, fraction)
                                            dispatchSessionOp(forceImeRestart = false) {
                                                session.resizeSelectedObject(
                                                    next.width,
                                                    next.height,
                                                    if (obj.isFloating) next.x else null,
                                                    if (obj.isFloating) next.y else null,
                                                    if (obj.isFloating) obj.page else null,
                                                    true,
                                                )
                                            }
                                        },
                                        onRotate = { dir ->
                                            runCmd("arrange.rotate", JSONObject().put("direction", dir))
                                        },
                                        onResetPicture = {
                                            activeSheet = ActiveSheet.NONE
                                            runCmd("picture.reset")
                                        },
                                    )
                                } else {
                                    activeSheet = ActiveSheet.NONE
                                }
                            }
                            ActiveSheet.OBJECT_WRAP -> {
                                val obj = state.selectedObject
                                if (obj != null) {
                                    ObjectWrapPickerSheet(
                                        currentWrap = obj.wrap,
                                        onSelect = { wrapKey ->
                                            activeSheet = ActiveSheet.NONE
                                            runCmd("arrange.wrap", JSONObject().put("wrap", wrapKey))
                                        },
                                    )
                                } else {
                                    activeSheet = ActiveSheet.NONE
                                }
                            }
                            ActiveSheet.NONE -> {}
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("มีการแก้ไขที่ยังไม่ได้บันทึก") },
            text = { Text("ต้องการบันทึกเอกสาร \"$documentTitle\" ก่อนออกหรือไม่?") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    flushThenRun {
                        onSave()
                        onBackHome()
                    }
                }) {
                    Text("บันทึก")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showDiscardDialog = false; onBackHome() }) {
                        Text("ไม่บันทึก", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text("ยกเลิก")
                    }
                }
            },
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("ข้อมูลเอกสาร") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ชื่อไฟล์: $documentTitle")
                    Text("จำนวนหน้า: ${state.pageCount} หน้า")
                    Text("จำนวนคำ: $displayedWordCount คำ")
                    Text("ฟอนต์ปัจจุบัน: $effFontName${effFontSize?.let { " (${it.toInt()} pt)" } ?: ""}")
                    Text("จัดย่อหน้า: ${alignThaiLabel(effAlign)}")
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("ปิด") }
            },
        )
    }
}

@Composable
private fun SelectionHandleDot(
    isStartHandle: Boolean,
    xPx: Float,
    yPx: Float,
    lineHeightPx: Float,
    pageIdx: Int,
    allPageCoords: Map<Int, LayoutCoordinates>,
    displayScale: Float,
    onDragStart: () -> Unit,
    onDragToPage: (targetPageIdx: Int, xPt: Float, yPt: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentLineHeightPx by rememberUpdatedState(lineHeightPx)
    val currentPageIdx by rememberUpdatedState(pageIdx)
    val currentDisplayScale by rememberUpdatedState(displayScale)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragToPage by rememberUpdatedState(onDragToPage)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - 22.dp.toPx()).roundToInt(), (yPx - 6.dp.toPx()).roundToInt()) }
            .size(44.dp)
            .onGloballyPositioned { handleCoords = it }
            .pointerInput(isStartHandle) {
                detectDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { change, _ ->
                        change.consume()
                        val hc = handleCoords ?: return@detectDragGestures
                        if (!hc.isAttached) return@detectDragGestures
                        val aimInHandle = Offset(change.position.x, change.position.y - currentLineHeightPx * 0.7f)
                        var bestPage = currentPageIdx
                        var bestLocal = Offset.Zero
                        var bestDist = Float.MAX_VALUE
                        var foundPage = false

                        for ((pIdx, pCoords) in allPageCoords) {
                            if (!pCoords.isAttached) continue
                            val local = pCoords.localPositionOf(hc, aimInHandle)
                            val pw = pCoords.size.width.toFloat()
                            val ph = pCoords.size.height.toFloat()
                            val dxOut = when {
                                local.x < 0f -> -local.x
                                local.x > pw -> local.x - pw
                                else -> 0f
                            }
                            val dyOut = when {
                                local.y < 0f -> -local.y
                                local.y > ph -> local.y - ph
                                else -> 0f
                            }
                            val dist = dxOut + dyOut * 2f
                            if (dist < bestDist) {
                                bestDist = dist
                                bestPage = pIdx
                                bestLocal = local
                                foundPage = true
                            }
                        }

                        if (!foundPage) return@detectDragGestures
                        val pc = allPageCoords[bestPage] ?: return@detectDragGestures
                        val scale = currentDisplayScale.coerceAtLeast(0.1f)
                        val xPt = bestLocal.x.coerceIn(0f, pc.size.width.toFloat()) / scale
                        val yPt = bestLocal.y.coerceIn(0f, pc.size.height.toFloat()) / scale
                        currentOnDragToPage(bestPage, xPt, yPt)
                    },
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(20.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(KhianKrubColors.CaretBlue)
                .border(2.5.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun ReaderBottomBar(
    currentPage: Int,
    pageCount: Int,
    userZoom: Float,
    darkPage: Boolean,
    onExitViewOnly: () -> Unit,
    onToggleFind: () -> Unit,
    onToggleDarkPage: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onZoomIn: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = KhianKrubColors.BandNavy,
                modifier = Modifier
                    .height(34.dp)
                    .clickable(onClick = onExitViewOnly),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("แก้ไข", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
            Text(
                text = "หน้า $currentPage/$pageCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            FmtIconBtn(Icons.Default.Search, "ค้นหา", false, onToggleFind)
            FmtIconBtn(Icons.Default.DarkMode, "โหมดมืด", darkPage, onToggleDarkPage)
            FmtIconBtn(Icons.Default.ZoomOut, "ย่อ", false, onZoomOut)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .height(32.dp)
                    .clickable(onClick = onZoomReset),
            ) {
                Box(modifier = Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text("${(userZoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                }
            }
            FmtIconBtn(Icons.Default.ZoomIn, "ขยาย", false, onZoomIn)
        }
    }
}

@Composable
private fun SoftKeyboardToggleIconBtn(onToggle: (Boolean) -> Unit) {
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    IconButton(onClick = { onToggle(imeOpen) }, modifier = Modifier.size(38.dp)) {
        Icon(
            imageVector = if (imeOpen) Icons.Default.KeyboardHide else Icons.Default.Keyboard,
            contentDescription = if (imeOpen) "ซ่อนคีย์บอร์ดบนจอ" else "แสดงคีย์บอร์ดบนจอ",
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun FormattingBottomBar(
    fontName: String,
    fontSize: Float?,
    bold: Boolean,
    italic: Boolean,
    underline: Boolean,
    strike: Boolean,
    align: String,
    isBulleted: Boolean,
    isNumbered: Boolean,
    userZoom: Float,
    externalKeyboardMode: Boolean,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onZoomIn: () -> Unit,
    onToggleSoftKeyboard: (isCurrentlyImeOpen: Boolean) -> Unit,
    onToggleExternalKeyboard: () -> Unit,
    onOpenFontSheet: () -> Unit,
    onOpenSizeSheet: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrike: () -> Unit,
    onOpenColorSheet: () -> Unit,
    onOpenAlignSheet: () -> Unit,
    onToggleThaiDistribute: () -> Unit,
    onToggleBullets: () -> Unit,
    onOpenNumberingSheet: () -> Unit,
    onIndent: () -> Unit,
    onOutdent: () -> Unit,
    onOpenLineSpacingSheet: () -> Unit,
    onInsertPicture: () -> Unit,
    onPageBreak: () -> Unit,
    onToggleThaiDigits: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SoftKeyboardToggleIconBtn(onToggle = onToggleSoftKeyboard)

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (externalKeyboardMode) KhianKrubColors.BandNavy else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onToggleExternalKeyboard),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardHide,
                    contentDescription = null,
                    tint = if (externalKeyboardMode) KhianKrubColors.BandGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "คีย์บอร์ดนอก",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (externalKeyboardMode) FontWeight.Bold else FontWeight.Normal,
                    color = if (externalKeyboardMode) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onOpenFontSheet),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fontName,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onOpenSizeSheet),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val txt = if (fontSize == null) "ขนาด" else if (fontSize % 1f == 0f) "${fontSize.toInt()}" else "$fontSize"
                Text(text = txt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        FmtIconBtn(Icons.Default.FormatBold, "ตัวหนา", bold, onToggleBold)
        FmtIconBtn(Icons.Default.FormatItalic, "ตัวเอียง", italic, onToggleItalic)
        FmtIconBtn(Icons.Default.FormatUnderlined, "ขีดเส้นใต้", underline, onToggleUnderline)
        FmtIconBtn(Icons.Default.FormatStrikethrough, "ขีดฆ่า", strike, onToggleStrike)
        FmtIconBtn(Icons.Default.FormatColorText, "สีตัวอักษร", false, onOpenColorSheet)

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (align == "thaiDistribute") KhianKrubColors.BandGold.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onToggleThaiDistribute),
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "กระจายไทย",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (align == "thaiDistribute") FontWeight.Bold else FontWeight.Normal,
                    color = if (align == "thaiDistribute") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        val alignIcon = when (align) {
            "center" -> Icons.Default.FormatAlignCenter
            "right" -> Icons.AutoMirrored.Filled.FormatAlignRight
            "justify", "distribute", "thaiDistribute" -> Icons.Default.FormatAlignJustify
            else -> Icons.AutoMirrored.Filled.FormatAlignLeft
        }
        FmtIconBtn(alignIcon, "การจัดแนว", false, onOpenAlignSheet)
        FmtIconBtn(Icons.AutoMirrored.Filled.FormatListBulleted, "หัวข้อย่อย", isBulleted, onToggleBullets)
        FmtIconBtn(Icons.Default.FormatListNumbered, "เลขลำดับ", isNumbered, onOpenNumberingSheet)
        FmtIconBtn(Icons.AutoMirrored.Filled.FormatIndentIncrease, "เพิ่มการเยื้อง", false, onIndent)
        FmtIconBtn(Icons.AutoMirrored.Filled.FormatIndentDecrease, "ลดการเยื้อง", false, onOutdent)
        FmtIconBtn(Icons.Default.FormatLineSpacing, "ระยะห่างบรรทัด", false, onOpenLineSpacingSheet)

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onToggleThaiDigits),
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text("๑๒๓", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        FmtIconBtn(Icons.Default.Image, "แทรกรูป", false, onInsertPicture)

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .height(36.dp)
                .clickable(onClick = onPageBreak),
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text("ขึ้นหน้าใหม่", style = MaterialTheme.typography.labelMedium)
            }
        }

        FmtIconBtn(Icons.Default.ZoomOut, "ย่อ", false, onZoomOut)
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Transparent,
            modifier = Modifier
                .height(32.dp)
                .clickable(onClick = onZoomReset),
        ) {
            Box(modifier = Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                Text("${(userZoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            }
        }
        FmtIconBtn(Icons.Default.ZoomIn, "ขยาย", false, onZoomIn)
    }
}

@Composable
private fun FmtIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        modifier = Modifier.size(36.dp),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FindReplaceBar(
    readOnly: Boolean,
    onFind: (String, Boolean) -> Unit,
    onReplaceAll: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var replaceWith by remember { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("ค้นหาคำ…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onFind(query, false) }) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "ก่อนหน้า")
                }
                IconButton(onClick = { onFind(query, true) }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "ถัดไป")
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "ปิด")
                }
            }
            if (!readOnly) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = replaceWith,
                        onValueChange = { replaceWith = it },
                        placeholder = { Text("แทนที่ด้วย…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { if (query.isNotEmpty()) onReplaceAll(query, replaceWith) }) {
                        Text("แทนที่ทั้งหมด")
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPickerSheet(
    currentFont: String,
    catalog: List<FontCatalogEntry>,
    onSelect: (String) -> Unit,
    onImportFont: () -> Unit,
    onClose: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(catalog, filter) {
        if (filter.isBlank()) catalog
        else catalog.filter { it.family.contains(filter, ignoreCase = true) || it.description.contains(filter, ignoreCase = true) }
    }
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("เลือกฟอนต์", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onImportFont) {
                    Icon(Icons.Default.FontDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("เพิ่มฟอนต์…")
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "ปิด", modifier = Modifier.size(18.dp))
                }
            }
        }
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("ค้นหาชื่อฟอนต์…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
            items(filtered, key = { it.family }) { entry ->
                val selected = entry.family.equals(currentFont, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelect(entry.family) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.family,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 16.sp,
                        )
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected) {
                        Text("✓", color = accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FontSizePickerSheet(currentSize: Float, onSelect: (Float) -> Unit) {
    val sizes = listOf(8f, 9f, 10f, 11f, 12f, 14f, 16f, 18f, 20f, 22f, 24f, 28f, 36f, 48f, 72f)
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("ขนาดตัวอักษร (pt)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 250.dp)) {
            items(sizes) { sz ->
                val selected = abs(sz - currentSize) < 0.25f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelect(sz) }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${sz.toInt()} pt", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    if (selected) Text("✓", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TextColorPickerSheet(currentHex: String, onSelect: (String) -> Unit) {
    val colors = listOf(
        "auto" to ("อัตโนมัติ (ดำ/ขาวตามโหมด)" to Color.Black),
        "1E3A8A" to ("น้ำเงินเข้ม" to Color(0xFF1E3A8A)),
        "2563EB" to ("น้ำเงิน" to Color(0xFF2563EB)),
        "DC2626" to ("แดง" to Color(0xFFDC2626)),
        "16A34A" to ("เขียว" to Color(0xFF16A34A)),
        "D97706" to ("ส้ม/ทอง" to Color(0xFFD97706)),
        "7C3AED" to ("ม่วง" to Color(0xFF7C3AED)),
        "4B5563" to ("เทาเข้ม" to Color(0xFF4B5563)),
    )
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .heightIn(max = 300.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("สีตัวอักษร", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for ((code, info) in colors) {
            val (label, swatch) = info
            val selected = currentHex.equals(code, ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(code) }
                    .padding(vertical = 9.dp, horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(1.dp, Color.Gray, CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Text(label, modifier = Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                if (selected) {
                    Text("✓", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AlignmentPickerSheet(currentAlign: String, onSelect: (alignKey: String, cmd: String) -> Unit) {
    val options = listOf(
        Triple("left", "จัดชิดซ้าย", "para.alignLeft"),
        Triple("center", "จัดกึ่งกลาง", "para.alignCenter"),
        Triple("right", "จัดชิดขวา", "para.alignRight"),
        Triple("justify", "จัดชิดขอบ (Justify)", "para.justify"),
        Triple("thaiDistribute", "กระจายแบบไทย (Thai Distributed)", "para.thaiDistribute"),
    )
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("การจัดแนวย่อหน้า", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for ((key, label, cmd) in options) {
            val selected = currentAlign == key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(key, cmd) }
                    .padding(vertical = 11.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                if (selected) Text("✓", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LineSpacingPickerSheet(currentSpacing: Float, onSelect: (spacingVal: Float, cmd: String) -> Unit) {
    val items = listOf(
        Triple(1.0f, "1.0 เท่า (เดี่ยว)", "para.single"),
        Triple(1.5f, "1.5 เท่า", "para.oneAndHalf"),
        Triple(2.0f, "2.0 เท่า (คู่)", "para.double"),
    )
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("ระยะห่างบรรทัด", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for ((valF, label, cmd) in items) {
            val active = abs(currentSpacing - valF) < 0.05f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(valF, cmd) }
                    .padding(vertical = 11.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                if (active) Text("✓", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NumberingPickerSheet(onSelect: (String) -> Unit, onTurnOff: () -> Unit) {
    val items = listOf(
        "numbered" to "ตัวเลขสากล (1. 2. 3.)",
        "thaiNumbers" to "ตัวเลขไทย (๑. ๒. ๓.)",
        "thaiLetters" to "พยัญชนะไทย (ก. ข. ค.)",
        "thaiCounting" to "คำนับไทย (หนึ่ง สอง สาม)",
        "lowerLetter" to "ตัวอักษรอังกฤษ (a) b) c))",
    )
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("ลำดับเลข", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for ((kind, label) in items) {
            Text(
                text = label,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(kind) }
                    .padding(vertical = 11.dp, horizontal = 10.dp),
            )
        }
        TextButton(onClick = onTurnOff) {
            Text("ปิดลำดับเลข", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun alignThaiLabel(align: String): String = when (align) {
    "center" -> "กึ่งกลาง"
    "right" -> "ชิดขวา"
    "justify" -> "ชิดขอบ"
    "distribute" -> "กระจาย"
    "thaiDistribute" -> "กระจายแบบไทย"
    else -> "ชิดซ้าย"
}

private enum class ObjectHandle(val isCorner: Boolean) {
    TOP_LEFT(true),
    TOP_RIGHT(true),
    BOTTOM_LEFT(true),
    BOTTOM_RIGHT(true),
    TOP(false),
    BOTTOM(false),
    LEFT(false),
    RIGHT(false),
    MOVE(false),
}

private data class ObjectLiveRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

private fun formatPtCm(pt: Float): String =
    String.format(Locale.US, "%.1f", (pt * 2.54f / 72f).coerceAtLeast(0f))

private fun computeScaledObjectBounds(
    obj: SelectedObjectInfo,
    pageWidthPt: Float,
    pageHeightPt: Float,
    scaleFactor: Float,
): ObjectLiveRect {
    val startW = obj.width.coerceAtLeast(12f)
    val startH = obj.height.coerceAtLeast(12f)
    val minSide = 24f
    val maxW = (pageWidthPt - 24f).coerceAtLeast(minSide)
    val maxH = (pageHeightPt - 24f).coerceAtLeast(minSide)
    val minScale = max(minSide / startW, minSide / startH)
    val maxScale = minOf(maxW / startW, maxH / startH).coerceAtLeast(minScale)
    val clamped = scaleFactor.coerceIn(minScale, maxScale)
    val newW = startW * clamped
    val newH = startH * clamped
    val newX = obj.x.coerceIn(0f, (pageWidthPt - newW).coerceAtLeast(0f))
    val newY = obj.y.coerceIn(0f, (pageHeightPt - newH).coerceAtLeast(0f))
    return ObjectLiveRect(newX, newY, newW, newH)
}

private fun computePageWidthObjectBounds(
    obj: SelectedObjectInfo,
    pageWidthPt: Float,
    pageHeightPt: Float,
    pageWidthFraction: Float,
): ObjectLiveRect {
    val startW = obj.width.coerceAtLeast(12f)
    val startH = obj.height.coerceAtLeast(12f)
    val aspect = (startW / startH).coerceIn(0.05f, 20f)
    val usableW = (pageWidthPt - 144f).coerceAtLeast(pageWidthPt * 0.72f)
    var newW = (usableW * pageWidthFraction).coerceIn(24f, (pageWidthPt - 24f).coerceAtLeast(24f))
    var newH = newW / aspect
    val maxH = (pageHeightPt - 96f).coerceAtLeast(36f)
    if (newH > maxH) {
        newH = maxH
        newW = (newH * aspect).coerceIn(24f, (pageWidthPt - 24f).coerceAtLeast(24f))
    }
    val newX = obj.x.coerceIn(0f, (pageWidthPt - newW).coerceAtLeast(0f))
    val newY = obj.y.coerceIn(0f, (pageHeightPt - newH).coerceAtLeast(0f))
    return ObjectLiveRect(newX, newY, newW, newH)
}

private fun computeResizedObjectRect(
    start: ObjectLiveRect,
    handle: ObjectHandle,
    dxPt: Float,
    dyPt: Float,
    pageWidthPt: Float,
    pageHeightPt: Float,
    isFloating: Boolean,
): ObjectLiveRect {
    val startW = start.width.coerceAtLeast(12f)
    val startH = start.height.coerceAtLeast(12f)
    val minSide = 24f
    val maxW = (pageWidthPt - 16f).coerceAtLeast(minSide)
    val maxH = (pageHeightPt - 16f).coerceAtLeast(minSide)

    if (handle == ObjectHandle.MOVE) {
        val nx = (start.x + dxPt).coerceIn(0f, (pageWidthPt - startW).coerceAtLeast(0f))
        val ny = (start.y + dyPt).coerceIn(0f, (pageHeightPt - startH).coerceAtLeast(0f))
        return ObjectLiveRect(nx, ny, startW, startH)
    }

    if (handle.isCorner) {
        val signX = if (handle == ObjectHandle.TOP_RIGHT || handle == ObjectHandle.BOTTOM_RIGHT) 1f else -1f
        val signY = if (handle == ObjectHandle.BOTTOM_LEFT || handle == ObjectHandle.BOTTOM_RIGHT) 1f else -1f
        val scaleX = (startW + signX * dxPt) / startW
        val scaleY = (startH + signY * dyPt) / startH
        val rawScale = if (abs(scaleX - 1f) >= abs(scaleY - 1f)) scaleX else scaleY
        val minScale = max(minSide / startW, minSide / startH)
        val maxScale = minOf(maxW / startW, maxH / startH).coerceAtLeast(minScale)
        val clamped = rawScale.coerceIn(minScale, maxScale)
        val newW = startW * clamped
        val newH = startH * clamped
        var newX = if (signX < 0f) start.x + startW - newW else start.x
        var newY = if (signY < 0f) start.y + startH - newH else start.y
        if (isFloating) {
            newX = newX.coerceIn(0f, (pageWidthPt - newW).coerceAtLeast(0f))
            newY = newY.coerceIn(0f, (pageHeightPt - newH).coerceAtLeast(0f))
        }
        return ObjectLiveRect(newX, newY, newW, newH)
    }

    var newX = start.x
    var newY = start.y
    var newW = startW
    var newH = startH
    when (handle) {
        ObjectHandle.RIGHT -> {
            newW = (startW + dxPt).coerceIn(minSide, maxW)
        }
        ObjectHandle.LEFT -> {
            newW = (startW - dxPt).coerceIn(minSide, maxW)
            newX = start.x + startW - newW
        }
        ObjectHandle.BOTTOM -> {
            newH = (startH + dyPt).coerceIn(minSide, maxH)
        }
        ObjectHandle.TOP -> {
            newH = (startH - dyPt).coerceIn(minSide, maxH)
            newY = start.y + startH - newH
        }
        else -> {}
    }
    if (isFloating) {
        newX = newX.coerceIn(0f, (pageWidthPt - newW).coerceAtLeast(0f))
        newY = newY.coerceIn(0f, (pageHeightPt - newH).coerceAtLeast(0f))
    }
    return ObjectLiveRect(newX, newY, newW, newH)
}

@Composable
private fun SelectedObjectOverlay(
    obj: SelectedObjectInfo,
    stateRev: Long,
    pageWidthPt: Float,
    pageHeightPt: Float,
    displayScale: Float,
    darkPage: Boolean,
    pageCoordsProvider: () -> LayoutCoordinates?,
    onCommitBounds: (widthPt: Float, heightPt: Float, xPt: Float?, yPt: Float?, lockAspect: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    var dragRect by remember(obj.page) { mutableStateOf<ObjectLiveRect?>(null) }
    var dragHandle by remember(obj.page) { mutableStateOf<ObjectHandle?>(null) }
    var dragStartRect by remember(obj.page) { mutableStateOf<ObjectLiveRect?>(null) }
    var pendingCommitRev by remember(obj.page) { mutableStateOf<Long?>(null) }

    LaunchedEffect(stateRev, obj.x, obj.y, obj.width, obj.height) {
        val pending = pendingCommitRev
        if (pending != null && stateRev != pending) {
            dragRect = null
            dragHandle = null
            dragStartRect = null
            pendingCommitRev = null
        }
    }

    LaunchedEffect(pendingCommitRev) {
        if (pendingCommitRev != null) {
            delay(650L)
            dragRect = null
            dragHandle = null
            dragStartRect = null
            pendingCommitRev = null
        }
    }

    val baseRect = ObjectLiveRect(
        x = obj.x,
        y = obj.y,
        width = obj.width.coerceAtLeast(12f),
        height = obj.height.coerceAtLeast(12f),
    )
    val activeRect = dragRect ?: baseRect
    val pageWpx = pageWidthPt * displayScale
    val pageHpx = pageHeightPt * displayScale
    val leftPx = activeRect.x * displayScale
    val topPx = activeRect.y * displayScale
    val widthPx = activeRect.width * displayScale
    val heightPx = activeRect.height * displayScale
    val frameColor = if (darkPage) Color(0xFF60A5FA) else KhianKrubColors.CaretBlue

    // 1. Interior move zone (ONLY for floating objects so inline images never block scrolling)
    if (obj.isFloating) {
        var interiorCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val curActiveRect by rememberUpdatedState(activeRect)
        val curScale by rememberUpdatedState(displayScale)
        val curPageW by rememberUpdatedState(pageWidthPt)
        val curPageH by rememberUpdatedState(pageHeightPt)
        val curPageCoordsProvider by rememberUpdatedState(pageCoordsProvider)
        val curStateRev by rememberUpdatedState(stateRev)
        val curOnCommit by rememberUpdatedState(onCommitBounds)

        Box(
            modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .size(
                    width = with(density) { widthPx.coerceAtLeast(24f).toDp() },
                    height = with(density) { heightPx.coerceAtLeast(24f).toDp() },
                )
                .onGloballyPositioned { interiorCoords = it }
                .pointerInput(obj.page, obj.isFloating) {
                    val slopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                        val pCoords = curPageCoordsProvider() ?: return@awaitEachGesture
                        val iCoords = interiorCoords ?: return@awaitEachGesture
                        if (!pCoords.isAttached || !iCoords.isAttached) return@awaitEachGesture
                        down.consume()

                        val startPagePx = pCoords.localPositionOf(iCoords, down.position)
                        val startRect = curActiveRect
                        var moved = false
                        var latestRect = startRect

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (event.changes.count { it.pressed } >= 2 || change.isConsumed) {
                                if (moved) {
                                    dragRect = null
                                    dragHandle = null
                                    dragStartRect = null
                                }
                                break
                            }
                            if (!change.pressed) {
                                if (moved) {
                                    pendingCommitRev = curStateRev
                                    dragRect = latestRect
                                    curOnCommit(latestRect.width, latestRect.height, latestRect.x, latestRect.y, true)
                                }
                                break
                            }
                            change.consume()
                            val liveP = curPageCoordsProvider()
                            val liveI = interiorCoords
                            if (liveP == null || liveI == null || !liveP.isAttached || !liveI.isAttached) continue
                            val curPagePx = liveP.localPositionOf(liveI, change.position)
                            val deltaPx = curPagePx - startPagePx
                            if (!moved && deltaPx.getDistance() >= slopPx) {
                                moved = true
                                dragHandle = ObjectHandle.MOVE
                                dragStartRect = startRect
                                pendingCommitRev = null
                            }
                            if (moved) {
                                val scale = curScale.coerceAtLeast(0.1f)
                                latestRect = computeResizedObjectRect(
                                    start = startRect,
                                    handle = ObjectHandle.MOVE,
                                    dxPt = deltaPx.x / scale,
                                    dyPt = deltaPx.y / scale,
                                    pageWidthPt = curPageW,
                                    pageHeightPt = curPageH,
                                    isFloating = true,
                                )
                                dragRect = latestRect
                            }
                        }
                    }
                },
        )
    }

    // 2. Crisp selection border & live drag preview canvas (never steals touches)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val isDragging = dragRect != null && pendingCommitRev == null
        val ghost = dragStartRect
        if (isDragging && ghost != null) {
            drawRect(
                color = frameColor.copy(alpha = 0.28f),
                topLeft = Offset(ghost.x * displayScale, ghost.y * displayScale),
                size = Size(ghost.width * displayScale, ghost.height * displayScale),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawRect(
                color = frameColor.copy(alpha = 0.12f),
                topLeft = Offset(leftPx, topPx),
                size = Size(widthPx, heightPx),
            )
        }
        drawRect(
            color = frameColor,
            topLeft = Offset(leftPx, topPx),
            size = Size(widthPx, heightPx),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = if (isDragging) {
                    PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()), 0f)
                } else {
                    null
                },
            ),
        )
    }

    // 3. Live dimension badge while dragging
    if (dragRect != null && pendingCommitRev == null) {
        val refW = (dragStartRect?.width ?: baseRect.width).coerceAtLeast(1f)
        val pct = ((activeRect.width / refW) * 100f).roundToInt().coerceAtLeast(1)
        val badgeText = if (dragHandle == ObjectHandle.MOVE) {
            "ตำแหน่ง ${formatPtCm(activeRect.x)}, ${formatPtCm(activeRect.y)} ซม."
        } else {
            "${formatPtCm(activeRect.width)} × ${formatPtCm(activeRect.height)} ซม. · $pct%"
        }
        val badgeYpx = with(density) {
            val above = topPx - 36.dp.toPx()
            if (above >= 4.dp.toPx()) above else (topPx + 8.dp.toPx()).coerceAtMost((pageHpx - 32.dp.toPx()).coerceAtLeast(0f))
        }
        val badgeXpx = with(density) {
            (leftPx + widthPx / 2f - 78.dp.toPx()).coerceIn(6.dp.toPx(), (pageWpx - 162.dp.toPx()).coerceAtLeast(6.dp.toPx()))
        }
        Surface(
            color = KhianKrubColors.BandNavyDark.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.offset { IntOffset(badgeXpx.roundToInt(), badgeYpx.roundToInt()) },
        ) {
            Text(
                text = badgeText,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }

    // 4. Draggable resize handles (4 proportional corners + 4 edge midpoints when side >= 84dp)
    if (obj.canResize) {
        val edgeThresholdPx = with(density) { 84.dp.toPx() }
        val handleSpecs = buildList {
            add(Triple(ObjectHandle.TOP_LEFT, leftPx, topPx))
            add(Triple(ObjectHandle.TOP_RIGHT, leftPx + widthPx, topPx))
            add(Triple(ObjectHandle.BOTTOM_LEFT, leftPx, topPx + heightPx))
            add(Triple(ObjectHandle.BOTTOM_RIGHT, leftPx + widthPx, topPx + heightPx))
            if (widthPx >= edgeThresholdPx) {
                add(Triple(ObjectHandle.TOP, leftPx + widthPx / 2f, topPx))
                add(Triple(ObjectHandle.BOTTOM, leftPx + widthPx / 2f, topPx + heightPx))
            }
            if (heightPx >= edgeThresholdPx) {
                add(Triple(ObjectHandle.LEFT, leftPx, topPx + heightPx / 2f))
                add(Triple(ObjectHandle.RIGHT, leftPx + widthPx, topPx + heightPx / 2f))
            }
        }

        for ((handle, hxRaw, hyRaw) in handleSpecs) {
            val hx = hxRaw.coerceIn(0f, pageWpx)
            val hy = hyRaw.coerceIn(0f, pageHpx)
            ObjectResizeHandle(
                handle = handle,
                centerXPx = hx,
                centerYPx = hy,
                frameColor = frameColor,
                baseRect = activeRect,
                pageWidthPt = pageWidthPt,
                pageHeightPt = pageHeightPt,
                displayScale = displayScale,
                isFloating = obj.isFloating,
                pageCoordsProvider = pageCoordsProvider,
                onDragStart = { h, startR ->
                    pendingCommitRev = null
                    dragHandle = h
                    dragStartRect = startR
                    dragRect = startR
                },
                onDragUpdate = { nextR ->
                    dragRect = nextR
                },
                onDragCommit = { finalR, lockAspect ->
                    pendingCommitRev = stateRev
                    dragRect = finalR
                    onCommitBounds(
                        finalR.width,
                        finalR.height,
                        if (obj.isFloating) finalR.x else null,
                        if (obj.isFloating) finalR.y else null,
                        lockAspect,
                    )
                },
                onDragCancel = {
                    pendingCommitRev = null
                    dragRect = null
                    dragHandle = null
                    dragStartRect = null
                },
            )
        }
    }
}

@Composable
private fun ObjectResizeHandle(
    handle: ObjectHandle,
    centerXPx: Float,
    centerYPx: Float,
    frameColor: Color,
    baseRect: ObjectLiveRect,
    pageWidthPt: Float,
    pageHeightPt: Float,
    displayScale: Float,
    isFloating: Boolean,
    pageCoordsProvider: () -> LayoutCoordinates?,
    onDragStart: (ObjectHandle, ObjectLiveRect) -> Unit,
    onDragUpdate: (ObjectLiveRect) -> Unit,
    onDragCommit: (ObjectLiveRect, Boolean) -> Unit,
    onDragCancel: () -> Unit,
) {
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val curBaseRect by rememberUpdatedState(baseRect)
    val curPageW by rememberUpdatedState(pageWidthPt)
    val curPageH by rememberUpdatedState(pageHeightPt)
    val curScale by rememberUpdatedState(displayScale)
    val curIsFloating by rememberUpdatedState(isFloating)
    val curPageCoordsProvider by rememberUpdatedState(pageCoordsProvider)
    val curOnStart by rememberUpdatedState(onDragStart)
    val curOnUpdate by rememberUpdatedState(onDragUpdate)
    val curOnCommit by rememberUpdatedState(onDragCommit)
    val curOnCancel by rememberUpdatedState(onDragCancel)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((centerXPx - 22.dp.toPx()).roundToInt(), (centerYPx - 22.dp.toPx()).roundToInt()) }
            .size(44.dp)
            .onGloballyPositioned { handleCoords = it }
            .pointerInput(handle) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pCoords = curPageCoordsProvider() ?: return@awaitEachGesture
                    val hCoords = handleCoords ?: return@awaitEachGesture
                    if (!pCoords.isAttached || !hCoords.isAttached) return@awaitEachGesture
                    down.consume()

                    val startPagePx = pCoords.localPositionOf(hCoords, down.position)
                    val startRect = curBaseRect
                    var moved = false
                    var latestRect = startRect

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.changes.count { it.pressed } >= 2 || change.isConsumed) {
                            if (moved) curOnCancel()
                            break
                        }
                        if (!change.pressed) {
                            if (moved) {
                                curOnCommit(latestRect, handle.isCorner)
                            } else {
                                curOnCancel()
                            }
                            break
                        }
                        change.consume()
                        val liveP = curPageCoordsProvider()
                        val liveH = handleCoords
                        if (liveP == null || liveH == null || !liveP.isAttached || !liveH.isAttached) continue
                        val curPagePx = liveP.localPositionOf(liveH, change.position)
                        val deltaPx = curPagePx - startPagePx
                        if (!moved && deltaPx.getDistance() >= 2f) {
                            moved = true
                            curOnStart(handle, startRect)
                        }
                        if (moved) {
                            val scale = curScale.coerceAtLeast(0.1f)
                            latestRect = computeResizedObjectRect(
                                start = startRect,
                                handle = handle,
                                dxPt = deltaPx.x / scale,
                                dyPt = deltaPx.y / scale,
                                pageWidthPt = curPageW,
                                pageHeightPt = curPageH,
                                isFloating = curIsFloating,
                            )
                            curOnUpdate(latestRect)
                        }
                    }
                }
            },
    ) {
        when {
            handle.isCorner -> {
                Box(
                    modifier = Modifier
                        .size(15.dp)
                        .shadow(3.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.5.dp, frameColor, CircleShape),
                )
            }
            handle == ObjectHandle.TOP || handle == ObjectHandle.BOTTOM -> {
                Box(
                    modifier = Modifier
                        .size(width = 22.dp, height = 8.dp)
                        .shadow(2.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .border(2.dp, frameColor, RoundedCornerShape(4.dp)),
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 22.dp)
                        .shadow(2.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .border(2.dp, frameColor, RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun ObjectSizePickerSheet(
    obj: SelectedObjectInfo,
    pageWidthPt: Float,
    pageHeightPt: Float,
    onScaleRelative: (Float) -> Unit,
    onSelectPageWidthFraction: (Float) -> Unit,
    onRotate: (String) -> Unit,
    onResetPicture: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val usableW = (pageWidthPt - 144f).coerceAtLeast(pageWidthPt * 0.72f)
    val widthPresets = listOf(
        0.25f to "เล็ก (25% ของหน้า)",
        0.50f to "กลาง (50% ของหน้า)",
        0.75f to "ใหญ่ (75% ของหน้า)",
        1.00f to "พอดีความกว้างกรอบหน้า (100%)",
    )
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("ปรับขนาดรูปภาพ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "ขนาดปัจจุบัน: ${formatPtCm(obj.width)} × ${formatPtCm(obj.height)} ซม. (${obj.width.roundToInt()} × ${obj.height.roundToInt()} pt)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                0.80f to "-20%",
                0.90f to "-10%",
                1.10f to "+10%",
                1.20f to "+20%",
            ).forEach { (factor, label) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onScaleRelative(factor) },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 10.dp),
                    ) {
                        Text(label, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("ขนาดเทียบกับหน้ากระดาษ (คงสัดส่วน)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        for ((fraction, label) in widthPresets) {
            val targetW = usableW * fraction
            val approxMatch = abs(obj.width - targetW) < 10f
            val preview = computePageWidthObjectBounds(obj, pageWidthPt, pageHeightPt, fraction)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (approxMatch) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectPageWidthFraction(fraction) }
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, fontWeight = if (approxMatch) FontWeight.Bold else FontWeight.Normal)
                Text(
                    "${formatPtCm(preview.width)} × ${formatPtCm(preview.height)} ซม.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (approxMatch) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "left" to "หมุนซ้าย 90°",
                "right" to "หมุนขวา 90°",
                "flipHorizontal" to "พลิกแนวนอน",
            ).forEach { (dir, label) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onRotate(dir) },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }

        if (obj.isPicture) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onResetPicture) {
                Text("รีเซ็ตกลับขนาดเดิมของรูป")
            }
        }
    }
}

@Composable
private fun ObjectWrapPickerSheet(
    currentWrap: String,
    onSelect: (String) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val options = listOf(
        Triple("inline", "อยู่ในบรรทัดเดียวกับข้อความ (Inline)", "รูปเลื่อนไปพร้อมข้อความ เหมาะกับรายงานและเอกสารวิชาการ"),
        Triple("square", "ตัดข้อความแบบสี่เหลี่ยม (Square)", "ข้อความไหลรอบกรอบรูป · ลากกลางรูปเพื่อย้ายอิสระได้"),
        Triple("tight", "ตัดข้อความแบบชิดรูป (Tight)", "ข้อความไหลชิดขอบรูป · ลากกลางรูปเพื่อย้ายอิสระได้"),
        Triple("topAndBottom", "ข้อความอยู่บนและล่าง (Top & Bottom)", "เว้นบรรทัดบน-ล่างรูป · ลากกลางรูปเพื่อย้ายอิสระได้"),
        Triple("behindText", "อยู่หลังข้อความ (Behind Text)", "วางรูปเป็นพื้นหลัง · ลากกลางรูปเพื่อย้ายอิสระได้"),
        Triple("inFrontOfText", "อยู่หน้าข้อความ (In Front of Text)", "วางรูปลอยทับข้อความ · ลากกลางรูปเพื่อย้ายอิสระได้"),
    )
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("การจัดวางรูปกับข้อความ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        for ((key, title, desc) in options) {
            val selected = currentWrap == key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(vertical = 9.dp, horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text("✓", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun mapPointerAcrossPages(
    sourceCoords: LayoutCoordinates?,
    localPos: Offset,
    fallbackPageIdx: Int,
    allPageCoords: Map<Int, LayoutCoordinates>,
    displayScale: Float,
): Triple<Int, Float, Float> {
    val scale = displayScale.coerceAtLeast(0.1f)
    if (sourceCoords == null || !sourceCoords.isAttached || allPageCoords.isEmpty()) {
        return Triple(fallbackPageIdx, (localPos.x / scale).coerceAtLeast(0f), (localPos.y / scale).coerceAtLeast(0f))
    }

    var bestPage = fallbackPageIdx
    var bestLocal = localPos
    var bestDist = Float.MAX_VALUE
    var found = false

    for ((pIdx, pCoords) in allPageCoords) {
        if (!pCoords.isAttached) continue
        val local = pCoords.localPositionOf(sourceCoords, localPos)
        val pw = pCoords.size.width.toFloat()
        val ph = pCoords.size.height.toFloat()
        val dxOut = when {
            local.x < 0f -> -local.x
            local.x > pw -> local.x - pw
            else -> 0f
        }
        val dyOut = when {
            local.y < 0f -> -local.y
            local.y > ph -> local.y - ph
            else -> 0f
        }
        val dist = dxOut + dyOut * 2f
        if (dist < bestDist) {
            bestDist = dist
            bestPage = pIdx
            bestLocal = Offset(
                local.x.coerceIn(0f, pw.coerceAtLeast(1f)),
                local.y.coerceIn(0f, ph.coerceAtLeast(1f)),
            )
            found = true
        }
    }

    return if (found) {
        Triple(bestPage, bestLocal.x / scale, bestLocal.y / scale)
    } else {
        Triple(fallbackPageIdx, (localPos.x / scale).coerceAtLeast(0f), (localPos.y / scale).coerceAtLeast(0f))
    }
}

@Composable
private fun MouseContextMenuOverlay(
    anchorPx: Offset,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    isViewOnly: Boolean,
    hasSelection: Boolean,
    selectedObject: SelectedObjectInfo?,
    canUndo: Boolean,
    canRedo: Boolean,
    onDismiss: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onObjectSize: () -> Unit,
    onObjectWrap: () -> Unit,
    onObjectRotate: () -> Unit,
) {
    val density = LocalDensity.current
    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val fallbackWpx = with(density) { 212.dp.toPx() }
    val fallbackHpx = with(density) { 240.dp.toPx() }
    val padPx = with(density) { 8.dp.toPx() }
    val menuW = if (menuSize.width > 0) menuSize.width.toFloat() else fallbackWpx
    val menuH = if (menuSize.height > 0) menuSize.height.toFloat() else fallbackHpx

    val posX = anchorPx.x.coerceIn(padPx, (viewportWidthPx - menuW - padPx).coerceAtLeast(padPx))
    val posY = if (anchorPx.y + menuH + padPx <= viewportHeightPx) {
        anchorPx.y.coerceAtLeast(padPx)
    } else {
        (anchorPx.y - menuH).coerceIn(padPx, (viewportHeightPx - menuH - padPx).coerceAtLeast(padPx))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-viewport backdrop dismisses menu cleanly on outside left-click, right-click, or touch
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            if (ev.type == PointerEventType.Press) {
                                ev.changes.forEach { it.consume() }
                                onDismiss()
                            }
                        }
                    }
                },
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .width(216.dp)
                .onSizeChanged { menuSize = it },
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                if (selectedObject != null) {
                    MouseContextMenuRow(
                        icon = Icons.Default.ContentCopy,
                        label = "คัดลอกรูป",
                        shortcut = "Ctrl+C",
                        onClick = onCopy,
                    )
                    if (!isViewOnly) {
                        if (selectedObject.canResize) {
                            MouseContextMenuRow(
                                icon = Icons.Default.ZoomIn,
                                label = "ปรับขนาดรูป…",
                                onClick = onObjectSize,
                            )
                        }
                        MouseContextMenuRow(
                            icon = Icons.Default.Layers,
                            label = "การจัดวางรูป…",
                            onClick = onObjectWrap,
                        )
                        MouseContextMenuRow(
                            icon = Icons.Default.RotateRight,
                            label = "หมุนขวา 90°",
                            onClick = onObjectRotate,
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        MouseContextMenuRow(
                            icon = Icons.Default.Delete,
                            label = "ลบรูป",
                            shortcut = "Del",
                            destructive = true,
                            onClick = onDelete,
                        )
                    }
                } else {
                    if (!isViewOnly) {
                        MouseContextMenuRow(
                            icon = Icons.Default.ContentCut,
                            label = "ตัด",
                            shortcut = "Ctrl+X",
                            enabled = hasSelection,
                            onClick = onCut,
                        )
                    }
                    MouseContextMenuRow(
                        icon = Icons.Default.ContentCopy,
                        label = "คัดลอก",
                        shortcut = "Ctrl+C",
                        enabled = hasSelection,
                        onClick = onCopy,
                    )
                    if (!isViewOnly) {
                        MouseContextMenuRow(
                            icon = Icons.Default.ContentPaste,
                            label = "วาง",
                            shortcut = "Ctrl+V",
                            onClick = onPaste,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    MouseContextMenuRow(
                        icon = Icons.Default.SelectAll,
                        label = "เลือกทั้งหมด",
                        shortcut = "Ctrl+A",
                        onClick = onSelectAll,
                    )
                    if (!isViewOnly && hasSelection) {
                        MouseContextMenuRow(
                            icon = Icons.Default.Delete,
                            label = "ลบข้อความที่เลือก",
                            shortcut = "Del",
                            destructive = true,
                            onClick = onDelete,
                        )
                    }
                    if (!isViewOnly && (canUndo || canRedo)) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        if (canUndo) {
                            MouseContextMenuRow(
                                icon = Icons.AutoMirrored.Filled.Undo,
                                label = "เลิกทำ",
                                shortcut = "Ctrl+Z",
                                onClick = onUndo,
                            )
                        }
                        if (canRedo) {
                            MouseContextMenuRow(
                                icon = Icons.AutoMirrored.Filled.Redo,
                                label = "ทำซ้ำ",
                                shortcut = "Ctrl+Y",
                                onClick = onRedo,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MouseContextMenuRow(
    icon: ImageVector,
    label: String,
    shortcut: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (shortcut != null) {
            Text(
                text = shortcut,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.72f else 0.32f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
