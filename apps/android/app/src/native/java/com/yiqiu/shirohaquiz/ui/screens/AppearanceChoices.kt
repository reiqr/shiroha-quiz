package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors

@Composable
internal fun AppearanceChoices() {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    var edit by rememberSaveable { mutableStateOf(false) }
    val choices = listOf("默认蓝" to "default", "樱粉" to "#C1457A", "森绿" to "#197866",
        "琥珀" to "#AC630C", "丁香" to "#7952BD")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("跟随系统", "浅色", "深色").forEachIndexed { i, label ->
            val selected = if (Quiz.followSystem) i == 0 else i == if (Quiz.darkThemeEnabled) 2 else 1
            StudyChoice(selected, {
                if (i == 0) Quiz.setAppearance(system = true)
                else Quiz.setDarkThemeEnabled(context, i == 2)
            }, { Text(label) })
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("主题配色", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { edit = true }) {
            Text(if (Quiz.palette.startsWith("#") && choices.none { it.second == Quiz.palette }) Quiz.palette else "自定义 ›")
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (name, value) ->
            val color = if (value == "default") Color(0xff4f7cff) else Color(android.graphics.Color.parseColor(value))
            val selected = Quiz.palette == value
            Column(Modifier.width(52.dp).clickable { Quiz.setAppearance(color = value) },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).border(2.dp, if (selected) color else Color.Transparent, CircleShape)
                    .padding(4.dp).background(Brush.verticalGradient(0f to color, .57f to color, .58f to color.copy(alpha = .18f)), CircleShape),
                    contentAlignment = Alignment.TopCenter) {
                    if (selected) Text("✓", color = Color.White)
                }
                Text(name, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (Build.VERSION.SDK_INT >= 31) "系统动态取色" else "动态取色需 Android 12 以上", Modifier.weight(1f))
        Switch(checked = Quiz.palette == "dynamic" && Build.VERSION.SDK_INT >= 31, enabled = Build.VERSION.SDK_INT >= 31,
            onCheckedChange = { Quiz.setAppearance(color = if (it) "dynamic" else "default") })
    }
    if (edit) {
        var value by rememberSaveable { mutableStateOf(Quiz.palette.removePrefix("#").takeIf { it.length == 6 } ?: "4F7CFF") }
        val valid = value.matches(Regex("[0-9A-Fa-f]{6}"))
        AlertDialog(onDismissRequest = { edit = false }, title = { Text("自定义配色") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val color = if (valid) Color(android.graphics.Color.parseColor("#$value")) else accent
                    val h = FloatArray(3)
                    android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(if (valid) "#$value" else "#4F7CFF"), h)
                    Text("拖动色相或输入六位色值")
                    Slider(value = h[0], onValueChange = {
                        value = "%06X".format(android.graphics.Color.HSVToColor(floatArrayOf(it, .68f, .88f)) and 0xffffff)
                    }, valueRange = 0f..359f)
                    OutlinedTextField(value, { value = it.trim().removePrefix("#") }, label = { Text("色值 #RRGGBB") }, isError = !valid, singleLine = true)
                    Surface(color = com.yiqiu.shirohaquiz.ui.theme.readableAccent(color, ShirohaColors.isDarkMode),
                        shape = MaterialTheme.shapes.large) {
                        Text("开始练习", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }, confirmButton = { TextButton(enabled = valid, onClick = { Quiz.setAppearance(color = "#${value.uppercase()}"); edit = false }) { Text("应用") } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text("取消") } })
    }
}
