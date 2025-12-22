package com.example.crm.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.crm.service.AutoSendService
import com.example.crm.ui.state.CrmUiState
import com.example.crm.ui.theme.주빅디퍼CRMTheme
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: CrmViewModel by viewModels { CrmViewModelFactory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            주빅디퍼CRMTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CrmControlPanelScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrmControlPanelScreen(viewModel: CrmViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_CONTACTS, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_CONTACTS)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            if (!permissions.values.all { it }) {
                Toast.makeText(context, "앱 기능을 사용하려면 모든 권한이 필요합니다.", Toast.LENGTH_LONG).show()
            }
        }
    )
    LaunchedEffect(key1 = true) { permissionLauncher.launch(requiredPermissions) }

    val onStartStopClick = { isRunning: Boolean ->
        val intent = Intent(context, AutoSendService::class.java).apply {
            action = if (isRunning) AutoSendService.ACTION_STOP else AutoSendService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isRunning) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        viewModel.onStartStopClick()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("(주)빅디퍼 CRM") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (uiState.isContactsDirty) Color(0xFFFFA500) else MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            LogPanel(uiState = uiState) {
                Toast.makeText(context, "상세 발송 내역 화면으로 이동합니다.", Toast.LENGTH_SHORT).show()
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (uiState.isContactsDirty) {
                ContactUpdateSection(onUpdateClick = viewModel::syncContacts)
                Spacer(modifier = Modifier.height(16.dp))
            }
            ServiceStatusSection(
                uiState = uiState,
                onStartStopClick = { onStartStopClick(uiState.isRunning) },
                onModeChange = viewModel::onSendModeChanged
            )
            Spacer(modifier = Modifier.height(16.dp))
            GroupManagementSection(uiState = uiState, onGroupSelected = viewModel::setStartGroup)
            Spacer(modifier = Modifier.height(16.dp))
            PriceSettingSection(
                uiState = uiState,
                onPriceChange = viewModel::onPriceChange,
                onSaveClick = viewModel::onSavePriceClick
            )
            Spacer(modifier = Modifier.height(16.dp))
            BlackCustomerManagementSection(
                uiState = uiState,
                onCustomerChange = viewModel::addOrRemoveBlackCustomer
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ContactUpdateSection(onUpdateClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFA500))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("연락처 정보 변경이 감지되었습니다.", color = Color.White, fontWeight = FontWeight.Bold)
            Button(onClick = onUpdateClick) { Text("업데이트") }
        }
    }
}

@Composable
fun ServiceStatusSection(
    uiState: CrmUiState,
    onStartStopClick: () -> Unit,
    onModeChange: (Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("서비스 상태", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text("오늘: ${uiState.dailySentCount} / ${uiState.dailySendLimit} 건 | 이번 달: ${uiState.monthlySentCount} / ${uiState.monthlySendLimit} 건")
            Text(
                uiState.serviceStatus,
                fontWeight = FontWeight.Bold,
                color = if (uiState.isRunning) Color.Green else Color.Red
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("현재 모드: ${if (uiState.isRealSendMode) "실제 발송" else "TEST"}")
            Button(
                onClick = onStartStopClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRunning) Color.Red else Color(0xFFFFC0CB)
                )
            ) {
                Text(if (uiState.isRunning) "자동 실제 발송 중지" else "자동 실제 발송 시작 (주의!)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("모드 전환: TEST")
                Switch(checked = uiState.isRealSendMode, onCheckedChange = onModeChange)
                Text("실제")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManagementSection(uiState: CrmUiState, onGroupSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "그룹 관리",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = uiState.selectedStartGroup,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("발송 시작 그룹 설정") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuDefaults.AnchorType)
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    uiState.contactGroups.forEach { groupName ->
                        DropdownMenuItem(
                            text = { Text(groupName) },
                            onClick = {
                                onGroupSelected(groupName)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PriceSettingSection(
    uiState: CrmUiState,
    onPriceChange: (String) -> Unit,
    onSaveClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("가격 설정", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.pricePerUnitInput,
                onValueChange = onPriceChange,
                label = { Text("요소수 10L 단가 (원)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "1팔레트(75개) 가격: ${
                    NumberFormat.getNumberInstance(Locale.KOREA).format(uiState.pricePerPallet)
                }원"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onSaveClick, modifier = Modifier.align(Alignment.End)) { Text("저장") }
        }
    }
}

@Composable
fun BlackCustomerManagementSection(uiState: CrmUiState, onCustomerChange: (String) -> Unit) {
    var phoneNumber by remember { mutableStateOf("") }
    val context = LocalContext.current

    val contactPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
            uri?.let {
                context.contentResolver.query(
                    it,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val phoneIndex =
                            cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        if (phoneIndex != -1) {
                            val number = cursor.getString(phoneIndex)
                            onCustomerChange(number)
                        }
                    }
                }
            }
        }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "블랙고객 관리",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("추가/삭제할 전화번호") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = { contactPickerLauncher.launch(null) }) { Text("연락처에서 선택") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    onCustomerChange(phoneNumber)
                    phoneNumber = ""
                }) { Text("추가/삭제") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "현재 블랙고객 (${uiState.blackCustomers.size}개):",
                style = MaterialTheme.typography.bodySmall
            )
            Text(uiState.blackCustomers.joinToString(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun LogPanel(uiState: CrmUiState, onDoubleClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp) // 5줄 분량의 높이
            .padding(16.dp)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDoubleClick() })
            }
    ) {
        Text("실시간 로그", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxSize()) {
            LazyColumn(modifier = Modifier
                .fillMaxSize()
                .padding(8.dp), reverseLayout = true) {
                items(uiState.logEntries.take(100)) { log ->
                    Text("[${log.formattedTime()}] ${log.message}")
                }
            }
        }
    }
}
