package com.example.smsforwarder.ui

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
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.smsforwarder.data.ChannelEntity
import com.example.smsforwarder.data.RuleEntity
import com.example.smsforwarder.sms.SimUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleScreen(vm: MainViewModel) {
    val rules by vm.rules.collectAsState(initial = emptyList())
    val channels by vm.channels.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<RuleEntity?>(null) }

    Scaffold(floatingActionButton = {
        FloatingActionButton(onClick = { editing = RuleEntity(name = "") }) { Text("+") }
    }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (rules.isEmpty()) {
                item { Text("暂无规则，点击右下角 + 新建", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(rules, key = { it.rule.id }) { item ->
                val rule = item.rule
                Card(onClick = { editing = rule }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.name, style = MaterialTheme.typography.titleMedium)
                            Text("卡槽：${SimUtils.label(rule.slot)}", style = MaterialTheme.typography.bodySmall)
                            Text("关键字：${rule.keyword.ifBlank { "全部" }}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "渠道：${item.channels.joinToString("、") { it.name }.ifBlank { "未绑定" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = { scope.launch { vm.deleteRule(rule) } }) {
                                Text("删除")
                            }
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { enabled ->
                            scope.launch {
                                vm.saveRule(rule.copy(enabled = enabled), item.channels.map { it.id }.toSet())
                            }
                        })
                    }
                }
            }
        }
    }

    editing?.let { rule ->
        val selectedIds = rules.firstOrNull { it.rule.id == rule.id }?.channels?.map { it.id }?.toSet() ?: emptySet()
        RuleDialog(
            initial = rule,
            initialSelected = selectedIds,
            channels = channels,
            onSave = { updated, ids ->
                scope.launch { vm.saveRule(updated, ids); editing = null }
            },
            onClose = { editing = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleDialog(
    initial: RuleEntity,
    initialSelected: Set<Long>,
    channels: List<ChannelEntity>,
    onSave: (RuleEntity, Set<Long>) -> Unit,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var slot by remember { mutableIntStateOf(initial.slot) }
    var keyword by remember { mutableStateOf(initial.keyword) }
    var selected by remember { mutableStateOf(initialSelected) }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(16.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (initial.id == 0L) "新建规则" else "编辑规则", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("规则名称") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text("适用卡槽", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-1, 0, 1).forEach { value ->
                        FilterChip(
                            selected = slot == value,
                            onClick = { slot = value },
                            label = { Text(if (value == -1) "任意卡" else SimUtils.label(value)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = keyword, onValueChange = { keyword = it },
                    label = { Text("关键字（逗号分隔，留空=全部转发）") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("转发渠道", style = MaterialTheme.typography.bodySmall)
                channels.forEach { channel ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = channel.id in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + channel.id else selected - channel.id
                            }
                        )
                        Text(channel.name)
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onClose) { Text("取消") }
                    Button(onClick = {
                        onSave(
                            initial.copy(name = name.trim(), slot = slot, keyword = keyword.trim()),
                            selected
                        )
                    }) { Text("保存") }
                }
            }
        }
    }
}
