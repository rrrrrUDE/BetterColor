package com.rrrrrude.bettercolor.data

import android.content.Context
import android.util.Log
import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppLogs(context: Context) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val current = File(context.filesDir, "bettercolor.log")
    private val previous = File(context.filesDir, "bettercolor-previous.log")
    private val exportDir = File(context.cacheDir, "log-exports")

    fun info(message: String) = write("INFO", message)

    fun write(level: String, message: String) {
        scope.launch {
            runCatching {
                if (current.length() >= 128 * 1024) {
                    current.copyTo(previous, overwrite = true)
                    current.writeText("")
                }
                current.appendText("${Instant.now()} $level ${message.replace('\n', ' ')}\n")
            }.onFailure { Log.w("BetterColor", "Unable to write the app log", it) }
        }
    }

    suspend fun archive(): File = withContext(dispatcher) {
        exportDir.mkdirs()
        val expiry = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        exportDir.listFiles()?.filter { it.lastModified() < expiry }?.forEach { it.delete() }
        val archive = File.createTempFile("BetterColor-logs-", ".zip", exportDir)
        try {
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                listOf(previous, current).filter { it.isFile }.forEach { log ->
                    zip.putNextEntry(ZipEntry(log.name))
                    log.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            archive
        } catch (error: Exception) {
            archive.delete()
            throw error
        }
    }

    fun cachedArchive(name: String): File = File(exportDir, name)

    suspend fun recentDebug(): String = withContext(dispatcher) {
        try {
            listOf(previous, current).filter { it.isFile }
                .flatMap { it.readLines() }.filter { it.substringAfter(' ').startsWith("DEBUG ") }
                .takeLast(50).joinToString("\n")
        } catch (error: java.io.IOException) {
            Log.w("BetterColor", "Unable to read the app log", error)
            ""
        }
    }
}
