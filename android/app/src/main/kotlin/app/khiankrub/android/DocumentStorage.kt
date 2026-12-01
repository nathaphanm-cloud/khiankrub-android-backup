// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

data class RecentDocEntry(
    val uriString: String,
    val displayName: String,
    val openedAtMillis: Long,
)

object DocumentStorage {
    private const val PREFS = "khiankrub_prefs"
    private const val KEY_RECENTS = "recent_docs"
    private const val RECOVERY_FILE = "autosave_recovery.docx"
    private const val RECOVERY_NAME_KEY = "recovery_name"

    fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = c.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "เอกสาร.docx"
    }

    fun resolveFileSize(context: Context, uri: Uri): Long? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (idx >= 0 && !c.isNull(idx)) {
                            val size = c.getLong(idx)
                            if (size > 0L) return size
                        }
                    }
                }
            }
        }
        return null
    }

    suspend fun readUriBytes(context: Context, uri: Uri): ByteArray =
        readUriBytesWithProgress(context, uri) { _, _ -> }

    suspend fun readUriBytesWithProgress(
        context: Context,
        uri: Uri,
        onProgress: (bytesRead: Long, totalBytes: Long?) -> Unit,
    ): ByteArray = withContext(Dispatchers.IO) {
        val totalSize = resolveFileSize(context, uri)
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(32 * 1024)
            var readTotal = 0L
            onProgress(0L, totalSize)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                readTotal += n
                onProgress(readTotal, totalSize)
            }
            out.toByteArray()
        } ?: error("ไม่สามารถเปิดอ่านไฟล์ได้")
    }

    suspend fun writeUriBytes(
        context: Context,
        uri: Uri,
        bytes: ByteArray,
        mimeType: String? = null,
        isNewlyCreated: Boolean = false,
    ): Uri = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val resolver = appCtx.contentResolver

        // AOSP DownloadStorageProvider.createDocument() hardcodes length = 0L in DownloadManager's
        // SQLite DB (`addCompletedDownload(..., 0L, ...)`) and never updates it on write, causing
        // Android's "Downloads" picker (e.g. Gemini) to display "0 B" forever while shadowing MediaStore.
        // For newly created 0-byte numeric DownloadManager stubs in top-level Downloads, replace the
        // stub cleanly with a real MediaStore.Downloads entry (IS_PENDING 1 -> 0) so the exact size
        // appears immediately everywhere.
        if (isNewlyCreated && isPoisonedDownloadManagerStub(appCtx, uri)) {
            val rescued = replaceDownloadManagerStubViaMediaStore(
                context = appCtx,
                stubUri = uri,
                bytes = bytes,
                mimeType = mimeType,
            )
            if (rescued != null) {
                return@withContext rescued
            }
        }

        writeBytesDirect(resolver, uri, bytes)

        refreshMediaStoreAfterWrite(
            context = appCtx,
            uri = uri,
            mimeType = mimeType,
            expectedSize = bytes.size.toLong(),
        )
        uri
    }

    private fun writeBytesDirect(
        resolver: android.content.ContentResolver,
        uri: Uri,
        bytes: ByteArray,
    ) {
        val pfd = runCatching { resolver.openFileDescriptor(uri, "wt") }.getOrNull()
            ?: runCatching { resolver.openFileDescriptor(uri, "w") }.getOrNull()
        if (pfd != null) {
            pfd.use { descriptor ->
                FileOutputStream(descriptor.fileDescriptor).use { fos ->
                    runCatching { fos.channel.truncate(0L) }
                    fos.write(bytes)
                    fos.flush()
                    runCatching { descriptor.fileDescriptor.sync() }
                }
            }
        } else {
            val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: runCatching { resolver.openOutputStream(uri, "w") }.getOrNull()
                ?: error("ไม่สามารถบันทึกไฟล์ลงตำแหน่งนี้ได้")
            out.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
        }
    }

    private fun isPoisonedDownloadManagerStub(context: Context, uri: Uri): Boolean {
        if (uri.authority != "com.android.providers.downloads.documents") return false
        if (!DocumentsContract.isDocumentUri(context, uri)) return false
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return false
        // Only top-level Downloads stubs created via DownloadManager.addCompletedDownload(..., 0L)
        // have a pure numeric docId (not "raw:..." and not "msf:...").
        if (docId.toLongOrNull() == null) return false
        val currentSize = queryExactReportedSize(context, uri)
        return currentSize == null || currentSize == 0L
    }

    private suspend fun replaceDownloadManagerStubViaMediaStore(
        context: Context,
        stubUri: Uri,
        bytes: ByteArray,
        mimeType: String?,
    ): Uri? {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(context, stubUri)
        if (displayName.isBlank() || displayName.contains('/')) return null

        val effectiveMime = mimeType
            ?: resolver.getType(stubUri)?.takeUnless { it == "application/octet-stream" }
            ?: guessMimeFromName(displayName)
            ?: "application/octet-stream"

        val deleted = runCatching { DocumentsContract.deleteDocument(resolver, stubUri) }.getOrDefault(false)
        if (!deleted) return null

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, effectiveMime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val mediaUri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: error("ไม่สามารถสร้างไฟล์ในโฟลเดอร์ดาวน์โหลดได้")

        try {
            writeBytesDirect(resolver, mediaUri, bytes)
            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(mediaUri, publishValues, null, null)
        } catch (t: Throwable) {
            runCatching { resolver.delete(mediaUri, null, null) }
            throw t
        }

        val filePath = queryPathFromMediaUri(context, mediaUri)
        val scannedUri = if (!filePath.isNullOrBlank()) {
            scanFileSuspending(context, filePath, effectiveMime, timeoutMs = 1500L)
        } else {
            null
        }
        notifyDocumentAndMediaChanges(resolver, mediaUri, mediaUri, scannedUri)
        return mediaUri
    }

    private suspend fun refreshMediaStoreAfterWrite(
        context: Context,
        uri: Uri,
        mimeType: String?,
        expectedSize: Long,
    ) {
        val appCtx = context.applicationContext
        val resolver = appCtx.contentResolver
        val displayName = resolveDisplayName(appCtx, uri)
        val effectiveMime = mimeType
            ?: resolver.getType(uri)?.takeUnless { it == "application/octet-stream" }
            ?: guessMimeFromName(displayName)

        val mediaUri = runCatching { MediaStore.getMediaUri(appCtx, uri) }.getOrNull()
        val filePath = resolveLocalFilePath(appCtx, uri, mediaUri, displayName)

        if (mediaUri != null) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(mediaUri, values, null, null)
            }
        }

        var scannedUri: Uri? = null
        if (!filePath.isNullOrBlank()) {
            scannedUri = scanFileSuspending(appCtx, filePath, effectiveMime, timeoutMs = 1500L)
        }

        notifyDocumentAndMediaChanges(resolver, uri, mediaUri, scannedUri)

        // Guard against Android 11–15 / HyperOS CreateDocument 0-byte scan race:
        // verify reported size on BOTH the SAF document URI and MediaStore URI, and re-scan if stale.
        if (expectedSize > 0L && !filePath.isNullOrBlank()) {
            val uriSize = queryExactReportedSize(appCtx, uri)
            val msUri = scannedUri ?: mediaUri
            val mediaSize = msUri?.let { queryExactReportedSize(appCtx, it) }
            val staleUri = uriSize == null || uriSize != expectedSize
            val staleMedia = msUri != null && (mediaSize == null || mediaSize != expectedSize)
            if (staleUri || staleMedia) {
                delay(1050L)
                if (msUri != null) {
                    runCatching {
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                            put(MediaStore.MediaColumns.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                        }
                        resolver.update(msUri, values, null, null)
                    }
                }
                val retryScanned = scanFileSuspending(appCtx, filePath, effectiveMime, timeoutMs = 2000L)
                notifyDocumentAndMediaChanges(resolver, uri, mediaUri, retryScanned ?: scannedUri)
            }
        }
    }

    private fun queryExactReportedSize(context: Context, uri: Uri): Long? {
        if (uri.scheme != "content") return null
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !c.isNull(idx)) {
                        val size = c.getLong(idx)
                        if (size >= 0L) return@use size
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun notifyDocumentAndMediaChanges(
        resolver: android.content.ContentResolver,
        docUri: Uri,
        mediaUri: Uri?,
        scannedUri: Uri?,
    ) {
        runCatching { resolver.notifyChange(docUri, null) }
        if (mediaUri != null) {
            runCatching { resolver.notifyChange(mediaUri, null) }
        }
        if (scannedUri != null && scannedUri != mediaUri) {
            runCatching { resolver.notifyChange(scannedUri, null) }
        }
        runCatching { resolver.notifyChange(MediaStore.Downloads.EXTERNAL_CONTENT_URI, null) }
        runCatching { resolver.notifyChange(MediaStore.Files.getContentUri("external"), null) }
    }

    private suspend fun scanFileSuspending(
        appContext: Context,
        path: String,
        mimeType: String?,
        timeoutMs: Long,
    ): Uri? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            runCatching {
                MediaScannerConnection.scanFile(
                    appContext,
                    arrayOf(path),
                    if (mimeType != null) arrayOf(mimeType) else null,
                ) { _, uri ->
                    if (cont.isActive) cont.resume(uri)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveLocalFilePath(
        context: Context,
        uri: Uri,
        mediaUri: Uri?,
        displayName: String,
    ): String? {
        if (uri.scheme == "file") {
            return uri.path
        }

        // 1. Query MediaStore DATA or RELATIVE_PATH + DISPLAY_NAME from MediaStore URI
        if (mediaUri != null) {
            queryPathFromMediaUri(context, mediaUri)?.let { return it }
        }

        // 2. Parse SAF DocumentsContract document ID directly
        if (DocumentsContract.isDocumentUri(context, uri)) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
            when (uri.authority) {
                "com.android.externalstorage.documents" -> {
                    val splitIdx = docId.indexOf(':')
                    if (splitIdx > 0) {
                        val volume = docId.substring(0, splitIdx)
                        val relPath = docId.substring(splitIdx + 1).trimStart('/')
                        if (relPath.isNotEmpty()) {
                            return when {
                                volume.equals("primary", ignoreCase = true) ->
                                    File(Environment.getExternalStorageDirectory(), relPath).absolutePath
                                volume.equals("home", ignoreCase = true) ->
                                    File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                                        relPath,
                                    ).absolutePath
                                else ->
                                    File("/storage/$volume", relPath).absolutePath
                            }
                        }
                    }
                }
                "com.android.providers.downloads.documents" -> {
                    if (docId.startsWith("raw:")) {
                        return docId.removePrefix("raw:")
                    }
                    val numericId = docId.removePrefix("msf:").toLongOrNull()
                    if (numericId != null) {
                        val dlUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, numericId)
                        queryPathFromMediaUri(context, dlUri)?.let { return it }
                        val fileUri = ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), numericId)
                        queryPathFromMediaUri(context, fileUri)?.let { return it }
                    }
                    if (displayName.isNotBlank() && !displayName.contains('/')) {
                        return File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            displayName,
                        ).absolutePath
                    }
                }
                "com.android.providers.media.documents" -> {
                    val numericId = docId.substringAfter(':', "").toLongOrNull()
                    if (numericId != null) {
                        val fileUri = ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), numericId)
                        queryPathFromMediaUri(context, fileUri)?.let { return it }
                    }
                }
            }
        }

        return null
    }

    @Suppress("DEPRECATION")
    private fun queryPathFromMediaUri(context: Context, mediaUri: Uri): String? {
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DISPLAY_NAME,
        )
        return runCatching {
            context.contentResolver.query(mediaUri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (dataIdx >= 0 && !c.isNull(dataIdx)) {
                    val data = c.getString(dataIdx)
                    if (!data.isNullOrBlank()) return@use data
                }
                val relIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val rel = if (relIdx >= 0 && !c.isNull(relIdx)) c.getString(relIdx) else null
                val name = if (nameIdx >= 0 && !c.isNull(nameIdx)) c.getString(nameIdx) else null
                if (!rel.isNullOrBlank() && !name.isNullOrBlank()) {
                    File(File(Environment.getExternalStorageDirectory(), rel), name).absolutePath
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun guessMimeFromName(fileName: String): String? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "rtf" -> "application/rtf"
            "txt" -> "text/plain"
            "md" -> "text/markdown"
            else -> if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        }
    }

    fun recordRecent(context: Context, uri: Uri, displayName: String) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val list = getRecents(context).filterNot { it.uriString == uri.toString() }.toMutableList()
        list.add(0, RecentDocEntry(uri.toString(), displayName, System.currentTimeMillis()))
        val trimmed = list.take(12)
        val arr = JSONArray()
        for (item in trimmed) {
            arr.put(
                JSONObject().apply {
                    put("uri", item.uriString)
                    put("name", item.displayName)
                    put("ts", item.openedAtMillis)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENTS, arr.toString())
            .apply()
    }

    fun getRecents(context: Context): List<RecentDocEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_RECENTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        RecentDocEntry(
                            uriString = obj.getString("uri"),
                            displayName = obj.getString("name"),
                            openedAtMillis = obj.optLong("ts", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearRecents(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_RECENTS).apply()
    }

    suspend fun saveRecoveryDraft(context: Context, name: String, docxBytes: ByteArray) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "drafts").apply { mkdirs() }
            val tmp = File(dir, "$RECOVERY_FILE.tmp")
            val target = File(dir, RECOVERY_FILE)
            tmp.writeBytes(docxBytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(docxBytes)
                tmp.delete()
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(RECOVERY_NAME_KEY, name).apply()
        }
    }

    fun loadRecoveryDraft(context: Context): Pair<String, ByteArray>? {
        val target = File(File(context.filesDir, "drafts"), RECOVERY_FILE)
        if (!target.exists()) return null
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(RECOVERY_NAME_KEY, "เอกสารกู้คืน.docx")
            ?: "เอกสารกู้คืน.docx"
        return runCatching { name to target.readBytes() }.getOrNull()
    }

    fun discardRecoveryDraft(context: Context) {
        File(File(context.filesDir, "drafts"), RECOVERY_FILE).delete()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(RECOVERY_NAME_KEY).apply()
    }

    suspend fun shareBytes(context: Context, fileName: String, mimeType: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[/\\\\:*?\"<>|]"), "_")
        val outFile = File(exportDir, safeName)
        outFile.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "แชร์เอกสาร").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdfBytes(context: Context, jobName: String, pdfBytes: ByteArray) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                runCatching {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(pdfBytes)
                        out.flush()
                    }
                }.onSuccess {
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure { err ->
                    callback.onWriteFailed(err.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
