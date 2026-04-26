package com.hackathon.spamshield.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

class AudioRecorder(private val context: Context? = null) {
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val audioManager = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat) * 2

    @SuppressLint("MissingPermission")
    fun startRecording(onAudioData: (ByteArray) -> Unit) {
        if (isRecording) return
        
        try {
            // 통화 중 마이크 우선순위를 얻기 위한 설정
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            enableSpeakerphone(true)

            // 안드로이드 10+ 대응을 위한 Builder 방식 사용
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val audioFormatObj = AudioFormat.Builder()
                .setEncoding(audioFormat)
                .setSampleRate(sampleRate)
                .setChannelMask(channelConfig)
                .build()

            // 여러 소스를 순차적으로 시도 (안드로이드 15 최적화)
            val sourcesToTry = listOf(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, // 1순위
                MediaRecorder.AudioSource.VOICE_RECOGNITION,   // 2순위
                MediaRecorder.AudioSource.MIC                 // 3순위
            )

            var initialized = false
            for (source in sourcesToTry) {
                try {
                    // AudioRecord.Builder의 올바른 메서드 사용
                    audioRecord = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        AudioRecord.Builder()
                            .setAudioSource(source)
                            .setAudioFormat(audioFormatObj)
                            .setBufferSizeInBytes(bufferSize)
                            .build()
                    } else {
                        @Suppress("DEPRECATION")
                        AudioRecord(
                            source,
                            sampleRate,
                            channelConfig,
                            audioFormat,
                            bufferSize
                        )
                    }

                    if (audioRecord?.state == AudioRecord.STATE_INITIALIZED) {
                        Log.d("AudioRecorder", "Initialized with source: $source")
                        initialized = true
                        break
                    }
                } catch (e: Exception) {
                    Log.w("AudioRecorder", "Source $source not available")
                }
            }

            if (!initialized) {
                Log.e("AudioRecorder", "Failed to initialize any audio source")
                return
            }

            audioRecord?.startRecording()
            isRecording = true

            Thread {
                // 통화 세션과 동기화될 수 있도록 약간의 대기 후 데이터 읽기
                Thread.sleep(1000)
                Log.d("AudioRecorder", "Data read loop started")

                val buffer = ByteArray(bufferSize)
                val shorts = ShortArray(bufferSize / 2)
                
                while (isRecording) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts, 0, read / 2)
                        val amplitude = calculateRMS(shorts, read / 2)
                        
                        if (System.currentTimeMillis() % 2000 < 100) {
                            Log.d("AudioRecorder", "IN-CALL RMS: $amplitude")
                        }
                        
                        onAudioData(buffer.copyOf(read))
                    }
                }
            }.start()
        } catch (e: Exception) {
            Log.e("AudioRecorder", "Error: ${e.message}")
        }
    }

    private fun enableSpeakerphone(enable: Boolean) {
        audioManager?.let { am ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (enable) {
                        val speakerDevice = am.availableCommunicationDevices.firstOrNull { 
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER 
                        }
                        speakerDevice?.let { am.setCommunicationDevice(it) }
                    } else {
                        am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = enable
                }
            } catch (e: Exception) {
                Log.e("AudioRecorder", "Speaker error: ${e.message}")
            }
        }
    }

    private fun calculateRMS(shorts: ShortArray, size: Int): Double {
        var sum = 0.0
        for (i in 0 until size) {
            val s = shorts[i].toDouble()
            sum += s * s
        }
        return if (size > 0) sqrt(sum / size) else 0.0
    }

    fun stopRecording() {
        isRecording = false
        enableSpeakerphone(false)
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.e("AudioRecorder", "Stop error: ${e.message}")
        } finally {
            audioRecord = null
            audioManager?.mode = AudioManager.MODE_NORMAL
        }
    }
}
