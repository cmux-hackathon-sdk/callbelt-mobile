package com.hackathon.spamshield

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.VideoProfile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hackathon.spamshield.audio.AudioRecorder
import com.hackathon.spamshield.service.CallService
import com.hackathon.spamshield.service.SentinelInCallService
import com.hackathon.spamshield.ui.theme.SpamShieldTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpamShieldTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SentinelScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun SentinelScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val roleManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(RoleManager::class.java)
    } else null
    
    var isDefaultDialer by remember { 
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else false
        )
    }

    var isServiceRunning by remember { mutableStateOf(false) }
    var isMicTesting by remember { mutableStateOf(false) }
    val testRecorder = remember { AudioRecorder(context) }
    
    val permissions = remember {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ANSWER_PHONE_CALLS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        list
    }

    val dialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isDefaultDialer = roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Handle results if needed
    }

    // 통화 상태 관리를 위한 state
    var callState by remember { mutableStateOf(SentinelInCallService.currentCall?.state ?: -1) }
    
    // 통화 상태 업데이트 루프
    LaunchedEffect(Unit) {
        while(true) {
            callState = SentinelInCallService.currentCall?.state ?: -1
            kotlinx.coroutines.delay(500)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- 통화 제어 섹션 ---
        if (callState != -1) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val stateText = when(callState) {
                        Call.STATE_RINGING -> "Incoming Call..."
                        Call.STATE_ACTIVE -> "In Call (Active)"
                        Call.STATE_DISCONNECTED -> "Call Ended"
                        else -> "Call State: $callState"
                    }
                    Text(text = stateText, style = MaterialTheme.typography.headlineSmall)
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (callState == Call.STATE_RINGING) {
                            Button(
                                onClick = { SentinelInCallService.currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                            ) {
                                Text("Answer")
                            }
                        }

                        // 스피커폰 토글 버튼
                        if (callState == Call.STATE_ACTIVE || callState == Call.STATE_RINGING) {
                            var isSpeakerOn by remember { mutableStateOf(false) }
                            Button(
                                onClick = { 
                                    isSpeakerOn = !isSpeakerOn
                                    SentinelInCallService.instance?.setSpeakerphone(isSpeakerOn)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSpeakerOn) MaterialTheme.colorScheme.primary else Color.Gray
                                )
                            ) {
                                Text(if (isSpeakerOn) "Speaker ON" else "Speaker OFF")
                            }
                        }
                        
                        Button(
                            onClick = { SentinelInCallService.currentCall?.disconnect() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(if (callState == Call.STATE_RINGING) "Reject" else "Hang up")
                        }
                    }
                }
            }
        }

        Text(
            text = "Project Sentinel",
            style = MaterialTheme.typography.headlineLarge
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // 기본 전화 앱 상태 표시
        Text(
            text = "Default Dialer: ${if (isDefaultDialer) "✅" else "❌"}",
            color = if (isDefaultDialer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        
        if (!isDefaultDialer && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Button(onClick = {
                val intent = roleManager?.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                intent?.let { dialerLauncher.launch(it) }
            }) {
                Text("Set as Default Dialer")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 권한 상태 실시간 확인
        permissions.forEach { permission ->
            val isGranted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            Text(
                text = "${permission.split(".").last()}: ${if (isGranted) "✅" else "❌"}",
                style = MaterialTheme.typography.bodySmall,
                color = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isServiceRunning) "Monitoring Active" else "Monitoring Inactive",
            color = if (isServiceRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = {
            if (isServiceRunning) {
                stopCallService(context)
                isServiceRunning = false
            } else {
                val needsPermissions = permissions.filter {
                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                }
                if (needsPermissions.isEmpty()) {
                    startCallService(context)
                    isServiceRunning = true
                } else {
                    permissionLauncher.launch(needsPermissions.toTypedArray())
                }
            }
        }) {
            Text(if (isServiceRunning) "Stop Protection" else "Start Protection")
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Button(onClick = {
            if (isMicTesting) {
                testRecorder.stopRecording()
                isMicTesting = false
            } else {
                testRecorder.startRecording { /* data */ }
                isMicTesting = true
            }
        }) {
            Text(if (isMicTesting) "Stop Mic Test" else "Start Mic Test (Direct)")
        }
    }
}

private fun startCallService(context: android.content.Context) {
    val intent = Intent(context, CallService::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
}

private fun stopCallService(context: android.content.Context) {
    val intent = Intent(context, CallService::class.java)
    context.stopService(intent)
}
