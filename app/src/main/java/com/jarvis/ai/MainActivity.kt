
package com.jarvis.ai

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private var tts: TextToSpeech? = null
    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var output: TextView
    private lateinit var input: EditText
    private lateinit var sendButton: Button

    private val workerUrl =
        "https://jarvis-ai-brain.khanahmedtahsan.workers.dev"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setPitch(0.75f)
                tts?.setSpeechRate(0.85f)
            }
        }

        createInterface()
    }

    private fun createInterface() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 20)
            setBackgroundColor(Color.rgb(10, 15, 25))
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S AI"
            textSize = 28f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        output = TextView(this).apply {
            text = "Hello! I am JARVIS. How can I help you?"
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(12, 30, 12, 30)
        }

        val scroll = ScrollView(this)
        scroll.addView(output)

        input = EditText(this).apply {
            hint = "Ask JARVIS anything..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
        }

        sendButton = Button(this).apply {
            text = "SEND TO JARVIS"
            setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isNotEmpty()) askJarvis(message)
            }
        }

        layout.addView(title)
        layout.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        layout.addView(input)
        layout.addView(sendButton)

        setContentView(layout)
    }

    private fun askJarvis(message: String) {
        output.text = "JARVIS is thinking..."
        sendButton.isEnabled = false

        executor.execute {
            try {
                val connection =
                    URL(workerUrl).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type", "application/json"
                )

                val json = JSONObject()
                json.put("message", message)

                connection.outputStream.use {
                    it.write(json.toString().toByteArray())
                }

                val code = connection.responseCode

                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""

                if (code !in 200..299) {
                    throw Exception("Server error: $code $response")
                }

                val reply = JSONObject(response).optString(
                    "reply",
                    "No reply received from AI."
                )

                connection.disconnect()

                runOnUiThread {
                    output.text = "JARVIS:\n\n$reply"
                    tts?.speak(
                        reply,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "jarvis_reply"
                    )
                    sendButton.isEnabled = true
                    input.text.clear()
                }

            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Connection error: ${e.message}"
                    sendButton.isEnabled = true
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        executor.shutdown()
        super.onDestroy()
    }
}
