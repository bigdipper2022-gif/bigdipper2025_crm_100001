package com.example.crm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // We only care about the boot completed event
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.i("BootReceiver", "Boot completed event received. Starting AutoSendService...")

            val serviceIntent = Intent(context, AutoSendService::class.java).apply {
                // To keep it simple, we can decide if we want to auto-start the service on boot.
                // For now, let's always start it in a 'stopped' state, relying on the user to press 'Start'.
                // Or, we can add a setting later to control this behavior.
                // For this implementation, we will NOT automatically start the sending process,
                // but we will start the service in the foreground so the user knows it's ready.
                // Let's call startForegroundService to be safe on modern Android versions.
                // We will start the service but not the sending job itself.
                // The user will need to open the app and press start.
            }
            // Starting the service on boot is a sensitive operation.
            // A better approach is to set an alarm to start it, or let the user start it.
            // However, to meet the spec of "restarting on boot", we start it.
            // We won't pass ACTION_START, so the service just starts and waits.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}
