package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository
import kotlinx.coroutines.*
import java.util.UUID

internal val practiceTypeSaver = listSaver<Set<QuestionType>, String>(
    save = { types -> types.map { it.name } },
    restore = { names -> QuestionType.values().filterTo(linkedSetOf()) { it.name in names } }
)

// Only small identifiers go into saved state. A round's drafts and network work live in memory.
internal class PracticeRotationState : ViewModel() {
    private var active: PracticeRoundState? = null

    fun forRound(seed: Long): PracticeRoundState {
        active?.let {
            if (it.seed == seed) return it
            it.requests.cancel()
        }
        return PracticeRoundState(seed).also { active = it }
    }

    override fun onCleared() {
        active?.requests?.cancel()
    }
}

@Composable
internal fun rememberPracticeRound(): PracticeRoundState {
    val view = LocalView.current
    val seed = QuizRepository.practiceOptionShuffleSeed
    return remember(view, seed) {
        ViewModelProvider(checkNotNull(view.findViewTreeViewModelStoreOwner()))[PracticeRotationState::class.java]
            .forRound(seed)
    }
}

internal class PracticeRoundState(val seed: Long) {
    val requests = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val analyses = mutableStateMapOf<String, SingleQuestionAiSessionState>()
    val references = mutableStateMapOf<String, MissingAnswerAiReferenceState>()
    val batchRunning = mutableStateOf(false)
    var batchRequest: Job? = null
    var pendingSubmission by mutableStateOf<String?>(null)
    private var editing: QuickEditDraft? = null
    private var conversation: PracticeConversation? = null
    private val questionJobs = mutableMapOf<String, Job>()

    fun requestFor(key: String, block: suspend CoroutineScope.() -> Unit) {
        questionJobs.remove(key)?.cancel()
        val job = requests.launch(block = block)
        questionJobs[key] = job
        job.invokeOnCompletion { questionJobs.remove(key, job) }
    }

    fun edit(entry: String, question: Question): QuickEditDraft =
        editing?.takeIf { it.entry == entry } ?: QuickEditDraft(entry, question).also { editing = it }

    fun finishEditing(key: String, changed: Boolean) {
        editing = null
        if (changed) {
            questionJobs.remove(key)?.cancel()
            if (batchRequest?.isActive == true) {
                batchRequest?.cancel()
                references.keys.filter { references[it]?.status == MissingAnswerAiReferenceStatus.LOADING }
                    .forEach { references.remove(it) }
            }
            analyses.remove(key)
            references.remove(key)
            if (pendingSubmission == key) pendingSubmission = null
        }
    }

    fun ask(entry: String): PracticeConversation =
        conversation?.takeIf { it.entry == entry } ?: PracticeConversation(entry).also { conversation = it }

    fun closeChat() {
        conversation?.job?.cancel()
        conversation = null
    }
}

internal class PracticeConversation(val entry: String) {
    val id = UUID.randomUUID().toString()
    val input = mutableStateOf("")
    val turns = mutableStateOf(emptyList<Pair<String, String>>())
    val loading = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)
    var job: Job? = null
}

internal class QuickEditDraft(val entry: String, question: Question) {
    val text = mutableStateOf(question.question)
    val answer = mutableStateOf(question.answer.joinToString(if (question.type == QuestionType.SHORT) "\n\n" else " / "))
    val blanks = mutableStateOf(question.blankAnswers)
    val analysis = mutableStateOf(question.analysis)
    val options = mutableStateOf(initialQuickEditOptions(question))
}
