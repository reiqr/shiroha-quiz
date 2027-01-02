package com.yiqiu.shirohaquiz.ui.screens

import com.yiqiu.shirohaquiz.state.BankChapter
import com.yiqiu.shirohaquiz.state.BankImportSelection
import com.yiqiu.shirohaquiz.state.BankOverwriteDoubtItem
import com.yiqiu.shirohaquiz.state.BankOverwriteDoubtReason
import com.yiqiu.shirohaquiz.state.BankOverwriteFailure
import com.yiqiu.shirohaquiz.state.BankOverwriteMatcher
import com.yiqiu.shirohaquiz.state.BankOverwriteOutcome
import com.yiqiu.shirohaquiz.state.BankOverwritePreview

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ai.AiRefactorResult
import com.yiqiu.shirohaquiz.ai.AiAnalysisSuggestion
import com.yiqiu.shirohaquiz.ai.AiReviewSuggestion
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.ai.RefactorSegments
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.suspendCancellableCoroutine
import com.yiqiu.shirohaquiz.document.DocumentImportDraft
import com.yiqiu.shirohaquiz.importer.model.ImportDiagnostics
import com.yiqiu.shirohaquiz.importer.model.ImportResult
import com.yiqiu.shirohaquiz.importer.model.ImportWarning
import com.yiqiu.shirohaquiz.importer.model.ClozeSupport
import com.yiqiu.shirohaquiz.importer.model.MultiBlankSupport
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.assets.QuestionImageBinder
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor
import com.yiqiu.shirohaquiz.document.DocumentImageBinding
import com.yiqiu.shirohaquiz.document.DocumentRecognitionManager
import com.yiqiu.shirohaquiz.document.DocumentImportTarget
import com.yiqiu.shirohaquiz.importer.model.WarningLevel
import com.yiqiu.shirohaquiz.importer.parser.QuizImportParser
import com.yiqiu.shirohaquiz.importer.parser.TextImportDecoder
import com.yiqiu.shirohaquiz.importer.parser.readImportText
import com.yiqiu.shirohaquiz.importer.parser.LimitedImportStream
import com.yiqiu.shirohaquiz.importer.parser.MAX_IMPORT_BYTES
import com.yiqiu.shirohaquiz.importer.validate.ImportValidator
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.AiAnalysisFillPanel
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.LoadingIllustration
import com.yiqiu.shirohaquiz.ui.components.ClozeAnswerEditor
import com.yiqiu.shirohaquiz.ui.components.MultiBlankAnswerEditor
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.QuestionImagesBlock
import com.yiqiu.shirohaquiz.ui.components.ShirohaDangerConfirmDialog
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.components.StatusChip
import com.yiqiu.shirohaquiz.ui.components.shirohaNoRippleClickable
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaMotion
import com.yiqiu.shirohaquiz.ui.theme.ShirohaRadius
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import com.yiqiu.shirohaquiz.ui.util.bankDisplayPath
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ImportScreen(
    sourceDraft: ImportSourceDraft,
    onImportSaved: () -> Unit,
    onOpenPreference: () -> Unit,
    onOpenDocumentRecognition: () -> Unit,
    ocrImportDraft: DocumentImportDraft? = null,
    onOcrImportDraftConsumed: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val importScope = rememberCoroutineScope()
    var rawText by sourceDraft.rawText
    var answerText by sourceDraft.answerText
    var pendingPictures by sourceDraft.pendingPictures
    var pictureWarnings by sourceDraft.pictureWarnings
    var importedImages by sourceDraft.importedImages
    var answerImportedImages by sourceDraft.answerImportedImages
    var importedImageAssignments by sourceDraft.importedImageAssignments
    var ocrImportActive by sourceDraft.ocrImportActive
    var selectedFileName by sourceDraft.selectedFileName
    var selectedAnswerFileName by sourceDraft.selectedAnswerFileName
    var importResult by remember { mutableStateOf<ImportResult?>(null) }
    var editableQuestions by remember { mutableStateOf<List<Question>>(emptyList()) }
    var bankSelection by remember { mutableStateOf<BankImportSelection?>(null) }
    var importedChapters by remember { mutableStateOf(emptyList<BankChapter>()) }
    var keepImportChapters by remember { mutableStateOf(true) }
    var reviewMode by rememberSaveable { mutableStateOf(false) }
    var reviewIndex by rememberSaveable { mutableStateOf(0) }
    var reviewEditingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var reviewEditFromFilterList by rememberSaveable { mutableStateOf(false) }
    var reviewFilterListFocusTick by rememberSaveable { mutableStateOf(0) }
    var reviewFilterName by rememberSaveable { mutableStateOf(ReviewFilter.ALL.name) }
    var statusText by rememberSaveable {
        mutableStateOf("")
    }
    var isStatusWarn by rememberSaveable { mutableStateOf(false) }
    var useDualImport by sourceDraft.useDualImport
    var isImportBusy by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf("") }
    var rawTextEditorExpanded by rememberSaveable { mutableStateOf(true) }
    var answerTextEditorExpanded by rememberSaveable { mutableStateOf(true) }
    var previewOnlyAnomaly by rememberSaveable { mutableStateOf(false) }
    var showAiConfigPrompt by rememberSaveable { mutableStateOf(false) }
    var rawFullEditorMode by rememberSaveable { mutableStateOf(false) }
    var answerFullEditorMode by rememberSaveable { mutableStateOf(false) }
    var aiReviewedQuestionIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var aiAnalyzedQuestionIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var aiAnalysisAppliedQuestionIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var aiReviewSuggestions by remember { mutableStateOf<List<AiReviewSuggestion>>(emptyList()) }
    var aiTaskSheetModeName by rememberSaveable { mutableStateOf<String?>(null) }
    var aiTaskScopeName by rememberSaveable { mutableStateOf(AiImportScope.CURRENT_FILTER.name) }
    var aiTaskTotalChoice by rememberSaveable { mutableIntStateOf(20) }
    var aiTaskCustomTotal by rememberSaveable { mutableIntStateOf(20) }
    var aiTaskRangeStart by rememberSaveable { mutableIntStateOf(1) }
    var aiTaskRangeEnd by rememberSaveable { mutableIntStateOf(1) }
    var aiTaskSkipProcessed by rememberSaveable { mutableStateOf(true) }
    var showAiCustomTotalDialog by rememberSaveable { mutableStateOf(false) }
    var showAiCustomRangeDialog by rememberSaveable { mutableStateOf(false) }
    var aiCustomTotalInput by rememberSaveable { mutableStateOf("") }
    var aiRangeStartInput by rememberSaveable { mutableStateOf("") }
    var aiRangeEndInput by rememberSaveable { mutableStateOf("") }
    var aiDialogError by rememberSaveable { mutableStateOf<String?>(null) }
    var aiBatchState by remember { mutableStateOf<AiImportBatchState?>(null) }
    var refactorJob by remember { mutableStateOf<Job?>(null) }
    var consent by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var consentMessage by remember { mutableStateOf("") }
    consent?.let { decision ->
        AlertDialog(
            onDismissRequest = { decision.complete(false) },
            title = { Text("开始分段整理？") },
            text = { Text(consentMessage, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ decision.complete(true) }) { Text("开始分段整理") } },
            dismissButton = { TextButton({ decision.complete(false) }) { Text("取消") } }
        )
    }
    var aiBatchJob by remember { mutableStateOf<Job?>(null) }
    var aiStopRequested by remember { mutableStateOf(false) }
    var saveMode by rememberSaveable { mutableStateOf(ImportSaveMode.NEW_BANK.name) }
    var newBankGroupName by rememberSaveable { mutableStateOf(DEFAULT_BANK_GROUP_NAME) }
    var showNewBankGroupPicker by rememberSaveable { mutableStateOf(false) }
    var newBankName by rememberSaveable { mutableStateOf("导入题库") }
    var appendTargetBankId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedFileName) {
        val defaultBankName = defaultImportBankName(selectedFileName)
        if (newBankName.isBlank() || newBankName == "导入题库" || newBankName == "未选择文件") {
            newBankName = defaultBankName
        }
    }

    LaunchedEffect(aiBatchState?.status) {
        while (
            aiBatchState?.status == AiImportBatchStatus.RUNNING ||
            aiBatchState?.status == AiImportBatchStatus.STOPPING
        ) {
            delay(1_000)
            aiBatchState = aiBatchState?.copy(
                elapsedSeconds = (aiBatchState?.elapsedSeconds ?: 0) + 1
            )
        }
    }

    fun clearParsedResult(clearImages: Boolean = false) {
        if (aiBatchJob != null) {
            aiBatchJob?.cancel()
            aiBatchJob = null
            isImportBusy = false
            busyText = ""
        }
        bankSelection = null
        importedChapters = emptyList()
        keepImportChapters = true
        importResult = null
        editableQuestions = emptyList()
        reviewMode = false
        reviewIndex = 0
        reviewEditingIndex = null
        reviewFilterName = ReviewFilter.ALL.name
        previewOnlyAnomaly = false
        aiReviewedQuestionIds = emptyList()
        aiAnalyzedQuestionIds = emptyList()
        aiAnalysisAppliedQuestionIds = emptyList()
        aiReviewSuggestions = emptyList()
        aiTaskSheetModeName = null
        aiBatchState = null
        aiStopRequested = false
        if (clearImages) { pendingPictures = emptyList(); pictureWarnings = emptyList(); importedImages = emptyList(); importedImageAssignments = emptyMap(); ocrImportActive = false }
    }

    LaunchedEffect(ocrImportDraft?.id) {
        val draft = ocrImportDraft ?: return@LaunchedEffect
        clearParsedResult()
        sourceDraft.accept(draft)
        val isAnswer = draft.target == DocumentImportTarget.ANSWERS
        if (isAnswer) {
            answerTextEditorExpanded = draft.text.length <= LARGE_TEXT_PREVIEW_THRESHOLD
        } else {
            rawTextEditorExpanded = draft.text.length <= LARGE_TEXT_PREVIEW_THRESHOLD
        }
        statusText = if (isAnswer) {
            if (rawText.isBlank()) "已接收在线 OCR 答案，请再选择题目文件或识别题目 PDF。"
            else "已接收在线 OCR 答案，题目原文已保留，请核对后开始双文件解析。"
        } else if (draft.hasImageReferences) {
            "已接收在线 OCR 文本和 ${draft.images.size} 张图片，请核对后解析，并在沉浸核对中检查图片归属。"
        } else {
            "已接收在线 OCR 文本，请核对后开始解析。"
        }
        isStatusWarn = draft.hasImageReferences
        onOcrImportDraftConsumed(draft.id)
    }

    fun applyParsedResult(result: ImportResult) {
        val assigned = if (ocrImportActive) DocumentImageBinding.applyAssignments(result, importedImages, importedImageAssignments) else result
        val resultWithExtraWarnings = assigned.copy(
            warnings = refreshImportWarningsForQuestions(assigned.warnings, assigned.questions)
        )
        importResult = resultWithExtraWarnings
        editableQuestions = resultWithExtraWarnings.questions
        reviewIndex = 0
        reviewEditingIndex = null
        reviewFilterName = ReviewFilter.ALL.name
        aiReviewedQuestionIds = emptyList()
        aiAnalyzedQuestionIds = emptyList()
        aiAnalysisAppliedQuestionIds = emptyList()
        aiReviewSuggestions = emptyList()
        aiTaskSheetModeName = null
        aiBatchState = null
        aiStopRequested = false
        val hardCount = resultWithExtraWarnings.warnings.count { it.level == WarningLevel.ERROR }
        val softCount = resultWithExtraWarnings.warnings.count { it.level == WarningLevel.WARNING }
        statusText = "已完成${if (useDualImport) "双文件" else "原生"}解析：${resultWithExtraWarnings.questions.size} 题，硬错误 $hardCount 条，可确认提示 $softCount 条。"
        isStatusWarn = hardCount > 0 || softCount > 0
    }

    fun syncEditableQuestions(
        nextQuestions: List<Question>,
        baseWarnings: List<ImportWarning> = importResult?.warnings.orEmpty()
    ) {
        editableQuestions = nextQuestions
        importResult = importResult?.copy(
            questions = nextQuestions,
            warnings = refreshImportWarningsForQuestions(baseWarnings, nextQuestions)
        )
    }

    fun changeBankSelection(next: BankImportSelection) {
        val current = bankSelection ?: return
        if (next.sources == current.sources) {
            bankSelection = next
            return
        }
        val interrupted = aiBatchJob?.isActive == true
        if (isImportBusy && !interrupted) return
        val (selection, selectedRows) = current.select(next.sources, editableQuestions)
        aiBatchJob?.cancel()
        aiBatchJob = null
        aiBatchState = null
        aiStopRequested = false
        aiTaskSheetModeName = null
        aiDialogError = null
        isImportBusy = false
        busyText = ""
        reviewIndex = 0
        reviewEditingIndex = null
        reviewFilterName = ReviewFilter.ALL.name
        previewOnlyAnomaly = false
        bankSelection = selection
        syncEditableQuestions(selectedRows, suggestionsToImportWarnings(aiReviewSuggestions, selectedRows))
        statusText = if (interrupted) "题库勾选已更改，已停止后续请求，未完成批次不会写入。" else ""
        isStatusWarn = interrupted
    }

    fun openAiTaskSheet(mode: AiImportTaskMode) {
        if (!QuizRepository.isAiConfigured()) {
            showAiConfigPrompt = true
            statusText = "${mode.displayName}：请先在个人偏好 → AI 设置中配置接口。"
            isStatusWarn = true
            return
        }
        val enabled = when (mode) {
            AiImportTaskMode.REVIEW -> QuizRepository.aiReviewEnabled
            AiImportTaskMode.ANALYSIS -> QuizRepository.aiAnalysisEnabled
        }
        if (!enabled) {
            statusText = "${mode.displayName}未启用，请先在个人偏好 → AI 设置中开启。"
            isStatusWarn = true
            return
        }
        if (editableQuestions.isEmpty()) {
            statusText = "${mode.displayName}：当前没有可处理的题目。"
            isStatusWarn = true
            return
        }
        aiTaskSheetModeName = mode.name
        aiTaskScopeName = AiImportScope.CURRENT_FILTER.name
        aiTaskTotalChoice = if (mode == AiImportTaskMode.REVIEW) 20 else 10
        aiTaskCustomTotal = aiTaskTotalChoice
        aiTaskRangeStart = 1
        aiTaskRangeEnd = editableQuestions.size.coerceAtLeast(1)
        aiTaskSkipProcessed = true
        aiDialogError = null
    }

    fun launchAiBatch(
        mode: AiImportTaskMode,
        targetQuestions: List<Question>,
        scopeLabel: String,
        previousState: AiImportBatchState? = null
    ) {
        if (targetQuestions.isEmpty() || isImportBusy) return
        val selection = bankSelection
        if (selection != null && targetQuestions.any { !selection.includes(it.id) }) return
        val batchSize = aiImportBatchSize(mode)
        val overallTotal = previousState?.total ?: targetQuestions.size
        val initialCompleted = previousState?.completed ?: 0
        val initialGenerated = previousState?.generated ?: 0
        val initialMissing = if (selection == null) previousState?.missing ?: 0 else 0
        val initialFailedBatches = previousState?.failedBatches ?: 0
        val initialElapsedSeconds = previousState?.elapsedSeconds ?: 0
        val totalBatches = ((overallTotal + batchSize - 1) / batchSize).coerceAtLeast(1)
        val completedBatches = initialCompleted / batchSize

        aiStopRequested = false
        isImportBusy = true
        busyText = "${mode.displayName}处理中……"
        statusText = ""
        isStatusWarn = false
        aiBatchState = AiImportBatchState(
            mode = mode,
            scopeLabel = scopeLabel,
            status = AiImportBatchStatus.RUNNING,
            total = overallTotal,
            completed = initialCompleted,
            generated = initialGenerated,
            missing = initialMissing,
            currentBatch = (completedBatches + 1).coerceAtMost(totalBatches),
            totalBatches = totalBatches,
            failedBatches = initialFailedBatches,
            elapsedSeconds = initialElapsedSeconds,
            pendingQuestionIds = targetQuestions.map { it.id },
            message = "正在发送第 ${(completedBatches + 1).coerceAtMost(totalBatches)} 批。"
        )

        aiBatchJob = importScope.launch {
            var currentQuestions = editableQuestions
            var currentWarnings = importResult?.warnings.orEmpty()
            val prompts = QuizRepository.aiInstructions
            val endpoint = QuizRepository.aiApiBaseUrl
            val key = QuizRepository.aiApiKey
            val model = QuizRepository.aiModelName
            val timeout = QuizRepository.aiTimeoutSeconds
            var currentReviewSuggestions = aiReviewSuggestions
            var currentReviewedIds = aiReviewedQuestionIds
            var currentAnalyzedIds = aiAnalyzedQuestionIds
            var currentAppliedIds = aiAnalysisAppliedQuestionIds
            var completed = initialCompleted
            var generated = initialGenerated
            var missing = initialMissing
            var failedBatches = initialFailedBatches
            var pendingIds = targetQuestions.map { it.id }
            val unanswered = mutableListOf<String>()
            var terminalStatus = AiImportBatchStatus.COMPLETED
            var terminalMessage = ""

            targetQuestions.chunked(batchSize).forEachIndexed { localBatchIndex, batch ->
                if (terminalStatus != AiImportBatchStatus.COMPLETED) return@forEachIndexed
                val currentBatchNumber = (completedBatches + localBatchIndex + 1).coerceAtMost(totalBatches)
                aiBatchState = aiBatchState?.copy(
                    status = if (aiStopRequested) AiImportBatchStatus.STOPPING else AiImportBatchStatus.RUNNING,
                    currentBatch = currentBatchNumber,
                    pendingQuestionIds = pendingIds,
                    message = "本批正在处理 ${batch.size} 题。"
                )

                val requestResult = runCatching {
                    withContext(Dispatchers.IO) {
                        suspendCancellableCoroutine<AiImportBatchResponse> { continuation ->
                            val onCall: (okhttp3.Call) -> Unit = { call ->
                                continuation.invokeOnCancellation { call.cancel() }
                            }
                            continuation.resumeWith(runCatching {
                                when (mode) {
                                    AiImportTaskMode.REVIEW -> AiImportBatchResponse.Review(
                                        ShirohaAiClient.reviewQuestions(endpoint, key, model, batch, timeout,
                                            prompts = prompts, onCall = onCall)
                                    )
                                    AiImportTaskMode.ANALYSIS -> AiImportBatchResponse.Analysis(
                                        ShirohaAiClient.generateAnalysis(endpoint, key, model, batch, timeout,
                                            prompts = prompts, onCall = onCall)
                                    )
                                }
                            })
                        }
                    }
                }
                if (!isActive || bankSelection !== selection) return@launch

                requestResult.onSuccess { response ->
                    when (response) {
                        is AiImportBatchResponse.Review -> {
                            val suggestions = response.suggestions
                            currentReviewSuggestions = mergeAiReviewSuggestions(currentReviewSuggestions, suggestions, batch)
                            val aiWarnings = suggestionsToImportWarnings(suggestions, currentQuestions)
                            currentWarnings = mergeAiWarnings(
                                currentWarnings = currentWarnings,
                                aiWarnings = aiWarnings,
                                processedQuestions = batch
                            )
                            currentReviewedIds = (currentReviewedIds + batch.map { it.id }).distinct()
                            aiReviewSuggestions = currentReviewSuggestions
                            aiReviewedQuestionIds = currentReviewedIds
                            importResult = importResult?.copy(
                                questions = currentQuestions,
                                warnings = currentWarnings
                            )
                            generated += aiWarnings.size
                            previewOnlyAnomaly = aiWarnings.isNotEmpty() || previewOnlyAnomaly
                        }
                        is AiImportBatchResponse.Analysis -> {
                            val suggestions = response.suggestions
                            val suggestionMap = suggestions.associateBy { it.questionId }
                            val appliedIds = mutableListOf<String>()
                            currentQuestions = currentQuestions.map { question ->
                                val suggestion = suggestionMap[question.id]
                                if (suggestion != null && shouldApplyAiAnalysis(question) && suggestion.analysis.trim().isNotBlank()) {
                                    appliedIds += question.id
                                    applyAiAnalysisSuggestion(question, suggestion.analysis)
                                } else {
                                    question
                                }
                            }
                            val attempted = batch.map { it.id }
                            if (selection != null) unanswered += attempted - appliedIds.toSet()
                            currentAnalyzedIds = (currentAnalyzedIds + if (selection == null) attempted else appliedIds).distinct()
                            currentAppliedIds = (currentAppliedIds + appliedIds).distinct()
                            currentWarnings = refreshImportWarningsForQuestions(currentWarnings, currentQuestions)
                            editableQuestions = currentQuestions
                            importResult = importResult?.copy(
                                questions = currentQuestions,
                                warnings = currentWarnings
                            )
                            aiAnalyzedQuestionIds = currentAnalyzedIds
                            aiAnalysisAppliedQuestionIds = currentAppliedIds
                            generated += appliedIds.size
                            missing += (batch.size - appliedIds.size).coerceAtLeast(0)
                        }
                    }
                    completed += batch.size
                    pendingIds = pendingIds.drop(batch.size)
                    aiBatchState = aiBatchState?.copy(
                        completed = completed,
                        generated = generated,
                        missing = missing,
                        failedBatches = failedBatches,
                        pendingQuestionIds = pendingIds,
                        message = "第 $currentBatchNumber/$totalBatches 批已完成。"
                    )
                    if (aiStopRequested && pendingIds.isNotEmpty()) {
                        terminalStatus = AiImportBatchStatus.STOPPED
                        terminalMessage = "已按要求停止后续批次，已完成结果全部保留。"
                    }
                }.onFailure { error ->
                    failedBatches += 1
                    terminalStatus = AiImportBatchStatus.FAILED
                    terminalMessage = error.message ?: "请检查接口配置"
                    aiBatchState = aiBatchState?.copy(
                        failedBatches = failedBatches,
                        pendingQuestionIds = pendingIds,
                        message = "当前批次请求失败：$terminalMessage"
                    )
                }
            }

            if (unanswered.isNotEmpty()) {
                completed -= unanswered.size
                pendingIds = unanswered + pendingIds
                if (terminalStatus == AiImportBatchStatus.COMPLETED) {
                    terminalStatus = AiImportBatchStatus.FAILED
                    terminalMessage = "有 ${unanswered.size} 题未返回有效解析，可继续处理这些题目。"
                }
            }
            val finalStatus = when {
                terminalStatus == AiImportBatchStatus.FAILED -> AiImportBatchStatus.FAILED
                terminalStatus == AiImportBatchStatus.STOPPED -> AiImportBatchStatus.STOPPED
                pendingIds.isEmpty() -> AiImportBatchStatus.COMPLETED
                else -> AiImportBatchStatus.STOPPED
            }
            val finalMessage = when (finalStatus) {
                AiImportBatchStatus.COMPLETED -> "本次计划已全部处理完成。"
                AiImportBatchStatus.STOPPED -> terminalMessage.ifBlank { "已停止后续批次，已完成结果全部保留。" }
                AiImportBatchStatus.FAILED -> "请求失败：${terminalMessage.ifBlank { "请检查接口配置" }}"
                else -> terminalMessage
            }
            aiBatchState = aiBatchState?.copy(
                status = finalStatus,
                completed = completed,
                generated = generated,
                missing = missing,
                failedBatches = failedBatches,
                pendingQuestionIds = pendingIds,
                message = finalMessage
            )
            statusText = when (mode) {
                AiImportTaskMode.REVIEW -> when (finalStatus) {
                    AiImportBatchStatus.COMPLETED -> "AI 核对完成：已处理 $completed 题，生成 $generated 条建议。"
                    AiImportBatchStatus.STOPPED -> "AI 核对已停止：已完成 $completed/$overallTotal 题，已完成结果全部保留。"
                    AiImportBatchStatus.FAILED -> "AI 核对失败：已完成 $completed/$overallTotal 题，${terminalMessage.ifBlank { "请检查接口配置" }}。"
                    else -> ""
                }
                AiImportTaskMode.ANALYSIS -> when (finalStatus) {
                    AiImportBatchStatus.COMPLETED -> "AI 补解析完成：已处理 $completed 题，成功写入 $generated 题，未写入 $missing 题。"
                    AiImportBatchStatus.STOPPED -> "AI 补解析已停止：已完成 $completed/$overallTotal 题，已完成结果全部保留。"
                    AiImportBatchStatus.FAILED -> "AI 补解析失败：已完成 $completed/$overallTotal 题，${terminalMessage.ifBlank { "请检查接口配置" }}。"
                    else -> ""
                }
            }
            isStatusWarn = finalStatus == AiImportBatchStatus.FAILED ||
                (mode == AiImportTaskMode.REVIEW && generated > 0)
            isImportBusy = false
            busyText = ""
            aiStopRequested = false
            aiBatchJob = null
        }
    }

    fun continueAiBatch(state: AiImportBatchState) {
        if (state !== aiBatchState) return
        val pendingQuestions = state.pendingQuestionIds.mapNotNull { id ->
            editableQuestions.firstOrNull { it.id == id }
        }
        if (pendingQuestions.isEmpty()) {
            statusText = "${state.mode.displayName}：没有可继续处理的题目。"
            isStatusWarn = false
            aiBatchState = state.copy(status = AiImportBatchStatus.COMPLETED, message = "没有剩余题目。")
            return
        }
        launchAiBatch(
            mode = state.mode,
            targetQuestions = pendingQuestions,
            scopeLabel = state.scopeLabel,
            previousState = state
        )
    }

    if (rawFullEditorMode) {
        BackHandler { rawFullEditorMode = false }
        FullImportTextEditorScreen(
            title = if (useDualImport) "编辑题目文本" else "编辑原始文本",
            value = rawText,
            placeholder = "把标准题库文本粘贴到这里，或通过文件导入后在这里调整。",
            onValueChange = {
                rawText = it
                if (importResult != null || editableQuestions.isNotEmpty() || reviewMode || importedImages.isNotEmpty()) {
                    clearParsedResult(clearImages = true)
                }
            },
            onBack = { rawFullEditorMode = false }
        )
        return
    }

    if (answerFullEditorMode) {
        BackHandler { answerFullEditorMode = false }
        FullImportTextEditorScreen(
            title = "编辑答案文本",
            value = answerText,
            placeholder = "粘贴答案文本，或通过上方按钮选择答案文件。",
            onValueChange = {
                answerText = it
                if (importResult != null || editableQuestions.isNotEmpty() || reviewMode) {
                    clearParsedResult()
                }
            },
            onBack = { answerFullEditorMode = false }
        )
        return
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || isImportBusy) return@rememberLauncherForActivityResult
        selectedFileName = queryFileName(context, uri)
        val fileSizeCheck = checkImportFileSize(context, uri, selectedFileName)
        if (fileSizeCheck.blockMessage != null) {
            statusText = fileSizeCheck.blockMessage
            isStatusWarn = true
            return@rememberLauncherForActivityResult
        }
        isImportBusy = true
        busyText = "正在读取题库文件……"
        statusText = fileSizeCheck.warnMessage ?: "正在读取：$selectedFileName"
        isStatusWarn = fileSizeCheck.warnMessage != null
        clearParsedResult(clearImages = true)
        importScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    readImportedContent(context, uri, selectedFileName)
                }
            }
            isImportBusy = false
            when (val decodeResult = result.getOrElse {
                QuestionImportAssetExtractor.DecodeResult.Failure((it as? IllegalArgumentException)?.message ?: "文件无法读取，请检查编码和访问权限。")
            }) {
                is QuestionImportAssetExtractor.DecodeResult.Success -> {
                    val content = decodeResult.content
                    if (content.text.isBlank()) {
                        statusText = "已读取文件，但没有发现可用文本内容。请确认文档不是空白、扫描图片或旧版 xls。"
                        isStatusWarn = true
                    } else {
                        rawText = content.text
                        importedImages = content.images
                        pendingPictures = content.pending
                        pictureWarnings = content.warnings
                        rawTextEditorExpanded = content.text.length <= LARGE_TEXT_PREVIEW_THRESHOLD
                        statusText = if (content.images.isNotEmpty()) {
                            "已读取：$selectedFileName，含 ${content.images.size} 张图片。"
                        } else {
                            "已读取：$selectedFileName。"
                        }
                        if (content.warnings.isNotEmpty()) {
                            statusText += " ${content.warnings.take(3).joinToString("；")}" +
                                if (content.warnings.size > 3) "；另有 ${content.warnings.size - 3} 条图片提示" else ""
                        }
                        isStatusWarn = content.warnings.isNotEmpty()
                    }
                }
                is QuestionImportAssetExtractor.DecodeResult.Failure -> {
                    statusText = decodeResult.userMessage
                    isStatusWarn = true
                }
            }
        }
    }

    val answerFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || isImportBusy) return@rememberLauncherForActivityResult
        selectedAnswerFileName = queryFileName(context, uri)
        val fileSizeCheck = checkImportFileSize(context, uri, selectedAnswerFileName)
        if (fileSizeCheck.blockMessage != null) {
            statusText = fileSizeCheck.blockMessage
            isStatusWarn = true
            return@rememberLauncherForActivityResult
        }
        isImportBusy = true
        busyText = "正在读取答案文件……"
        statusText = fileSizeCheck.warnMessage ?: "正在读取答案文件：$selectedAnswerFileName"
        isStatusWarn = fileSizeCheck.warnMessage != null
        importScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    readImportedContent(context, uri, selectedAnswerFileName, markerPrefix = "ans_img")
                }
            }
            isImportBusy = false
            when (val decodeResult = result.getOrElse {
                QuestionImportAssetExtractor.DecodeResult.Failure("答案文件无法读取，可能已损坏或没有访问权限。")
            }) {
                is QuestionImportAssetExtractor.DecodeResult.Success -> {
                    val content = decodeResult.content
                    if (content.text.isBlank()) {
                        statusText = "已读取答案文件，但没有发现可用文本内容。请确认文件不是空白、扫描图片或旧版 xls。"
                        isStatusWarn = true
                    } else {
                        answerText = content.text
                        answerImportedImages = content.images
                        answerTextEditorExpanded = content.text.length <= LARGE_TEXT_PREVIEW_THRESHOLD
                        clearParsedResult()
                        statusText = if (content.images.isNotEmpty()) {
                            "已读取答案文件：$selectedAnswerFileName，含 ${content.images.size} 张解析图片。"
                        } else {
                            "已读取答案文件：$selectedAnswerFileName。"
                        }
                        if (content.warnings.isNotEmpty()) {
                            statusText += " ${content.warnings.take(3).joinToString("；")}"
                        }
                        isStatusWarn = content.warnings.isNotEmpty()
                    }
                }
                is QuestionImportAssetExtractor.DecodeResult.Failure -> {
                    statusText = decodeResult.userMessage
                    isStatusWarn = true
                }
            }
        }
    }

    fun startParse() {
        if (isImportBusy) return
        if (rawText.isBlank() || (useDualImport && answerText.isBlank())) {
            statusText = if (useDualImport) {
                "请同时提供题目文本和答案文本，再开始双文件解析。"
            } else {
                "请先提供题库文本，再开始原生解析。"
            }
            isStatusWarn = true
            return
        }

        val rawSnapshot = rawText
        val answerSnapshot = answerText
        val imagesSnapshot = importedImages
        val answerImagesSnapshot = if (useDualImport) answerImportedImages else emptyList()
        val dualSnapshot = useDualImport
        isImportBusy = true
        busyText = if (dualSnapshot) "正在合并题目和答案……" else "正在解析题库文本……"
        statusText = busyText
        isStatusWarn = false
        clearParsedResult()
        importScope.launch {
            val result = runCatching {
                withContext(Dispatchers.Default) {
                    val jsonPreview = if (!dualSnapshot) QuizRepository.parseImportJsonPreview(rawSnapshot) else null
                    if (jsonPreview?.kind in setOf("web_backup", "full_backup")) {
                        error("请在 我的 → 数据管理 中恢复完整备份，保留学习记录。")
                    }
                    val multi = jsonPreview?.banks?.takeIf { it.size > 1 }?.let { BankImportSelection.from(it) }
                    val jsonBank = jsonPreview?.banks?.singleOrNull()
                    val jsonRows = multi?.second ?: jsonBank?.questions
                    val parsedResult = if (jsonRows != null) {
                        ImportResult(
                            questions = jsonRows,
                            strategyName = "JSON题库导入",
                            warnings = emptyList(),
                            diagnostics = ImportDiagnostics(
                                normalizedLength = rawSnapshot.length,
                                blockCount = jsonRows.size,
                                answeredCount = jsonRows.count { it.answer.isNotEmpty() },
                                candidateCount = 1,
                                notes = listOf(requireNotNull(jsonPreview).message)
                            )
                        )
                    } else if (dualSnapshot) {
                        QuizImportParser.parseDualText(rawSnapshot, answerSnapshot)
                    } else {
                        QuizImportParser.parseStandardText(rawSnapshot)
                    }
                    val allImages = imagesSnapshot + answerImagesSnapshot
                    val finalResult = if (jsonBank == null && allImages.isNotEmpty()) {
                        QuestionImageBinder.attach(parsedResult, allImages)
                    } else {
                        parsedResult
                    }
                    Triple(finalResult, jsonPreview, multi?.first)
                }
            }
            isImportBusy = false
            result.onSuccess { (finalResult, jsonPreview, selection) ->
                bankSelection = selection
                val jsonBank = jsonPreview?.banks?.singleOrNull()
                if (jsonBank != null) {
                    newBankName = jsonBank.name.ifBlank { defaultImportBankName(selectedFileName) }
                    newBankGroupName = jsonBank.groupName.trim().ifBlank { DEFAULT_BANK_GROUP_NAME }
                    importedChapters = jsonBank.chapters
                }
                applyParsedResult(finalResult)
                if (jsonPreview != null) {
                    statusText = jsonPreview.message
                    isStatusWarn = false
                }
            }.onFailure { error ->
                statusText = "解析失败：${error.message ?: "请检查题库文件格式"}"
                isStatusWarn = true
            }
        }
    }

    fun deleteReviewQuestionAt(index: Int) {
        val deletedQuestionId = editableQuestions.getOrNull(index)?.id
        val nextQuestions = editableQuestions.filterIndexed { currentIndex, _ -> currentIndex != index }
        val baseWarnings = importResult?.warnings.orEmpty().filterNot { warning ->
            deletedQuestionId != null && (importWarningQuestionId(warning) ?: aiWarningQuestionId(warning)) == deletedQuestionId
        }
        syncEditableQuestions(nextQuestions, baseWarnings)
        if (deletedQuestionId != null) {
            bankSelection = bankSelection?.let { it.copy(owners = it.owners - deletedQuestionId) }
            aiReviewSuggestions = aiReviewSuggestions.filterNot { it.questionId == deletedQuestionId }
            aiReviewedQuestionIds = aiReviewedQuestionIds.filterNot { it == deletedQuestionId }
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds.filterNot { it == deletedQuestionId }
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds.filterNot { it == deletedQuestionId }
        }
        reviewEditingIndex = null
        reviewEditFromFilterList = false
        reviewIndex = index.coerceAtMost((nextQuestions.size - 1).coerceAtLeast(0))
        firstMatchingQuestionIndex(
            questions = nextQuestions,
            warnings = importResult?.warnings.orEmpty(),
            aiSuggestions = aiReviewSuggestions,
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
            filter = reviewFilterFromName(reviewFilterName)
        )?.let { reviewIndex = it }
        statusText = "已从核对列表中移除 1 题。保存题库时会使用当前核对后的题目。"
        isStatusWarn = false
    }

    val editingReviewIndex = reviewEditingIndex
    if (reviewMode && importResult != null && editingReviewIndex != null && editableQuestions.isNotEmpty()) {
        BackHandler {
            reviewEditingIndex = null
            if (reviewEditFromFilterList) {
                reviewFilterListFocusTick += 1
            }
            reviewEditFromFilterList = false
        }
        val safeEditingIndex = editingReviewIndex.coerceIn(0, editableQuestions.lastIndex)
        val editingQuestion = editableQuestions[safeEditingIndex]
        ReviewQuestionEditScreen(
            question = editingQuestion,
            questionIndex = safeEditingIndex,
            totalCount = editableQuestions.size,
            questionWarnings = warningsForQuestion(editingQuestion, importResult?.warnings.orEmpty()),
            questionAiSuggestions = aiReviewSuggestions.filter { it.questionId == editingQuestion.id && isActionableAiSuggestion(it) },
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
            onQuestionChange = { question ->
                syncEditableQuestions(
                    editableQuestions.mapIndexed { currentIndex, item ->
                        if (currentIndex == safeEditingIndex) question else item.withSharedFieldsFrom(question)
                    }
                )
            },
            onApplyAiSuggestion = { suggestion ->
                val currentQuestion = editableQuestions.getOrNull(safeEditingIndex)
                if (currentQuestion != null && canApplyAiSuggestion(suggestion)) {
                    val nextQuestion = applyAiReviewSuggestion(currentQuestion, suggestion)
                    val nextQuestions = editableQuestions.mapIndexed { currentIndex, item ->
                        if (currentIndex == safeEditingIndex) nextQuestion else item
                    }
                    val baseWarnings = importResult?.warnings.orEmpty().filterNot { warning ->
                        isAiImportWarning(warning) && aiWarningBelongsToQuestion(warning, currentQuestion)
                    }
                    syncEditableQuestions(nextQuestions, baseWarnings)
                    aiReviewSuggestions = aiReviewSuggestions.filterNot { it.questionId == suggestion.questionId }
                    statusText = "已采纳 1 条 AI 核对建议，保存题库前仍可继续人工调整。"
                    isStatusWarn = false
                }
            },
            onDeleteQuestion = { deleteReviewQuestionAt(safeEditingIndex) },
            onBack = {
                reviewEditingIndex = null
                if (reviewEditFromFilterList) {
                    reviewFilterListFocusTick += 1
                }
                reviewEditFromFilterList = false
            }
        )
        return
    }

    if (reviewMode && importResult != null) {
        BackHandler {
            reviewEditingIndex = null
            reviewMode = false
        }
        val warnings = importResult?.warnings.orEmpty()
        val reviewFilter = reviewFilterFromName(reviewFilterName)
        NativeQuestionReviewScreen(
            questions = editableQuestions,
            warnings = warnings,
            aiSuggestions = aiReviewSuggestions,
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
            filter = reviewFilter,
            currentIndex = reviewIndex.coerceIn(0, (editableQuestions.size - 1).coerceAtLeast(0)),
            focusFilterListTick = reviewFilterListFocusTick,
            onFilterChange = { filter ->
                reviewFilterName = filter.name
                firstMatchingQuestionIndex(
                    questions = editableQuestions,
                    warnings = warnings,
                    aiSuggestions = aiReviewSuggestions,
                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                    filter = filter
                )?.let { reviewIndex = it }
            },
            onIndexChange = { index ->
                if (editableQuestions.isNotEmpty()) {
                    reviewIndex = index.coerceIn(0, editableQuestions.lastIndex)
                }
            },
            onQuestionChange = { index, question ->
                syncEditableQuestions(
                    editableQuestions.mapIndexed { currentIndex, item ->
                        if (currentIndex == index) question else item.withSharedFieldsFrom(question)
                    }
                )
            },
            onApplyAiSuggestion = { index, suggestion ->
                val currentQuestion = editableQuestions.getOrNull(index)
                if (currentQuestion != null && canApplyAiSuggestion(suggestion)) {
                    val nextQuestion = applyAiReviewSuggestion(currentQuestion, suggestion)
                    val nextQuestions = editableQuestions.mapIndexed { currentIndex, item ->
                        if (currentIndex == index) nextQuestion else item
                    }
                    val baseWarnings = importResult?.warnings.orEmpty().filterNot { warning ->
                        isAiImportWarning(warning) && aiWarningBelongsToQuestion(warning, currentQuestion)
                    }
                    syncEditableQuestions(nextQuestions, baseWarnings)
                    aiReviewSuggestions = aiReviewSuggestions.filterNot { it.questionId == suggestion.questionId }
                    statusText = "已采纳 1 条 AI 核对建议，保存题库前仍可继续人工调整。"
                    isStatusWarn = false
                }
            },
            onDeleteQuestion = { index -> deleteReviewQuestionAt(index) },
            onEditQuestion = { index, focusFilterListOnBack ->
                if (editableQuestions.isNotEmpty()) {
                    reviewIndex = index.coerceIn(0, editableQuestions.lastIndex)
                    reviewEditingIndex = index.coerceIn(0, editableQuestions.lastIndex)
                    reviewEditFromFilterList = focusFilterListOnBack
                }
            },
            onBack = {
                reviewEditingIndex = null
                reviewMode = false
            }
        )
        return
    }

    val shouldPickAnswerFile = useDualImport && selectedFileName != "未选择文件"
    val importScrollState = rememberScrollState()
    var importViewportHeightPx by remember { mutableIntStateOf(0) }
    var importTopContentHeightPx by remember { mutableIntStateOf(0) }
    var importEditorCardHeightPx by remember { mutableIntStateOf(0) }
    var importEditorFieldHeightPx by remember { mutableIntStateOf(0) }
    val importLayoutDensity = LocalDensity.current
    val isAiBatchActive = aiBatchState?.status == AiImportBatchStatus.RUNNING ||
        aiBatchState?.status == AiImportBatchStatus.STOPPING
    val useAdaptiveInitialEditorHeight = !isImportBusy &&
        !useDualImport &&
        importResult == null &&
        rawText.isBlank() &&
        selectedFileName == "未选择文件"
    val adaptiveInitialEditorHeight = if (
        useAdaptiveInitialEditorHeight &&
        importViewportHeightPx > 0 &&
        importTopContentHeightPx > 0 &&
        importEditorCardHeightPx > 0 &&
        importEditorFieldHeightPx > 0
    ) {
        with(importLayoutDensity) {
            val targetCardHeight = importViewportHeightPx - importTopContentHeightPx -
                ShirohaSpacing.Sm.roundToPx() - ShirohaDimens.PageBottomPadding.roundToPx() - ShirohaSpacing.Lg.roundToPx()
            val cardOutsideField = importEditorCardHeightPx - importEditorFieldHeightPx
            (targetCardHeight - cardOutsideField).coerceAtLeast(84.dp.roundToPx()).toDp()
        }
    } else {
        104.dp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("import_viewport")
            .onSizeChanged { importViewportHeightPx = it.height }
            .verticalScroll(importScrollState)
            .padding(
                start = ShirohaSpacing.Xl,
                top = ShirohaSpacing.Sm,
                end = ShirohaSpacing.Xl,
                bottom = ShirohaDimens.PageBottomPadding
            ),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { importTopContentHeightPx = it.height },
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
        ) {
            ShirohaHeader(
                kicker = "Import",
                title = "导入题库",
                subtitle = ""
            )

            ImportStepHeroCard()
            if (importResult == null && !isImportBusy) UndoBankOverwrite()

            GlassCard {
            Text(
                text = "导入方式",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ShirohaColors.CardWhite62,
                border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "选择题库文件",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "docx / txt / json / xlsx / csv / zip",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (useDualImport) {
                    "当前题库文件：$selectedFileName\n当前答案文件：$selectedAnswerFileName"
                } else {
                    "当前文件：$selectedFileName"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.FileOpen,
                    text = if (shouldPickAnswerFile) "选择答案文件" else "选择题库文件",
                    primary = true,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    fillWidthContent = true,
                    onClick = {
                        if (!isImportBusy) {
                            if (shouldPickAnswerFile) {
                                answerFilePicker.launch(arrayOf("*/*"))
                            } else {
                                filePicker.launch(arrayOf("*/*"))
                            }
                        }
                    }
                )
                ActionPillButton(
                    icon = Icons.Rounded.DocumentScanner,
                    text = "在线解析 PDF",
                    primary = false,
                    enabled = !isImportBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    fillWidthContent = true,
                    onClick = onOpenDocumentRecognition
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ImportModeChip(
                    icon = Icons.Rounded.Description,
                    text = "标准导入",
                    selected = !useDualImport,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    onClick = {
                        if (!isImportBusy) {
                            useDualImport = false
                            clearParsedResult()
                            statusText = "已切换到标准导入。"
                            isStatusWarn = false
                        }
                    }
                )
                ImportModeChip(
                    icon = Icons.Rounded.AutoAwesome,
                    text = "双文件导入",
                    selected = useDualImport,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    onClick = {
                        if (!isImportBusy) {
                            useDualImport = true
                            clearParsedResult()
                            statusText = "已切换到双文件导入。先选择题库文件，再选择答案文件。"
                            isStatusWarn = false
                        }
                    }
                )
            }
        }

            val generalStatusText = statusText.takeIf { it.isNotBlank() && !shouldShowAiStatusInImport(it) }
            if (generalStatusText != null && (isStatusWarn || !isImportBusy)) {
                NoticeCard(generalStatusText, warning = isStatusWarn)
            }
        }

        if (isImportBusy) {
            val activeBatchState = aiBatchState
            if (isAiBatchActive && activeBatchState != null) {
                AiImportBatchProgressCard(
                    state = activeBatchState,
                    onStop = {
                        aiStopRequested = true
                        aiBatchState = aiBatchState?.copy(
                            status = AiImportBatchStatus.STOPPING,
                            message = "当前批次完成后停止，不再发送下一批。"
                        )
                    },
                    onContinue = {}
                )
                bankSelection?.let { selection ->
                    GlassCard {
                        Text("处理范围", style = MaterialTheme.typography.titleMedium)
                        Text("更改勾选将停止当前任务，已发送的内容无法撤回。", style = MaterialTheme.typography.bodySmall)
                        BankSourceChoices(selection, ::changeBankSelection)
                    }
                }
            } else {
                LoadingIllustration(
                    text = busyText.ifBlank { "正在处理导入任务……" },
                    imageRes = R.drawable.illus_loading_state_webp
                )
                if (refactorJob != null) {
                    TextButton({ refactorJob?.cancel() }) { Text("取消整理，保留原预览") }
                }
            }
        } else {
            GlassCard(modifier = Modifier.testTag("import_editor_card").onSizeChanged { importEditorCardHeightPx = it.height }) {
                val hasRawText = rawText.isNotBlank()
                val hasSelectedFile = selectedFileName != "未选择文件"
                val rawTextTitle = when {
                    useDualImport -> "题目文本"
                    hasRawText || hasSelectedFile -> "原始文本"
                    else -> "粘贴导入"
                }
                val rawTextHint = when {
                    useDualImport -> "题库文件内容，可在解析前核对调整。"
                    hasRawText || hasSelectedFile -> "可在解析前核对或调整导入文本。"
                    else -> "粘贴题库文本后解析。"
                }
                val rawTextActionButtonWidth = 128.dp
                val rawTextActionButtonHeight = ShirohaDimens.ActionButtonMinHeight
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rawTextTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = rawTextHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        text = "开始解析",
                        primary = true,
                        modifier = Modifier
                            .width(rawTextActionButtonWidth)
                            .height(rawTextActionButtonHeight),
                        fillWidthContent = true,
                        onClick = { startParse() }
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (!rawTextEditorExpanded && rawText.length > LARGE_TEXT_PREVIEW_THRESHOLD) {
                    LargeImportTextPreview(
                        text = rawText,
                        label = "题目文本较长，已收起全文编辑以减少卡顿。",
                        showEditButton = false,
                        onEditFullText = { rawFullEditorMode = true }
                    )
                } else {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = {
                            rawText = it
                            rawTextEditorExpanded = it.length <= LARGE_TEXT_PREVIEW_THRESHOLD
                            if (importResult != null || editableQuestions.isNotEmpty() || reviewMode || importedImages.isNotEmpty()) {
                                clearParsedResult(clearImages = true)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { importEditorFieldHeightPx = it.height }
                            .height(
                                when {
                                    useDualImport -> 160.dp
                                    hasRawText || hasSelectedFile -> 190.dp
                                    else -> adaptiveInitialEditorHeight
                                }
                            ),
                        enabled = true,
                        minLines = when {
                            useDualImport -> 7
                            hasRawText || hasSelectedFile -> 9
                            else -> 2
                        },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        placeholder = { Text("把标准题库文本粘贴到这里，或通过上方选择文件导入。") }
                    )
                }
                if (hasRawText) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        ActionPillButton(
                            icon = Icons.Rounded.Edit,
                            text = "编辑全文",
                            primary = false,
                            modifier = Modifier
                                .width(rawTextActionButtonWidth)
                                .height(rawTextActionButtonHeight),
                            fillWidthContent = true,
                            onClick = { rawFullEditorMode = true }
                        )
                    }
                }

                if (useDualImport) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "答案文本",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!answerTextEditorExpanded && answerText.length > LARGE_TEXT_PREVIEW_THRESHOLD) {
                        LargeImportTextPreview(
                            text = answerText,
                            label = "答案文本较长，已收起全文编辑以减少卡顿。",
                            onEditFullText = { answerFullEditorMode = true }
                        )
                    } else {
                        OutlinedTextField(
                            value = answerText,
                            onValueChange = {
                                answerText = it
                                answerTextEditorExpanded = it.length <= LARGE_TEXT_PREVIEW_THRESHOLD
                                if (importResult != null || editableQuestions.isNotEmpty() || reviewMode) {
                                    clearParsedResult()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            enabled = true,
                            minLines = 7,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            placeholder = { Text("粘贴答案文本，或通过上方按钮选择答案文件。") }
                        )
                    }
                }
            }

            importResult?.let { result ->
                val displayResult = result.copy(questions = editableQuestions)
                NativeImportSummary(
                    result = displayResult,
                    aiSuggestions = aiReviewSuggestions,
                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
                )
                if (pictureWarnings.isNotEmpty()) {
                    var expanded by remember(pictureWarnings) { mutableStateOf(false) }
                    androidx.compose.material3.TextButton(onClick = { expanded = !expanded }) {
                        Text("图片导入提示（${pictureWarnings.size}）" + if (expanded) "收起" else "展开")
                    }
                    if (expanded) NoticeCard(pictureWarnings.joinToString("\n"), warning = true)
                }
                pendingPictures.firstOrNull()?.let { picture ->
                    GlassCard {
                        Text("待分配图片（${pendingPictures.size}） · " + picture.sourceName)
                        QuestionImagesBlock(listOf(picture), maxPreviewHeight = 180.dp, showMeta = false)
                        var number by remember(picture.id) { mutableStateOf("") }
                        OutlinedTextField(value = number, onValueChange = { number = it },
                            label = { Text("目标题目序号（1～${editableQuestions.size}）") }, singleLine = true)
                        val idx = (number.toIntOrNull() ?: 0) - 1
                        val target = editableQuestions.getOrNull(idx)
                        if (target != null) Text("原题号 ${target.number} · " + target.question.take(45))
                        Row {
                            androidx.compose.material3.TextButton(enabled = target != null, onClick = {
                                if (target != null) {
                                    syncEditableQuestions(editableQuestions.mapIndexed { i, q ->
                                        if (i == idx) q.copy(images = q.images + picture.copy(order = q.images.size + 1)) else q
                                    })
                                    pendingPictures = pendingPictures.drop(1)
                                    reviewMode = true
                                    reviewIndex = idx
                                    reviewEditingIndex = idx
                                }
                            }) { Text("绑定并编辑归属") }
                            androidx.compose.material3.TextButton(onClick = { pendingPictures = pendingPictures.drop(1) }) { Text("忽略") }
                        }
                    }
                }
                val matchingItems = remember(editableQuestions) { editableQuestions.filter { it.isMatching } }
                if (result.strategyName == "JSON题库导入") {
                    MatchingImportReview(editableQuestions, bankSelection, !isImportBusy) { syncEditableQuestions(it) }
                }
                if (matchingItems.isNotEmpty()) {
                    val groups = matchingItems.distinctBy { it.matchingGroupId }.size
                    NoticeCard("识别 B 型题 $groups 组，共 ${matchingItems.size} 道小题。练习时按单选题筛选。", warning = false)
                }
                val recognizedChapters = remember(importedChapters, editableQuestions) {
                    importedChapters.size + editableQuestions.map { it.importChapterTitle }
                        .filter { it.isNotBlank() }.distinct().size
                }
                if (recognizedChapters > 0) {
                    val unassigned = editableQuestions.count { it.chapterId.isBlank() && it.importChapterTitle.isBlank() }
                    NoticeCard(
                        if (keepImportChapters) "识别 $recognizedChapters 个章节 · $unassigned 题未分章节"
                        else "本次导入的题目将保持未分章节。",
                        warning = false
                    )
                    TextButton(onClick = { keepImportChapters = !keepImportChapters }) {
                        Text(if (keepImportChapters) "本次不分章节" else "保留识别的章节")
                    }
                }
                val questionsToSave = if (keepImportChapters) editableQuestions else editableQuestions.map {
                    it.copy(chapterId = "", importChapterTitle = "")
                }
                val chaptersToSave = if (keepImportChapters) importedChapters else emptyList()

                val warnings = importResult?.warnings.orEmpty()
                val anomalyQuestions = editableQuestions.filter { question ->
                    questionMatchesFilter(question, warningsForQuestion(question, warnings), ReviewFilter.ANOMALY)
                }
                val aiSuggestionCount = editableQuestions.count { question ->
                    aiSuggestionsForQuestion(question, aiReviewSuggestions).any(::isActionableAiSuggestion)
                }
                val aiApplicableCount = editableQuestions.count { question ->
                    aiSuggestionsForQuestion(question, aiReviewSuggestions).any(::canApplyAiSuggestion)
                }
                val missingAnalysisCount = editableQuestions.count(::shouldApplyAiAnalysis)
                val appliedIds = aiAnalysisAppliedQuestionIds.toSet()
                val aiAnalysisAppliedCount = editableQuestions.count { it.id in appliedIds }
                val previewQuestions = if (previewOnlyAnomaly) anomalyQuestions else editableQuestions

                GlassCard {
                    Text(
                        text = "核对与写入",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "人工核对，可用AI辅助，最后确认保存",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "人工核对",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActionPillButton(
                            icon = Icons.Rounded.Edit,
                            text = "进入沉浸核对",
                            primary = false,
                            onClick = {
                                if (editableQuestions.isNotEmpty()) {
                                    reviewFilterName = ReviewFilter.ALL.name
                                    reviewIndex = reviewIndex.coerceIn(0, editableQuestions.lastIndex)
                                    reviewMode = true
                                }
                            }
                        )
                        ActionPillButton(
                            icon = Icons.Rounded.CheckCircle,
                            text = if (previewOnlyAnomaly) "显示全部题" else "仅看异常题",
                            primary = previewOnlyAnomaly,
                            onClick = {
                                val nextOnlyAnomaly = !previewOnlyAnomaly
                                previewOnlyAnomaly = nextOnlyAnomaly
                                statusText = if (nextOnlyAnomaly) {
                                    "快速预览已切换为仅显示异常题，共 ${anomalyQuestions.size} 题。"
                                } else {
                                    "快速预览已切换为全部题目。"
                                }
                                isStatusWarn = false
                            }
                        )
                        ActionPillButton(
                            icon = Icons.Rounded.Description,
                            text = "看缺解析 $missingAnalysisCount",
                            primary = false,
                            enabled = missingAnalysisCount > 0,
                            onClick = {
                                reviewFilterName = ReviewFilter.MISSING_ANALYSIS.name
                                firstMatchingQuestionIndex(
                                    questions = editableQuestions,
                                    warnings = warnings,
                                    aiSuggestions = aiReviewSuggestions,
                                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                                    filter = ReviewFilter.MISSING_ANALYSIS
                                )?.let { reviewIndex = it }
                                reviewMode = true
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "AI 辅助",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    if (bankSelection != null) {
                        Text("多题库可按题核对或补解析。为保留题目归属，整库重构已停用。", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        ActionPillButton(
                            icon = Icons.Rounded.AutoAwesome,
                            text = if (statusText.startsWith("AI 重构失败")) "重试整理" else if (rawText.length + (if (useDualImport) answerText.length else 0) >
                                QuizRepository.aiRefactorMaxChars) "分段整理" else "AI 重构",
                            textMaxLines = 2,
                            primary = QuizRepository.isAiConfigured() && QuizRepository.aiRefactorEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (QuizRepository.isAiConfigured() && QuizRepository.aiRefactorEnabled) 1f else ShirohaDimens.DisabledAlpha),
                            fillWidthContent = true,
                            enabled = rawText.isNotBlank() && !isImportBusy && bankSelection == null,
                            onClick = {
                                if (!QuizRepository.isAiConfigured()) {
                                    showAiConfigPrompt = true
                                    statusText = "AI 重构：请先在个人偏好 → AI 设置中配置接口。"
                                    isStatusWarn = true
                                    return@ActionPillButton
                                }
                                if (!QuizRepository.aiRefactorEnabled) {
                                    statusText = "AI 重构未启用，请先在个人偏好 → AI 设置中开启。"
                                    isStatusWarn = true
                                    return@ActionPillButton
                                }
                                val sourceText = rawText.trim()
                                val answerSourceText = if (useDualImport) answerText.trim() else ""
                                if (sourceText.isBlank()) {
                                    statusText = "AI 重构需要原始文本，请先导入或粘贴题库文本。"
                                    isStatusWarn = true
                                    return@ActionPillButton
                                }
                                val sourceLength = sourceText.length + answerSourceText.length
                                val limit = QuizRepository.aiRefactorMaxChars
                                val endpoint = QuizRepository.aiApiBaseUrl
                                val key = QuizRepository.aiApiKey
                                val model = QuizRepository.aiModelName
                                val timeout = QuizRepository.aiTimeoutSeconds
                                val prompts = QuizRepository.aiInstructions
                                val original = editableQuestions
                                val rawSnapshot = rawText
                                val answerSnapshot = answerText
                                val warningTexts = displayResult.warnings.map { warning ->
                                    val numberText = warning.questionNumber?.takeIf { it.isNotBlank() }?.let { "题号$it：" }.orEmpty()
                                    "${warning.level.name}：$numberText${warning.message}"
                                }.distinct().take(120)
                                val beforeCount = editableQuestions.size
                                aiBatchState = null
                                statusText = "AI 重构中：优先生成结构化题目 JSON；结构化校验失败时自动退回标准文本重解析。"
                                isStatusWarn = false
                                isImportBusy = true
                                busyText = "正在检查题目边界……"
                                refactorJob = importScope.launch {
                                    runCatching {
                                        val plan = if (sourceLength > limit) withContext(Dispatchers.Default) {
                                            RefactorSegments.plan(sourceText, answerSourceText, limit)
                                        } else null
                                        if (plan != null) {
                                            val decision = CompletableDeferred<Boolean>()
                                            consentMessage = "题目和答案共 $sourceLength 字，超过单次 $limit 字。将向 $model 依次发送 ${plan.size} 段题目，独立答案在本地匹配。分段与重试可能增加费用。结果仅更新预览。"
                                            consent = decision
                                            val accepted = decision.await()
                                            consent = null
                                            if (!accepted) throw CancellationException()
                                        }
                                        withContext(Dispatchers.IO) {
                                            suspend fun request(part: String): AiRefactorResult =
                                                suspendCancellableCoroutine { continuation ->
                                                    val activeCall = java.util.concurrent.atomic.AtomicReference<okhttp3.Call>()
                                                    continuation.invokeOnCancellation { activeCall.get()?.cancel() }
                                                    continuation.resumeWith(runCatching {
                                                        ShirohaAiClient.refactorQuestions(
                                                            apiBaseUrl = endpoint, apiKey = key, modelName = model,
                                                            rawText = part, answerText = if (plan == null) answerSourceText else "",
                                                            currentQuestions = if (plan == null) original else emptyList(),
                                                            warnings = if (plan == null) warningTexts else emptyList(),
                                                            timeoutSeconds = timeout, prompts = prompts,
                                                            onCall = { call ->
                                                                activeCall.set(call)
                                                                if (!continuation.isActive) {
                                                                    call.cancel()
                                                                    throw CancellationException()
                                                                }
                                                            }
                                                        )
                                                    })
                                                }
                                            if (plan == null) busyText = "AI 重构中……"
                                            val refactorResult = if (plan == null) request(sourceText) else
                                                plan.run({ index, total, count ->
                                                    busyText = "AI 重构第 $index / $total 段 · 已识别 $count 题"
                                                }, ::request)
                                            val cleanedText = refactorResult.cleanedText.orEmpty().trim()
                                            val cleanedAnswerText = refactorResult.cleanedAnswerText.orEmpty().trim()
                                            val reparsedResult = if (cleanedText.isNotBlank()) {
                                                val parsed = if (cleanedAnswerText.isNotBlank()) {
                                                    QuizImportParser.parseDualText(cleanedText, cleanedAnswerText)
                                                } else {
                                                    QuizImportParser.parseStandardText(cleanedText)
                                                }
                                                val allImages = if (useDualImport) importedImages + answerImportedImages else importedImages
                                                if (allImages.isNotEmpty()) {
                                                    QuestionImageBinder.attach(parsed, allImages)
                                                } else {
                                                    parsed
                                                }
                                            } else {
                                                null
                                            }
                                            AiRefactorApplyResult(refactorResult = refactorResult, reparsedResult = reparsedResult)
                                        }
                                    }.onSuccess { applyResult ->
                                        if (rawSnapshot != rawText || answerSnapshot != answerText || original !== editableQuestions) {
                                            statusText = "原文或预览已更改，已丢弃本次整理结果。"
                                            isStatusWarn = true
                                            return@onSuccess
                                        }
                                        val refactorResult = applyResult.refactorResult
                                        val reparsedResult = applyResult.reparsedResult
                                        val directQuestions = refactorResult.questions
                                        val refactorNotes = (
                                            refactorResult.notes +
                                                refactorResult.structuredValidationIssues.map { "结构化校验：$it" }
                                            ).distinct()

                                        if (refactorResult.structuredUsable && directQuestions.isNotEmpty()) {
                                            val countNote = if (beforeCount > 0 && directQuestions.size != beforeCount) {
                                                listOf("结构化重构题数由 $beforeCount 题变为 ${directQuestions.size} 题，请重点核对是否存在合并、漏题或原解析碎片。")
                                            } else {
                                                emptyList()
                                            }
                                            val directBaseResult = displayResult.copy(
                                                questions = directQuestions,
                                                strategyName = "${displayResult.strategyName} + AI结构化重构",
                                                warnings = emptyList(),
                                                diagnostics = displayResult.diagnostics.copy(
                                                    blockCount = directQuestions.size,
                                                    answeredCount = directQuestions.count { it.answer.isNotEmpty() || it.blankAnswers.any { group -> group.isNotEmpty() } },
                                                    candidateCount = directQuestions.size,
                                                    notes = (
                                                        displayResult.diagnostics.notes +
                                                            "AI重构：优先采用结构化 JSON，由 $beforeCount 题重整为 ${directQuestions.size} 题。" +
                                                            refactorNotes +
                                                            countNote
                                                        ).distinct()
                                                )
                                            )
                                            val allImages = if (useDualImport) importedImages + answerImportedImages else importedImages
                                            val directBoundResult = if (allImages.isNotEmpty()) {
                                                QuestionImageBinder.attach(directBaseResult, allImages)
                                            } else {
                                                directBaseResult
                                            }
                                            val refactoredQuestions = directBoundResult.questions
                                            val nextWarnings = refreshImportWarningsForQuestions(
                                                aiRefactorImportWarnings(
                                                    refactorNotes + countNote,
                                                    "AI重构已采用结构化题目 JSON，并通过基础结构校验。请人工确认题量、题干、选项、答案和解析后再保存。"
                                                ) + directBoundResult.warnings,
                                                refactoredQuestions
                                            )
                                            val nextResult = directBoundResult.copy(
                                                warnings = nextWarnings
                                            )
                                            importResult = nextResult
                                            editableQuestions = refactoredQuestions
                                            reviewIndex = 0
                                            reviewFilterName = ReviewFilter.ALL.name
                                            previewOnlyAnomaly = false
                                            aiReviewedQuestionIds = emptyList()
                                            aiAnalyzedQuestionIds = emptyList()
                                            aiAnalysisAppliedQuestionIds = emptyList()
                                            aiReviewSuggestions = emptyList()
                                            statusText = if (sourceLength > limit) "AI 重构完成。${refactorNotes.firstOrNull().orEmpty()} 请核对题数和答案后保存。" else "AI 重构完成：已采用结构化 JSON，由 $beforeCount 题得到 ${refactoredQuestions.size} 题；未再次经过题块切割。请先人工核对，再继续 AI 核对或 AI 补解析。"
                                            isStatusWarn = nextWarnings.isNotEmpty()
                                        } else if (reparsedResult != null && reparsedResult.questions.isNotEmpty()) {
                                            val refactoredQuestions = reparsedResult.questions
                                            val fallbackLabel = if (refactorResult.usedCleanTextFallback) {
                                                "结构化 JSON 校验失败后已自动使用 clean_text 兜底，并重新本地解析。"
                                            } else {
                                                "AI 返回 clean_text，已重新本地解析。"
                                            }
                                            val nextWarnings = refreshImportWarningsForQuestions(
                                                aiRefactorImportWarnings(
                                                    refactorNotes,
                                                    "$fallbackLabel 请人工确认题量、题干、选项、答案和解析后再保存。"
                                                ) + reparsedResult.warnings,
                                                refactoredQuestions
                                            )
                                            val nextResult = reparsedResult.copy(
                                                strategyName = "AI文本兜底重解析 + ${reparsedResult.strategyName}",
                                                warnings = nextWarnings,
                                                diagnostics = reparsedResult.diagnostics.copy(
                                                    notes = (
                                                        reparsedResult.diagnostics.notes +
                                                            "AI重构：结构化结果未直接采用，已走 clean_text 兜底，由 $beforeCount 题解析为 ${refactoredQuestions.size} 题。" +
                                                            refactorNotes
                                                        ).distinct()
                                                )
                                            )
                                            importResult = nextResult
                                            editableQuestions = refactoredQuestions
                                            reviewIndex = 0
                                            reviewFilterName = ReviewFilter.ALL.name
                                            previewOnlyAnomaly = false
                                            aiReviewedQuestionIds = emptyList()
                                            aiAnalyzedQuestionIds = emptyList()
                                            aiAnalysisAppliedQuestionIds = emptyList()
                                            aiReviewSuggestions = emptyList()
                                            statusText = "AI 重构完成：结构化结果不可直接采用，已自动退回标准文本重解析，由 $beforeCount 题得到 ${refactoredQuestions.size} 题。请先人工核对。"
                                            isStatusWarn = true
                                        } else if (reparsedResult != null) {
                                            statusText = "AI 重构已退回标准文本，但本地重解析仍未得到可用题目，当前待核对结果未改动。"
                                            isStatusWarn = true
                                        } else {
                                            statusText = "AI 重构没有得到通过校验的结构化题目或可用文本兜底，当前待核对结果未改动。"
                                            isStatusWarn = true
                                        }
                                    }.onFailure { error ->
                                        statusText = if (error is CancellationException) "AI 重构已取消，原预览已保留。"
                                            else "AI 重构失败：" + (error.message ?: "请检查接口配置")
                                                .removePrefix("AI 接口请求失败：").trimEnd('。') + "。原预览已保留。"
                                        isStatusWarn = true
                                    }
                                    consent = null
                                    refactorJob = null
                                    isImportBusy = false
                                    busyText = ""
                                }
                            }
                        )
                        ActionPillButton(
                            icon = Icons.Rounded.AutoAwesome,
                            text = "AI 核对",
                            primary = QuizRepository.isAiConfigured() && QuizRepository.aiReviewEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (QuizRepository.isAiConfigured() && QuizRepository.aiReviewEnabled) 1f else ShirohaDimens.DisabledAlpha),
                            fillWidthContent = true,
                            enabled = editableQuestions.isNotEmpty() && !isImportBusy,
                            onClick = { openAiTaskSheet(AiImportTaskMode.REVIEW) }
                        )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        ActionPillButton(
                            icon = Icons.Rounded.AutoAwesome,
                            text = "AI 补解析",
                            primary = QuizRepository.isAiConfigured() && QuizRepository.aiAnalysisEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (QuizRepository.isAiConfigured() && QuizRepository.aiAnalysisEnabled) 1f else ShirohaDimens.DisabledAlpha),
                            fillWidthContent = true,
                            enabled = editableQuestions.isNotEmpty() && !isImportBusy,
                            onClick = { openAiTaskSheet(AiImportTaskMode.ANALYSIS) }
                        )

                        ActionPillButton(
                            icon = Icons.Rounded.CheckCircle,
                            text = "看AI建议 $aiSuggestionCount",
                            primary = aiSuggestionCount > 0,
                            modifier = Modifier.weight(1f),
                            fillWidthContent = true,
                            enabled = aiSuggestionCount > 0,
                            onClick = {
                                reviewFilterName = ReviewFilter.AI_SUGGESTION.name
                                firstMatchingQuestionIndex(
                                    questions = editableQuestions,
                                    warnings = warnings,
                                    aiSuggestions = aiReviewSuggestions,
                                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                                    filter = ReviewFilter.AI_SUGGESTION
                                )?.let { reviewIndex = it }
                                reviewMode = true
                            }
                        )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        ActionPillButton(
                            icon = Icons.Rounded.CheckCircle,
                            text = "看可采纳 $aiApplicableCount",
                            primary = aiApplicableCount > 0,
                            enabled = aiApplicableCount > 0,
                            onClick = {
                                reviewFilterName = ReviewFilter.AI_APPLICABLE.name
                                firstMatchingQuestionIndex(
                                    questions = editableQuestions,
                                    warnings = warnings,
                                    aiSuggestions = aiReviewSuggestions,
                                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                                    filter = ReviewFilter.AI_APPLICABLE
                                )?.let { reviewIndex = it }
                                reviewMode = true
                            }
                        )
                        ActionPillButton(
                            icon = Icons.Rounded.Description,
                            text = "看AI补解析 $aiAnalysisAppliedCount",
                            primary = aiAnalysisAppliedCount > 0,
                            enabled = aiAnalysisAppliedCount > 0,
                            onClick = {
                                reviewFilterName = ReviewFilter.AI_ANALYZED.name
                                firstMatchingQuestionIndex(
                                    questions = editableQuestions,
                                    warnings = warnings,
                                    aiSuggestions = aiReviewSuggestions,
                                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                                    filter = ReviewFilter.AI_ANALYZED
                                )?.let { reviewIndex = it }
                                reviewMode = true
                            }
                        )
                        }
                    }
                    aiBatchState?.let { state ->
                        Spacer(Modifier.height(10.dp))
                        AiImportBatchProgressCard(
                            state = state,
                            onStop = {
                                aiStopRequested = true
                                aiBatchState = aiBatchState?.copy(
                                    status = AiImportBatchStatus.STOPPING,
                                    message = "当前批次完成后停止，不再发送下一批。"
                                )
                            },
                            onContinue = {
                                if (state.status == AiImportBatchStatus.COMPLETED) {
                                    openAiTaskSheet(state.mode)
                                } else {
                                    continueAiBatch(state)
                                }
                            }
                        )
                    }
                    val aiStatusText = statusText.takeIf {
                        aiBatchState == null && shouldShowAiStatusInImport(it)
                    }
                    if (aiStatusText != null) {
                        Spacer(Modifier.height(10.dp))
                        NoticeCard(aiStatusText, warning = isStatusWarn)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "确认写入",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    val selection = bankSelection
                    if (selection != null) {
                        BankImportPanel(selection, questionsToSave, ::changeBankSelection) { planned ->
                            if (bankSelection !== selection || isImportBusy) return@BankImportPanel
                            isImportBusy = true
                            busyText = "正在保存选中的题库……"
                            importScope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) { QuizRepository.importSelectedBanks(context, planned) }
                                }
                                isImportBusy = false
                                busyText = ""
                                result.onSuccess { onImportSaved() }.onFailure {
                                    statusText = it.message ?: "保存失败，预览已保留。"
                                    isStatusWarn = true
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionPillButton(
                                icon = Icons.Rounded.Save,
                                text = "新建题库",
                                primary = saveMode == ImportSaveMode.NEW_BANK.name,
                                onClick = { saveMode = ImportSaveMode.NEW_BANK.name }
                            )
                            ActionPillButton(
                                icon = Icons.Rounded.Add,
                                text = "追加题目",
                                primary = saveMode == ImportSaveMode.APPEND_TO_BANK.name,
                                onClick = {
                                    saveMode = ImportSaveMode.APPEND_TO_BANK.name
                                    if (appendTargetBankId == null) {
                                        appendTargetBankId = QuizRepository.activeBank()?.id ?: QuizRepository.banks.firstOrNull()?.id
                                    }
                                }
                            )
                            ActionPillButton(
                                icon = Icons.Rounded.Refresh,
                                text = "更新题库",
                                primary = saveMode == ImportSaveMode.OVERWRITE_BANK.name,
                                onClick = { saveMode = ImportSaveMode.OVERWRITE_BANK.name }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        if (saveMode == ImportSaveMode.OVERWRITE_BANK.name) {
                            OverwriteBankImportPanel(
                                questions = questionsToSave,
                                chapters = chaptersToSave,
                                onBankImported = {
                                    if (ocrImportActive) DocumentRecognitionManager.onQuestionBankImportSaved()
                                },
                                onFinished = onImportSaved
                            )
                        } else if (saveMode == ImportSaveMode.NEW_BANK.name) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = newBankName,
                                    onValueChange = { newBankName = it },
                                    label = { Text("二级题库名") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val bankGroups = QuizRepository.banks.map { it.groupName.trim() }
                                val isNewGroup = newBankGroupName != DEFAULT_BANK_GROUP_NAME && newBankGroupName !in bankGroups
                                SelectionField("一级分组", newBankGroupName, detail = "新分组".takeIf { isNewGroup }) {
                                    showNewBankGroupPicker = true
                                }
                                if (showNewBankGroupPicker) {
                                    ImportGroupPicker(
                                        currentGroup = newBankGroupName,
                                        bankGroups = bankGroups,
                                        onDismiss = { showNewBankGroupPicker = false },
                                        onApply = { group ->
                                            newBankGroupName = group
                                            showNewBankGroupPicker = false
                                        }
                                    )
                                }
                                ActionPillButton(
                                    icon = Icons.Rounded.Save,
                                    text = "保存新题库",
                                    primary = true,
                                    onClick = {
                                        val cleanGroupName = newBankGroupName.trim().ifBlank { DEFAULT_BANK_GROUP_NAME }
                                        val bankName = newBankName.trim().ifBlank { defaultImportBankName(selectedFileName) }
                                        try {
                                            QuizRepository.importBank(context, bankName, questionsToSave, cleanGroupName, chaptersToSave)
                                        } catch (failure: java.io.IOException) {
                                            statusText = "图片导入失败：" + failure.message
                                            isStatusWarn = true
                                            return@ActionPillButton
                                        }
                                        statusText = "已新建题库：$cleanGroupName / $bankName，共 ${editableQuestions.size} 题。"
                                        isStatusWarn = false
                                        if (ocrImportActive) DocumentRecognitionManager.onQuestionBankImportSaved()
                                        onImportSaved()
                                    }
                                )
                            }
                        } else {
                            val appendTargetBank = QuizRepository.banks.firstOrNull { it.id == appendTargetBankId }
                                ?: QuizRepository.activeBank()
                                ?: QuizRepository.banks.firstOrNull()
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                NoticeCard("追加导入会保留旧题并添加新题；本版不会自动去重，也不会替换原题库。", warning = false)
                                if (QuizRepository.banks.isEmpty()) {
                                    NoticeCard("当前没有可追加的旧题库，请先保存为新题库。", warning = true)
                                } else {
                                    Text(
                                        text = "选择目标题库",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        QuizRepository.banks.forEach { bank ->
                                            val selected = bank.id == appendTargetBank?.id
                                            ActionPillButton(
                                                icon = Icons.Rounded.Done,
                                                text = bankDisplayPath(bank.groupName, bank.name),
                                                primary = selected,
                                                onClick = { appendTargetBankId = bank.id }
                                            )
                                        }
                                    }
                                    ActionPillButton(
                                        icon = Icons.Rounded.Add,
                                        text = "追加到选中题库",
                                        primary = true,
                                        enabled = appendTargetBank != null,
                                        onClick = {
                                            val target = appendTargetBank ?: return@ActionPillButton
                                            val oldCount = target.questions.size
                                        val success = try {
                                            QuizRepository.appendQuestionsToBank(context, target.id, questionsToSave, chaptersToSave)
                                        } catch (failure: java.io.IOException) {
                                            statusText = "图片导入失败：" + failure.message
                                            isStatusWarn = true
                                            return@ActionPillButton
                                        }
                                            statusText = if (success) {
                                                "已追加到：${bankDisplayPath(target.groupName, target.name)}，新增 ${editableQuestions.size} 题，当前共 ${oldCount + editableQuestions.size} 题。"
                                            } else {
                                                "追加失败：没有找到目标题库。"
                                            }
                                            isStatusWarn = !success
                                            if (success) {
                                                if (ocrImportActive) DocumentRecognitionManager.onQuestionBankImportSaved()
                                                onImportSaved()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                NativeImportPreview(
                    questions = previewQuestions,
                    sources = bankSelection,
                    totalQuestionCount = editableQuestions.size,
                    onlyShowAnomaly = previewOnlyAnomaly,
                    aiSuggestions = aiReviewSuggestions,
                    aiReviewedQuestionIds = aiReviewedQuestionIds,
                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
                )
            }

            if (importResult == null && rawText.isNotBlank()) {
                LoadingIllustration(
                    text = "准备好以后，点击“开始解析”。",
                    imageRes = R.drawable.illus_loading_state_webp
                )
            }
        }
    }

    val aiTaskSheetMode = aiTaskSheetModeName?.let { name: String ->
        runCatching { AiImportTaskMode.valueOf(name) }.getOrNull()
    }
    if (aiTaskSheetMode != null) {
        val selectedScope = runCatching { AiImportScope.valueOf(aiTaskScopeName) }
            .getOrDefault(AiImportScope.CURRENT_FILTER)
        val currentFilter = if (previewOnlyAnomaly) ReviewFilter.ANOMALY else reviewFilterFromName(reviewFilterName)
        val currentWarnings = importResult?.warnings.orEmpty()
        val processedIds = when (aiTaskSheetMode) {
            AiImportTaskMode.REVIEW -> aiReviewedQuestionIds.toSet()
            AiImportTaskMode.ANALYSIS -> aiAnalyzedQuestionIds.toSet()
        }
        fun eligibleFor(scope: AiImportScope): List<Question> {
            val scoped = aiImportScopeQuestions(
                mode = aiTaskSheetMode,
                scope = scope,
                questions = editableQuestions,
                warnings = currentWarnings,
                currentFilter = currentFilter,
                currentIndex = reviewIndex,
                customStart = aiTaskRangeStart,
                customEnd = aiTaskRangeEnd,
                aiSuggestions = aiReviewSuggestions,
                aiReviewedQuestionIds = aiReviewedQuestionIds,
                aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
            )
            return if (aiTaskSkipProcessed) scoped.filterNot { it.id in processedIds } else scoped
        }
        val scopeCounts = AiImportScope.values().associateWith { scope -> eligibleFor(scope).size }
        val selectedEligibleQuestions = eligibleFor(selectedScope)
        val requestedTotal = when (aiTaskTotalChoice) {
            10, 20, 50 -> aiTaskTotalChoice
            else -> aiTaskCustomTotal
        }.coerceAtLeast(1)
        val plannedCount = requestedTotal.coerceAtMost(selectedEligibleQuestions.size)
        val batchSize = aiImportBatchSize(aiTaskSheetMode)
        val estimatedBatches = if (plannedCount == 0) 0 else (plannedCount + batchSize - 1) / batchSize
        val currentFilterLabel = reviewFilterLabel(currentFilter)
        val selectedScopeLabel = aiImportScopeLabel(
            mode = aiTaskSheetMode,
            scope = selectedScope,
            currentFilterLabel = currentFilterLabel,
            customStart = aiTaskRangeStart,
            customEnd = aiTaskRangeEnd
        )

        AiImportRangeSheet(
            mode = aiTaskSheetMode,
            selectedScope = selectedScope,
            scopeCounts = scopeCounts,
            currentFilterLabel = currentFilterLabel,
            customRangeStart = aiTaskRangeStart,
            customRangeEnd = aiTaskRangeEnd,
            skipProcessed = aiTaskSkipProcessed,
            totalChoice = aiTaskTotalChoice,
            customTotal = aiTaskCustomTotal,
            eligibleCount = selectedEligibleQuestions.size,
            plannedCount = plannedCount,
            estimatedBatches = estimatedBatches,
            batchSize = batchSize,
            onScopeChange = { scope ->
                if (scope == AiImportScope.CUSTOM_RANGE) {
                    aiRangeStartInput = aiTaskRangeStart.toString()
                    aiRangeEndInput = aiTaskRangeEnd.toString()
                    aiDialogError = null
                    showAiCustomRangeDialog = true
                } else {
                    aiTaskScopeName = scope.name
                }
            },
            onSkipProcessedChange = { aiTaskSkipProcessed = it },
            onTotalChoiceChange = { choice ->
                if (choice == AI_CUSTOM_TOTAL_CHOICE) {
                    aiCustomTotalInput = aiTaskCustomTotal.coerceAtMost(selectedEligibleQuestions.size.coerceAtLeast(1)).toString()
                    aiDialogError = null
                    showAiCustomTotalDialog = true
                } else {
                    aiTaskTotalChoice = choice
                }
            },
            onDismiss = { aiTaskSheetModeName = null },
            onStart = {
                if (plannedCount > 0) {
                    val plannedQuestions = selectedEligibleQuestions.take(plannedCount)
                    aiTaskSheetModeName = null
                    launchAiBatch(
                        mode = aiTaskSheetMode,
                        targetQuestions = plannedQuestions,
                        scopeLabel = selectedScopeLabel
                    )
                }
            }
        )
    }

    if (showAiCustomTotalDialog) {
        val mode = aiTaskSheetMode
        val selectedScope = runCatching { AiImportScope.valueOf(aiTaskScopeName) }
            .getOrDefault(AiImportScope.CURRENT_FILTER)
        val currentFilter = if (previewOnlyAnomaly) ReviewFilter.ANOMALY else reviewFilterFromName(reviewFilterName)
        val currentWarnings = importResult?.warnings.orEmpty()
        val processedIds = when (mode) {
            AiImportTaskMode.REVIEW -> aiReviewedQuestionIds.toSet()
            AiImportTaskMode.ANALYSIS -> aiAnalyzedQuestionIds.toSet()
            null -> emptySet()
        }
        val maxCount = if (mode == null) 0 else {
            aiImportScopeQuestions(
                mode = mode,
                scope = selectedScope,
                questions = editableQuestions,
                warnings = currentWarnings,
                currentFilter = currentFilter,
                currentIndex = reviewIndex,
                customStart = aiTaskRangeStart,
                customEnd = aiTaskRangeEnd,
                aiSuggestions = aiReviewSuggestions,
                aiReviewedQuestionIds = aiReviewedQuestionIds,
                aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
            ).let { questions: List<Question> ->
                if (aiTaskSkipProcessed) questions.count { question: Question -> question.id !in processedIds } else questions.size
            }
        }
        AiNumberInputDialog(
            title = "自定义处理数量",
            message = "本次处理多少题？当前范围内可处理 $maxCount 题。",
            value = aiCustomTotalInput,
            label = "处理题数",
            error = aiDialogError,
            onValueChange = {
                aiCustomTotalInput = it.filter { ch -> ch.isDigit() }.take(6)
                aiDialogError = null
            },
            onDismiss = {
                showAiCustomTotalDialog = false
                aiDialogError = null
            },
            onConfirm = {
                val value = aiCustomTotalInput.toIntOrNull()
                when {
                    maxCount <= 0 -> aiDialogError = "当前范围没有可处理题目。"
                    value == null || value < 1 -> aiDialogError = "请输入不少于1的整数。"
                    value > maxCount -> aiDialogError = "不能超过当前可处理的 $maxCount 题。"
                    else -> {
                        aiTaskCustomTotal = value
                        aiTaskTotalChoice = AI_CUSTOM_TOTAL_CHOICE
                        showAiCustomTotalDialog = false
                        aiDialogError = null
                    }
                }
            }
        )
    }

    if (showAiCustomRangeDialog) {
        AiRangeInputDialog(
            startValue = aiRangeStartInput,
            endValue = aiRangeEndInput,
            maxQuestionCount = editableQuestions.size,
            error = aiDialogError,
            onStartValueChange = {
                aiRangeStartInput = it.filter { ch -> ch.isDigit() }.take(6)
                aiDialogError = null
            },
            onEndValueChange = {
                aiRangeEndInput = it.filter { ch -> ch.isDigit() }.take(6)
                aiDialogError = null
            },
            onDismiss = {
                showAiCustomRangeDialog = false
                aiDialogError = null
            },
            onConfirm = {
                val start = aiRangeStartInput.toIntOrNull()
                val end = aiRangeEndInput.toIntOrNull()
                when {
                    editableQuestions.isEmpty() -> aiDialogError = "当前没有可选择的题目。"
                    start == null || end == null -> aiDialogError = "请输入完整的起始题和结束题。"
                    start !in 1..editableQuestions.size || end !in 1..editableQuestions.size -> {
                        aiDialogError = "范围必须在1～${editableQuestions.size}之间。"
                    }
                    start > end -> aiDialogError = "起始题不能大于结束题。"
                    else -> {
                        aiTaskRangeStart = start
                        aiTaskRangeEnd = end
                        aiTaskScopeName = AiImportScope.CUSTOM_RANGE.name
                        showAiCustomRangeDialog = false
                        aiDialogError = null
                    }
                }
            }
        )
    }

    if (showAiConfigPrompt) {
        AlertDialog(
            onDismissRequest = { showAiConfigPrompt = false },
            title = { Text("需要配置 AI 接口") },
            text = { Text("请先在 我的 → AI 设置 中配置接口。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAiConfigPrompt = false
                        onOpenPreference()
                    }
                ) {
                    Text("去配置")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiConfigPrompt = false }) {
                    Text("稍后再说")
                }
            }
        )
    }
}

private const val LARGE_TEXT_PREVIEW_THRESHOLD = 5000
private const val AI_WARNING_ID_MARKER = "__AI_QID__="
private const val IMPORT_WARNING_ID_MARKER = "__IMPORT_QID__="
private const val LARGE_TEXT_PREVIEW_CHARS = 1200
private const val IMPORT_FILE_WARN_BYTES = 30L * 1024L * 1024L
private const val IMPORT_FILE_BLOCK_BYTES = MAX_IMPORT_BYTES
private const val AI_CUSTOM_TOTAL_CHOICE = -1

private enum class AiImportTaskMode(val displayName: String) {
    REVIEW("AI 核对"),
    ANALYSIS("AI 补解析")
}

private enum class AiImportScope {
    CURRENT_FILTER,
    CURRENT_QUESTION,
    ANOMALY,
    ALL,
    CUSTOM_RANGE
}

private enum class AiImportBatchStatus {
    RUNNING,
    STOPPING,
    STOPPED,
    COMPLETED,
    FAILED
}

private data class AiImportBatchState(
    val mode: AiImportTaskMode,
    val scopeLabel: String,
    val status: AiImportBatchStatus,
    val total: Int,
    val completed: Int,
    val generated: Int,
    val missing: Int,
    val currentBatch: Int,
    val totalBatches: Int,
    val failedBatches: Int,
    val elapsedSeconds: Int,
    val pendingQuestionIds: List<String>,
    val message: String
)

private sealed interface AiImportBatchResponse {
    data class Review(val suggestions: List<AiReviewSuggestion>) : AiImportBatchResponse
    data class Analysis(val suggestions: List<AiAnalysisSuggestion>) : AiImportBatchResponse
}

private fun aiImportBatchSize(mode: AiImportTaskMode): Int {
    val configuredSize = QuizRepository.aiMaxQuestions.coerceIn(5, 100)
    return when (mode) {
        AiImportTaskMode.REVIEW -> configuredSize
        AiImportTaskMode.ANALYSIS -> configuredSize.coerceAtMost(10)
    }
}

private fun aiImportScopeQuestions(
    mode: AiImportTaskMode,
    scope: AiImportScope,
    questions: List<Question>,
    warnings: List<ImportWarning>,
    currentFilter: ReviewFilter,
    currentIndex: Int,
    customStart: Int,
    customEnd: Int,
    aiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>
): List<Question> {
    val scopedQuestions = when (scope) {
        AiImportScope.CURRENT_FILTER -> questions.filter { question: Question ->
            questionMatchesFilter(
                question = question,
                warnings = warningsForQuestion(question, warnings),
                filter = currentFilter,
                aiSuggestions = aiSuggestionsForQuestion(question, aiSuggestions),
                aiReviewedQuestionIds = aiReviewedQuestionIds,
                aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
            )
        }
        AiImportScope.CURRENT_QUESTION -> questions.getOrNull(currentIndex)?.let { listOf(it) }.orEmpty()
        AiImportScope.ANOMALY -> questions.filter { question: Question ->
            hasReviewAnomaly(question, warningsForQuestion(question, warnings))
        }
        AiImportScope.ALL -> questions
        AiImportScope.CUSTOM_RANGE -> {
            if (questions.isEmpty() || customStart < 1 || customEnd < customStart) {
                emptyList()
            } else {
                val startIndex = (customStart - 1).coerceIn(0, questions.lastIndex)
                val endExclusive = customEnd.coerceIn(startIndex + 1, questions.size)
                questions.subList(startIndex, endExclusive)
            }
        }
    }
    return when (mode) {
        AiImportTaskMode.REVIEW -> scopedQuestions
        AiImportTaskMode.ANALYSIS -> scopedQuestions.filter(::shouldApplyAiAnalysis)
    }
}

private fun aiImportScopeLabel(
    mode: AiImportTaskMode,
    scope: AiImportScope,
    currentFilterLabel: String,
    customStart: Int,
    customEnd: Int
): String {
    return when (mode) {
        AiImportTaskMode.REVIEW -> when (scope) {
            AiImportScope.CURRENT_FILTER -> "当前筛选：$currentFilterLabel"
            AiImportScope.CURRENT_QUESTION -> "当前题"
            AiImportScope.ANOMALY -> "仅异常题"
            AiImportScope.ALL -> "全部题目"
            AiImportScope.CUSTOM_RANGE -> "第${customStart}～${customEnd}题"
        }
        AiImportTaskMode.ANALYSIS -> when (scope) {
            AiImportScope.CURRENT_FILTER -> "当前筛选中的缺/短解析题"
            AiImportScope.CURRENT_QUESTION -> "当前题"
            AiImportScope.ANOMALY -> "异常题中的缺/短解析题"
            AiImportScope.ALL -> "全部缺/短解析题"
            AiImportScope.CUSTOM_RANGE -> "第${customStart}～${customEnd}题中的缺/短解析题"
        }
    }
}

private fun aiImportScopeOptionLabel(
    mode: AiImportTaskMode,
    scope: AiImportScope
): String = when (mode) {
    AiImportTaskMode.REVIEW -> when (scope) {
        AiImportScope.CURRENT_FILTER -> "当前筛选结果"
        AiImportScope.CURRENT_QUESTION -> "当前题"
        AiImportScope.ANOMALY -> "仅异常题"
        AiImportScope.ALL -> "全部题目"
        AiImportScope.CUSTOM_RANGE -> "自定义范围"
    }
    AiImportTaskMode.ANALYSIS -> when (scope) {
        AiImportScope.CURRENT_FILTER -> "当前筛选中的缺/短解析题"
        AiImportScope.CURRENT_QUESTION -> "当前题"
        AiImportScope.ANOMALY -> "异常题中的缺/短解析题"
        AiImportScope.ALL -> "全部缺/短解析题"
        AiImportScope.CUSTOM_RANGE -> "自定义范围内缺/短解析题"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiImportRangeSheet(
    mode: AiImportTaskMode,
    selectedScope: AiImportScope,
    scopeCounts: Map<AiImportScope, Int>,
    currentFilterLabel: String,
    customRangeStart: Int,
    customRangeEnd: Int,
    skipProcessed: Boolean,
    totalChoice: Int,
    customTotal: Int,
    eligibleCount: Int,
    plannedCount: Int,
    estimatedBatches: Int,
    batchSize: Int,
    onScopeChange: (AiImportScope) -> Unit,
    onSkipProcessedChange: (Boolean) -> Unit,
    onTotalChoiceChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onStart: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = ShirohaSpacing.Xl)
                .padding(bottom = ShirohaSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                text = mode.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "选择本次需要处理的题目",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "处理范围",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            AiImportScope.values().forEach { scope ->
                val subtitle = when (scope) {
                    AiImportScope.CURRENT_FILTER -> "当前筛选：$currentFilterLabel"
                    AiImportScope.CUSTOM_RANGE -> "按导入列表顺序：第${customRangeStart}～${customRangeEnd}题"
                    else -> null
                }
                AiImportScopeOptionRow(
                    label = aiImportScopeOptionLabel(
                        mode = mode,
                        scope = scope
                    ),
                    subtitle = subtitle,
                    count = scopeCounts[scope] ?: 0,
                    selected = selectedScope == scope,
                    onClick = { onScopeChange(scope) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == AiImportTaskMode.REVIEW) "跳过已经核对的题目" else "跳过已经尝试过的题目",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (mode == AiImportTaskMode.REVIEW) {
                            "关闭后可重新核对当前范围。"
                        } else {
                            "关闭后可重试仍缺少解析的题目。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = skipProcessed,
                    onCheckedChange = onSkipProcessedChange
                )
            }

            Text(
                text = "本次最多处理",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 20, 50, AI_CUSTOM_TOTAL_CHOICE).forEach { choice ->
                    val label = when {
                        choice == AI_CUSTOM_TOTAL_CHOICE && totalChoice == AI_CUSTOM_TOTAL_CHOICE -> "${customTotal}题"
                        choice == AI_CUSTOM_TOTAL_CHOICE -> "自定义"
                        else -> choice.toString()
                    }
                    AiImportTotalChoice(
                        label = label,
                        selected = totalChoice == choice,
                        modifier = Modifier.weight(1f),
                        onClick = { onTotalChoiceChange(choice) }
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(ShirohaRadius.Md),
                color = ShirohaColors.CardMuted,
                border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "当前可处理：$eligibleCount 题",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "预计本次处理：$plannedCount 题${if (plannedCount > 0) " · $estimatedBatches 批" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "每批最多 $batchSize 题，由软件自动分批。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (mode == AiImportTaskMode.ANALYSIS) {
                        Text(
                            text = "只处理缺少或过短的解析，不覆盖已有完整解析。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    modifier = Modifier.weight(0.35f),
                    onClick = onDismiss
                ) {
                    Text("取消")
                }
                ActionPillButton(
                    icon = Icons.Rounded.PlayArrow,
                    text = if (mode == AiImportTaskMode.REVIEW) "开始核对" else "开始补解析",
                    primary = true,
                    modifier = Modifier
                        .weight(0.65f)
                        .height(ShirohaDimens.ActionButtonMinHeight),
                    fillWidthContent = true,
                    enabled = plannedCount > 0,
                    onClick = onStart
                )
            }
        }
    }
}

@Composable
private fun AiImportScopeOptionRow(
    label: String,
    subtitle: String?,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .shirohaNoRippleClickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = "$count 题",
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AiImportTotalChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .shirohaNoRippleClickable(onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardWhite86,
        border = BorderStroke(
            ShirohaDimens.Hairline,
            if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AiImportBatchProgressCard(
    state: AiImportBatchState,
    onStop: () -> Unit,
    onContinue: () -> Unit
) {
    val progress = if (state.total <= 0) 0f else state.completed.toFloat() / state.total.toFloat()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        color = ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (state.status) {
                        AiImportBatchStatus.RUNNING -> "${state.mode.displayName}中"
                        AiImportBatchStatus.STOPPING -> "正在停止${state.mode.displayName}"
                        AiImportBatchStatus.STOPPED -> "${state.mode.displayName}已停止"
                        AiImportBatchStatus.COMPLETED -> "${state.mode.displayName}完成"
                        AiImportBatchStatus.FAILED -> "${state.mode.displayName}失败"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${state.completed}/${state.total}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = state.scopeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = progress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "当前批次 ${state.currentBatch}/${state.totalBatches} · 已用时 ${formatElapsedSeconds(state.elapsedSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = when (state.mode) {
                    AiImportTaskMode.REVIEW -> "生成建议 ${state.generated} 条${if (state.failedBatches > 0) " · 失败批次 ${state.failedBatches}" else ""}"
                    AiImportTaskMode.ANALYSIS -> "成功写入 ${state.generated} 题 · 未写入 ${state.missing} 题${if (state.failedBatches > 0) " · 失败批次 ${state.failedBatches}" else ""}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.status == AiImportBatchStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (state.status) {
                AiImportBatchStatus.RUNNING -> {
                    TextButton(onClick = onStop) {
                        Text("停止处理")
                    }
                }
                AiImportBatchStatus.STOPPING -> {
                    Text(
                        text = "当前请求完成后停止，已完成结果不会丢失。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                AiImportBatchStatus.STOPPED,
                AiImportBatchStatus.FAILED -> {
                    if (state.pendingQuestionIds.isNotEmpty()) {
                        ActionPillButton(
                            icon = Icons.Rounded.Refresh,
                            text = "继续处理",
                            primary = true,
                            onClick = onContinue
                        )
                    }
                }
                AiImportBatchStatus.COMPLETED -> {
                    ActionPillButton(
                        icon = Icons.Rounded.Refresh,
                        text = "继续处理",
                        primary = false,
                        onClick = onContinue
                    )
                }
            }
        }
    }
}

@Composable
private fun AiNumberInputDialog(
    title: String,
    message: String,
    value: String,
    label: String,
    error: String?,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    label = { Text(label) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    isError = error != null
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun AiRangeInputDialog(
    startValue: String,
    endValue: String,
    maxQuestionCount: Int,
    error: String?,
    onStartValueChange: (String) -> Unit,
    onEndValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义题目范围") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "按当前导入列表顺序计算，共 $maxQuestionCount 题。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startValue,
                        onValueChange = onStartValueChange,
                        label = { Text("起始题") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        isError = error != null
                    )
                    OutlinedTextField(
                        value = endValue,
                        onValueChange = onEndValueChange,
                        label = { Text("结束题") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        isError = error != null
                    )
                }
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private fun formatElapsedSeconds(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return if (minutes > 0) "${minutes}分${seconds}秒" else "${seconds}秒"
}

@Composable
private fun LargeImportTextPreview(
    text: String,
    label: String,
    showEditButton: Boolean = true,
    onEditFullText: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        color = ShirohaColors.CardWhite78,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (showEditButton) {
                    Spacer(Modifier.width(10.dp))
                    ActionPillButton(
                        icon = Icons.Rounded.Edit,
                        text = "编辑全文",
                        primary = false,
                        onClick = onEditFullText
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SelectionContainer {
                Text(
                    text = text.take(LARGE_TEXT_PREVIEW_CHARS).trimEnd() + if (text.length > LARGE_TEXT_PREVIEW_CHARS) "\n……" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FullImportTextEditorScreen(
    title: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onBack: () -> Unit
) {
    var showFindReplaceDialog by rememberSaveable { mutableStateOf(false) }
    var findText by rememberSaveable { mutableStateOf("") }
    var replaceText by rememberSaveable { mutableStateOf("") }
    var useRegexFind by rememberSaveable { mutableStateOf(false) }
    var findReplaceError by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
            Text(
                text = "Edit",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                EditorSaveButton(onClick = onBack)
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(ShirohaRadius.Lg),
            color = ShirohaColors.CardSoft,
            border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ShirohaSpacing.Xl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "全文编辑",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    ActionPillButton(
                        icon = Icons.Rounded.Search,
                        text = "查找",
                        primary = false,
                        onClick = { showFindReplaceDialog = true }
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    minLines = 16,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = { Text(placeholder) }
                )
            }
        }
    }

    if (showFindReplaceDialog) {
        AlertDialog(
            onDismissRequest = { showFindReplaceDialog = false },
            title = { Text("查找 / 替换") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text("查找内容") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text("替换内容（留空则删除）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (useRegexFind) "正则模式已开启" else "普通文本匹配",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            useRegexFind = !useRegexFind
                            findReplaceError = null
                        }) {
                            Text(if (useRegexFind) "关闭正则" else "使用正则")
                        }
                    }
                    Text(
                        text = if (useRegexFind) {
                            "会按正则表达式替换全部匹配内容；替换内容不填时，将直接删除匹配文本。"
                        } else {
                            "会替换全部匹配内容；替换内容不填时，将直接删除匹配文本。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    findReplaceError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = findText.isNotBlank(),
                    onClick = {
                        val updatedText = if (useRegexFind) {
                            runCatching { Regex(findText).replace(value, replaceText) }
                                .onFailure { error ->
                                    findReplaceError = "正则表达式无效：${error.message ?: "请检查语法"}"
                                }
                                .getOrNull()
                        } else {
                            value.replace(findText, replaceText)
                        }
                        if (updatedText != null) {
                            onValueChange(updatedText)
                            findReplaceError = null
                            showFindReplaceDialog = false
                        }
                    }
                ) {
                    Text(if (replaceText.isBlank()) "删除" else "全部替换")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFindReplaceDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun EditorSaveButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(ShirohaRadius.Pill)
    Surface(
        modifier = Modifier
            .height(38.dp)
            .shirohaNoRippleClickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.primary,
        border = BorderStroke(ShirohaDimens.Hairline, MaterialTheme.colorScheme.primary)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = ShirohaColors.TextOnBrand
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "保存更改",
                color = ShirohaColors.TextOnBrand,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImportModeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ActionPillButton(
        icon = icon,
        text = text,
        primary = selected,
        modifier = modifier,
        fillWidthContent = true,
        onClick = onClick
    )
}


@Composable
private fun ReviewTypeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .shirohaNoRippleClickable(onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(
            1.dp,
            if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft
        )
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun ReviewCompactButton(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .shirohaNoRippleClickable(onClick = onClick),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (primary) MaterialTheme.colorScheme.primary else ShirohaColors.CardWhite86,
        border = BorderStroke(ShirohaDimens.Hairline, if (primary) MaterialTheme.colorScheme.primary else ShirohaColors.LineStrong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (primary) ShirohaColors.TextOnBrand else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                color = if (primary) ShirohaColors.TextOnBrand else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeImportSummary(
    result: ImportResult,
    aiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>
) {
    val hardCount = result.warnings.count { it.level == WarningLevel.ERROR }
    val softCount = result.warnings.count { it.level == WarningLevel.WARNING }
    val answeredCount = result.questions.count { it.answer.isNotEmpty() }
    val imageQuestionCount = result.questions.count { it.images.isNotEmpty() || com.yiqiu.shirohaquiz.importer.model.OptionPictures.has(it.analysis) || it.options.any { o -> com.yiqiu.shirohaquiz.importer.model.OptionPictures.has(o.text) } }
    val missingAnalysisCount = result.questions.count(::shouldApplyAiAnalysis)
    val aiReviewedIdSet = aiReviewedQuestionIds.toSet()
    val aiAnalyzedIdSet = aiAnalyzedQuestionIds.toSet()
    val aiAnalysisAppliedIdSet = aiAnalysisAppliedQuestionIds.toSet()
    val aiReviewSuggestionCount = result.questions.count { question ->
        aiSuggestionsForQuestion(question, aiSuggestions).any(::isActionableAiSuggestion)
    }
    val aiApplicableCount = result.questions.count { question ->
        aiSuggestionsForQuestion(question, aiSuggestions).any(::canApplyAiSuggestion)
    }
    val aiNeedConfirmCount = result.questions.count { question ->
        aiSuggestionsForQuestion(question, aiSuggestions).any(::isNeedHumanReviewAiSuggestion)
    }
    val aiHardErrorCount = result.questions.count { question ->
        aiSuggestionsForQuestion(question, aiSuggestions).any(::isHardErrorAiSuggestion)
    }
    val aiReviewedCount = result.questions.count { it.id in aiReviewedIdSet }
    val aiAnalyzedCount = result.questions.count { it.id in aiAnalyzedIdSet }
    val aiAnalysisAppliedCount = result.questions.count { it.id in aiAnalysisAppliedIdSet }

    GlassCard {
        Text(
            text = "解析结果",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusChip("策略：${result.strategyName}", selected = true)
            StatusChip("识别题数：${result.questions.size}", selected = true)
            StatusChip("已识别答案：$answeredCount", selected = answeredCount == result.questions.size)
            if (imageQuestionCount > 0) StatusChip("图片题：$imageQuestionCount", selected = true)
            StatusChip("硬错误：$hardCount", selected = hardCount == 0)
            StatusChip("提示：$softCount", selected = softCount == 0)
            StatusChip("缺/短解析：$missingAnalysisCount", selected = missingAnalysisCount == 0)
            if (aiReviewedCount > 0) StatusChip("AI已核对：$aiReviewedCount", selected = true)
            if (aiReviewSuggestionCount > 0) StatusChip("AI建议：$aiReviewSuggestionCount", selected = true)
            if (aiApplicableCount > 0) StatusChip("可采纳：$aiApplicableCount", selected = true)
            if (aiNeedConfirmCount > 0) StatusChip("需确认：$aiNeedConfirmCount", selected = false)
            if (aiHardErrorCount > 0) StatusChip("AI硬错误：$aiHardErrorCount", selected = false)
            if (aiAnalyzedCount > 0) StatusChip("AI已尝试解析：$aiAnalyzedCount", selected = true)
            if (aiAnalysisAppliedCount > 0) StatusChip("AI已补解析：$aiAnalysisAppliedCount", selected = true)
        }
        if (result.warnings.isNotEmpty()) {
            val (globalWarnings, questionWarnings) = result.warnings.partition { warning ->
                result.questions.none { question -> warningBelongsToQuestion(warning, question) }
            }
            if (globalWarnings.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "全局提示",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                globalWarnings.forEach { warning ->
                    NoticeCard(
                        text = importWarningSummaryText(warning, result.questions),
                        warning = warning.level != WarningLevel.NORMAL
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (questionWarnings.isNotEmpty()) {
                Spacer(Modifier.height(if (globalWarnings.isEmpty()) 14.dp else 6.dp))
                Text(
                    text = "题目提示",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                questionWarnings.take(6).forEach { warning ->
                    NoticeCard(
                        text = importWarningSummaryText(warning, result.questions),
                        warning = warning.level != WarningLevel.NORMAL
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (questionWarnings.size > 6) {
                    Text(
                        text = "另有 ${questionWarnings.size - 6} 条题目提示，请在沉浸核对中查看对应题目。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (result.diagnostics.notes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "候选策略诊断",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            result.diagnostics.notes.take(4).forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun NativeImportPreview(
    questions: List<Question>,
    sources: BankImportSelection?,
    totalQuestionCount: Int,
    onlyShowAnomaly: Boolean,
    aiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>
) {
    GlassCard {
        Text(
            text = if (onlyShowAnomaly) "异常题预览" else if (sources != null) "已选题库预览" else "快速预览",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        if (questions.isEmpty()) {
            NoticeCard(
                text = if (onlyShowAnomaly) "当前没有可预览的异常题。" else "当前没有可预览的题目。",
                warning = false
            )
            return@GlassCard
        }
        questions.take(8).forEachIndexed { index, question ->
            val answerText = answerDisplayText(question)
            val hasFormula = BuildConfig.MATH_RENDERING_ENABLED &&
                remember(question.question) { LatexSegmenter.containsMath(question.question) }

            val sourceName = sources?.let { selection -> selection.owners[question.id]?.let { selection.sources[it].name } }
            val number = question.number.ifBlank { (index + 1).toString() }
            Text(
                text = listOfNotNull(sourceName, number + ". " + (if (question.isMatching) "B 型题" else typeLabel(question.type))).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            SelectionContainer {
                com.yiqiu.shirohaquiz.ui.components.QuestionCodeText(
                    text = question.question,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (hasFormula) {
                val clipboard = LocalClipboardManager.current
                TextButton(onClick = { clipboard.setText(AnnotatedString(question.question)) }) {
                    Text("复制题干")
                }
            }
            if (question.images.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                QuestionImagesBlock(question.images, maxPreviewHeight = 220.dp, showMeta = true)
            }
            if (question.options.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                com.yiqiu.shirohaquiz.ui.components.OptionPreviewList(question.options)
            }
            Spacer(Modifier.height(6.dp))
            MathText(
                text = if (question.type == QuestionType.SHORT) {
                    "答案：\n$answerText"
                } else {
                    "答案：$answerText"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val questionTags = importPreviewQuestionTags(
                question = question,
                aiSuggestions = aiSuggestionsForQuestion(question, aiSuggestions),
                aiReviewedQuestionIds = aiReviewedQuestionIds,
                aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
            )
            if (questionTags.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = questionTags,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (question.analysis.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                com.yiqiu.shirohaquiz.ui.components.OptionRichText(
                    text = "解析：${question.analysis}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    isAnalysis = true
                )
            }
            Spacer(Modifier.height(18.dp))
        }
        if (questions.size > 8) {
            NoticeCard("当前仅展示前 8 题用于快速预览，完整核对请进入沉浸核对。", warning = false)
        } else if (onlyShowAnomaly && questions.size < totalQuestionCount) {
            NoticeCard("当前仅预览异常题。点击上方“显示全部题”可恢复全部预览。", warning = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun NativeQuestionReviewScreen(
    questions: List<Question>,
    warnings: List<ImportWarning>,
    aiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>,
    filter: ReviewFilter,
    currentIndex: Int,
    focusFilterListTick: Int,
    onFilterChange: (ReviewFilter) -> Unit,
    onIndexChange: (Int) -> Unit,
    onQuestionChange: (Int, Question) -> Unit,
    onApplyAiSuggestion: (Int, AiReviewSuggestion) -> Unit,
    onDeleteQuestion: (Int) -> Unit,
    onEditQuestion: (Int, Boolean) -> Unit,
    onBack: () -> Unit
) {
    if (questions.isEmpty()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
        ) {
            ShirohaHeader(
                kicker = "Review",
                title = "沉浸核对",
                subtitle = "当前没有可核对的题目。"
            )
            ActionPillButton(
                icon = Icons.Rounded.ArrowBack,
                text = "返回导入页",
                primary = false,
                onClick = onBack
            )
        }
        return
    }

    val activeFilterCount = reviewFilterCount(
        questions = questions,
        warnings = warnings,
        aiSuggestions = aiSuggestions,
        aiReviewedQuestionIds = aiReviewedQuestionIds,
        aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
        aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
        filter = filter
    )
    val activeFilter = if (filter != ReviewFilter.ALL && activeFilterCount <= 0) ReviewFilter.ALL else filter
    val allIndices = questions.indices.toList()
    val filteredIndices = questions.indices.filter { index ->
        val candidate = questions[index]
        questionMatchesFilter(
            question = candidate,
            warnings = warningsForQuestion(candidate, warnings),
            filter = activeFilter,
            aiSuggestions = aiSuggestionsForQuestion(candidate, aiSuggestions),
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
        )
    }
    val visibleIndices = if (activeFilter == ReviewFilter.ALL) allIndices else filteredIndices
    val safeIndex = when {
        questions.isEmpty() -> 0
        activeFilter == ReviewFilter.ALL -> currentIndex.coerceIn(0, questions.lastIndex)
        currentIndex in visibleIndices -> currentIndex
        visibleIndices.isNotEmpty() -> visibleIndices.first()
        else -> currentIndex.coerceIn(0, questions.lastIndex)
    }
    val question = questions[safeIndex]
    val questionWarnings = warningsForQuestion(question, warnings)
    val questionAiSuggestions = aiSuggestions.filter { it.questionId == question.id && isActionableAiSuggestion(it) }
    val visiblePosition = visibleIndices.indexOf(safeIndex).takeIf { it >= 0 } ?: 0
    val reviewScrollState = rememberScrollState()
    val filterListBringIntoViewRequester = remember { BringIntoViewRequester() }
    var filterListRootY by remember { mutableStateOf(0f) }
    val focusTopOffsetPx = with(LocalDensity.current) { 24.dp.toPx() }

    LaunchedEffect(focusFilterListTick, activeFilter, visibleIndices.size, safeIndex) {
        if (focusFilterListTick > 0 && activeFilter != ReviewFilter.ALL && visibleIndices.size > 1) {
            delay(120)
            val targetScroll = (reviewScrollState.value + filterListRootY - focusTopOffsetPx)
                .roundToInt()
                .coerceAtLeast(0)
            reviewScrollState.animateScrollTo(targetScroll)
            filterListBringIntoViewRequester.bringIntoView()
        }
    }

    Column(
        modifier = Modifier
            .verticalScroll(reviewScrollState)
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        ShirohaHeader(
            kicker = "Review",
            title = "沉浸核对",
            subtitle = "逐题核对导入结果，可先筛选异常或无答案。"
        )

        GlassCard {
            Text(
                text = "核对筛选",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReviewFilter.values().forEach { item ->
                    val count = reviewFilterCount(
                        questions = questions,
                        warnings = warnings,
                        aiSuggestions = aiSuggestions,
                        aiReviewedQuestionIds = aiReviewedQuestionIds,
                        aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                        aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
                        filter = item
                    )
                    if (item == ReviewFilter.ALL || count > 0) {
                        ReviewTypeChip(
                            text = "${reviewFilterLabel(item)} $count",
                            selected = activeFilter == item,
                            onClick = { onFilterChange(item) }
                        )
                    }
                }
            }
            if (activeFilter != ReviewFilter.ALL && visibleIndices.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                NoticeCard("当前筛选下没有需要核对的题目，可以切换到“全部”继续浏览。", warning = false)
            }
        }

        if (activeFilter != ReviewFilter.ALL && visibleIndices.isEmpty()) {
            ActionPillButton(
                icon = Icons.Rounded.ArrowBack,
                text = "返回导入页",
                primary = false,
                onClick = onBack
            )
            return@Column
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "第 ${safeIndex + 1} / ${questions.size} 题",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append((if (question.isMatching) "B 型题" else typeLabel(question.type)))
                            append(" · 答案：")
                            append(answerDisplayText(question))
                            if (activeFilter != ReviewFilter.ALL) {
                                append(" · ${reviewFilterLabel(activeFilter)} ${visiblePosition + 1}/${visibleIndices.size}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ReviewCompactButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = "保存返回",
                    primary = true,
                    onClick = onBack
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReviewCompactButton(
                    icon = Icons.Rounded.Edit,
                    text = "编辑本题",
                    modifier = Modifier.weight(1f),
                    onClick = { onEditQuestion(safeIndex, false) }
                )
                ReviewCompactButton(
                    icon = Icons.Rounded.ArrowBack,
                    text = if (activeFilter == ReviewFilter.ALL) "上一题" else "上一条",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val target = previousIndexInList(visibleIndices, safeIndex) ?: (safeIndex - 1)
                        onIndexChange(target)
                    }
                )
                ReviewCompactButton(
                    icon = Icons.Rounded.ArrowForward,
                    text = if (activeFilter == ReviewFilter.ALL) "下一题" else "下一条",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val target = nextIndexInList(visibleIndices, safeIndex) ?: (safeIndex + 1)
                        onIndexChange(target)
                    }
                )
            }
        }

        ReviewQuestionAssistBlocks(
            question = question,
            questionWarnings = questionWarnings,
            questionAiSuggestions = questionAiSuggestions,
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
            onApplyAiSuggestion = { suggestion -> onApplyAiSuggestion(safeIndex, suggestion) }
        )

        if (activeFilter != ReviewFilter.ALL && visibleIndices.size > 1) {
            ReviewFilteredJumpList(
                questions = questions,
                indices = visibleIndices,
                currentIndex = safeIndex,
                warnings = warnings,
                onIndexChange = onIndexChange,
                onEditQuestion = { index -> onEditQuestion(index, true) },
                modifier = Modifier
                    .bringIntoViewRequester(filterListBringIntoViewRequester)
                    .onGloballyPositioned { coordinates ->
                        filterListRootY = coordinates.positionInRoot().y
                    }
            )
        }

        ReviewQuestionEditorContent(
            question = question,
            onQuestionChange = { updatedQuestion -> onQuestionChange(safeIndex, updatedQuestion) },
            onDeleteQuestion = { onDeleteQuestion(safeIndex) }
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewQuestionEditScreen(
    question: Question,
    questionIndex: Int,
    totalCount: Int,
    questionWarnings: List<ImportWarning>,
    questionAiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>,
    onQuestionChange: (Question) -> Unit,
    onApplyAiSuggestion: (AiReviewSuggestion) -> Unit,
    onDeleteQuestion: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        ShirohaHeader(
            kicker = "Edit",
            title = "编辑题目",
            subtitle = "第 ${questionIndex + 1} / $totalCount 题 · ${(if (question.isMatching) "B 型题" else typeLabel(question.type))} · 答案：${answerDisplayText(question)}"
        )

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "题目编辑",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "修改内容会同步回沉浸核对列表。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ReviewCompactButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = "保存更改",
                    primary = true,
                    onClick = onBack
                )
            }
        }

        ReviewQuestionAssistBlocks(
            question = question,
            questionWarnings = questionWarnings,
            questionAiSuggestions = questionAiSuggestions,
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds,
            onApplyAiSuggestion = onApplyAiSuggestion
        )

        ReviewQuestionEditorContent(
            question = question,
            onQuestionChange = onQuestionChange,
            onDeleteQuestion = onDeleteQuestion
        )
    }
}

@Composable
private fun ReviewQuestionAssistBlocks(
    question: Question,
    questionWarnings: List<ImportWarning>,
    questionAiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>,
    onApplyAiSuggestion: (AiReviewSuggestion) -> Unit
) {
    if (questionWarnings.isNotEmpty()) {
        GlassCard {
            Text(
                text = "本题提示",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            questionWarnings.forEach { warning ->
                NoticeCard(displayImportWarningMessage(warning.message), warning = warning.level != WarningLevel.NORMAL)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (question.id in aiReviewedQuestionIds.toSet() && questionAiSuggestions.isEmpty()) {
        GlassCard {
            Text(
                text = "AI 核对状态",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            NoticeCard("AI 已核对本题：未发现需要显示的重点问题。", warning = false)
        }
    }

    if (shouldApplyAiAnalysis(question) || question.id in aiAnalyzedQuestionIds.toSet() || question.id in aiAnalysisAppliedQuestionIds.toSet()) {
        GlassCard {
            Text(
                text = "AI 补解析状态",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            NoticeCard(
                text = analysisStatusText(
                    question = question,
                    aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
                    aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
                ),
                warning = shouldApplyAiAnalysis(question) && question.id !in aiAnalysisAppliedQuestionIds.toSet()
            )
        }
    }

    if (questionAiSuggestions.isNotEmpty()) {
        GlassCard {
            Text(
                text = "AI 核对建议",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            questionAiSuggestions.forEach { suggestion ->
                AiReviewSuggestionCard(
                    suggestion = suggestion,
                    onApply = { onApplyAiSuggestion(suggestion) }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewQuestionEditorContent(
    question: Question,
    onQuestionChange: (Question) -> Unit,
    onDeleteQuestion: (() -> Unit)? = null
) {
    var showRemoveImagesConfirm by remember(question.id) { mutableStateOf(false) }
    var showDeleteLastOptionConfirm by remember(question.id) { mutableStateOf(false) }
    var showDeleteQuestionConfirm by remember(question.id) { mutableStateOf(false) }

    if (showRemoveImagesConfirm) {
        ShirohaDangerConfirmDialog(
            title = "确认移除本题图片？",
            message = "这会从当前核对题目中移除已绑定图片。保存题库时会使用移除图片后的题目。",
            confirmText = "确认移除",
            onDismiss = { showRemoveImagesConfirm = false },
            onConfirm = {
                onQuestionChange(question.copy(images = emptyList()))
                showRemoveImagesConfirm = false
            }
        )
    }

    if (showDeleteLastOptionConfirm) {
        ShirohaDangerConfirmDialog(
            title = "确认删除最后一个选项？",
            message = "这会删除当前题目的最后一个选项。保存题库时会使用删除后的题目。",
            confirmText = "确认删除",
            onDismiss = { showDeleteLastOptionConfirm = false },
            onConfirm = {
                if (question.options.isNotEmpty()) {
                    onQuestionChange(question.copy(options = question.options.dropLast(1)))
                }
                showDeleteLastOptionConfirm = false
            }
        )
    }

    if (showDeleteQuestionConfirm) {
        ShirohaDangerConfirmDialog(
            title = "确认删除本题？",
            message = "这会从当前核对列表中删除本题。保存题库时会使用删除后的题目列表。",
            confirmText = "确认删除",
            onDismiss = { showDeleteQuestionConfirm = false },
            onConfirm = {
                onDeleteQuestion?.invoke()
                showDeleteQuestionConfirm = false
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)) {
        GlassCard {
            Text(
                text = "题目内容",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = question.number,
                    onValueChange = { value ->
                        onQuestionChange(question.copy(number = value))
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("题号") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = question.category,
                    onValueChange = { value ->
                        onQuestionChange(question.copy(category = value))
                    },
                    modifier = Modifier.weight(1.4f),
                    label = { Text("分区/来源") },
                    singleLine = true
                )
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!question.isMatching) QuestionType.values().filter { it != QuestionType.CLOZE || question.type == QuestionType.CLOZE }.forEach { type ->
                    ReviewTypeChip(
                        text = typeLabel(type),
                        selected = question.type == type,
                        onClick = {
                            onQuestionChange(normalizeAfterTypeChange(question, type))
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = question.question,
                onValueChange = { value ->
                    onQuestionChange(question.copy(question = value))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                minLines = 6,
                label = { Text("题干") },
                textStyle = MaterialTheme.typography.bodyLarge
            )
        }

        com.yiqiu.shirohaquiz.ui.components.PictureAssignments(question, onQuestionChange)
        if (question.images.isNotEmpty()) {
            GlassCard {
                Text(
                    text = "题目图片",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                NoticeCard("图片按导入文档中的位置自动绑定。资料分析类共享图片会引用到后续题目；请重点核对图片是否属于本题。", warning = false)
                Spacer(Modifier.height(12.dp))
                QuestionImagesBlock(question.images, maxPreviewHeight = 360.dp, showMeta = true)
                Spacer(Modifier.height(12.dp))
                ActionPillButton(
                    icon = Icons.Rounded.Delete,
                    text = "移除本题图片",
                    primary = false,
                    onClick = { showRemoveImagesConfirm = true }
                )
            }
        }

        if (question.isMatching) GlassCard { MatchingEditor(question, onQuestionChange) } else if (question.type != QuestionType.CLOZE) GlassCard {
            Text(
                text = "选项",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            if (question.options.isEmpty()) {
                NoticeCard("当前题目没有选项。判断题可以点击“补齐判断选项”，选择题可以点击“添加选项”。", warning = false)
                Spacer(Modifier.height(12.dp))
            }
            question.options.forEachIndexed { optionIndex, option ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = option.key,
                        onValueChange = { value ->
                            val updated = question.options.mapIndexed { currentIndex, item ->
                                if (currentIndex == optionIndex) item.copy(key = value.uppercase().take(2)) else item
                            }
                            onQuestionChange(question.copy(options = updated))
                        },
                        modifier = Modifier.width(74.dp),
                        label = { Text("项") },
                        singleLine = true
                    )
                    com.yiqiu.shirohaquiz.ui.components.OptionEditor(
                        value = option.text,
                        onValueChange = { value ->
                            val updated = question.options.mapIndexed { currentIndex, item ->
                                if (currentIndex == optionIndex) item.copy(text = value) else item
                            }
                            onQuestionChange(question.copy(options = updated))
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("选项内容") }
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.Add,
                    text = "添加选项",
                    primary = false,
                    onClick = {
                        val key = nextOptionKey(question.options)
                        onQuestionChange(question.copy(options = question.options + Option(key, "")))
                    }
                )
                ActionPillButton(
                    icon = Icons.Rounded.RemoveCircle,
                    text = "删除最后选项",
                    primary = false,
                    onClick = {
                        if (question.options.isNotEmpty()) {
                            showDeleteLastOptionConfirm = true
                        }
                    }
                )
                ActionPillButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = "补齐判断选项",
                    primary = false,
                    onClick = {
                        onQuestionChange(
                            question.copy(
                                type = QuestionType.JUDGE,
                                options = defaultJudgeOptions(),
                                answer = if (question.answer.isEmpty()) listOf("A") else question.answer,
                                blankAnswers = emptyList(),
                                clozeItems = emptyList()
                            )
                        )
                    }
                )
            }
        }

        GlassCard {
            Text(
                text = "答案与解析",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "单选 A，多选 ABC，判断 正确/错误；多空填空可逐空配置主答案与备选答案。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            val detectedBlankCount = MultiBlankSupport.countExplicitBlanks(question.question)
            if (question.type == QuestionType.CLOZE) {
                ClozeAnswerEditor(question = question, onChange = onQuestionChange)
            } else if (question.type == QuestionType.BLANK && question.blankAnswers.isNotEmpty()) {
                MultiBlankAnswerEditor(
                    blankAnswers = question.blankAnswers,
                    detectedBlankCount = detectedBlankCount,
                    onChange = { groups -> onQuestionChange(MultiBlankSupport.withBlankAnswers(question, groups)) },
                    onDisable = {
                        onQuestionChange(
                            question.copy(
                                answer = MultiBlankSupport.compatibilityAnswer(question.blankAnswers),
                                blankAnswers = emptyList()
                            )
                        )
                    }
                )
            } else {
                OutlinedTextField(
                    value = answerInputText(question),
                    onValueChange = { value ->
                        onQuestionChange(
                            question.copy(
                                answer = parseReviewAnswer(value, question.type),
                                blankAnswers = emptyList()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("答案") },
                    singleLine = question.type != QuestionType.SHORT,
                    minLines = if (question.type == QuestionType.SHORT) 6 else 1,
                    maxLines = if (question.type == QuestionType.SHORT) 16 else 1
                )
                if (question.type == QuestionType.BLANK && detectedBlankCount > 1) {
                    Spacer(Modifier.height(10.dp))
                    ActionPillButton(
                        icon = Icons.Rounded.Add,
                        text = "启用多空答案",
                        primary = false,
                        onClick = {
                            onQuestionChange(
                                MultiBlankSupport.withBlankAnswers(
                                    question,
                                    MultiBlankSupport.initialGroups(question.question, question.answer)
                                )
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            com.yiqiu.shirohaquiz.ui.components.OptionEditor(analysisField = true,
                value = question.analysis,
                onValueChange = { value ->
                    onQuestionChange(question.copy(analysis = value))
                },
                label = { Text("解析") }
            )
            Spacer(Modifier.height(10.dp))
            AiAnalysisFillPanel(
                question = question,
                currentAnalysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.plain(question.analysis),
                onApplyAnalysis = { value ->
                    onQuestionChange(question.copy(analysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.compose(value, com.yiqiu.shirohaquiz.importer.model.OptionPictures.sources(question.analysis))))
                }
            )
        }

        GlassCard {
            Text(
                text = "危险操作",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "误识别的说明、页眉页脚或碎片，可删除本题。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            ActionPillButton(
                icon = Icons.Rounded.Delete,
                text = "删除本题",
                primary = false,
                onClick = { showDeleteQuestionConfirm = true }
            )
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiReviewSuggestionCard(
    suggestion: AiReviewSuggestion,
    onApply: () -> Unit
) {
    val riskText = when (suggestion.riskLevel.lowercase()) {
        "auto_safe" -> "低风险"
        "hard_error" -> "硬错误"
        else -> "需确认"
    }
    val issueText = suggestion.issueTypes.takeIf { it.isNotEmpty() }?.joinToString("、").orEmpty()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShirohaColors.CardWhite62,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = buildString {
                    append("AI 建议")
                    append(" · ").append(riskText)
                    if (suggestion.confidence > 0.0) append(" · 置信度 ").append((suggestion.confidence * 100).toInt()).append("%")
                    if (issueText.isNotBlank()) append(" · ").append(issueText)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            if (suggestion.reason.isNotBlank()) {
                Text(
                    text = suggestion.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (suggestion.suggestion.isNotBlank()) {
                Text(
                    text = "建议：${suggestion.suggestion}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val applySummary = aiSuggestionApplySummary(suggestion)
            if (applySummary.isNotBlank()) {
                Text(
                    text = "可采纳内容：$applySummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.CheckCircle,
                    text = if (canApplyAiSuggestion(suggestion)) "采纳 AI 建议" else "仅提示，需手动处理",
                    primary = canApplyAiSuggestion(suggestion),
                    enabled = canApplyAiSuggestion(suggestion),
                    onClick = onApply
                )
            }
        }
    }
}


private data class AiRefactorApplyResult(
    val refactorResult: AiRefactorResult,
    val reparsedResult: ImportResult?
)

private fun shouldShowAiStatusInImport(text: String): Boolean {
    return text.startsWith("AI ") ||
        text.startsWith("AI核对") ||
        text.startsWith("AI解析") ||
        text.startsWith("AI补解析") ||
        text.contains("AI 重构") ||
        text.contains("AI 核对") ||
        text.contains("AI 解析") ||
        text.contains("AI 补解析")
}


private fun aiRefactorImportWarnings(
    notes: List<String>,
    baseMessage: String = "AI重构已生成新的待核对结果，请人工确认题量、题干、选项、答案和解析后再保存。"
): List<ImportWarning> {
    val base = listOf(
        ImportWarning(
            level = WarningLevel.WARNING,
            questionNumber = null,
            message = baseMessage
        )
    )
    val noteWarnings = notes.map { note ->
        ImportWarning(
            level = WarningLevel.WARNING,
            questionNumber = null,
            message = "AI重构提示：$note"
        )
    }
    return dedupeImportWarnings(base + noteWarnings)
}

private fun aiSuggestionsForQuestion(
    question: Question,
    suggestions: List<AiReviewSuggestion>
): List<AiReviewSuggestion> {
    return suggestions.filter { it.questionId == question.id && isActionableAiSuggestion(it) }
}

private fun isHardErrorAiSuggestion(suggestion: AiReviewSuggestion): Boolean {
    return suggestion.riskLevel.equals("hard_error", ignoreCase = true)
}

private fun isNeedHumanReviewAiSuggestion(suggestion: AiReviewSuggestion): Boolean {
    return isActionableAiSuggestion(suggestion) && (
        suggestion.needHumanReview ||
            !canApplyAiSuggestion(suggestion) ||
            (suggestion.riskLevel.equals("needs_confirm", ignoreCase = true) || suggestion.riskLevel.equals("needs_review", ignoreCase = true))
        )
}

private fun importPreviewQuestionTags(
    question: Question,
    aiSuggestions: List<AiReviewSuggestion>,
    aiReviewedQuestionIds: List<String>,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>
): String {
    val tags = mutableListOf<String>()
    if (shouldApplyAiAnalysis(question)) tags += "缺/短解析"
    if (question.id in aiReviewedQuestionIds.toSet()) tags += "AI已核对"
    if (question.id in aiReviewedQuestionIds.toSet() && aiSuggestions.isEmpty()) tags += "未发现重点问题"
    if (question.id in aiAnalyzedQuestionIds.toSet()) tags += "AI已尝试解析"
    if (question.id in aiAnalysisAppliedQuestionIds.toSet()) tags += "AI已补解析"
    if (aiSuggestions.isNotEmpty()) tags += "AI建议"
    if (aiSuggestions.any(::canApplyAiSuggestion)) tags += "可采纳"
    if (aiSuggestions.any(::isNeedHumanReviewAiSuggestion)) tags += "需确认"
    if (aiSuggestions.any(::isHardErrorAiSuggestion)) tags += "AI硬错误"
    return tags.distinct().joinToString(" · ")
}

private fun analysisStatusText(
    question: Question,
    aiAnalyzedQuestionIds: List<String>,
    aiAnalysisAppliedQuestionIds: List<String>
): String {
    val parts = mutableListOf<String>()
    if (shouldApplyAiAnalysis(question)) parts += "当前仍缺少有效解析或解析偏短"
    if (question.id in aiAnalyzedQuestionIds.toSet()) parts += "AI 已尝试解析本题"
    if (question.id in aiAnalysisAppliedQuestionIds.toSet()) parts += "AI 已写入补充解析，保存前请人工确认"
    if (parts.isEmpty()) parts += "当前解析长度基本正常"
    return parts.joinToString("；")
}

private fun suggestionsToImportWarnings(
    suggestions: List<AiReviewSuggestion>,
    questions: List<Question>
): List<ImportWarning> {
    val questionById = questions.associateBy { it.id }
    return suggestions
        .filter(::isActionableAiSuggestion)
        .mapNotNull { suggestion ->
            val question = questionById[suggestion.questionId] ?: return@mapNotNull null
            val issueText = suggestion.issueTypes.takeIf { it.isNotEmpty() }?.joinToString("、").orEmpty()
            val message = buildString {
                append("AI建议")
                if (issueText.isNotBlank()) append("[").append(issueText).append("]")
                if (suggestion.reason.isNotBlank()) append("：").append(suggestion.reason)
                if (suggestion.suggestion.isNotBlank()) append("；建议：").append(suggestion.suggestion)
                val applySummary = aiSuggestionApplySummary(suggestion)
                if (applySummary.isNotBlank()) {
                    append(if (canApplyAiSuggestion(suggestion)) "；可采纳：" else "；建议内容：")
                    append(applySummary)
                }
                append("；").append(AI_WARNING_ID_MARKER).append(question.id)
            }
            val hard = suggestion.status.equals("error", ignoreCase = true) ||
                suggestion.riskLevel.equals("hard_error", ignoreCase = true)
            ImportWarning(
                level = if (hard) WarningLevel.ERROR else WarningLevel.WARNING,
                questionNumber = question.number,
                message = message.ifBlank { "AI 建议人工确认本题；$AI_WARNING_ID_MARKER${question.id}" }
            )
        }
}

private fun importWarningSummaryText(warning: ImportWarning, questions: List<Question>): String {
    val question = questions.firstOrNull { warningBelongsToQuestion(warning, it) }
    val prefix = if (question != null) {
        buildString {
            append("第 ")
            append(question.number.ifBlank { warning.questionNumber ?: "-" })
            append(" 题")
            append(" · ")
            append((if (question.isMatching) "B 型题" else typeLabel(question.type)))
            val category = question.category.trim()
            if (category.isNotBlank()) {
                append(" · ")
                append(category)
            }
        }
    } else if (warning.questionNumber.isNullOrBlank()) {
        "全局提示"
    } else {
        "第 ${warning.questionNumber} 题"
    }
    return "$prefix：${displayImportWarningMessage(warning.message)}"
}

private fun mergeAiWarnings(
    currentWarnings: List<ImportWarning>,
    aiWarnings: List<ImportWarning>,
    processedQuestions: List<Question>
): List<ImportWarning> {
    val processedIds = processedQuestions.map { it.id }.toSet()
    val processedNumbers = processedQuestions.map { normalizeQuestionNumber(it.number) }.toSet()
    val keptWarnings = currentWarnings.filterNot { warning ->
        if (!isAiImportWarning(warning)) return@filterNot false
        val warningQuestionId = aiWarningQuestionId(warning)
        if (warningQuestionId != null) warningQuestionId in processedIds
        else normalizeQuestionNumber(warning.questionNumber.orEmpty()) in processedNumbers
    }
    return dedupeImportWarnings(keptWarnings + aiWarnings)
}

private fun dedupeImportWarnings(warnings: List<ImportWarning>): List<ImportWarning> {
    val seen = mutableSetOf<String>()
    return warnings.filter { warning ->
        val key = listOf(
            warning.level.name,
            normalizeQuestionNumber(warning.questionNumber.orEmpty()),
            importWarningQuestionId(warning) ?: aiWarningQuestionId(warning).orEmpty(),
            normalizeImportWarningForDedupe(warning.message)
        ).joinToString("|")
        seen.add(key)
    }
}

private fun refreshImportWarningsForQuestions(
    currentWarnings: List<ImportWarning>,
    questions: List<Question>
): List<ImportWarning> {
    val preservedWarnings = currentWarnings.filterNot(::isReplaceableLocalImportWarning)
    return dedupeImportWarnings(
        preservedWarnings + validateQuestionsWithIdMarkers(questions) + duplicateQuestionNumberWarnings(questions)
    )
}

private fun validateQuestionsWithIdMarkers(questions: List<Question>): List<ImportWarning> {
    return questions.flatMap { question ->
        ImportValidator.validate(listOf(question)).map { warning ->
            warning.copy(message = warning.message.withImportWarningQuestionId(question.id))
        }
    }
}

private fun String.withImportWarningQuestionId(questionId: String): String {
    return "${displayImportWarningMessage(this)}；$IMPORT_WARNING_ID_MARKER$questionId"
}

private fun isReplaceableLocalImportWarning(warning: ImportWarning): Boolean {
    val message = displayImportWarningMessage(warning.message)
    return message in replaceableLocalImportWarningMessages ||
        message.startsWith("同一分区/题型内题号重复") ||
        isMultiBlankLocalWarning(message)
}

private fun isMultiBlankLocalWarning(message: String): Boolean {
    return (message.contains("个题空") && (
        message.contains("未识别逐空答案") ||
            message.contains("答案数量无法对应") ||
            message.contains("当前配置了")
        )) || message == "多空填空题存在未配置答案的题空"
}

private val replaceableLocalImportWarningMessages = setOf(
    "题干为空",
    "单选题缺少足够选项",
    "单选题未识别到答案",
    "单选题出现多个答案",
    "多选题缺少足够选项",
    "多选题未识别到答案",
    "答案选项不在当前题目选项范围内",
    "判断题缺少对/错选项，已尝试自动补全",
    "判断题未识别到答案",
    "判断题答案不是标准对/错标记",
    "主观题未识别到参考答案"
)

private fun normalizeImportWarningForDedupe(message: String): String {
    return displayImportWarningMessage(message)
        .replace(Regex("\\s+"), "")
        .trim('；', ';', '。', ' ', '\n', '\t')
}

private fun isAiImportWarning(warning: ImportWarning): Boolean {
    return warning.message.startsWith("AI建议") || warning.message.startsWith("AI 建议")
}

private fun aiWarningQuestionId(warning: ImportWarning): String? {
    return markerValue(warning.message, AI_WARNING_ID_MARKER)
}

private fun importWarningQuestionId(warning: ImportWarning): String? {
    return markerValue(warning.message, IMPORT_WARNING_ID_MARKER)
}

private fun markerValue(message: String, marker: String): String? {
    val markerIndex = message.indexOf(marker)
    if (markerIndex < 0) return null
    return message.substring(markerIndex + marker.length)
        .substringBefore(' ')
        .substringBefore('；')
        .substringBefore(';')
        .trim()
        .takeIf { it.isNotBlank() }
}

private fun warningBelongsToQuestion(warning: ImportWarning, question: Question): Boolean {
    val warningQuestionId = importWarningQuestionId(warning) ?: aiWarningQuestionId(warning)
    if (warningQuestionId != null) return warningQuestionId == question.id
    return normalizeQuestionNumber(warning.questionNumber.orEmpty()) == normalizeQuestionNumber(question.number)
}

private fun aiWarningBelongsToQuestion(warning: ImportWarning, question: Question): Boolean {
    return warningBelongsToQuestion(warning, question)
}

private fun displayImportWarningMessage(message: String): String {
    val markerIndex = listOf(
        message.indexOf(AI_WARNING_ID_MARKER),
        message.indexOf(IMPORT_WARNING_ID_MARKER)
    ).filter { it >= 0 }.minOrNull() ?: return message
    return message.substring(0, markerIndex).trimEnd('；', ';', ' ', '\n', '\t')
}

private fun canApplyAiSuggestion(suggestion: AiReviewSuggestion): Boolean {
    return suggestion.canApply && !suggestion.riskLevel.equals("hard_error", ignoreCase = true)
}

private fun isActionableAiSuggestion(suggestion: AiReviewSuggestion): Boolean {
    val hasStructuredSuggestion = suggestion.suggestedType != null ||
        suggestion.suggestedAnswer.isNotEmpty() ||
        suggestion.suggestedQuestion != null ||
        suggestion.suggestedOptions.isNotEmpty() ||
        suggestion.suggestedAnalysis != null
    val pureOk = suggestion.status.equals("ok", ignoreCase = true) &&
        suggestion.issueTypes.isEmpty() &&
        !suggestion.needHumanReview &&
        !canApplyAiSuggestion(suggestion) &&
        !hasStructuredSuggestion
    return !pureOk && (
        !suggestion.status.equals("ok", ignoreCase = true) ||
            suggestion.needHumanReview ||
            canApplyAiSuggestion(suggestion) ||
            suggestion.issueTypes.isNotEmpty() ||
            hasStructuredSuggestion
        )
}

private fun mergeAiReviewSuggestions(
    current: List<AiReviewSuggestion>,
    incoming: List<AiReviewSuggestion>,
    processedQuestions: List<Question>
): List<AiReviewSuggestion> {
    val processedIds = processedQuestions.map { it.id }.toSet()
    val kept = current.filterNot { it.questionId in processedIds }
    return kept + incoming.filter(::isActionableAiSuggestion)
}

private fun aiSuggestionApplySummary(suggestion: AiReviewSuggestion): String {
    val parts = mutableListOf<String>()
    suggestion.suggestedType?.let { parts += "题型→${suggestedTypeLabel(it)}" }
    if (suggestion.suggestedAnswer.isNotEmpty()) parts += "答案→${suggestion.suggestedAnswer.joinToString("")}"
    if (suggestion.suggestedQuestion != null) parts += "题干"
    if (suggestion.suggestedOptions.isNotEmpty()) parts += "选项 ${suggestion.suggestedOptions.size} 项"
    if (suggestion.suggestedAnalysis != null) parts += "解析"
    return parts.joinToString("、")
}

private fun suggestedTypeLabel(type: String): String = when (type.lowercase()) {
    "single" -> "单选题"
    "multiple" -> "多选题"
    "judge" -> "判断题"
    "blank" -> "填空题"
    "short" -> "简答题"
    else -> type
}

private fun applyAiReviewSuggestion(question: Question, suggestion: AiReviewSuggestion): Question {
    // 复合题必须逐空校验，普通单题 AI 建议不能覆盖其答案结构。
    if (question.type == QuestionType.CLOZE) return question
    var next = question
    suggestion.suggestedType?.let { typeText ->
        suggestedQuestionType(typeText)?.let { targetType ->
            next = normalizeAfterTypeChange(next, targetType)
        }
    }
    suggestion.suggestedQuestion?.let { suggestedQuestion ->
        next = next.copy(question = suggestedQuestion)
    }
    if (suggestion.suggestedOptions.isNotEmpty() &&
        next.options.none { com.yiqiu.shirohaquiz.importer.model.OptionPictures.has(it.text) }) {
        next = next.copy(options = suggestion.suggestedOptions)
    } else if (next.type == QuestionType.JUDGE && next.options.isEmpty()) {
        next = next.copy(options = defaultJudgeOptions())
    }
    if (suggestion.suggestedAnswer.isNotEmpty()) {
        next = next.copy(
            answer = normalizeSuggestedAnswer(suggestion.suggestedAnswer, next.type),
            blankAnswers = emptyList()
        )
    }
    suggestion.suggestedAnalysis?.let { suggestedAnalysis ->
        next = next.copy(analysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.replaceWords(next.analysis, suggestedAnalysis))
    }
    return next
}

private fun suggestedQuestionType(type: String): QuestionType? = when (type.trim().lowercase()) {
    "single", "单选", "单选题" -> QuestionType.SINGLE
    "multiple", "multi", "多选", "多选题" -> QuestionType.MULTIPLE
    "judge", "true_false", "判断", "判断题" -> QuestionType.JUDGE
    "blank", "填空", "填空题" -> QuestionType.BLANK
    "short", "essay", "简答", "简答题" -> QuestionType.SHORT
    else -> null
}

private fun normalizeSuggestedAnswer(answer: List<String>, type: QuestionType): List<String> {
    val normalized = answer
        .flatMap { item -> item.split(',', '，', '、', '/', ' ') }
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
    return when (type) {
        QuestionType.SINGLE -> normalized.take(1)
        QuestionType.JUDGE -> normalized.map { value ->
            when (value) {
                "正确", "对", "TRUE", "T" -> "A"
                "错误", "错", "FALSE", "F" -> "B"
                else -> value.take(1)
            }
        }.take(1)
        QuestionType.MULTIPLE -> normalized.distinct().sorted()
        else -> normalized
    }
}

private fun analysisTargetQuestions(
    questions: List<Question>,
    anomalyQuestions: List<Question>,
    onlyAnomaly: Boolean
): List<Question> {
    val source = if (onlyAnomaly) anomalyQuestions else questions
    return source.filter(::shouldApplyAiAnalysis)
}

private fun shouldApplyAiAnalysis(question: Question): Boolean {
    val clean = question.analysis.trim()
    val missingOrShortAnalysis = clean.isBlank() || clean.length < 20 || clean == "无" || clean == "暂无解析"
    val subjectiveMissingAnswer = question.type == QuestionType.SHORT && question.answer.isEmpty() && question.options.isEmpty()
    return missingOrShortAnalysis || subjectiveMissingAnswer
}

private fun applyAiAnalysisSuggestion(question: Question, generatedAnalysis: String): Question {
    val clean = generatedAnalysis.trim()
    if (clean.isBlank()) return question
    return if (question.type == QuestionType.SHORT && question.answer.isEmpty() && question.options.isEmpty()) {
        question.copy(
            answer = listOf(clean),
            analysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.replaceWords(question.analysis, clean)
        )
    } else {
        question.copy(analysis = com.yiqiu.shirohaquiz.importer.model.OptionPictures.replaceWords(question.analysis, clean))
    }
}



private fun duplicateQuestionNumberWarnings(questions: List<Question>): List<ImportWarning> {
    val duplicateGroups = questions
        .filter { it.number.trim().isNotBlank() }
        .groupBy { duplicateQuestionNumberScopeKey(it) }
        .filterValues { it.size > 1 }
    return duplicateGroups.values.flatten().map { question ->
        ImportWarning(
            level = WarningLevel.WARNING,
            questionNumber = question.number,
            message = "同一分区/题型内题号重复：建议人工确认。导入预览已按内部题目ID区分，避免仅按题号混淆。；$IMPORT_WARNING_ID_MARKER${question.id}"
        )
    }
}

private fun duplicateQuestionNumberScopeKey(question: Question): String {
    return listOf(
        normalizeQuestionCategoryScope(question.category),
        question.type.name,
        normalizeQuestionNumber(question.number)
    ).joinToString("|")
}

private fun normalizeQuestionCategoryScope(category: String): String {
    return category.trim().replace(Regex("""\s+"""), " ")
}

private fun normalizeQuestionNumber(number: String): String {
    val clean = number.trim()
    val trimmedZero = clean.trimStart('0')
    return trimmedZero.ifBlank { clean }
}

private enum class ReviewFilter {
    ALL,
    ANOMALY,
    NO_ANSWER,
    MISSING_ANALYSIS,
    IMAGE,
    HARD_ERROR,
    AI_REVIEWED,
    AI_SUGGESTION,
    AI_APPLICABLE,
    AI_NEED_REVIEW,
    AI_HARD_ERROR,
    AI_ANALYZED
}

private fun reviewFilterFromName(name: String): ReviewFilter {
    return runCatching { ReviewFilter.valueOf(name) }.getOrDefault(ReviewFilter.ALL)
}

private fun reviewFilterLabel(filter: ReviewFilter): String = when (filter) {
    ReviewFilter.ALL -> "全部"
    ReviewFilter.ANOMALY -> "仅异常"
    ReviewFilter.NO_ANSWER -> "仅无答案"
    ReviewFilter.MISSING_ANALYSIS -> "缺/短解析"
    ReviewFilter.IMAGE -> "仅图片题"
    ReviewFilter.HARD_ERROR -> "仅硬错误"
    ReviewFilter.AI_REVIEWED -> "AI已核对"
    ReviewFilter.AI_SUGGESTION -> "仅AI建议"
    ReviewFilter.AI_APPLICABLE -> "仅可采纳"
    ReviewFilter.AI_NEED_REVIEW -> "仅需确认"
    ReviewFilter.AI_HARD_ERROR -> "AI硬错误"
    ReviewFilter.AI_ANALYZED -> "AI已补解析"
}

private fun reviewFilterCount(
    questions: List<Question>,
    warnings: List<ImportWarning>,
    aiSuggestions: List<AiReviewSuggestion> = emptyList(),
    aiReviewedQuestionIds: List<String> = emptyList(),
    aiAnalyzedQuestionIds: List<String> = emptyList(),
    aiAnalysisAppliedQuestionIds: List<String> = emptyList(),
    filter: ReviewFilter
): Int {
    if (filter == ReviewFilter.ALL) return questions.size
    return questions.indices.count { index ->
        val question = questions[index]
        questionMatchesFilter(
            question = question,
            warnings = warningsForQuestion(question, warnings),
            filter = filter,
            aiSuggestions = aiSuggestionsForQuestion(question, aiSuggestions),
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
        )
    }
}

private fun firstMatchingQuestionIndex(
    questions: List<Question>,
    warnings: List<ImportWarning>,
    aiSuggestions: List<AiReviewSuggestion> = emptyList(),
    aiReviewedQuestionIds: List<String> = emptyList(),
    aiAnalyzedQuestionIds: List<String> = emptyList(),
    aiAnalysisAppliedQuestionIds: List<String> = emptyList(),
    filter: ReviewFilter
): Int? {
    if (filter == ReviewFilter.ALL) return questions.indices.firstOrNull()
    return questions.indices.firstOrNull { index ->
        val question = questions[index]
        questionMatchesFilter(
            question = question,
            warnings = warningsForQuestion(question, warnings),
            filter = filter,
            aiSuggestions = aiSuggestionsForQuestion(question, aiSuggestions),
            aiReviewedQuestionIds = aiReviewedQuestionIds,
            aiAnalyzedQuestionIds = aiAnalyzedQuestionIds,
            aiAnalysisAppliedQuestionIds = aiAnalysisAppliedQuestionIds
        )
    }
}

private fun warningsForQuestion(question: Question, warnings: List<ImportWarning>): List<ImportWarning> {
    return dedupeImportWarnings(
        warnings.filter { warning ->
            warningBelongsToQuestion(warning, question)
        }
    )
}

private fun questionMatchesFilter(
    question: Question,
    warnings: List<ImportWarning>,
    filter: ReviewFilter,
    aiSuggestions: List<AiReviewSuggestion> = emptyList(),
    aiReviewedQuestionIds: List<String> = emptyList(),
    aiAnalyzedQuestionIds: List<String> = emptyList(),
    aiAnalysisAppliedQuestionIds: List<String> = emptyList()
): Boolean {
    return when (filter) {
        ReviewFilter.ALL -> true
        ReviewFilter.ANOMALY -> hasReviewAnomaly(question, warnings)
        ReviewFilter.NO_ANSWER -> question.answer.isEmpty()
        ReviewFilter.MISSING_ANALYSIS -> shouldApplyAiAnalysis(question)
        ReviewFilter.IMAGE -> question.images.isNotEmpty()
        ReviewFilter.HARD_ERROR -> hasHardReviewError(question, warnings)
        ReviewFilter.AI_REVIEWED -> question.id in aiReviewedQuestionIds.toSet()
        ReviewFilter.AI_SUGGESTION -> aiSuggestions.any(::isActionableAiSuggestion)
        ReviewFilter.AI_APPLICABLE -> aiSuggestions.any(::canApplyAiSuggestion)
        ReviewFilter.AI_NEED_REVIEW -> aiSuggestions.any(::isNeedHumanReviewAiSuggestion)
        ReviewFilter.AI_HARD_ERROR -> aiSuggestions.any(::isHardErrorAiSuggestion)
        ReviewFilter.AI_ANALYZED -> question.id in aiAnalysisAppliedQuestionIds.toSet()
    }
}

private fun hasReviewAnomaly(question: Question, warnings: List<ImportWarning>): Boolean {
    return hasSoftReviewWarning(question, warnings) || hasHardReviewError(question, warnings)
}

private fun hasSoftReviewWarning(question: Question, warnings: List<ImportWarning>): Boolean {
    val hasWarning = warnings.any { it.level == WarningLevel.WARNING }
    val choiceType = question.type in listOf(QuestionType.SINGLE, QuestionType.MULTIPLE)
    val optionCountWarning = choiceType && question.options.size == 1
    return hasWarning || question.answer.isEmpty() || optionCountWarning
}

private fun hasHardReviewError(question: Question, warnings: List<ImportWarning>): Boolean {
    if (warnings.any { it.level == WarningLevel.ERROR }) return true
    if (question.question.isBlank()) return true
    val choiceType = question.type in listOf(QuestionType.SINGLE, QuestionType.MULTIPLE)
    if (choiceType && question.options.isEmpty()) return true
    if (question.type == QuestionType.SINGLE && question.answer.size > 1) return true
    if (choiceType && question.answer.isNotEmpty()) {
        val optionKeys = question.options.map { it.key.uppercase() }.toSet()
        if (optionKeys.isNotEmpty() && question.answer.any { it.uppercase() !in optionKeys }) return true
    }
    if (question.type == QuestionType.JUDGE && question.answer.isNotEmpty()) {
        val allowed = setOf("A", "B", "正确", "错误", "对", "错")
        if (question.answer.any { it.uppercase() !in allowed }) return true
    }
    return false
}

private fun previousIndexInList(indices: List<Int>, currentIndex: Int): Int? {
    if (indices.isEmpty()) return null
    return indices.lastOrNull { it < currentIndex } ?: indices.lastOrNull()
}

private fun nextIndexInList(indices: List<Int>, currentIndex: Int): Int? {
    if (indices.isEmpty()) return null
    return indices.firstOrNull { it > currentIndex } ?: indices.firstOrNull()
}

@Composable
private fun ReviewFilteredJumpList(
    questions: List<Question>,
    indices: List<Int>,
    currentIndex: Int,
    warnings: List<ImportWarning>,
    onIndexChange: (Int) -> Unit,
    onEditQuestion: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(
            text = "当前筛选列表",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        val pageSize = 5
        val currentPosition = indices.indexOf(currentIndex).takeIf { it >= 0 } ?: 0
        val pageStart = (currentPosition / pageSize) * pageSize
        val pageEnd = (pageStart + pageSize).coerceAtMost(indices.size)
        val pageIndices = indices.subList(pageStart, pageEnd)

        pageIndices.forEach { index ->
            val question = questions[index]
            val warningCount = warningsForQuestion(question, warnings).count { it.level != WarningLevel.NORMAL }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(ShirohaRadius.Md),
                color = if (index == currentIndex) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardWhite78,
                border = BorderStroke(
                    1.dp,
                    if (index == currentIndex) ShirohaColors.LineSelected else ShirohaColors.LineStrong
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .shirohaNoRippleClickable { onIndexChange(index) }
                    ) {
                        Text(
                            text = "第 ${index + 1} 题 · ${(if (question.isMatching) "B 型题" else typeLabel(question.type))} · 答案：${answerDisplayText(question)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = question.question.ifBlank { "题干为空" }.take(70),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (warningCount > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "提示 $warningCount 条",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    ReviewCompactButton(
                        icon = Icons.Rounded.Edit,
                        text = "编辑",
                        onClick = { onEditQuestion(index) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (indices.size > pageSize) {
            NoticeCard(
                "当前筛选共有 ${indices.size} 题，正在显示第 ${pageStart + 1}-${pageEnd} 条；可用“上一条 / 下一条”继续核对。",
                warning = false
            )
        }
    }
}

private fun normalizeAfterTypeChange(question: Question, type: QuestionType): Question {
    return when (type) {
        QuestionType.JUDGE -> question.copy(
            type = type,
            options = if (question.options.isEmpty()) defaultJudgeOptions() else question.options,
            answer = normalizeJudgeAnswer(question.answer),
            blankAnswers = emptyList(),
            clozeItems = emptyList()
        )
        QuestionType.SINGLE,
        QuestionType.MULTIPLE -> question.copy(type = type, blankAnswers = emptyList(), clozeItems = emptyList())
        QuestionType.CLOZE -> question.copy(type = type, options = emptyList(), blankAnswers = emptyList())
        QuestionType.BLANK -> question.copy(type = type, clozeItems = emptyList())
        QuestionType.SHORT -> question.copy(type = type, blankAnswers = emptyList(), clozeItems = emptyList())
    }
}

private fun normalizeJudgeAnswer(answer: List<String>): List<String> {
    if (answer.isEmpty()) return emptyList()
    return answer.mapNotNull { value ->
        when (value.trim().uppercase()) {
            "A", "正确", "对", "是", "TRUE", "T", "√", "✓", "✔", "✅", "☑" -> "A"
            "B", "错误", "错", "否", "FALSE", "F", "×", "X", "✘", "✖", "❌", "❎" -> "B"
            else -> value.trim().takeIf { it.isNotBlank() }
        }
    }
}

private fun defaultJudgeOptions(): List<Option> = listOf(
    Option("A", "正确"),
    Option("B", "错误")
)

private fun nextOptionKey(options: List<Option>): String {
    val used = options.map { it.key.uppercase() }.toSet()
    return ('A'..'H').firstOrNull { it.toString() !in used }?.toString() ?: "${options.size + 1}"
}

private fun parseReviewAnswer(text: String, type: QuestionType): List<String> {
    val clean = if (type == QuestionType.SHORT) normalizeMultilineEditorText(text) else text.trim()
    if (clean.isBlank()) return emptyList()

    if (type == QuestionType.BLANK || type == QuestionType.SHORT) return listOf(clean)

    if (type == QuestionType.JUDGE) {
        normalizeJudgeAnswer(listOf(clean)).takeIf { it.isNotEmpty() }?.let { return it }
    }

    val compactLetters = clean.uppercase().replace(Regex("[\\s,，、/／;；]+"), "")
    if (compactLetters.matches(Regex("^[A-H]{1,8}$"))) {
        return compactLetters.map { it.toString() }.distinct()
    }

    return clean
        .replace("，", ",")
        .replace("、", ",")
        .replace("/", ",")
        .replace("／", ",")
        .replace("；", ",")
        .replace(";", ",")
        .split(Regex("[\\s,]+"))
        .map { token -> token.trim() }
        .filter { it.isNotBlank() }
        .flatMap { token ->
            if (token.uppercase().matches(Regex("^[A-H]{2,8}$"))) {
                token.uppercase().map { it.toString() }
            } else {
                normalizeJudgeAnswer(listOf(token)).ifEmpty { listOf(token.uppercase()) }
            }
        }
        .distinct()
}

private fun normalizeMultilineEditorText(value: String): String {
    val normalized = value.replace("\r\n", "\n").replace('\r', '\n')
    if ('\n' !in normalized && '\t' !in normalized && "```" !in normalized) return normalized.trim()
    val rows = normalized.split('\n').toMutableList()
    while (rows.isNotEmpty() && rows.first().isBlank()) rows.removeAt(0)
    while (rows.isNotEmpty() && rows.last().isBlank()) rows.removeAt(rows.lastIndex)
    return rows.joinToString("\n")
}

private fun answerInputText(question: Question): String {
    if (question.type == QuestionType.JUDGE && question.answer.size == 1) {
        return when (question.answer.first().trim().uppercase()) {
            "A", "正确", "对", "是", "TRUE", "T", "√", "✓", "✔", "✅", "☑" -> "正确"
            "B", "错误", "错", "否", "FALSE", "F", "×", "X", "✘", "✖", "❌", "❎" -> "错误"
            else -> question.answer.first()
        }
    }
    return question.answer.joinToString(if (question.type == QuestionType.SHORT) "\n\n" else ",")
}

private fun answerDisplayText(question: Question): String {
    if (question.type == QuestionType.CLOZE) return ClozeSupport.answerSummary(question)
    if (MultiBlankSupport.hasStructuredAnswers(question)) {
        return MultiBlankSupport.expectedAnswerText(question.blankAnswers)
    }
    val value = answerInputText(question)
    return value.ifBlank { "未识别答案" }
}

private fun typeLabel(type: QuestionType): String = when (type) {
    QuestionType.SINGLE -> "单选题"
    QuestionType.MULTIPLE -> "多选题"
    QuestionType.JUDGE -> "判断题"
    QuestionType.CLOZE -> "完形填空"
    QuestionType.BLANK -> "填空题"
    QuestionType.SHORT -> "简答题"
}

private fun queryFileName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        val index = it.getColumnIndex("_display_name")
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index) ?: "未命名文件"
        }
    }
    return uri.lastPathSegment ?: "未命名文件"
}

private data class ImportFileSizeCheck(
    val warnMessage: String? = null,
    val blockMessage: String? = null
)

private fun checkImportFileSize(context: Context, uri: Uri, fileName: String): ImportFileSizeCheck {
    val size = queryFileSize(context, uri) ?: return ImportFileSizeCheck()
    return when {
        size > IMPORT_FILE_BLOCK_BYTES -> ImportFileSizeCheck(
            blockMessage = "文件过大：$fileName（约 ${formatFileSize(size)}）。建议先压缩图片、拆分题库，或改用标准文本/Excel/JSON 导入。"
        )
        size > IMPORT_FILE_WARN_BYTES -> ImportFileSizeCheck(
            warnMessage = "文件较大：$fileName（约 ${formatFileSize(size)}），含大图或复杂 Word 内容时可能读取较慢。"
        )
        else -> ImportFileSizeCheck()
    }
}

private fun queryFileSize(context: Context, uri: Uri): Long? {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.SIZE)
        if (index >= 0 && it.moveToFirst()) {
            val size = it.getLong(index)
            if (size > 0) return size
        }
    }
    return null
}

private fun formatFileSize(bytes: Long): String {
    val mb = bytes.toDouble() / 1024.0 / 1024.0
    return if (mb >= 10) {
        "${mb.roundToInt()} MB"
    } else {
        String.format(Locale.ROOT, "%.1f MB", mb)
    }
}

private fun readPlainImport(context: Context, uri: Uri, name: String): String? {
    val extension = name.substringAfterLast('.').lowercase()
    if (extension !in setOf("txt", "json", "csv", "md")) return null
    return readImportText(extension == "json") {
        requireNotNull(context.contentResolver.openInputStream(uri)) { "无法打开文件，请重新选择。" }
    }
}

private fun readImportedContent(
    context: Context,
    uri: Uri,
    fileName: String,
    markerPrefix: String = "img"
): QuestionImportAssetExtractor.DecodeResult {
    readPlainImport(context, uri, fileName)?.let { return QuestionImportAssetExtractor.DecodeResult.Success(QuestionImportAssetExtractor.ImportedContent(it)) }
    val bytes = context.contentResolver.openInputStream(uri)?.use { LimitedImportStream(it).readBytes() }
        ?: return QuestionImportAssetExtractor.DecodeResult.Failure("文件无法读取，请确认文件仍可访问。")
    return QuestionImportAssetExtractor.decodeDetailed(context, bytes, fileName, markerPrefix)
}

private fun readImportedText(context: Context, uri: Uri, fileName: String): TextImportDecoder.DecodeResult {
    readPlainImport(context, uri, fileName)?.let { return TextImportDecoder.DecodeResult.Success(it) }
    val bytes = context.contentResolver.openInputStream(uri)?.use { LimitedImportStream(it).readBytes() }
        ?: return TextImportDecoder.DecodeResult.Failure("文件无法读取，请确认文件仍可访问。")
    return TextImportDecoder.decodeDetailed(bytes, fileName)
}


private fun sampleAnswerText(): String = """
1. A
2. AB
3. 对
""".trimIndent()

@Composable
private fun ImportStepHeroCard() {
    val density = LocalDensity.current
    val floatDistancePx = with(density) { ShirohaMotion.HeroFloatDistance.toPx() }
    val heroFloat = rememberInfiniteTransition(label = "import_illustration_float")
    val imageOffsetY by heroFloat.animateFloat(
        initialValue = -floatDistancePx,
        targetValue = floatDistancePx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShirohaMotion.HeroFloatMillis),
            repeatMode = RepeatMode.Reverse
        ),
        label = "import_illustration_float_y"
    )

    val heroModifier = Modifier
        .height(ShirohaDimens.HeroCardHeight)
        .then(
            if (QuizRepository.screenReaderAssistEnabled) {
                Modifier.clearAndSetSemantics {
                    contentDescription = "导入流程：第一步导入文件，第二步核对结果，第三步创建题库。当前步骤：导入文件。"
                }
            } else {
                Modifier
            }
        )

    GlassCard(
        modifier = heroModifier,
        contentPadding = ShirohaSpacing.Xl
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ImportStepPill(index = "1", text = "导入文件", selected = true)
                ImportStepPill(index = "2", text = "核对结果", selected = false)
                ImportStepPill(index = "3", text = "创建题库", selected = false)
            }
            if (QuizRepository.shirohaModeEnabled) {
                Box(
                    modifier = Modifier.size(ShirohaDimens.HeroImageFrameSize),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.illus_import_hint_webp),
                        contentDescription = null,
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

private enum class ImportSaveMode {
    NEW_BANK,
    APPEND_TO_BANK,
    OVERWRITE_BANK
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverwriteBankImportPanel(
    questions: List<Question>,
    chapters: List<BankChapter>,
    onBankImported: () -> Unit,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var targetBankId by rememberSaveable { mutableStateOf<String?>(null) }
    var keepUnmatched by rememberSaveable { mutableStateOf(true) }


    var isWorking by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var resultIsWarn by remember { mutableStateOf(false) }

    val target = QuizRepository.banks.firstOrNull { it.id == targetBankId }
        ?: QuizRepository.activeBank()
        ?: QuizRepository.banks.firstOrNull()
    val resolvedTargetId = target?.id

    // 配对只对本次新旧题目和选中的题库有效。
    var preview by remember(resolvedTargetId, target?.questions, questions) {
        mutableStateOf<BankOverwritePreview?>(null)
    }
    var confirmedDoubtfulIds by remember(resolvedTargetId, target?.questions, questions) { mutableStateOf(emptySet<String>()) }
    var showConfirm by remember(preview) { mutableStateOf(false) }
    LaunchedEffect(resolvedTargetId, target?.questions, questions) {
        if (target == null || questions.isEmpty()) return@LaunchedEffect
        preview = withContext(Dispatchers.Default) {
            BankOverwriteMatcher.preview(target.questions, questions)
        }
    }
    if (isWorking) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            NoticeCard("正在写入题库，请稍候…")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NoticeCard(
            "用本次导入的题目替换目标题库内容：匹配上的题目继承原题 ID，保留错题集（含掌握状态）、收藏、笔记与已练进度；覆盖前自动保存可撤销快照。存疑匹配需逐题确认后才继承，未确认的按未匹配处理。",
            warning = false
        )
        if (QuizRepository.banks.isEmpty()) {
            NoticeCard("当前还没有题库可更新，请先选择「新建题库」保存。", warning = true)
        } else {
            Text(
                text = "选择要覆盖更新的目标题库",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuizRepository.banks.forEach { bank ->
                    val selected = bank.id == resolvedTargetId
                    ActionPillButton(
                        icon = Icons.Rounded.Done,
                        text = bankDisplayPath(bank.groupName, bank.name),
                        primary = selected,
                        onClick = {
                            targetBankId = bank.id
                            resultText = null
                        }
                    )
                }
            }

            if (target != null) {
                val currentTarget = target
                val bankWrongCount = QuizRepository.wrongBook.count { it.bankId == currentTarget.id }
                val bankFavoriteCount = QuizRepository.favoriteQuestions.count { it.bankId == currentTarget.id }
                val currentPreview = preview
                val confirmedCount = currentPreview?.confirmedDoubtfulCount(confirmedDoubtfulIds) ?: 0
                NoticeCard(
                    buildString {
                        append("原题库 ${currentTarget.questions.size} 题 → 新题库 ${questions.size} 题\n")
                        if (currentPreview == null) {
                            append("正在计算新旧题匹配关系…")
                        } else {
                            append("可直接匹配 ${currentPreview.confidentCount} 题 · 存疑待确认 ${currentPreview.doubtfulItems.size} 题 · 全新题 ${currentPreview.newOnlyCount} 题 · 未匹配旧题 ${currentPreview.unmatchedOldCount} 题\n")
                            append("匹配题中答案/解析有更新 ${currentPreview.changedContentCount} 题\n")
                            if (currentPreview.doubtfulItems.isNotEmpty()) {
                                append("存疑匹配已确认 $confirmedCount 题；未确认的 ${currentPreview.doubtfulItems.size - confirmedCount} 题按未匹配处理。\n")
                            }
                            append("确认后预计：继承旧题 ${currentPreview.effectiveMatchedCount(confirmedDoubtfulIds)} 题 · 全新题 ${currentPreview.effectiveAddedCount(confirmedDoubtfulIds)} 题 · 未匹配旧题 ${currentPreview.effectiveUnmatchedOldCount(confirmedDoubtfulIds)} 题\n")
                        }
                        append("当前本库错题 $bankWrongCount 道、收藏 $bankFavoriteCount 道")
                    },
                    warning = false
                )

                if (currentPreview != null && currentPreview.doubtfulItems.isNotEmpty()) {
                    Text(
                        text = "存疑匹配（请逐题确认是否同一道题）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val items = currentPreview.doubtfulItems
                    var page by remember(currentPreview) { mutableStateOf(0) }
                    val pageSize = 5
                    if (items.size > pageSize) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { page-- }, enabled = page > 0) { Text("上一页") }
                            Text("${page + 1} / ${(items.size + pageSize - 1) / pageSize}")
                            TextButton(onClick = { page++ }, enabled = (page + 1) * pageSize < items.size) { Text("下一页") }
                        }
                    }
                    for (index in page * pageSize until minOf((page + 1) * pageSize, items.size)) {
                        val item = items[index]
                        OverwriteDoubtMatchCard(
                            index = index + 1,
                            total = currentPreview.doubtfulItems.size,
                            item = item,
                            confirmed = item.newQuestion.id in confirmedDoubtfulIds,
                            enabled = !isWorking,
                            onToggle = { checked ->
                                confirmedDoubtfulIds = if (checked) {
                                    confirmedDoubtfulIds + item.newQuestion.id
                                } else {
                                    confirmedDoubtfulIds - item.newQuestion.id
                                }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("保留未匹配的旧错题与收藏", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "开启：新文件中未匹配到的旧错题/收藏仍保留（推荐）；关闭：随未匹配旧题一并清理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = keepUnmatched,
                        onCheckedChange = { keepUnmatched = it }
                    )
                }
                if (!keepUnmatched && currentPreview != null) {
                    val effectiveUnmatched = currentPreview.effectiveUnmatchedOldCount(confirmedDoubtfulIds)
                    if (effectiveUnmatched > 0) {
                        NoticeCard(
                            "已关闭保护：未匹配的 $effectiveUnmatched 道旧题若有对应错题/收藏将被移除。",
                            warning = true
                        )
                    }
                }

                resultText?.let { NoticeCard(it, warning = resultIsWarn) }

                ActionPillButton(
                    icon = Icons.Rounded.Refresh,
                    text = if (isWorking) "正在更新题库…" else "更新选中题库",
                    primary = true,
                    enabled = questions.isNotEmpty() && !isWorking && currentPreview != null,
                    onClick = {
                        resultText = null
                        showConfirm = true
                    }
                )
                if (resultText != null && !resultIsWarn) {
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        text = "完成并返回",
                        primary = false,
                        onClick = onFinished
                    )
                }
            }
        }

        UndoBankOverwrite {
            resultIsWarn = false
            resultText = "已恢复覆盖前的题库和学习进度。"
        }
    }

    if (showConfirm && target != null) {
        val currentTarget = target
        val currentPreview = preview
        val confirmedCount = currentPreview?.confirmedDoubtfulCount(confirmedDoubtfulIds) ?: 0
        val doubtfulTotal = currentPreview?.doubtfulItems?.size ?: 0
        val unconfirmedCount = doubtfulTotal - confirmedCount
        AlertDialog(
            onDismissRequest = { if (!isWorking) showConfirm = false },
            title = { Text("确认覆盖更新题库？") },
            text = {
                Text(
                    buildString {
                        append("目标：${bankDisplayPath(currentTarget.groupName, currentTarget.name)}\n")
                        append("题量：${currentTarget.questions.size} → ${questions.size} 题\n")
                        if (currentPreview != null) {
                            append("直接匹配：${currentPreview.confidentCount} 题（继承旧题 ID）\n")
                            append("存疑匹配：$doubtfulTotal 题，已确认 $confirmedCount 题，未确认 $unconfirmedCount 题（按未匹配处理）\n")
                            append("预计：全新题 ${currentPreview.effectiveAddedCount(confirmedDoubtfulIds)} 题，未匹配旧题 ${currentPreview.effectiveUnmatchedOldCount(confirmedDoubtfulIds)} 题\n")
                        }
                        append(
                            if (keepUnmatched) "错题策略：匹配的更新题目内容，未匹配的旧错题与收藏继续保留。\n"
                            else "错题策略：匹配的更新题目内容，未匹配的旧错题与收藏将被清理。\n"
                        )
                        append("未匹配旧题的笔记和进度不会转到新题。涉及本库的暂存练习将失效。只保留最近一次覆盖的撤销快照。")
                    }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isWorking,
                    onClick = {
                        showConfirm = false
                        isWorking = true
                        val confirmedIds = confirmedDoubtfulIds
                        scope.launch {
                            val outcome = try {
                                withContext(Dispatchers.Default) {
                                    QuizRepository.overwriteBankWithImportedQuestions(
                                        context = context,
                                        bankId = currentTarget.id,
                                        newQuestions = questions,
                                        chapters = chapters,
                                        keepUnmatchedEntries = keepUnmatched,
                                        confirmedDoubtfulIds = confirmedIds
                                    )
                                }
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                android.util.Log.e("BankOverwrite", "题库写入异常", failure)
                                null
                            } finally {
                                isWorking = false
                            }
                            when (outcome) {
                                is BankOverwriteOutcome.Success -> {
                                    val summary = outcome.summary
                                    resultIsWarn = false
                                    resultText = buildString {
                                        append("更新成功：目标题库现为 ${summary.totalNew} 题。\n")
                                        append("继承旧题 ID ${summary.alignedCount} 题（其中存疑确认 ${summary.confirmedDoubtfulCount} 题），新增 ${summary.addedCount} 题，未匹配旧题 ${summary.unmatchedOldCount} 题")
                                        if (summary.skippedDoubtfulCount > 0) append("（含存疑未确认 ${summary.skippedDoubtfulCount} 题）")
                                        append("。\n")
                                        append("错题集现存 ${summary.keptWrongCount} 题")
                                        if (summary.removedUnmatchedWrongCount > 0) append("（已清理未匹配 ${summary.removedUnmatchedWrongCount} 题）")
                                        append("，收藏现存 ${summary.keptFavoriteCount} 题")
                                        if (summary.removedUnmatchedFavoriteCount > 0) append("（已清理未匹配 ${summary.removedUnmatchedFavoriteCount} 题）")
                                        append("。")
                                    }
                                    confirmedDoubtfulIds = emptySet()
                                    onBankImported()
                                }
                                is BankOverwriteOutcome.Failure -> {
                                    resultIsWarn = true
                                    resultText = when (outcome.reason) {
                                        BankOverwriteFailure.EMPTY_QUESTIONS -> "更新失败：导入题目为空，原题库数据未改动。"
                                        BankOverwriteFailure.BANK_NOT_FOUND -> "更新失败：没有找到目标题库，原题库数据未改动。"
                                        BankOverwriteFailure.SNAPSHOT_FAILED -> "更新失败：覆盖前快照保存失败，已中止覆盖，原题库数据未改动。"
                                        BankOverwriteFailure.SAVE_FAILED -> "更新失败：写入本地数据失败，已中止覆盖，原题库数据未改动。"
                                    }
                                }
                                null -> {
                                    resultIsWarn = true
                                    resultText = "更新异常，请检查题库状态和可用存储空间。"
                                }
                            }
                        }
                    }
                ) { Text("确认更新") }
            },
            dismissButton = {
                TextButton(enabled = !isWorking, onClick = { showConfirm = false }) { Text("取消") }
            }
        )
    }

}

@Composable
private fun UndoBankOverwrite(onUndo: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val label = QuizRepository.lastBankOverwriteSnapshotLabel ?: return
    var confirming by remember(label) { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    TextButton(onClick = { confirming = true }) {
        Text("撤销上次题库覆盖 · $label")
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!working) confirming = false },
            title = { Text("撤销上次题库覆盖？") },
            text = { Text("$label\n将恢复该题库覆盖前的题目、笔记、错题、收藏、斩题和学习进度。覆盖后的新修改也会回退，历史作答记录保留。") },
            confirmButton = {
                TextButton(enabled = !working, onClick = {
                    working = true
                    scope.launch {
                        val ok = try {
                            withContext(Dispatchers.IO) { QuizRepository.undoLastBankOverwrite(context) }
                        } finally {
                            working = false
                            confirming = false
                        }
                        if (ok && onUndo != null) onUndo()
                        else android.widget.Toast.makeText(context,
                            if (ok) "已恢复覆盖前的题库和学习进度" else "撤销失败，请检查快照和存储空间",
                            android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { Text(if (working) "正在撤销…" else "确认撤销") }
            },
            dismissButton = { TextButton(enabled = !working, onClick = { confirming = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun OverwriteDoubtMatchCard(
    index: Int,
    total: Int,
    item: BankOverwriteDoubtItem,
    confirmed: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val similarityPercent = (item.similarity * 100).toInt().coerceIn(0, 100)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ShirohaColors.CardWhite78
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "存疑匹配 $index / $total · 题干相似度 $similarityPercent%",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "存疑原因：" + item.reasons.joinToString("；") {
                    overwriteDoubtReasonLabel(it, item.oldQuestion, item.newQuestion)
                },
                style = MaterialTheme.typography.bodySmall,
                color = ShirohaColors.TextWarning
            )
            OverwriteQuestionBrief(prefix = "旧题", question = item.oldQuestion)
            OverwriteQuestionBrief(prefix = "新题", question = item.newQuestion)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (confirmed) "已确认是同一道题，将继承旧题错题/笔记/收藏/进度" else "确认是同一道题？未确认将按未匹配处理",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = confirmed,
                    enabled = enabled,
                    onCheckedChange = onToggle
                )
            }
        }
    }
}

@Composable
private fun OverwriteQuestionBrief(prefix: String, question: Question) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$prefix #${question.number.ifBlank { "-" }} · ${typeLabel(question.type)}", fontWeight = FontWeight.SemiBold)
        MathText(text = question.question.ifBlank { "（无题干）" }, style = MaterialTheme.typography.bodyMedium)
        if (question.images.isNotEmpty()) QuestionImagesBlock(question.images, maxPreviewHeight = 220.dp, showMeta = false)
        if (question.options.isNotEmpty()) com.yiqiu.shirohaquiz.ui.components.OptionPreviewList(question.options)
        question.clozeItems.forEach { item ->
            Text("第 ${item.number} 空 · ${item.answer}")
            com.yiqiu.shirohaquiz.ui.components.OptionPreviewList(item.options)
        }
        val answerText = when {
            question.answer.isNotEmpty() -> question.answer.joinToString("")
            question.blankAnswers.isNotEmpty() -> question.blankAnswers.joinToString("；") { it.joinToString("/") }
            else -> ""
        }
        if (answerText.isNotBlank()) {
            Text(
                text = "答案：$answerText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun overwriteDoubtReasonLabel(
    reason: BankOverwriteDoubtReason,
    oldQuestion: Question,
    newQuestion: Question
): String = when (reason) {
    BankOverwriteDoubtReason.IMAGE_REVIEW -> "请核对图片是否相同"
    BankOverwriteDoubtReason.STEM_CHANGED -> "题干有改动"
    BankOverwriteDoubtReason.NEGATION_CHANGED -> "题干疑似仅差否定/正反表述"
    BankOverwriteDoubtReason.OPTIONS_CHANGED -> "选项内容不同"
    BankOverwriteDoubtReason.TYPE_CHANGED -> "题型不同（${oldQuestion.type.name} → ${newQuestion.type.name}）"
    BankOverwriteDoubtReason.DUPLICATE_STEM -> "存在多道同题干题目，可能匹配错位"
}

private fun defaultImportBankName(fileName: String): String {
    return fileName
        .takeIf { it.isNotBlank() && it != "未选择文件" }
        ?.substringBeforeLast('.')
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: "导入题库"
}

@Composable
private fun ImportStepPill(
    index: String,
    text: String,
    selected: Boolean
) {
    Surface(
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(ShirohaDimens.Hairline, if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft),
        modifier = Modifier
            .width(ShirohaDimens.StepPillWidth)
            .defaultMinSize(minHeight = ShirohaDimens.StepPillMinHeight)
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
                color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
