package com.jarvis.assistant.network

import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.model.ActionParams
import com.jarvis.assistant.model.BackendChatResponse
import com.jarvis.assistant.model.ChatMessage
import com.jarvis.assistant.model.DeviceTelemetry
import com.jarvis.assistant.model.JarvisIntent
import com.jarvis.assistant.model.JarvisLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiBackendClient {

    suspend fun sendChat(
        message: String,
        language: JarvisLanguage,
        history: List<ChatMessage>,
        telemetry: DeviceTelemetry,
        flashlightOn: Boolean,
        remindersCount: Int
    ): Result<BackendChatResponse> = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.BACKEND_BASE_URL.trimEnd('/')
        if (baseUrl.contains("YOUR_JARVIS_BACKEND_URL")) {
            return@withContext Result.failure(
                IllegalStateException("Backend URL not configured yet. Using offline command mode.")
            )
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL("$baseUrl/api/jarvis/chat")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }

            val historyArray = JSONArray()
            history.takeLast(8).forEach { entry ->
                historyArray.put(
                    JSONObject().apply {
                        put("role", if (entry.isUser) "user" else "assistant")
                        put("text", entry.text)
                    }
                )
            }

            val deviceJson = JSONObject().apply {
                put("batteryLevel", telemetry.batteryPercent)
                put("isCharging", telemetry.isCharging)
                put("availableRamMb", telemetry.availableRamMb)
                put("totalRamMb", telemetry.totalRamMb)
                put("freeStorageGb", telemetry.freeStorageGb)
                put("networkType", telemetry.networkLabel)
                put("flashlightOn", flashlightOn)
                put("remindersCount", remindersCount)
            }

            val payload = JSONObject().apply {
                put("message", message)
                put("language", language.code)
                put("history", historyArray)
                put("deviceContext", deviceJson)
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            }.orEmpty()

            if (statusCode !in 200..299) {
                val errMsg = runCatching { JSONObject(body).optString("error") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Server error ($statusCode)"
                return@withContext Result.failure(RuntimeException(errMsg))
            }

            val json = JSONObject(body)
            val paramsJson = json.optJSONObject("actionParams") ?: JSONObject()

            val response = BackendChatResponse(
                reply = json.optString("reply", "Ji, main samajh gaya."),
                intent = JarvisIntent.fromString(json.optString("intent")),
                actionParams = ActionParams(
                    targetApp = paramsJson.optString("targetApp", ""),
                    contactName = paramsJson.optString("contactName", ""),
                    phoneNumber = paramsJson.optString("phoneNumber", ""),
                    smsBody = paramsJson.optString("smsBody", ""),
                    reminderTitle = paramsJson.optString("reminderTitle", ""),
                    reminderTime = paramsJson.optString("reminderTime", "")
                ),
                model = json.optString("model", "gemini-4-hydrogen")
            )

            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }
}
