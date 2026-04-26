package com.hackathon.spamshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            
            Log.d("CallReceiver", "Phone State: $state, Incoming Number: $incomingNumber")
            
            // Note: In newer Android versions, EXTRA_INCOMING_NUMBER might be null 
            // unless the app has the READ_CALL_LOG permission.
        }
    }
}
