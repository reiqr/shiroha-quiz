package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun seconds(ms: Int) = ms.toBigDecimal().movePointLeft(3).stripTrailingZeros().toPlainString()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PracticeFeedbackSettings() {
    val context = LocalContext.current
    val hasVibrator = remember(context) { context.answerVibrator()?.hasVibrator() == true }
    var feedback by remember { mutableStateOf(PracticeFeedback.load(context)) }
    var delayMs by remember { mutableIntStateOf(context.autoNextDelayMs()) }
    var editFeedback by remember { mutableStateOf(false) }
    var editDelay by remember { mutableStateOf(false) }
    val summary = when {
        feedback.sound && feedback.vibrate -> "音效和振动"
        feedback.sound -> "仅音效"
        feedback.vibrate -> "仅振动"
        else -> "已关闭"
    }
    Spacer(Modifier.height(ShirohaSpacing.Md))
    SelectionField("答题反馈", summary) { editFeedback = true }
    Spacer(Modifier.height(ShirohaSpacing.Sm))
    SelectionField("自动切题延迟", when (delayMs) {
        DEFAULT_NEXT_DELAY_MS -> "默认 · 0.32 秒"
        0 -> "立即"
        else -> "${seconds(delayMs)} 秒"
    }) { editDelay = true }

    if (editFeedback) {
        val scope = rememberCoroutineScope()
        var draft by remember { mutableStateOf(feedback) }
        AlertDialog(
            title = { Text("答题反馈") },
            onDismissRequest = { editFeedback = false },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                    Text("即时练习判分后提示结果。静音模式下不提醒。")
                    PracticeSetupSwitch("答题音效", draft.sound) { draft = draft.copy(sound = it) }
                    if (draft.sound) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                            PracticeSetupChoice("简洁", !draft.crisp) { draft = draft.copy(crisp = false) }
                            PracticeSetupChoice("清脆", draft.crisp) { draft = draft.copy(crisp = true) }
                        }
                        Text("音效音量 · ${draft.volume}%")
                        Slider(
                            value = draft.volume.toFloat(),
                            onValueChange = { draft = draft.copy(volume = it.roundToInt()) },
                            valueRange = 1f..100f,
                            modifier = Modifier.semantics { contentDescription = "音效音量" }
                        )
                    }
                    if (hasVibrator) {
                        PracticeSetupSwitch("答题振动", draft.vibrate) { draft = draft.copy(vibrate = it) }
                        if (draft.vibrate) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs)) {
                                listOf("轻柔", "标准", "明显").forEachIndexed { index, name ->
                                    PracticeSetupChoice(name, draft.strength == index) { draft = draft.copy(strength = index) }
                                }
                            }
                        }
                    }
                    if (draft.sound || draft.vibrate) {
                        FlowRow {
                            TextButton(onClick = { scope.launch { draft.play(context, true) } }) { Text("体验答对") }
                            TextButton(onClick = { scope.launch { draft.play(context, false) } }) { Text("体验答错") }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editFeedback = false }) { Text("取消") } },
            confirmButton = {
                Button(onClick = {
                    draft.save(context)
                    feedback = draft
                    editFeedback = false
                }) { Text("确定") }
            }
        )
    }

    if (editDelay) {
        var input by remember { mutableStateOf(seconds(delayMs)) }
        val value = parseDelayMs(input)
        AlertDialog(
            title = { Text("自动切题延迟") },
            onDismissRequest = { editDelay = false },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                    Text("即时练习开启「答对后自动下一题」时生效。等待时轻触页面可停止切题。")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs), verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs)) {
                        listOf(DEFAULT_NEXT_DELAY_MS, 0, 500, 1000, 1500, 2000, 3000).forEach { ms ->
                            val label = when (ms) {
                                0 -> "立即"
                                DEFAULT_NEXT_DELAY_MS -> "默认"
                                else -> "${seconds(ms)} 秒"
                            }
                            PracticeSetupChoice(label, ms == value) { input = seconds(ms) }
                        }
                    }
                    OutlinedTextField(
                        value = input, onValueChange = { input = it },
                        label = { Text("自定义秒数") },
                        supportingText = { Text("0–10 秒，最多两位小数") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, isError = value == null
                    )
                }
            },
            dismissButton = { TextButton(onClick = { editDelay = false }) { Text("取消") } },
            confirmButton = {
                Button(enabled = value != null, onClick = {
                    if (value != null) {
                        context.practiceFeedbackPrefs().edit().putInt("delayMs", value).apply()
                        delayMs = value
                        editDelay = false
                    }
                }) { Text("确定") }
            }
        )
    }
}
