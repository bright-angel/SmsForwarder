package com.example.smsforwarder.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.smsforwarder.data.ChannelEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(vm: MainViewModel) {
    val channels by vm.channels.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<ChannelEntity?>(null) }

    Scaffold(floatingActionButton = {
        FloatingActionButton(onClick = { editing = ChannelEntity(name = "", type = "dingtalk", url = "") }) {
            Text("+")
        }
    }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (channels.isEmpty()) {
                item { Text("暂无渠道，点击右下角 + 新建", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(channels, key = { it.id }) { channel ->
                Card(onClick = { editing = channel }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(channel.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (channel.type == "dingtalk") "钉钉机器人" else "自定义 Webhook",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Switch(checked = channel.enabled, onCheckedChange = { enabled ->
                                scope.launch { vm.saveChannel(channel.copy(enabled = enabled)) }
                            })
                        }
                        Text(channel.url, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        Row {
                            TextButton(onClick = {
                                scope.launch {
                                    val result = runCatching { vm.testChannel(channel) }
                                    Toast.makeText(
                                        context,
                                        if (result.isSuccess) "测试消息已发送" else "发送失败：${result.exceptionOrNull()?.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }) { Text("测试") }
                            TextButton(onClick = { scope.launch { vm.deleteChannel(channel) } }) {
                                Text("删除")
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { channel ->
        ChannelDialog(
            initial = channel,
            onSave = { updated -> scope.launch { vm.saveChannel(updated); editing = null } },
            onClose = { editing = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelDialog(
    initial: ChannelEntity,
    onSave: (ChannelEntity) -> Unit,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var type by remember { mutableStateOf(initial.type) }
    var url by remember { mutableStateOf(initial.url) }
    var secret by remember { mutableStateOf(initial.secret) }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(16.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (initial.id == 0L) "新建渠道" else "编辑渠道", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "dingtalk", onClick = { type = "dingtalk" }, label = { Text("钉钉机器人") })
                    FilterChip(selected = type == "custom", onClick = { type = "custom" }, label = { Text("自定义 Webhook") })
                }
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = {
                        Text(if (type == "dingtalk") "Webhook 地址或 access_token" else "Webhook 完整地址")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == "dingtalk") {
                    OutlinedTextField(
                        value = secret, onValueChange = { secret = it },
                        label = { Text("加签密钥（可选）") }, modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("取消") }
                    Button(onClick = {
                        onSave(
                            initial.copy(
                                name = name.trim(),
                                type = type,
                                url = url.trim(),
                                secret = secret.trim()
                            )
                        )
                    }) { Text("保存") }
                }
            }
        }
    }
}
