package com.ravisileb.podklad

import android.content.Context
import java.io.File
import java.nio.charset.Charset

object CsvStorage {
    private const val FOLDER_NAME = "Podklad"
    private val bundledAssetDirectories = listOf("sample-data", "csv")

    private fun appDirectory(context: Context): File {
        val dir = File(context.filesDir, FOLDER_NAME)
        dir.mkdirs()
        return dir
    }

    fun directories(context: Context): List<File> = listOf(appDirectory(context))

    fun directory(context: Context): File = appDirectory(context)

    fun normalizeCsvText(raw: String): String {
        if (raw.isEmpty()) return raw

        return raw
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun decodeCsvText(bytes: ByteArray): String {
        val utf8Text = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull()
        if (!utf8Text.isNullOrBlank() && !utf8Text.contains("\uFFFD") && !utf8Text.contains("��")) {
            return normalizeCsvText(utf8Text)
        }

        val candidates = listOf(
            "windows-1250",
            "ISO-8859-2",
            "windows-1252",
            "UTF-8",
        )

        for (charsetName in candidates) {
            val decoded = runCatching { String(bytes, Charset.forName(charsetName)) }.getOrNull() ?: continue
            if (decoded.contains("\uFFFD") || decoded.contains("��")) {
                continue
            }
            val normalized = normalizeCsvText(decoded)
            if (normalized.isNotBlank()) return normalized
        }

        return normalizeCsvText(utf8Text.orEmpty())
    }

    fun ensureBundledCsvFiles(context: Context) {
        val targetDir = appDirectory(context)
        targetDir.mkdirs()

        bundledAssetDirectories.forEach { directoryName ->
            val assetFiles = runCatching { context.assets.list(directoryName) }
                .getOrNull()
                ?.filter { it.lowercase().endsWith(".csv") }
                .orEmpty()

            assetFiles.forEach { fileName ->
                val targetFile = File(targetDir, fileName)
                val bytes = runCatching { context.assets.open("$directoryName/$fileName").readBytes() }.getOrNull() ?: return@forEach
                val normalized = decodeCsvText(bytes)
                targetFile.writeText(normalized, Charsets.UTF_8)
            }
        }
    }

    fun listCsvFiles(context: Context): List<String> {
        val files = runCatching { appDirectory(context).listFiles() }
            .getOrNull()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".csv") }
            ?.map { it.name }
            ?.distinct()
            ?.sorted()
            .orEmpty()

        if (files.isNotEmpty()) {
            return files
        }

        return bundledAssetDirectories
            .flatMap { directoryName ->
                runCatching { context.assets.list(directoryName) }
                    .getOrNull()
                    ?.filter { it.lowercase().endsWith(".csv") }
                    .orEmpty()
            }
            .distinct()
            .sorted()
    }

    fun readCsv(context: Context, fileName: String): String {
        val internalFile = File(appDirectory(context), fileName)
        if (internalFile.exists()) {
            return runCatching { decodeCsvText(internalFile.readBytes()) }.getOrElse { "" }
        }

        for (directoryName in bundledAssetDirectories) {
            val assetPath = "$directoryName/$fileName"
            val stream = runCatching { context.assets.open(assetPath) }.getOrNull() ?: continue
            return stream.use { decodeCsvText(it.readBytes()) }
        }

        throw IllegalArgumentException("CSV file not found: $fileName")
    }

    fun writeCsv(context: Context, fileName: String, content: String) {
        val target = File(appDirectory(context), fileName)
        target.parentFile?.mkdirs()
        val normalized = normalizeCsvText(content)
        runCatching { target.writeText(normalized, Charsets.UTF_8) }
    }

    fun deleteCsv(context: Context, fileName: String): Boolean {
        val target = File(appDirectory(context), fileName)
        return target.exists() && target.isFile && runCatching { target.delete() }.getOrDefault(false)
    }

    fun displayName(fileName: String): String {
        return if (fileName.lowercase().endsWith(".csv")) {
            fileName.substring(0, fileName.length - 4)
        } else {
            fileName
        }
    }
}
