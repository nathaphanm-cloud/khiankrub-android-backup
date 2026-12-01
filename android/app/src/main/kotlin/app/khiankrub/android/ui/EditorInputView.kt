// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android.ui

import android.content.Context
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import uniffi.khiankrub_ffi.InputContext

/**
 * Full-editor Android IME bridge backed by a synchronous [SpannableStringBuilder] mirror of the
 * active paragraph (`BaseInputConnection(this, true)`).
 *
 * Named `editableBuffer` (never `editable`) so Kotlin inside `BaseInputConnection` never shadows
 * the outer field with `BaseInputConnection.getEditable()`'s synthetic property.
 */
class EditorInputView(context: Context) : View(context) {

    data class ImeEditOp(
        val replaceSelection: Boolean,
        val deleteBeforeUtf16: Int,
        val deleteAfterUtf16: Int,
        val insertText: String,
        val anchorAdjustUtf16: Int,
        val focusAdjustUtf16: Int,
    )

    interface Host {
        fun onApplyImeEdit(op: ImeEditOp)
        fun onBackspaceAtStart()
        fun onDeleteForwardAtEnd()
        fun onEnterKey()
        fun onLineBreakKey()
        fun onPageBreakKey()
        fun onTabKey()
        fun onBackTabKey()
        fun onNavigateCommand(cmdId: String, extend: Boolean)
        fun onFormatCommand(cmdId: String)
        fun onUndoShortcut()
        fun onRedoShortcut()
        fun onSaveShortcut()
        fun onFindShortcut()
        fun onCopyShortcut()
        fun onCutShortcut()
        fun onPasteShortcut()
        fun onSelectAllShortcut()
        fun onEscapeKey()
        fun readInputContext(): InputContext?
    }

    var host: Host? = null
    var readOnly: Boolean = false
        private set
    var suppressSoftKeyboard: Boolean = false
        private set

    private val editableBuffer = SpannableStringBuilder()
    private var initializedEditable: Boolean = false
    private var lastSyncedText: String = ""
    private var lastSyncedSelStart: Int = 0
    private var lastSyncedSelEnd: Int = 0
    private var batchDepth: Int = 0
    private var inInternalSync: Boolean = false
    private var isRestartingIme: Boolean = false
    private var inFlightImeOps: Int = 0

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    fun currentEditable(): Editable = editableBuffer

    fun syncInitialIfNeeded(ctx: InputContext?) {
        if (!initializedEditable && ctx != null) {
            loadEditableFromContext(ctx, restartIme = false)
        }
    }

    /**
     * Flushes any open IME batch edit and strips composing spans locally without re-inserting
     * already-synced text. Call before running non-IME commands (Save, Tap, Format, Undo/Redo).
     */
    fun flushComposingNow() {
        if (batchDepth > 0) {
            batchDepth = 0
            flushEditableDiffToHost()
        }
        BaseInputConnection.removeComposingSpans(editableBuffer)
    }

    /**
     * Called on the Main thread right after `DocumentSession` commits a new state.
     * - During normal intra-paragraph typing & Backspace, [editableBuffer] already matches [ctx] 100%,
     *   so we do NOT call `restartInput` or touch composing spans.
     * - After non-IME actions (`tapAt`, `selectWordAt`, `Undo`/`Redo`, `Enter`, or Backspace merging
     *   two paragraphs), [editableBuffer] is reloaded from [ctx] and `imm.restartInput(this)`
     *   synchronizes the soft keyboard immediately.
     */
    fun onSessionCommitted(ctx: InputContext?, ackedImeOps: Int, forceRestart: Boolean) {
        if (ackedImeOps > 0) {
            inFlightImeOps = (inFlightImeOps - ackedImeOps).coerceAtLeast(0)
        }
        if (ctx == null) return
        if (!forceRestart && inFlightImeOps > 0) {
            return
        }

        val curText = editableBuffer.toString()
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, curText.length)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, curText.length)
        val curSel0 = minOf(rawA, rawB)
        val curSel1 = maxOf(rawA, rawB)

        val expText = ctx.editableText
        val expSel0 = ctx.selectionStartUtf16.toInt().coerceIn(0, expText.length)
        val expSel1 = ctx.selectionEndUtf16.toInt().coerceIn(expSel0, expText.length)

        if (initializedEditable && curText == expText && curSel0 == expSel0 && curSel1 == expSel1) {
            lastSyncedText = expText
            lastSyncedSelStart = expSel0
            lastSyncedSelEnd = expSel1
            if (forceRestart) {
                BaseInputConnection.removeComposingSpans(editableBuffer)
                restartImeIfActive()
            }
            return
        }

        loadEditableFromContext(ctx, restartIme = true)
    }

    private fun loadEditableFromContext(ctx: InputContext, restartIme: Boolean) {
        val text = ctx.editableText
        val sel0 = ctx.selectionStartUtf16.toInt().coerceIn(0, text.length)
        val sel1 = ctx.selectionEndUtf16.toInt().coerceIn(sel0, text.length)

        inInternalSync = true
        try {
            batchDepth = 0
            inFlightImeOps = 0
            BaseInputConnection.removeComposingSpans(editableBuffer)
            editableBuffer.replace(0, editableBuffer.length, text)
            Selection.setSelection(editableBuffer, sel0, sel1)
            BaseInputConnection.removeComposingSpans(editableBuffer)
            lastSyncedText = text
            lastSyncedSelStart = sel0
            lastSyncedSelEnd = sel1
            initializedEditable = true
        } finally {
            inInternalSync = false
        }

        if (restartIme) {
            restartImeIfActive()
        }
    }

    private fun restartImeIfActive() {
        if (readOnly || suppressSoftKeyboard || isRestartingIme) return
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        isRestartingIme = true
        try {
            imm.restartInput(this)
        } finally {
            isRestartingIme = false
        }
    }

    private fun notifyImmSelection() {
        if (readOnly || suppressSoftKeyboard || isRestartingIme || inInternalSync) return
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        val len = editableBuffer.length
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, len)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, len)
        val selStart = minOf(rawA, rawB)
        val selEnd = maxOf(rawA, rawB)
        val compStart = BaseInputConnection.getComposingSpanStart(editableBuffer)
        val compEnd = BaseInputConnection.getComposingSpanEnd(editableBuffer)
        imm.updateSelection(this, selStart, selEnd, compStart, compEnd)
    }

    private fun flushEditableDiffToHost() {
        if (inInternalSync || isRestartingIme) return

        val oldText = lastSyncedText
        val a0 = lastSyncedSelStart.coerceIn(0, oldText.length)
        val b0 = lastSyncedSelEnd.coerceIn(a0, oldText.length)

        val newText = editableBuffer.toString()
        val rawA1 = Selection.getSelectionStart(editableBuffer).coerceIn(0, newText.length)
        val rawB1 = Selection.getSelectionEnd(editableBuffer).coerceIn(0, newText.length)
        val sel0 = minOf(rawA1, rawB1)
        val sel1 = maxOf(rawA1, rawB1)

        notifyImmSelection()

        if (newText == oldText) {
            if (sel0 == a0 && sel1 == b0) {
                return
            }
            lastSyncedSelStart = sel0
            lastSyncedSelEnd = sel1
            if (!readOnly) {
                inFlightImeOps++
                host?.onApplyImeEdit(
                    ImeEditOp(
                        replaceSelection = false,
                        deleteBeforeUtf16 = 0,
                        deleteAfterUtf16 = 0,
                        insertText = "",
                        anchorAdjustUtf16 = sel0 - b0,
                        focusAdjustUtf16 = sel1 - b0,
                    )
                )
            }
            return
        }

        val maxPrefix = minOf(a0, sel0, oldText.length, newText.length)
        var prefixLen = 0
        while (prefixLen < maxPrefix && oldText[prefixLen] == newText[prefixLen]) {
            prefixLen++
        }
        if (prefixLen > 0 && oldText[prefixLen - 1].isHighSurrogate()) {
            prefixLen--
        }

        val maxOldSuffix = (oldText.length - maxOf(b0, prefixLen)).coerceAtLeast(0)
        val maxNewSuffix = (newText.length - maxOf(sel1, prefixLen)).coerceAtLeast(0)
        val maxSuffix = minOf(maxOldSuffix, maxNewSuffix)
        var suffixLen = 0
        while (suffixLen < maxSuffix &&
            oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
        ) {
            suffixLen++
        }
        if (suffixLen > 0 && oldText[oldText.length - suffixLen].isLowSurrogate()) {
            suffixLen--
        }

        val deleteBeforeUtf16 = (a0 - prefixLen).coerceAtLeast(0)
        val deleteAfterUtf16 = ((oldText.length - suffixLen) - b0).coerceAtLeast(0)
        val newInsertedEnd = newText.length - suffixLen
        val insertedText = newText.substring(prefixLen, newInsertedEnd)
        val anchorAdjustUtf16 = sel0 - newInsertedEnd
        val focusAdjustUtf16 = sel1 - newInsertedEnd

        lastSyncedText = newText
        lastSyncedSelStart = sel0
        lastSyncedSelEnd = sel1

        if (!readOnly) {
            inFlightImeOps++
            host?.onApplyImeEdit(
                ImeEditOp(
                    replaceSelection = true,
                    deleteBeforeUtf16 = deleteBeforeUtf16,
                    deleteAfterUtf16 = deleteAfterUtf16,
                    insertText = insertedText,
                    anchorAdjustUtf16 = anchorAdjustUtf16,
                    focusAdjustUtf16 = focusAdjustUtf16,
                )
            )
        }
    }

    fun applyInputMode(readOnly: Boolean, suppressSoftKeyboard: Boolean) {
        val changed = this.readOnly != readOnly || this.suppressSoftKeyboard != suppressSoftKeyboard
        if (readOnly && !this.readOnly) {
            flushComposingNow()
        }
        this.readOnly = readOnly
        this.suppressSoftKeyboard = suppressSoftKeyboard
        if (!changed) return

        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        isRestartingIme = true
        try {
            if (readOnly) {
                hideKeyboard()
                imm?.restartInput(this)
            } else if (suppressSoftKeyboard) {
                flushComposingNow()
                requestFocus()
                hideKeyboard()
                imm?.restartInput(this)
            } else {
                host?.readInputContext()?.let { loadEditableFromContext(it, restartIme = false) }
                imm?.restartInput(this)
            }
        } finally {
            isRestartingIme = false
        }
    }

    override fun onCheckIsTextEditor(): Boolean = !readOnly && !suppressSoftKeyboard

    fun showKeyboard() {
        if (readOnly) {
            hideKeyboard()
            return
        }
        if (suppressSoftKeyboard) {
            focusWithoutSoftKeyboard()
            return
        }
        requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
    }

    fun focusWithoutSoftKeyboard() {
        requestFocus()
        hideKeyboard()
    }

    fun hideKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowInsetsController?.hide(WindowInsets.Type.ime())
        }
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        if (readOnly || suppressSoftKeyboard) return null

        if (!initializedEditable && inFlightImeOps == 0) {
            host?.readInputContext()?.let { loadEditableFromContext(it, restartIme = false) }
        }

        val len = editableBuffer.length
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, len)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, len)
        val selStart = minOf(rawA, rawB)
        val selEnd = maxOf(rawA, rawB)

        outAttrs.inputType =
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions =
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_FULLSCREEN or
                EditorInfo.IME_ACTION_NONE
        outAttrs.initialSelStart = selStart
        outAttrs.initialSelEnd = selEnd
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            outAttrs.setInitialSurroundingText(editableBuffer)
        }

        return object : BaseInputConnection(this, true) {
            private var closed = false

            override fun getEditable(): Editable = this@EditorInputView.editableBuffer

            override fun closeConnection() {
                closed = true
                super.closeConnection()
            }

            override fun beginBatchEdit(): Boolean {
                if (closed) return false
                batchDepth++
                return true
            }

            override fun endBatchEdit(): Boolean {
                if (batchDepth > 0) {
                    batchDepth--
                }
                if (!closed && batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return batchDepth > 0
            }

            override fun setComposingRegion(start: Int, end: Int): Boolean {
                if (closed || readOnly) return true
                val ok = super.setComposingRegion(start, end)
                if (batchDepth == 0) {
                    notifyImmSelection()
                }
                return ok
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                if (closed || readOnly) return true
                val clean = (text?.toString() ?: "").replace("\r", "")
                val ok = super.setComposingText(clean, newCursorPosition)
                if (batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return ok
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                if (closed || readOnly) return true
                val clean = (text?.toString() ?: "").replace("\r", "")
                val ok = super.commitText(clean, newCursorPosition)
                if (batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return ok
            }

            override fun finishComposingText(): Boolean {
                val ok = super.finishComposingText()
                if (!closed && batchDepth == 0) {
                    notifyImmSelection()
                }
                return ok
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (closed || readOnly) return true
                val curLen = editableBuffer.length
                val a = Selection.getSelectionStart(editableBuffer).coerceIn(0, curLen)
                val b = Selection.getSelectionEnd(editableBuffer).coerceIn(0, curLen)
                if (minOf(a, b) == 0 && maxOf(a, b) == 0 && beforeLength > 0 && afterLength <= 0) {
                    BaseInputConnection.removeComposingSpans(editableBuffer)
                    inFlightImeOps++
                    host?.onApplyImeEdit(
                        ImeEditOp(
                            replaceSelection = true,
                            deleteBeforeUtf16 = beforeLength,
                            deleteAfterUtf16 = 0,
                            insertText = "",
                            anchorAdjustUtf16 = 0,
                            focusAdjustUtf16 = 0,
                        )
                    )
                    return true
                }
                val ok = super.deleteSurroundingText(beforeLength, afterLength)
                if (batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return ok
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                if (closed || readOnly) return true
                val curLen = editableBuffer.length
                val a = Selection.getSelectionStart(editableBuffer).coerceIn(0, curLen)
                val b = Selection.getSelectionEnd(editableBuffer).coerceIn(0, curLen)
                if (minOf(a, b) == 0 && maxOf(a, b) == 0 && beforeLength > 0 && afterLength <= 0) {
                    BaseInputConnection.removeComposingSpans(editableBuffer)
                    inFlightImeOps++
                    host?.onApplyImeEdit(
                        ImeEditOp(
                            replaceSelection = true,
                            deleteBeforeUtf16 = beforeLength,
                            deleteAfterUtf16 = 0,
                            insertText = "",
                            anchorAdjustUtf16 = 0,
                            focusAdjustUtf16 = 0,
                        )
                    )
                    return true
                }
                val ok = super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
                if (batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return ok
            }

            override fun setSelection(start: Int, end: Int): Boolean {
                if (closed) return false
                val ok = super.setSelection(start, end)
                if (batchDepth == 0) {
                    flushEditableDiffToHost()
                }
                return ok
            }

            override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText {
                val s = editableBuffer.toString()
                val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, s.length)
                val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, s.length)
                return ExtractedText().apply {
                    text = s
                    startOffset = 0
                    partialStartOffset = -1
                    partialEndOffset = -1
                    selectionStart = minOf(rawA, rawB)
                    selectionEnd = maxOf(rawA, rawB)
                }
            }

            override fun performContextMenuAction(id: Int): Boolean {
                if (closed) return false
                flushComposingNow()
                when (id) {
                    android.R.id.selectAll -> host?.onSelectAllShortcut()
                    android.R.id.copy -> host?.onCopyShortcut()
                    android.R.id.cut -> host?.onCutShortcut()
                    android.R.id.paste -> host?.onPasteShortcut()
                    else -> return super.performContextMenuAction(id)
                }
                return true
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (closed) return false
                if (handleKey(event)) return true
                return super.sendKeyEvent(event)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleKey(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION")
    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: KeyEvent): Boolean {
        if (!readOnly && keyCode == KeyEvent.KEYCODE_UNKNOWN && event.action == KeyEvent.ACTION_MULTIPLE) {
            val chars = event.characters
            if (!chars.isNullOrEmpty()) {
                insertStringIntoEditable(chars)
                return true
            }
        }
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }

    private fun insertStringIntoEditable(str: String) {
        if (readOnly || str.isEmpty()) return
        val clean = str.replace("\r", "")
        if (clean.isEmpty()) return
        BaseInputConnection.removeComposingSpans(editableBuffer)
        val len = editableBuffer.length
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, len)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, len)
        val a = minOf(rawA, rawB)
        val b = maxOf(rawA, rawB)
        editableBuffer.replace(a, b, clean)
        Selection.setSelection(editableBuffer, a + clean.length)
        flushEditableDiffToHost()
    }

    private fun deleteOneBackInEditable() {
        if (readOnly) return
        BaseInputConnection.removeComposingSpans(editableBuffer)
        val len = editableBuffer.length
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, len)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, len)
        val a = minOf(rawA, rawB)
        val b = maxOf(rawA, rawB)
        if (a < b) {
            editableBuffer.delete(a, b)
            Selection.setSelection(editableBuffer, a)
            flushEditableDiffToHost()
        } else if (a > 0) {
            val prev = runCatching { Character.offsetByCodePoints(editableBuffer, a, -1) }.getOrDefault(a - 1)
            editableBuffer.delete(prev, a)
            Selection.setSelection(editableBuffer, prev)
            flushEditableDiffToHost()
        } else {
            host?.onBackspaceAtStart()
        }
    }

    private fun deleteOneForwardInEditable() {
        if (readOnly) return
        BaseInputConnection.removeComposingSpans(editableBuffer)
        val len = editableBuffer.length
        val rawA = Selection.getSelectionStart(editableBuffer).coerceIn(0, len)
        val rawB = Selection.getSelectionEnd(editableBuffer).coerceIn(0, len)
        val a = minOf(rawA, rawB)
        val b = maxOf(rawA, rawB)
        if (a < b) {
            editableBuffer.delete(a, b)
            Selection.setSelection(editableBuffer, a)
            flushEditableDiffToHost()
        } else if (b < len) {
            val next = runCatching { Character.offsetByCodePoints(editableBuffer, b, 1) }.getOrDefault(b + 1)
            editableBuffer.delete(b, next)
            Selection.setSelection(editableBuffer, b)
            flushEditableDiffToHost()
        } else {
            host?.onDeleteForwardAtEnd()
        }
    }

    private fun handleKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val ctrl = event.isCtrlPressed
        val shift = event.isShiftPressed

        if (ctrl) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_C -> {
                    flushComposingNow(); host?.onCopyShortcut(); return true
                }
                KeyEvent.KEYCODE_A -> {
                    flushComposingNow(); host?.onSelectAllShortcut(); return true
                }
                KeyEvent.KEYCODE_F -> {
                    flushComposingNow(); host?.onFindShortcut(); return true
                }
                KeyEvent.KEYCODE_S -> {
                    flushComposingNow()
                    if (!readOnly) host?.onSaveShortcut()
                    return true
                }
                KeyEvent.KEYCODE_X -> {
                    flushComposingNow()
                    if (!readOnly) host?.onCutShortcut()
                    return true
                }
                KeyEvent.KEYCODE_V -> {
                    flushComposingNow()
                    if (!readOnly) host?.onPasteShortcut()
                    return true
                }
                KeyEvent.KEYCODE_Z -> {
                    flushComposingNow()
                    if (!readOnly) {
                        if (shift) host?.onRedoShortcut() else host?.onUndoShortcut()
                    }
                    return true
                }
                KeyEvent.KEYCODE_Y -> {
                    flushComposingNow()
                    if (!readOnly) host?.onRedoShortcut()
                    return true
                }
                KeyEvent.KEYCODE_B -> {
                    flushComposingNow()
                    if (!readOnly) host?.onFormatCommand("format.bold")
                    return true
                }
                KeyEvent.KEYCODE_I -> {
                    flushComposingNow()
                    if (!readOnly) host?.onFormatCommand("format.italic")
                    return true
                }
                KeyEvent.KEYCODE_U -> {
                    flushComposingNow()
                    if (!readOnly) host?.onFormatCommand("format.underline")
                    return true
                }
            }
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.wordLeft" else "caret.left", shift)
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.paraUp" else "caret.up", shift)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.wordRight" else "caret.right", shift)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.paraDown" else "caret.down", shift)
                return true
            }
            KeyEvent.KEYCODE_MOVE_HOME -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.docStart" else "caret.home", shift)
                return true
            }
            KeyEvent.KEYCODE_MOVE_END -> {
                flushComposingNow()
                host?.onNavigateCommand(if (ctrl) "caret.docEnd" else "caret.end", shift)
                return true
            }
            KeyEvent.KEYCODE_PAGE_UP -> {
                flushComposingNow()
                host?.onNavigateCommand("caret.pageUp", shift)
                return true
            }
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                flushComposingNow()
                host?.onNavigateCommand("caret.pageDown", shift)
                return true
            }
            KeyEvent.KEYCODE_ESCAPE -> {
                flushComposingNow()
                host?.onEscapeKey()
                return true
            }
        }

        if (readOnly) return false

        return when (event.keyCode) {
            KeyEvent.KEYCODE_DEL -> {
                if (ctrl) {
                    flushComposingNow()
                    host?.onFormatCommand("text.deleteWordBack")
                } else {
                    deleteOneBackInEditable()
                }
                true
            }
            KeyEvent.KEYCODE_FORWARD_DEL -> {
                if (ctrl) {
                    flushComposingNow()
                    host?.onFormatCommand("text.deleteWordForward")
                } else {
                    deleteOneForwardInEditable()
                }
                true
            }
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                flushComposingNow()
                when {
                    ctrl -> host?.onPageBreakKey()
                    shift -> host?.onLineBreakKey()
                    else -> host?.onEnterKey()
                }
                true
            }
            KeyEvent.KEYCODE_TAB -> {
                flushComposingNow()
                if (shift) host?.onBackTabKey() else host?.onTabKey()
                true
            }
            else -> {
                val u = event.unicodeChar
                val leftAltPressed = (event.metaState and KeyEvent.META_ALT_LEFT_ON) != 0
                if (u > 0 && !ctrl && !event.isMetaPressed && !leftAltPressed) {
                    insertStringIntoEditable(String(Character.toChars(u)))
                    true
                } else {
                    false
                }
            }
        }
    }
}
