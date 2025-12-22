package com.example.crm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.crm.data.PolicyStore
import com.example.crm.service.AutoSendService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.i("BootReceiver", "부팅 완료 감지. 서비스 상태를 확인합니다.")
            val policyStore = PolicyStore(context)
            val shouldStartService = policyStore.policyState.value.isServiceRunning

            if (shouldStartService) {
                Log.i("BootReceiver", "서비스가 실행 중 상태였으므로, 자동 발송 서비스를 다시 시작합니다.")
                val serviceIntent = Intent(context, AutoSendService::class.java).apply {
                    action = AutoSendService.ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } else {
                Log.i("BootReceiver", "서비스가 중지 상태였으므로, 아무것도 하지 않습니다.")
            }
        }
    }
}
