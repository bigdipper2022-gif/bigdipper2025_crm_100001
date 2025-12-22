package com.example.crm

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CrmViewModel(application: Application) : AndroidViewModel(application) {

    private val policyStore = PolicyStore(application.applicationContext)
    private val sendCounter = SendCounter(application.applicationContext)
    private val app = application

    private val _uiState = MutableStateFlow(CrmUiState())
    val uiState: StateFlow<CrmUiState> = _uiState

    init {
        SmsSenderFactory.setTestMode(true)
        _uiState.value = _uiState.value.copy(logs = "") // Clear initial message
        addLog("앱이 시작되었습니다.")

        val hasSmsFeature = app.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        _uiState.update { it.copy(smsFeatureAvailable = hasSmsFeature) }
        if (!hasSmsFeature) {
            addLog("[경고] 이 기기는 문자 발송(Telephony) 기능을 지원하지 않습니다. 발송 기능이 제한됩니다.")
        }
        
        // Load initial price and send status
        refreshStatus()
    }
    
    fun refreshStatus() {
        viewModelScope.launch {
            val (daily, monthly) = sendCounter.getCounts()
            val policy = policyStore.policyState.value
            _uiState.update {
                it.copy(
                    pricePerUnitInput = policy.pricePerSms.toString(),
                    dailySentCount = daily,
                    dailySendLimit = policy.dailySendLimit,
                    monthlySentCount = monthly,
                    monthlySendLimit = policy.monthlySendLimit
                )
            }
            onPriceChange(policy.pricePerSms.toString()) // update formatted price
        }
    }

    fun onStartStopClick() {
        if (!_uiState.value.smsFeatureAvailable) {
            addLog("[오류] 문자 발송 기능이 없어 서비스를 시작할 수 없습니다.")
            return
        }

        val isRunning = _uiState.value.isRunning
        val serviceIntent = Intent(app, AutoSendService::class.java).apply {
            action = if (isRunning) AutoSendService.ACTION_STOP else AutoSendService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(serviceIntent)
        } else {
            app.startService(serviceIntent)
        }

        _uiState.update { it.copy(isRunning = !isRunning) }
        addLog(if (isRunning) "자동 발송 서비스 중지 명령을 보냈습니다." else "자동 발송 서비스 시작 명령을 보냈습니다.")
    }

    fun onPriceChange(newPrice: String) {
        val digits = newPrice.filter { it.isDigit() }
        val priceAsInt = digits.toIntOrNull() ?: 0
        val formattedPrice = NumberFormat.getNumberInstance(Locale.KOREA).format(priceAsInt) + "원"
        _uiState.update { 
            it.copy(
                pricePerUnitInput = digits,
                formattedPricePerUnit = formattedPrice,
                pricePerPallet = priceAsInt * 75
            )
        }
    }

    fun onSavePriceClick() {
        val priceToSave = _uiState.value.pricePerUnitInput.toIntOrNull() ?: 0
        policyStore.savePrice(priceToSave)
        val formattedPrice = _uiState.value.formattedPricePerUnit
        addLog("가격이 $formattedPrice 으로 저장되었습니다.")
    }

    fun onSendModeChanged(isRealMode: Boolean) {
        SmsSenderFactory.setTestMode(!isRealMode)
        _uiState.update { it.copy(isRealSendMode = isRealMode) }
        val mode = if (isRealMode) "실제 발송" else "TEST 발송"
        addLog("발송 모드가 '$mode' 모드로 변경되었습니다.")
    }

    fun addLog(message: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val newLogEntry = "[$timestamp] $message"
        val currentLogs = _uiState.value.logs
        val newLogs = "$newLogEntry\n$currentLogs"
        _uiState.update { it.copy(logs = newLogs.trim()) }
    }
}

data class CrmUiState(
    val serviceStatus: String = "대기중 (시작 버튼을 누르세요)",
    val logs: String = "",
    val pricePerUnitInput: String = "7700",
    val formattedPricePerUnit: String = "7,700원",
    val pricePerPallet: Int = 7700 * 75,
    val permissionsGranted: Boolean = false,
    val isRunning: Boolean = false,
    val isRealSendMode: Boolean = false,
    val smsFeatureAvailable: Boolean = true,
    val dailySentCount: Int = 0,
    val dailySendLimit: Int = 50,
    val monthlySentCount: Int = 0,
    val monthlySendLimit: Int = 1500
)
