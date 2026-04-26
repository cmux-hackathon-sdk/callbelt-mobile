package com.hackathon.spamshield.service

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import android.util.Log
import com.hackathon.spamshield.MainActivity
import com.hackathon.spamshield.audio.AudioRecorder
import com.hackathon.spamshield.stt.DeepgramSttClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SentinelInCallService : InCallService() {

    companion object {
        var currentCall: Call? = null
        var instance: SentinelInCallService? = null
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private lateinit var audioRecorder: AudioRecorder
    private val sttClient = DeepgramSttClient()

    override fun onCreate() {
        super.onCreate()
        instance = this
        audioRecorder = AudioRecorder(this)
        
        // STT 결과 수신 및 로그 출력
        serviceScope.launch {
            sttClient.transcriptFlow.collect { json ->
                val transcript = com.hackathon.spamshield.stt.DeepgramParser.parse(json)
                if (!transcript.isNullOrBlank()) {
                    Log.d("SentinelInCallService", ">>> TRANSCRIPT: $transcript")
                }
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        Log.d("SentinelInCallService", "Call Added: ${call.state}")
        currentCall = call
        call.registerCallback(callCallback)

        if (call.state == Call.STATE_RINGING) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            startActivity(intent)
        }
    }

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            Log.d("SentinelInCallService", "State: $state")
            when (state) {
                Call.STATE_ACTIVE -> startStt() // 통화가 연결되면 즉시 STT 시작
                Call.STATE_DISCONNECTED -> stopStt() // 통화가 종료되면 중지
            }
        }
    }

    private fun startStt() {
        Log.d("SentinelInCallService", "Starting STT directly from InCallService")
        serviceScope.launch {
            sttClient.connect()
            audioRecorder.startRecording { data ->
                serviceScope.launch {
                    sttClient.sendAudio(data)
                }
            }
        }
    }

    private fun stopStt() {
        Log.d("SentinelInCallService", "Stopping STT")
        audioRecorder.stopRecording()
        serviceScope.launch {
            sttClient.disconnect()
        }
    }

    fun setSpeakerphone(on: Boolean) {
        if (on) {
            setAudioRoute(android.telecom.CallAudioState.ROUTE_SPEAKER)
        } else {
            setAudioRoute(android.telecom.CallAudioState.ROUTE_EARPIECE)
        }
    }

    override fun onDestroy() {
        stopStt()
        serviceScope.cancel()
        instance = null
        super.onDestroy()
    }
}
