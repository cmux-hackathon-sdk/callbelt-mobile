package com.hackathon.spamshield.stt

import android.util.Log
import com.hackathon.spamshield.BuildConfig
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class DeepgramSttClient {
    private val client = HttpClient {
        install(WebSockets)
    }

    private var session: DefaultClientWebSocketSession? = null
    private val _transcriptFlow = MutableSharedFlow<String>()
    val transcriptFlow: SharedFlow<String> = _transcriptFlow

    private val apiKey = BuildConfig.DEEPGRAM_API_KEY

    suspend fun connect() {
        if (apiKey.isEmpty() || apiKey == "null") {
            Log.e("DeepgramSttClient", "API Key is empty! Please check local.properties")
            return
        }

        try {
            session = client.webSocketSession {
                url("wss://api.deepgram.com/v1/listen?encoding=linear16&sample_rate=16000&channels=1&model=nova-2&language=ko")
                header(HttpHeaders.Authorization, "Token $apiKey")
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    session?.let { currentSession ->
                        for (frame in currentSession.incoming) {
                            if (frame is Frame.Text) {
                                val text = frame.readText()
                                Log.d("DeepgramSttClient", "Received: $text")
                                _transcriptFlow.emit(text)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("DeepgramSttClient", "Error receiving: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("DeepgramSttClient", "Connection error: ${e.message}")
            e.printStackTrace()
        }
    }

    suspend fun sendAudio(data: ByteArray) {
        try {
            session?.send(Frame.Binary(true, data))
        } catch (e: Exception) {
            Log.e("DeepgramSttClient", "Error sending audio: ${e.message}")
        }
    }

    suspend fun disconnect() {
        try {
            session?.close()
        } catch (e: Exception) {
            Log.e("DeepgramSttClient", "Error disconnecting: ${e.message}")
        } finally {
            session = null
        }
    }
}
