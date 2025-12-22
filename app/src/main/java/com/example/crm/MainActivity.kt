package com.example.crm

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner // Using the new import
import com.example.crm.ui.theme.주빅디퍼CRMTheme
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: CrmViewModel by viewModels()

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
            if (permissions.values.all { it }) {
                viewModel.addLog("모든 필수 권한이 허용되었습니다.")
            } else {
                viewModel.addLog("필수 권한 중 일부가 거부되었습니다. 앱이 정상적으로 동작하지 않을 수 있습니다.")
            }
        }
    )

    LaunchedEffect(key1 = true) { permissionLauncher.launch(requiredPermissions) }

    CrmResponsiveLayout(
        uiState = uiState,
        onStartStopClick = viewModel::onStartStopClick,
        onPriceChange = viewModel::onPriceChange,
        onSavePriceClick = { 
            viewModel.onSavePriceClick()
            Toast.makeText(context, "가격이 저장되었습니다.", Toast.LENGTH_SHORT).show() 
        },
        onSendModeChanged = viewModel::onSendModeChanged
    )
}

@Composable
fun CrmResponsiveLayout(
    uiState: CrmUiState,
    onStartStopClick: () -> Unit,
    onPriceChange: (String) -> Unit,
    onSavePriceClick: () -> Unit,
    onSendModeChanged: (Boolean) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.padding(16.dp)) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    ControlAndPricePanel(uiState, onStartStopClick, onPriceChange, onSavePriceClick, onSendModeChanged)
                }
                LogPanel(uiState, modifier = Modifier.weight(1f))
            }
        } else {
            Column {
                ControlAndPricePanel(uiState, onStartStopClick, onPriceChange, onSavePriceClick, onSendModeChanged)
                Spacer(modifier = Modifier.height(24.dp))
                LogPanel(uiState, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ControlAndPricePanel(
    uiState: CrmUiState,
    onStartStopClick: () -> Unit,
    onPriceChange: (String) -> Unit,
    onSavePriceClick: () -> Unit,
    onSendModeChanged: (Boolean) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("(주)빅디퍼 CRM", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 16.dp))
        ControlSection(uiState, onStartStopClick, onSendModeChanged)
        Spacer(modifier = Modifier.height(24.dp))
        PriceSection(uiState, onPriceChange, onSavePriceClick)
    }
}

@Composable
fun ControlSection(uiState: CrmUiState, onStartStopClick: () -> Unit, onSendModeChanged: (Boolean) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("서비스 상태", style = MaterialTheme.typography.titleMedium)
        StatusIndicators(uiState = uiState)
        Text(
            text = uiState.serviceStatus,
            modifier = Modifier.padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.primary
        )
        val currentModeText = if (uiState.isRealSendMode) "실제 발송" else "TEST 발송"
        Text(
            text = "현재 모드: $currentModeText",
            fontWeight = FontWeight.Bold,
            color = if (uiState.isRealSendMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        val buttonText = when {
            uiState.isRunning -> "자동 발송 중지"
            uiState.isRealSendMode -> "자동 실제 발송 시작 (주의!)"
            else -> "자동 TEST 발송 시작"
        }
        val buttonColors = if (uiState.isRealSendMode && !uiState.isRunning) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.buttonColors()
        }
        Button(
            onClick = onStartStopClick,
            enabled = uiState.smsFeatureAvailable,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = buttonColors
        ) {
            Text(buttonText, fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("모드 전환: ")
            Text("TEST", fontWeight = if (!uiState.isRealSendMode) FontWeight.Bold else FontWeight.Normal)
            Switch(
                checked = uiState.isRealSendMode,
                onCheckedChange = onSendModeChanged,
                enabled = uiState.smsFeatureAvailable,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Text("실제", fontWeight = if (uiState.isRealSendMode) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
fun StatusIndicators(uiState: CrmUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        Text(text = "오늘: ${uiState.dailySentCount} / ${uiState.dailySendLimit} 건", style = MaterialTheme.typography.bodyMedium)
        Text(text = "이번 달: ${uiState.monthlySentCount} / ${uiState.monthlySendLimit} 건", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun PriceSection(uiState: CrmUiState, onPriceChange: (String) -> Unit, onSavePriceClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("가격 설정", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.pricePerUnitInput,
                onValueChange = onPriceChange,
                label = { Text("개당 가격 (숫자만 입력)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("현재 단가: ${uiState.formattedPricePerUnit}", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onSavePriceClick) { Text("가격 저장") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "1팔렛트(75개): ${NumberFormat.getNumberInstance(Locale.KOREA).format(uiState.pricePerPallet)}원",
                modifier = Modifier.align(Alignment.End),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
fun LogPanel(uiState: CrmUiState, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text("실시간 로그", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(modifier = Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxSize()) {
            val scrollState = rememberScrollState()
            Text(
                text = uiState.logs,
                modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(scrollState),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Preview(showBackground = true, name = "Portrait")
@Composable
fun CrmControlPanelPreview_Portrait() {
    주빅디퍼CRMTheme {
        CrmResponsiveLayout(CrmUiState(), {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 600, name = "Landscape")
@Composable
fun CrmControlPanelPreview_Landscape() {
    주빅디퍼CRMTheme {
        CrmResponsiveLayout(CrmUiState(), {}, {}, {}, {})
    }
}
