package com.example.crm.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.crm.data.AppDatabase
import com.example.crm.data.ContactRepository
import com.example.crm.data.PolicyStore
import com.example.crm.data.SendCounter
import com.example.crm.data.dao.SentMessageLogDao
import com.example.crm.service.SmsSenderFactory
import com.example.crm.ui.state.CrmUiState
import com.example.crm.ui.state.LogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class CrmViewModel(
    private val policyStore: PolicyStore,
    private val sendCounter: SendCounter,
    private val contactRepo: ContactRepository,
    private val logDao: SentMessageLogDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(CrmUiState())
    val uiState: StateFlow<CrmUiState> = _uiState

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        viewModelScope.launch {
            val policy = policyStore.policyState.first()
            val (daily, monthly) = sendCounter.getCounts()
            val groups = contactRepo.getContactGroups("요소수_") // 그룹 규칙 변경
            val groupNames = groups.map { it.title }
            val selectedGroup =
                if (policy.startGroupIndexOffset < groupNames.size) groupNames[policy.startGroupIndexOffset] else ""

            _uiState.update {
                it.copy(
                    dailySentCount = daily,
                    monthlySentCount = monthly,
                    dailySendLimit = policy.dailySendLimit,
                    monthlySendLimit = policy.monthlySendLimit,
                    isRealSendMode = SmsSenderFactory.isTestMode(),
                    isRunning = policy.isServiceRunning,
                    serviceStatus = if (policy.isServiceRunning) "자동 발송 중" else "중지됨",
                    isContactsDirty = policy.isContactsDirty,
                    blackCustomers = policy.blackCustomers, // 용어 변경
                    contactGroups = groupNames,
                    selectedStartGroup = selectedGroup
                )
            }
            addLog(LogEntry(message = "상태 새로고침 완료"))
        }
    }

    fun onStartStopClick() {
        val isCurrentlyRunning = _uiState.value.isRunning
        _uiState.update { state ->
            state.copy(
                isRunning = !isCurrentlyRunning,
                serviceStatus = if (!isCurrentlyRunning) "자동 발송 중" else "중지됨"
            )
        }
    }

    fun onSendModeChanged(isReal: Boolean) {
        SmsSenderFactory.setTestMode(isReal)
        _uiState.update { it.copy(isRealSendMode = isReal) }
        addLog(LogEntry(message = if (isReal) "실제 발송 모드" else "TEST 발송 모드"))
    }

    fun onPriceChange(value: String) {
        _uiState.update { it.copy(pricePerUnitInput = value) }
    }

    fun onSavePriceClick() {
        val price = _uiState.value.pricePerUnitInput.toIntOrNull() ?: 0
        policyStore.savePrice(price)
        val formatted = NumberFormat.getNumberInstance(Locale.KOREA).format(price.toLong())
        _uiState.update {
            it.copy(
                formattedPricePerUnit = "$formatted 원",
                pricePerPallet = price * 75L
            )
        }
        addLog(LogEntry(message = "가격 저장 완료"))
    }

    fun syncContacts() {
        policyStore.setContactsDirty(false)
        addLog(LogEntry(message = "연락처 동기화 완료."))
        refreshStatus()
    }

    fun addOrRemoveBlackCustomer(phoneNumber: String) { // 함수명 변경
        val normalized = phoneNumber.replace(Regex("[^0-9]"), "")
        if (normalized.isBlank()) return

        val currentBlacklist = _uiState.value.blackCustomers
        if (currentBlacklist.contains(normalized)) {
            policyStore.removeCustomerFromBlackCustomers(normalized)
            addLog(LogEntry(message = "$normalized 번호를 블랙고객에서 제거했습니다."))
        } else {
            policyStore.addCustomerToBlackCustomers(normalized)
            addLog(LogEntry(message = "$normalized 번호를 블랙고객에 추가했습니다."))
        }
        refreshStatus()
    }

    fun setStartGroup(groupName: String) {
        val index = _uiState.value.contactGroups.indexOf(groupName)
        if (index != -1) {
            policyStore.saveStartGroupOffset(index)
            _uiState.update { it.copy(selectedStartGroup = groupName) }
            addLog(LogEntry(message = "시작 그룹을 '$groupName'으로 설정했습니다."))
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(logSearchQuery = query) }
    }

    fun addLog(logEntry: LogEntry) {
        _uiState.update {
            it.copy(logEntries = listOf(logEntry) + it.logEntries)
        }
    }
}

class CrmViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CrmViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val policyStore = PolicyStore(application)
            val sendCounter = SendCounter(application)
            val contactRepo = ContactRepository(application, policyStore)
            val logDao = db.sentMessageLogDao()
            @Suppress("UNCHECKED_CAST")
            return CrmViewModel(policyStore, sendCounter, contactRepo, logDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
