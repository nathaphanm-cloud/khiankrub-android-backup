// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import app.khiankrub.android.ui.DocumentEditorScreen
import app.khiankrub.android.ui.HomeScreen
import app.khiankrub.android.ui.KhianKrubColors
import app.khiankrub.android.ui.KhianKrubTheme
import app.khiankrub.android.ui.LicensesScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.khiankrub_ffi.DocumentSession
import uniffi.khiankrub_ffi.EditorState
import uniffi.khiankrub_ffi.KhianKrubException
import java.util.Locale
import kotlin.math.roundToInt

internal enum class Screen {
    HOME,
    EDITOR,
    LICENSES,
}

internal data class FileOpenProgress(
    val fileName: String,
    val percent: Int,
    val stageText: String,
)

internal class SessionViewModel : ViewModel() {
    var fontsReadyState by mutableStateOf(false)
    var currentScreen by mutableStateOf(Screen.HOME)
    var activeSession by mutableStateOf<DocumentSession?>(null)
    var activeEditorState by mutableStateOf<EditorState?>(null)
    var activeDocName by mutableStateOf("เอกสารไม่มีชื่อ.docx")
    var activeSaveUri by mutableStateOf<Uri?>(null)
    var recentDocs by mutableStateOf<List<RecentDocEntry>>(emptyList())
    var recoveryDraft by mutableStateOf<Pair<String, ByteArray>?>(null)
    var editorRefreshTick by mutableIntStateOf(0)
    var fileLoadingState by mutableStateOf<FileOpenProgress?>(null)
    var pendingEncryptedOpen by mutableStateOf<Triple<String, ByteArray, Uri?>?>(null)
    var passwordWrong by mutableStateOf(false)

    var editorUserZoom by mutableFloatStateOf(1.0f)
    var editorDarkPage by mutableStateOf(false)
    var editorIsViewOnly by mutableStateOf(false)
    var hasHandledInitialIntent: Boolean = false

    override fun onCleared() {
        runCatching { activeSession?.close() }
        activeSession = null
    }
}

private class CreateDocumentInDownloads(mimeType: String) : ActivityResultContracts.CreateDocument(mimeType) {
    override fun createIntent(context: Context, input: String): Intent {
        return super.createIntent(context, input).apply {
            val initialUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:${Environment.DIRECTORY_DOWNLOADS}",
            )
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
        }
    }
}

class MainActivity : ComponentActivity() {

    private val vm: SessionViewModel by lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(this)[SessionViewModel::class.java]
    }

    private var fontsReadyState: Boolean
        get() = vm.fontsReadyState
        set(value) { vm.fontsReadyState = value }
    private var currentScreen: Screen
        get() = vm.currentScreen
        set(value) { vm.currentScreen = value }
    private var activeSession: DocumentSession?
        get() = vm.activeSession
        set(value) { vm.activeSession = value }
    private var activeEditorState: EditorState?
        get() = vm.activeEditorState
        set(value) { vm.activeEditorState = value }
    private var activeDocName: String
        get() = vm.activeDocName
        set(value) { vm.activeDocName = value }
    private var activeSaveUri: Uri?
        get() = vm.activeSaveUri
        set(value) { vm.activeSaveUri = value }
    private var recentDocs: List<RecentDocEntry>
        get() = vm.recentDocs
        set(value) { vm.recentDocs = value }
    private var recoveryDraft: Pair<String, ByteArray>?
        get() = vm.recoveryDraft
        set(value) { vm.recoveryDraft = value }
    private var editorRefreshTick: Int
        get() = vm.editorRefreshTick
        set(value) { vm.editorRefreshTick = value }
    private var fileLoadingState: FileOpenProgress?
        get() = vm.fileLoadingState
        set(value) { vm.fileLoadingState = value }

    // Password prompt state when opening encrypted DOCX/DOC
    private var pendingEncryptedOpen: Triple<String, ByteArray, Uri?>?
        get() = vm.pendingEncryptedOpen
        set(value) { vm.pendingEncryptedOpen = value }
    private var passwordWrong: Boolean
        get() = vm.passwordWrong
        set(value) { vm.passwordWrong = value }

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) openFromUri(uri)
    }

    private val saveAsLauncher = registerForActivityResult(
        CreateDocumentInDownloads("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { uri ->
        if (uri != null) {
            val name = DocumentStorage.resolveDisplayName(this, uri)
            saveSessionToUri(uri, name, isNewlyCreated = true)
        }
    }

    private val exportPdfLauncher = registerForActivityResult(
        CreateDocumentInDownloads("application/pdf")
    ) { uri ->
        if (uri != null) {
            val s = activeSession ?: return@registerForActivityResult
            val name = DocumentStorage.resolveDisplayName(this, uri)
            lifecycleScope.launch {
                runCatching {
                    val pdf = withContext(Dispatchers.Default) { s.exportPdfBytes() }
                    DocumentStorage.writeUriBytes(
                        this@MainActivity,
                        uri,
                        pdf,
                        mimeType = "application/pdf",
                        isNewlyCreated = true,
                    )
                }.onSuccess {
                    toast("ส่งออก PDF \"$name\" เรียบร้อยแล้ว")
                }.onFailure { err ->
                    runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
                    toast("ส่งออก PDF ไม่สำเร็จ: ${err.message}")
                }
            }
        }
    }

    private val pickPictureLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val s = activeSession ?: return@registerForActivityResult
            lifecycleScope.launch {
                runCatching {
                    val bytes = DocumentStorage.readUriBytes(this@MainActivity, uri)
                    withContext(Dispatchers.Default) { s.insertPictureBytes(bytes, 240f) }
                }.onSuccess {
                    editorRefreshTick++
                }.onFailure { err ->
                    toast("แทรกรูปภาพไม่สำเร็จ: ${err.message}")
                }
            }
        }
    }

    private val importFontLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                FontManager.importFontFromUri(this@MainActivity, uri)
                    .onSuccess { name ->
                        editorRefreshTick++
                        toast("เพิ่มฟอนต์ $name แล้ว")
                    }
                    .onFailure { err ->
                        toast("เพิ่มฟอนต์ไม่ได้: ${err.message}")
                    }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        recentDocs = DocumentStorage.getRecents(this)
        recoveryDraft = DocumentStorage.loadRecoveryDraft(this)

        lifecycleScope.launch {
            if (!fontsReadyState) {
                FontManager.initializeAllFonts(applicationContext)
                fontsReadyState = true
            }
            if (!vm.hasHandledInitialIntent && activeSession == null) {
                vm.hasHandledInitialIntent = true
                handleIncomingIntent(intent)
            }
        }

        setContent {
            KhianKrubTheme {
                BackHandler(enabled = currentScreen != Screen.HOME && fileLoadingState == null) {
                    when (currentScreen) {
                        Screen.LICENSES -> currentScreen = if (activeSession != null) Screen.EDITOR else Screen.HOME
                        Screen.EDITOR -> currentScreen = Screen.HOME
                        Screen.HOME -> {}
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentScreen) {
                        Screen.HOME -> HomeScreen(
                            fontsReady = fontsReadyState,
                            recentDocs = recentDocs,
                            recoveryName = recoveryDraft?.first,
                            onNewDocument = { openNewBlank() },
                            onOpenDocument = {
                                if (fileLoadingState == null) {
                                    openDocumentLauncher.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/msword",
                                            "application/vnd.oasis.opendocument.text",
                                            "application/rtf",
                                            "text/rtf",
                                            "text/plain",
                                            "text/markdown",
                                            "*/*",
                                        )
                                    )
                                }
                            },
                            onOpenRecent = { entry -> openFromUri(Uri.parse(entry.uriString)) },
                            onClearRecents = {
                                DocumentStorage.clearRecents(this@MainActivity)
                                recentDocs = emptyList()
                            },
                            onRestoreRecovery = {
                                val draft = recoveryDraft ?: return@HomeScreen
                                openBytes(draft.first, draft.second, null, null)
                            },
                            onDiscardRecovery = {
                                DocumentStorage.discardRecoveryDraft(this@MainActivity)
                                recoveryDraft = null
                            },
                            onImportFont = {
                                importFontLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "*/*"))
                            },
                            onOpenLicenses = { currentScreen = Screen.LICENSES },
                        )

                        Screen.EDITOR -> {
                            val s = activeSession
                            val initSt = activeEditorState
                            if (s != null && initSt != null) {
                                DocumentEditorScreen(
                                    session = s,
                                    documentTitle = activeDocName,
                                    initialState = initSt,
                                    onBackHome = {
                                        currentScreen = Screen.HOME
                                        recoveryDraft = DocumentStorage.loadRecoveryDraft(this@MainActivity)
                                    },
                                    onSave = {
                                        val target = activeSaveUri
                                        if (target != null && activeDocName.endsWith(".docx", ignoreCase = true)) {
                                            saveSessionToUri(target, activeDocName)
                                        } else {
                                            val suggested = activeDocName.substringBeforeLast('.') + ".docx"
                                            saveAsLauncher.launch(suggested)
                                        }
                                    },
                                    onSaveAs = {
                                        val suggested = activeDocName.substringBeforeLast('.') + ".docx"
                                        saveAsLauncher.launch(suggested)
                                    },
                                    onExportPdf = {
                                        val suggested = activeDocName.substringBeforeLast('.') + ".pdf"
                                        exportPdfLauncher.launch(suggested)
                                    },
                                    onPrint = {
                                        lifecycleScope.launch {
                                            runCatching {
                                                val pdf = withContext(Dispatchers.Default) { s.exportPdfBytes() }
                                                DocumentStorage.printPdfBytes(this@MainActivity, activeDocName, pdf)
                                            }.onFailure { err -> toast("พิมพ์ไม่สำเร็จ: ${err.message}") }
                                        }
                                    },
                                    onShareDocx = {
                                        lifecycleScope.launch {
                                            runCatching {
                                                val name = activeDocName.substringBeforeLast('.') + ".docx"
                                                val bytes = withContext(Dispatchers.Default) { s.saveBytes(name) }
                                                DocumentStorage.shareBytes(
                                                    this@MainActivity,
                                                    name,
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    bytes,
                                                )
                                            }.onFailure { err -> toast("แชร์ไม่สำเร็จ: ${err.message}") }
                                        }
                                    },
                                    onSharePdf = {
                                        lifecycleScope.launch {
                                            runCatching {
                                                val name = activeDocName.substringBeforeLast('.') + ".pdf"
                                                val bytes = withContext(Dispatchers.Default) { s.exportPdfBytes() }
                                                DocumentStorage.shareBytes(this@MainActivity, name, "application/pdf", bytes)
                                            }.onFailure { err -> toast("แชร์ PDF ไม่สำเร็จ: ${err.message}") }
                                        }
                                    },
                                    onPickPicture = {
                                        pickPictureLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onImportFont = {
                                        importFontLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "*/*"))
                                    },
                                    onOpenLicenses = { currentScreen = Screen.LICENSES },
                                    onDirtyRecoverySnapshot = {
                                        lifecycleScope.launch {
                                            runCatching {
                                                val bytes = withContext(Dispatchers.Default) { s.saveRecoveryBytes() }
                                                DocumentStorage.saveRecoveryDraft(this@MainActivity, activeDocName, bytes)
                                            }
                                        }
                                    },
                                    externalRefreshTick = editorRefreshTick,
                                    initialUserZoom = vm.editorUserZoom,
                                    initialDarkPage = vm.editorDarkPage,
                                    initialIsViewOnly = vm.editorIsViewOnly,
                                    onUiStateChanged = { z, d, ro ->
                                        vm.editorUserZoom = z
                                        vm.editorDarkPage = d
                                        vm.editorIsViewOnly = ro
                                    },
                                )
                            } else {
                                LaunchedEffect(Unit) { currentScreen = Screen.HOME }
                            }
                        }

                        Screen.LICENSES -> LicensesScreen(
                            onBack = { currentScreen = if (activeSession != null) Screen.EDITOR else Screen.HOME }
                        )
                    }

                    // File loading progress overlay with percentage (high contrast for both Light & Dark theme)
                    val loading = fileLoadingState
                    if (loading != null) {
                        val isDark = isSystemInDarkTheme()
                        val cardBg = if (isDark) Color(0xFF1E293B) else Color.White
                        val cardBorder = if (isDark) Color(0xFF60A5FA).copy(alpha = 0.55f) else Color(0xFFCBD5E1)
                        val titleColor = if (isDark) Color(0xFF93C5FD) else KhianKrubColors.BandNavy
                        val percentColor = if (isDark) KhianKrubColors.BandGold else KhianKrubColors.BandNavy
                        val barColor = if (isDark) Color(0xFF60A5FA) else KhianKrubColors.BandNavy
                        val barTrack = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
                        val nameColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                        val stageColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF475569)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = if (isDark) 0.62f else 0.45f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                shadowElevation = 12.dp,
                                modifier = Modifier
                                    .padding(horizontal = 28.dp)
                                    .widthIn(min = 260.dp, max = 360.dp)
                                    .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "กำลังเปิดเอกสาร",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = titleColor,
                                        )
                                        Text(
                                            text = "${loading.percent}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = percentColor,
                                        )
                                    }
                                    Text(
                                        text = loading.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = nameColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    LinearProgressIndicator(
                                        progress = { (loading.percent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = barColor,
                                        trackColor = barTrack,
                                    )
                                    Text(
                                        text = loading.stageText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = stageColor,
                                    )
                                }
                            }
                        }
                    }

                    // Password prompt for encrypted Word documents
                    val pending = pendingEncryptedOpen
                    if (pending != null) {
                        var pw by remember(pending) { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = { pendingEncryptedOpen = null; passwordWrong = false },
                            title = { Text("เอกสารมีการเข้ารหัส") },
                            text = {
                                OutlinedTextField(
                                    value = pw,
                                    onValueChange = { pw = it; passwordWrong = false },
                                    label = { Text(if (passwordWrong) "รหัสผ่านไม่ถูกต้อง ลองใหม่" else "ใส่รหัสผ่าน") },
                                    isError = passwordWrong,
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val (name, bytes, uri) = pending
                                    pendingEncryptedOpen = null
                                    openBytes(name, bytes, uri, pw)
                                }) {
                                    Text("เปิด")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingEncryptedOpen = null; passwordWrong = false }) {
                                    Text("ยกเลิก")
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (currentScreen == Screen.EDITOR &&
            (ev.actionMasked == MotionEvent.ACTION_BUTTON_PRESS || ev.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE) &&
            ev.actionButton == MotionEvent.BUTTON_SECONDARY
        ) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (fontsReadyState) {
            handleIncomingIntent(intent)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            openFromUri(uri)
        }
    }

    private fun openNewBlank() {
        if (fileLoadingState != null) return
        lifecycleScope.launch {
            fileLoadingState = FileOpenProgress("เอกสารไม่มีชื่อ.docx", 35, "กำลังสร้างเอกสารใหม่…")
            runCatching {
                withContext(Dispatchers.Default) {
                    val s = DocumentSession.newThaiBlank()
                    s to s.getState()
                }
            }.onSuccess { (session, state) ->
                fileLoadingState = FileOpenProgress("เอกสารไม่มีชื่อ.docx", 100, "พร้อมใช้งาน")
                activeSession = session
                activeEditorState = state
                activeDocName = "เอกสารไม่มีชื่อ.docx"
                activeSaveUri = null
                vm.editorUserZoom = 1.0f
                vm.editorIsViewOnly = false
                DocumentStorage.discardRecoveryDraft(this@MainActivity)
                recoveryDraft = null
                fileLoadingState = null
                currentScreen = Screen.EDITOR
            }.onFailure { err ->
                fileLoadingState = null
                toast("สร้างเอกสารไม่สำเร็จ: ${err.message}")
            }
        }
    }

    private fun openFromUri(uri: Uri) {
        if (fileLoadingState != null) return
        lifecycleScope.launch {
            fileLoadingState = FileOpenProgress("กำลังเตรียมเปิดไฟล์…", 2, "กำลังตรวจสอบข้อมูลไฟล์…")
            runCatching {
                val name = withContext(Dispatchers.IO) {
                    DocumentStorage.resolveDisplayName(this@MainActivity, uri)
                }
                fileLoadingState = FileOpenProgress(name, 5, "กำลังอ่านไฟล์จากเครื่อง…")
                val bytes = DocumentStorage.readUriBytesWithProgress(this@MainActivity, uri) { readBytes, totalBytes ->
                    val pct = if (totalBytes != null && totalBytes > 0L) {
                        5 + ((readBytes.toDouble() / totalBytes.toDouble()) * 25.0).roundToInt().coerceIn(0, 25)
                    } else {
                        (5 + (readBytes / (128 * 1024L)).toInt()).coerceIn(5, 28)
                    }
                    val stage = if (totalBytes != null && totalBytes > 0L) {
                        "กำลังอ่านไฟล์ ${formatSizeMb(readBytes)} / ${formatSizeMb(totalBytes)}…"
                    } else {
                        "กำลังอ่านไฟล์ ${formatSizeMb(readBytes)}…"
                    }
                    val cur = fileLoadingState
                    if (cur != null && (pct > cur.percent || cur.stageText != stage)) {
                        fileLoadingState = FileOpenProgress(name, pct, stage)
                    }
                }
                name to bytes
            }.onSuccess { (name, bytes) ->
                openBytes(name, bytes, uri, null, fromUriLoader = true)
            }.onFailure { err ->
                fileLoadingState = null
                toast("ไม่สามารถเปิดไฟล์ได้: ${err.message}")
            }
        }
    }

    private fun openBytes(
        name: String,
        bytes: ByteArray,
        uri: Uri?,
        password: String?,
        fromUriLoader: Boolean = false,
    ) {
        if (!fromUriLoader && fileLoadingState != null) return
        lifecycleScope.launch {
            val parseTicker = launch {
                var p = 32
                while (p <= 60) {
                    fileLoadingState = FileOpenProgress(name, p, "กำลังถอดรหัสและแยกวิเคราะห์เอกสาร (${formatSizeMb(bytes.size.toLong())})…")
                    delay(75L)
                    p = (p + 3).coerceAtMost(61)
                    if (p == 61) break
                }
            }

            val opened = runCatching {
                val s = withContext(Dispatchers.Default) {
                    DocumentSession.openBytes(name, bytes, password)
                }
                parseTicker.cancel()

                val layoutTicker = launch {
                    var p = 64
                    while (p <= 94) {
                        fileLoadingState = FileOpenProgress(name, p, "กำลังจัดหน้าเอกสารและฟอนต์…")
                        delay(80L)
                        p = (p + 2).coerceAtMost(95)
                        if (p == 95) break
                    }
                }

                val st = withContext(Dispatchers.Default) {
                    s.getState()
                }
                layoutTicker.cancel()
                fileLoadingState = FileOpenProgress(name, 100, "พร้อมเปิดเอกสาร ${st.pageCount} หน้า (${st.wordCount} คำ)")
                delay(90L)
                s to st
            }

            parseTicker.cancel()
            opened.onSuccess { (session, state) ->
                activeSession = session
                activeEditorState = state
                activeDocName = name
                activeSaveUri = uri
                vm.editorUserZoom = 1.0f
                vm.editorIsViewOnly = false
                if (uri != null) {
                    DocumentStorage.recordRecent(this@MainActivity, uri, name)
                    recentDocs = DocumentStorage.getRecents(this@MainActivity)
                }
                fileLoadingState = null
                currentScreen = Screen.EDITOR
            }.onFailure { err ->
                fileLoadingState = null
                when (err) {
                    is KhianKrubException.PasswordRequired -> {
                        passwordWrong = false
                        pendingEncryptedOpen = Triple(name, bytes, uri)
                    }
                    is KhianKrubException.WrongPassword -> {
                        passwordWrong = true
                        pendingEncryptedOpen = Triple(name, bytes, uri)
                    }
                    else -> toast("เปิดไฟล์ไม่สำเร็จ: ${err.message}")
                }
            }
        }
    }

    private fun formatSizeMb(bytes: Long): String {
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        } else {
            String.format(Locale.US, "%.2f MB", kb / 1024.0)
        }
    }

    private fun saveSessionToUri(uri: Uri, name: String, isNewlyCreated: Boolean = false) {
        val s = activeSession ?: return
        val formatName = if (
            name.endsWith(".docx", ignoreCase = true) ||
            name.endsWith(".odt", ignoreCase = true) ||
            name.endsWith(".rtf", ignoreCase = true) ||
            name.endsWith(".txt", ignoreCase = true) ||
            name.endsWith(".md", ignoreCase = true)
        ) {
            name
        } else {
            "$name.docx"
        }
        val mimeType = when {
            formatName.endsWith(".odt", ignoreCase = true) -> "application/vnd.oasis.opendocument.text"
            formatName.endsWith(".rtf", ignoreCase = true) -> "application/rtf"
            formatName.endsWith(".txt", ignoreCase = true) -> "text/plain"
            formatName.endsWith(".md", ignoreCase = true) -> "text/markdown"
            else -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        }
        lifecycleScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.Default) { s.saveBytes(formatName) }
                val effectiveUri = DocumentStorage.writeUriBytes(
                    this@MainActivity,
                    uri,
                    bytes,
                    mimeType = mimeType,
                    isNewlyCreated = isNewlyCreated,
                )
                val finalName = DocumentStorage.resolveDisplayName(this@MainActivity, effectiveUri)
                Triple(effectiveUri, finalName, withContext(Dispatchers.Default) { s.getState() })
            }.onSuccess { (effectiveUri, finalName, st) ->
                activeDocName = finalName
                activeSaveUri = effectiveUri
                activeEditorState = st
                editorRefreshTick++
                DocumentStorage.recordRecent(this@MainActivity, effectiveUri, finalName)
                recentDocs = DocumentStorage.getRecents(this@MainActivity)
                DocumentStorage.discardRecoveryDraft(this@MainActivity)
                recoveryDraft = null
                toast("บันทึก \"$finalName\" แล้ว")
            }.onFailure { err ->
                if (isNewlyCreated) {
                    runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
                }
                toast("บันทึกไม่สำเร็จ: ${err.message}")
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}
