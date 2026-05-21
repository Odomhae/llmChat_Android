package com.odom.llmchat.manager

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ModelDownloadManager(private val context: Context) {

    companion object {
        private const val MODEL_URL =
            "https://huggingface.co/HuggingFaceTB/SmolLM2-1.7B-Instruct-GGUF/resolve/main/smollm2-1.7b-instruct-q4_k_m.gguf"
        const val MODEL_FILENAME = "smollm2-1.7b-instruct-q4_k_m.gguf"
    }

    val modelFile: File
        get() = File(context.filesDir, MODEL_FILENAME)

    val isDownloaded: Boolean
        get() = modelFile.exists() && modelFile.length() > 0

    suspend fun download(onProgress: (Float) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val connection = URL(MODEL_URL).openConnection() as HttpURLConnection
                connection.connect()
                val total = connection.contentLengthLong
                val dest = modelFile
                connection.inputStream.use { input ->
                    dest.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) onProgress(downloaded.toFloat() / total)
                        }
                    }
                }
                Result.success(dest)
            } catch (e: Exception) {
                modelFile.delete()
                Result.failure(e)
            }
        }
}

