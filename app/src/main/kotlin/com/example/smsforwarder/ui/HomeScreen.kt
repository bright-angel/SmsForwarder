package com.example.smsforwarder.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.smsforwarder.service.ForwarderService
import com.example.smsforwarder.sms.SimUtils
import com.example.smsforwarder.util.Permissions
import com.example.smsforwarder.util.Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val logs by vm.logs.collectAsState(initial = emptyList())
    var granted by remember { mutableStateOf(Permissions.granted(context)) }
    var running by remember { mutableStateOf(Prefs.enabled(context)) }
    val requestPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = Permissions.granted(context) }

    Column(
        Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("常驻转发服务", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (running) "已开启，广播 + 短信库三重监听" else "已关闭，无法接收短信",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = running, onCheckedChange = { checked ->
                    Prefs.setEnabled(context, checked)
                    running = checked
                    if (checked) {
                        if (!granted) requestPermissions.launch(Permissions.required)
                        ForwarderService.start(context)
                    } else {
                        ForwarderService.stop(context)
                    }
                })
            }
        }

        if (!granted) {
            Button(onClick = { requestPermissions.launch(Permissions.required) }) {
                Text("授予短信与通知权限")
            }
        }

        Row {
            Button(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }) { Text("应用设置") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("SIM 信息", style = MaterialTheme.typography.titleMedium)
                Text(SimUtils.describe(context), style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("小米 / 澎湃 OS 必做", style = MaterialTheme.typography.titleMedium)
                Text(
                    "三重接收：清单静态广播 + 前台服务动态广播 + 短信库变化监听\n\n" +
                        "1. 应用设置 → 自启动：开启\n" +
                        "2. 省电策略：无限制，并在最近任务中锁定\n" +
                        "3. 联网控制：允许后台数据/WLAN\n" +
                        "4. 短信权限需同时允许「接收短信」和「读取短信」\n" +
                        "5. 若仍无记录，关闭系统「短信验证码安全防护」后重试\n" +
                        "6. 本应用不接管短信，请勿设为默认短信应用",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("最近记录（手机号已脱敏）", style = MaterialTheme.typography.titleMedium)
                if (logs.isEmpty()) {
                    Text("暂无记录：发一条短信后查看这里", style = MaterialTheme.typography.bodySmall)
                } else {
                    val format = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    logs.take(10).forEach { log ->
                        Text(
                            "${format.format(Date(log.time))}  ${log.text}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
