
package com.nova.ai

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

object NovaApi {

    private const val API_URL =
        "https://nova-ai-backend.qinkazee00.workers.dev/api/chat"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun sendMessage(
        message: String,
        callback: (Boolean, String) -> Unit
    ) {
        executor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(API_URL)
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 60000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val body = JSONObject().apply {
                    put("message", message)
                }

                OutputStreamWriter(
                    connection.outputStream,
                    Charsets.UTF_8
                ).use {
                    it.write(body.toString())
                }

                val code = connection.responseCode

                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream.bufferedReader().use {
                    it.readText()
                }

                val json = JSONObject(response)

                val success = code in 200..299 &&
                    json.optBoolean("success", false)

                val result = if (success) {
                    json.optString("reply", "NOVA tidak memberikan jawaban.")
                } else {
                    json.optString("error", "AI request failed.")
                }

                mainHandler.post {
                    callback(success, result)
                }

            } catch (e: Exception) {
                mainHandler.post {
                    callback(
                        false,
                        "Connection error: ${e.message ?: "Unknown error"}"
                    )
                }
            } finally {
                connection?.disconnect()
            }
        }
    }
}
