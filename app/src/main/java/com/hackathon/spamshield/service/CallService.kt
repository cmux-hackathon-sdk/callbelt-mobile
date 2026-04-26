package com.hackathon.spamshield.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.hackathon.spamshield.R
import com.hackathon.spamshield.audio.AudioRecorder
import com.hackathon.spamshield.stt.DeepgramSttClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class CallService : Service() {

    companion object {
        private const val CHANNEL_ID = "SentinelCallChannel"
        private const val NOTIFICATION_ID = 1
    }

    private lateinit var telephonyManager: TelephonyManager
    private var telephonyCallback: Any? = null
    
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private val audioRecorder = AudioRecorder()
    private val sttClient = DeepgramSttClient()

    override fun onCreate() {
        super.onCreate()
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        createNotificationChannel()
        registerCallListener()
        
        serviceScope.launch {
            sttClient.transcriptFlow.collect { json ->
                // Here we will eventually extract the transcript text from JSON
                Log.d("CallService", "STT Result: $json")
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID, 
                notification, 
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID, 
                notification, 
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    override fun onDestroy() {
        unregisterCallListener()
        serviceScope.cancel()
        audioRecorder.stopRecording()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerCallListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleCallStateChange(state)
                }
            }
            telephonyManager.registerTelephonyCallback(mainExecutor, callback)
            telephonyCallback = callback
        } else {
            @Suppress("DEPRECATION")
            val listener = object : android.telephony.PhoneStateListener() {
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleCallStateChange(state)
                }
            }
            @Suppress("DEPRECATION")
            telephonyManager.listen(listener, android.telephony.PhoneStateListener.LISTEN_CALL_STATE)
            telephonyCallback = listener
        }
    }

    private fun unregisterCallListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (telephonyCallback as? TelephonyCallback)?.let {
                telephonyManager.unregisterTelephonyCallback(it)
            }
        } else {
            @Suppress("DEPRECATION")
            telephonyManager.listen(telephonyCallback as? android.telephony.PhoneStateListener, android.telephony.PhoneStateListener.LISTEN_NONE)
        }
    }

    private fun handleCallStateChange(state: Int) {
        val stateString = when (state) {
            TelephonyManager.CALL_STATE_IDLE -> {
                stopStt()
                "IDLE"
            }
            TelephonyManager.CALL_STATE_RINGING -> {
                stopStt()
                "RINGING"
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                startStt()
                "OFFHOOK"
            }
            else -> "UNKNOWN"
        }
        Log.d("CallService", "Call State Changed: $stateString")
        updateNotification("Call Status: $stateString")
    }

    private fun startStt() {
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
        audioRecorder.stopRecording()
        serviceScope.launch {
            sttClient.disconnect()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Sentinel Call Monitoring",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(content: String = "Monitoring calls for your safety..."): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Project Sentinel")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(content: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, createNotification(content))
    }
}
