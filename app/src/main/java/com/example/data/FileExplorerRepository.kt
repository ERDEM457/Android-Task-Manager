package com.example.data

import android.content.Context
import android.os.Environment
import com.example.model.AppProcessInfo
import com.example.model.FilePreviewResult
import com.example.model.PackageFileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class FileExplorerRepository(private val context: Context) {

    fun selfAppDataPath(): String =
        context.filesDir.parentFile?.absolutePath ?: context.filesDir.absolutePath

    fun externalStoragePath(): String =
        runCatching { Environment.getExternalStorageDirectory().absolutePath }
            .getOrDefault("/sdcard")

    suspend fun listDirectory(
        path: String,
        knownApps: List<AppProcessInfo> = emptyList(),
    ): List<PackageFileEntry> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val rawChildren = runCatching { dir.listFiles() }.getOrNull()

        if (!rawChildren.isNullOrEmpty()) {
            return@withContext rawChildren
                .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
                .map { it.toEntry() }
        }

        // Android SELinux hides / and /data/app directory listing on non-root devices,
        // so synthesize accessible mount points and PackageManager-exposed app folders.
        if (path == "/") {
            val standardRoots = listOf(
                "/system",
                "/system/app",
                "/system/priv-app",
                "/vendor",
                "/product",
                "/proc",
                "/sys",
                "/etc",
                externalStoragePath(),
                selfAppDataPath(),
            )
            return@withContext standardRoots
                .map { File(it) }
                .filter { it.exists() }
                .distinctBy { it.absolutePath }
                .map { it.toEntry() }
        }

        if (path == "/data/app" && knownApps.isNotEmpty()) {
            return@withContext knownApps
                .mapNotNull { it.sourceDir }
                .mapNotNull { File(it).parentFile }
                .distinctBy { it.absolutePath }
                .sortedBy { it.name.lowercase() }
                .map { it.toEntry() }
        }

        emptyList()
    }

    suspend fun previewFile(path: String): FilePreviewResult = withContext(Dispatchers.IO) {
        val file = File(path)
        val size = runCatching { file.length() }.getOrDefault(0L)
        if (!file.exists() || !file.canRead()) {
            return@withContext FilePreviewResult(
                fileName = file.name,
                fullPath = file.absolutePath,
                sizeBytes = size,
                isBinary = true,
                content = "",
            )
        }

        val bytes = runCatching {
            file.inputStream().use { input ->
                val buffer = ByteArray(MAX_PREVIEW_BYTES)
                val read = input.read(buffer)
                if (read <= 0) ByteArray(0) else buffer.copyOf(read)
            }
        }.getOrDefault(ByteArray(0))

        val isBinary = isLikelyBinary(file.name, bytes)
        val text = if (isBinary) "" else bytes.decodeToString()

        FilePreviewResult(
            fileName = file.name,
            fullPath = file.absolutePath,
            sizeBytes = size,
            isBinary = isBinary,
            content = text,
        )
    }

    private fun File.toEntry(): PackageFileEntry {
        return PackageFileEntry(
            name = name.ifEmpty { absolutePath },
            path = absolutePath,
            sizeBytes = if (isDirectory) 0L else runCatching { length() }.getOrDefault(0L),
            isDirectory = isDirectory,
            lastModifiedMs = runCatching { lastModified() }.getOrDefault(0L),
            canRead = runCatching { canRead() }.getOrDefault(false),
            canWrite = runCatching { canWrite() }.getOrDefault(false),
            canExecute = runCatching { canExecute() }.getOrDefault(false),
        )
    }

    private fun isLikelyBinary(name: String, bytes: ByteArray): Boolean {
        val lower = name.lowercase()
        if (lower.endsWith(".apk") || lower.endsWith(".so") || lower.endsWith(".dex") ||
            lower.endsWith(".odex") || lower.endsWith(".vdex") || lower.endsWith(".art") ||
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp") ||
            lower.endsWith(".zip") || lower.endsWith(".jar")
        ) {
            return true
        }
        if (bytes.isEmpty()) return false
        var controlCount = 0
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            if (code == 0) return true
            if (code < 0x09 || (code in 0x0E..0x1F)) {
                controlCount++
            }
        }
        return controlCount.toFloat() / bytes.size.toFloat() > 0.1f
    }

    companion object {
        private const val MAX_PREVIEW_BYTES = 64 * 1024
    }
}
