package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaMotion
import com.yiqiu.shirohaquiz.ui.theme.ShirohaRadius
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.state.matchesJudgeAnswer
import com.yiqiu.shirohaquiz.state.PracticeFeedback
import com.yiqiu.shirohaquiz.state.autoNextDelayMs
import com.yiqiu.shirohaquiz.state.play
import com.yiqiu.shirohaquiz.state.practiceFeedbackPrefs
import com.yiqiu.shirohaquiz.ai.AiSingleQuestionConversationMessage
import com.yiqiu.shirohaquiz.ai.AiSingleQuestionAnalysis
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.importer.model.ClozeSupport
import com.yiqiu.shirohaquiz.importer.model.MultiBlankSupport
import com.yiqiu.shirohaquiz.importer.parser.AnswerTokenParser
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuestionCheckResult
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.AiAnalysisFillPanel
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.QuestionInkToolbar
import com.yiqiu.shirohaquiz.ui.components.rememberQuestionInkController
import com.yiqiu.shirohaquiz.ui.components.questionInkLayer
import com.yiqiu.shirohaquiz.ui.components.questionLegacyInkLayer
import com.yiqiu.shirohaquiz.state.ChapterPracticeScope
import com.yiqiu.shirohaquiz.state.SearchPracticeScope
import com.yiqiu.shirohaquiz.ui.components.MultiBlankAnswerEditor
import com.yiqiu.shirohaquiz.ui.components.ClozeAnswerInputs
import com.yiqiu.shirohaquiz.ui.components.MultiBlankAnswerInputs
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.QuizOptionCard
import com.yiqiu.shirohaquiz.ui.components.QuizOptionResultStyle
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock
import com.yiqiu.shirohaquiz.ui.components.QuizSessionExitIconButton
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.components.StatusChip
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.text.LatexDisplayFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(
    onOpenAnalysis: (List<com.yiqiu.shirohaquiz.state.PracticeQuestionSource>) -> Unit = {},
    onGoExam: () -> Unit = {},
    onOpenRecords: () -> Unit = {},
    onOpenQuickEdit: () -> Unit = {},
    temporaryBankId: String? = null,
    searchScope: SearchPracticeScope? = null,
    onReturnToSearch: () -> Unit = {},
    chapterSelection: ChapterPracticeScope? = null,
    onChapterSelectionChange: (ChapterPracticeScope?) -> Unit = {}
) {
    val context = LocalContext.current
    val temporaryBank = QuizRepository.banks.firstOrNull { it.id == temporaryBankId }
    val scopedBank = if (searchScope != null) null else temporaryBank ?: QuizRepository.currentPracticeScopeBanks().singleOrNull()
    val chapterBank = scopedBank?.takeUnless { temporaryBank == null && QuizRepository.isGroupPracticeScope() }
        ?.takeIf { it.chapters.isNotEmpty() || chapterSelection?.bankId == it.id }
    val chapter = chapterSelection?.takeIf { chapterBank?.id == it.bankId }
    val chapterTitle = chapter?.let { scope -> scopedBank?.let(scope::titleIn) ?: "章节已移除" }
    val settingsScopeKey = searchScope?.label ?: temporaryBank?.let { "BANK:${it.id}" } ?: QuizRepository.currentPracticeScopeKey()
    val practiceScopeKey = chapter?.progressKey ?: settingsScopeKey
    var showChapterPicker by rememberSaveable(chapterBank?.id) { mutableStateOf(false) }
    val practiceScopeLabel = searchScope?.label ?: temporaryBank?.name ?: QuizRepository.currentPracticeScopeLabel()
    val practiceSourceLabel = listOfNotNull(practiceScopeLabel, chapterTitle).joinToString(" · ")
    val autoNextScope = rememberCoroutineScope()
    val round = rememberPracticeRound()
    val singleQuestionAiSessions = round.analyses
    val missingAnswerAiReferences = round.references
    val practiceQuestions = QuizRepository.activePracticeQuestions()
    val question = QuizRepository.currentPracticeQuestion()
    val result = QuizRepository.practiceLastResult
    val isReciteMode = QuizRepository.practiceSessionReciteMode
    val slashedVersion = QuizRepository.slashedQuestions.joinToString("|") { "${it.bankId}:${it.questionKey}" }
    val sources = remember(searchScope, practiceScopeKey, QuizRepository.banks.toList(), slashedVersion) {
        searchScope?.sources(QuizRepository.banks)
            ?: chapter?.let(QuizRepository::chapterPracticeSources) ?: QuizRepository.activePracticePoolSources(temporaryBank)
    }
    val practiceCandidateQuestions = remember(sources) { sources.map { it.question } }
    val practiceScopeSummary = when {
        searchScope != null -> "来自 ${sources.distinctBy { it.bankId }.size} 个题库 · ${sources.size} 题"
        temporaryBank != null -> "单独练习 · ${sources.size} 题"
        else -> QuizRepository.currentPracticeScopeSummary()
    }
    val availableCounts = remember(practiceCandidateQuestions) {
        QuizRepository.questionTypeCounts(practiceCandidateQuestions)
    }
    val availableTypes = practiceTypeOrder.filter { (availableCounts[it] ?: 0) > 0 }
    val defaultPracticeTypes = remember(availableTypes) {
        availableTypes
            .filter { it in QuizRepository.objectiveQuestionTypes() }
            .toSet()
            .ifEmpty { availableTypes.toSet() }
            .ifEmpty { QuizRepository.objectiveQuestionTypes() }
    }
    val rememberedPracticeTypes = remember(
        practiceScopeKey,
        availableTypes,
        QuizRepository.rememberPracticeSettingsEnabled
    ) {
        if (QuizRepository.rememberPracticeSettingsEnabled) {
            QuizRepository.preferredPracticeTypes().filter { it in availableTypes }.toSet()
        } else {
            emptySet()
        }
    }
    val initialPracticeTypes = if (searchScope != null) availableTypes.toSet() else rememberedPracticeTypes.ifEmpty { defaultPracticeTypes }
    val initialQuestionCountMode = if (searchScope != null) "all" else if (QuizRepository.rememberPracticeSettingsEnabled) {
        QuizRepository.preferredPracticeQuestionCountMode
    } else "custom"
    val settingsRoundKey = QuizRepository.practiceOptionShuffleSeed
    var requestedQuestionCount by rememberSaveable(settingsScopeKey, settingsRoundKey) {
        mutableIntStateOf(if (QuizRepository.rememberPracticeSettingsEnabled) QuizRepository.preferredPracticeCustomQuestionCount else 20)
    }
    var selectedQuestionCountMode by rememberSaveable(settingsScopeKey, settingsRoundKey) { mutableStateOf(initialQuestionCountMode) }
    var selectedTypes by rememberSaveable(settingsScopeKey, settingsRoundKey, stateSaver = practiceTypeSaver) {
        mutableStateOf(initialPracticeTypes)
    }
    var practiceOrderMode by rememberSaveable(settingsScopeKey, settingsRoundKey) {
        mutableStateOf(
            if (QuizRepository.rememberPracticeSettingsEnabled) {
                QuizRepository.preferredPracticeOrderMode
            } else {
                QuizRepository.PRACTICE_ORDER_RANDOM
            }
        )
    }
    var searchFilter by rememberSaveable(settingsScopeKey) { mutableIntStateOf(0) }
    val filter = if (searchScope == null) QuizRepository.progressFilter else searchFilter
    var randomRangeText by rememberSaveable(practiceScopeKey, settingsRoundKey, filter) { mutableStateOf<String?>(null) }
    var sequentialStartMode by rememberSaveable(practiceScopeKey, settingsRoundKey) {
        mutableStateOf(if (searchScope != null) QuizRepository.SEQUENTIAL_START_FIRST else QuizRepository.SEQUENTIAL_START_LAST)
    }
    var sequentialCustomStartNumber by rememberSaveable(practiceScopeKey) {
        mutableIntStateOf(1)
    }
    var searchRecite by rememberSaveable(settingsScopeKey) { mutableStateOf(searchScope?.recite ?: false) }
    var searchMode by rememberSaveable(settingsScopeKey) { mutableStateOf(QuizRepository.preferredPracticeMode) }
    var searchBatchMode by rememberSaveable(settingsScopeKey) { mutableStateOf(QuizRepository.preferredPracticeBatchSizeMode) }
    var searchBatchSize by rememberSaveable(settingsScopeKey) { mutableIntStateOf(QuizRepository.preferredPracticeBatchGroupSize()) }
    val selectedPracticeMode = if (searchScope != null) searchMode else QuizRepository.preferredPracticeMode
    val selectedBatchGroupSizeMode = if (searchScope != null) searchBatchMode else QuizRepository.preferredPracticeBatchSizeMode
    val selectedBatchGroupSize = if (searchScope != null) searchBatchSize else QuizRepository.preferredPracticeBatchGroupSize()

    val effectiveSelectedTypes = selectedTypes.ifEmpty { defaultPracticeTypes }
    val setupReciteMode = if (searchScope != null) searchRecite else QuizRepository.practiceReciteModeEnabled
    var reciteAnswer by rememberSaveable(settingsScopeKey, settingsRoundKey) {
        mutableStateOf(if (searchScope == null && QuizRepository.rememberPracticeSettingsEnabled) {
            context.practiceFeedbackPrefs().getString("reciteAnswer", null)
        } else null)
    }
    val judgeAnswer = reciteAnswer.takeIf {
        setupReciteMode && QuestionType.JUDGE in effectiveSelectedTypes && QuestionType.JUDGE in availableTypes
    }
    val eligible = remember(sources, effectiveSelectedTypes, judgeAnswer) {
        sources.filter { it.question.type in effectiveSelectedTypes && it.question.matchesJudgeAnswer(judgeAnswer) }
    }
    val seenCount = remember(eligible, QuizRepository.banks.toList()) { QuizRepository.filterProgress(eligible, 2).size }
    val selectedAvailable = when (filter) {
        1 -> eligible.size - seenCount
        2 -> seenCount
        else -> eligible.size
    }
    val selectedQuestionCount = resolvePracticeQuestionCount(
        mode = selectedQuestionCountMode,
        customCount = requestedQuestionCount,
        availableCount = selectedAvailable
    )
    val wholeSequence = searchScope == null && !setupReciteMode && filter == 0 &&
        selectedPracticeMode == QuizRepository.PRACTICE_MODE_INSTANT &&
        practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL && selectedQuestionCountMode == "all"
    val trailCursor = if (wholeSequence) QuizRepository.sequenceCursor(practiceScopeKey, effectiveSelectedTypes, eligible) else null
    val sequentialProgressSnapshot = QuizRepository.sequentialPracticeProgressValue(
        progressKey = practiceScopeKey,
        reciteMode = setupReciteMode
    )
    val sequentialProgressStartNumber = remember(
        practiceScopeKey, filter,
        selectedTypes,
        selectedAvailable,
        sequentialProgressSnapshot,
        judgeAnswer,
        setupReciteMode
    ) {
        if (searchScope != null) 1 else QuizRepository.sequentialPracticeProgressIndex(
            bank = temporaryBank,
            allowedTypes = effectiveSelectedTypes,
            judgeAnswer = judgeAnswer,
            reciteMode = setupReciteMode,
            chapter = chapter
        ) + 1
    }
    val sequentialRangePreview = remember(
        practiceScopeKey, filter,
        selectedQuestionCount,
        selectedTypes,
        sequentialStartMode,
        sequentialCustomStartNumber,
        selectedAvailable,
        sequentialProgressSnapshot,
        judgeAnswer,
        setupReciteMode
    ) {
        if (searchScope != null) {
            val first = if (sequentialStartMode == QuizRepository.SEQUENTIAL_START_CUSTOM)
                sequentialCustomStartNumber.coerceAtMost(selectedAvailable) else 1
            if (selectedAvailable == 0) null else first to (first + selectedQuestionCount - 1).coerceAtMost(selectedAvailable)
        } else QuizRepository.sequentialPracticeRangePreview(
            questionCount = selectedQuestionCount,
            allowedTypes = effectiveSelectedTypes,
            judgeAnswer = judgeAnswer,
            startMode = sequentialStartMode,
            customStartNumber = sequentialCustomStartNumber,
            bank = temporaryBank,
            reciteMode = setupReciteMode,
            chapter = chapter
        )
    }
    val sequentialRangeText = if (wholeSequence) "完整答题卡 · $selectedAvailable 题。更改起点不会清除作答。" else sequentialRangePreview?.let { (start, end) ->
        val range = if (start == end) "本次范围：第 ${start} 题" else "本次范围：第 ${start} - ${end} 题"
        if (setupReciteMode) "背题进度：第 ${sequentialProgressStartNumber} 题 · $range" else range
    }
    val activeRandomRangeText = randomRangeText.takeIf { practiceOrderMode == QuizRepository.PRACTICE_ORDER_RANDOM }
    val activeRandomRange = activeRandomRangeText?.let { parsePracticeQuestionRange(it, selectedAvailable) }
    val effectiveQuestionCount = when {
        wholeSequence -> selectedAvailable
        practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL ->
            sequentialRangePreview?.let { (start, end) -> end - start + 1 } ?: 0
        activeRandomRangeText != null -> activeRandomRange?.let { it.last - it.first + 1 } ?: 0
        else -> selectedQuestionCount.takeIf { selectedAvailable > 0 } ?: 0
    }
    val configuredQuestionCount = when (selectedQuestionCountMode) {
        "50" -> 50
        "100" -> 100
        "custom" -> requestedQuestionCount
        else -> selectedQuestionCount
    }
    val startPracticeWithSettings: (Boolean) -> Unit = { restart ->
        val safeTypes = effectiveSelectedTypes
        val available = selectedAvailable
        val started = if (searchScope != null) {
            val randomize = practiceOrderMode == QuizRepository.PRACTICE_ORDER_RANDOM
            searchScope.start(
                candidates = QuizRepository.filterProgress(eligible, filter),
                count = effectiveQuestionCount,
                range = if (randomize) activeRandomRange else sequentialRangePreview?.let { it.first..it.second },
                randomize = randomize,
                mode = selectedPracticeMode,
                groupSize = selectedBatchGroupSize,
                reciteMode = setupReciteMode
            )
        } else if (activeRandomRangeText != null) {
            parsePracticeQuestionRange(activeRandomRangeText, available)?.let { range ->
                val count = range.last - range.first + 1
                QuizRepository.startRandomPracticeRangeSession(
                    range = range,
                    judgeAnswer = judgeAnswer,
                    allowedTypes = safeTypes,
                    practiceMode = if (setupReciteMode) QuizRepository.PRACTICE_MODE_INSTANT else selectedPracticeMode,
                    batchGroupSize = selectedBatchGroupSize.coerceIn(1, count),
                    reciteMode = setupReciteMode,
                    bank = temporaryBank,
                    chapter = chapter,
                    sourceLabel = practiceSourceLabel
                )
            }
        } else if (available > 0) {
            val count = selectedQuestionCount.coerceIn(1, available)
            QuizRepository.rememberPracticeSettings(
                context = context,
                questionCountMode = selectedQuestionCountMode,
                customQuestionCount = requestedQuestionCount.takeIf { selectedQuestionCountMode == "custom" },
                orderMode = practiceOrderMode,
                types = safeTypes
            )
            if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL) {
                QuizRepository.startSequentialPracticeSession(
                    wholeRange = wholeSequence,
                    restart = restart,
                    judgeAnswer = judgeAnswer,
                    questionCount = count,
                    allowedTypes = safeTypes,
                    startMode = sequentialStartMode,
                    customStartNumber = sequentialCustomStartNumber,
                    practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT else selectedPracticeMode,
                    batchGroupSize = selectedBatchGroupSize.coerceIn(1, count),
                    reciteMode = setupReciteMode,
                    bank = temporaryBank,
                    chapter = chapter,
                    sourceLabel = practiceSourceLabel
                )
            } else {
                QuizRepository.startPracticeSession(
                    questionCount = count,
                    allowedTypes = safeTypes,
                    sourceLabel = practiceSourceLabel,
                    sourceItems = QuizRepository.filterProgress(eligible),
                    sessionScopeType = if (temporaryBank != null) QuizRepository.PRACTICE_SCOPE_BANK else QuizRepository.practiceScopeType,
                    sessionScopeName = chapterTitle?.let { practiceSourceLabel },
                    randomize = true,
                    practiceMode = if (QuizRepository.practiceReciteModeEnabled) QuizRepository.PRACTICE_MODE_INSTANT else selectedPracticeMode,
                    batchGroupSize = selectedBatchGroupSize.coerceIn(1, count),
                    reciteMode = setupReciteMode
                )
            }
        } else false
        if (started == true && !setupReciteMode) {
            // Record the requested filters, never the randomly drawn questions or resume cursor.
            val sequential = practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL
            val batch = selectedPracticeMode == QuizRepository.PRACTICE_MODE_BATCH
            val bankIds = when {
                searchScope != null -> sources.map { it.bankId }.distinct()
                temporaryBank != null -> listOf(temporaryBank.id)
                else -> QuizRepository.currentPracticeScopeBanks().map { it.id }
            }
            // Keep bank IDs together so an appended backup can remap them without changing the filters.
            val config = org.json.JSONArray()
                .put("android-1").put(org.json.JSONArray(bankIds))
                .put(if (searchScope != null) "search" else practiceScopeKey.substringBefore(':'))
                .put(org.json.JSONArray(chapter?.chapterIds?.sorted().orEmpty()))
                .put(org.json.JSONArray(safeTypes.map { it.name }.sorted()))
                .put(filter).put(practiceOrderMode).put(selectedQuestionCountMode)
                .put(if (selectedQuestionCountMode == "custom") requestedQuestionCount else 0)
                .put(if (sequential) sequentialStartMode else activeRandomRangeText.orEmpty().trim())
                .put(if (sequential && sequentialStartMode == QuizRepository.SEQUENTIAL_START_CUSTOM) sequentialCustomStartNumber else 0)
                .put(selectedPracticeMode).put(if (batch) selectedBatchGroupSize else 0)
                .put(QuizRepository.practiceOptionShuffleEnabled)
                .put(!sequential && QuizRepository.practicePreferUnseenEnabled)
            if (searchScope != null) {
                val positions = bankIds.withIndex().associate { it.value to it.index }
                config.put(org.json.JSONArray(sources.map { org.json.JSONArray(listOf(positions.getValue(it.bankId), it.question.id)) }))
            }
            QuizRepository.practiceConfig = config.toString()
        }
    }

    val isPracticeRunning = QuizRepository.practiceQuestions.isNotEmpty()
    var confirmRestart by remember { mutableStateOf(false) }
    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("重新练习？") },
            text = { Text("将清空当前范围的答题卡并从第 1 题开始。学习记录、错题和其他题库的进度会保留。") },
            confirmButton = { TextButton(onClick = {
                confirmRestart = false
                if (QuizRepository.isWholeSequence) QuizRepository.restartWholeSequence()
                else {
                    sequentialStartMode = QuizRepository.SEQUENTIAL_START_LAST
                    startPracticeWithSettings(true)
                }
            }) { Text("重新练习") } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("取消") } }
        )
    }
    if (showChapterPicker && !isPracticeRunning && chapterBank != null) {
        val chapterCounts = remember(chapterBank, slashedVersion) {
            QuizRepository.activePracticePoolSources(chapterBank).groupingBy { it.question.chapterId }.eachCount()
        }
        ChapterScopePicker(
            bank = chapterBank,
            selection = chapter?.chapterIds,
            counts = chapterCounts,
            onDismiss = { showChapterPicker = false },
            onApply = { ids ->
                onChapterSelectionChange(ids?.let { ChapterPracticeScope(chapterBank.id, it) })
                showChapterPicker = false
            }
        )
    }
    var isPracticeProgressExpanded by rememberSaveable(QuizRepository.practiceOptionShuffleSeed) { mutableStateOf(false) }
    var showPracticeAnswerSheet by rememberSaveable(QuizRepository.practiceOptionShuffleSeed) { mutableStateOf(false) }
    val practiceAnsweredCount = QuizRepository.practiceAnsweredCount()
    val practiceAutoScoredAnsweredCount = QuizRepository.practiceAutoScoredAnsweredCount()
    val practiceCorrectCount = QuizRepository.practiceCorrectCount()
    val practiceAccuracy = if (practiceAutoScoredAnsweredCount == 0) 0 else practiceCorrectCount * 100 / practiceAutoScoredAnsweredCount
    val compactIsBatchPractice = QuizRepository.practiceMode == QuizRepository.PRACTICE_MODE_BATCH
    val compactBatchBeforeSubmit = compactIsBatchPractice && !QuizRepository.practiceBatchSubmitted
    val compactBatchScoredAnswered = if (compactIsBatchPractice && QuizRepository.practiceBatchSubmitted) {
        QuizRepository.practiceCurrentBatchAutoScoredSubmittedCount()
    } else {
        practiceAutoScoredAnsweredCount
    }
    val compactBatchCorrect = if (compactIsBatchPractice && QuizRepository.practiceBatchSubmitted) {
        QuizRepository.practiceCurrentBatchCorrectCount()
    } else {
        practiceCorrectCount
    }
    val compactBatchAccuracy = if (compactBatchScoredAnswered == 0) 0 else compactBatchCorrect * 100 / compactBatchScoredAnswered
    val displayNumber = QuizRepository.practiceDisplayNumber(QuizRepository.practiceIndex)
    val displayTotal = QuizRepository.practiceDisplayTotal
    LaunchedEffect(isReciteMode, QuizRepository.practiceOptionShuffleSeed, QuizRepository.practiceIndex) {
        if (isReciteMode && isPracticeRunning) QuizRepository.reciteVisited[QuizRepository.practiceIndex] = true
    }
    val compactProgressText = when {
        isReciteMode -> "$displayNumber/$displayTotal"
        compactBatchBeforeSubmit -> "${QuizRepository.practiceDraftAnsweredCount()}/${QuizRepository.practiceCurrentBatchTotal().coerceAtLeast(1)}"
        compactIsBatchPractice -> "$compactBatchAccuracy%"
        else -> "$practiceAccuracy%"
    }
    val compactProgressDescription = when {
        isReciteMode -> "背题进度 $compactProgressText，点击展开练习统计"
        compactBatchBeforeSubmit -> "当前组已答 $compactProgressText，点击展开练习统计"
        else -> "正确率 $compactProgressText，点击展开练习统计"
    }

    // 同题重建时保留阅读位置，换题或开始新一轮时重新从顶部显示。
    val (screenScrollState, reviewScrollState) = key(
        QuizRepository.practiceOptionShuffleSeed, QuizRepository.currentPracticeSessionKey()
    ) { rememberScrollState() to rememberScrollState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val nextTimer = remember { PracticeNextTimer(autoNextScope) }
    DisposableEffect(lifecycle, QuizRepository.practiceOptionShuffleSeed, QuizRepository.practiceIndex, isPracticeRunning) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) nextTimer.cancel()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            nextTimer.cancel()
        }
    }
    var practiceViewportHeight by remember { mutableIntStateOf(0) }
    var practiceHeaderHeight by remember { mutableIntStateOf(0) }
    val practiceCardBudget = with(LocalDensity.current) {
        practiceViewportHeight - practiceHeaderHeight -
            ShirohaSpacing.Sm.roundToPx() - ShirohaSpacing.Lg.roundToPx() - ShirohaDimens.PageBottomPadding.roundToPx()
    }
    LaunchedEffect(isPracticeRunning, practiceScopeKey) {
        if (!isPracticeRunning) {
            screenScrollState.scrollTo(0)
        }
    }

    PracticeViewport(
        running = isPracticeRunning,
        pinActions = QuizRepository.fixedPracticeActions && question != null,
        scroll = screenScrollState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("practice_viewport")
            .pointerInput(nextTimer) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    nextTimer.cancel()
                }
            }
            .onSizeChanged { practiceViewportHeight = it.height }
    ) { wide, fixed ->
        val header: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth().onSizeChanged { practiceHeaderHeight = it.height },
                verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                    if (!wide) Text(
                        text = "Practice",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "练习模式",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPracticeRunning && !isPracticeProgressExpanded) {
                                PracticeProgressCapsule(
                                    text = compactProgressText,
                                    accessibilityLabel = compactProgressDescription,
                                    onClick = { isPracticeProgressExpanded = true }
                                )
                            }
                            if (!isPracticeRunning) {
                                ActionPillButton(
                                    icon = if (searchScope != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Timer,
                                    text = if (searchScope != null) "返回搜索" else "切换考试",
                                    primary = false,
                                    modifier = Modifier.height(44.dp),
                                    onClick = if (searchScope != null) onReturnToSearch else onGoExam
                                )
                            }
                        }
                    }
                }

                if (!isPracticeRunning) CompactPracticeSetupHero()
                if (isPracticeRunning && chapterTitle != null && QuizRepository.practiceSourceLabel == practiceSourceLabel) {
                    Text(practiceSourceLabel, style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (wide) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (!fixed) header()

        if (!isPracticeRunning && practiceCandidateQuestions.isEmpty() && chapterBank == null) {
            GlassCard(modifier = Modifier.heightIn(min = with(LocalDensity.current) { practiceCardBudget.coerceAtLeast(0).toDp() })) {
                NoticeCard(if (searchScope != null) "这些题目已移除或已斩，请返回搜索重新选择。" else "还没有可练习题目。请先在导入页创建题库。")
            }
            return@PracticeViewport
        }

        if (QuizRepository.practiceQuestions.isEmpty()) {
            var confirmNew by remember { mutableStateOf(false) }
            QuizRepository.savedRoundLabel?.let { label ->
                if (confirmNew) {
                    AlertDialog(
                        onDismissRequest = { confirmNew = false },
                        title = { Text("开始新练习？") },
                        text = { Text("上次已提交的记录会保留，未提交的答案和本轮题序将被清除。") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmNew = false
                                startPracticeWithSettings(false)
                                if (QuizRepository.practiceQuestions.isNotEmpty()) QuizRepository.discardSavedRound()
                            }) { Text("开始新练习") }
                        },
                        dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("取消") } }
                    )
                }
                if (searchScope == null) GlassCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("上次未完成", fontWeight = FontWeight.SemiBold)
                            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = {
                            if (!QuizRepository.resumeSavedRound()) {
                                QuizRepository.discardSavedRound()
                                android.widget.Toast.makeText(context, "题目或记录已变化，请重新开始练习", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Text("继续本轮") }
                    }
                }
            }
            PracticeSetupPanel(
                temporarySearch = searchScope != null,
                filter = filter,
                onFilterChange = { if (searchScope == null) QuizRepository.progressFilter = it else searchFilter = it },
                seenCount = seenCount, poolSize = eligible.size, selectedAvailable = selectedAvailable,
                onAnalysis = { onOpenAnalysis(eligible) },
                modifier = Modifier.fillMaxWidth().testTag("practice_setup_panel"),
                cardBudgetPx = practiceCardBudget.takeIf { practiceViewportHeight > 0 },
                bankName = practiceScopeLabel,
                scopeSummary = practiceScopeSummary,
                chapterScope = chapterBank?.let { chapterTitle ?: "全部章节" },
                onSelectChapterScope = { showChapterPicker = true },
                totalQuestions = practiceCandidateQuestions.size,
                availableCounts = availableCounts,
                judgeAnswer = judgeAnswer,
                selectedTypes = effectiveSelectedTypes,
                selectedQuestionCount = effectiveQuestionCount,
                requestedQuestionCount = requestedQuestionCount,
                configuredQuestionCount = configuredQuestionCount,
                selectedQuestionCountMode = selectedQuestionCountMode,
                practiceOrderMode = practiceOrderMode,
                sequentialStartMode = sequentialStartMode,
                sequentialProgressStartNumber = trailCursor?.plus(1) ?: sequentialProgressStartNumber,
                onRestartSequence = if (trailCursor != null) ({ confirmRestart = true }) else null,
                sequentialCustomStartNumber = sequentialCustomStartNumber,
                sequentialRangeText = sequentialRangeText,
                sequentialRangePreviewStart = sequentialRangePreview?.first,
                randomRangeText = activeRandomRangeText,
                selectedPracticeMode = selectedPracticeMode,
                selectedBatchGroupSize = selectedBatchGroupSize.coerceIn(1, effectiveQuestionCount.coerceAtLeast(1)),
                selectedBatchGroupSizeMode = selectedBatchGroupSizeMode,
                reciteMode = setupReciteMode,
                onSelectReciteMode = {
                    if (searchScope != null) searchRecite = true else QuizRepository.setPracticeReciteModeEnabled(context, true)
                },
                onSelectPracticeMode = { mode ->
                    if (searchScope != null) {
                        searchRecite = false
                        searchMode = mode
                    } else QuizRepository.setPreferredPracticeMode(context, mode)
                },
                onSelectPracticeOrderMode = { mode ->
                    practiceOrderMode = mode
                    if (searchScope == null) QuizRepository.rememberPracticeSettings(context, orderMode = mode)
                },
                onSelectSequentialStartMode = { mode ->
                    sequentialStartMode = mode
                },
                onSelectSequentialCustomStart = { startNumber ->
                    sequentialCustomStartNumber = startNumber.coerceAtLeast(1)
                    sequentialStartMode = QuizRepository.SEQUENTIAL_START_CUSTOM
                },
                onSelectTypes = { updated, answer ->
                    if (setupReciteMode) {
                        reciteAnswer = answer.takeIf { QuestionType.JUDGE in updated }
                        if (searchScope == null && QuizRepository.rememberPracticeSettingsEnabled) {
                            context.practiceFeedbackPrefs().edit().putString("reciteAnswer", reciteAnswer).apply()
                        }
                    }
                    selectedTypes = updated
                    if (searchScope == null) QuizRepository.rememberPracticeSettings(
                        context = context,
                        types = updated
                    )
                },
                onSelectQuestionCount = { count, mode ->
                    if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_RANDOM) randomRangeText = null
                    requestedQuestionCount = count
                    selectedQuestionCountMode = mode
                    if (searchScope == null) QuizRepository.rememberPracticeSettings(
                        context = context,
                        questionCountMode = mode,
                        customQuestionCount = if (mode == "custom") count else null
                    )
                },
                onSelectQuestionRange = { range ->
                    if (practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL) {
                        sequentialCustomStartNumber = range.first
                        sequentialStartMode = QuizRepository.SEQUENTIAL_START_CUSTOM
                        requestedQuestionCount = range.last - range.first + 1
                        selectedQuestionCountMode = "custom"
                        if (searchScope == null) QuizRepository.rememberPracticeSettings(context, questionCountMode = "custom",
                            customQuestionCount = requestedQuestionCount)
                    } else {
                        randomRangeText = "${range.first}-${range.last}"
                    }
                },
                onSelectBatchGroupSize = { count, mode ->
                    if (searchScope != null) {
                        searchBatchMode = mode
                        searchBatchSize = count
                    } else QuizRepository.setPreferredPracticeBatchSize(context, mode, customSize = count.takeIf { mode == "custom" })
                },
                onStartPractice = {
                    if (!wholeSequence && QuizRepository.savedRoundLabel != null) confirmNew = true else startPracticeWithSettings(false)
                }
            )
            return@PracticeViewport
        }

        if (question == null) {
            GlassCard { NoticeCard("当前练习没有可显示的题目，请重新开始练习。") }
            return@PracticeViewport
        }

        val currentSessionKey = QuizRepository.currentPracticeSessionKey().orEmpty()
        val memoryReview = isReciteMode && (QuizRepository.reciteMemoryEnabled || QuizRepository.recallDueSession)
        val reciteMode = when {
            QuizRepository.reciteRevealMode == "mask" -> "mask"
            memoryReview -> "tap"
            else -> QuizRepository.reciteRevealMode
        }
        var showReciteAnswer by rememberSaveable(currentSessionKey, round.seed, reciteMode) { mutableStateOf(false) }
        val reciteRevealed = isReciteMode && (reciteMode == "direct" || showReciteAnswer)
        val savedResult = QuizRepository.practiceAnswerResults[currentSessionKey]
        val effectiveResult = result ?: savedResult?.let { saved ->
            QuestionCheckResult(
                question = question,
                userAnswer = saved.userAnswer,
                userBlankAnswers = saved.userBlankAnswers,
                correct = saved.correct,
                answerText = saved.answerText,
                autoScored = saved.autoScored
            )
        }
        val isSubmitted = effectiveResult != null
        val timeKey = QuizRepository.currentPracticeSessionKey()
        var asking by rememberSaveable(timeKey) { mutableStateOf(false) }
        var editingNote by rememberSaveable(timeKey) { mutableStateOf(false) }
        var copyingText by rememberSaveable(timeKey) { mutableStateOf(false) }
        val noteBank = QuizRepository.currentPracticeSourceBank()
        val canTakeNotes = remember(noteBank?.questions, question.id) {
            noteBank?.questions?.any { it.id == question.id } == true
        }
        if (editingNote && noteBank != null) {
            NoteSheet(noteBank.id, question.id, question.question) { editingNote = false }
        }
        val isBatchPractice = QuizRepository.practiceMode == QuizRepository.PRACTICE_MODE_BATCH
        val isBatchSubmitted = isBatchPractice && QuizRepository.practiceBatchSubmitted
        val isBatchBeforeSubmit = isBatchPractice && !QuizRepository.practiceBatchSubmitted
        val batchGroupStart = if (isBatchPractice) QuizRepository.practiceCurrentBatchStartIndex() else 0
        val batchGroupEnd = if (isBatchPractice) QuizRepository.practiceCurrentBatchEndIndex() else practiceQuestions.lastIndex
        val batchGroupIndexes = if (isBatchPractice) QuizRepository.practiceCurrentBatchIndexes() else practiceQuestions.indices.toList()
        val batchGroupTotal = if (isBatchPractice) QuizRepository.practiceCurrentBatchTotal() else practiceQuestions.size
        val batchGroupNumber = if (isBatchPractice) QuizRepository.practiceBatchGroupNumber() else 0
        val batchGroupCount = if (isBatchPractice) QuizRepository.practiceBatchGroupCount() else 0
        val canGoNext = if (isReciteMode) {
            if (isBatchPractice) QuizRepository.practiceIndex < batchGroupEnd else QuizRepository.practiceIndex < practiceQuestions.lastIndex
        } else if (isBatchPractice) {
            QuizRepository.practiceIndex < batchGroupEnd
        } else {
            QuizRepository.practiceIndex < practiceQuestions.lastIndex &&
                (isBatchBeforeSubmit || !QuizRepository.practiceNextRequiresResult || isSubmitted)
        }
        val displayedSelection = if (isReciteMode) emptyList() else effectiveResult?.userAnswer ?: QuizRepository.selectedAnswer
        val displayOptions = remember(
            currentSessionKey,
            question.options,
            QuizRepository.sessionShuffle,
            QuizRepository.practiceOptionShuffleSeed
        ) {
            practiceDisplayOptions(question, QuizRepository.sessionShuffle, QuizRepository.practiceOptionShuffleSeed, currentSessionKey)
        }
        val displayAnswerMap = remember(displayOptions) {
            displayOptions.associate { option -> option.originalKey.trim().uppercase() to option.displayKey }
        }
        val isCurrentQuestionFavorited = QuizRepository.isCurrentPracticeQuestionFavorited()
        val batchDraftAnsweredCount = QuizRepository.practiceDraftAnsweredCount()
        var showBatchSubmitConfirm by rememberSaveable(practiceQuestions.size, QuizRepository.practiceBatchSubmitted, batchGroupStart) { mutableStateOf(false) }
        var batchMissingAnswerAiRunning by round.batchRunning
        var showExitPracticeConfirm by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }
        var showUnsubmittedCompleteConfirm by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }
        var isUnsubmittedReviewMode by rememberSaveable(practiceQuestions.size) { mutableStateOf(false) }

        BackHandler(
            enabled = !showExitPracticeConfirm && !showBatchSubmitConfirm && !showPracticeAnswerSheet && !showUnsubmittedCompleteConfirm
        ) {
            showExitPracticeConfirm = true
        }

        val batchWrongIndexes = if (isBatchSubmitted) QuizRepository.practiceWrongQuestionIndexes() else emptyList()
        val batchReviewWrongOnly = QuizRepository.batchReviewWrongOnly && batchWrongIndexes.isNotEmpty()
        val pendingGrades = when {
            isBatchSubmitted -> batchGroupIndexes.filter(QuizRepository::pendingPracticeGrade)
            !isBatchPractice && !isReciteMode && practiceAnsweredCount == practiceQuestions.size ->
                practiceQuestions.indices.filter(QuizRepository::pendingPracticeGrade)
            else -> emptyList()
        }
        val batchReviewIndexes = if (isBatchSubmitted && batchReviewWrongOnly) batchWrongIndexes else if (isBatchPractice) batchGroupIndexes else practiceQuestions.indices.toList()
        val currentReviewPosition = batchReviewIndexes.indexOf(QuizRepository.practiceIndex)
        // Only explicit navigation can request a fade. Restoring state and auto-next bypass this path.
        var fadeTarget by remember(round.seed) { mutableStateOf<String?>(null) }
        fun navigate(action: () -> Unit) {
            val before = QuizRepository.currentPracticeQuestion()?.id
            action()
            val after = QuizRepository.currentPracticeQuestion()?.id
            if (!wide && QuizRepository.practiceQuestionFade && before != after &&
                android.animation.ValueAnimator.areAnimatorsEnabled()) {
                fadeTarget = after
            }
        }
        val opacity = remember(question.id) {
            androidx.compose.animation.core.Animatable(if (fadeTarget == question.id) 0.55f else 1f)
        }
        LaunchedEffect(opacity) {
            fadeTarget = null
            if (opacity.value < 1f) opacity.animateTo(1f, tween(125))
        }
        val goPreviousPractice = {
            if (isBatchSubmitted && batchReviewWrongOnly) {
                if (currentReviewPosition > 0) navigate { QuizRepository.goToPracticeQuestion(batchReviewIndexes[currentReviewPosition - 1]) }
            } else {
                navigate { QuizRepository.previousQuestion() }
            }
        }
        val goNextPractice = {
            if (isBatchSubmitted && batchReviewWrongOnly) {
                if (currentReviewPosition >= 0 && currentReviewPosition < batchReviewIndexes.lastIndex) {
                    navigate { QuizRepository.goToPracticeQuestion(batchReviewIndexes[currentReviewPosition + 1]) }
                }
            } else {
                navigate { QuizRepository.nextQuestion() }
            }
        }
        val canGoPreviousPractice = if (isBatchSubmitted && batchReviewWrongOnly) currentReviewPosition > 0 else if (isBatchPractice) QuizRepository.practiceIndex > batchGroupStart else QuizRepository.practiceIndex > 0
        val canGoNextPractice = if (isBatchSubmitted && batchReviewWrongOnly) {
            currentReviewPosition >= 0 && currentReviewPosition < batchReviewIndexes.lastIndex
        } else {
            canGoNext
        }
        val canStartNextBatchGroup = isBatchSubmitted && QuizRepository.canStartNextPracticeBatchGroup()
        val unsubmittedIndexes = if (!isBatchPractice && !isReciteMode) QuizRepository.practiceUnsubmittedQuestionIndexes() else emptyList()
        val unsubmittedCount = unsubmittedIndexes.size
        val isAtLastInstantQuestion = !isBatchPractice && !isReciteMode && QuizRepository.practiceIndex >= practiceQuestions.lastIndex
        val shouldOfferUnsubmittedCompletion = isAtLastInstantQuestion && unsubmittedCount > 0
        val isResolvingUnsubmitted = isUnsubmittedReviewMode && unsubmittedCount > 0
        val firstUnsubmittedIndex = unsubmittedIndexes.firstOrNull { it != QuizRepository.practiceIndex }
            ?: unsubmittedIndexes.firstOrNull()
        val nextUnsubmittedIndex = unsubmittedIndexes.firstOrNull { it > QuizRepository.practiceIndex }
            ?: unsubmittedIndexes.firstOrNull { it < QuizRepository.practiceIndex }
        val startUnsubmittedReview = {
            isUnsubmittedReviewMode = true
            firstUnsubmittedIndex?.let { navigate { QuizRepository.goToPracticeQuestion(it) } }
        }
        val goToNextUnsubmittedQuestion = {
            nextUnsubmittedIndex?.let { navigate { QuizRepository.goToPracticeQuestion(it) } }
        }
        val reviewing = showPracticeAnswerSheet || editingNote || copyingText || asking || showExitPracticeConfirm ||
            showBatchSubmitConfirm || batchMissingAnswerAiRunning ||
            showUnsubmittedCompleteConfirm || screenScrollState.isScrollInProgress || reviewScrollState.isScrollInProgress
        LaunchedEffect(reviewing) { if (reviewing) nextTimer.cancel() }
        val scheduleInstantAutoNextAfterSubmit: (String, Int, Boolean) -> Unit = { autoNextQuestionId, autoNextIndex, correct ->
            if (correct &&
                !isBatchPractice &&
                !isReciteMode &&
                !showPracticeAnswerSheet &&
                QuizRepository.practiceAutoNextEnabled &&
                autoNextIndex < practiceQuestions.lastIndex
            ) {
                nextTimer.schedule(context.autoNextDelayMs()) {
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                        !showPracticeAnswerSheet && !editingNote && !asking && !showExitPracticeConfirm &&
                        !screenScrollState.isScrollInProgress && !reviewScrollState.isScrollInProgress &&
                        QuizRepository.practiceIndex == autoNextIndex &&
                        QuizRepository.currentPracticeSessionKey() == autoNextQuestionId
                    ) {
                        QuizRepository.nextQuestion()
                    }
                }
            }
        }
        val scheduleBatchAutoNextAfterSelect: (String, Int) -> Unit = { autoNextQuestionId, autoNextIndex ->
            if (isBatchBeforeSubmit &&
                !isReciteMode &&
                !showPracticeAnswerSheet &&
                QuizRepository.practiceBatchAutoNextEnabled &&
                autoNextIndex < batchGroupEnd
            ) {
                nextTimer.schedule(180) {
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                        !showPracticeAnswerSheet && !editingNote && !asking && !showExitPracticeConfirm &&
                        !showBatchSubmitConfirm && !batchMissingAnswerAiRunning && !QuizRepository.practiceBatchSubmitted &&
                        QuizRepository.practiceIndex == autoNextIndex &&
                        QuizRepository.currentPracticeSessionKey() == autoNextQuestionId
                    ) {
                        QuizRepository.nextQuestion()
                    }
                }
            }
        }
        val currentMissingAnswerAiState = missingAnswerAiReferences[currentSessionKey] ?: MissingAnswerAiReferenceState()
        val waitingForReference = batchMissingAnswerAiRunning ||
            currentMissingAnswerAiState.status == MissingAnswerAiReferenceStatus.LOADING
        TrackTime(QuizRepository.practiceTime, timeKey?.takeUnless {
            isSubmitted || isReciteMode || QuizRepository.practiceBatchSubmitted || waitingForReference ||
                asking || editingNote || copyingText || showPracticeAnswerSheet || showExitPracticeConfirm ||
                showBatchSubmitConfirm || showUnsubmittedCompleteConfirm
        })
        val currentTemporaryAiDisplayAnswer = currentMissingAnswerAiState
            .takeIf { it.status == MissingAnswerAiReferenceStatus.READY && it.referenceAnswer.isNotEmpty() }
            ?.let { state ->
                when (question.type) {
                    QuestionType.SINGLE, QuestionType.MULTIPLE -> practiceAnswersForDisplay(state.referenceAnswer, displayAnswerMap).joinToString(" / ")
                    QuestionType.JUDGE -> practiceTemporaryAiReferenceDisplayAnswer(question, state.analysis ?: return@let state.displayAnswer, state.referenceAnswer)
                    else -> state.displayAnswer
                }
            }
            .orEmpty()
        if (copyingText) {
            val displayed = practiceQuestionForDisplay(question, displayOptions)
            val hideShared = displayed.isMatching && !reciteRevealed && QuizRepository.matchingIndexes(false)
                .any { QuizRepository.practiceResultCorrectAt(it) == null }
            PracticeTextDialog(if (hideShared) displayed.copy(commonAnalysis = "") else displayed,
                if (isReciteMode) reciteRevealed else isSubmitted, currentTemporaryAiDisplayAnswer) { copyingText = false }
        }
        val effectiveCorrectAnswersForDisplay = currentMissingAnswerAiState
            .takeIf { it.status == MissingAnswerAiReferenceStatus.READY && it.referenceAnswer.isNotEmpty() }
            ?.let { state -> optionCorrectAnswersForDisplay(question.copy(answer = state.referenceAnswer)) }
            ?: optionCorrectAnswersForDisplay(question)
        val hasLocalReferenceAnswer = practiceQuestionHasUsableReferenceAnswer(question)
        val shouldUseMissingAnswerAi = question.type != QuestionType.CLOZE &&
            QuizRepository.aiMissingAnswerReferenceEnabled && !hasLocalReferenceAnswer
        val finishCurrentPracticeSubmission: (List<String>?, String?) -> QuestionCheckResult? = finish@{ temporaryAnswer, temporaryAnswerText ->
            if (QuizRepository.currentPracticeSessionKey() != currentSessionKey ||
                QuizRepository.practiceAnswerResults.containsKey(currentSessionKey)) return@finish null
            val autoNextQuestionId = currentSessionKey
            val autoNextIndex = QuizRepository.practiceIndex
            val wasResolvingUnsubmitted = isResolvingUnsubmitted
            val submitted = QuizRepository.submitPracticeQuestion(
                temporaryReferenceAnswer = temporaryAnswer,
                temporaryReferenceAnswerText = temporaryAnswerText
            )
            if (submitted != null) {
                if (submitted.autoScored && (hasLocalReferenceAnswer || !temporaryAnswer.isNullOrEmpty()) &&
                    !isBatchPractice && !isReciteMode &&
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    autoNextScope.launch { PracticeFeedback.load(context).play(context, submitted.correct) }
                }
                if (wasResolvingUnsubmitted) {
                    if (QuizRepository.practiceUnsubmittedQuestionIndexes().isEmpty()) {
                        isUnsubmittedReviewMode = false
                        isPracticeProgressExpanded = true
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    }
                } else {
                    scheduleInstantAutoNextAfterSubmit(autoNextQuestionId, autoNextIndex, submitted.correct)
                }
            }
            submitted
        }
        // Finish on the active composition so a rotated-out Activity never submits or plays feedback.
        LaunchedEffect(round.pendingSubmission, currentSessionKey) {
            val pending = round.pendingSubmission ?: return@LaunchedEffect
            round.pendingSubmission = null
            if (pending == currentSessionKey && !isBatchPractice && !isReciteMode) {
                val reference = missingAnswerAiReferences[pending] ?: return@LaunchedEffect
                if (reference.status == MissingAnswerAiReferenceStatus.READY) {
                    finishCurrentPracticeSubmission(reference.referenceAnswer, reference.displayAnswer)
                } else {
                    finishCurrentPracticeSubmission(null, null)
                }
            }
        }
        val submitCurrentPracticeQuestion: () -> Unit = submit@{
            if (!shouldUseMissingAnswerAi) {
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            val cached = missingAnswerAiReferences[currentSessionKey]
            if (cached?.status == MissingAnswerAiReferenceStatus.READY && cached.referenceAnswer.isNotEmpty()) {
                finishCurrentPracticeSubmission(cached.referenceAnswer, cached.displayAnswer)
                return@submit
            }
            if (cached?.status == MissingAnswerAiReferenceStatus.LOADING) return@submit
            if (cached?.status == MissingAnswerAiReferenceStatus.REVIEW || cached?.status == MissingAnswerAiReferenceStatus.ERROR) {
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            if (!QuizRepository.isAiConfigured()) {
                missingAnswerAiReferences[currentSessionKey] = MissingAnswerAiReferenceState(
                    status = MissingAnswerAiReferenceStatus.ERROR,
                    message = "AI 尚未配置，本题已按“无可靠标准答案”提交，不会自动判错。"
                )
                finishCurrentPracticeSubmission(null, null)
                return@submit
            }

            val requestSessionKey = currentSessionKey
            val requestQuestion = question
            val requestUserAnswer = displayedSelection
            missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                status = MissingAnswerAiReferenceStatus.LOADING,
                message = "正在获取 AI 临时参考答案…"
            )
            round.requestFor(requestSessionKey) {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ShirohaAiClient.analyzeSingleQuestion(
                            apiBaseUrl = QuizRepository.aiApiBaseUrl,
                            apiKey = QuizRepository.aiApiKey,
                            modelName = QuizRepository.aiModelName,
                            question = requestQuestion,
                            userAnswer = requestUserAnswer,
                            prompts = QuizRepository.aiInstructions, timeoutSeconds = QuizRepository.aiTimeoutSeconds
                        )
                    }
                }
                result.onSuccess { analysis ->
                    val parsedReference = practiceTemporaryAiReferenceAnswer(requestQuestion, analysis)
                    if (parsedReference.isNotEmpty()) {
                        val displayAnswer = practiceTemporaryAiReferenceDisplayAnswer(requestQuestion, analysis, parsedReference)
                        missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.READY,
                            referenceAnswer = parsedReference,
                            displayAnswer = displayAnswer,
                            analysis = analysis,
                            message = "本题使用 AI 临时参考答案判定；结果不会写回题库或错题本。"
                        )
                    } else {
                        val message = buildString {
                            append("AI 未给出足够可靠的参考答案，本题不会自动判错。")
                            analysis.warning.trim().takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
                        }
                        missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.REVIEW,
                            analysis = analysis,
                            displayAnswer = analysis.suggestedAnswer.trim(),
                            message = message
                        )
                    }
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    missingAnswerAiReferences[requestSessionKey] = MissingAnswerAiReferenceState(
                        status = MissingAnswerAiReferenceStatus.ERROR,
                        message = "AI 临时参考答案获取失败：${error.message ?: "请检查接口配置或网络。"} 本题不会自动判错。"
                    )
                }
                if (QuizRepository.currentPracticeSessionKey() == requestSessionKey &&
                    QuizRepository.currentPracticeQuestion() == requestQuestion &&
                    QuizRepository.selectedAnswer == requestUserAnswer) {
                    round.pendingSubmission = requestSessionKey
                }
            }
        }
        val submitPracticeBatchWithMissingAnswerAi: () -> Unit = batchSubmit@{
            if (batchMissingAnswerAiRunning) return@batchSubmit
            val missingTargets = batchGroupIndexes.mapNotNull { index ->
                val targetQuestion = practiceQuestions.getOrNull(index) ?: return@mapNotNull null
                val sessionKey = QuizRepository.practiceSessionKeyAt(index) ?: return@mapNotNull null
                if (practiceQuestionHasUsableReferenceAnswer(targetQuestion)) null else Triple(index, sessionKey, targetQuestion)
            }
            if (!QuizRepository.aiMissingAnswerReferenceEnabled || missingTargets.isEmpty()) {
                QuizRepository.submitPracticeBatch()
                return@batchSubmit
            }
            if (!QuizRepository.isAiConfigured()) {
                missingTargets.forEach { (_, sessionKey, _) ->
                    missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                        status = MissingAnswerAiReferenceStatus.ERROR,
                        message = "AI 尚未配置，本题将按“无可靠标准答案”提交，不会自动判错。"
                    )
                }
                QuizRepository.submitPracticeBatch()
                return@batchSubmit
            }

            val batchSessionIdentity = batchGroupIndexes.mapNotNull(QuizRepository::practiceSessionKeyAt)
            batchMissingAnswerAiRunning = true
            round.batchRequest = round.requests.launch {
                val referenceAnswers = mutableMapOf<String, List<String>>()
                val referenceTexts = mutableMapOf<String, String>()
                try {
                    for ((_, sessionKey, targetQuestion) in missingTargets) {
                        val cached = missingAnswerAiReferences[sessionKey]
                        if (cached?.status == MissingAnswerAiReferenceStatus.READY && cached.referenceAnswer.isNotEmpty()) {
                            referenceAnswers[sessionKey] = cached.referenceAnswer
                            cached.displayAnswer.takeIf { it.isNotBlank() }?.let { referenceTexts[sessionKey] = it }
                            continue
                        }
                        missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                            status = MissingAnswerAiReferenceStatus.LOADING,
                            message = "正在获取 AI 临时参考答案…"
                        )
                        val userAnswer = QuizRepository.practiceDraftAnswers[sessionKey].orEmpty()
                        val aiResult = runCatching {
                            withContext(Dispatchers.IO) {
                                ShirohaAiClient.analyzeSingleQuestion(
                                    apiBaseUrl = QuizRepository.aiApiBaseUrl,
                                    apiKey = QuizRepository.aiApiKey,
                                    modelName = QuizRepository.aiModelName,
                                    question = targetQuestion,
                                    userAnswer = userAnswer,
                                    prompts = QuizRepository.aiInstructions, timeoutSeconds = QuizRepository.aiTimeoutSeconds
                                )
                            }
                        }
                        aiResult.onSuccess { analysis ->
                            val parsed = practiceTemporaryAiReferenceAnswer(targetQuestion, analysis)
                            if (parsed.isNotEmpty()) {
                                val display = practiceTemporaryAiReferenceDisplayAnswer(targetQuestion, analysis, parsed)
                                referenceAnswers[sessionKey] = parsed
                                referenceTexts[sessionKey] = display
                                missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                    status = MissingAnswerAiReferenceStatus.READY,
                                    referenceAnswer = parsed,
                                    displayAnswer = display,
                                    analysis = analysis,
                                    message = "本题使用 AI 临时参考答案判定；结果不会写回题库或错题本。"
                                )
                            } else {
                                missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                    status = MissingAnswerAiReferenceStatus.REVIEW,
                                    displayAnswer = analysis.suggestedAnswer.trim(),
                                    analysis = analysis,
                                    message = "AI 未给出足够可靠的参考答案，本题不会自动判错。${analysis.warning.trim().takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()}"
                                )
                            }
                        }.onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            missingAnswerAiReferences[sessionKey] = MissingAnswerAiReferenceState(
                                status = MissingAnswerAiReferenceStatus.ERROR,
                                message = "AI 临时参考答案获取失败：${error.message ?: "请检查接口配置或网络。"} 本题不会自动判错。"
                            )
                        }
                    }
                    val activeBatchIdentity = QuizRepository.practiceCurrentBatchIndexes().mapNotNull(QuizRepository::practiceSessionKeyAt)
                    if (round.seed == QuizRepository.practiceOptionShuffleSeed &&
                        !QuizRepository.practiceBatchSubmitted && activeBatchIdentity == batchSessionIdentity) {
                        QuizRepository.submitPracticeBatch(
                            temporaryReferenceAnswers = referenceAnswers,
                            temporaryReferenceAnswerTexts = referenceTexts
                        )
                    }
                } finally {
                    batchMissingAnswerAiRunning = false
                }
            }
        }

        val isPracticeComplete = !isReciteMode &&
            practiceQuestions.isNotEmpty() &&
            if (isBatchPractice) QuizRepository.isAllPracticeBatchGroupsSubmitted() else QuizRepository.practiceAnsweredCount() >= practiceQuestions.size
        if (wide && (isPracticeProgressExpanded || isPracticeComplete)) {
            LaunchedEffect(isPracticeProgressExpanded, isPracticeComplete) { reviewScrollState.scrollTo(0) }
        }
        val canShowSingleQuestionAiAnalysis = question.type != QuestionType.CLOZE && QuizRepository.aiSingleQuestionAnalysisEnabled && (reciteRevealed || effectiveResult != null)
        val singleQuestionAiSession = singleQuestionAiSessions[currentSessionKey] ?: SingleQuestionAiSessionState()
        var showSingleQuestionAiReanalyzeConfirm by rememberSaveable(currentSessionKey) { mutableStateOf(false) }
        var showSingleQuestionAiSaveConfirm by rememberSaveable(currentSessionKey) { mutableStateOf(false) }
        val updateSingleQuestionAiSession: ((SingleQuestionAiSessionState) -> SingleQuestionAiSessionState) -> Unit = { transform ->
            val currentState = singleQuestionAiSessions[currentSessionKey] ?: SingleQuestionAiSessionState()
            singleQuestionAiSessions[currentSessionKey] = transform(currentState)
        }
        val runSingleQuestionAiAnalysis: () -> Unit = {
            val currentAiState = singleQuestionAiSessions[currentSessionKey] ?: SingleQuestionAiSessionState()
            if (!QuizRepository.isAiConfigured()) {
                updateSingleQuestionAiSession { state ->
                    state.copy(error = "请先在 我的 → AI 设置 中填写 API 地址、API Key 和模型名称。")
                }
            } else if (currentAiState.loadingAction == null) {
                updateSingleQuestionAiSession { state ->
                    state.copy(
                        loadingAction = SingleQuestionAiLoadingAction.ANALYZE,
                        error = null,
                        saveNotice = null
                    )
                }
                round.requestFor(currentSessionKey) {
                    val conversationId = java.util.UUID.randomUUID().toString()
                    val requestUserAnswer = effectiveResult?.userAnswer ?: displayedSelection
                    val aiQuestion = practiceQuestionForDisplay(question, displayOptions)
                    val aiUserAnswer = practiceAnswersForDisplay(requestUserAnswer, displayAnswerMap)
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            ShirohaAiClient.analyzeSingleQuestion(
                                apiBaseUrl = QuizRepository.aiApiBaseUrl,
                                apiKey = QuizRepository.aiApiKey,
                                modelName = QuizRepository.aiModelName,
                                sessionId = conversationId,
                                question = aiQuestion,
                                userAnswer = aiUserAnswer,
                                prompts = QuizRepository.aiInstructions, timeoutSeconds = QuizRepository.aiTimeoutSeconds
                            )
                        }
                    }
                    result.onSuccess { analysis ->
                        updateSingleQuestionAiSession { state ->
                            state.copy(
                                sessionId = conversationId,
                                initialAnalysis = analysis,
                                analysis = analysis,
                                messages = emptyList(),
                                followUpExpanded = false,
                                followUpText = "",
                                loadingAction = null,
                                error = null,
                                saveNotice = null
                            )
                        }
                    }.onFailure { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        updateSingleQuestionAiSession { state ->
                            state.copy(
                                loadingAction = null,
                                error = "AI补解析失败：${error.message ?: "请检查接口配置或网络。"}"
                            )
                        }
                    }
                }
            }
        }
        val sendSingleQuestionAiFollowUp: () -> Unit = {
            val currentAiState = singleQuestionAiSessions[currentSessionKey] ?: SingleQuestionAiSessionState()
            val followUp = currentAiState.followUpText.trim()
            val currentAnalysis = currentAiState.analysis
            val initialAnalysis = currentAiState.initialAnalysis ?: currentAnalysis
            when {
                currentAnalysis == null || initialAnalysis == null -> {
                    updateSingleQuestionAiSession { state -> state.copy(error = "请先生成本题的 AI 解析。") }
                }
                followUp.isBlank() -> {
                    updateSingleQuestionAiSession { state -> state.copy(error = "请输入追问内容。") }
                }
                !QuizRepository.isAiConfigured() -> {
                    updateSingleQuestionAiSession { state ->
                        state.copy(error = "请先在 我的 → AI 设置 中填写 API 地址、API Key 和模型名称。")
                    }
                }
                currentAiState.loadingAction == null -> {
                    updateSingleQuestionAiSession { state ->
                        state.copy(
                            loadingAction = SingleQuestionAiLoadingAction.FOLLOW_UP,
                            error = null,
                            saveNotice = null
                        )
                    }
                    round.requestFor(currentSessionKey) {
                        val requestUserAnswer = effectiveResult?.userAnswer ?: displayedSelection
                        val aiQuestion = practiceQuestionForDisplay(question, displayOptions)
                        val aiUserAnswer = practiceAnswersForDisplay(requestUserAnswer, displayAnswerMap)
                        val conversation = currentAiState.messages.map { message ->
                            AiSingleQuestionConversationMessage(
                                role = if (message.isUser) "user" else "assistant",
                                content = message.content
                            )
                        }
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                ShirohaAiClient.followUpSingleQuestion(
                                    apiBaseUrl = QuizRepository.aiApiBaseUrl,
                                    apiKey = QuizRepository.aiApiKey,
                                    modelName = QuizRepository.aiModelName,
                                    question = aiQuestion,
                                    userAnswer = aiUserAnswer,
                                    initialAnalysis = initialAnalysis,
                                    currentAnalysisDraft = currentAnalysis.analysis,
                                    sessionId = currentAiState.sessionId,
                                    conversation = conversation,
                                    followUp = followUp,
                                    prompts = QuizRepository.aiInstructions, timeoutSeconds = QuizRepository.aiTimeoutSeconds
                                )
                            }
                        }
                        result.onSuccess { followUpResult ->
                            updateSingleQuestionAiSession { state ->
                                val activeAnalysis = state.analysis ?: currentAnalysis
                                state.copy(
                                    analysis = activeAnalysis.copy(
                                        analysis = followUpResult.revisedAnalysis,
                                        confidence = followUpResult.confidence,
                                        needsReview = activeAnalysis.needsReview || followUpResult.needsReview,
                                        warning = mergeAiWarnings(activeAnalysis.warning, followUpResult.warning)
                                    ),
                                    messages = state.messages + listOf(
                                        SingleQuestionAiChatMessage(isUser = true, content = followUp),
                                        SingleQuestionAiChatMessage(isUser = false, content = followUpResult.reply)
                                    ),
                                    followUpText = "",
                                    loadingAction = null,
                                    error = null,
                                    saveNotice = null
                                )
                            }
                        }.onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            updateSingleQuestionAiSession { state ->
                                state.copy(
                                    loadingAction = null,
                                    error = "追问失败：${error.message ?: "请检查接口配置或网络。"}"
                                )
                            }
                        }
                    }
                }
            }
        }
        val saveSingleQuestionAiAnalysis: () -> Unit = {
            val currentAiState = singleQuestionAiSessions[currentSessionKey] ?: SingleQuestionAiSessionState()
            val analysisDraft = currentAiState.analysis?.analysis.orEmpty().trim()
            val analysisForStorage = practiceAnalysisForStorage(analysisDraft, displayOptions).trim()
            if (analysisDraft.isBlank()) {
                updateSingleQuestionAiSession { state -> state.copy(error = "没有可保存的 AI 解析。") }
            } else if (QuizRepository.updateCurrentPracticeQuestionAnalysis(analysisForStorage)) {
                updateSingleQuestionAiSession { state ->
                    state.copy(
                        error = null,
                        saveNotice = "AI解析已保存到题库，当前答题结果保持不变。"
                    )
                }
            } else {
                updateSingleQuestionAiSession { state ->
                    state.copy(error = "保存失败：未找到这道题的源题库。", saveNotice = null)
                }
            }
        }

        val showInkOnDevice = QuizRepository.phoneInkAnnotationsEnabled
        val questionInk = rememberQuestionInkController(question) { strokes ->
            QuizRepository.saveQuestionInkAnnotations(question, strokes, fromExam = false)
        }
        val questionCardModifier = if (QuizRepository.swipeNavigationEnabled && !questionInk.enabled) {
            Modifier.questionSwipeNavigation(
                onSwipeLeft = {
                    when {
                        isResolvingUnsubmitted && nextUnsubmittedIndex != null -> goToNextUnsubmittedQuestion()
                        canGoNextPractice -> goNextPractice()
                        shouldOfferUnsubmittedCompletion -> startUnsubmittedReview()
                    }
                },
                onSwipeRight = { if (canGoPreviousPractice) goPreviousPractice() }
            )
        } else {
            Modifier
        }

        val progress: @Composable () -> Unit = {
            if (isPracticeProgressExpanded) {
                PracticeProgressCard(
                    total = if (isBatchPractice) batchGroupTotal else practiceQuestions.size,
                    answered = if (isBatchBeforeSubmit) batchDraftAnsweredCount else if (isBatchSubmitted) QuizRepository.practiceCurrentBatchSubmittedCount() else practiceAnsweredCount,
                    scoredAnswered = if (isBatchSubmitted) QuizRepository.practiceCurrentBatchAutoScoredSubmittedCount() else practiceAutoScoredAnsweredCount,
                    correct = if (isBatchSubmitted) QuizRepository.practiceCurrentBatchCorrectCount() else practiceCorrectCount,
                    batchBeforeSubmit = isBatchBeforeSubmit,
                    batchSubmitted = isBatchSubmitted,
                    batchGroupNumber = batchGroupNumber,
                    batchGroupCount = batchGroupCount,
                    wrongCount = batchWrongIndexes.size,
                    wrongOnly = batchReviewWrongOnly,
                    expanded = true,
                    reciteMode = isReciteMode,
                    reciteIndex = QuizRepository.practiceIndex + 1,
                    onToggleWrongOnly = if (isBatchSubmitted && !isReciteMode) {
                        QuizRepository::toggleBatchReviewWrongOnly
                    } else null,
                    onToggle = { isPracticeProgressExpanded = false }
                )
            }

            if (isPracticeComplete) {
                PracticeCompletionCard(
                    total = practiceQuestions.size,
                    answered = QuizRepository.practiceAnsweredCount(),
                    scoredAnswered = QuizRepository.practiceAutoScoredAnsweredCount(),
                    correct = QuizRepository.practiceCorrectCount(),
                    pendingCount = pendingGrades.size,
                    onRestart = {
                        if (QuizRepository.isWholeSequence) {
                            confirmRestart = true
                        } else if (QuizRepository.isSearchRound) {
                            if (!QuizRepository.repeatSearchRound()) {
                                android.widget.Toast.makeText(context, "本轮已无可练题目", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            QuizRepository.completePracticeSession()
                            startPracticeWithSettings(false)
                        }
                    },
                    onOpenRecords = {
                        QuizRepository.completePracticeSession()
                        onOpenRecords()
                    },
                    onExit = { QuizRepository.completePracticeSession() }
                )
            }
        }
        val questionBody: @Composable ColumnScope.() -> Unit = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stackActions = maxWidth.value / LocalDensity.current.fontScale < (if (isBatchPractice) 404f else 338f)
                @Composable fun Labels(modifier: Modifier) {
                    FlowRow(
                        modifier = modifier,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactPracticeChip(
                            if (isBatchPractice) "第 $batchGroupNumber 组 · ${QuizRepository.practiceIndex - batchGroupStart + 1} / $batchGroupTotal 题" else "第 $displayNumber / $displayTotal 题",
                            selected = true
                        )
                        CompactPracticeChip((if (question.isMatching) "B 型题" else typeLabel(question.type)))
                        if (isReciteMode) CompactPracticeChip("背题模式", selected = true)
                        if (batchReviewWrongOnly) CompactPracticeChip("只看错题", selected = true)
                        if (!isPracticeProgressExpanded && batchWrongIndexes.isNotEmpty()) {
                            PracticePanelCapsule(if (batchReviewWrongOnly) "看全部" else "只看错题") {
                                QuizRepository.toggleBatchReviewWrongOnly()
                            }
                        }
                        if (isBatchSubmitted && batchWrongIndexes.isEmpty()) {
                            CompactPracticeChip(if (compactBatchScoredAnswered == batchGroupTotal) "本组无错题" else "本组有待评题")
                        }
                    }
                }
                @Composable fun Tools() {
                    FavoriteQuestionIconButton(
                        favorited = isCurrentQuestionFavorited,
                        onClick = { QuizRepository.toggleCurrentPracticeFavorite(context) }
                    )
                    if (canTakeNotes) NoteButton(noteBank?.studyNotes?.containsKey(question.id) == true) { editingNote = true }
                    PracticeCopyButton { nextTimer.cancel(); copyingText = true }
                    if (QuizRepository.practiceQuickEditEnabled && question.type != QuestionType.CLOZE) {
                        QuickEditQuestionIconButton(onClick = onOpenQuickEdit)
                    }
                    if (QuizRepository.canSlashCurrentPracticeQuestion()) {
                        SlashQuestionRoundButton(
                            onClick = { QuizRepository.slashCurrentPracticeQuestion(context) }
                        )
                    }
                }
                if (stackActions) {
                    Column {
                        Labels(Modifier.fillMaxWidth())
                        FlowRow(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(4.dp)) { Tools() }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Labels(Modifier.weight(1f))
                        Tools()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // 无障碍朗读仍使用纯文本结果；题目本体交给 MathRichText 做真正的公式排版
            val questionText = LatexDisplayFormatter.format(question.question)
            val questionProgressText = if (isBatchPractice) {
                "第 $batchGroupNumber 组，第 ${QuizRepository.practiceIndex - batchGroupStart + 1} / $batchGroupTotal 题"
            } else {
                "第 $displayNumber / $displayTotal 题"
            }
            if (question.isMatching) {
                MatchingPanel(question, displayOptions.map { MatchingChoice(it.originalKey, it.displayKey, it.text) },
                    false, Modifier.fillMaxWidth().questionInkLayer(questionInk, "stem"), isReciteMode, reciteRevealed,
                    reviewIndexes = if (batchReviewWrongOnly) batchWrongIndexes else null) { key ->
                    QuizRepository.toggleAnswer(key, false)
                    if (!isBatchPractice && QuizRepository.practiceAutoSubmitEnabled) submitCurrentPracticeQuestion()
                    else if (isBatchBeforeSubmit && QuizRepository.practiceBatchAutoNextEnabled)
                        scheduleBatchAutoNextAfterSelect(currentSessionKey, QuizRepository.practiceIndex)
                }
            } else com.yiqiu.shirohaquiz.ui.components.QuestionCodeText(
                text = question.question,
                modifier = (if (QuizRepository.screenReaderAssistEnabled) {
                    Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "$questionProgressText，${(if (question.isMatching) "B 型题" else typeLabel(question.type))}。$questionText"
                    }
                } else {
                    Modifier
                }).questionInkLayer(questionInk, "stem"),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = QuizRepository.questionFontSizeSp().sp,
                    lineHeight = QuizRepository.questionLineHeightSp().sp
                ),
                fontWeight = FontWeight.SemiBold
            )
            if (question.images.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "images")) {
                QuestionImagesBlock(question.images, maxPreviewHeight = 360.dp, showMeta = true)
                }
            }
            Spacer(Modifier.height(18.dp))

            when (question.type) {
                QuestionType.CLOZE -> {
                    Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "cloze")) {
                    ClozeAnswerInputs(
                        question = question,
                        values = displayedSelection,
                        enabled = !isSubmitted && !isBatchSubmitted && !isReciteMode,
                        showCorrect = isSubmitted || isBatchSubmitted || reciteRevealed,
                        onAnswer = QuizRepository::updatePracticeClozeAnswer
                    )
                    }
                }
                QuestionType.SINGLE,
                QuestionType.MULTIPLE,
                QuestionType.JUDGE -> {
                    if (!question.isMatching) com.yiqiu.shirohaquiz.ui.components.ChoiceLayout(displayOptions, { it.text }) { option ->
                        Box(modifier = Modifier.fillMaxWidth().questionInkLayer(questionInk, "option:${option.originalKey}")) {
                        QuizOptionCard(
                            label = option.displayKey,
                            text = option.text,
                            selected = displayedSelection.any { it.trim().equals(option.originalKey, ignoreCase = true) },
                            resultStyle = practiceOptionResultStyle(
                                optionKey = option.originalKey,
                                correctAnswers = effectiveCorrectAnswersForDisplay,
                                result = effectiveResult,
                                revealAnswer = reciteRevealed
                            ),
                            onClick = {
                                if (!isSubmitted && !isReciteMode) {
                                    val isInstantAutoSubmitQuestion = question.type == QuestionType.SINGLE || question.type == QuestionType.JUDGE
                                    val shouldAutoSubmitInstant = !isBatchPractice &&
                                        QuizRepository.practiceAutoSubmitEnabled &&
                                        isInstantAutoSubmitQuestion
                                    val shouldBatchAutoNext = isBatchBeforeSubmit &&
                                        QuizRepository.practiceBatchAutoNextEnabled &&
                                        isInstantAutoSubmitQuestion
                                    QuizRepository.toggleAnswer(
                                        key = option.originalKey,
                                        multiple = question.type == QuestionType.MULTIPLE
                                    )
                                    if (shouldAutoSubmitInstant) {
                                        submitCurrentPracticeQuestion()
                                    } else if (shouldBatchAutoNext) {
                                        scheduleBatchAutoNextAfterSelect(currentSessionKey, QuizRepository.practiceIndex)
                                    }
                                }
                            }
                        )
                        }
                        Spacer(Modifier.height(if (QuizRepository.compactOptionsEnabled) 8.dp else 10.dp))
                    }
                }

                QuestionType.BLANK -> {
                    if (isReciteMode) {
                        if (reciteMode == "direct") NoticeCard("背题模式下直接查看参考答案和解析。")
                    } else if (MultiBlankSupport.hasStructuredAnswers(question)) {
                        MultiBlankAnswerInputs(
                            blankCount = question.blankAnswers.size,
                            values = displayedSelection,
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = QuizRepository::updatePracticeBlankAnswer
                        )
                    } else {
                        SubjectiveAnswerEditor(
                            type = question.type,
                            value = displayedSelection.firstOrNull().orEmpty(),
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = { QuizRepository.updatePracticeTextAnswer(it) }
                        )

                    }
                }

                QuestionType.SHORT -> {
                    if (isReciteMode) {
                        if (reciteMode == "direct") NoticeCard("背题模式下直接查看参考答案和解析。")
                    } else {
                        SubjectiveAnswerEditor(
                            type = question.type,
                            value = displayedSelection.firstOrNull().orEmpty(),
                            enabled = !isSubmitted && !isBatchSubmitted,
                            onValueChange = { QuizRepository.updatePracticeTextAnswer(it) }
                        )
                        if (savedResult != null && isSubmitted) {
                            key(currentSessionKey, round.seed) { PracticeGrade(currentSessionKey, savedResult) }
                        } else if (!isSubmitted && !isBatchSubmitted) {
                            Text(
                                if (isBatchPractice) "填写答案并提交本组后，可逐题自行给分或获取 AI 评分建议。"
                                else "填写答案并提交后，可自行给分或获取 AI 评分建议。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (showInkOnDevice && (questionInk.enabled || questionInk.strokes.any { it.anchor == "scratch" || it.anchor.isEmpty() })) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("手写草稿区", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = questionInk::cycleScratchHeight) { Text("高度 ${questionInk.scratchHeightDp}dp · 调整") }
                }
                Box(modifier = Modifier.fillMaxWidth().height(questionInk.scratchHeightDp.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    .questionInkLayer(questionInk, "scratch"))
            }
        }
        val submission: @Composable () -> Unit = {
            if (!isReciteMode && isBatchBeforeSubmit) {
                ActionPillButton(
                    Icons.Rounded.CheckCircle,
                    if (batchMissingAnswerAiRunning) "正在获取 AI 参考" else "提交本组",
                    primary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (fixed) 48.dp else 50.dp),
                    fillWidthContent = true,
                    enabled = !batchMissingAnswerAiRunning,
                    onClick = {
                        if (batchDraftAnsweredCount < batchGroupTotal) {
                            showBatchSubmitConfirm = true
                        } else {
                            submitPracticeBatchWithMissingAnswerAi()
                        }
                    }
                )
            } else if (!isReciteMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionPillButton(
                        Icons.AutoMirrored.Rounded.TextSnippet,
                        "查看解析",
                        primary = false,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (fixed) 48.dp else 50.dp),
                        fillWidthContent = true,
                        enabled = currentMissingAnswerAiState.status != MissingAnswerAiReferenceStatus.LOADING,
                        onClick = {
                            if (!isSubmitted) {
                                submitCurrentPracticeQuestion()
                            }
                        }
                    )
                    ActionPillButton(
                        Icons.Rounded.CheckCircle,
                        if (isSubmitted) "已提交" else "提交答案",
                        primary = !isSubmitted,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (fixed) 48.dp else 50.dp),
                        fillWidthContent = true,
                        enabled = !isSubmitted && currentMissingAnswerAiState.status != MissingAnswerAiReferenceStatus.LOADING,
                        onClick = {
                            if (!isSubmitted) {
                                submitCurrentPracticeQuestion()
                            }
                        }
                    )
                }
            }
        }
        val navigation: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionPillButton(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    "上一题",
                    primary = false,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (fixed) 48.dp else 50.dp),
                    fillWidthContent = true,
                    enabled = canGoPreviousPractice,
                    onClick = { goPreviousPractice() }
                )
                ActionPillButton(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    when {
                        isResolvingUnsubmitted && nextUnsubmittedIndex != null -> "继续补答"
                        isResolvingUnsubmitted -> "本题未交"
                        shouldOfferUnsubmittedCompletion -> "补答 $unsubmittedCount 题"
                        else -> "下一题"
                    },
                    primary = false,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (fixed) 48.dp else 50.dp),
                    fillWidthContent = true,
                    enabled = when {
                        isResolvingUnsubmitted -> nextUnsubmittedIndex != null
                        shouldOfferUnsubmittedCompletion -> firstUnsubmittedIndex != null
                        else -> canGoNextPractice
                    },
                    onClick = {
                        when {
                            isResolvingUnsubmitted -> goToNextUnsubmittedQuestion()
                            shouldOfferUnsubmittedCompletion -> startUnsubmittedReview()
                            else -> goNextPractice()
                        }
                    }
                )
            }
        }
        val review: @Composable ColumnScope.() -> Unit = {
            if (!wide) Spacer(Modifier.height(10.dp))
            if (isReciteMode && !reciteRevealed) {
                key(round.seed, currentSessionKey) {
                    RecitePrompt(question, noteBank?.id, reciteMode == "mask") { showReciteAnswer = true }
                }
            }
            if (!fixed) submission()
            // A reference may be ready while other questions in this batch are still loading.
            val showReference = when (currentMissingAnswerAiState.status) {
                MissingAnswerAiReferenceStatus.IDLE -> shouldUseMissingAnswerAi
                MissingAnswerAiReferenceStatus.LOADING -> true
                else -> isReciteMode || isSubmitted
            }
            if (pendingGrades.isNotEmpty() && QuizRepository.practiceIndex !in pendingGrades) {
                TextButton(onClick = {
                    if (batchReviewWrongOnly) QuizRepository.toggleBatchReviewWrongOnly()
                    navigate { QuizRepository.goToPracticeQuestion(pendingGrades.first()) }
                }) { Text("简答题待评分 · ${pendingGrades.size} 题 ›") }
            }
            if (showReference && !isReciteMode) {
                Spacer(Modifier.height(10.dp))
                MissingAnswerAiReferenceCard(
                    currentMissingAnswerAiState.copy(
                        displayAnswer = currentTemporaryAiDisplayAnswer.ifBlank { currentMissingAnswerAiState.displayAnswer }
                    )
                )
            }
            if (!fixed) {
                Spacer(Modifier.height(10.dp))
                navigation()
            }

            if (shouldOfferUnsubmittedCompletion || isResolvingUnsubmitted) {
                Spacer(Modifier.height(10.dp))
                ActionPillButton(
                    Icons.Rounded.CheckCircle,
                    "完成练习",
                    primary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    fillWidthContent = true,
                    onClick = { showUnsubmittedCompleteConfirm = true }
                )
            }

            if (isBatchSubmitted) {
                Spacer(Modifier.height(10.dp))
                ActionPillButton(
                    Icons.Rounded.PlayArrow,
                    if (canStartNextBatchGroup) "进入下一组" else "完成练习",
                    primary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    fillWidthContent = true,
                    onClick = {
                        if (canStartNextBatchGroup) {
                            QuizRepository.startNextPracticeBatchGroup()
                            isPracticeProgressExpanded = true
                        } else {
                            QuizRepository.completePracticeSession()
                        }
                    }
                )
            }


            if (showUnsubmittedCompleteConfirm) {
                UnsubmittedPracticeConfirmDialog(
                    unansweredCount = unsubmittedCount,
                    onDismiss = { showUnsubmittedCompleteConfirm = false },
                    onReturnToAnswer = {
                        showUnsubmittedCompleteConfirm = false
                        startUnsubmittedReview()
                    },
                    onComplete = {
                        QuizRepository.submitUnansweredPracticeQuestionsAsBlank()
                        showUnsubmittedCompleteConfirm = false
                        isUnsubmittedReviewMode = false
                        isPracticeProgressExpanded = true
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    }
                )
            }

            if (showExitPracticeConfirm) {
                PracticeExitConfirmDialog(
                    canSaveProgress = !isPracticeComplete && QuizRepository.canSaveRound(),
                    reciteMode = isReciteMode,
                    onDismiss = { showExitPracticeConfirm = false },
                    onDirectExit = {
                        showExitPracticeConfirm = false
                        if (isPracticeComplete) {
                            QuizRepository.completePracticeSession()
                        } else {
                            QuizRepository.endPracticeSession()
                        }
                    },
                    onSaveAndExit = {
                        showExitPracticeConfirm = false
                        QuizRepository.saveAndExitPractice()
                    }
                )
            }

            if (reciteRevealed || effectiveResult != null) {
                val temporaryAiAnswerText = currentTemporaryAiDisplayAnswer.takeIf { it.isNotBlank() }
                val answerText = temporaryAiAnswerText ?: when (question.type) {
                    QuestionType.SINGLE,
                    QuestionType.MULTIPLE -> practiceAnswersForDisplay(question.answer, displayAnswerMap)
                        .joinToString(" / ")
                        .ifBlank { "未识别答案" }
                    QuestionType.CLOZE -> effectiveResult?.answerText ?: ClozeSupport.answerSummary(question)
                    QuestionType.BLANK -> effectiveResult?.answerText ?: if (MultiBlankSupport.hasStructuredAnswers(question)) {
                        MultiBlankSupport.expectedAnswerText(question.blankAnswers)
                    } else {
                        question.answer.joinToString(" / ").ifBlank { "未识别答案" }
                    }
                    QuestionType.SHORT -> effectiveResult?.answerText
                        ?: question.answer.joinToString("\n\n").ifBlank { "未识别答案" }
                    else -> effectiveResult?.answerText ?: question.answer.joinToString(" / ").ifBlank { "未识别答案" }
                }
                Spacer(Modifier.height(16.dp))
                if (!isReciteMode && effectiveResult != null) {
                    if (effectiveResult.autoScored) {
                        AnswerResultCapsule(correct = effectiveResult.correct)
                    } else {
                        SubjectiveSubmittedCapsule(
                            label = if (!hasLocalReferenceAnswer && question.type != QuestionType.SHORT) "已提交 · 无可靠标准答案" else "已提交作答"
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val answerLabel = when {
                    temporaryAiAnswerText != null -> "AI 临时参考答案"
                    question.type == QuestionType.SHORT -> "参考答案"
                    else -> "正确答案"
                }
                NoticeCard("$answerLabel：\n$answerText", warning = false, renderMath = true)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "解析",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                com.yiqiu.shirohaquiz.ui.components.OptionRichText(
                    text = question.analysis.takeIf { it.isNotBlank() }
                        ?.let { com.yiqiu.shirohaquiz.importer.model.OptionPictures.compose(formatAnalysisForDisplay(practiceAnalysisForDisplay(com.yiqiu.shirohaquiz.importer.model.OptionPictures.plain(it), displayOptions)), com.yiqiu.shirohaquiz.importer.model.OptionPictures.sources(it)) }
                        ?: "暂无解析",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    isAnalysis = true
                )
                if (reciteRevealed && noteBank != null && (memoryReview || reciteMode == "mask" ||
                    noteBank.recall[question.id]?.reviews?.isNotEmpty() == true)) {
                    key(round.seed, currentSessionKey) {
                        ReciteReviewActions(
                            question, noteBank.id, reciteMode == "mask", memoryReview,
                            currentSessionKey,
                            onHide = { showReciteAnswer = false },
                            onRated = { if (canGoNextPractice) goNextPractice() }
                        )
                    }
                }
                if (canShowSingleQuestionAiAnalysis) {
                    Spacer(Modifier.height(14.dp))
                    SingleQuestionAiAnalysisPanel(
                        session = singleQuestionAiSession,
                        currentBankAnalysis = practiceAnalysisForDisplay(com.yiqiu.shirohaquiz.importer.model.OptionPictures.plain(question.analysis), displayOptions),
                        onAnalyze = {
                            nextTimer.cancel()
                            if (singleQuestionAiSession.analysis != null || singleQuestionAiSession.messages.isNotEmpty()) {
                                showSingleQuestionAiReanalyzeConfirm = true
                            } else {
                                runSingleQuestionAiAnalysis()
                            }
                        },
                        onToggleFollowUp = {
                            nextTimer.cancel()
                            updateSingleQuestionAiSession { state ->
                                state.copy(
                                    followUpExpanded = !state.followUpExpanded,
                                    error = null,
                                    saveNotice = null
                                )
                            }
                        },
                        onFollowUpTextChange = { value ->
                            updateSingleQuestionAiSession { state -> state.copy(followUpText = value, error = null) }
                        },
                        onSendFollowUp = sendSingleQuestionAiFollowUp,
                        onSave = {
                            val aiAnalysis = singleQuestionAiSession.analysis
                            val requiresConfirmation = question.analysis.isNotBlank() ||
                                aiAnalysis?.matchesLocalAnswer == false ||
                                aiAnalysis?.needsReview == true
                            if (requiresConfirmation) {
                                showSingleQuestionAiSaveConfirm = true
                            } else {
                                saveSingleQuestionAiAnalysis()
                            }
                        }
                    )
                }
            }

            if (showSingleQuestionAiReanalyzeConfirm) {
                AlertDialog(
                    onDismissRequest = { showSingleQuestionAiReanalyzeConfirm = false },
                    title = { Text("重新生成AI解析？") },
                    text = {
                        Text("重新生成成功后会清空当前题目的追问记录，但不会修改已经保存到题库的解析。")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSingleQuestionAiReanalyzeConfirm = false
                                runSingleQuestionAiAnalysis()
                            }
                        ) {
                            Text("重新生成")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSingleQuestionAiReanalyzeConfirm = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            if (showSingleQuestionAiSaveConfirm) {
                val aiAnalysis = singleQuestionAiSession.analysis
                val confirmMessage = buildString {
                    if (aiAnalysis?.matchesLocalAnswer == false || aiAnalysis?.needsReview == true) {
                        append("AI判断与题库答案可能不一致，或当前结果需要人工确认。\n\n")
                    }
                    if (question.analysis.isNotBlank()) {
                        append("当前题目已有解析，保存后将使用AI解析草稿覆盖原解析。\n\n")
                    }
                    append("本次操作只更新本题解析，不会修改题库答案，也不会清除当前答题结果。")
                }
                AlertDialog(
                    onDismissRequest = { showSingleQuestionAiSaveConfirm = false },
                    title = { Text("确认保存AI解析？") },
                    text = { Text(confirmMessage) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSingleQuestionAiSaveConfirm = false
                                saveSingleQuestionAiAnalysis()
                            }
                        ) {
                            Text(if (question.analysis.isNotBlank()) "确认覆盖" else "确认保存")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSingleQuestionAiSaveConfirm = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            if (showBatchSubmitConfirm) {
                BatchSubmitConfirmDialog(
                    unansweredCount = (batchGroupTotal - batchDraftAnsweredCount).coerceAtLeast(0),
                    onDismiss = { showBatchSubmitConfirm = false },
                    onConfirm = {
                        submitPracticeBatchWithMissingAnswerAi()
                        showBatchSubmitConfirm = false
                    }
                )
            }

            if (showPracticeAnswerSheet) {
                val answerSheetIndexes = if (isBatchPractice) batchGroupIndexes else practiceQuestions.indices.toList()
                val firstRestrictedUnsubmittedIndex = if (!isReciteMode && !isBatchPractice && QuizRepository.practiceNextRequiresResult) {
                    answerSheetIndexes.firstOrNull { index ->
                        val sessionKey = QuizRepository.practiceSessionKeyAt(index)
                        sessionKey == null || !QuizRepository.practiceAnswerResults.containsKey(sessionKey)
                    }
                } else {
                    null
                }
                val answerSheetEntries = answerSheetIndexes.map { index ->
                    val sessionKey = QuizRepository.practiceSessionKeyAt(index)
                    val submittedResult = sessionKey?.let { key -> QuizRepository.practiceAnswerResults[key] }
                    val canJump = when {
                        isReciteMode || isBatchPractice -> true
                        !QuizRepository.practiceNextRequiresResult -> true
                        submittedResult != null -> true
                        firstRestrictedUnsubmittedIndex == null -> true
                        index <= firstRestrictedUnsubmittedIndex -> true
                        index == QuizRepository.practiceIndex -> true
                        else -> false
                    }
                    val status = when {
                        isReciteMode && index in QuizRepository.reciteVisited -> PracticeAnswerSheetStatus.ANSWERED
                        isReciteMode -> PracticeAnswerSheetStatus.UNANSWERED
                        !canJump -> PracticeAnswerSheetStatus.LOCKED
                        isBatchBeforeSubmit && QuizRepository.isPracticeDraftAnswered(index) -> PracticeAnswerSheetStatus.ANSWERED
                        isBatchBeforeSubmit -> PracticeAnswerSheetStatus.UNANSWERED
                        submittedResult == null -> PracticeAnswerSheetStatus.UNANSWERED
                        !submittedResult.autoScored -> PracticeAnswerSheetStatus.PENDING_REVIEW
                        submittedResult.correct -> PracticeAnswerSheetStatus.CORRECT
                        else -> PracticeAnswerSheetStatus.INCORRECT
                    }
                    PracticeAnswerSheetEntry(
                        index = index,
                        number = if (isBatchPractice) index - answerSheetIndexes.first() + 1 else QuizRepository.practiceDisplayNumber(index),
                        recite = isReciteMode,
                        current = index == QuizRepository.practiceIndex,
                        status = status,
                        enabled = canJump
                    )
                }
                PracticeAnswerSheetDialog(
                    entries = answerSheetEntries,
                    batchBeforeSubmit = isBatchBeforeSubmit,
                    batchSubmitted = isBatchSubmitted,
                    batchGroupNumber = batchGroupNumber,
                    batchGroupCount = batchGroupCount,
                    onJump = { index ->
                        if (isBatchSubmitted && batchReviewWrongOnly && index !in batchWrongIndexes) {
                            QuizRepository.toggleBatchReviewWrongOnly()
                        }
                        navigate { QuizRepository.goToPracticeQuestion(index) }
                        showPracticeAnswerSheet = false
                        autoNextScope.launch { screenScrollState.scrollTo(0) }
                    },
                    onDismiss = { showPracticeAnswerSheet = false }
                )
            }
        }

        if (asking) AskDialog(question, isSubmitted || isBatchSubmitted, noteBank?.id, round) { asking = false }
        PracticeRoundLayout(
            wide = wide,
            questionModifier = questionCardModifier.questionLegacyInkLayer(questionInk)
                .then(if (wide || !QuizRepository.practiceQuestionFade) Modifier else Modifier.graphicsLayer { alpha = opacity.value }),
            fixedHeader = if (fixed) header else null,
            fixedActions = if (fixed) ({
                submission()
                navigation()
            }) else null,
            questionScroll = screenScrollState,
            reviewScroll = reviewScrollState,
            progress = progress,
            inkTools = { QuestionInkToolbar(questionInk, showForDevice = showInkOnDevice) },
            question = questionBody,
            review = review
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PracticeShortcut("答", "打开答题卡") { showPracticeAnswerSheet = true }
                    if (!isReciteMode) PracticeShortcut("问", "问 AI") { asking = true }
                }
                QuizSessionExitIconButton(
                    contentDescription = "退出练习",
                    onClick = { showExitPracticeConfirm = true }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeQuickEditScreen(
    onBack: () -> Unit
) {
    val question = QuizRepository.currentPracticeQuestion()
    val currentSessionKey = QuizRepository.currentPracticeSessionKey().orEmpty()

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        ShirohaHeader(
            kicker = "Quick Edit",
            title = "快速编辑题目",
            subtitle = "修正当前练习题后，可直接返回继续刷题。"
        )

        if (question == null) {
            GlassCard { NoticeCard("当前没有可编辑的练习题。") }
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "返回练习",
                primary = false,
                modifier = Modifier.height(44.dp),
                onClick = onBack
            )
            return
        }

        val round = rememberPracticeRound()
        val entry = rememberSaveable(currentSessionKey) { java.util.UUID.randomUUID().toString() }
        val draft = remember(round, entry) { round.edit(entry, question) }
        var questionText by draft.text
        val originalAnswer = question.answer.joinToString(if (question.type == QuestionType.SHORT) "\n\n" else " / ")
        var answerText by draft.answer
        var blankAnswerDrafts by draft.blanks
        var analysisText by draft.analysis
        var optionDrafts by draft.options
        var savedNotice by remember(currentSessionKey) { mutableStateOf("") }
        val isObjective = question.type == QuestionType.SINGLE ||
            question.type == QuestionType.MULTIPLE ||
            question.type == QuestionType.JUDGE
        val isStructuredBlank = question.type == QuestionType.BLANK && blankAnswerDrafts.isNotEmpty()
        val detectedBlankCount = MultiBlankSupport.countExplicitBlanks(questionText)

        // Only parse fields that actually changed. The editable text is a lossy view of answer groups.
        fun editedQuestion() = question.copy(
            question = if (questionText == question.question) question.question else questionText.trim(),
            options = if (!isObjective || optionDrafts == initialQuickEditOptions(question)) question.options
                else optionDrafts.map { it.copy(text = it.text.trim()) },
            answer = when {
                answerText == originalAnswer && blankAnswerDrafts == question.blankAnswers -> question.answer
                isStructuredBlank -> MultiBlankSupport.compatibilityAnswer(blankAnswerDrafts)
                else -> parseQuickEditAnswer(answerText, question.type, optionDrafts)
            },
            blankAnswers = blankAnswerDrafts,
            analysis = if (analysisText == question.analysis) question.analysis else analysisText.trim()
        )

        GlassCard {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip("第 ${question.number.ifBlank { "-" }} 题")
                StatusChip((if (question.isMatching) "B 型题" else typeLabel(question.type)))
                StatusChip("保留题型")
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = questionText,
                onValueChange = {
                    questionText = it
                    savedNotice = ""
                },
                label = { Text("题干") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
            )

            if (question.images.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                NoticeCard("图片题图暂不在快速编辑中修改，保存后会继续保留原题图片。")
            }

            if (question.isMatching) {
                NoticeCard("共用选项和公共解析请在题库编辑器中修改。")
            } else if (isObjective) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "选项",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                optionDrafts.forEachIndexed { index, option ->
                    com.yiqiu.shirohaquiz.ui.components.OptionEditor(
                        value = option.text,
                        onValueChange = { value ->
                            optionDrafts = optionDrafts.toMutableList().also { drafts ->
                                drafts[index] = option.copy(text = value)
                            }
                            savedNotice = ""
                        },
                        label = { Text("选项 ${option.key}") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionPillButton(
                        icon = Icons.Rounded.Add,
                        text = "新增选项",
                        primary = false,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        fillWidthContent = true,
                        onClick = {
                            nextQuickEditOptionKey(optionDrafts)?.let { key ->
                                optionDrafts = optionDrafts + Option(key = key, text = "")
                                savedNotice = ""
                            }
                        }
                    )
                    ActionPillButton(
                        icon = Icons.Rounded.DeleteOutline,
                        text = "删除最后",
                        primary = false,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        fillWidthContent = true,
                        enabled = optionDrafts.size > minimumOptionCount(question.type),
                        onClick = {
                            if (optionDrafts.size > minimumOptionCount(question.type)) {
                                optionDrafts = optionDrafts.dropLast(1)
                                savedNotice = ""
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            if (isStructuredBlank) {
                MultiBlankAnswerEditor(
                    blankAnswers = blankAnswerDrafts,
                    detectedBlankCount = detectedBlankCount,
                    onChange = {
                        blankAnswerDrafts = it
                        answerText = MultiBlankSupport.compatibilityAnswer(it).firstOrNull().orEmpty()
                        savedNotice = ""
                    },
                    onDisable = {
                        answerText = MultiBlankSupport.compatibilityAnswer(blankAnswerDrafts).firstOrNull().orEmpty()
                        blankAnswerDrafts = emptyList()
                        savedNotice = "已退出多空模式，保存后按旧版整体答案处理。"
                    }
                )
            } else {
                OutlinedTextField(
                    value = answerText,
                    onValueChange = {
                        answerText = it
                        savedNotice = ""
                    },
                    label = { Text(if (isObjective) "答案，例如 A 或 A/B" else "参考答案") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = when {
                        isObjective -> 1
                        question.type == QuestionType.SHORT -> 6
                        else -> 2
                    },
                    maxLines = if (question.type == QuestionType.SHORT) 16 else Int.MAX_VALUE,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = if (question.type == QuestionType.SHORT) ImeAction.Default else ImeAction.Next
                    )
                )
                if (question.type == QuestionType.BLANK && detectedBlankCount > 1) {
                    Spacer(Modifier.height(8.dp))
                    ActionPillButton(
                        icon = Icons.Rounded.Add,
                        text = "启用多空答案",
                        primary = false,
                        onClick = {
                            blankAnswerDrafts = MultiBlankSupport.initialGroups(questionText, parseQuickEditAnswer(answerText, question.type, emptyList()))
                            savedNotice = "请按题空顺序填写每一空答案。"
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            com.yiqiu.shirohaquiz.ui.components.OptionEditor(analysisField = true,
                value = analysisText,
                onValueChange = {
                    analysisText = it
                    savedNotice = ""
                },
                label = { Text("解析") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
            )
            Spacer(Modifier.height(10.dp))
            AiAnalysisFillPanel(
                question = editedQuestion(),
                currentAnalysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.plain(analysisText),
                onApplyAnalysis = { value ->
                    analysisText = com.yiqiu.shirohaquiz.importer.model.OptionPictures.compose(value, com.yiqiu.shirohaquiz.importer.model.OptionPictures.sources(analysisText))
                    savedNotice = "AI 建议解析已写入编辑框，保存后才会更新题库。"
                }
            )

            if (savedNotice.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                NoticeCard(savedNotice)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "取消",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                fillWidthContent = true,
                onClick = {
                    round.finishEditing(currentSessionKey, changed = false)
                    onBack()
                }
            )
            ActionPillButton(
                icon = Icons.Rounded.CheckCircle,
                text = "保存修改",
                primary = questionText.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                fillWidthContent = true,
                enabled = questionText.isNotBlank(),
                onClick = {
                    val updatedQuestion = editedQuestion()
                    if (QuizRepository.updateCurrentPracticeQuestion(updatedQuestion)) {
                        round.finishEditing(currentSessionKey, changed = updatedQuestion != question)
                        savedNotice = "已保存修改，当前练习题已刷新。"
                        onBack()
                    } else {
                        savedNotice = "保存失败：未找到这道题的源题库。"
                    }
                }
            )
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeSetupPanel(
    temporarySearch: Boolean,
    filter: Int,
    onFilterChange: (Int) -> Unit,
    seenCount: Int,
    poolSize: Int,
    selectedAvailable: Int,
    onAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
    cardBudgetPx: Int?,
    bankName: String,
    scopeSummary: String,
    chapterScope: String?,
    onSelectChapterScope: () -> Unit,
    totalQuestions: Int,
    availableCounts: Map<QuestionType, Int>,
    selectedTypes: Set<QuestionType>,
    selectedQuestionCount: Int,
    requestedQuestionCount: Int,
    configuredQuestionCount: Int,
    selectedQuestionCountMode: String,
    practiceOrderMode: String,
    sequentialStartMode: String,
    sequentialProgressStartNumber: Int,
    onRestartSequence: (() -> Unit)?,
    sequentialCustomStartNumber: Int,
    sequentialRangeText: String?,
    sequentialRangePreviewStart: Int?,
    randomRangeText: String?,
    selectedPracticeMode: String,
    selectedBatchGroupSize: Int,
    selectedBatchGroupSizeMode: String,
    reciteMode: Boolean,
    onSelectReciteMode: () -> Unit,
    onSelectPracticeMode: (String) -> Unit,
    onSelectPracticeOrderMode: (String) -> Unit,
    onSelectSequentialStartMode: (String) -> Unit,
    onSelectSequentialCustomStart: (Int) -> Unit,
    judgeAnswer: String?,
    onSelectTypes: (Set<QuestionType>, String?) -> Unit,
    onSelectQuestionCount: (Int, String) -> Unit,
    onSelectQuestionRange: (IntRange) -> Unit,
    onSelectBatchGroupSize: (Int, String) -> Unit,
    onStartPractice: () -> Unit
) {
    val context = LocalContext.current
    var setupDialog by rememberSaveable { mutableStateOf<PracticeSetupSetting?>(null) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    if (showProgress) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showProgress = false },
            title = { Text("练习进度与筛选") },
            text = {
                Column {
                    Text(bankName, style = MaterialTheme.typography.titleMedium)
                    ProgressChoices(seenCount, poolSize, filter, onFilterChange) {
                        showProgress = false
                        onAnalysis()
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showProgress = false }) { Text("完成") }
            }
        )
    }

    val sequential = practiceOrderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL
    val batch = !reciteMode && selectedPracticeMode == QuizRepository.PRACTICE_MODE_BATCH
    val density = LocalDensity.current
    val verticalPadding = ShirohaSpacing.Lg
    val contentBudgetPx = cardBudgetPx?.minus(with(density) { verticalPadding.roundToPx() * 2 })

    GlassCard(modifier = modifier, contentPadding = 0.dp) {
        PracticeSetupGroups(
            modifier = Modifier.padding(horizontal = ShirohaSpacing.Xl, vertical = verticalPadding),
            contentBudgetPx = contentBudgetPx,
            canCollapseRules = !reciteMode && !batch,
            beforeRules = { compactSpacing ->
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f).then(
                            if (compactSpacing) Modifier.clickable { showProgress = true } else Modifier
                        )) {
                            Text(
                                text = bankName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            val filterLabel = when (filter) {
                                1 -> "只练未做"
                                2 -> "只练已做"
                                else -> "筛选"
                            }
                            Text(
                                text = if (compactSpacing) "已练 $seenCount / $poolSize · $filterLabel ›" else scopeSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (compactSpacing) {
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { seenCount.toFloat() / poolSize.coerceAtLeast(1) },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    trackColor = ShirohaColors.BrandPrimarySoft
                                )
                            }
                        }
                        ActionPillButton(
                            icon = Icons.Rounded.PlayArrow,
                            text = when {
                                selectedQuestionCount == 0 -> "暂无题目"
                                onRestartSequence != null && sequentialStartMode == QuizRepository.SEQUENTIAL_START_LAST -> "继续练习"
                                else -> "开始练习"
                            },
                            enabled = selectedQuestionCount > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = { if (selectedQuestionCount > 0) onStartPractice() }
                        )
                    }
                }
                Column {
                    Spacer(Modifier.height(if (compactSpacing) ShirohaSpacing.Xs else ShirohaSpacing.Sm))
                    if (!compactSpacing) ProgressChoices(seenCount, poolSize, filter, onFilterChange, onAnalysis)
                    Text("练习方式", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(ShirohaSpacing.Xs))
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
                    ) {
                        PracticeSetupChoice("随机抽题", !sequential, Modifier.weight(1f)) {
                            onSelectPracticeOrderMode(QuizRepository.PRACTICE_ORDER_RANDOM)
                        }
                        PracticeSetupChoice("顺序刷题", sequential, Modifier.weight(1f)) {
                            onSelectPracticeOrderMode(QuizRepository.PRACTICE_ORDER_SEQUENTIAL)
                        }
                    }
                    Spacer(Modifier.height(ShirohaSpacing.Sm))
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
                    ) {
                        PracticeSetupChoice("即时反馈", !reciteMode && !batch, Modifier.weight(1f)) {
                            onSelectPracticeMode(QuizRepository.PRACTICE_MODE_INSTANT)
                        }
                        PracticeSetupChoice("批量做题", batch, Modifier.weight(1f)) {
                            onSelectPracticeMode(QuizRepository.PRACTICE_MODE_BATCH)
                        }
                        PracticeSetupChoice("背题", reciteMode, Modifier.weight(1f), onClick = onSelectReciteMode)
                    }
                }

                Column {
                    PracticeSectionDivider("本轮参数", compactSpacing)
                    if (chapterScope != null) {
                        SelectionField("章节范围", chapterScope, detail = "$totalQuestions 题", onClick = onSelectChapterScope)
                        Spacer(Modifier.height(ShirohaSpacing.Sm))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                        val typeCount = selectedTypes.count { (availableCounts[it] ?: 0) > 0 }
                        val typeLabel = when {
                            judgeAnswer == null -> "题型 · $typeCount 类"
                            typeCount == 1 -> "判断 · $judgeAnswer"
                            else -> "$typeCount 类 · 判断$judgeAnswer"
                        }
                        PracticeParameterField(typeLabel, Modifier.weight(1f)) {
                            setupDialog = PracticeSetupSetting.TYPES
                        }
                        val countLabel = when {
                            randomRangeText != null && selectedQuestionCount == 0 -> "范围超出"
                            randomRangeText != null -> randomRangeText
                            selectedAvailable > 0 -> "$selectedQuestionCount / $selectedAvailable 题"
                            else -> "0 题"
                        }
                        PracticeParameterField("题量 · $countLabel", Modifier.weight(1f)) {
                            setupDialog = PracticeSetupSetting.COUNT
                        }
                    }
                    if (selectedAvailable <= 0) {
                        Spacer(Modifier.height(ShirohaSpacing.Xs))
                        val emptyTip = if (totalQuestions > 0) "当前筛选没有可练题，可调整题型或范围。" else "当前范围没有可练习题目。"
                        NoticeCard(emptyTip, warning = true)
                    }

                    val startNumber = sequentialRangePreviewStart ?: sequentialCustomStartNumber
                    val start = when (sequentialStartMode) {
                        QuizRepository.SEQUENTIAL_START_FIRST -> "从头开始" to "从头开始"
                        QuizRepository.SEQUENTIAL_START_CUSTOM -> "从第 $startNumber 题开始" to "第 $startNumber 题"
                        else -> if (judgeAnswer == null) "继续上次 · 第 $sequentialProgressStartNumber 题" to "继续上次"
                            else "从头开始" to "从头开始"
                    }
                    Spacer(Modifier.height(ShirohaSpacing.Sm))
                    if (sequential && batch) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth >= 268.dp && density.fontScale <= 1.2f) {
                                Row(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                                    PracticeParameterField(start.first, Modifier.weight(1f), start.second) {
                                        setupDialog = PracticeSetupSetting.START
                                    }
                                    PracticeParameterField("每组 · $selectedBatchGroupSize 题", Modifier.weight(1f)) {
                                        setupDialog = PracticeSetupSetting.BATCH_OPTIONS
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                                    PracticeParameterField(start.first, shortLabel = start.second) {
                                        setupDialog = PracticeSetupSetting.START
                                    }
                                    PracticeParameterField("每组 · $selectedBatchGroupSize 题") {
                                        setupDialog = PracticeSetupSetting.BATCH_OPTIONS
                                    }
                                }
                            }
                        }
                    } else if (sequential) {
                        PracticeParameterField(start.first, shortLabel = start.second) {
                            setupDialog = PracticeSetupSetting.START
                        }
                    } else {
                        if (batch) {
                            PracticeParameterField("每组 · $selectedBatchGroupSize 题") {
                                setupDialog = PracticeSetupSetting.BATCH_OPTIONS
                            }
                            Spacer(Modifier.height(ShirohaSpacing.Sm))
                        }
                        if (filter == 0) PracticeSetupSwitch("优先未做题", QuizRepository.practicePreferUnseenEnabled) {
                            QuizRepository.setPracticePreferUnseenEnabled(context, it)
                        }
                    }
                }
                PracticeSectionDivider("答题设置", compactSpacing)
            },
            inlineRules = {
                when {
                    reciteMode -> ReciteSetup()
                    batch -> {
                        PracticeSetupSwitch(
                            "选后自动切题", QuizRepository.practiceBatchAutoNextEnabled,
                            detail = "单选、判断选后切题。整组提交后判分。"
                        ) { QuizRepository.setPracticeBatchAutoNextEnabled(context, it) }
                        PracticeSetupSwitch(
                            "提交后默认只看错题", QuizRepository.batchWrongOnlyDefault,
                            detail = "复盘时切换，后续各组沿用本轮选择。"
                        ) { QuizRepository.setBatchWrongOnlyDefault(context, it) }
                    }
                    else -> InstantPracticeSwitches()
                }
            },
            collapsedRules = {
                PracticeParameterField("刷题设置") { setupDialog = PracticeSetupSetting.INSTANT_OPTIONS }
            }
        )
    }

    setupDialog?.let { setting ->
        val initialMode = when (setting) {
            PracticeSetupSetting.COUNT -> if (randomRangeText != null) "custom" else selectedQuestionCountMode
            PracticeSetupSetting.START -> sequentialStartMode
            PracticeSetupSetting.BATCH_OPTIONS -> selectedBatchGroupSizeMode
            else -> ""
        }
        val availableTypes = practiceTypeOrder.filter { (availableCounts[it] ?: 0) > 0 }
        var draftTypes by rememberSaveable(setting, stateSaver = practiceTypeSaver) {
            mutableStateOf(selectedTypes.intersect(availableTypes.toSet()))
        }
        var draftJudgeAnswer by rememberSaveable(setting) { mutableStateOf(judgeAnswer) }
        var draftMode by rememberSaveable(setting) { mutableStateOf(initialMode) }
        val max = if (setting == PracticeSetupSetting.BATCH_OPTIONS) selectedQuestionCount else selectedAvailable
        var customText by rememberSaveable(setting) {
            mutableStateOf(
                if (setting == PracticeSetupSetting.COUNT && randomRangeText != null) randomRangeText else when (setting) {
                    PracticeSetupSetting.START -> sequentialCustomStartNumber.coerceIn(1, max.coerceAtLeast(1))
                    PracticeSetupSetting.BATCH_OPTIONS -> selectedBatchGroupSize.coerceAtLeast(1)
                    else -> requestedQuestionCount.takeIf { initialMode == "custom" } ?: selectedQuestionCount.coerceAtLeast(1)
                }.toString()
            )
        }
        val presets = when (setting) {
            PracticeSetupSetting.COUNT -> buildList {
                if (max >= 50) add(PracticePreset("50", "50 题", 50))
                if (max >= 100) add(PracticePreset("100", "100 题", 100))
                if (max > 1) add(PracticePreset("half", "一半", max / 2, "${max / 2} 题"))
                if (max > 0) add(PracticePreset("all", "全部", max, "$max 题"))
            }
            PracticeSetupSetting.BATCH_OPTIONS -> listOf(10, 20).map {
                PracticePreset(it.toString(), "$it 题", it)
            }
            else -> emptyList()
        }
        val customMode = if (setting == PracticeSetupSetting.START) QuizRepository.SEQUENTIAL_START_CUSTOM else "custom"
        val customSelected = draftMode == customMode
        val inputValue = customText.trim().toIntOrNull()?.takeIf { it in 1..max }
        val inputRange = if (setting == PracticeSetupSetting.COUNT && customSelected) {
            parsePracticeQuestionRange(customText, max)
        } else null
        val countValue = if (customSelected) inputRange?.let { it.last - it.first + 1 } ?: inputValue else
            presets.firstOrNull { it.mode == draftMode && it.value <= max }?.value
        val canApply = when (setting) {
            PracticeSetupSetting.TYPES -> draftTypes.isNotEmpty()
            PracticeSetupSetting.START -> max > 0 && (!customSelected || inputValue != null)
            PracticeSetupSetting.INSTANT_OPTIONS -> true
            else -> selectedAvailable > 0 && countValue != null
        }
        AlertDialog(
            onDismissRequest = { setupDialog = null },
            shape = RoundedCornerShape(ShirohaRadius.Lg),
            title = { Text(setting.title, style = MaterialTheme.typography.titleLarge) },
            dismissButton = {
                if (setting != PracticeSetupSetting.INSTANT_OPTIONS) TextButton(onClick = { setupDialog = null }) { Text("取消") }
            },
            confirmButton = {
                Button(enabled = canApply, onClick = {
                    when (setting) {
                        PracticeSetupSetting.TYPES -> onSelectTypes(draftTypes, draftJudgeAnswer)
                        PracticeSetupSetting.COUNT -> if (inputRange != null) {
                            onSelectQuestionRange(inputRange)
                        } else countValue?.let { onSelectQuestionCount(it, draftMode) }
                        PracticeSetupSetting.START -> if (customSelected) {
                            inputValue?.let(onSelectSequentialCustomStart)
                        } else {
                            onSelectSequentialStartMode(draftMode)
                        }
                        PracticeSetupSetting.BATCH_OPTIONS -> countValue?.let { onSelectBatchGroupSize(it, draftMode) }
                        PracticeSetupSetting.INSTANT_OPTIONS -> Unit
                    }
                    setupDialog = null
                }) { Text(if (setting == PracticeSetupSetting.INSTANT_OPTIONS) "完成" else "确定") }
            },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
                ) {
                    when (setting) {
                        PracticeSetupSetting.TYPES -> {
                            if (availableTypes.isEmpty()) Text("当前范围没有可选题型。")
                            availableTypes.forEach { type ->
                                val checked = type in draftTypes
                                PracticeDialogOption(compactTypeLabel(type), checked,
                                    detail = "${availableCounts[type]} 题", checkbox = true
                                ) {
                                    if (!checked) draftTypes = draftTypes + type
                                    else if (draftTypes.size > 1) draftTypes = draftTypes - type
                                }
                                if (reciteMode && checked && type == QuestionType.JUDGE) {
                                    Text("判断题标准答案", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs)) {
                                        listOf(null, "正确", "错误").forEach { answer ->
                                            PracticeSetupChoice(answer ?: "全部", answer == draftJudgeAnswer) {
                                                draftJudgeAnswer = answer
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        PracticeSetupSetting.COUNT, PracticeSetupSetting.BATCH_OPTIONS -> {
                            val summary = when {
                                selectedAvailable == 0 -> "当前范围没有可选题。"
                                setting == PracticeSetupSetting.BATCH_OPTIONS -> "本轮 $max 题"
                                configuredQuestionCount > max -> "当前可选 $max 题 · 原选 $configuredQuestionCount 题"
                                else -> "当前可选 $max 题"
                            }
                            Text(summary, style = MaterialTheme.typography.bodySmall)
                            PracticePresetGrid(presets, draftMode, max) { draftMode = it }
                            PracticeDialogOption("自定义", customSelected, enabled = selectedAvailable > 0) {
                                draftMode = customMode
                            }
                        }
                        PracticeSetupSetting.START -> {
                            sequentialRangeText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (!temporarySearch && judgeAnswer == null) PracticeDialogOption("继续上次", draftMode == QuizRepository.SEQUENTIAL_START_LAST,
                                detail = "第 $sequentialProgressStartNumber 题", enabled = max > 0
                            ) { draftMode = QuizRepository.SEQUENTIAL_START_LAST }
                            PracticeDialogOption("从头开始", draftMode == QuizRepository.SEQUENTIAL_START_FIRST ||
                                (judgeAnswer != null && draftMode == QuizRepository.SEQUENTIAL_START_LAST),
                                enabled = max > 0
                            ) { draftMode = QuizRepository.SEQUENTIAL_START_FIRST }
                            PracticeDialogOption("自选题号", customSelected, enabled = max > 0) { draftMode = customMode }
                            if (onRestartSequence != null) TextButton(onClick = {
                                setupDialog = null
                                onRestartSequence()
                            }) { Text("重新练习", color = MaterialTheme.colorScheme.error) }
                        }
                        PracticeSetupSetting.INSTANT_OPTIONS -> InstantPracticeSwitches()
                    }
                    if (customSelected && setting != PracticeSetupSetting.TYPES && setting != PracticeSetupSetting.INSTANT_OPTIONS) {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { customText = it.take(if (setting == PracticeSetupSetting.COUNT) 32 else 10) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(when (setting) {
                                PracticeSetupSetting.START -> "题号"
                                PracticeSetupSetting.COUNT -> "题量或题号范围"
                                else -> "题量"
                            }) },
                            supportingText = {
                                Text(when {
                                    inputRange != null -> "第 ${inputRange.first}–${inputRange.last} 题 · 共 $countValue 道"
                                    setting == PracticeSetupSetting.COUNT -> "按当前题型和范围编号（1–$max），如 50 或 51-100"
                                    else -> "请输入 1–$max"
                                })
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (setting == PracticeSetupSetting.COUNT) KeyboardType.Text else KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            singleLine = true,
                            isError = inputValue == null && inputRange == null
                        )
                    }
                }
            }
        )
    }
}

private val practiceQuestionRangePattern = Regex("""([0-9]+)\s*(?:[-–—－至]|[~～]{1,2})\s*([0-9]+)""")

internal fun parsePracticeQuestionRange(text: String, maximum: Int): IntRange? {
    val match = practiceQuestionRangePattern.matchEntire(text.trim()) ?: return null
    val start = match.groupValues[1].toIntOrNull() ?: return null
    val end = match.groupValues[2].toIntOrNull() ?: return null
    return if (start >= 1 && end >= start && end <= maximum) start..end else null
}

private enum class PracticeSetupSetting(val title: String) {
    TYPES("选择题型"), COUNT("选择题量"), START("顺序起点"),
    INSTANT_OPTIONS("刷题设置"), BATCH_OPTIONS("每组题数")
}

@Composable
private fun PracticeSetupGroups(
    modifier: Modifier,
    contentBudgetPx: Int?,
    canCollapseRules: Boolean,
    beforeRules: @Composable (compactSpacing: Boolean) -> Unit,
    inlineRules: @Composable () -> Unit,
    collapsedRules: @Composable () -> Unit
) {
    SubcomposeLayout(modifier.fillMaxWidth()) { constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val direct = subcompose("direct") { Column { inlineRules() } }.single().measure(childConstraints)
        val regular = subcompose("regular") { beforeRules(false) }.map { it.measure(childConstraints) }
        val prefix = if (contentBudgetPx != null && regular.sumOf { it.height } + direct.height > contentBudgetPx) {
            subcompose("compact") { beforeRules(true) }.map { it.measure(childConstraints) }
        } else regular
        val prefixHeight = prefix.sumOf { it.height }
        val rules = if (canCollapseRules && contentBudgetPx != null && prefixHeight + direct.height > contentBudgetPx) {
            subcompose("shortcut") { Box { collapsedRules() } }.single().measure(childConstraints)
        } else direct
        val contentHeight = prefixHeight + rules.height
        val height = constraints.constrainHeight(maxOf(contentHeight, contentBudgetPx ?: 0))
        val extra = (height - contentHeight).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            val gapCount = (prefix.size - 1).coerceAtLeast(1)
            prefix.forEachIndexed { index, group ->
                group.placeRelative(0, y)
                y += group.height
                if (index < prefix.lastIndex) y += extra * (index + 1) / gapCount - extra * index / gapCount
            }
            rules.placeRelative(0, y)
        }
    }
}

@Composable
private fun PracticeSectionDivider(title: String, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = if (compact) ShirohaSpacing.Xs else ShirohaSpacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f), color = ShirohaColors.LineSoft)
    }
}

@Composable
private fun PracticeParameterField(
    label: String,
    modifier: Modifier = Modifier,
    shortLabel: String = label,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(ShirohaRadius.Sm),
        color = ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ShirohaSpacing.Sm, vertical = ShirohaSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val style = MaterialTheme.typography.labelLarge
                val measurer = rememberTextMeasurer()
                val fits = measurer.measure(AnnotatedString(label), style, maxLines = 1).size.width <= constraints.maxWidth
                val display = if (fits) label else shortLabel
                Text(
                    display,
                    modifier = if (display == label) Modifier else Modifier.clearAndSetSemantics { contentDescription = label },
                    style = style,
                    maxLines = if (label != shortLabel) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun InstantPracticeSwitches() {
    val context = LocalContext.current
    Column {
        PracticeSetupSwitch("选后立即判题", QuizRepository.practiceAutoSubmitEnabled, "仅单选和判断") {
            QuizRepository.setPracticeAutoSubmitEnabled(context, it)
        }
        PracticeSetupSwitch("答对后自动下一题", QuizRepository.practiceAutoNextEnabled) {
            QuizRepository.setPracticeAutoNextEnabled(context, it)
        }
        PracticeSetupSwitch("提交后才能切到下一题", QuizRepository.practiceNextRequiresResult) {
            QuizRepository.setPracticeNextRequiresResult(context, it)
        }
    }
}

@Composable
internal fun PracticeSetupChoice(
    text: String,
    selected: Boolean?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(ShirohaRadius.Pill)
    val interaction = if (selected == null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    Surface(
        modifier = modifier.heightIn(min = 48.dp).clip(shape).then(interaction),
        shape = shape,
        color = if (selected == true) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected == true) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Box(modifier = Modifier.padding(ShirohaSpacing.Sm), contentAlignment = Alignment.Center) {
            Text(
                text = if (selected == true) "✓ $text" else text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun PracticeSetupSwitch(
    title: String,
    checked: Boolean,
    detail: String? = null,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(ShirohaRadius.Sm))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = ShirohaSpacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PracticeDialogOption(
    title: String,
    selected: Boolean,
    detail: String? = null,
    enabled: Boolean = true,
    checkbox: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(ShirohaRadius.Sm)
    val interaction = if (checkbox) {
        Modifier.toggleable(selected, enabled = enabled, role = Role.Checkbox) { onClick() }
    } else {
        Modifier.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    }
    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).then(interaction),
        shape = shape,
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Row(
            Modifier.padding(horizontal = ShirohaSpacing.Sm, vertical = ShirohaSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .45f))
                if (!checkbox && detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (checkbox && detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary)
        }
    }
}

private data class PracticePreset(val mode: String, val label: String, val value: Int, val detail: String? = null)

@Composable
private fun PracticePresetGrid(
    presets: List<PracticePreset>, selected: String, max: Int, onSelect: (String) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 212.dp && LocalDensity.current.fontScale <= 1.25f) 2 else 1
        val rows = if (columns == 2 && presets.size == 3) listOf(presets.take(1), presets.drop(1))
            else presets.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { preset ->
                        PracticeDialogOption(preset.label, preset.mode == selected, preset.detail,
                            enabled = preset.value <= max, modifier = Modifier.weight(1f)
                        ) { onSelect(preset.mode) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPracticeSetupHero() {
    val density = LocalDensity.current
    val floatDistancePx = with(density) { ShirohaMotion.HeroFloatDistance.toPx() }
    val heroFloat = rememberInfiniteTransition(label = "practice_illustration_float")
    val imageOffsetY by heroFloat.animateFloat(
        initialValue = -floatDistancePx,
        targetValue = floatDistancePx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShirohaMotion.HeroFloatMillis),
            repeatMode = RepeatMode.Reverse
        ),
        label = "practice_illustration_float_y"
    )

    GlassCard(
        modifier = Modifier.heightIn(min = ShirohaDimens.HeroCardHeight),
        contentPadding = ShirohaSpacing.Xl
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PracticeSetupStepCard(index = "1", text = "选好参数", selected = true)
                PracticeSetupStepCard(index = "2", text = "开始练习", selected = false)
                PracticeSetupStepCard(index = "3", text = "记录结果", selected = false)
            }
            if (QuizRepository.shirohaModeEnabled) {
                Box(
                    modifier = Modifier.size(ShirohaDimens.HeroImageFrameSize),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.illus_practice_hint_webp),
                        contentDescription = "练习提示",
                        modifier = Modifier
                            .size(ShirohaDimens.HeroImageFrameSize)
                            .graphicsLayer { translationY = imageOffsetY }
                            .alpha(ShirohaDimens.HeroImageAlpha),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeSetupStepCard(
    index: String,
    text: String,
    selected: Boolean
) {
    Surface(
        modifier = Modifier
            .width(ShirohaDimens.StepPillWidth)
            .defaultMinSize(minHeight = ShirohaDimens.StepPillMinHeight),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShirohaDimens.StepPillHorizontalPadding, vertical = ShirohaDimens.StepPillVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$index  $text",
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}




@Composable
private fun FavoriteQuestionIconButton(
    favorited: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (favorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = if (favorited) "取消收藏当前题目" else "收藏当前题目",
            tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun QuickEditQuestionIconButton(
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.EditNote,
            contentDescription = "快速编辑当前题目",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SlashQuestionRoundButton(
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = ShirohaColors.BrandPrimarySoft,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSelected)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "斩",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactPracticeChip(
    text: String,
    selected: Boolean = false
) {
    Surface(
        modifier = Modifier.defaultMinSize(minHeight = 32.dp),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Modifier.practiceNoRipplePillClick(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val shape = RoundedCornerShape(ShirohaRadius.Pill)
    return this
        .clip(shape)
        .clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
}

@Composable
private fun CompactPracticeActionChip(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .practiceNoRipplePillClick(onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = ShirohaColors.CardWhite86,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineStrong)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun PracticeCompletionCard(
    total: Int,
    answered: Int,
    scoredAnswered: Int,
    correct: Int,
    pendingCount: Int,
    onRestart: () -> Unit,
    onOpenRecords: () -> Unit,
    onExit: () -> Unit
) {
    val accuracy = if (scoredAnswered == 0) 0 else correct * 100 / scoredAnswered
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pendingCount > 0) "已提交 · $pendingCount 道简答题待评分" else "本轮练习完成",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (scoredAnswered == answered) {
                        "共 $total 题 · 已提交 $answered 题 · 正确 $correct 题 · 正确率 $accuracy%"
                    } else {
                        "共 $total 题 · 已提交 $answered 题 · 已评分 $scoredAnswered 题" +
                            if (scoredAnswered == 0) "" else " · 正确率 $accuracy%"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (pendingCount > 0) {
                    Text("请在本轮结束前评分，结束后仅能回看作答。", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPillButton(
                icon = Icons.Rounded.PlayArrow,
                text = "再练一组",
                primary = true,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onRestart
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.TextSnippet,
                text = "查看记录",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onOpenRecords
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                text = "返回设置",
                primary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                fillWidthContent = true,
                onClick = onExit
            )
        }
    }
}


private fun practiceOptionResultStyle(
    optionKey: String,
    correctAnswers: List<String>,
    result: QuestionCheckResult?,
    revealAnswer: Boolean = false
): QuizOptionResultStyle {
    if (result == null && !revealAnswer) return QuizOptionResultStyle.Neutral
    val normalizedKey = optionKey.trim().uppercase()
    val isCorrectAnswer = correctAnswers.any { it.trim().uppercase() == normalizedKey }
    val isUserSelected = result?.userAnswer.orEmpty().any { it.trim().uppercase() == normalizedKey }
    return when {
        isCorrectAnswer -> QuizOptionResultStyle.Correct
        isUserSelected -> QuizOptionResultStyle.Wrong
        else -> QuizOptionResultStyle.Neutral
    }
}

@Composable
private fun SubjectiveAnswerEditor(
    type: QuestionType,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    val isShortAnswer = type == QuestionType.SHORT
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (isShortAnswer) 132.dp else 58.dp),
            label = { Text(if (isShortAnswer) "你的作答" else "你的答案") },
            placeholder = { Text(if (isShortAnswer) "写下你的作答，提交后对照参考答案。" else "请输入填空内容") },
            singleLine = !isShortAnswer,
            minLines = if (isShortAnswer) 4 else 1,
            maxLines = if (isShortAnswer) 8 else 1,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = if (isShortAnswer) ImeAction.Default else ImeAction.Done
            )
        )
        Text(
            text = if (isShortAnswer) "简答题提交后只展示参考答案和解析，不自动判分。" else "填空题提交后会与参考答案自动比对。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubjectiveSubmittedCapsule(label: String = "已提交作答") {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = label
            if (QuizRepository.screenReaderAssistEnabled) liveRegion = LiveRegionMode.Polite
        },
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = ShirohaColors.BrandPrimarySoft.copy(alpha = if (ShirohaColors.isDarkMode) 0.82f else 0.72f),
        border = BorderStroke(ShirohaDimens.Hairline, accent.copy(alpha = 0.34f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = accent
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
private fun AnswerResultCapsule(correct: Boolean) {
    val accent = if (correct) ShirohaColors.StateSuccess else ShirohaColors.StateDanger
    val background = if (correct) ShirohaColors.StateSuccessSoft else ShirohaColors.StateDangerSoft
    val text = if (correct) "回答正确" else "回答错误"
    Surface(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = text
            if (QuizRepository.screenReaderAssistEnabled) liveRegion = LiveRegionMode.Polite
        },
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background.copy(alpha = if (ShirohaColors.isDarkMode) 0.9f else 0.76f),
        border = BorderStroke(ShirohaDimens.Hairline, accent.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (correct) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = text,
                    modifier = Modifier.size(15.dp),
                    tint = accent
                )
            } else {
                Text(
                    text = "×",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
private fun PracticeProgressCard(
    total: Int,
    answered: Int,
    scoredAnswered: Int,
    correct: Int,
    batchBeforeSubmit: Boolean,
    batchSubmitted: Boolean,
    batchGroupNumber: Int,
    batchGroupCount: Int,
    wrongCount: Int,
    wrongOnly: Boolean,
    expanded: Boolean,
    reciteMode: Boolean = false,
    reciteIndex: Int = 0,
    onToggleWrongOnly: (() -> Unit)?,
    onToggle: () -> Unit
) {
    val accuracy = if (scoredAnswered == 0) 0 else correct * 100 / scoredAnswered
    if (!expanded) return

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (reciteMode) {
                    Text(
                        text = "背题模式",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "本轮第 ${reciteIndex.coerceIn(1, total.coerceAtLeast(1))} / $total 题 · 不计入正确率",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (batchSubmitted) {
                    Text(
                        text = "批量复盘",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "第 $batchGroupNumber / $batchGroupCount 组",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = if (batchBeforeSubmit) "批量做题 · 第 $batchGroupNumber / $batchGroupCount 组" else "正确率",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!batchBeforeSubmit) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (scoredAnswered == answered) {
                                "已提交 $answered / $total 题 · 正确率 $accuracy%"
                            } else {
                                "已提交 $answered / $total 题 · 自动判分 $scoredAnswered 题 · 正确率 $accuracy%"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleWrongOnly != null) {
                    PracticePanelCapsule(
                        text = if (wrongOnly) "看全部" else "只看错题",
                        enabled = wrongCount > 0,
                        onClick = onToggleWrongOnly
                    )
                }
                PracticePanelCapsule(
                    text = "收起",
                    onClick = onToggle
                )
            }
        }
    }
}

@Composable
private fun PracticePanelCapsule(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .practiceNoRipplePillClick(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (enabled) ShirohaColors.CardWhite86 else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (enabled) ShirohaColors.LineStrong else ShirohaColors.LineSoft)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else ShirohaColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun PracticeProgressCapsule(
    text: String,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .semantics { contentDescription = accessibilityLabel }
            .practiceNoRipplePillClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.defaultMinSize(minWidth = 46.dp, minHeight = 32.dp),
            shape = RoundedCornerShape(ShirohaRadius.Pill),
            color = ShirohaColors.BrandPrimarySoft,
            border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSelected)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PracticeShortcut(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(46.dp)
            .semantics { contentDescription = description }
            .practiceNoRipplePillClick(onClick = onClick),
        shape = CircleShape,
        color = ShirohaColors.CardWhite86,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineStrong)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Modifier.questionSwipeNavigation(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier {
    val thresholdPx = with(LocalDensity.current) { 62.dp.toPx() }
    val maxOffsetPx = with(LocalDensity.current) { 34.dp.toPx() }
    val swipeScope = rememberCoroutineScope()
    var swipeOffsetPx by remember { mutableFloatStateOf(0f) }
    var bounceJob by remember { mutableStateOf<Job?>(null) }
    var dragAmount by remember { mutableStateOf(0f) }

    fun bounceBackToRest() {
        bounceJob?.cancel()
        val startOffset = swipeOffsetPx
        if (startOffset == 0f) return
        bounceJob = swipeScope.launch {
            animate(initialValue = startOffset, targetValue = 0f, animationSpec = tween(durationMillis = 140)) { value, _ ->
                swipeOffsetPx = value
            }
        }
    }

    val dragState = rememberDraggableState { dragDelta ->
        bounceJob?.cancel()
        dragAmount += dragDelta
        swipeOffsetPx = (dragAmount * 0.42f).coerceIn(-maxOffsetPx, maxOffsetPx)
    }

    val offsetFraction = if (maxOffsetPx > 0f) {
        (abs(swipeOffsetPx) / maxOffsetPx).coerceIn(0f, 1f)
    } else {
        0f
    }

    return this
        .graphicsLayer {
            translationX = swipeOffsetPx
            alpha = 1f - offsetFraction * 0.05f
        }
        .draggable(
            state = dragState,
            orientation = Orientation.Horizontal,
            onDragStarted = {
                dragAmount = 0f
                bounceJob?.cancel()
            },
            onDragStopped = {
                val action = when {
                    dragAmount <= -thresholdPx -> onSwipeLeft
                    dragAmount >= thresholdPx -> onSwipeRight
                    else -> null
                }
                dragAmount = 0f
                bounceJob?.cancel()
                if (action != null) {
                    // Reset offset synchronously before switching question so the new
                    // question's first frame is rendered at rest position without rebound.
                    swipeOffsetPx = 0f
                    action()
                } else {
                    bounceBackToRest()
                }
            }
        )
}


private enum class PracticeAnswerSheetStatus {
    UNANSWERED,
    ANSWERED,
    CORRECT,
    INCORRECT,
    PENDING_REVIEW,
    LOCKED
}

private data class PracticeAnswerSheetEntry(
    val index: Int,
    val number: Int,
    val current: Boolean,
    val status: PracticeAnswerSheetStatus,
    val recite: Boolean,
    val enabled: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeAnswerSheetDialog(
    entries: List<PracticeAnswerSheetEntry>,
    batchBeforeSubmit: Boolean,
    batchSubmitted: Boolean,
    batchGroupNumber: Int,
    batchGroupCount: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val answeredCount = entries.count {
        it.status == PracticeAnswerSheetStatus.ANSWERED ||
            it.status == PracticeAnswerSheetStatus.CORRECT ||
            it.status == PracticeAnswerSheetStatus.INCORRECT ||
            it.status == PracticeAnswerSheetStatus.PENDING_REVIEW
    }
    val correctCount = entries.count { it.status == PracticeAnswerSheetStatus.CORRECT }
    val incorrectCount = entries.count { it.status == PracticeAnswerSheetStatus.INCORRECT }
    val pendingCount = entries.count { it.status == PracticeAnswerSheetStatus.PENDING_REVIEW }
    val lockedCount = entries.count { it.status == PracticeAnswerSheetStatus.LOCKED }
    val recite = entries.firstOrNull()?.recite == true
    val title = when {
        recite -> "背题导航"
        batchBeforeSubmit -> "第 $batchGroupNumber / $batchGroupCount 组答题卡"
        batchSubmitted -> "第 $batchGroupNumber / $batchGroupCount 组复盘答题卡"
        else -> "练习答题卡"
    }
    val summary = if (recite) {
        "本轮已浏览 $answeredCount / ${entries.size} 题"
    } else if (batchBeforeSubmit) {
        "已答 $answeredCount / ${entries.size}"
    } else {
        buildString {
            append("已提交 $answeredCount / ${entries.size} · 正确 $correctCount · 错误 $incorrectCount")
            if (pendingCount > 0) append(" · 待自评 $pendingCount")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    PracticeAnswerSheetLegendChip(text = "当前", current = true)
                    if (recite || batchBeforeSubmit) {
                        PracticeAnswerSheetLegendChip(text = if (recite) "已浏览" else "已答", status = PracticeAnswerSheetStatus.ANSWERED)
                        PracticeAnswerSheetLegendChip(text = if (recite) "未浏览" else "未答", status = PracticeAnswerSheetStatus.UNANSWERED)
                    } else {
                        PracticeAnswerSheetLegendChip(text = "正确", status = PracticeAnswerSheetStatus.CORRECT)
                        PracticeAnswerSheetLegendChip(text = "错误", status = PracticeAnswerSheetStatus.INCORRECT)
                        if (pendingCount > 0) {
                            PracticeAnswerSheetLegendChip(text = "待自评", status = PracticeAnswerSheetStatus.PENDING_REVIEW)
                        }
                        PracticeAnswerSheetLegendChip(text = if (recite) "未浏览" else "未答", status = PracticeAnswerSheetStatus.UNANSWERED)
                    }
                    if (lockedCount > 0) {
                        PracticeAnswerSheetLegendChip(text = "锁定", status = PracticeAnswerSheetStatus.LOCKED)
                    }
                }
                val columns = if ((entries.lastOrNull()?.number ?: 0) >= 1000 || LocalDensity.current.fontScale > 1.2f) 4 else 5
                val rows = entries.chunked(columns)
                val currentRow = entries.indexOfFirst { it.current }.coerceAtLeast(0) / columns
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    state = androidx.compose.foundation.lazy.rememberLazyListState((currentRow - 2).coerceAtLeast(0)),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows.size) { rowIndex ->
                        val rowEntries = rows[rowIndex]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            rowEntries.forEach { entry ->
                                PracticeAnswerSheetNumberChip(
                                    entry = entry,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onJump(entry.index) }
                                )
                            }
                            repeat(columns - rowEntries.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (lockedCount > 0) {
                    Text(
                        text = "已开启顺序练习限制，灰色题号暂不可跳转。",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShirohaColors.TextSecondary
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun PracticeAnswerSheetLegendChip(
    text: String,
    current: Boolean = false,
    status: PracticeAnswerSheetStatus = PracticeAnswerSheetStatus.UNANSWERED
) {
    val background = when {
        current -> ShirohaColors.BrandPrimarySoft
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccessSoft
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDangerSoft
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarningSoft
        status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.CardWhite86
        else -> ShirohaColors.CardMuted
    }
    val borderColor = when {
        current -> ShirohaColors.LineSelected
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarning
        status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.LineStrong
        else -> ShirohaColors.LineSoft
    }
    val textColor = when {
        current -> MaterialTheme.colorScheme.primary
        status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.TextWarning
        status == PracticeAnswerSheetStatus.LOCKED -> ShirohaColors.TextTertiary
        else -> ShirohaColors.TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background,
        border = BorderStroke(ShirohaDimens.Hairline, borderColor)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun PracticeAnswerSheetNumberChip(
    entry: PracticeAnswerSheetEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background = when {
        entry.current -> ShirohaColors.BrandPrimarySoft
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccessSoft
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDangerSoft
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarningSoft
        entry.status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.CardWhite86
        else -> ShirohaColors.CardMuted
    }
    val borderColor = when {
        entry.current -> ShirohaColors.LineSelected
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.StateWarning
        entry.status == PracticeAnswerSheetStatus.ANSWERED -> ShirohaColors.LineStrong
        else -> ShirohaColors.LineSoft
    }
    val textColor = when {
        entry.current -> MaterialTheme.colorScheme.primary
        entry.status == PracticeAnswerSheetStatus.CORRECT -> ShirohaColors.StateSuccess
        entry.status == PracticeAnswerSheetStatus.INCORRECT -> ShirohaColors.StateDanger
        entry.status == PracticeAnswerSheetStatus.PENDING_REVIEW -> ShirohaColors.TextWarning
        entry.status == PracticeAnswerSheetStatus.LOCKED -> ShirohaColors.TextTertiary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val stateLabel = when (entry.status) {
        PracticeAnswerSheetStatus.UNANSWERED -> if (entry.recite) "未浏览" else "未答"
        PracticeAnswerSheetStatus.ANSWERED -> if (entry.recite) "已浏览" else "已答"
        PracticeAnswerSheetStatus.CORRECT -> "正确"
        PracticeAnswerSheetStatus.INCORRECT -> "错误"
        PracticeAnswerSheetStatus.PENDING_REVIEW -> "待自评"
        PracticeAnswerSheetStatus.LOCKED -> "暂不可跳转"
    }
    val description = buildString {
        append("第 ${entry.number} 题，")
        if (entry.current) append("当前题，")
        append(stateLabel)
    }
    Surface(
        modifier = modifier
            .height(38.dp)
            .alpha(if (entry.enabled) 1f else 0.56f)
            .semantics { contentDescription = description }
            .practiceNoRipplePillClick(enabled = entry.enabled, onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = background,
        border = BorderStroke(ShirohaDimens.Hairline, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = entry.number.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UnsubmittedPracticeConfirmDialog(
    unansweredCount: Int,
    onDismiss: () -> Unit,
    onReturnToAnswer: () -> Unit,
    onComplete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("还有 $unansweredCount 题未提交") },
        text = { Text("可以返回补答，或将未提交题按未作答处理后完成练习。") },
        confirmButton = {
            TextButton(onClick = onComplete) {
                Text("按未作答处理并完成")
            }
        },
        dismissButton = {
            TextButton(onClick = onReturnToAnswer) {
                Text("返回补答")
            }
        }
    )
}

@Composable
private fun PracticeExitConfirmDialog(
    canSaveProgress: Boolean,
    reciteMode: Boolean,
    onDismiss: () -> Unit,
    onDirectExit: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("退出练习？") },
        text = {
            Text(
                text = if (canSaveProgress) {
                    if (QuizRepository.isWholeSequence) {
                        "本范围的已提交答案会保留在答题卡中。保存退出还会保留当前题的草稿。下次选择顺序、全部题量即可继续。"
                    } else if (reciteMode) {
                        "选择「保存退出」可保留本轮题序和浏览位置。下次点「继续本轮」即可恢复。"
                    } else {
                        "选择「保存退出」可保留作答和题序。下次点「继续本轮」即可恢复。直接退出仅保留已提交的记录。"
                    }
                } else {
                    "退出后将结束当前练习。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            if (canSaveProgress) {
                TextButton(onClick = onSaveAndExit) { Text("保存退出") }
            } else {
                TextButton(onClick = onDirectExit) { Text("退出") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("取消") }
                if (canSaveProgress) {
                    TextButton(onClick = onDirectExit) { Text("直接退出") }
                }
            }
        }
    )
}

@Composable
private fun BatchSubmitConfirmDialog(
    unansweredCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("提交本组？") },
        text = {
            Text(
                text = if (unansweredCount > 0) {
                    "还有 $unansweredCount 题未作答，提交后会按错误处理。确定仍然提交吗？"
                } else {
                    "提交后将统一判分，并进入解析复盘。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("提交") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}


@Composable
private fun CustomQuestionCountDialog(
    title: String,
    fieldLabel: String = "题数",
    value: String,
    maxCount: Int,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val count = value.toIntOrNull()?.takeIf { it in 1..maxCount }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "可输入 1–$maxCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { onValueChange(it.filter { ch -> ch in '0'..'9' }.take(maxCount.toString().length)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(fieldLabel) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = count != null,
                onClick = { count?.let(onConfirm) }
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun resolvePracticeQuestionCount(
    mode: String,
    customCount: Int,
    availableCount: Int
): Int {
    val safeAvailable = availableCount.coerceAtLeast(1)
    return when (mode) {
        "50" -> 50.coerceAtMost(safeAvailable)
        "100" -> 100.coerceAtMost(safeAvailable)
        "half" -> (safeAvailable / 2).coerceAtLeast(1)
        "all" -> safeAvailable
        else -> customCount.coerceIn(1, safeAvailable)
    }
}

private fun practiceQuestionHasUsableReferenceAnswer(question: Question): Boolean {
    return if (question.type == QuestionType.CLOZE) {
        ClozeSupport.hasCompleteReference(question)
    } else if (question.type == QuestionType.BLANK && MultiBlankSupport.hasStructuredAnswers(question)) {
        question.blankAnswers.any { group -> group.any { it.isNotBlank() } }
    } else {
        question.answer.any { it.isNotBlank() }
    }
}

private fun practiceTemporaryAiReferenceAnswer(
    question: Question,
    analysis: AiSingleQuestionAnalysis
): List<String> {
    if (analysis.needsReview || analysis.confidence.trim().equals("LOW", ignoreCase = true)) return emptyList()
    val raw = analysis.suggestedAnswer.trim()
    if (raw.isBlank() || raw.equals("无法判断", ignoreCase = true)) return emptyList()
    return when (question.type) {
        QuestionType.SINGLE -> {
            val parsed = AnswerTokenParser.parseObjectiveAnswers(raw, question.options.map { it.key })
            parsed.takeIf { it.size == 1 } ?: emptyList()
        }
        QuestionType.MULTIPLE -> AnswerTokenParser.parseObjectiveAnswers(raw, question.options.map { it.key })
        QuestionType.JUDGE -> {
            AnswerTokenParser.parseJudgeAnswer(raw).takeIf { it.size == 1 }
                ?: AnswerTokenParser.parseObjectiveAnswers(raw, listOf("A", "B")).takeIf { it.size == 1 }
                ?: emptyList()
        }
        QuestionType.CLOZE -> emptyList()
        QuestionType.BLANK -> {
            if (MultiBlankSupport.hasStructuredAnswers(question)) emptyList() else listOf(raw)
        }
        QuestionType.SHORT -> listOf(raw)
    }
}

private fun practiceTemporaryAiReferenceDisplayAnswer(
    question: Question,
    analysis: AiSingleQuestionAnalysis,
    parsedReference: List<String>
): String {
    val raw = analysis.suggestedAnswer.trim()
    return when (question.type) {
        QuestionType.SINGLE, QuestionType.MULTIPLE -> parsedReference.joinToString(" / ")
        QuestionType.JUDGE -> parsedReference.joinToString(" / ") { value ->
            when (value.trim().uppercase()) {
                "A", "正确", "对", "是", "TRUE", "T", "√" -> "正确"
                "B", "错误", "错", "否", "FALSE", "F", "×", "X" -> "错误"
                else -> value
            }
        }
        else -> raw.ifBlank { parsedReference.joinToString(" / ") }
    }
}

@Composable
private fun MissingAnswerAiReferenceCard(state: MissingAnswerAiReferenceState) {
    val isWarning = state.status == MissingAnswerAiReferenceStatus.REVIEW || state.status == MissingAnswerAiReferenceStatus.ERROR
    val title = when (state.status) {
        MissingAnswerAiReferenceStatus.IDLE -> "AI 临时参考答案"
        MissingAnswerAiReferenceStatus.LOADING -> "正在获取 AI 临时参考答案"
        MissingAnswerAiReferenceStatus.READY -> "已采用 AI 临时参考答案"
        MissingAnswerAiReferenceStatus.REVIEW -> "AI 结果需要人工确认"
        MissingAnswerAiReferenceStatus.ERROR -> "AI 临时参考不可用"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = listOf(title, state.displayAnswer, state.message).filter { it.isNotBlank() }.joinToString("。")
                if (QuizRepository.screenReaderAssistEnabled) liveRegion = LiveRegionMode.Polite
            },
        shape = RoundedCornerShape(16.dp),
        color = if (isWarning) ShirohaColors.StateDangerSoft.copy(alpha = 0.45f) else ShirohaColors.BrandPrimarySoft.copy(alpha = 0.5f),
        border = BorderStroke(
            ShirohaDimens.Hairline,
            if (isWarning) ShirohaColors.StateDanger.copy(alpha = 0.28f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            state.displayAnswer.takeIf { it.isNotBlank() }?.let { answer ->
                MathText(
                    text = "参考：$answer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = state.message.ifBlank {
                    if (state.status == MissingAnswerAiReferenceStatus.IDLE) {
                        "题库未提供答案。提交后可临时调用 AI；结果只用于本次练习，不会写回题库。"
                    } else {
                        "AI 结果仅供参考。"
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal enum class MissingAnswerAiReferenceStatus {
    IDLE,
    LOADING,
    READY,
    REVIEW,
    ERROR
}

internal data class MissingAnswerAiReferenceState(
    val status: MissingAnswerAiReferenceStatus = MissingAnswerAiReferenceStatus.IDLE,
    val referenceAnswer: List<String> = emptyList(),
    val displayAnswer: String = "",
    val analysis: AiSingleQuestionAnalysis? = null,
    val message: String = ""
)

internal enum class SingleQuestionAiLoadingAction {
    ANALYZE,
    FOLLOW_UP
}

internal data class SingleQuestionAiChatMessage(
    val isUser: Boolean,
    val content: String
)

internal data class SingleQuestionAiSessionState(
    val sessionId: String = java.util.UUID.randomUUID().toString(),
    val initialAnalysis: AiSingleQuestionAnalysis? = null,
    val analysis: AiSingleQuestionAnalysis? = null,
    val messages: List<SingleQuestionAiChatMessage> = emptyList(),
    val followUpExpanded: Boolean = false,
    val followUpText: String = "",
    val loadingAction: SingleQuestionAiLoadingAction? = null,
    val error: String? = null,
    val saveNotice: String? = null
)

@Composable
private fun SingleQuestionAiAnalysisPanel(
    session: SingleQuestionAiSessionState,
    currentBankAnalysis: String,
    onAnalyze: () -> Unit,
    onToggleFollowUp: () -> Unit,
    onFollowUpTextChange: (String) -> Unit,
    onSendFollowUp: () -> Unit,
    onSave: () -> Unit
) {
    val analysis = session.analysis
    val isLoading = session.loadingAction != null
    val isSaved = analysis?.analysis
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { it == currentBankAnalysis.trim() }
        ?: false

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPillButton(
                icon = Icons.Rounded.AutoAwesome,
                text = if (session.loadingAction == SingleQuestionAiLoadingAction.ANALYZE) "生成中" else "AI补解析",
                primary = analysis == null,
                enabled = !isLoading,
                modifier = Modifier
                    .weight(1.05f)
                    .height(46.dp),
                fillWidthContent = true,
                onClick = onAnalyze
            )
            ActionPillButton(
                icon = Icons.Rounded.EditNote,
                text = if (session.loadingAction == SingleQuestionAiLoadingAction.FOLLOW_UP) "追问中" else "追问",
                primary = false,
                enabled = analysis != null && !isLoading,
                modifier = Modifier
                    .weight(0.85f)
                    .height(46.dp),
                fillWidthContent = true,
                onClick = onToggleFollowUp
            )
            ActionPillButton(
                icon = Icons.Rounded.CheckCircle,
                text = if (isSaved) "已保存" else "保存到题库",
                primary = analysis != null && !isSaved,
                enabled = analysis?.analysis?.isNotBlank() == true && !isLoading && !isSaved,
                modifier = Modifier
                    .weight(1.3f)
                    .height(46.dp),
                fillWidthContent = true,
                onClick = onSave
            )
        }

        when (session.loadingAction) {
            SingleQuestionAiLoadingAction.ANALYZE -> NoticeCard("AI 正在生成本题解析，请稍候。", warning = false)
            SingleQuestionAiLoadingAction.FOLLOW_UP -> NoticeCard("AI 正在结合原题和对话继续回答，请稍候。", warning = false)
            null -> Unit
        }
        session.error?.takeIf { it.isNotBlank() }?.let { message ->
            NoticeCard(message, warning = true)
        }
        session.saveNotice?.takeIf { it.isNotBlank() }?.let { message ->
            NoticeCard(message, warning = false)
        }
        analysis?.let { result ->
            SingleQuestionAiResultCard(result)
        }
        if (session.messages.isNotEmpty()) {
            SingleQuestionAiConversationCard(session.messages)
        }
        if (session.followUpExpanded && analysis != null) {
            OutlinedTextField(
                value = session.followUpText,
                onValueChange = onFollowUpTextChange,
                label = { Text("继续追问这道题") },
                placeholder = { Text("例如：为什么C选项不对？") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 5,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
            )
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                text = "发送追问",
                primary = session.followUpText.isNotBlank(),
                enabled = session.followUpText.isNotBlank() && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                fillWidthContent = true,
                onClick = onSendFollowUp
            )
        }
    }
}

@Composable
private fun SingleQuestionAiConversationCard(messages: List<SingleQuestionAiChatMessage>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShirohaColors.CardWhite68,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "追问记录",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            messages.forEach { message ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (message.isUser) "你" else "AI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (message.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (message.isUser) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardWhite78
                    ) {
                        if (message.isUser) {
                            MathText(
                                text = formatAnalysisForDisplay(message.content),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            com.yiqiu.shirohaquiz.ui.components.AnalysisCodeText(
                                text = formatAnalysisForDisplay(message.content),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleQuestionAiResultCard(result: AiSingleQuestionAnalysis) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShirohaColors.CardWhite68,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI解析草稿",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusChip(text = aiConfidenceLabel(result.confidence))
            }
            Text(
                text = "参考答案：${result.suggestedAnswer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            result.matchesLocalAnswer?.let { matched ->
                Text(
                    text = if (matched) "与题库答案：一致" else "与题库答案：可能不一致，建议人工确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            if (result.needsReview) {
                Text(
                    text = "需要人工确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
            com.yiqiu.shirohaquiz.ui.components.AnalysisCodeText(
                text = formatAnalysisForDisplay(result.analysis),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            result.warning.takeIf { it.isNotBlank() }?.let { warning ->
                Text(
                    text = "提示：$warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "保存时只更新本题解析，不会修改题库答案。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun mergeAiWarnings(existing: String, incoming: String): String {
    return listOf(existing.trim(), incoming.trim())
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("；")
}

private fun aiConfidenceLabel(confidence: String): String {
    return when (confidence.trim().uppercase()) {
        "HIGH" -> "可信度 高"
        "LOW" -> "可信度 低"
        else -> "可信度 中"
    }
}

private fun formatAnalysisForDisplay(analysis: String): String {
    if (QuizRepository.codeHighlightEnabled && ("```" in analysis || "~~~" in analysis)) return analysis
    return analysis.trim()
        .replace(Regex("\\s*(?=([A-HＡ-Ｈ])项[，,：:])"), "\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

internal data class PracticeDisplayOption(
    val displayKey: String,
    val originalKey: String,
    val text: String
)

internal fun practiceDisplayOptions(
    question: Question,
    shuffleEnabled: Boolean,
    sessionSeed: Long,
    sessionKey: String
): List<PracticeDisplayOption> {
    val canShuffle = shuffleEnabled &&
        (question.type == QuestionType.SINGLE || question.type == QuestionType.MULTIPLE) &&
        question.options.size > 1
    val orderedOptions = if (canShuffle) {
        val seedSource = question.matchingGroupId.ifBlank { "$sessionKey|${question.number}|${question.question}" }
        val seed = sessionSeed xor seedSource.hashCode().toLong()
        question.options.toMutableList().also { options ->
            java.util.Collections.shuffle(options, java.util.Random(seed))
        }
    } else {
        question.options
    }
    return orderedOptions.mapIndexed { index, option ->
        PracticeDisplayOption(
            displayKey = if (canShuffle) practiceDisplayKey(index) else option.key,
            originalKey = option.key,
            text = option.text
        )
    }
}

private fun practiceDisplayKey(index: Int): String {
    return if (index in 0..25) ('A'.code + index).toChar().toString() else (index + 1).toString()
}

private fun practiceAnswersForDisplay(
    answers: List<String>,
    originalToDisplay: Map<String, String>
): List<String> {
    return answers.map { answer ->
        val normalized = answer.trim().uppercase()
        originalToDisplay[normalized] ?: answer
    }
}

private fun optionCorrectAnswersForDisplay(question: Question): List<String> {
    if (question.type != QuestionType.JUDGE) return question.answer
    return question.answer.mapNotNull { answer ->
        when (answer.trim().uppercase()) {
            "正确", "对", "是", "TRUE", "T", "√", "A" -> "A"
            "错误", "错", "否", "FALSE", "F", "×", "X", "B" -> "B"
            else -> null
        }
    }.distinct()
}

private fun practiceQuestionForDisplay(
    question: Question,
    displayOptions: List<PracticeDisplayOption>
): Question {
    if (question.type != QuestionType.SINGLE && question.type != QuestionType.MULTIPLE) return question
    val originalToDisplay = displayOptions.associate { it.originalKey.trim().uppercase() to it.displayKey }
    return question.copy(
        options = displayOptions.map { Option(key = it.displayKey, text = it.text) },
        answer = practiceAnswersForDisplay(question.answer, originalToDisplay),
        analysis = practiceAnalysisForDisplay(question.analysis, displayOptions)
    )
}

private fun practiceAnalysisForDisplay(
    analysis: String,
    displayOptions: List<PracticeDisplayOption>
): String {
    val originalToDisplay = displayOptions.associate { option ->
        normalizeAnalysisOptionKey(option.originalKey) to option.displayKey
    }
    return remapAnalysisOptionReferences(analysis, originalToDisplay)
}

private fun practiceAnalysisForStorage(
    analysis: String,
    displayOptions: List<PracticeDisplayOption>
): String {
    val displayToOriginal = displayOptions.associate { option ->
        normalizeAnalysisOptionKey(option.displayKey) to option.originalKey
    }
    return remapAnalysisOptionReferences(analysis, displayToOriginal)
}

private fun remapAnalysisOptionReferences(
    analysis: String,
    keyMap: Map<String, String>
): String {
    if (analysis.isBlank() || keyMap.isEmpty() || keyMap.all { (source, target) -> source == normalizeAnalysisOptionKey(target) }) {
        return analysis
    }

    val placeholders = linkedMapOf<String, String>()
    var placeholderIndex = 0
    fun mapped(rawKey: String): String {
        val target = keyMap[normalizeAnalysisOptionKey(rawKey)] ?: return rawKey
        val token = "\uE000${placeholderIndex++}\uE001"
        placeholders[token] = target
        return token
    }

    var text = analysis
    text = Regex("(?<![A-Za-z0-9_])([A-HＡ-Ｈ])(\\s*(?:项|选项))").replace(text) { match ->
        mapped(match.groupValues[1]) + match.groupValues[2]
    }
    text = Regex("(选项\\s*)([A-HＡ-Ｈ])(?![A-Za-z0-9_])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2])
    }
    text = Regex("([（(]\\s*)([A-HＡ-Ｈ])(\\s*[）)])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2]) + match.groupValues[3]
    }
    text = Regex("((?:正确答案|答案|应选|选择|选)\\s*(?:为|是|：|:)?\\s*)([A-HＡ-Ｈ])(?![A-Za-z0-9_])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2])
    }
    text = Regex("(?<![A-Za-z0-9_])([A-HＡ-Ｈ])(\\s*(?:项)?\\s*(?:不正确|不符合|正确|错误|符合))").replace(text) { match ->
        mapped(match.groupValues[1]) + match.groupValues[2]
    }
    text = Regex("(?m)(^\\s*)([A-HＡ-Ｈ])(\\s*[.．、:：])").replace(text) { match ->
        match.groupValues[1] + mapped(match.groupValues[2]) + match.groupValues[3]
    }
    placeholders.forEach { (token, target) -> text = text.replace(token, target) }
    return text
}

private fun normalizeAnalysisOptionKey(rawKey: String): String {
    val key = rawKey.trim()
    if (key.length != 1) return key.uppercase()
    val char = key[0]
    return when (char) {
        in 'Ａ'..'Ｈ' -> ('A'.code + (char.code - 'Ａ'.code)).toChar().toString()
        else -> char.uppercaseChar().toString()
    }
}

private val practiceTypeOrder = listOf(
    QuestionType.SINGLE,
    QuestionType.MULTIPLE,
    QuestionType.JUDGE,
    QuestionType.CLOZE,
    QuestionType.BLANK,
    QuestionType.SHORT
)


internal fun initialQuickEditOptions(question: Question): List<Option> {
    if (question.options.isNotEmpty()) return question.options
    return when (question.type) {
        QuestionType.JUDGE -> listOf(
            Option("A", "正确"),
            Option("B", "错误")
        )
        QuestionType.SINGLE,
        QuestionType.MULTIPLE -> listOf("A", "B", "C", "D").map { key -> Option(key, "") }
        else -> emptyList()
    }
}

private fun minimumOptionCount(type: QuestionType): Int = when (type) {
    QuestionType.JUDGE -> 2
    QuestionType.SINGLE,
    QuestionType.MULTIPLE -> 2
    else -> 0
}

private fun nextQuickEditOptionKey(options: List<Option>): String? {
    val used = options.map { it.key.uppercase() }.toSet()
    return ('A'..'Z').firstOrNull { it.toString() !in used }?.toString()
}

private fun parseQuickEditAnswer(raw: String, type: QuestionType, options: List<Option>): List<String> {
    val trimmed = if (type == QuestionType.SHORT) normalizeQuickEditMultilineText(raw) else raw.trim()
    if (trimmed.isBlank()) return emptyList()
    return when (type) {
        QuestionType.SINGLE,
        QuestionType.MULTIPLE,
        QuestionType.JUDGE -> {
            val upper = trimmed.uppercase()
            val normalized = when (upper) {
                "正确", "对", "是", "TRUE", "T", "√" -> "A"
                "错误", "错", "否", "FALSE", "F", "×", "X" -> "B"
                else -> upper
            }
            val optionKeys = options.map { it.key.uppercase() }.toSet()
            val tokens = normalized
                .split(Regex("""[\s,，、/|;；]+"""))
                .flatMap { token ->
                    if (token.length > 1 && token.all { it in 'A'..'Z' }) {
                        token.map { it.toString() }
                    } else {
                        listOf(token)
                    }
                }
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() && it in optionKeys }
                .distinct()
            tokens
        }
        QuestionType.BLANK,
        QuestionType.CLOZE,
        QuestionType.SHORT -> listOf(trimmed)
    }
}


private fun normalizeQuickEditMultilineText(value: String): String {
    val normalized = value.replace("\r\n", "\n").replace('\r', '\n')
    if ('\n' !in normalized && '\t' !in normalized && "```" !in normalized) return normalized.trim()
    val rows = normalized.split('\n').toMutableList()
    while (rows.isNotEmpty() && rows.first().isBlank()) rows.removeAt(0)
    while (rows.isNotEmpty() && rows.last().isBlank()) rows.removeAt(rows.lastIndex)
    return rows.joinToString("\n")
}


private fun compactTypeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE -> "单选"
    QuestionType.MULTIPLE -> "多选"
    QuestionType.JUDGE -> "判断"
    QuestionType.CLOZE -> "完形"
    QuestionType.BLANK -> "填空"
    QuestionType.SHORT -> "简答"
}

private fun typeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE -> "单选题"
    QuestionType.MULTIPLE -> "多选题"
    QuestionType.JUDGE -> "判断题"
    QuestionType.CLOZE -> "完形填空"
    QuestionType.BLANK -> "填空题"
    QuestionType.SHORT -> "简答题"
}
