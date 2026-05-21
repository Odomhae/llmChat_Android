package com.odom.llmchat.repository

import io.shubham0204.smollm.SmolLM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SmolLMRepository {

    private val smolLM = SmolLM()

    suspend fun load(modelPath: String, systemPrompt: String) = withContext(Dispatchers.IO) {
        smolLM.load(
            modelPath,
            SmolLM.InferenceParams(
                temperature = 0.8f,
                minP = 0.1f,
                storeChats = true,
                numThreads = 4
            )
        )
        smolLM.addSystemPrompt(systemPrompt)
    }

    suspend fun sendMessage(userMessage: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            smolLM.addUserMessage(userMessage)
            val sb = StringBuilder()
            smolLM.getResponseAsFlow(userMessage).collect { token ->
                if (token != "[EOG]") sb.append(token)
            }
            Result.success(sb.toString().trim())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun close() = smolLM.close()
}

