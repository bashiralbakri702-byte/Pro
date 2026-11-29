package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.LogLevel
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.EditorDiagnostic
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ProAiAttachmentKind(val label: String) {
    IMAGE("صورة"),
    VIDEO("فيديو"),
    ZIP("ملف مضغوط ZIP"),
    TEXT_CODE("نص / كود"),
}

data class ProAiAttachment(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val mimeType: String,
    val kind: ProAiAttachmentKind,
    val sizeBytes: Long,
    val extractedText: String? = null,
    val imageBitmap: Bitmap? = null,
    val inlineBytes: ByteArray? = null,
    val mediaSummary: String = "",
)

enum class ProAiErrorSeverity(val label: String) {
    ERROR("خطأ"),
    WARNING("تحذير"),
    INFO("معلومة"),
}

data class ProAiStructuredErrorItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val detail: String,
    val filePath: String? = null,
    val lineNumber: Int? = null,
    val severity: ProAiErrorSeverity = ProAiErrorSeverity.ERROR,
    val source: String = "ProAi",
    val quickFixPrompt: String? = null,
)

data class ProAiSmartSuggestion(
    val id: String,
    val title: String,
    val subtitle: String,
    val prompt: String,
    val forceBuild: Boolean = false,
)

data class ProAiCodeContext(
    val projectName: String,
    val activeFilePath: String?,
    val activeFileContent: String,
    val diagnostics: List<EditorDiagnostic> = emptyList(),
    val runtimeErrorLogs: List<ExecutionLogEntity> = emptyList(),
)

object ProAiContextSuggestionEngine {

    fun buildSuggestions(context: ProAiCodeContext?): List<ProAiSmartSuggestion> {
        if (context == null || context.activeFilePath.isNullOrBlank()) return emptyList()
        val file = context.activeFilePath
        val code = context.activeFileContent
        val hasDiagnostics = context.diagnostics.any {
            it.severity == DiagnosticSeverity.ERROR || it.severity == DiagnosticSeverity.WARNING
        }
        val hasRuntimeErrors = context.runtimeErrorLogs.any { it.level == LogLevel.PHP_ERROR.name }
        val list = mutableListOf<ProAiSmartSuggestion>()

        if (hasDiagnostics || hasRuntimeErrors) {
            list += ProAiSmartSuggestion(
                id = "ctx_fix_errors",
                title = "إصلاح أخطاء $file",
                subtitle = "تحليل فوري للأخطاء النحوية والتشغيلية وإصلاحها",
                prompt = "حلّل جميع الأخطاء الحالية في الملف `$file` ضمن مشروع `${context.projectName}` وقدم الحل الدقيق والشرح المنظم خطوة بخطوة.",
            )
        }
        if (code.contains("PDO", ignoreCase = true) || code.contains("SELECT ", ignoreCase = true) || code.contains("\$_POST") || code.contains("\$_GET")) {
            list += ProAiSmartSuggestion(
                id = "ctx_security_audit",
                title = "فحص أمان PHP و SQL",
                subtitle = "حماية من SQL Injection و XSS و CSRF",
                prompt = "قم بفحص أمني احترافي للملف `$file` وتحقق من حماية SQL Injection و XSS و CSRF مع اقتراح التحسينات البرمجية اللازمة.",
            )
        }
        if (file.endsWith(".php", ignoreCase = true) || file.endsWith(".html", ignoreCase = true)) {
            list += ProAiSmartSuggestion(
                id = "ctx_upgrade_ui",
                title = "تحسين واجهة وأداء $file",
                subtitle = "رفع جودة الكود والتصميم المتجاوب",
                prompt = "اقترح تحسينات عملية لرفع أداء وتنظيم الكود وجودة واجهة المستخدم في الملف `$file`.",
            )
        }
        list += ProAiSmartSuggestion(
            id = "ctx_explain_code",
            title = "شرح منطق $file",
            subtitle = "ملخص واضح للوظائف والدوال في الملف المفتوح",
            prompt = "اشرح لي بنية الملف `$file` ووظيفة أهم الدوال والمتغيرات فيه باختصار ووضوح.",
        )
        return list.take(4)
    }

    fun buildStructuredErrors(
        codeContext: ProAiCodeContext?,
        cloudErrorMessage: String?,
    ): List<ProAiStructuredErrorItem> {
        val items = mutableListOf<ProAiStructuredErrorItem>()

        if (!cloudErrorMessage.isNullOrBlank()) {
            val isAppCheck = cloudErrorMessage.contains("App Check", ignoreCase = true)
            val isNetwork = cloudErrorMessage.contains("الإنترنت") || cloudErrorMessage.contains("مهلة")
            items += ProAiStructuredErrorItem(
                id = "cloud_err_${cloudErrorMessage.hashCode()}",
                title = when {
                    isAppCheck -> "تعذر التحقق الأمني السحابي (App Check)"
                    isNetwork -> "مشكلة في الاتصال بالشبكة"
                    else -> "تنبيه من محرك ProAi السحابي"
                },
                detail = cloudErrorMessage,
                severity = ProAiErrorSeverity.ERROR,
                source = "ProAi Cloud",
                quickFixPrompt = null,
            )
        }

        if (codeContext != null) {
            val file = codeContext.activeFilePath
            codeContext.diagnostics
                .filter { it.severity == DiagnosticSeverity.ERROR || it.severity == DiagnosticSeverity.WARNING }
                .take(8)
                .forEachIndexed { idx, diag ->
                    items += ProAiStructuredErrorItem(
                        id = "diag_${file}_${diag.line}_$idx",
                        title = if (diag.severity == DiagnosticSeverity.ERROR) "خطأ نحوي في السطر ${diag.line}" else "تحذير في السطر ${diag.line}",
                        detail = diag.message,
                        filePath = file,
                        lineNumber = diag.line,
                        severity = if (diag.severity == DiagnosticSeverity.ERROR) ProAiErrorSeverity.ERROR else ProAiErrorSeverity.WARNING,
                        source = diag.source,
                        quickFixPrompt = "أصلح هذا الخطأ في الملف `${file ?: "index.php"}` عند السطر ${diag.line}: ${diag.message}",
                    )
                }

            codeContext.runtimeErrorLogs
                .filter { it.level == LogLevel.PHP_ERROR.name }
                .take(5)
                .forEachIndexed { idx, log ->
                    items += ProAiStructuredErrorItem(
                        id = "runtime_${log.id}_$idx",
                        title = "خطأ تشغيل PHP" + (log.lineNumber?.let { " • سطر $it" } ?: ""),
                        detail = log.message,
                        filePath = log.filePath ?: file,
                        lineNumber = log.lineNumber,
                        severity = ProAiErrorSeverity.ERROR,
                        source = "PHP 8.3 Runtime",
                        quickFixPrompt = "لدي خطأ تشغيل PHP في `${log.filePath ?: file ?: "index.php"}` (السطر ${log.lineNumber ?: "?"}): ${log.message}. ما سببه وكيف أصلحه؟",
                    )
                }
        }

        return items
    }
}

object ProAiAttachmentProcessor {

    private const val MAX_TEXT_CHARS = 24_000
    private const val MAX_ZIP_FILES = 15
    private const val MAX_ZIP_TOTAL_CHARS = 36_000
    private const val MAX_INLINE_VIDEO_BYTES = 8L * 1024L * 1024L // 8MB safe inline limit
    private const val MAX_IMAGE_EDGE_PX = 1024

    fun loadFromUri(
        context: Context,
        uri: Uri,
        kindHint: ProAiAttachmentKind? = null,
    ): Result<ProAiAttachment> = runCatching {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
        val (displayName, reportedSize) = queryDisplayNameAndSize(context, uri)
        val lowerName = displayName.lowercase()

        val kind = kindHint ?: when {
            rawMime.startsWith("image/") || lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerName.endsWith(".webp") ->
                ProAiAttachmentKind.IMAGE
            rawMime.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".webm") || lowerName.endsWith(".mov") || lowerName.endsWith(".mkv") ->
                ProAiAttachmentKind.VIDEO
            rawMime.contains("zip") || lowerName.endsWith(".zip") ->
                ProAiAttachmentKind.ZIP
            else -> ProAiAttachmentKind.TEXT_CODE
        }

        when (kind) {
            ProAiAttachmentKind.IMAGE -> {
                val bitmap = decodeScaledBitmap(context, uri, MAX_IMAGE_EDGE_PX)
                    ?: error("تعذر قراءة الصورة المحددة.")
                ProAiAttachment(
                    displayName = displayName,
                    mimeType = rawMime.ifBlank { "image/jpeg" },
                    kind = ProAiAttachmentKind.IMAGE,
                    sizeBytes = reportedSize.coerceAtLeast(bitmap.byteCount.toLong()),
                    imageBitmap = bitmap,
                    mediaSummary = "${bitmap.width}×${bitmap.height}px",
                )
            }

            ProAiAttachmentKind.VIDEO -> {
                val bytes = if (reportedSize in 1..MAX_INLINE_VIDEO_BYTES) {
                    resolver.openInputStream(uri)?.use { readBoundedBytes(it, MAX_INLINE_VIDEO_BYTES.toInt()) }
                } else {
                    null
                }
                var frameBitmap: Bitmap? = null
                var durationSec: Long? = null
                runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        durationSec = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull()?.div(1000L)
                        if (bytes == null) {
                            frameBitmap = retriever.getFrameAtTime(0L)
                        }
                    } finally {
                        retriever.release()
                    }
                }
                val summary = buildString {
                    if (durationSec != null) append("${durationSec}s • ")
                    append(formatFileSize(reportedSize))
                    if (bytes == null) append(" (إطار معاينة)")
                }
                ProAiAttachment(
                    displayName = displayName,
                    mimeType = rawMime.ifBlank { "video/mp4" },
                    kind = ProAiAttachmentKind.VIDEO,
                    sizeBytes = reportedSize,
                    imageBitmap = frameBitmap,
                    inlineBytes = bytes,
                    mediaSummary = summary,
                )
            }

            ProAiAttachmentKind.ZIP -> {
                val extracted = resolver.openInputStream(uri)?.use { stream ->
                    extractZipForPrompt(stream)
                } ?: error("تعذر فتح الملف المضغوط ZIP.")
                ProAiAttachment(
                    displayName = displayName,
                    mimeType = "application/zip",
                    kind = ProAiAttachmentKind.ZIP,
                    sizeBytes = reportedSize,
                    extractedText = extracted.promptBody,
                    mediaSummary = "${extracted.totalEntries} ملف في الأرشيف",
                )
            }

            ProAiAttachmentKind.TEXT_CODE -> {
                val text = resolver.openInputStream(uri)?.use { stream ->
                    val rawBytes = readBoundedBytes(stream, MAX_TEXT_CHARS * 2)
                    String(rawBytes, Charsets.UTF_8).take(MAX_TEXT_CHARS)
                } ?: error("تعذر قراءة الملف النصي.")
                ProAiAttachment(
                    displayName = displayName,
                    mimeType = rawMime.ifBlank { "text/plain" },
                    kind = ProAiAttachmentKind.TEXT_CODE,
                    sizeBytes = reportedSize.coerceAtLeast(text.length.toLong()),
                    extractedText = text,
                    mediaSummary = "${text.lines().size} سطر",
                )
            }
        }
    }

    data class ZipExtractionSummary(
        val totalEntries: Int,
        val extractedTextFiles: Int,
        val promptBody: String,
    )

    /**
     * Safely reads text/code files from a ZIP archive with strict ZIP-Slip path sanitization
     * and bounded character quotas so ProAi can inspect uploaded project archives safely.
     */
    fun extractZipForPrompt(inputStream: InputStream): ZipExtractionSummary {
        val sb = StringBuilder()
        val entryNames = mutableListOf<String>()
        var extractedFiles = 0
        var totalChars = 0

        ZipInputStream(inputStream).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val rawName = entry.name.replace('\\', '/').trimStart('/')
                val isUnsafe = rawName.isBlank() || rawName.contains("..") || rawName.startsWith("/")
                if (!entry.isDirectory && !isUnsafe) {
                    entryNames += rawName
                    if (extractedFiles < MAX_ZIP_FILES && totalChars < MAX_ZIP_TOTAL_CHARS && isTextLikeFile(rawName)) {
                        val remaining = (MAX_ZIP_TOTAL_CHARS - totalChars).coerceAtLeast(0)
                        val bytes = readBoundedBytes(zis, (remaining * 2).coerceAtMost(16_384))
                        val content = String(bytes, Charsets.UTF_8).take(remaining.coerceAtMost(6_000))
                        if (content.isNotBlank()) {
                            sb.appendLine("--- ZIP FILE: $rawName ---")
                            sb.appendLine(content)
                            sb.appendLine()
                            totalChars += content.length
                            extractedFiles++
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val header = buildString {
            appendLine("ZIP Archive Contents (${entryNames.size} files):")
            entryNames.take(40).forEach { appendLine("- $it") }
            if (entryNames.size > 40) appendLine("... (+${entryNames.size - 40} more)")
            appendLine()
            append(sb)
        }
        return ZipExtractionSummary(
            totalEntries = entryNames.size,
            extractedTextFiles = extractedFiles,
            promptBody = header.trim(),
        )
    }

    private fun isTextLikeFile(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext in setOf(
            "php", "html", "htm", "css", "js", "ts", "json", "sql", "xml", "md", "txt",
            "yml", "yaml", "env", "ini", "htaccess", "svg", "csv", "py", "kt", "java",
        )
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) {
            return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
        var sampleSize = 1
        while ((w / sampleSize) > maxEdge || (h / sampleSize) > maxEdge) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
        }
        return name to size
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> "${bytes / 1024L}KB"
        else -> String.format("%.1fMB", bytes / (1024.0 * 1024.0))
    }
}

object ProAiExportHelper {

    fun writeProjectZip(project: GeneratedPhpProject, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zos ->
            project.files.forEach { file ->
                val safeName = file.path.replace('\\', '/').trimStart('/').ifBlank { "index.php" }
                zos.putNextEntry(ZipEntry(safeName))
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
    }

    fun exportProjectToCacheZip(context: Context, project: GeneratedPhpProject): File {
        val dir = File(context.cacheDir, "proai_exports").apply { mkdirs() }
        val safeBase = project.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').ifBlank { "proai_project" }
        val zipFile = File(dir, "$safeBase.zip")
        FileOutputStream(zipFile).use { writeProjectZip(project, it) }
        return zipFile
    }
}
