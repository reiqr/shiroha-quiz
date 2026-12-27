package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiHeaderEditor(
    rows: List<Pair<String,String>>,
    change: (List<Pair<String,String>>) -> Unit,
    modelAction: @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) {
        Text("高级配置 · 请求头 ${rows.size} " + if (expanded) "▴" else "▾")
    }
    if (expanded) Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
        Text("仅用于当前供应商和地址。保存配置后生效，切换并保存会替换旧请求头。", style = MaterialTheme.typography.bodySmall)
        Text("支持 {{app_version}}、{{session_id}}、{{api_key}}。密钥请用变量，内容默认隐藏。",
            style = MaterialTheme.typography.bodySmall)
        rows.forEachIndexed { i, (name, value) ->
            OutlinedTextField(name, { input -> change(rows.toMutableList().apply { set(i, input to value) }) },
                Modifier.fillMaxWidth(), label = { Text("请求头名称 ${i+1}") }, singleLine = true,
                trailingIcon = { TextButton({ change(rows.filterIndexed { j, _ -> j != i }) }) { Text("删除") } })
            OutlinedTextField(value, { input -> change(rows.toMutableList().apply { set(i, name to input) }) },
                Modifier.fillMaxWidth(), label = { Text("请求头内容") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation())
        }
        Row {
            TextButton({ change(rows + ("" to "")) }, enabled = rows.size < 20) { Text("添加请求头") }
            TextButton({ change(emptyList()) }, enabled = rows.isNotEmpty()) { Text("恢复默认") }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
        if (expanded && rows.none { it.first.equals("User-Agent", true) } && rows.size < 20) {
            TextButton({ change(rows + ("User-Agent" to "ShirohaQuiz/{{app_version}}")) }) { Text("添加应用标识") }
        }
        modelAction()
    }
}
