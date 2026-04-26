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

        // 스펙 반영: model=nova-3, endpointing=false, smart_format=true
        val fullUrl = "wss://api.deepgram.com/v1/listen?encoding=linear16&sample_rate=16000&channels=1&model=nova-3&language=ko&smart_format=true&endpointing=false"
        Log.d("DeepgramSttClient", "Connecting to: $fullUrl")

        try {
            session = client.webSocketSession {
                url(fullUrl)
                header(HttpHeaders.Authorization, "Token $apiKey")
            }
            Log.d("DeepgramSttClient", "WebSocket connected successfully")

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    session?.let { currentSession ->
                        for (frame in currentSession.incoming) {
                            when (frame) {
                                is Frame.Text -> {
                                    val text = frame.readText()
                                    // 상세 로그: 스크립트의 jq 분석 구조와 매칭 확인용
                                    Log.d("DeepgramSttClient", "Raw JSON: $text")
                                    _transcriptFlow.emit(text)
                                }
                                is Frame.Close -> {
                                    Log.d("DeepgramSttClient", "WebSocket Closed: ${frame.readReason()}")
                                }
                                else -> {}
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("DeepgramSttClient", "Error in incoming loop: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("DeepgramSttClient", "Connection error: ${e.message}")
            e.printStackTrace()
        }
    }

    suspend fun sendAudio(data: ByteArray) {
        try {
            if (session != null && session?.isActive == true) {
                // Log.v("DeepgramSttClient", "Sending audio chunk: ${data.size} bytes")
                session?.send(Frame.Binary(true, data))
            } else {
                Log.w("DeepgramSttClient", "Cannot send audio: Session is null or not active")
            }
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
