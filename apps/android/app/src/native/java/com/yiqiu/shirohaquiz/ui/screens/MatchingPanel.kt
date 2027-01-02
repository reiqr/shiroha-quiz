package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import com.yiqiu.shirohaquiz.ui.components.MathText

internal data class MatchingChoice(val key: String, val label: String, val text: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchingPanel(
    current: Question,
    choices: List<MatchingChoice>,
    exam: Boolean,
    modifier: Modifier,
    recite: Boolean = false,
    revealRecite: Boolean = recite,
    reviewIndexes: List<Int>? = null,
    onActiveChoice: (String) -> Unit
) {
    val active = if (exam) quiz.examIndex else quiz.practiceIndex
    val questions = if (exam) quiz.examQuestions else quiz.practiceQuestions
    val indexes = remember(questions, active, exam, reviewIndexes) {
        val group = quiz.matchingIndexes(exam)
        if (reviewIndexes == null) group else group.filter { it in reviewIndexes }
    }
    var expanded by remember(current.matchingGroupId) { mutableStateOf(true) }
    // 切到另一小题后再使用新题的提交回调，避免把选择写入上一题。
    var pending by remember(questions, exam, quiz.practiceOptionShuffleSeed) {
        mutableStateOf<Pair<Int, String>?>(null)
    }
    LaunchedEffect(active, pending) {
        val (index, key) = pending ?: return@LaunchedEffect
        pending = null
        if (active == index && !recite && quiz.practiceResultCorrectAt(index) == null) onActiveChoice(key)
    }
    val style = MaterialTheme.typography.bodyLarge.copy(
        fontSize = quiz.questionFontSizeSp().sp, lineHeight = quiz.questionLineHeightSp().sp)
    fun answer(i: Int): String? {
        if (exam) return quiz.examAnswers[quiz.examKey(questions[i])]?.firstOrNull()
        val key = quiz.practiceSessionKeyAt(i) ?: return null
        return (quiz.practiceAnswerResults[key]?.userAnswer ?: quiz.practiceDraftAnswers[key])?.firstOrNull()
    }
    fun focus(i: Int) {
        if (i != active) {
            if (exam) quiz.jumpToExamQuestion(i) else quiz.goToPracticeQuestion(i)
        }
    }
    val done = indexes.count { answer(it) != null }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { expanded = !expanded }) {
            Text("共用备选答案 · 已答 $done/${indexes.size} · " + if (expanded) "收起" else "展开")
        }
        if (expanded) choices.forEach {
            com.yiqiu.shirohaquiz.ui.components.OptionRichText("${it.label}. ${it.text}", style, LocalContentColor.current, inOption = true)
        }
        indexes.forEach { i ->
            val q = questions[i]
            val selected = answer(i)
            val reveal = when {
                recite -> revealRecite && (i == active || quiz.reciteRevealMode == "direct" && !quiz.recallDueSession)
                exam -> quiz.examFinished
                else -> quiz.practiceResultCorrectAt(i) != null
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (active == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    com.yiqiu.shirohaquiz.ui.components.QuestionCodeText("${q.number.ifBlank { (i + 1).toString() }}. ${q.question}",
                        modifier = Modifier.fillMaxWidth().clickable { focus(i) }, style = style)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.forEach { choice ->
                            FilterChip(selected = selected == choice.key, enabled = !recite && !reveal,
                                label = { Text(choice.label) },
                                onClick = {
                                    if (i == active) {
                                        pending = null
                                        onActiveChoice(choice.key)
                                    } else {
                                        focus(i)
                                        if (exam) quiz.toggleExamAnswer(choice.key, false)
                                        else pending = i to choice.key
                                    }
                                })
                        }
                    }
                    if (reveal) {
                        val correct = choices.firstOrNull { it.key in q.answer }
                        val verdict = when {
                            recite || correct == null -> ""
                            selected == correct.key -> "正确 · "
                            selected == null -> "未答 · "
                            else -> "错误 · "
                        }
                        Text(verdict + "答案 " + (correct?.label ?: "待补充"))
                        if (q.analysis.isNotBlank()) com.yiqiu.shirohaquiz.ui.components.OptionRichText(q.analysis, style, LocalContentColor.current, isAnalysis = true)
                    }
                }
            }
        }
        if (current.commonAnalysis.isNotBlank() && (revealRecite || if (exam) quiz.examFinished
                else indexes.all { quiz.practiceResultCorrectAt(it) != null })) {
            com.yiqiu.shirohaquiz.ui.components.AnalysisCodeText("公共解析\n${current.commonAnalysis}", style = style)
        }
    }
}

@Composable
internal fun MatchingEditor(question: Question, update: (Question) -> Unit) {
    Text("B 型题 · 修改共用内容将同步至整组", style = MaterialTheme.typography.titleMedium)
    question.options.forEachIndexed { index, option ->
        com.yiqiu.shirohaquiz.ui.components.OptionEditor(value = option.text, onValueChange = { text ->
            update(question.copy(options = question.options.mapIndexed { i, old ->
                if (i == index) old.copy(text = text) else old
            }))
        }, label = { Text("共用选项 ${option.key}") }, modifier = Modifier.fillMaxWidth())
    }
    OutlinedTextField(value = question.commonAnalysis, onValueChange = {
        update(question.copy(commonAnalysis = it))
    }, label = { Text("公共解析") }, modifier = Modifier.fillMaxWidth())
}

internal fun Question.withSharedFieldsFrom(other: Question): Question =
    if (isMatching && matchingGroupId == other.matchingGroupId)
        copy(options = other.options, commonAnalysis = other.commonAnalysis)
    else this
