// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

package app.khiankrub.android

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.khiankrub_ffi.initFonts
import uniffi.khiankrub_ffi.listFonts
import java.io.File

data class FontCatalogEntry(
    val family: String,
    val description: String,
    val isFeaturedThai: Boolean = false,
)

object FontManager {

    val curatedFonts: List<FontCatalogEntry> = listOf(
        FontCatalogEntry("TH Sarabun New", "ฟอนต์ราชการไทย (ค่าเริ่มต้น)", isFeaturedThai = true),
        FontCatalogEntry("Sarabun", "Google Fonts · SIL OFL (สารบรรณสมัยใหม่)", isFeaturedThai = true),
        FontCatalogEntry("Prompt", "Google Fonts · SIL OFL (ไม่มีหัว ทันสมัย)", isFeaturedThai = true),
        FontCatalogEntry("Kanit", "Google Fonts · SIL OFL (คมชัด อ่านง่าย)", isFeaturedThai = true),
        FontCatalogEntry("IBM Plex Sans Thai", "Google Fonts · SIL OFL (กึ่งทางการ)", isFeaturedThai = true),
        FontCatalogEntry("Noto Sans Thai", "Google Fonts · SIL OFL (ไม่มีเชิง)", isFeaturedThai = true),
        FontCatalogEntry("Noto Serif Thai", "Google Fonts · SIL OFL (มีเชิง)", isFeaturedThai = true),
        FontCatalogEntry("Carlito", "Google Fonts · สัดส่วนเทียบเท่า Calibri"),
        FontCatalogEntry("Caladea", "Google Fonts · สัดส่วนเทียบเท่า Cambria"),
        FontCatalogEntry("Arimo", "Google Fonts · สัดส่วนเทียบเท่า Arial"),
        FontCatalogEntry("Tinos", "Google Fonts · สัดส่วนเทียบเท่า Times New Roman"),
        FontCatalogEntry("Cousine", "Google Fonts · สัดส่วนเทียบเท่า Courier New"),
        FontCatalogEntry("Source Serif 4", "ฟอนต์ฝังในตัว · SIL OFL (Serif)"),
        FontCatalogEntry("Source Sans 3", "ฟอนต์ฝังในตัว · SIL OFL (Sans)"),
        FontCatalogEntry("Inter", "ฟอนต์ฝังในตัว · SIL OFL (UI/Sans)"),
        FontCatalogEntry("JetBrains Mono", "ฟอนต์ฝังในตัว · SIL OFL (โค้ด)"),
    )

    @Volatile
    private var cachedCatalog: List<FontCatalogEntry>? = null

    fun peekCatalog(): List<FontCatalogEntry> = cachedCatalog ?: curatedFonts

    private fun buildCatalogSync(): List<FontCatalogEntry> {
        val loaded = runCatching { listFonts() }.getOrDefault(emptyList())
        val curatedNames = curatedFonts.map { it.family.lowercase() }.toSet()
        val extras = loaded
            .filter { it.lowercase() !in curatedNames }
            .distinctBy { it.lowercase() }
            .sorted()
            .map { FontCatalogEntry(it, "ฟอนต์ในเครื่อง / เพิ่มเอง") }
        return (curatedFonts + extras).also { cachedCatalog = it }
    }

    private fun userFontsDir(context: Context): File =
        File(context.filesDir, "user_fonts").apply { mkdirs() }

    suspend fun initializeAllFonts(context: Context): Int = withContext(Dispatchers.IO) {
        val blobs = mutableListOf<ByteArray>()

        // 1. Load bundled TH Sarabun New & Google Fonts from APK assets/fonts/
        val assetManager = context.assets
        val assetFiles = assetManager.list("fonts").orEmpty()
        for (name in assetFiles) {
            if (name.endsWith(".ttf", ignoreCase = true) || name.endsWith(".otf", ignoreCase = true)) {
                runCatching {
                    assetManager.open("fonts/$name").use { it.readBytes() }
                }.getOrNull()?.let { blobs.add(it) }
            }
        }

        // 2. Load any user-imported fonts
        val userFiles = userFontsDir(context).listFiles().orEmpty()
        for (f in userFiles) {
            if (f.isFile && (f.name.endsWith(".ttf", true) || f.name.endsWith(".otf", true) || f.name.endsWith(".ttc", true))) {
                runCatching { f.readBytes() }.getOrNull()?.let { blobs.add(it) }
            }
        }

        val count = initFonts(blobs).toInt()
        buildCatalogSync()
        count
    }

    suspend fun importFontFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(context, uri) ?: "custom-${System.currentTimeMillis()}.ttf"
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("ไม่สามารถอ่านไฟล์ฟอนต์ได้")
            require(bytes.size <= 32 * 1024 * 1024) { "ไฟล์ฟอนต์มีขนาดใหญ่เกิน 32 MB" }
            val added = initFonts(listOf(bytes)).toInt()
            require(added > 0) { "ไฟล์ฟอนต์ไม่ถูกต้อง หรือมีฟอนต์นี้อยู่แล้ว" }
            File(userFontsDir(context), safeName).writeBytes(bytes)
            buildCatalogSync()
            safeName
        }
    }

    suspend fun availableFamilies(): List<FontCatalogEntry> =
        cachedCatalog ?: withContext(Dispatchers.IO) { buildCatalogSync() }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }
}
