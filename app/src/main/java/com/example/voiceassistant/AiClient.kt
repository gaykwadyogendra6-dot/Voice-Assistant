package com.example.voiceassistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends free-form questions (anything the CommandParser couldn't match to a
 * fixed action) to the Claude API and returns a short spoken-friendly answer.
 *
 * IMPORTANT: The API key is read from BuildConfig.AI_API_KEY, which in turn is
 * loaded from local.properties at build time - it is never hardcoded here and
 * never committed to source control. See local.properties.example.
 *
 * For a production app, route this through your own backend server instead of
 * calling the API directly from the device, so the key never ships inside the APK.
 */
object AiClient {

    suspend fun ask(question: String): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.AI_API_KEY
        if (apiKey.isBlank()) {
            return@withContext "AI जवाब के लिए API key सेट नहीं है। local.properties में AI_API_KEY जोड़ें।"
        }

        try {
            val url = URL(BuildConfig.AI_API_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-api-key", apiKey)
            connection.setRequestProperty("anthropic-version", "2023-06-01")
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 20000

            val messages = JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", "इस सवाल का बहुत छोटा, बोलचाल वाला जवाब दो (2-3 वाक्यों में): $question")
                }
            )

            val body = JSONObject().apply {
                put("model", "claude-sonnet-4-6")
                put("max_tokens", 300)
                put("messages", messages)
            }

            OutputStreamWriter(connection.outputStream).use { it.write(body.toString()) }

            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext "AI से जवाब नहीं मिल पाया (कोड $responseCode)"
            }

            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            val content = json.optJSONArray("content")
            val textBlock = content?.optJSONObject(0)?.optString("text")

            textBlock?.takeIf { it.isNotBlank() } ?: "माफ़ करें, जवाब नहीं मिला"
        } catch (e: Exception) {
            "इंटरनेट कनेक्शन में समस्या है, फिर कोशिश करें"
        }
    }
}
