package com.example.paysound.service

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

class AudioCacheManager(context: Context) {

    private val cacheDir: String = "${context.cacheDir}/voice_alerts"

    fun saveAudio(amount: String, currency: String, voiceType: String, language: String, audioBytes: ByteArray): Uri {
        val dir = File(cacheDir)
        if (!dir.exists()) dir.mkdirs()

        val hash = "$amount$currency${voiceType}${language}".hashCode()
        val fileName = "audio_v1_($hash).wav"
        val file = File("$cacheDir/$fileName")

        FileOutputStream(file).use { it.write(audioBytes) }
        return Uri.fromFile(file)
    }

    fun getCachedAudio(amount: String, currency: String, voiceType: String, language: String): Uri? {
        val hash = "$amount$currency${voiceType}${language}".hashCode()
        val fileName = "audio_v1_($hash).wav"
        val file = File("$cacheDir/$fileName")
        return if (file.exists()) Uri.fromFile(file) else null
    }

    fun cleanupIfNeeded() {
        val dir = File(cacheDir)
        if (!dir.exists()) return

        val files = dir.listFiles() ?: return
        if (files.isEmpty()) return

        val totalSize = files.sumOf { it.length() }
        val threshold = 3L * 1024 * 1024 * 1024

        if (totalSize >= threshold) {
            val deleteCount = (files.size * 0.3).toInt()
            if (deleteCount > 0) {
                files.sortBy { it.lastModified() }
                for (i in 0 until deleteCount) {
                    try { files[i].delete() } catch (_: Exception) {}
                }
            }
        }
    }

    fun hasEnoughDiskSpace(): Boolean {
        val dir = File(cacheDir)
        if (!dir.exists()) dir.mkdirs()
        return dir.usableSpace > 2L * 1024 * 1024 * 1024
    }

    fun clearCache() {
        val dir = File(cacheDir)
        if (dir.exists()) {
            dir.listFiles()?.forEach { it.delete() }
        }
    }
}
