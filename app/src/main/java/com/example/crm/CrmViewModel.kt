package com.example.crm

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.text.NumberFormat
import java.util.Locale

class CrmViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(CrmUiState())
    val uiState: StateFlow<CrmUiState> = _uiState

    fun refreshStatus() {
        addLog("상태 새로고침")
    }

    fun onStartStopClick() {
        _uiState.update { state ->
            val running = !state.isRunning
            state.copy(
                isRunning = running,
                serviceStatus = if (running) "자동 발송 중" else "중지됨"
            )
        }
        addLog("자동 발송 상태 변경")
    }

    fun onSendModeChanged(isReal: Boolean) {
        _uiState.update {
            it.copy(isRealSendMode = isReal)
        }
        addLog(if (isReal) "실제 발송 모드" else "TEST 발송 모드")
    }

    fun onPriceChange(value: String) {
        _uiState.update {
            it.copy(pricePerUnitInput = value)
        }
    }

    fun onSavePriceClick() {
        val price = _uiState.value.pricePerUnitInput.toIntOrNull() ?: 0
        val formatted = NumberFormat.getNumberInstance(Locale.KOREA).format(price) + "원"
        _uiState.update {
            it.copy(
                formattedPricePerUnit = formatted,
                pricePerPallet = price * 75
            )
        }
        addLog("가격 저장 완료")
    }

    fun addLog(message: String) {
        _uiState.update {
            it.copy(
                logs = if (it.logs.isEmpty()) message else it.logs + "\n" + message
            )
        }
    }
}
