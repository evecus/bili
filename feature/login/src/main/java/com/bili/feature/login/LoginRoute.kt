package com.bili.feature.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bili.core.model.QrLoginState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginRoute(
    onLoggedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val bitmap by viewModel.qrBitmap.collectAsState()
    val state by viewModel.state.collectAsState()
    val error by viewModel.error.collectAsState()
    val smsSending by viewModel.smsSending.collectAsState()
    val smsLoggingIn by viewModel.smsLoggingIn.collectAsState()
    val smsCountdown by viewModel.smsCountdown.collectAsState()
    val smsError by viewModel.smsError.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var tel by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state == QrLoginState.CONFIRMED) onLoggedIn()
    }

    Scaffold(topBar = { TopAppBar(title = { Text("登录哔哩") }) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("扫码登录") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("验证码登录") })
            }
            Spacer(Modifier.height(20.dp))
            if (tab == 0) {
                QrPane(
                    bitmap = bitmap?.asImageBitmap(),
                    state = state,
                    error = error,
                    onRefresh = viewModel::refreshQr,
                    onBack = onLoggedIn,
                )
            } else {
                SmsPane(
                    tel = tel,
                    onTelChange = { tel = it },
                    code = code,
                    onCodeChange = { code = it },
                    sending = smsSending,
                    loggingIn = smsLoggingIn,
                    countdown = smsCountdown,
                    error = smsError,
                    onSendCode = { viewModel.sendSms(tel) },
                    onLogin = { viewModel.smsLogin(tel, code, onResult = { ok -> if (ok) onLoggedIn() }) },
                )
            }
        }
    }
}

@Composable
private fun QrPane(
    bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    state: QrLoginState,
    error: String?,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("请使用哔哩哔哩 App 扫描下方二维码", style = MaterialTheme.typography.titleMedium)
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "登录二维码",
                modifier = Modifier.size(260.dp),
            )
        } else {
            Spacer(Modifier.height(260.dp))
        }
        val statusText =
            when (state) {
                QrLoginState.WAITING -> "等待扫描"
                QrLoginState.SCANNED -> "已扫描，请在手机上确认"
                QrLoginState.CONFIRMED -> "登录成功"
                QrLoginState.EXPIRED -> "二维码已过期"
                QrLoginState.ERROR -> "登录失败"
            }
        Text(statusText, color = MaterialTheme.colorScheme.primary)
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = onRefresh) { Text("刷新二维码") }
        TextButton(onClick = onBack) { Text("已登录，返回") }
    }
}

@Composable
private fun SmsPane(
    tel: String,
    onTelChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    sending: Boolean,
    loggingIn: Boolean,
    countdown: Int,
    error: String?,
    onSendCode: () -> Unit,
    onLogin: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("使用手机号验证码登录哔哩", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = tel,
            onValueChange = { v -> onTelChange(v.filter { it.isDigit() }.take(11)) },
            label = { Text("手机号") },
            leadingIcon = { Text("+86") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = code,
            onValueChange = { v -> onCodeChange(v.filter { it.isDigit() }.take(6)) },
            label = { Text("验证码") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            trailingIcon = {
                TextButton(
                    onClick = onSendCode,
                    enabled = countdown == 0 && !sending && tel.length == 11,
                ) {
                    when {
                        sending -> CircularProgressIndicator(Modifier.size(16.dp))
                        countdown > 0 -> Text("${countdown}s 后重发", style = MaterialTheme.typography.bodySmall)
                        else -> Text("获取验证码")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = onLogin, enabled = !loggingIn, modifier = Modifier.fillMaxWidth()) {
            if (loggingIn) {
                CircularProgressIndicator(Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
            }
            Text("登录")
        }
        Text(
            "未触发风控时无需图形验证码；若提示需验证，请改用扫码登录",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
