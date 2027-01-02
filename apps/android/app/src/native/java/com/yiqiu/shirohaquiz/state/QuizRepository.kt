package com.yiqiu.shirohaquiz.state

import android.content.Context
import com.yiqiu.shirohaquiz.ai.PromptTask
import com.yiqiu.shirohaquiz.ai.PromptTemplates
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.yiqiu.shirohaquiz.importer.model.ClozeItem
import com.yiqiu.shirohaquiz.importer.model.ClozeSupport
import com.yiqiu.shirohaquiz.importer.model.InkStroke
import com.yiqiu.shirohaquiz.importer.model.InkPoint
import com.yiqiu.shirohaquiz.importer.model.InkGeometry
import com.yiqiu.shirohaquiz.importer.model.MultiBlankSupport
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.util.LauncherIconSwitcher
import com.yiqiu.shirohaquiz.util.SafeZipReader
import com.yiqiu.shirohaquiz.security.AiApiKeyStore
import com.yiqiu.shirohaquiz.security.AiKeyConfiguration
import com.yiqiu.shirohaquiz.security.SecureSecretStore
import com.yiqiu.shirohaquiz.sync.webdav.WebDavClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

const val DEFAULT_BANK_GROUP_NAME = "未分组"

internal enum class TabletNavigation(val label: String) {
    AUTO("自动"), SIDE("侧边"), BOTTOM("底部")
}

data class QuizBank(
    val id: String,
    val name: String,
    val questions: List<Question>,
    val groupName: String = DEFAULT_BANK_GROUP_NAME,
    val chapters: List<BankChapter> = emptyList(),
    val practicedIds: Set<String> = emptySet(),
    val studyNotes: Map<String, StudyNote> = emptyMap(),
    val recall: Map<String, RecallEntry> = emptyMap()
)

data class ExamSummary(
    val total: Int,
    val answered: Int,
    val correct: Int,
    val durationSeconds: Int,
    val remainingSeconds: Int,
    val autoSubmitted: Boolean,
    val totalScore: Double = 0.0,
    val earnedScore: Double = 0.0
)

data class WrongQuestionEntry(
    val bankId: String,
    val bankName: String,
    val question: Question,
    val lastAnswer: List<String>,
    val source: String,
    val timestamp: Long,
    val wrongCount: Int = 1,
    val rightCount: Int = 0,
    val reviewRightCount: Int = 0,
    val streakCorrectCount: Int = 0,
    val lastWrongAt: Long = timestamp,
    val lastCorrectAt: Long? = null,
    val status: String = WrongStatus.REVIEWING.label,
    val lastReviewedAt: Long? = null,
    val nextReviewAt: Long? = null,
    val reviewLevel: Int = 0,
    val reviewed: Boolean? = null
)

data class SlashedQuestionEntry(
    val bankId: String,
    val questionKey: String,
    val slashedAt: Long
)

data class FavoriteQuestionEntry(
    val bankId: String,
    val bankName: String,
    val question: Question,
    val favoritedAt: Long
)

enum class WrongStatus(val label: String) {
    REVIEWING("复习中"),
    NOT_MASTERED("未掌握"),
    MASTERED("已掌握");

    companion object {
        fun normalize(value: String?): String {
            return values().firstOrNull { it.label == value }?.label ?: NOT_MASTERED.label
        }
    }
}

data class WrongBookSmartReviewSummary(
    val total: Int,
    val notMastered: Int,
    val masteredReview: Int
)

data class StudyQuestionResult(
    val question: Question,
    val userAnswer: List<String>,
    val userBlankAnswers: List<String> = emptyList(),
    val correct: Boolean,
    val answerText: String,
    val earnedScore: Double? = null,
    val maxScore: Double? = null,
    val autoScored: Boolean = true,
    val sourceBankId: String? = null,
    val sourceBankName: String? = null,
    val elapsedMs: Long? = null,
    val reviewNote: String = "",
    val reviewPoints: List<ReviewPoint> = emptyList(),
    val suggestedScore: Double? = null,
    val reviewedBy: String = ""
)

data class PracticeQuestionSource(
    val bankId: String,
    val bankName: String,
    val groupName: String,
    val question: Question
)

data class StudyRecord(
    val id: String,
    val bankId: String?,
    val bankName: String,
    val source: String,
    val title: String,
    val total: Int,
    val correct: Int,
    val timestamp: Long,
    val durationSeconds: Int? = null,
    val autoSubmitted: Boolean = false,
    val startedAt: Long? = null,
    val earnedScore: Double? = null,
    val totalScore: Double? = null,
    val questionResults: List<StudyQuestionResult> = emptyList(),
    val scopeType: String? = null,
    val scopeName: String? = null,
    val practiceConfig: String? = null,
    val practiceGroupId: String? = null
)

data class QuestionCheckResult(
    val question: Question,
    val userAnswer: List<String>,
    val userBlankAnswers: List<String> = emptyList(),
    val correct: Boolean,
    val answerText: String,
    val autoScored: Boolean = true
)

fun StudyQuestionResult.hasAnswer() = (userAnswer + userBlankAnswers).any { it.isNotBlank() }

object QuizRepository {
    data class JsonImportPreview(
        val banks: List<QuizBank>,
        val kind: String,
        val message: String,
        val importBanksOnly: Boolean = true
    )

    const val PRACTICE_MODE_INSTANT = "instant_feedback"
    const val PRACTICE_MODE_BATCH = "batch_review"
    const val PRACTICE_ORDER_RANDOM = "random"
    const val PRACTICE_ORDER_SEQUENTIAL = "ordered"
    const val SEQUENTIAL_START_LAST = "last"
    const val SEQUENTIAL_START_FIRST = "first"
    const val SEQUENTIAL_START_CUSTOM = "custom"
    const val WRONG_BOOK_SCOPE_CURRENT_BANK = "current_bank"
    const val WRONG_BOOK_SCOPE_ALL_BANKS = "all_banks"
    const val PRACTICE_SCOPE_BANK = "BANK"
    const val MULTI = "MULTI"
    var progressFilter by mutableStateOf(0)
    const val PRACTICE_SCOPE_GROUP = "GROUP"

    private const val PREFS_NAME = "shiroha_quiz_native"
    private const val KEY_BANKS = "banks"
    private const val KEY_RECALL = "recallV1"
    private const val KEY_ACTIVE_BANK_ID = "active_bank_id"
    private const val KEY_BANK_SYNC = "webdav_bank_sync_v1"
    private const val KEY_PRACTICE_SCOPE_TYPE = "practice_scope_type"
    private const val KEY_PRACTICE_SCOPE_VALUE = "practice_scope_value"
    private const val KEY_WRONG_BOOK = "wrong_book"
    private const val KEY_SLASHED_QUESTIONS = "slashed_questions"
    private const val KEY_FAVORITE_QUESTIONS = "favorite_questions"
    private const val KEY_STUDY_RECORDS = "study_records"
    private const val KEY_PRACTICE_NEXT_REQUIRES_RESULT = "practice_next_requires_result"
    private const val KEY_REMEMBER_PRACTICE_SETTINGS = "remember_practice_settings"
    private const val KEY_SWIPE_NAVIGATION_ENABLED = "swipe_navigation_enabled"
    private const val KEY_PRACTICE_AUTO_SUBMIT_ENABLED = "practice_auto_submit_enabled"
    private const val KEY_PRACTICE_AUTO_NEXT_ENABLED = "practice_auto_next_enabled"
    private const val KEY_PRACTICE_BATCH_AUTO_NEXT_ENABLED = "practice_batch_auto_next_enabled"
    private const val KEY_BATCH_WRONG_ONLY_DEFAULT = "practice_batch_wrong_only_default"
    private const val KEY_PRACTICE_RECITE_MODE_ENABLED = "practice_recite_mode_enabled"
    private const val KEY_RECITE_REVEAL = "recite_reveal"
    private const val KEY_RECITE_MEMORY = "recite_memory"
    private const val KEY_PRACTICE_SLASH_ENABLED = "practice_slash_enabled"
    private const val KEY_PRACTICE_QUICK_EDIT_ENABLED = "practice_quick_edit_enabled"
    private const val KEY_PRACTICE_OPTION_SHUFFLE_ENABLED = "practice_option_shuffle_enabled"
    private const val KEY_PRACTICE_PREFER_UNSEEN_ENABLED = "practice_prefer_unseen_enabled"
    private const val KEY_SCREEN_READER_ASSIST_ENABLED = "screen_reader_assist_enabled"
    private const val KEY_EXAM_AUTO_NEXT_ENABLED = "exam_auto_next_enabled"
    private const val KEY_EXAM_OPTION_SHUFFLE_ENABLED = "exam_option_shuffle_enabled"
    private const val KEY_MASTERY_THRESHOLD = "wrong_mastery_threshold"
    private const val KEY_WRONG_BOOK_SMART_REVIEW_ENABLED = "wrong_book_smart_review_enabled"
    private const val KEY_WRONG_BOOK_SCOPE_MODE = "wrong_book_scope_mode"
    private const val KEY_WRONG_BOOK_ADVANCED_REVIEW_SETTINGS_ENABLED = "wrong_book_advanced_review_settings_enabled"
    private const val KEY_REMEMBER_WRONG_BOOK_STATE = "remember_wrong_book_state"
    private const val KEY_WRONG_BOOK_REMEMBERED_SCOPE_KEY = "wrong_book_remembered_scope_key"
    private const val KEY_WRONG_BOOK_REMEMBERED_FILTER = "wrong_book_remembered_filter"
    private const val KEY_WRONG_BOOK_REMEMBERED_SORT = "wrong_book_remembered_sort"
    private const val KEY_WRONG_BOOK_REMEMBERED_TYPE_NAMES = "wrong_book_remembered_type_names"
    private const val KEY_WRONG_BOOK_REMEMBERED_REVIEW_COUNT_MODE = "wrong_book_remembered_review_count_mode"
    private const val KEY_WRONG_BOOK_REMEMBERED_CUSTOM_COUNT = "wrong_book_remembered_custom_count"
    private const val KEY_PRACTICE_PREFERRED_COUNT_MODE = "practice_preferred_count_mode"
    private const val KEY_PRACTICE_PREFERRED_CUSTOM_COUNT = "practice_preferred_custom_count"
    private const val KEY_PRACTICE_PREFERRED_ORDER_MODE = "practice_preferred_order_mode"
    private const val KEY_SAVED_ROUND = "saved_practice_round"
    private const val KEY_SEQUENCE_TRAILS = "sequence_trails"
    private const val KEY_PRACTICE_SEQUENTIAL_PROGRESS = "practice_sequential_progress"
    private const val KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS = "practice_recite_sequential_progress"
    private const val KEY_PRACTICE_PREFERRED_TYPE_NAMES = "practice_preferred_type_names"
    private const val KEY_PRACTICE_PREFERRED_MODE = "practice_preferred_mode"
    private const val KEY_PRACTICE_PREFERRED_BATCH_SIZE_MODE = "practice_preferred_batch_size_mode"
    private const val KEY_PRACTICE_PREFERRED_BATCH_CUSTOM_SIZE = "practice_preferred_batch_custom_size"
    private const val KEY_REMEMBER_EXAM_SETTINGS = "remember_exam_settings"
    private const val KEY_EXAM_PREFERRED_COUNT_MODE = "exam_preferred_count_mode"
    private const val KEY_EXAM_PREFERRED_CUSTOM_COUNT = "exam_preferred_custom_count"
    private const val KEY_EXAM_PREFERRED_DURATION_MINUTES = "exam_preferred_duration_minutes"
    private const val KEY_EXAM_PREFERRED_GROUP_MODE = "exam_preferred_group_mode"
    private const val KEY_EXAM_PREFERRED_TYPE_COUNTS = "exam_preferred_type_counts"
    private const val KEY_EXAM_PREFERRED_TYPE_SCORES = "exam_preferred_type_scores"
    private const val KEY_STARTUP_SPLASH_ENABLED = "startup_splash_enabled"
    private const val KEY_DARK_THEME_ENABLED = "dark_theme_enabled"
    private const val KEY_CARD_ANIMATION_ENABLED = "card_animation_enabled"
    private const val KEY_SHIROHA_MODE_ENABLED = "shiroha_mode_enabled"
    private const val KEY_TABLET_SIDE_NAVIGATION_ENABLED = "tablet_side_navigation_enabled"
    private const val KEY_TABLET_NAVIGATION_MODE = "tablet_navigation_mode"
    private const val KEY_PHONE_INK_ANNOTATIONS_ENABLED = "phone_ink_annotations_enabled"
    private const val KEY_INK_VISIBLE = "ink_visible"
    private const val KEY_QUESTION_ID_INTEGRITY_MIGRATION_VERSION = "question_id_integrity_migration_version"
    private const val QUESTION_ID_INTEGRITY_MIGRATION_VERSION = 1
    private const val KEY_QUESTION_FONT_SIZE_MODE = "question_font_size_mode"
    private const val KEY_OPTION_FONT_SIZE_MODE = "option_font_size_mode"
    private const val KEY_COMPACT_OPTIONS_ENABLED = "compact_options_enabled"
    private const val KEY_FIXED_PRACTICE_ACTIONS = "fixed_practice_actions"
    private const val KEY_PRACTICE_QUESTION_FADE = "practice_question_fade"
    private const val KEY_CODE_HIGHLIGHT_ENABLED = "code_highlight_enabled"
    private const val KEY_AI_PROVIDER = "ai_provider"
    private const val KEY_AI_API_BASE_URL = "ai_api_base_url"
    private const val KEY_AI_MODEL_NAME = "ai_model_name"
    private const val KEY_AI_REFACTOR_ENABLED = "ai_refactor_enabled"
    private const val KEY_AI_REVIEW_ENABLED = "ai_review_enabled"
    private const val KEY_AI_ANALYSIS_ENABLED = "ai_analysis_enabled"
    private const val KEY_AI_SINGLE_QUESTION_ANALYSIS_ENABLED = "ai_single_question_analysis_enabled"
    private const val KEY_AI_MISSING_ANSWER_REFERENCE_ENABLED = "ai_missing_answer_reference_enabled"
    private const val KEY_AI_ONLY_ANOMALY = "ai_only_anomaly"
    private const val KEY_AI_REQUIRE_CONFIRM = "ai_require_confirm"
    private const val KEY_AI_MAX_QUESTIONS = "ai_max_questions"
    private const val KEY_ASK_STYLE = "ask_style"
    private const val KEY_ASK_INSTRUCTION = "ask_instruction"
    private const val KEY_AI_TIMEOUT_SECONDS = "ai_timeout_seconds"
    private const val KEY_AI_REFACTOR_MAX_CHARS = "ai_refactor_max_chars"
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    val banks = mutableStateListOf<QuizBank>()
    val wrongBook = mutableStateListOf<WrongQuestionEntry>()
    val slashedQuestions = mutableStateListOf<SlashedQuestionEntry>()
    private val slashedKeysByBank by androidx.compose.runtime.derivedStateOf {
        slashedQuestions.groupBy({ it.bankId }, { it.questionKey }).mapValues { it.value.toSet() }
    }
    val favoriteQuestions = mutableStateListOf<FavoriteQuestionEntry>()
    val studyRecords = mutableStateListOf<StudyRecord>()

    var activeBankId by mutableStateOf<String?>(null)
    var practiceScopeType by mutableStateOf(PRACTICE_SCOPE_BANK)
        private set
    var practiceScopeValue by mutableStateOf("")
        private set
    var practiceQuestions by mutableStateOf<List<Question>>(emptyList())
        private set
    var practiceSourceLabel by mutableStateOf("当前题库")
        private set
    var practiceIndex by mutableStateOf(0)
    var selectedAnswer by mutableStateOf<List<String>>(emptyList())
    var practiceLastResult by mutableStateOf<QuestionCheckResult?>(null)
        private set
    var practiceMode by mutableStateOf(PRACTICE_MODE_INSTANT)
        private set
    var practiceSessionReciteMode by mutableStateOf(false)
        private set
    var practiceBatchSubmitted by mutableStateOf(false)
        private set
    var batchReviewWrongOnly by mutableStateOf(false)
        private set
    var practiceBatchGroupSize by mutableStateOf(10)
        private set
    var practiceBatchGroupStartIndex by mutableStateOf(0)
        private set
    val practiceDraftAnswers = mutableStateMapOf<String, List<String>>()
    var practiceNextRequiresResult by mutableStateOf(false)
        private set
    var rememberPracticeSettingsEnabled by mutableStateOf(true)
        private set
    var swipeNavigationEnabled by mutableStateOf(true)
        private set
    var practiceAutoSubmitEnabled by mutableStateOf(true)
        private set
    var practiceAutoNextEnabled by mutableStateOf(false)
        private set
    var practiceBatchAutoNextEnabled by mutableStateOf(false)
        private set
    var batchWrongOnlyDefault by mutableStateOf(false)
        private set
    var practiceReciteModeEnabled by mutableStateOf(false)
        private set
    var reciteRevealMode by mutableStateOf("direct")
        private set
    var reciteMemoryEnabled by mutableStateOf(false)
        private set
    var practiceSlashEnabled by mutableStateOf(false)
        private set
    var practiceQuickEditEnabled by mutableStateOf(false)
        private set
    var practiceOptionShuffleEnabled by mutableStateOf(false)
        private set
    var practicePreferUnseenEnabled by mutableStateOf(false)
        private set
    var screenReaderAssistEnabled by mutableStateOf(false)
        private set
    var examAutoNextEnabled by mutableStateOf(false)
        private set
    var examOptionShuffleEnabled by mutableStateOf(false)
        private set
    var masteryThreshold by mutableStateOf(2)
        private set

    fun updateMasteryThreshold(value: Int) {
        require(value in 1..8)
        masteryThreshold = value
        persist()
    }

    var wrongBookSmartReviewEnabled by mutableStateOf(false)
        private set
    var wrongBookScopeMode by mutableStateOf(WRONG_BOOK_SCOPE_ALL_BANKS)
        private set
    var wrongBookAdvancedReviewSettingsEnabled by mutableStateOf(true)
        private set
    var rememberWrongBookStateEnabled by mutableStateOf(false)
        private set
    var rememberedWrongBookScopeKey by mutableStateOf("all")
        private set
    var rememberedWrongBookFilter by mutableStateOf("NOT_MASTERED")
        private set
    var rememberedWrongBookSort by mutableStateOf("RECENT_WRONG")
        private set
    private var rememberedWrongBookTypeNames by mutableStateOf(defaultWrongBookTypeNames())
    var rememberedWrongBookReviewCountMode by mutableStateOf("ALL")
        private set
    var rememberedWrongBookCustomCount by mutableStateOf(10)
        private set
    var preferredPracticeQuestionCountMode by mutableStateOf("custom")
        private set
    var preferredPracticeCustomQuestionCount by mutableStateOf(20)
        private set
    var preferredPracticeOrderMode by mutableStateOf("random")
        private set
    private var preferredPracticeTypeNames by mutableStateOf("")
    var preferredPracticeMode by mutableStateOf(PRACTICE_MODE_INSTANT)
        private set
    var preferredPracticeBatchSizeMode by mutableStateOf("10")
        private set
    var preferredPracticeBatchCustomSize by mutableStateOf(10)
        private set
    var rememberExamSettingsEnabled by mutableStateOf(true)
        private set
    var preferredExamQuestionCountMode by mutableStateOf("100")
        private set
    var preferredExamCustomQuestionCount by mutableStateOf(20)
        private set
    var preferredExamDurationMinutes by mutableStateOf(30)
        private set
    var preferredExamGroupMode by mutableStateOf("random")
        private set
    private var preferredExamTypeCountsText by mutableStateOf("")
    private var preferredExamTypeScoresText by mutableStateOf("")
    var startupSplashEnabled by mutableStateOf(true)
        private set
    var followSystem by mutableStateOf(false)
        private set
    var palette by mutableStateOf("default")
        private set

    fun setAppearance(system: Boolean = followSystem, color: String = palette) {
        followSystem = system
        palette = color
        persist()
        appContext?.let(::saveStartupAppearance)
    }

    var darkThemeEnabled by mutableStateOf(false)
        private set
    var cardAnimationEnabled by mutableStateOf(true)
        private set
    var shirohaModeEnabled by mutableStateOf(true)
        private set
    internal var tabletNavigation by mutableStateOf(TabletNavigation.AUTO)
        private set
    var phoneInkAnnotationsEnabled by mutableStateOf(false)
        private set
    var inkVisible by mutableStateOf(true)
        private set
    var questionFontSizeMode by mutableStateOf("standard")
        private set
    var optionFontSizeMode by mutableStateOf("standard")
        private set
    var compactOptionsEnabled by mutableStateOf(false)
        private set
    var fixedPracticeActions by mutableStateOf(false)
        private set
    var practiceQuestionFade by mutableStateOf(false)
        private set
    var codeHighlightEnabled by mutableStateOf(false)
        private set
    var aiProvider by mutableStateOf("DeepSeek")
        private set
    var aiApiBaseUrl by mutableStateOf("")
        private set
    var aiApiKey by mutableStateOf("")
        private set
    var aiCredentialWarning by mutableStateOf<String?>(null)
        private set
    var aiModelName by mutableStateOf("")
        private set
    var aiRefactorEnabled by mutableStateOf(false)
        private set
    var aiReviewEnabled by mutableStateOf(false)
        private set
    var aiAnalysisEnabled by mutableStateOf(false)
        private set
    var aiSingleQuestionAnalysisEnabled by mutableStateOf(false)
        private set
    var aiMissingAnswerReferenceEnabled by mutableStateOf(false)
        private set
    var aiOnlyAnomaly by mutableStateOf(true)
        private set
    var aiRequireConfirm by mutableStateOf(true)
        private set
    var aiMaxQuestions by mutableStateOf(20)
        private set
    internal val askStyles = listOf("默认", "简洁", "详细", "通俗")
    var askStyle by mutableStateOf("默认")
        private set
    var askInstruction by mutableStateOf("")
        private set

    internal val aiInstructions get() = PromptTemplates.overrides

    internal fun savePrompt(task: PromptTask, text: String) {
        PromptTemplates.save(requireNotNull(appContext).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), task, text)
    }

    internal fun resetPrompts() {
        PromptTemplates.reset(requireNotNull(appContext).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
        saveAskPreferences("默认", "")
    }

    fun saveAskPreferences(style: String, instruction: String) {
        askStyle = style.takeIf { it in askStyles } ?: "默认"
        askInstruction = instruction.trim()
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY_ASK_STYLE, askStyle)?.putString(KEY_ASK_INSTRUCTION, askInstruction)?.apply()
    }

    var aiTimeoutSeconds by mutableStateOf(60)
        private set
    var aiRefactorMaxChars by mutableStateOf(30000)
        private set
    val practiceSessionResults = mutableStateMapOf<String, Boolean>()
    val practiceAnswerResults = mutableStateMapOf<String, StudyQuestionResult>()
    val practiceSequentialProgress = mutableStateMapOf<String, Int>()
    private val practiceReciteSequentialProgress = mutableStateMapOf<String, Int>()
    private val practiceQuestionBankIds = mutableStateMapOf<String, String>()
    private var practiceQuestionSessionKeys by mutableStateOf<List<String>>(emptyList())
    private var practiceStartedAt by mutableStateOf<Long?>(null)
    private var practiceSessionScopeType: String? = null
    private var practiceSessionScopeName: String? = null
    var isSearchRound = false
        private set
    private var practiceSequentialBankId: String? = null
    private var practiceSequentialStartIndex: Int? = null
    private var sequentialTotal by mutableStateOf(0)
    val practiceDisplayTotal get() = sequentialTotal.takeIf { it > 0 } ?: practiceQuestions.size
    fun practiceDisplayNumber(index: Int) = (practiceSequentialStartIndex ?: 0) + index + 1
    val reciteVisited = mutableStateMapOf<Int, Boolean>()
    // 保存本轮打分对应的日志时间，恢复后只能撤销自己这一轮的最后一笔。
    private val reciteRatedAt = mutableStateMapOf<Int, Long>()
    private var practiceSequentialUsesReciteProgress = false
    var practiceOptionShuffleSeed by mutableStateOf(0L)
        private set
    private var practiceSequentialNextIndexAfterComplete: Int? = null

    private var initialized by mutableStateOf(false)
    private var appContext: Context? = null

    var examQuestions by mutableStateOf<List<Question>>(emptyList())
        private set
    var examIndex by mutableStateOf(0)
        private set
    var examDurationSeconds by mutableStateOf(0)
        private set
    var examRemainingSeconds by mutableStateOf(0)
        private set
    internal var examDeadlineMs by mutableStateOf<Long?>(null)
        private set
    var examFinished by mutableStateOf(false)
        private set
    var examGradingMode by mutableStateOf("self")
    var finishedRecordId by mutableStateOf<String?>(null)
        private set
    var examAutoSubmitted by mutableStateOf(false)
        private set
    var examOptionShuffleSeed by mutableStateOf(0L)
        private set
    var examOptionShuffleSessionEnabled by mutableStateOf(false)
        private set
    val examAnswers = mutableStateMapOf<String, List<String>>()
    private val examKeys = java.util.IdentityHashMap<Question, String>()
    fun examKey(question: Question) = examKeys[question] ?: question.id
    internal val practiceTime = QuestionTime()
    internal val examTime = QuestionTime()

    private val examQuestionBankIds = mutableStateMapOf<String, String>()
    private val examQuestionBankNames = mutableStateMapOf<String, String>()
    private var examSessionScopeType by mutableStateOf<String?>(null)
    private var examSessionScopeName by mutableStateOf<String?>(null)
    var examTypeScores by mutableStateOf(defaultExamTypeScores())
        private set

    // Keep the first frame independent of the preferences XML containing all question banks.
    private fun saveStartupAppearance(context: Context) {
        context.getSharedPreferences("startup_appearance", Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SHIROHA_MODE_ENABLED, shirohaModeEnabled)
            .putBoolean(KEY_STARTUP_SPLASH_ENABLED, startupSplashEnabled)
            .putBoolean("followSystem", followSystem)
            .putBoolean(KEY_DARK_THEME_ENABLED, darkThemeEnabled)
            .apply()
    }

    // The foreground activity and scheduled backup can cold-start the same process.
    @Synchronized
    fun init(context: Context, onSplashPreference: (Boolean, Boolean?) -> Unit = { _, _ -> }) {
        if (initialized) return
        val appearance = context.getSharedPreferences("startup_appearance", Context.MODE_PRIVATE)
        // On the first upgrade, respect the user's existing opt-out before showing any artwork.
        val early = if (appearance.contains(KEY_STARTUP_SPLASH_ENABLED)) appearance
            else context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        onSplashPreference(
            early.getBoolean(KEY_SHIROHA_MODE_ENABLED, true) && early.getBoolean(KEY_STARTUP_SPLASH_ENABLED, true),
            if (early.getBoolean("followSystem", false)) null else early.getBoolean(KEY_DARK_THEME_ENABLED, false)
        )
        recoverPendingCloudRestore(context)
        appContext = context.applicationContext

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val needsQuestionIdIntegrityMigration =
            prefs.getInt(KEY_QUESTION_ID_INTEGRITY_MIGRATION_VERSION, 0) < QUESTION_ID_INTEGRITY_MIGRATION_VERSION
        val banksJson = prefs.getString(KEY_BANKS, null)
        // Never persist a migration over a collection that failed to decode.
        val recall = prefs.getString(KEY_RECALL, null)?.let { JSONObject(it) }
        val restoredBanks = parseBanksJson(banksJson).map { bank ->
            val data = recall?.optJSONObject(bank.id)
            if (data == null) bank else bank.copy(recall = readRecall(data))
        }
        val restoredWrongBook = parseWrongBookJson(prefs.getString(KEY_WRONG_BOOK, null))
        val restoredSlashedQuestions = parseSlashedQuestionsJson(prefs.getString(KEY_SLASHED_QUESTIONS, null))
        val restoredFavoriteQuestions = parseFavoriteQuestionsJson(prefs.getString(KEY_FAVORITE_QUESTIONS, null))
        val restoredStudyRecords = parseStudyRecordsJson(prefs.getString(KEY_STUDY_RECORDS, null))
        val restoredSequentialProgress = parseSequentialProgressJson(prefs.getString(KEY_PRACTICE_SEQUENTIAL_PROGRESS, null))
        val restoredReciteSequentialProgress = parseSequentialProgressJson(prefs.getString(KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS, null))

        banks.clear()
        wrongBook.clear()
        slashedQuestions.clear()
        favoriteQuestions.clear()
        studyRecords.clear()
        practiceSequentialProgress.clear()
        practiceReciteSequentialProgress.clear()

        val restoredBankRepairs = if (needsQuestionIdIntegrityMigration) {
            restoredBanks
                .map(::sanitizeBankWithQuestionIdRepair)
                .filterNot { result ->
                    val bank = result.bank
                    bank.id == "demo-bank" || (bank.name == "示例题库" && bank.questions.isEmpty())
                }
        } else {
            emptyList()
        }
        val sanitizedRestoredBanks = if (needsQuestionIdIntegrityMigration) {
            restoredBankRepairs.map { it.bank }
        } else {
            restoredBanks
                .map(::sanitizeBankWithoutQuestionIdRepair)
                .filterNot { bank ->
                    bank.id == "demo-bank" || (bank.name == "示例题库" && bank.questions.isEmpty())
                }
        }
        val restoredRepairByBankId = restoredBankRepairs
            .filter { it.idChanged }
            .associateBy { it.bank.id }
        val hasQuestionIdRepairs = restoredRepairByBankId.isNotEmpty()
        val migratedWrongBook = if (hasQuestionIdRepairs) {
            migrateWrongEntriesForQuestionIdRepair(restoredWrongBook, restoredRepairByBankId)
        } else {
            restoredWrongBook
        }
        val migratedSlashedQuestions = if (hasQuestionIdRepairs) {
            migrateSlashedEntriesForQuestionIdRepair(restoredSlashedQuestions, restoredRepairByBankId)
        } else {
            restoredSlashedQuestions
        }
        val migratedFavoriteQuestions = if (hasQuestionIdRepairs) {
            migrateFavoriteEntriesForQuestionIdRepair(restoredFavoriteQuestions, restoredRepairByBankId)
        } else {
            restoredFavoriteQuestions
        }
        val migratedStudyRecords = if (hasQuestionIdRepairs) {
            migrateStudyRecordsForQuestionIdRepair(restoredStudyRecords, restoredRepairByBankId)
        } else {
            restoredStudyRecords
        }
        banks.addAll(sanitizedRestoredBanks)
        activeBankId = prefs.getString(KEY_ACTIVE_BANK_ID, sanitizedRestoredBanks.firstOrNull()?.id)
            ?.takeIf { id -> sanitizedRestoredBanks.any { it.id == id } }
            ?: sanitizedRestoredBanks.firstOrNull()?.id
        practiceScopeType = normalizePracticeScopeType(prefs.getString(KEY_PRACTICE_SCOPE_TYPE, PRACTICE_SCOPE_BANK))
        practiceScopeValue = prefs.getString(KEY_PRACTICE_SCOPE_VALUE, activeBankId.orEmpty()).orEmpty()
        ensureValidPracticeScope()
        practiceNextRequiresResult = prefs.getBoolean(KEY_PRACTICE_NEXT_REQUIRES_RESULT, false)
        rememberPracticeSettingsEnabled = prefs.getBoolean(KEY_REMEMBER_PRACTICE_SETTINGS, true)
        swipeNavigationEnabled = prefs.getBoolean(KEY_SWIPE_NAVIGATION_ENABLED, true)
        practiceAutoSubmitEnabled = prefs.getBoolean(KEY_PRACTICE_AUTO_SUBMIT_ENABLED, true)
        practiceAutoNextEnabled = prefs.getBoolean(KEY_PRACTICE_AUTO_NEXT_ENABLED, false)
        practiceBatchAutoNextEnabled = prefs.getBoolean(KEY_PRACTICE_BATCH_AUTO_NEXT_ENABLED, false)
        batchWrongOnlyDefault = prefs.getBoolean(KEY_BATCH_WRONG_ONLY_DEFAULT, false)
        practiceReciteModeEnabled = prefs.getBoolean(KEY_PRACTICE_RECITE_MODE_ENABLED, false)
        reciteRevealMode = prefs.getString(KEY_RECITE_REVEAL, null)?.takeIf { it == "tap" || it == "mask" } ?: "direct"
        reciteMemoryEnabled = prefs.getBoolean(KEY_RECITE_MEMORY, false)
        practiceSlashEnabled = prefs.getBoolean(KEY_PRACTICE_SLASH_ENABLED, false)
        practiceQuickEditEnabled = prefs.getBoolean(KEY_PRACTICE_QUICK_EDIT_ENABLED, false)
        practiceOptionShuffleEnabled = prefs.getBoolean(KEY_PRACTICE_OPTION_SHUFFLE_ENABLED, false)
        practicePreferUnseenEnabled = prefs.getBoolean(KEY_PRACTICE_PREFER_UNSEEN_ENABLED, false)
        screenReaderAssistEnabled = prefs.getBoolean(KEY_SCREEN_READER_ASSIST_ENABLED, false)
        examAutoNextEnabled = prefs.getBoolean(KEY_EXAM_AUTO_NEXT_ENABLED, false)
        examOptionShuffleEnabled = prefs.getBoolean(KEY_EXAM_OPTION_SHUFFLE_ENABLED, false)
        masteryThreshold = prefs.getInt(KEY_MASTERY_THRESHOLD, 2).takeIf { it in 1..8 } ?: 2
        wrongBookSmartReviewEnabled = prefs.getBoolean(KEY_WRONG_BOOK_SMART_REVIEW_ENABLED, false)
        wrongBookScopeMode = normalizeWrongBookScopeMode(
            prefs.getString(KEY_WRONG_BOOK_SCOPE_MODE, WRONG_BOOK_SCOPE_ALL_BANKS) ?: WRONG_BOOK_SCOPE_ALL_BANKS
        )
        wrongBookAdvancedReviewSettingsEnabled = prefs.getBoolean(
            KEY_WRONG_BOOK_ADVANCED_REVIEW_SETTINGS_ENABLED,
            true
        )
        rememberWrongBookStateEnabled = prefs.getBoolean(KEY_REMEMBER_WRONG_BOOK_STATE, false)
        rememberedWrongBookScopeKey = normalizeRememberedWrongBookScopeKey(
            value = prefs.getString(KEY_WRONG_BOOK_REMEMBERED_SCOPE_KEY, "all"),
            availableBanks = sanitizedRestoredBanks
        )
        rememberedWrongBookFilter = normalizeRememberedWrongBookFilter(
            prefs.getString(KEY_WRONG_BOOK_REMEMBERED_FILTER, "NOT_MASTERED")
        )
        rememberedWrongBookSort = normalizeRememberedWrongBookSort(
            prefs.getString(KEY_WRONG_BOOK_REMEMBERED_SORT, "RECENT_WRONG")
        )
        rememberedWrongBookTypeNames = normalizeRememberedWrongBookTypeNames(
            prefs.getString(KEY_WRONG_BOOK_REMEMBERED_TYPE_NAMES, defaultWrongBookTypeNames())
        )
        rememberedWrongBookReviewCountMode = normalizeRememberedWrongBookReviewCountMode(
            prefs.getString(KEY_WRONG_BOOK_REMEMBERED_REVIEW_COUNT_MODE, "ALL")
        )
        rememberedWrongBookCustomCount = prefs
            .getInt(KEY_WRONG_BOOK_REMEMBERED_CUSTOM_COUNT, 10)
            .coerceAtLeast(1)
        preferredPracticeQuestionCountMode = normalizePracticeCountMode(
            prefs.getString(KEY_PRACTICE_PREFERRED_COUNT_MODE, "custom") ?: "custom"
        )
        preferredPracticeCustomQuestionCount = prefs.getInt(KEY_PRACTICE_PREFERRED_CUSTOM_COUNT, 20).coerceAtLeast(1)
        preferredPracticeOrderMode = normalizePracticeOrderMode(
            prefs.getString(KEY_PRACTICE_PREFERRED_ORDER_MODE, "random") ?: "random"
        )
        preferredPracticeTypeNames = prefs.getString(KEY_PRACTICE_PREFERRED_TYPE_NAMES, "") ?: ""
        preferredPracticeMode = normalizePracticeMode(
            prefs.getString(KEY_PRACTICE_PREFERRED_MODE, PRACTICE_MODE_INSTANT) ?: PRACTICE_MODE_INSTANT
        )
        preferredPracticeBatchSizeMode = normalizePracticeBatchSizeMode(
            prefs.getString(KEY_PRACTICE_PREFERRED_BATCH_SIZE_MODE, "10") ?: "10"
        )
        preferredPracticeBatchCustomSize = prefs.getInt(KEY_PRACTICE_PREFERRED_BATCH_CUSTOM_SIZE, 10).coerceAtLeast(1)
        rememberExamSettingsEnabled = prefs.getBoolean(KEY_REMEMBER_EXAM_SETTINGS, true)
        preferredExamQuestionCountMode = normalizeExamCountMode(
            prefs.getString(KEY_EXAM_PREFERRED_COUNT_MODE, "100") ?: "100"
        )
        preferredExamCustomQuestionCount = prefs.getInt(KEY_EXAM_PREFERRED_CUSTOM_COUNT, 20).coerceAtLeast(1)
        preferredExamDurationMinutes = prefs.getInt(KEY_EXAM_PREFERRED_DURATION_MINUTES, 30).coerceIn(1, 999)
        preferredExamGroupMode = normalizeExamGroupMode(
            prefs.getString(KEY_EXAM_PREFERRED_GROUP_MODE, "random") ?: "random"
        )
        preferredExamTypeCountsText = prefs.getString(KEY_EXAM_PREFERRED_TYPE_COUNTS, "") ?: ""
        preferredExamTypeScoresText = prefs.getString(KEY_EXAM_PREFERRED_TYPE_SCORES, "") ?: ""
        startupSplashEnabled = prefs.getBoolean(KEY_STARTUP_SPLASH_ENABLED, true)
        followSystem = prefs.getBoolean("followSystem", false)
        palette = prefs.getString("palette", "default") ?: "default"
        darkThemeEnabled = prefs.getBoolean(KEY_DARK_THEME_ENABLED, false)
        cardAnimationEnabled = prefs.getBoolean(KEY_CARD_ANIMATION_ENABLED, true)
        shirohaModeEnabled = prefs.getBoolean(KEY_SHIROHA_MODE_ENABLED, true)
        val navigationMode = prefs.getString(KEY_TABLET_NAVIGATION_MODE, null)
        // 旧版每次保存都会写入 false，无法区分默认值与主动关闭。只有 true 能确定曾启用。
        tabletNavigation = TabletNavigation.entries.firstOrNull { it.name == navigationMode }
            ?: if (prefs.getBoolean(KEY_TABLET_SIDE_NAVIGATION_ENABLED, false)) TabletNavigation.SIDE
            else TabletNavigation.AUTO
        phoneInkAnnotationsEnabled = prefs.getBoolean(KEY_PHONE_INK_ANNOTATIONS_ENABLED, context.resources.configuration.smallestScreenWidthDp >= 600)
        inkVisible = prefs.getBoolean(KEY_INK_VISIBLE, true)
        questionFontSizeMode = normalizeReadingSizeMode(prefs.getString(KEY_QUESTION_FONT_SIZE_MODE, "standard"))
        optionFontSizeMode = normalizeReadingSizeMode(prefs.getString(KEY_OPTION_FONT_SIZE_MODE, "standard"))
        compactOptionsEnabled = prefs.getBoolean(KEY_COMPACT_OPTIONS_ENABLED, false)
        fixedPracticeActions = prefs.getBoolean(KEY_FIXED_PRACTICE_ACTIONS, false)
        practiceQuestionFade = prefs.getBoolean(KEY_PRACTICE_QUESTION_FADE, false)
        codeHighlightEnabled = prefs.getBoolean(KEY_CODE_HIGHLIGHT_ENABLED, false)
        aiProvider = prefs.getString(KEY_AI_PROVIDER, "DeepSeek") ?: "DeepSeek"
        aiApiBaseUrl = prefs.getString(KEY_AI_API_BASE_URL, "") ?: ""
        val loadedAiKey = aiKeyStore(context).load()
        aiApiKey = loadedAiKey.apiKey
        aiCredentialWarning = loadedAiKey.warning
        aiModelName = prefs.getString(KEY_AI_MODEL_NAME, "") ?: ""
        aiHeaders = loadedAiKey.configuration?.headers.orEmpty()
        loadedAiKey.configuration?.let { configuration ->
            aiProvider = configuration.provider
            aiApiBaseUrl = configuration.apiBaseUrl
            aiModelName = configuration.modelName
        }
        aiRefactorEnabled = prefs.getBoolean(KEY_AI_REFACTOR_ENABLED, false)
        aiReviewEnabled = prefs.getBoolean(KEY_AI_REVIEW_ENABLED, false)
        aiAnalysisEnabled = prefs.getBoolean(KEY_AI_ANALYSIS_ENABLED, false)
        aiSingleQuestionAnalysisEnabled = prefs.getBoolean(KEY_AI_SINGLE_QUESTION_ANALYSIS_ENABLED, false)
        aiMissingAnswerReferenceEnabled = prefs.getBoolean(KEY_AI_MISSING_ANSWER_REFERENCE_ENABLED, false)
        aiOnlyAnomaly = prefs.getBoolean(KEY_AI_ONLY_ANOMALY, true)
        aiRequireConfirm = prefs.getBoolean(KEY_AI_REQUIRE_CONFIRM, true)
        aiMaxQuestions = prefs.getInt(KEY_AI_MAX_QUESTIONS, 20).coerceIn(5, 100)
        PromptTemplates.load(prefs)
        askStyle = prefs.getString(KEY_ASK_STYLE, null)?.takeIf { it in askStyles } ?: "默认"
        askInstruction = prefs.getString(KEY_ASK_INSTRUCTION, "").orEmpty()
        aiTimeoutSeconds = prefs.getInt(KEY_AI_TIMEOUT_SECONDS, 60).coerceIn(15, 180)
        aiRefactorMaxChars = prefs.getInt(KEY_AI_REFACTOR_MAX_CHARS, 30000).coerceIn(5000, 80000)

        wrongBook.addAll(migratedWrongBook.map(::sanitizeWrongEntry))
        slashedQuestions.addAll(sanitizeSlashedEntries(migratedSlashedQuestions, sanitizedRestoredBanks))
        favoriteQuestions.addAll(sanitizeFavoriteEntries(migratedFavoriteQuestions))
        practiceSequentialProgress.putAll(sanitizeSequentialProgress(restoredSequentialProgress, sanitizedRestoredBanks))
        practiceReciteSequentialProgress.putAll(sanitizeSequentialProgress(restoredReciteSequentialProgress, sanitizedRestoredBanks))
        val uniqueRecords = uniqueRecordIds(migratedStudyRecords)
        studyRecords.addAll(uniqueRecords)
        savedRound = prefs.getString(KEY_SAVED_ROUND, null)?.let { JSONObject(it) }
        sequenceTrails.clear()
        prefs.getString(KEY_SEQUENCE_TRAILS, null)?.let { text ->
            val entries = JSONObject(text)
            for (key in entries.keys()) sequenceTrails[key] = SequenceTrail.decode(entries.getJSONObject(key))
        }
        rememberAttempts(migratedStudyRecords)
        val questionIdIntegrityChanged = needsQuestionIdIntegrityMigration && (
            restoredBankRepairs.any { it.idChanged } ||
                migratedWrongBook != restoredWrongBook ||
                migratedSlashedQuestions != restoredSlashedQuestions ||
                migratedFavoriteQuestions != restoredFavoriteQuestions ||
                migratedStudyRecords != restoredStudyRecords
            )
        if (sanitizedRestoredBanks != restoredBanks || questionIdIntegrityChanged || uniqueRecords != migratedStudyRecords) persist()
        if (needsQuestionIdIntegrityMigration) {
            prefs.edit()
                .putInt(KEY_QUESTION_ID_INTEGRITY_MIGRATION_VERSION, QUESTION_ID_INTEGRITY_MIGRATION_VERSION)
                .apply()
        }
        saveStartupAppearance(context)
        overwriteInfo = prefs.getString(KEY_OVERWRITE, null)?.let { JSONObject(it) }?.takeIf { info ->
            banks.any { it.id == info.getString("bankId") } && overwriteFile(context, info.getBoolean("second")).isFile
        }
        initialized = true
    }

    fun loadChapterPracticeSample(context: Context): String? {
        val bank = chapterPracticeSampleBank()
        if (banks.any { it.id == bank.id }) return bank.id
        val namedBank = bank.copy(name = uniqueBankNameInGroup(bank.name, bank.groupName))
        if (!commitBankValues(context, mapOf(KEY_BANKS to banksToJson(banks.toList() + namedBank)))) return null
        banks.add(namedBank)
        return namedBank.id
    }

    fun importBank(
        context: Context,
        name: String,
        questions: List<Question>,
        groupName: String = DEFAULT_BANK_GROUP_NAME,
        chapters: List<BankChapter> = emptyList()
    ) {
        appContext = context.applicationContext
        val cleanGroupName = normalizeBankGroupName(groupName)
        val cleanName = uniqueBankNameInGroup(name.trim().ifBlank { "导入题库" }, cleanGroupName)
        val bank = sanitizeBank(
            withImportedChapters(
                QuizBank(
                    id = "bank_${System.currentTimeMillis()}",
                    name = cleanName,
                    questions = emptyList(),
                    groupName = cleanGroupName
                ),
                normalizeImport(context, questions),
                chapters
            )
        )
        banks += bank
        activeBankId = bank.id
        practiceScopeType = PRACTICE_SCOPE_BANK
        practiceScopeValue = bank.id
        resetPracticeState()
        resetExam()
        persist()
    }

    internal fun importSelectedBanks(context: Context, selected: List<QuizBank>) {
        require(selected.isNotEmpty() && selected.all { it.questions.isNotEmpty() })
        val imported = withImportAssets(importDirectory(context)) { assets ->
            val imported = selected.map { source ->
                val rows = source.questions.map { normalizeImportedQuestionAssets(it, emptyMap(), assets) }
                val result = sanitizeBank(withImportedChapters(source.copy(questions = emptyList()), rows, emptyList()))
                check(result.questions.size == rows.size) { "「" + source.name + "」题数与预览不符，未保存。" }
                result
            }
            check(commitBankValues(context, mapOf(KEY_BANKS to banksToJson(banks + imported)))) {
                "存储失败，请检查剩余空间后重试。"
            }
            imported
        }
        banks.addAll(imported)
    }

    fun appendQuestionsToBank(
        context: Context,
        bankId: String,
        newQuestions: List<Question>,
        chapters: List<BankChapter> = emptyList()
    ): Boolean {
        appContext = context.applicationContext
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return false
        val bank = banks[bankIndex]
        banks[bankIndex] = sanitizeBank(
            withImportedChapters(
                bank,
                normalizeImport(context, newQuestions),
                chapters
            )
        )
        if (activeBankId == bankId) {
            resetPracticeState()
            resetExam()
        }
        persist()
        return true
    }

    private fun withImportedChapters(
        bank: QuizBank,
        questions: List<Question>,
        incomingChapters: List<BankChapter>
    ): QuizBank {
        val chapters = bank.chapters.toMutableList()
        val names = bank.chapters.map { it.title.lowercase(Locale.ROOT) }.toMutableSet()
        val ids = bank.chapters.map { it.id }.toMutableSet()
        fun addChapter(title: String, requestedId: String): String {
            var name = title
            var suffix = 1
            // An appended chapter is a separate chapter, even if the name matches.
            while (!names.add(name.lowercase(Locale.ROOT))) {
                name = "$title（导入${suffix++}）"
            }
            val id = requestedId.takeIf { it.isNotEmpty() && ids.add(it) } ?: generateUniqueQuestionId(ids)
            chapters += BankChapter(id, name)
            return id
        }
        val byId = incomingChapters.associate { it.id to addChapter(it.title, it.id) }
        val byTitle = mutableMapOf<String, String>()
        val incoming = questions.map { question ->
            val title = question.importChapterTitle.trim()
            val chapter = byId[question.chapterId] ?: if (title.isNotEmpty()) {
                byTitle.getOrPut(title.lowercase(Locale.ROOT)) { addChapter(title, "") }
            } else ""
            question.copy(chapterId = chapter, importChapterTitle = "")
        }
        return bank.copy(questions = bank.questions + incoming, chapters = chapters)
    }

    fun setActiveBank(context: Context, bankId: String) {
        appContext = context.applicationContext
        if (banks.none { it.id == bankId }) return
        activeBankId = bankId
        practiceScopeType = PRACTICE_SCOPE_BANK
        practiceScopeValue = bankId
        // The current practice session is a snapshot. Switching the default bank/scope
        // only affects the next session and must not discard an unfinished practice.
        resetExam()
        persist()
    }

    fun setPracticeGroupScope(context: Context, groupName: String): Boolean {
        appContext = context.applicationContext
        val cleanGroupName = normalizeBankGroupName(groupName)
        if (banks.none { normalizeBankGroupName(it.groupName) == cleanGroupName }) return false
        practiceScopeType = PRACTICE_SCOPE_GROUP
        practiceScopeValue = cleanGroupName
        // Keep an already-started practice unchanged; this scope is used next time.
        persist()
        return true
    }

    fun setPracticeBankScope(context: Context, bankId: String): Boolean {
        appContext = context.applicationContext
        if (banks.none { it.id == bankId }) return false
        practiceScopeType = PRACTICE_SCOPE_BANK
        practiceScopeValue = bankId
        // Keep an already-started practice unchanged; this scope is used next time.
        persist()
        return true
    }

    fun saveBankChapter(context: Context, bankId: String, chapterId: String?, title: String): Boolean {
        val bank = banks.find { it.id == bankId } ?: return false
        val name = title.trim()
        if (name.isBlank() || bank.chapters.any { it.id != chapterId && it.title.equals(name, ignoreCase = true) }) return false
        if (chapterId != null && bank.chapters.none { it.id == chapterId }) return false
        val chapters = if (chapterId == null) {
            bank.chapters + BankChapter(UUID.randomUUID().toString(), name)
        } else {
            bank.chapters.map { if (it.id == chapterId) it.copy(title = name) else it }
        }
        return saveChapterChanges(context, bank.copy(chapters = chapters))
    }

    fun reorderBankChapter(context: Context, bankId: String, chapterId: String, offset: Int): Boolean {
        val bank = banks.find { it.id == bankId } ?: return false
        val oldIndex = bank.chapters.indexOfFirst { it.id == chapterId }
        val newIndex = oldIndex + offset
        if (oldIndex < 0 || newIndex !in bank.chapters.indices) return false
        val chapters = bank.chapters.toMutableList()
        chapters.add(newIndex, chapters.removeAt(oldIndex))
        return saveChapterChanges(context, bank.copy(chapters = chapters))
    }

    fun deleteBankChapter(context: Context, bankId: String, chapterId: String): Boolean {
        val bank = banks.find { it.id == bankId && it.chapters.any { chapter -> chapter.id == chapterId } } ?: return false
        return saveChapterChanges(
            context,
            bank.copy(
                chapters = bank.chapters.filterNot { it.id == chapterId },
                questions = bank.questions.map { if (it.chapterId == chapterId) it.copy(chapterId = "") else it }
            ),
            setOf(chapterId, "")
        )
    }

    fun assignChapterQuestions(context: Context, bankId: String, chapterId: String, questionIds: Set<String>): Boolean {
        val bank = banks.find { it.id == bankId } ?: return false
        if (chapterId.isNotEmpty() && bank.chapters.none { it.id == chapterId }) return false
        val affected = bank.questions.filter { it.id in questionIds && it.chapterId != chapterId }
        if (affected.isEmpty()) return true
        return saveChapterChanges(
            context,
            bank.copy(questions = bank.questions.map { if (it.id in questionIds) it.copy(chapterId = chapterId) else it }),
            affected.map { it.chapterId }.toSet() + chapterId
        )
    }

    private fun saveChapterChanges(context: Context, bank: QuizBank, changedChapters: Set<String> = emptySet()): Boolean {
        val bankIndex = banks.indexOfFirst { it.id == bank.id }
        if (bankIndex < 0) return false
        val keys = changedChapters.map { ChapterPracticeScope(bank.id, it).progressKey }.toSet() +
            combinedChapterProgressKeys(bank.id, changedChapters)
        val updated = banks.toMutableList().also { it[bankIndex] = bank }
        val values = mutableMapOf(KEY_BANKS to banksToJson(updated))
        if (keys.isNotEmpty()) {
            values[KEY_PRACTICE_SEQUENTIAL_PROGRESS] = sequentialProgressToJson(practiceSequentialProgress - keys)
            values[KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS] = sequentialProgressToJson(practiceReciteSequentialProgress - keys)
        }
        if (!commitBankValues(context, values)) return false
        banks[bankIndex] = bank
        keys.forEach {
            practiceSequentialProgress.remove(it)
            practiceReciteSequentialProgress.remove(it)
        }
        if (practiceSequentialBankId in keys) practiceSequentialBankId = null
        return true
    }

    fun deleteBank(context: Context, bankId: String) {
        appContext = context.applicationContext
        val removingBank = banks.firstOrNull { it.id == bankId } ?: return
        discardOverwrite(context, bankId)
        BankAnalysisDrafts.save(context, bankId, emptyMap())
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove("batch_analysis_undo:$bankId").apply()
        val removedGroupName = normalizeBankGroupName(removingBank.groupName)
        val removingActive = activeBankId == bankId
        sequenceTrails.entries.removeAll { bankId in it.value.bankIds }
        savedRound?.getJSONArray("refs")?.let { refs ->
            if ((0 until refs.length()).any { refs.getJSONArray(it).getString(0) == bankId }) savedRound = null
        }
        banks.removeAll { it.id == bankId }
        wrongBook.removeAll { it.bankId == bankId }
        slashedQuestions.removeAll { it.bankId == bankId }
        favoriteQuestions.removeAll { it.bankId == bankId }
        practiceSequentialProgress.remove(bankId)
        practiceSequentialProgress.remove("BANK:$bankId")
        val chapterProgressKeys = (removingBank.chapters.map { it.id } + "").map { ChapterPracticeScope(bankId, it).progressKey } +
            combinedChapterProgressKeys(bankId)
        chapterProgressKeys.forEach {
            practiceSequentialProgress.remove(it)
            practiceReciteSequentialProgress.remove(it)
        }
        practiceReciteSequentialProgress.remove(bankId)
        practiceReciteSequentialProgress.remove("BANK:$bankId")
        // 单库和跨库场次均保留作答时的题目，历史记录由记录页单独删除。
        if (rememberedWrongBookScopeKey == "bank:$bankId") {
            rememberedWrongBookScopeKey = "all"
        }

        if (removingActive || banks.none { it.id == activeBankId }) {
            activeBankId = banks.firstOrNull()?.id
        }
        clampGroupSequentialProgress(removedGroupName)
        ensureValidPracticeScope()
        resetPracticeState()
        resetExam()
        persist()
    }


    fun renameBank(context: Context, bankId: String, newName: String): Boolean {
        val currentGroup = banks.firstOrNull { it.id == bankId }?.groupName ?: DEFAULT_BANK_GROUP_NAME
        return updateBankInfo(context, bankId, currentGroup, newName)
    }

    fun updateBankInfo(context: Context, bankId: String, newGroupName: String, newName: String): Boolean {
        appContext = context.applicationContext
        val index = banks.indexOfFirst { it.id == bankId }
        if (index < 0) return false
        val cleanGroupName = normalizeBankGroupName(newGroupName)
        val cleanName = uniqueBankNameForRename(
            rawName = newName.trim().ifBlank { "未命名题库" },
            groupName = cleanGroupName,
            bankId = bankId
        )
        val current = banks[index]
        val oldGroupName = normalizeBankGroupName(current.groupName)
        banks[index] = current.copy(name = cleanName, groupName = cleanGroupName)
        if (oldGroupName != cleanGroupName) {
            clampGroupSequentialProgress(oldGroupName)
            clampGroupSequentialProgress(cleanGroupName)
        }

        for (i in wrongBook.indices) {
            val entry = wrongBook[i]
            if (entry.bankId == bankId) {
                wrongBook[i] = entry.copy(bankName = cleanName)
            }
        }
        for (i in favoriteQuestions.indices) {
            val entry = favoriteQuestions[i]
            if (entry.bankId == bankId) {
                favoriteQuestions[i] = entry.copy(bankName = cleanName)
            }
        }
        for (i in studyRecords.indices) {
            val record = studyRecords[i]
            val updatedResults = record.questionResults.map { result ->
                if (result.sourceBankId == bankId) result.copy(sourceBankName = cleanName) else result
            }
            if (record.bankId == bankId || updatedResults != record.questionResults) {
                studyRecords[i] = record.copy(
                    bankName = if (record.bankId == bankId) cleanName else record.bankName,
                    questionResults = updatedResults
                )
            }
        }
        if (practiceScopeType == PRACTICE_SCOPE_GROUP && practiceScopeValue == oldGroupName && banks.none { normalizeBankGroupName(it.groupName) == oldGroupName }) {
            fallbackPracticeScopeToActiveBank()
        }
        persist()
        return true
    }

    fun updateQuestion(context: Context, bankId: String, updatedQuestion: Question): Boolean {
        appContext = context.applicationContext
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return false
        val bank = banks[bankIndex]
        val questionIndex = bank.questions.indexOfFirst { it.id == updatedQuestion.id }
        if (questionIndex < 0) return false

        val cleanQuestion = sanitizeQuestion(updatedQuestion)
        val updatedQuestions = bank.questions.toMutableList().also { it[questionIndex] = cleanQuestion }
        banks[bankIndex] = bank.withRecallQuestions(updatedQuestions)

        for (i in wrongBook.indices) {
            val entry = wrongBook[i]
            if (entry.bankId == bankId && entry.question.id == cleanQuestion.id) {
                wrongBook[i] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = cleanQuestion
                )
            }
        }

        if (activeBankId == bankId) {
            resetPracticeState()
            resetExam()
        }
        persist()
        return true
    }

    internal fun hasBankAnalysisUndo(context: Context, bankId: String): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .contains("batch_analysis_undo:$bankId")

    internal fun applyBankAnalysisDrafts(
        context: Context,
        bankId: String,
        drafts: Map<String, BankAnalysisDraft>
    ): BankAnalysisResult = writeBankAnalysis(context, bankId, drafts, undo = false)

    internal fun undoBankAnalysisBatch(context: Context, bankId: String): BankAnalysisResult {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString("batch_analysis_undo:$bankId", null)
            ?: return BankAnalysisResult(emptySet(), 0, true)
        val json = runCatching { JSONObject(stored) }.getOrNull()
            ?: return BankAnalysisResult(emptySet(), 0, false)
        val drafts = json.keys().asSequence().associateWith { id -> BankAnalysisDraft("", json.getString(id)) }
        return writeBankAnalysis(context, bankId, drafts, undo = true)
    }

    private fun writeBankAnalysis(
        context: Context,
        bankId: String,
        drafts: Map<String, BankAnalysisDraft>,
        undo: Boolean
    ): BankAnalysisResult {
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return BankAnalysisResult(emptySet(), drafts.size, false)
        val bank = banks[bankIndex]
        val replacements = buildMap {
            bank.questions.forEach { question ->
                val draft = drafts[question.id] ?: return@forEach
                val analysis = normalizeJsonMultilineText(draft.analysis).trim()
                if (undo) {
                    if (question.analysis == analysis) put(question.id, "")
                } else if (analysis.isNotEmpty() && analysis.length <= MAX_BANK_ANALYSIS_LENGTH &&
                    bankAnalysisSkipReason(question) == null && bankAnalysisFingerprint(question) == draft.fingerprint
                ) {
                    put(question.id, analysis)
                }
            }
        }
        if (replacements.isEmpty()) return BankAnalysisResult(emptySet(), drafts.size, true)

        fun patch(question: Question): Question = replacements[question.id]?.let { question.copy(analysis = it) } ?: question
        val updatedBank = bank.copy(questions = bank.questions.map(::patch))
        val updatedBanks = banks.toMutableList().also { it[bankIndex] = updatedBank }
        val updatedWrong = wrongBook.map { if (it.bankId == bankId) it.copy(question = patch(it.question)) else it }
        val updatedFavorites = favoriteQuestions.map { if (it.bankId == bankId) it.copy(question = patch(it.question)) else it }
        val undoKey = "batch_analysis_undo:$bankId"
        val changes = mapOf(
            KEY_BANKS to banksToJson(updatedBanks),
            KEY_WRONG_BOOK to wrongBookToJson(updatedWrong),
            KEY_FAVORITE_QUESTIONS to favoriteQuestionsToJson(updatedFavorites),
            undoKey to if (undo) null else JSONObject(replacements).toString()
        )
        if (!commitBankValues(context, changes)) return BankAnalysisResult(emptySet(), drafts.size, false)
        Snapshot.withMutableSnapshot {
            banks[bankIndex] = updatedBank
            updatedWrong.forEachIndexed { index, value -> if (wrongBook[index] != value) wrongBook[index] = value }
            updatedFavorites.forEachIndexed { index, value -> if (favoriteQuestions[index] != value) favoriteQuestions[index] = value }
            practiceQuestions = practiceQuestions.mapIndexed { index, question ->
                val sourceBankId = practiceSessionKeyAt(index)?.let { practiceQuestionBankIds[it] }
                if (sourceBankId == bankId) patch(question) else question
            }
            practiceAnswerResults.entries.toList().forEach { (key, result) ->
                if (practiceQuestionBankIds[key] == bankId && result.question.id in replacements) {
                    practiceAnswerResults[key] = result.copy(question = patch(result.question))
                }
            }
            val currentKey = currentPracticeSessionKey()
            if (currentKey != null && practiceQuestionBankIds[currentKey] == bankId) {
                practiceLastResult = practiceLastResult?.let { it.copy(question = patch(it.question)) }
            }
        }
        return BankAnalysisResult(replacements.keys, drafts.size - replacements.size, true)
    }

    private fun commitBankValues(context: Context, values: Map<String, String?>): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = values.keys.associateWith { prefs.getString(it, null) }
        val editor = prefs.edit()
        values.forEach { (key, value) -> editor.putString(key, value) }
        if (editor.commit()) return true
        // A failed SharedPreferences commit can still update its in-memory values.
        val rollback = prefs.edit()
        previous.forEach { (key, value) -> rollback.putString(key, value) }
        rollback.apply()
        return false
    }

    internal fun noteFor(bankId: String?, questionId: String): StudyNote? =
        banks.firstOrNull { it.id == bankId }?.studyNotes?.get(questionId)

    var recallDueSession by mutableStateOf(false)
        private set

    private fun recallFor(bankId: String, id: String) =
        banks.firstOrNull { it.id == bankId }?.recall?.get(id) ?: RecallEntry()

    // Store the small logs separately so answering a card does not re-encode every question.
    private fun updateRecall(bankId: String, id: String, entry: RecallEntry): Boolean {
        val context = appContext ?: return false
        val index = banks.indexOfFirst { it.id == bankId }
        val bank = banks.getOrNull(index) ?: return false
        if (bank.questions.none { it.id == id }) return false
        val entries = if (entry.reviews.isEmpty() && entry.masks.isEmpty()) bank.recall - id
            else bank.recall + (id to entry)
        val updated = bank.copy(recall = entries)
        val data = recallStorage(banks.toMutableList().apply { set(index, updated) })
        if (!commitBankValues(context, mapOf(KEY_RECALL to data))) return false
        banks[index] = updated
        return true
    }

    fun recallMasks(bankId: String, questionId: String, field: String, text: String): List<IntRange> {
        val mask = recallFor(bankId, questionId).masks[field] ?: return emptyList()
        return if (mask.signature == maskSignature(text) && mask.ranges.all { it.last < text.length })
            mask.ranges else emptyList()
    }

    fun saveRecallMasks(bankId: String, questionId: String, field: String, text: String, ranges: List<IntRange>): Boolean {
        if (field != "answer" && field != "analysis") return false
        val sorted = ranges.sortedBy { it.first }
        if (sorted.any { it.isEmpty() || it.first < 0 || it.last >= text.length } ||
            sorted.zipWithNext().any { (a, b) -> a.last >= b.first }) return false
        val old = recallFor(bankId, questionId)
        val masks = if (sorted.isEmpty()) old.masks - field else old.masks + (field to RecallMask(maskSignature(text), sorted))
        return updateRecall(bankId, questionId, old.copy(masks = masks))
    }

    fun recallInterval(bankId: String, questionId: String, rating: Int): String {
        val next = scheduleRecall(recallFor(bankId, questionId).card, rating, System.currentTimeMillis())
        return if (rating == 1) "10 分钟" else "${(next.due - next.last) / DAY_MILLIS} 天"
    }

    internal fun recallPaused(bankId: String, id: String) = recallFor(bankId, id).paused

    internal fun setRecallPaused(keys: Set<Pair<String, String>>, paused: Boolean): Boolean {
        val context = appContext ?: return false
        if (keys.isEmpty()) return false
        val changes = keys.groupBy({ it.first }, { it.second })
        val updated = banks.map { bank ->
            val ids = changes[bank.id] ?: return@map bank
            val entries = bank.recall.toMutableMap()
            for (id in ids) {
                val old = entries[id]?.takeIf { it.reviews.isNotEmpty() } ?: return false
                entries[id] = old.copy(paused = paused)
            }
            bank.copy(recall = entries)
        }
        if (!changes.keys.all { id -> updated.any { it.id == id } }) return false
        if (!commitBankValues(context, mapOf(KEY_RECALL to recallStorage(updated)))) return false
        updated.forEachIndexed { index, bank -> if (bank !== banks[index]) banks[index] = bank }
        return true
    }

    internal fun resetRecall(bankId: String, id: String): Boolean {
        val old = recallFor(bankId, id)
        if (!updateRecall(bankId, id, old.copy(reviews = emptyList(), paused = false))) return false
        if (isCurrentRecite(bankId, id)) reciteRatedAt.remove(practiceIndex)
        return true
    }

    fun rateRecall(bankId: String, questionId: String, rating: Int): Boolean {
        if (recallPaused(bankId, questionId)) return false
        if (rating !in 1..4) return false
        val old = recallFor(bankId, questionId)
        val isCurrent = isCurrentRecite(bankId, questionId)
        if (isCurrent && currentReciteRating(bankId, questionId) != null) return false
        val now = System.currentTimeMillis()
        if (!updateRecall(bankId, questionId, old.copy(reviews = old.reviews + (now to rating)))) return false
        if (isCurrent) reciteRatedAt[practiceIndex] = now
        return true
    }

    private fun isCurrentRecite(bankId: String, questionId: String) = practiceSessionReciteMode &&
        currentPracticeSourceBank()?.id == bankId && currentPracticeQuestion()?.id == questionId

    internal fun currentReciteRating(bankId: String, questionId: String): Int? {
        val at = reciteRatedAt[practiceIndex] ?: return null
        return recallFor(bankId, questionId).reviews.lastOrNull()?.takeIf { it.first == at }?.second
    }

    fun undoRecallRating(bankId: String, questionId: String): Boolean {
        val old = recallFor(bankId, questionId)
        if (old.reviews.isEmpty()) return false
        val isCurrent = isCurrentRecite(bankId, questionId)
        if (isCurrent && currentReciteRating(bankId, questionId) == null) return false
        if (!updateRecall(bankId, questionId, old.copy(reviews = old.reviews.dropLast(1)))) return false
        if (isCurrent) reciteRatedAt.remove(practiceIndex)
        return true
    }

    internal fun startDueRecall(items: List<PracticeQuestionSource>): Boolean {
        if (items.isEmpty() || practiceQuestions.isNotEmpty()) return false
        val batch = items.filterNot { recallPaused(it.bankId, it.question.id) }.take(20)
        if (batch.isEmpty()) return false
        return startPracticeSession(batch.size, batch.map { it.question.type }.toSet(), sourceItems = batch,
            sourceLabel = "到期背诵", randomize = false, reciteMode = true, dueRecall = true,
            sessionScopeType = if (batch.any { it.bankId != batch.first().bankId }) MULTI else PRACTICE_SCOPE_BANK,
            sessionScopeName = "到期背诵")
    }

    internal fun saveNote(bankId: String, questionId: String, note: StudyNote): Boolean {
        val context = appContext ?: return false
        val index = banks.indexOfFirst { it.id == bankId }
        if (index < 0) return false
        val bank = banks[index]
        if (bank.questions.none { it.id == questionId }) return false
        val notes = if (note.empty) bank.studyNotes - questionId else bank.studyNotes + (questionId to note)
        val updated = bank.copy(studyNotes = notes)
        val all = banks.toMutableList().apply { set(index, updated) }
        if (!commitBankValues(context, mapOf(KEY_BANKS to banksToJson(all)))) return false
        banks[index] = updated
        return true
    }

    fun replaceBankQuestions(context: Context, bankId: String, questions: List<Question>): Boolean {
        appContext = context.applicationContext
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return false

        val bank = banks[bankIndex]
        val cleanQuestions = sanitizeBank(bank.copy(questions = questions)).questions
        val questionById = cleanQuestions.associateBy { it.id }
        banks[bankIndex] = bank.withRecallQuestions(cleanQuestions).copy(studyNotes = bank.studyNotes.filterKeys { it in questionById })
        for (i in wrongBook.indices.reversed()) {
            val entry = wrongBook[i]
            if (entry.bankId == bankId) {
                val updatedQuestion = questionById[entry.question.id]
                if (updatedQuestion == null) {
                    wrongBook.removeAt(i)
                } else {
                    wrongBook[i] = entry.copy(
                        bankName = banks[bankIndex].name,
                        question = updatedQuestion
                    )
                }
            }
        }
        for (i in favoriteQuestions.indices.reversed()) {
            val entry = favoriteQuestions[i]
            if (entry.bankId != bankId) continue
            val updatedQuestion = questionById[entry.question.id]
            if (updatedQuestion == null) {
                favoriteQuestions.removeAt(i)
            } else {
                favoriteQuestions[i] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = updatedQuestion
                )
            }
        }
        val validQuestionKeys = cleanQuestions.map(::questionKey).toSet()
        slashedQuestions.removeAll { it.bankId == bankId && it.questionKey !in validQuestionKeys }
        val bankProgressKey = "BANK:$bankId"
        val legacyProgress = practiceSequentialProgress.remove(bankId)
        val savedProgress = practiceSequentialProgress[bankProgressKey] ?: legacyProgress
        savedProgress?.let { index ->
            if (cleanQuestions.isEmpty()) {
                practiceSequentialProgress.remove(bankProgressKey)
            } else {
                practiceSequentialProgress[bankProgressKey] = index.coerceIn(0, cleanQuestions.lastIndex)
            }
        }
        practiceReciteSequentialProgress[bankProgressKey]?.let { index ->
            if (cleanQuestions.isEmpty()) {
                practiceReciteSequentialProgress.remove(bankProgressKey)
            } else {
                practiceReciteSequentialProgress[bankProgressKey] = index.coerceIn(0, cleanQuestions.lastIndex)
            }
        }
        val affectedGroupKey = "GROUP:${normalizeBankGroupName(banks[bankIndex].groupName)}"
        val groupSize = banks
            .filter { normalizeBankGroupName(it.groupName) == normalizeBankGroupName(banks[bankIndex].groupName) }
            .sumOf { it.questions.count { question -> !isQuestionSlashed(it.id, question) } }
        practiceSequentialProgress[affectedGroupKey]?.let { index ->
            if (groupSize <= 0) practiceSequentialProgress.remove(affectedGroupKey)
            else practiceSequentialProgress[affectedGroupKey] = index.coerceIn(0, groupSize - 1)
        }
        practiceReciteSequentialProgress[affectedGroupKey]?.let { index ->
            if (groupSize <= 0) practiceReciteSequentialProgress.remove(affectedGroupKey)
            else practiceReciteSequentialProgress[affectedGroupKey] = index.coerceIn(0, groupSize - 1)
        }

        if (activeBankId == bankId) {
            resetPracticeState()
            resetExam()
        }
        persist()
        return true
    }

    fun deleteQuestion(context: Context, bankId: String, questionId: String): Boolean {
        appContext = context.applicationContext
        val bank = banks.firstOrNull { it.id == bankId } ?: return false
        val updatedQuestions = bank.questions.filterNot { it.id == questionId }
        if (updatedQuestions.size == bank.questions.size) return false
        return replaceBankQuestions(context, bankId, updatedQuestions)
    }

    private const val KEY_OVERWRITE = "bank_overwrite_v1"
    private var overwriteInfo by mutableStateOf<JSONObject?>(null)
    val lastBankOverwriteSnapshotLabel: String? get() = overwriteInfo?.getString("label")
    val hasBankOverwriteSnapshot: Boolean get() = overwriteInfo != null

    // 先写备用文件，再将文件编号和新题库一起提交。失败时上次撤销仍有效。
    private fun overwriteFile(context: Context, second: Boolean) =
        File(context.filesDir, if (second) "bank_overwrite_snapshot_v1_b.json" else "bank_overwrite_snapshot_v1.json")

    private fun discardOverwrite(context: Context, bankId: String? = null) {
        val info = overwriteInfo ?: return
        if (bankId != null && info.getString("bankId") != bankId) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_OVERWRITE).apply()
        overwriteInfo = null
        overwriteFile(context, info.getBoolean("second")).delete()
    }

    private fun overwriteDigest(bytes: ByteArray) = android.util.Base64.encodeToString(
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes), android.util.Base64.NO_WRAP
    )

    private fun JSONObject.referencesBank(bankId: String): Boolean {
        val refs = getJSONArray("refs")
        return (0 until refs.length()).any { refs.getJSONArray(it).getString(0) == bankId }
    }

    private fun overwriteKeys(bank: QuizBank): Set<String> = buildSet {
        add(bank.id)
        add("BANK:${bank.id}")
        add("GROUP:${normalizeBankGroupName(bank.groupName)}")
        add(ChapterPracticeScope(bank.id, "").progressKey)
        bank.chapters.forEach { add(ChapterPracticeScope(bank.id, it.id).progressKey) }
        addAll(combinedChapterProgressKeys(bank.id))
    }

    // 题序可能改变。先找到旧游标所指的题，再计算它在新范围中的位置。
    private fun remapOverwriteProgress(
        before: List<QuizBank>, after: List<QuizBank>, bankId: String, keys: Set<String>, progress: Map<String, Int>
    ): Map<String, Int> {
        val updated = progress.toMutableMap()
        for (key in keys) {
            val position = progress[key] ?: continue
            val chapters = if (key.startsWith("CHAPTER:")) {
                setOf(key.removePrefix("CHAPTER:${bankId.length}:$bankId:"))
            } else ChapterPracticeScope.combinedChapterIds(key, bankId)
            fun pool(source: List<QuizBank>) = source.asSequence().filter { bank ->
                if (key.startsWith("GROUP:")) normalizeBankGroupName(bank.groupName) == key.removePrefix("GROUP:")
                else bank.id == bankId
            }.flatMap { bank ->
                bank.questions.asSequence().filter { question ->
                    (chapters == null || question.chapterId in chapters) && !isQuestionSlashed(bank.id, question)
                }.map { bank.id to it.id }
            }
            val cursor = pool(before).elementAtOrNull(position)
            val next = pool(after).toList()
            val index = next.indexOfFirst { it == cursor }
            if (next.isEmpty()) updated.remove(key)
            else updated[key] = if (index >= 0) index else position.coerceIn(0, next.lastIndex)
        }
        return updated
    }

    private fun saveBankOverwriteSnapshot(context: Context, oldBank: QuizBank): JSONObject? {
        val bankId = oldBank.id
        val keys = overwriteKeys(oldBank)
        val root = JSONObject()
            .put("bank", banksToJson(listOf(oldBank), includeRecall = true))
            .put("wrong", wrongBookToJson(wrongBook.filter { it.bankId == bankId }))
            .put("favorites", favoriteQuestionsToJson(favoriteQuestions.filter { it.bankId == bankId }))
            .put("slashed", slashedQuestionsToJson(slashedQuestions.filter { it.bankId == bankId }))
            .put("progress", sequentialProgressToJson(practiceSequentialProgress.filterKeys { it in keys }))
            .put("recite", sequentialProgressToJson(practiceReciteSequentialProgress.filterKeys { it in keys }))
            .put("round", savedRound?.takeIf { it.referencesBank(bankId) })
            .put("trails", JSONObject().apply {
                sequenceTrails.forEach { (key, trail) -> if (bankId in trail.bankIds) put(key, trail.encode()) }
            })
        val second = overwriteInfo?.getBoolean("second") == false
        val file = overwriteFile(context, second)
        if (file.exists() && (!file.isFile || !file.delete())) return null
        val bytes = root.toString().toByteArray()
        return try {
            writeSyncedFile(file, bytes)
            if (!file.readBytes().contentEquals(bytes)) {
                file.delete()
                return null
            }
            JSONObject().put("second", second).put("bankId", bankId)
                .put("label", "${oldBank.name} · 覆盖前 ${oldBank.questions.size} 题")
                .put("digest", overwriteDigest(bytes))
        } catch (_: java.io.IOException) {
            file.delete()
            null
        }
    }

    private fun commitOverwrite(
        context: Context, index: Int, bank: QuizBank, wrong: List<WrongQuestionEntry>,
        favorites: List<FavoriteQuestionEntry>, slashed: List<SlashedQuestionEntry>,
        progress: Map<String, Int>, recite: Map<String, Int>, round: JSONObject?,
        trails: Map<String, SequenceTrail>, nextInfo: JSONObject?
    ): Boolean {
        val previous = overwriteInfo
        val updatedBanks = banks.toMutableList().also { it[index] = bank }
        val changes = mapOf(
            KEY_BANKS to banksToJson(updatedBanks),
            KEY_RECALL to recallStorage(updatedBanks),
            KEY_OVERWRITE to nextInfo?.toString(),
            KEY_WRONG_BOOK to wrongBookToJson(wrong),
            KEY_FAVORITE_QUESTIONS to favoriteQuestionsToJson(favorites),
            KEY_SLASHED_QUESTIONS to slashedQuestionsToJson(slashed),
            KEY_PRACTICE_SEQUENTIAL_PROGRESS to sequentialProgressToJson(progress),
            KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS to sequentialProgressToJson(recite),
            KEY_SAVED_ROUND to round?.toString(),
            KEY_SEQUENCE_TRAILS to JSONObject().apply {
                trails.forEach { (key, value) -> put(key, value.encode()) }
            }.toString()
        )
        if (!commitBankValues(context, changes)) {
            if (nextInfo != null) overwriteFile(context, nextInfo.getBoolean("second")).delete()
            return false
        }
        Snapshot.withMutableSnapshot {
            banks[index] = bank
            wrongBook.clear()
            wrongBook.addAll(wrong)
            favoriteQuestions.clear()
            favoriteQuestions.addAll(favorites)
            slashedQuestions.clear()
            slashedQuestions.addAll(slashed)
            practiceSequentialProgress.clear()
            practiceSequentialProgress.putAll(progress)
            practiceReciteSequentialProgress.clear()
            practiceReciteSequentialProgress.putAll(recite)
            savedRound = round
            sequenceTrails.clear()
            sequenceTrails.putAll(trails)
            overwriteInfo = nextInfo
            if (bank.id in practiceQuestionBankIds.values) resetPracticeState()
            if (bank.id in examQuestionBankIds.values) resetExam()
        }
        if (previous != null) overwriteFile(context, previous.getBoolean("second")).delete()
        return true
    }

    /**
     * 用新导入的题目覆盖已有题库：匹配上的新题继承旧题 ID，从而保留错题本、收藏、笔记与已练标记。
     *
     * 只有题型、题干、选项均一致的匹配直接继承；题干有改动、疑似否定词不同、选项不同、
     * 题型不同或同题干重复的存疑匹配，必须在 [confirmedDoubtfulIds] 中逐题确认后才继承旧题 ID，
     * 未确认的按未匹配处理（新题使用新 ID，旧题对应的错题/收藏按 [keepUnmatchedEntries] 处理）。
     * 覆盖前先保存快照；快照保存失败或持久化失败时不会修改任何现有数据。
     */
    fun overwriteBankWithImportedQuestions(
        context: Context,
        bankId: String,
        newQuestions: List<Question>,
        chapters: List<BankChapter> = emptyList(),
        keepUnmatchedEntries: Boolean = true,
        confirmedDoubtfulIds: Set<String> = emptySet()
    ): BankOverwriteOutcome {
        appContext = context.applicationContext
        if (newQuestions.isEmpty()) return BankOverwriteOutcome.Failure(BankOverwriteFailure.EMPTY_QUESTIONS)
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return BankOverwriteOutcome.Failure(BankOverwriteFailure.BANK_NOT_FOUND)
        val oldBank = banks[bankIndex]

        val alignment = BankOverwriteMatcher.align(oldBank.questions, newQuestions)
        val confidentCount = alignment.count { it != null && !it.doubtful }
        var confirmedDoubtfulCount = 0
        var skippedDoubtfulCount = 0
        val inherited = newQuestions.mapIndexed { index, question ->
            val match = alignment[index]
            val inheritedId = when {
                match == null -> null
                !match.doubtful -> oldBank.questions[match.oldIndex].id
                question.id in confirmedDoubtfulIds -> {
                    confirmedDoubtfulCount++
                    oldBank.questions[match.oldIndex].id
                }
                else -> {
                    skippedDoubtfulCount++
                    null
                }
            }
            if (inheritedId == null) {
                // 单库 JSON 可能仍使用旧 ID。未确认的题绝不能借此关联旧笔记或学习状态。
                question.copy(id = UUID.randomUUID().toString())
            } else {
                val original = oldBank.questions[requireNotNull(match).oldIndex]
                question.copy(id = inheritedId, inkStrokes = original.inkStrokes.ifEmpty { question.inkStrokes })
            }
        }
        val alignedCount = confidentCount + confirmedDoubtfulCount

        val overwriteAssets = importDirectory(context)
        val normalizedQuestions = normalizeImport(context, inherited, overwriteAssets)
        val chapterResult = withImportedChapters(
            oldBank.copy(questions = emptyList(), chapters = emptyList()),
            normalizedQuestions,
            chapters
        )
        // 文本重导会重建章节 ID，唯一同名章节沿用原 ID，以保持章节游标有效。
        val byName = oldBank.chapters.groupBy { it.title }
        val incomingIds = chapterResult.chapters.mapTo(hashSetOf()) { it.id }
        val chapterIds = chapterResult.chapters.associate { chapter ->
            val oldId = byName[chapter.title]?.singleOrNull()?.id
            chapter.id to (oldId?.takeIf { it !in incomingIds } ?: chapter.id)
        }
        val revised = chapterResult.questions.map { question ->
            chapterIds[question.chapterId]?.let { question.copy(chapterId = it) } ?: question
        }
        val cleanBank = sanitizeBank(
            oldBank.withRecallQuestions(revised).copy(
                chapters = chapterResult.chapters.map { it.copy(id = chapterIds.getValue(it.id)) },
                practicedIds = oldBank.practicedIds.intersect(chapterResult.questions.mapTo(hashSetOf()) { it.id })
            )
        )
        val newById = cleanBank.questions.associateBy { it.id }

        var keptWrongCount = 0
        var removedUnmatchedWrongCount = 0
        val updatedWrong = ArrayList<WrongQuestionEntry>(wrongBook.size)
        for (entry in wrongBook) {
            if (entry.bankId != bankId) {
                updatedWrong.add(entry)
                continue
            }
            val updated = newById[entry.question.id]
            when {
                updated != null -> {
                    updatedWrong.add(entry.copy(bankName = oldBank.name, question = updated))
                    keptWrongCount++
                }
                keepUnmatchedEntries -> {
                    updatedWrong.add(entry)
                    keptWrongCount++
                }
                else -> removedUnmatchedWrongCount++
            }
        }

        var keptFavoriteCount = 0
        var removedUnmatchedFavoriteCount = 0
        val updatedFavorites = ArrayList<FavoriteQuestionEntry>(favoriteQuestions.size)
        for (entry in favoriteQuestions) {
            if (entry.bankId != bankId) {
                updatedFavorites.add(entry)
                continue
            }
            val updated = newById[entry.question.id]
            when {
                updated != null -> {
                    updatedFavorites.add(entry.copy(bankName = oldBank.name, question = updated))
                    keptFavoriteCount++
                }
                keepUnmatchedEntries -> {
                    updatedFavorites.add(entry)
                    keptFavoriteCount++
                }
                else -> removedUnmatchedFavoriteCount++
            }
        }

        val validQuestionKeys = cleanBank.questions.map(::questionKey).toSet()
        val updatedSlashed = slashedQuestions.filter { it.bankId != bankId || it.questionKey in validQuestionKeys }

        val before = banks.toList()
        val after = before.toMutableList().also { it[bankIndex] = cleanBank }
        val keys = overwriteKeys(oldBank)
        val updatedSequentialProgress = remapOverwriteProgress(before, after, bankId, keys, practiceSequentialProgress)
        val updatedReciteProgress = remapOverwriteProgress(before, after, bankId, keys, practiceReciteSequentialProgress)
        val nextRound = savedRound?.takeUnless { it.referencesBank(bankId) }
        val info = saveBankOverwriteSnapshot(context, oldBank)
            ?: run {
                overwriteAssets.deleteRecursively()
                return BankOverwriteOutcome.Failure(BankOverwriteFailure.SNAPSHOT_FAILED)
            }
        if (!commitOverwrite(context, bankIndex, cleanBank, updatedWrong, updatedFavorites, updatedSlashed,
                updatedSequentialProgress, updatedReciteProgress, nextRound, sequenceTrails.toMap(), info)) {
            overwriteAssets.deleteRecursively()
            return BankOverwriteOutcome.Failure(BankOverwriteFailure.SAVE_FAILED)
        }
        return BankOverwriteOutcome.Success(
            BankOverwriteSummary(
                totalNew = cleanBank.questions.size,
                alignedCount = alignedCount,
                confirmedDoubtfulCount = confirmedDoubtfulCount,
                skippedDoubtfulCount = skippedDoubtfulCount,
                addedCount = cleanBank.questions.size - alignedCount,
                unmatchedOldCount = (oldBank.questions.size - alignedCount).coerceAtLeast(0),
                keptWrongCount = keptWrongCount,
                removedUnmatchedWrongCount = removedUnmatchedWrongCount,
                keptFavoriteCount = keptFavoriteCount,
                removedUnmatchedFavoriteCount = removedUnmatchedFavoriteCount
            )
        )
    }

    /** 撤销最近一次题库覆盖，恢复覆盖前的题库、错题本、收藏与斩题状态。 */
    fun undoLastBankOverwrite(context: Context): Boolean {
        val info = overwriteInfo ?: return false
        val bankId = info.getString("bankId")
        val index = banks.indexOfFirst { it.id == bankId }
        if (index < 0) return false
        val bytes = try {
            overwriteFile(context, info.getBoolean("second")).readBytes()
        } catch (_: java.io.IOException) {
            return false
        }
        // 文件由本机生成，必须与提交时逐字节一致，损坏时不允许用空集合覆盖现有记录。
        if (overwriteDigest(bytes) != info.getString("digest")) return false
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        val bank = parseBanksJson(root.getString("bank")).singleOrNull { it.id == bankId } ?: return false
        val wrong = wrongBook.filterNot { it.bankId == bankId } + parseWrongBookJson(root.getString("wrong"))
        val favorites = favoriteQuestions.filterNot { it.bankId == bankId } + parseFavoriteQuestionsJson(root.getString("favorites"))
        val slashed = slashedQuestions.filterNot { it.bankId == bankId } + parseSlashedQuestionsJson(root.getString("slashed"))
        val keys = overwriteKeys(banks[index])
        val progress = (practiceSequentialProgress - keys) + parseSequentialProgressJson(root.getString("progress"))
        val recite = (practiceReciteSequentialProgress - keys) + parseSequentialProgressJson(root.getString("recite"))
        val round = savedRound?.takeUnless { it.referencesBank(bankId) } ?: root.optJSONObject("round")?.takeIf {
            it.optString("record").isBlank() || findStudyRecord(it.optString("record")) != null
        }
        val trails = sequenceTrails.filterValues { bankId !in it.bankIds }.toMutableMap()
        val savedTrails = root.getJSONObject("trails")
        for (key in savedTrails.keys()) {
            val trail = SequenceTrail.decode(savedTrails.getJSONObject(key))
            if (trail.bankIds.all { id -> banks.any { it.id == id } }) trails[key] = trail
        }
        return commitOverwrite(context, index, bank, wrong, favorites, slashed, progress, recite, round, trails, null)
    }

    fun activeBank(): QuizBank? = banks.firstOrNull { it.id == activeBankId } ?: banks.firstOrNull()

    fun isGroupPracticeScope(): Boolean = practiceScopeType != PRACTICE_SCOPE_BANK

    private fun selectedIds(value: String = practiceScopeValue): Set<String> {
        val ids = JSONArray(value)
        return (0 until ids.length()).map { ids.getString(it) }.toSet()
    }

    fun selectBanks(ids: Collection<String>) {
        val selected = banks.map { it.id }.filter { it in ids }
        if (selected.isEmpty()) return
        if (selected.size == 1) {
            practiceScopeType = PRACTICE_SCOPE_BANK
            practiceScopeValue = selected.single()
        } else {
            practiceScopeType = MULTI
            practiceScopeValue = JSONArray(selected).toString()
        }
        persist()
    }

    fun currentPracticeScopeKey(): String {
        ensureValidPracticeScope()
        if (practiceScopeType == MULTI) return "MULTI:$practiceScopeValue"
        return if (practiceScopeType == PRACTICE_SCOPE_GROUP) {
            "GROUP:${normalizeBankGroupName(practiceScopeValue)}"
        } else {
            "BANK:${currentPracticeScopeBank()?.id.orEmpty()}"
        }
    }

    fun currentPracticeScopeLabel(): String {
        ensureValidPracticeScope()
        if (practiceScopeType == MULTI) {
            val selected = currentPracticeScopeBanks()
            return selected.take(2).joinToString("、") { it.name } + if (selected.size > 2) "等" else ""
        }
        return if (practiceScopeType == PRACTICE_SCOPE_GROUP) {
            normalizeBankGroupName(practiceScopeValue)
        } else {
            currentPracticeScopeBank()?.name ?: "暂无题库"
        }
    }

    fun currentPracticeScopeSummary(): String {
        val scopeBanks = currentPracticeScopeBanks()
        val total = scopeBanks.sumOf { bank -> bank.questions.count { !isQuestionSlashed(bank.id, it) } }
        return if (isGroupPracticeScope()) {
            "${scopeBanks.size} 个题库 · $total 题"
        } else {
            "$total 题"
        }
    }

    fun currentPracticeScopeBanks(): List<QuizBank> {
        ensureValidPracticeScope()
        if (practiceScopeType == MULTI) return selectedIds().let { ids -> banks.filter { it.id in ids } }
        return if (practiceScopeType == PRACTICE_SCOPE_GROUP) {
            val cleanGroup = normalizeBankGroupName(practiceScopeValue)
            banks.filter { normalizeBankGroupName(it.groupName) == cleanGroup }
        } else {
            listOfNotNull(currentPracticeScopeBank())
        }
    }

    private fun currentPracticeScopeBank(): QuizBank? {
        val scoped = banks.firstOrNull { it.id == practiceScopeValue }
        return scoped ?: activeBank()
    }

    fun activePracticePoolSources(bank: QuizBank? = null): List<PracticeQuestionSource> {
        val scopeBanks = bank?.let(::listOf) ?: currentPracticeScopeBanks()
        return scopeBanks.flatMap { sourceBank ->
            sourceBank.questions
                .filterNot { isQuestionSlashed(sourceBank.id, it) }
                .map { question ->
                    PracticeQuestionSource(
                        bankId = sourceBank.id,
                        bankName = sourceBank.name,
                        groupName = normalizeBankGroupName(sourceBank.groupName),
                        question = question
                    )
                }
        }
    }

    fun currentPracticeQuestion(): Question? {
        val questions = activePracticeQuestions()
        if (questions.isEmpty()) return null
        val minIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchStartIndex() else 0
        val maxIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchEndIndex() else questions.lastIndex
        val safeIndex = practiceIndex.coerceIn(minIndex, maxIndex)
        if (safeIndex != practiceIndex) practiceIndex = safeIndex
        return questions[safeIndex]
    }

    fun currentPracticeSessionKey(): String? = practiceSessionKeyAt(practiceIndex)

    fun matchingIndexes(exam: Boolean): List<Int> {
        val questions = if (exam) examQuestions else practiceQuestions
        val current = if (exam) examIndex else practiceIndex
        val group = questions.getOrNull(current)?.matchingGroupId ?: return emptyList()
        if (group.isBlank()) return emptyList()
        fun bank(i: Int) = if (exam) examQuestionBankIds[examKey(questions[i])]
            else practiceSessionKeyAt(i)?.let { practiceQuestionBankIds[it] }
        val range = if (!exam && practiceMode == PRACTICE_MODE_BATCH)
            practiceCurrentBatchStartIndex()..practiceCurrentBatchEndIndex() else questions.indices
        return range.filter { questions[it].matchingGroupId == group && bank(it) == bank(current) }
    }

    fun practiceSessionKeyAt(index: Int): String? = practiceQuestionSessionKeys.getOrNull(index)

    fun currentPracticeSourceBank(): QuizBank? = bankForPracticeIndex(practiceIndex)

    fun canSlashCurrentPracticeQuestion(): Boolean {
        if (!practiceSlashEnabled || currentPracticeQuestion() == null) return false
        return practiceSourceLabel !in setOf("错题本", "今日复习", "收藏夹")
    }

    fun activePracticeQuestions(): List<Question> {
        return practiceQuestions.ifEmpty { activePracticePoolQuestions() }
    }

    fun activePracticePoolQuestions(bank: QuizBank? = null): List<Question> {
        return activePracticePoolSources(bank).map { it.question }
    }

    fun chapterPracticeSources(scope: ChapterPracticeScope): List<PracticeQuestionSource> {
        val bank = banks.firstOrNull { it.id == scope.bankId } ?: return emptyList()
        if (scope.titleIn(bank) == null) return emptyList()
        return activePracticePoolSources(bank).filter { it.question.chapterId in scope.chapterIds }
    }

    private fun combinedChapterProgressKeys(bankId: String, changedChapters: Set<String>? = null): Set<String> {
        return (practiceSequentialProgress.keys + practiceReciteSequentialProgress.keys + listOfNotNull(practiceSequentialBankId))
            .filterTo(mutableSetOf()) { key ->
                val ids = ChapterPracticeScope.combinedChapterIds(key, bankId)
                ids != null && (changedChapters == null || ids.any { it in changedChapters })
            }
    }

    fun practiceAvailableQuestionCount(bank: QuizBank? = null): Int = activePracticePoolSources(bank).size

    fun sequentialPracticeProgressValue(progressKey: String, reciteMode: Boolean = practiceReciteModeEnabled): Int {
        val progress = if (reciteMode) practiceReciteSequentialProgress else practiceSequentialProgress
        return (progress[progressKey] ?: 0).coerceAtLeast(0)
    }

    fun sequentialPracticeProgressIndex(
        bank: QuizBank? = null,
        allowedTypes: Set<QuestionType> = QuestionType.values().toSet(),
        reciteMode: Boolean = practiceReciteModeEnabled,
        chapter: ChapterPracticeScope? = null,
        judgeAnswer: String? = null
    ): Int {
        if (reciteMode && judgeAnswer != null) return 0
        val sourceSize = sequentialPracticeSource(bank, allowedTypes, chapter).size
        if (sourceSize <= 0 || progressFilter != 0) return 0
        val progressKey = chapter?.progressKey ?: sequentialProgressKey(bank)
        return sequentialPracticeProgressValue(progressKey, reciteMode).coerceIn(0, sourceSize - 1)
    }

    fun sequentialPracticeRangePreview(
        questionCount: Int,
        allowedTypes: Set<QuestionType>,
        startMode: String = SEQUENTIAL_START_LAST,
        customStartNumber: Int = 1,
        bank: QuizBank? = null,
        reciteMode: Boolean = practiceReciteModeEnabled,
        chapter: ChapterPracticeScope? = null,
        judgeAnswer: String? = null
    ): Pair<Int, Int>? {
        val filterAnswer = judgeAnswer.takeIf { reciteMode }
        val source = sequentialPracticeSource(bank, allowedTypes, chapter, filterAnswer)
        if (source.isEmpty()) return null
        val startIndex = resolveSequentialPracticeStartIndex(
            progressKey = chapter?.progressKey ?: sequentialProgressKey(bank),
            sourceSize = source.size,
            startMode = reciteStartMode(startMode, filterAnswer),
            customStartNumber = customStartNumber,
            reciteMode = reciteMode
        )
        val count = questionCount.coerceIn(1, source.size)
        val endIndex = source.sequentialEnd(startIndex, count, startMode)
        return (startIndex + 1) to (endIndex + 1)
    }

    fun startRandomPracticeRangeSession(
        range: IntRange,
        allowedTypes: Set<QuestionType>,
        practiceMode: String = PRACTICE_MODE_INSTANT,
        batchGroupSize: Int = preferredPracticeBatchGroupSize(),
        chapter: ChapterPracticeScope? = null,
        sourceLabel: String = currentPracticeScopeLabel(),
        reciteMode: Boolean = practiceReciteModeEnabled,
        bank: QuizBank? = null,
        judgeAnswer: String? = null
    ): Boolean {
        // Match the 1-based order used by sequential practice after scope and type filtering.
        val source = sequentialPracticeSource(bank, allowedTypes, chapter, judgeAnswer.takeIf { reciteMode })
        if (range.isEmpty() || range.first < 1 || range.last > source.size) return false
        val candidates = source.subList(range.first - 1, range.last)
        return startPracticeSession(
            questionCount = candidates.size,
            allowedTypes = allowedTypes,
            sourceItems = candidates,
            sourceLabel = sourceLabel,
            randomize = true,
            practiceMode = practiceMode,
            batchGroupSize = batchGroupSize.coerceIn(1, candidates.size),
            sessionScopeType = if (bank != null || chapter != null) PRACTICE_SCOPE_BANK else practiceScopeType,
            sessionScopeName = sourceLabel,
            reciteMode = reciteMode
        )
    }

    fun startSequentialPracticeSession(
        questionCount: Int,
        allowedTypes: Set<QuestionType>,
        startMode: String = SEQUENTIAL_START_LAST,
        customStartNumber: Int = 1,
        practiceMode: String = PRACTICE_MODE_INSTANT,
        batchGroupSize: Int = preferredPracticeBatchGroupSize(),
        chapter: ChapterPracticeScope? = null,
        sourceLabel: String = currentPracticeScopeLabel(),
        reciteMode: Boolean = practiceReciteModeEnabled,
        bank: QuizBank? = null,
        judgeAnswer: String? = null,
        wholeRange: Boolean = false,
        restart: Boolean = false
    ): Boolean {
        val filterAnswer = judgeAnswer.takeIf { reciteMode }
        val source = sequentialPracticeSource(bank, allowedTypes, chapter, filterAnswer)
        if (source.isEmpty()) return false
        val progressKey = chapter?.progressKey ?: sequentialProgressKey(bank)
        val useReciteProgress = reciteMode
        val full = wholeRange && !reciteMode && practiceMode == PRACTICE_MODE_INSTANT &&
            progressFilter == 0 && questionCount >= source.size
        val startIndex = resolveSequentialPracticeStartIndex(
            progressKey = progressKey,
            sourceSize = source.size,
            startMode = reciteStartMode(startMode, filterAnswer),
            customStartNumber = customStartNumber,
            reciteMode = useReciteProgress
        )
        val count = questionCount.coerceIn(1, source.size)
        val selectedSources = if (full) source else source.subList(startIndex, source.sequentialEnd(startIndex, count, startMode) + 1)
        if (selectedSources.isEmpty()) return false
        val started = startPracticeSession(
            questionCount = selectedSources.size,
            allowedTypes = allowedTypes.ifEmpty { objectiveQuestionTypes() },
            sourceItems = selectedSources,
            sourceLabel = sourceLabel,
            randomize = false,
            practiceMode = practiceMode,
            batchGroupSize = batchGroupSize.coerceIn(1, selectedSources.size),
            sessionScopeType = if (bank != null || chapter != null) PRACTICE_SCOPE_BANK else practiceScopeType,
            sessionScopeName = sourceLabel,
            reciteMode = reciteMode
        )
        if (started) {
            if (full) {
                val key = SequenceTrail.key(progressKey, allowedTypes)
                activeTrailKey = key
                if (restart) {
                    sequenceTrails.remove(key)
                    practiceSequentialProgress.remove(progressKey)
                    persist()
                } else {
                    restoreSequenceTrail(key, startMode, startIndex)
                }
                return true
            }
            val nextIndex = startIndex + selectedSources.size
            practiceSequentialBankId = progressKey.takeIf { progressFilter == 0 && filterAnswer == null }
            practiceSequentialStartIndex = startIndex
            sequentialTotal = source.size
            practiceSequentialUsesReciteProgress = useReciteProgress
            practiceSequentialNextIndexAfterComplete = if (nextIndex >= source.size) 0 else nextIndex
        }
        return started
    }

    fun resetSequentialPracticeProgress(
        context: Context,
        bankId: String = "",
        reciteMode: Boolean = practiceReciteModeEnabled
    ) {
        appContext = context.applicationContext
        val key = if (bankId.isNotBlank()) "BANK:$bankId" else currentPracticeScopeKey()
        val progress = if (reciteMode) practiceReciteSequentialProgress else practiceSequentialProgress
        progress[key] = 0
        persist()
    }

    private fun List<PracticeQuestionSource>.sequentialEnd(start: Int, count: Int, mode: String): Int {
        var end = (start + count - 1).coerceAtMost(lastIndex)
        if (mode == SEQUENTIAL_START_CUSTOM || !this[end].question.isMatching) return end
        val tail = this[end]
        while (end < lastIndex && this[end + 1].bankId == tail.bankId &&
            this[end + 1].question.matchingGroupId == tail.question.matchingGroupId) end++
        return end
    }

    // Filtered recitation uses its own numbering and must not consume the full bank's bookmark.
    private fun reciteStartMode(mode: String, judgeAnswer: String?): String =
        if (judgeAnswer != null && mode == SEQUENTIAL_START_LAST) SEQUENTIAL_START_FIRST else mode

    private fun sequentialPracticeSource(
        bank: QuizBank?,
        allowedTypes: Set<QuestionType>,
        chapter: ChapterPracticeScope? = null,
        judgeAnswer: String? = null
    ): List<PracticeQuestionSource> {
        val selectedTypes = allowedTypes.ifEmpty { objectiveQuestionTypes() }
        val pool = if (chapter == null) activePracticePoolSources(bank) else chapterPracticeSources(chapter)
        return filterProgress(pool).filter { it.question.type in selectedTypes && it.question.matchesJudgeAnswer(judgeAnswer) }
    }

    private fun sequentialProgressKey(bank: QuizBank?): String {
        return bank?.let { "BANK:${it.id}" } ?: currentPracticeScopeKey()
    }

    private fun resolveSequentialPracticeStartIndex(
        progressKey: String,
        sourceSize: Int,
        startMode: String,
        customStartNumber: Int,
        reciteMode: Boolean
    ): Int {
        if (sourceSize <= 0) return 0
        if (progressFilter != 0 && startMode == SEQUENTIAL_START_LAST) return 0
        return when (startMode) {
            SEQUENTIAL_START_FIRST -> 0
            SEQUENTIAL_START_CUSTOM -> (customStartNumber - 1).coerceIn(0, sourceSize - 1)
            else -> sequentialPracticeProgressValue(progressKey, reciteMode).coerceIn(0, sourceSize - 1)
        }
    }

    fun startPracticeSession(
        questionCount: Int,
        allowedTypes: Set<QuestionType>,
        sourceQuestions: List<Question>? = null,
        sourceLabel: String = "",
        randomize: Boolean = true,
        practiceMode: String = PRACTICE_MODE_INSTANT,
        batchGroupSize: Int = preferredPracticeBatchGroupSize(),
        sourceBankIds: Map<String, String>? = null,
        sourceItems: List<PracticeQuestionSource>? = null,
        sessionScopeType: String? = null,
        sessionScopeName: String? = null,
        reciteMode: Boolean = false,
        searchRound: Boolean = false,
        dueRecall: Boolean = false
    ): Boolean {
        val selectedTypes = allowedTypes.ifEmpty { objectiveQuestionTypes() }
        val fallbackBank = activeBank()
        val rawItems = when {
            sourceItems != null -> sourceItems
            sourceQuestions != null -> sourceQuestions.map { question ->
                val bankId = sourceBankIds?.get(question.id) ?: fallbackBank?.id.orEmpty()
                val bank = banks.firstOrNull { it.id == bankId } ?: fallbackBank
                PracticeQuestionSource(
                    bankId = bank?.id.orEmpty(),
                    bankName = bank?.name.orEmpty(),
                    groupName = normalizeBankGroupName(bank?.groupName),
                    question = question
                )
            }
            else -> activePracticePoolSources()
        }
        val filteredItems = rawItems.filter { it.question.type in selectedTypes }
        if (filteredItems.isEmpty()) return false
        val count = questionCount.coerceIn(1, filteredItems.size)
        val selectedItems = if (filteredItems.any { it.question.isMatching }) {
            val seen = if (practicePreferUnseenEnabled && randomize) banks.associate { it.id to it.practicedIds } else emptyMap()
            filteredItems.pickGroups(count, randomize, seen, shuffleMatchingChildren = true)
        } else if (randomize) {
            val randomizedItems = if (practicePreferUnseenEnabled) {
                val practiced = banks.associate { it.id to it.practicedIds }
                val (unseenItems, seenItems) = filteredItems.partition { item ->
                    item.question.id !in practiced[item.bankId].orEmpty()
                }
                unseenItems.shuffled() + seenItems.shuffled()
            } else {
                filteredItems.shuffled()
            }
            randomizedItems.take(count)
        } else {
            filteredItems.take(count)
        }
        if (activeTrailKey != null) finishPracticeSessionIfNeeded()
        practiceConfig = null
        activeTrailKey = null
        carriedAnswers = emptySet()
        practiceQuestions = selectedItems.map { it.question }
        practiceQuestionSessionKeys = buildPracticeSessionKeys(selectedItems)
        practiceSourceLabel = sourceLabel.ifBlank { currentPracticeScopeLabel() }
        isSearchRound = searchRound
        practiceIndex = 0
        selectedAnswer = emptyList()
        practiceLastResult = null
        practiceSessionReciteMode = reciteMode
        recallDueSession = reciteMode && dueRecall
        this.practiceMode = if (reciteMode) PRACTICE_MODE_INSTANT else normalizePracticeMode(practiceMode)
        practiceBatchSubmitted = false
        batchReviewWrongOnly = this.practiceMode == PRACTICE_MODE_BATCH && batchWrongOnlyDefault
        practiceBatchGroupSize = batchGroupSize.coerceIn(1, selectedItems.size)
        practiceBatchGroupStartIndex = 0
        practiceSessionResults.clear()
        practiceAnswerResults.clear()
        practiceDraftAnswers.clear()
        practiceQuestionBankIds.clear()
        practiceOptionShuffleSeed = System.currentTimeMillis()
        selectedItems.forEachIndexed { index, item ->
            val sessionKey = practiceQuestionSessionKeys[index]
            if (item.bankId.isNotBlank()) practiceQuestionBankIds[sessionKey] = item.bankId
        }
        practiceSessionScopeType = when {
            !sessionScopeType.isNullOrBlank() -> normalizePracticeScopeType(sessionScopeType)
            sourceItems == null && sourceQuestions == null -> practiceScopeType
            else -> null
        }
        practiceSessionScopeName = sessionScopeName?.takeIf { it.isNotBlank() } ?: when {
            practiceSessionScopeType in listOf(PRACTICE_SCOPE_GROUP, MULTI) -> {
                if (sourceItems == null && sourceQuestions == null) currentPracticeScopeLabel() else practiceSourceLabel
            }
            selectedItems.map { it.bankId }.distinct().size == 1 -> selectedItems.firstOrNull()?.bankName
            else -> practiceSourceLabel
        }
        continuedRecordId = null
        sessionShuffle = practiceOptionShuffleEnabled
        practiceTime.reset()
        practiceStartedAt = System.currentTimeMillis()
        practiceSequentialBankId = null
        practiceSequentialStartIndex = null
        sequentialTotal = 0
        reciteVisited.clear()
        reciteRatedAt.clear()
        practiceSequentialUsesReciteProgress = false
        practiceSequentialNextIndexAfterComplete = null
        return true
    }

    private fun practiceHistoryKey(bankId: String, questionId: String): String = "$bankId#$questionId"

    fun filterProgress(items: List<PracticeQuestionSource>, filter: Int = progressFilter): List<PracticeQuestionSource> {
        if (filter == 0) return items
        val seen = banks.associate { it.id to it.practicedIds }
        return items.filter { (it.question.id in seen[it.bankId].orEmpty()) == (filter == 2) }
    }

    private fun rememberAttempts(records: List<StudyRecord>) {
        val byBank = mutableMapOf<String, MutableSet<String>>()
        records.forEach { record ->
            record.questionResults.filter { it.hasAnswer() }.forEach { result ->
                val id = result.sourceBankId ?: record.bankId
                if (id != null) byBank.getOrPut(id) { mutableSetOf() }.add(result.question.id)
            }
        }
        banks.forEachIndexed { index, bank ->
            val added = byBank[bank.id] ?: return@forEachIndexed
            if (!bank.practicedIds.containsAll(added)) banks[index] = bank.copy(practicedIds = bank.practicedIds + added)
        }
    }

    // Group membership affects presentation only. Each record remains an independent attempt.
    internal var practiceConfig: String? = null

    internal fun mergePracticeRecords(ids: Set<String>): String? {
        val selected = studyRecords.filter { it.id in ids }
        if (ids.size < 2 || selected.size != ids.size) return "请至少选择两条完整的练习记录。"
        if (selected.any { it.isExamRecord }) return "考试记录不能合并，请只选择练习。"
        if (selected.any { it.practiceConfig.isNullOrBlank() }) return "缺少完整的练习配置，无法核对这些记录。"
        if (selected.any { it.practiceConfig != selected.first().practiceConfig }) return "练习配置不同，请检查范围、题型、题量和练习方式。"
        val existing = selected.mapNotNull { it.practiceGroupId }.toSet()
        if (studyRecords.any { it.practiceGroupId in existing && it.id !in ids }) return "请选中原组的全部记录，或先解除合并。"
        return savePracticeGroup(ids, UUID.randomUUID().toString())
    }

    internal fun splitPracticeRecords(group: String): String? =
        savePracticeGroup(studyRecords.filter { it.practiceGroupId == group }.map { it.id }.toSet(), null)

    private fun savePracticeGroup(ids: Set<String>, group: String?): String? {
        val failure = "保存失败，已保留原记录。"
        val context = appContext ?: return failure
        val updated = studyRecords.map { if (it.id in ids) it.copy(practiceGroupId = group) else it }
        if (!commitBankValues(context, mapOf(KEY_STUDY_RECORDS to studyRecordsToJson(updated)))) return failure
        updated.forEachIndexed { index, record -> if (record !== studyRecords[index]) studyRecords[index] = record }
        return null
    }

    fun deleteRecords(ids: Set<String>) {
        if (studyRecords.removeAll { it.id in ids }) persist()
    }

    private fun buildPracticeSessionKeys(items: List<PracticeQuestionSource>): List<String> {
        val occurrences = mutableMapOf<String, Int>()
        return items.map { item ->
            val base = "${item.bankId}#${item.question.id}"
            val occurrence = occurrences.getOrDefault(base, 0)
            occurrences[base] = occurrence + 1
            if (occurrence == 0) base else "$base#$occurrence"
        }
    }

    fun startWrongBookPractice(
        entries: List<WrongQuestionEntry> = reviewDueWrongEntries(),
        includeMastered: Boolean = false,
        sourceLabel: String = "错题本"
    ): Boolean {
        val selectedEntries = entries
            .filter { includeMastered || it.status != WrongStatus.MASTERED.label }
            .filterNot { isQuestionSlashed(it.bankId, it.question) }
        val sourceItems = selectedEntries
            .distinctBy { it.bankId + "#" + it.question.id }
            .map { entry ->
                PracticeQuestionSource(
                    bankId = entry.bankId,
                    bankName = entry.bankName,
                    groupName = banks.firstOrNull { it.id == entry.bankId }?.groupName ?: DEFAULT_BANK_GROUP_NAME,
                    question = entry.question
                )
            }
        if (sourceItems.isEmpty()) return false
        return startPracticeSession(
            questionCount = sourceItems.size,
            allowedTypes = QuestionType.values().toSet(),
            sourceItems = sourceItems,
            sourceLabel = sourceLabel,
            randomize = false
        )
    }

    fun startTodayWrongBookReview(): Boolean {
        val entries = todayWrongBookSmartReviewEntries()
        if (entries.isEmpty()) return false
        return startWrongBookPractice(
            entries = entries,
            includeMastered = true,
            sourceLabel = "今日复习"
        )
    }

    /** Persist pen annotations without resetting the practice/exam session or its answers. */
    fun saveQuestionInkAnnotations(question: Question, strokes: List<InkStroke>, fromExam: Boolean): Boolean {
        if (!InkGeometry.withinLimits(strokes)) return false
        val bank = if (fromExam) {
            bankForExamQuestion(question)
        } else if (practiceQuestions.getOrNull(practiceIndex)?.id == question.id) {
            bankForPracticeIndex(practiceIndex)
        } else {
            bankForPracticeQuestion(question)
        }
        val bankId = bank?.id ?: return false
        val bankIndex = banks.indexOfFirst { it.id == bankId }
        if (bankIndex < 0) return false
        val questionIndex = banks[bankIndex].questions.indexOfFirst { it.id == question.id }
        if (questionIndex < 0) return false
        val updated = banks[bankIndex].questions[questionIndex].copy(inkStrokes = strokes)
        banks[bankIndex] = banks[bankIndex].copy(
            questions = banks[bankIndex].questions.toMutableList().also { it[questionIndex] = updated }
        )
        practiceQuestions = practiceQuestions.mapIndexed { index, existing ->
            val sourceId = practiceSessionKeyAt(index)?.let { practiceQuestionBankIds[it] }
            if (existing.id == question.id && (sourceId == null || sourceId == bankId)) updated else existing
        }
        examQuestions = examQuestions.map { existing ->
            val key = examKey(existing)
            val sourceId = examQuestionBankIds[key]
            if (existing.id == question.id && (sourceId == null || sourceId == bankId)) {
                examKeys[updated] = key
                updated
            } else existing
        }
        for (index in wrongBook.indices) {
            val entry = wrongBook[index]
            if (entry.bankId == bankId && entry.question.id == question.id) {
                wrongBook[index] = entry.copy(question = updated)
            }
        }
        for (index in favoriteQuestions.indices) {
            val entry = favoriteQuestions[index]
            if (entry.bankId == bankId && entry.question.id == question.id) {
                favoriteQuestions[index] = entry.copy(question = updated)
            }
        }
        // Ink edits are debounced by the controller; do not block the UI thread on disk I/O.
        return runCatching {
            val context = appContext ?: return false
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_BANKS, banksToJson(banks))
                .putString(KEY_WRONG_BOOK, wrongBookToJson(wrongBook))
                .putString(KEY_FAVORITE_QUESTIONS, favoriteQuestionsToJson(favoriteQuestions))
                .apply()
            true
        }.getOrDefault(false)
    }

    fun updateCurrentPracticeQuestion(updated: Question): Boolean {
        val current = currentPracticeQuestion() ?: return false
        if (updated.copy(analysis = current.analysis) == current) {
            return updated.analysis == current.analysis || replacePracticeAnalysis(updated.analysis)
        }
        val targetBank = bankForPracticeQuestion(current) ?: return false
        val bankIndex = banks.indexOfFirst { it.id == targetBank.id }
        if (bankIndex < 0) return false
        val questionIndex = banks[bankIndex].questions.indexOfFirst { it.id == current.id }
        if (questionIndex < 0) return false

        val sanitizedUpdated = sanitizeQuestion(
            updated.copy(
                id = current.id,
                number = current.number,
                type = current.type,
                category = current.category,
                images = current.images,
                score = current.score
            )
        )

        val updatedQuestions = banks[bankIndex].questions.toMutableList()
        updatedQuestions[questionIndex] = sanitizedUpdated
        banks[bankIndex] = banks[bankIndex].withRecallQuestions(updatedQuestions)

        val currentIndex = practiceIndex.coerceIn(0, practiceQuestions.lastIndex)
        practiceQuestions = practiceQuestions.toMutableList().also { it[currentIndex] = sanitizedUpdated }
        val currentSessionKey = practiceSessionKeyAt(currentIndex).orEmpty()
        val mappedBankId = practiceQuestionBankIds[currentSessionKey] ?: targetBank.id
        for (index in wrongBook.indices) {
            val entry = wrongBook[index]
            if (entry.bankId == mappedBankId && entry.question.id == current.id) {
                wrongBook[index] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = sanitizedUpdated
                )
            }
        }
        for (index in favoriteQuestions.indices) {
            val entry = favoriteQuestions[index]
            if (entry.bankId == mappedBankId && entry.question.id == current.id) {
                favoriteQuestions[index] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = sanitizedUpdated
                )
            }
        }

        practiceSessionResults.remove(currentSessionKey)
        practiceAnswerResults.remove(currentSessionKey)
        carriedAnswers = carriedAnswers - currentSessionKey
        practiceDraftAnswers.remove(currentSessionKey)
        if (practiceLastResult?.question?.id == current.id) practiceLastResult = null
        selectedAnswer = emptyList()
        persist()
        return true
    }

    fun updateCurrentPracticeQuestionAnalysis(analysis: String): Boolean {
        val normalizedAnalysis = normalizeJsonMultilineText(analysis).trim()
        if (normalizedAnalysis.isBlank()) return false
        val previous = currentPracticeQuestion()?.analysis ?: return false
        return replacePracticeAnalysis(com.yiqiu.shirohaquiz.importer.model.OptionPictures.replaceWords(previous, normalizedAnalysis))
    }

    private fun replacePracticeAnalysis(normalizedAnalysis: String): Boolean {
        val current = currentPracticeQuestion() ?: return false
        val targetBank = bankForPracticeQuestion(current) ?: return false
        val bankIndex = banks.indexOfFirst { it.id == targetBank.id }
        if (bankIndex < 0) return false
        val questionIndex = banks[bankIndex].questions.indexOfFirst { it.id == current.id }
        if (questionIndex < 0) return false

        val sourceQuestion = banks[bankIndex].questions[questionIndex]
        val updatedQuestion = sourceQuestion.copy(analysis = normalizedAnalysis)
        val updatedQuestions = banks[bankIndex].questions.toMutableList()
        updatedQuestions[questionIndex] = updatedQuestion
        banks[bankIndex] = banks[bankIndex].copy(questions = updatedQuestions)

        practiceQuestions = practiceQuestions.mapIndexed { index, practiceQuestion ->
            val sessionKey = practiceSessionKeyAt(index).orEmpty()
            val sourceBankId = practiceQuestionBankIds[sessionKey] ?: targetBank.id
            if (sourceBankId == targetBank.id && practiceQuestion.id == current.id) {
                updatedQuestion
            } else {
                practiceQuestion
            }
        }

        practiceQuestionSessionKeys.forEach { sessionKey ->
            val sourceBankId = practiceQuestionBankIds[sessionKey] ?: targetBank.id
            val existing = practiceAnswerResults[sessionKey]
            if (sourceBankId == targetBank.id && existing?.question?.id == current.id) {
                practiceAnswerResults[sessionKey] = existing.copy(question = updatedQuestion)
            }
        }
        practiceLastResult = practiceLastResult?.let { existing ->
            if (existing.question.id == current.id) existing.copy(question = updatedQuestion) else existing
        }

        for (index in wrongBook.indices) {
            val entry = wrongBook[index]
            if (entry.bankId == targetBank.id && entry.question.id == current.id) {
                wrongBook[index] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = updatedQuestion
                )
            }
        }
        for (index in favoriteQuestions.indices) {
            val entry = favoriteQuestions[index]
            if (entry.bankId == targetBank.id && entry.question.id == current.id) {
                favoriteQuestions[index] = entry.copy(
                    bankName = banks[bankIndex].name,
                    question = updatedQuestion
                )
            }
        }

        persist()
        return true
    }

    fun completePracticeSession() {
        finishPracticeSessionIfNeeded(advanceSequentialProgress = true)
        resetPracticeState()
    }

    internal fun restartWholeSequence() {
        val key = activeTrailKey ?: return
        finishPracticeSessionIfNeeded(saveNow = false)
        sequenceTrails.remove(key)
        practiceSequentialProgress.remove(key.substringBeforeLast('|'))
        carriedAnswers = emptySet()
        continuedRecordId = null
        practiceAnswerResults.clear()
        practiceSessionResults.clear()
        practiceDraftAnswers.clear()
        practiceTime.reset()
        practiceStartedAt = System.currentTimeMillis()
        practiceOptionShuffleSeed = System.currentTimeMillis()
        sessionShuffle = practiceOptionShuffleEnabled
        goToPracticeQuestion(0)
        persist()
    }

    // The search page may no longer exist after resuming a saved round from the practice tab.
    fun repeatSearchRound(): Boolean {
        if (!isSearchRound) return false
        val byId = banks.associateBy { it.id }
        val items = practiceQuestions.mapIndexedNotNull { index, question ->
            val key = practiceSessionKeyAt(index) ?: return@mapIndexedNotNull null
            val bankId = practiceQuestionBankIds[key] ?: return@mapIndexedNotNull null
            val bank = byId[bankId] ?: return@mapIndexedNotNull null
            if (isQuestionSlashed(bank.id, question)) return@mapIndexedNotNull null
            PracticeQuestionSource(bank.id, bank.name, bank.groupName, question)
        }
        val label = practiceSourceLabel
        val mode = practiceMode
        val recite = practiceSessionReciteMode
        val size = practiceBatchGroupSize
        val scopeType = practiceSessionScopeType
        completePracticeSession()
        return startPracticeSession(
            questionCount = items.size, allowedTypes = items.map { it.question.type }.toSet(),
            sourceItems = items, sourceLabel = label, randomize = false,
            practiceMode = mode, batchGroupSize = size, reciteMode = recite,
            sessionScopeType = scopeType, sessionScopeName = label, searchRound = true
        )
    }

    fun endPracticeSession() {
        finishPracticeSessionIfNeeded(advanceSequentialProgress = false)
        resetPracticeState()
    }

    // Fixed ranges and non-sequential sessions still use the single saved round.
    private val sequenceTrails = mutableStateMapOf<String, SequenceTrail>()
    private var activeTrailKey: String? = null
    private var carriedAnswers: Set<String> = emptySet()
    val isWholeSequence get() = activeTrailKey != null

    internal fun sequenceCursor(scope: String, types: Set<QuestionType>, items: List<PracticeQuestionSource>): Int? {
        val trail = sequenceTrails[SequenceTrail.key(scope, types)] ?: return null
        return items.indexOfFirst { "${it.bankId}#${it.question.id}" == trail.cursor }.coerceAtLeast(0)
    }

    private fun restoreSequenceTrail(key: String, mode: String, start: Int) {
        val trail = sequenceTrails[key]
        if (trail == null) {
            goToPracticeQuestion(start)
            return
        }
        sessionShuffle = trail.shuffle
        practiceOptionShuffleSeed = trail.seed
        val savedIds = trail.records.toHashSet()
        val results = mutableMapOf<String, StudyQuestionResult>()
        for (record in studyRecords) {
            if (record.id !in savedIds) continue
            for (result in record.questionResults) {
                val bankId = result.sourceBankId ?: record.bankId ?: continue
                results.putIfAbsent(practiceHistoryKey(bankId, result.question.id), result)
            }
        }
        practiceQuestionSessionKeys.forEachIndexed { index, id ->
            val result = results[id] ?: return@forEachIndexed
            val question = practiceQuestions[index]
            if (question.sameAttemptAs(result.question)) {
                practiceAnswerResults[id] = result.copy(question = question)
                practiceSessionResults[id] = result.correct
            }
        }
        carriedAnswers = practiceAnswerResults.keys.toSet()
        val cursor = practiceQuestionSessionKeys.indexOf(trail.cursor)
        val target = if (mode != SEQUENTIAL_START_LAST) start else if (cursor >= 0) cursor
            else practiceQuestionSessionKeys.indexOfFirst { it !in carriedAnswers }.coerceAtLeast(0)
        val draftIndex = practiceQuestionSessionKeys.indexOf(trail.draftKey)
        if (draftIndex >= 0 && trail.draftKey !in carriedAnswers &&
            roundSignature(listOf(practiceQuestions[draftIndex])) == trail.draftSignature) {
            practiceDraftAnswers[trail.draftKey] = trail.draft
            practiceTime.restore(trail.draftKey, trail.elapsed)
        }
        goToPracticeQuestion(target)
    }

    private fun saveSequenceTrail(key: String, recordId: String?, saveDraft: Boolean) {
        val current = currentPracticeSessionKey() ?: return
        val previous = sequenceTrails[key]
        val cursor = if (current !in practiceAnswerResults) current else
            practiceQuestionSessionKeys.firstOrNull { it !in practiceAnswerResults } ?: current
        val draft = saveDraft && current !in practiceAnswerResults
        val previousIds = previous?.records.orEmpty()
        val recordIds = if (recordId == null || previousIds.lastOrNull() == recordId) previousIds else previousIds + recordId
        sequenceTrails[key] = SequenceTrail(
            recordIds, cursor, practiceOptionShuffleSeed, sessionShuffle, practiceQuestionBankIds.values.distinct(),
            if (draft) current else "",
            if (draft) roundSignature(listOf(practiceQuestions[practiceIndex])) else "",
            if (draft) selectedAnswer.toList() else emptyList(),
            if (draft) practiceTime.read(current) ?: 0L else 0L
        )
    }

    private var savedRound by mutableStateOf<JSONObject?>(null)
    private var continuedRecordId by mutableStateOf<String?>(null)
    var sessionShuffle by mutableStateOf(false)
        private set

    val savedRoundLabel: String?
        get() = savedRound?.let { round ->
            val mode = when {
                round.getBoolean("recite") -> "背题"
                round.getString("mode") == PRACTICE_MODE_BATCH -> "批量做题"
                else -> "即时反馈"
            }
            val number = round.optInt("offset", 0) + round.getInt("index") + 1
            "${round.getString("label")} · $mode · 第 $number 题"
        }

    private fun roundSignature(questions: List<Question>): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        for (q in questions) {
            // Edits to notes and explanations should not invalidate answers.
            val fields = JSONArray().put(q.type.name).put(q.question).put(q.number)
                .put(q.options.toString()).put(q.answer.toString()).put(q.blankAnswers.toString())
                .put(q.clozeItems.toString()).put(q.chapterId)
            digest.update(fields.toString().toByteArray())
        }
        return android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
    }

    private fun captureRound(): JSONObject {
        val refs = JSONArray()
        val submitted = JSONArray()
        val drafts = JSONObject()
        val times = JSONObject()
        practiceQuestionSessionKeys.forEachIndexed { index, key ->
            refs.put(JSONArray().put(practiceQuestionBankIds[key]).put(practiceQuestions[index].id))
            if (key in practiceAnswerResults) submitted.put(index)
            practiceDraftAnswers[key]?.let { drafts.put(index.toString(), JSONArray(it)) }
            practiceTime.read(key)?.let { times.put(index.toString(), it) }
        }
        return JSONObject()
            .put("refs", refs).put("signature", roundSignature(practiceQuestions))
            .put("submitted", submitted).put("record", continuedRecordId)
            .put("drafts", drafts).put("selection", JSONArray(selectedAnswer)).put("times", times)
            .put("index", practiceIndex).put("label", practiceSourceLabel)
            .put("scope", practiceSessionScopeType).put("scopeName", practiceSessionScopeName)
            .put("practiceConfig", practiceConfig)
            .put("searchRound", isSearchRound)
            .put("dueRecall", recallDueSession)
            .put("reciteRatedAt", JSONObject().apply {
                reciteRatedAt.forEach { (index, time) -> put(index.toString(), time) }
            })
            .put("mode", practiceMode).put("recite", practiceSessionReciteMode)
            .put("batchSize", practiceBatchGroupSize).put("batchStart", practiceBatchGroupStartIndex)
            .put("batchSubmitted", practiceBatchSubmitted).put("visited", JSONArray(reciteVisited.keys.toList()))
            .put("batchWrongOnly", batchReviewWrongOnly)
            .put("seed", practiceOptionShuffleSeed).put("shuffle", sessionShuffle)
            .put("progressKey", practiceSequentialBankId).put("offset", practiceSequentialStartIndex)
            .put("total", sequentialTotal).put("next", practiceSequentialNextIndexAfterComplete)
    }

    fun discardSavedRound() {
        savedRound = null
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.remove(KEY_SAVED_ROUND)?.apply()
    }

    fun resumeSavedRound(): Boolean {
        val round = savedRound ?: return false
        val refs = round.getJSONArray("refs")
        val record = findStudyRecord(round.optString("record"))
        val submitted = round.getJSONArray("submitted")
        val results = record?.questionResults.orEmpty()
        if (results.size != submitted.length()) return false
        val source = mutableMapOf<String, Map<String, Question>>()
        val bankMap = banks.associateBy { it.id }
        val items = (0 until refs.length()).map { index ->
            val ref = refs.getJSONArray(index)
            val bank = bankMap[ref.getString(0)] ?: return false
            val questions = source.getOrPut(bank.id) { bank.questions.associateBy { it.id } }
            val question = questions[ref.getString(1)] ?: return false
            if (isQuestionSlashed(bank.id, question)) return false
            PracticeQuestionSource(bank.id, bank.name, bank.groupName, question)
        }
        if (items.isEmpty() || roundSignature(items.map { it.question }) != round.getString("signature")) return false
        results.forEachIndexed { i, result ->
            val item = items.getOrNull(submitted.getInt(i)) ?: return false
            if (item.question.id != result.question.id || item.bankId != result.sourceBankId) return false
        }
        if (!startPracticeSession(
                questionCount = items.size, allowedTypes = items.map { it.question.type }.toSet(),
                sourceItems = items, sourceLabel = round.getString("label"), randomize = false,
                practiceMode = round.getString("mode"), batchGroupSize = round.getInt("batchSize"),
                sessionScopeType = round.optString("scope"), sessionScopeName = round.optString("scopeName"),
                reciteMode = round.getBoolean("recite"), searchRound = round.optBoolean("searchRound"),
                dueRecall = round.optBoolean("dueRecall")
            )) return false
        continuedRecordId = record?.id
        practiceConfig = round.optString("practiceConfig").ifBlank { null }
        practiceSequentialBankId = round.optString("progressKey").ifBlank { null }
        practiceSequentialStartIndex = round.optInt("offset", -1).takeIf { it >= 0 }
        practiceSequentialUsesReciteProgress = practiceSessionReciteMode
        practiceSequentialNextIndexAfterComplete = round.optInt("next", -1).takeIf { it >= 0 }
        sequentialTotal = round.getInt("total")
        sessionShuffle = round.getBoolean("shuffle")
        practiceOptionShuffleSeed = round.getLong("seed")
        practiceBatchGroupStartIndex = round.getInt("batchStart")
        practiceBatchSubmitted = round.getBoolean("batchSubmitted")
        batchReviewWrongOnly = round.optBoolean("batchWrongOnly", false)
        val visits = round.getJSONArray("visited")
        for (i in 0 until visits.length()) reciteVisited[visits.getInt(i)] = true
        val ratings = round.optJSONObject("reciteRatedAt")
        val drafts = round.getJSONObject("drafts")
        val times = round.getJSONObject("times")
        practiceQuestionSessionKeys.forEachIndexed { i, key ->
            ratings?.optLong(i.toString())?.takeIf { it > 0 }?.let { at ->
                val item = items[i]
                if (bankMap[item.bankId]?.recall?.get(item.question.id)?.reviews?.lastOrNull()?.first == at)
                    reciteRatedAt[i] = at
            }
            drafts.optJSONArray(i.toString())?.let { practiceDraftAnswers[key] = parseOrderedStringArray(it) }
            practiceTime.restore(key, times.optLong(i.toString(), 0))
        }
        results.forEachIndexed { i, result ->
            val index = submitted.getInt(i)
            val key = practiceQuestionSessionKeys[index]
            practiceAnswerResults[key] = result.copy(question = items[index].question)
            practiceSessionResults[key] = result.correct
        }
        goToPracticeQuestion(round.getInt("index"))
        selectedAnswer = parseOrderedStringArray(round.getJSONArray("selection"))
        discardSavedRound()
        return true
    }

    fun canSaveRound() = practiceQuestions.isNotEmpty() && practiceSessionScopeType != null &&
        practiceQuestionSessionKeys.all { it in practiceQuestionBankIds }

    fun saveAndExitPractice() {
        saveSequentialProgressForPracticeExit()
        finishPracticeSessionIfNeeded(advanceSequentialProgress = false, saveNow = false, saveDraft = true)
        if (!isWholeSequence && canSaveRound()) savedRound = captureRound()
        resetPracticeState()
        persist()
    }

    fun nextQuestion() {
        val questions = activePracticeQuestions()
        if (questions.isEmpty()) return
        val maxIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchEndIndex() else questions.lastIndex
        practiceIndex = (practiceIndex + 1).coerceAtMost(maxIndex)
        restorePracticeSelectionForCurrentQuestion()
    }

    fun previousQuestion() {
        val questions = activePracticeQuestions()
        if (questions.isEmpty()) return
        val minIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchStartIndex() else 0
        practiceIndex = (practiceIndex - 1).coerceAtLeast(minIndex)
        restorePracticeSelectionForCurrentQuestion()
    }

    fun openWrongQuestion(entry: WrongQuestionEntry) {
        val bank = banks.firstOrNull { it.id == entry.bankId } ?: return
        val index = bank.questions.indexOfFirst { it.id == entry.question.id }
        if (index >= 0) {
            if (isWholeSequence) endPracticeSession()
            activeBankId = bank.id
            practiceQuestions = listOf(bank.questions[index])
            practiceSourceLabel = "错题本"
            isSearchRound = false
            practiceIndex = 0
            selectedAnswer = emptyList()
            practiceLastResult = null
            practiceMode = PRACTICE_MODE_INSTANT
            practiceSessionReciteMode = false
            recallDueSession = false
            practiceBatchSubmitted = false
            practiceBatchGroupSize = 10
            practiceBatchGroupStartIndex = 0
            practiceSessionResults.clear()
            practiceAnswerResults.clear()
            practiceDraftAnswers.clear()
            practiceQuestionBankIds.clear()
            practiceQuestionSessionKeys = listOf("${entry.bankId}#${entry.question.id}")
            practiceQuestionBankIds[practiceQuestionSessionKeys.first()] = entry.bankId
            practiceSessionScopeType = PRACTICE_SCOPE_BANK
            practiceSessionScopeName = bank.name
            continuedRecordId = null
            sessionShuffle = practiceOptionShuffleEnabled
            practiceTime.reset()
            practiceStartedAt = System.currentTimeMillis()
        }
    }

    fun removeWrongQuestion(entry: WrongQuestionEntry) {
        wrongBook.removeAll { it.bankId == entry.bankId && it.question.id == entry.question.id }
        persist()
    }

    fun markWrongQuestionMastered(entry: WrongQuestionEntry, mastered: Boolean = true) {
        val index = wrongBook.indexOfFirst { it.bankId == entry.bankId && it.question.id == entry.question.id }
        if (index < 0) return
        val now = System.currentTimeMillis()
        val current = wrongBook[index]
        wrongBook[index] = if (mastered) {
            val nextReviewLevel = current.reviewLevel.coerceAtLeast(2)
            current.copy(
                status = WrongStatus.MASTERED.label,
                lastCorrectAt = now,
                lastReviewedAt = now,
                reviewLevel = nextReviewLevel,
                nextReviewAt = nextReviewTimeForLevel(now, nextReviewLevel)
            )
        } else {
            current.copy(
                status = WrongStatus.NOT_MASTERED.label,
                streakCorrectCount = 0,
                lastReviewedAt = now,
                reviewLevel = 0,
                nextReviewAt = startOfDay(now)
            )
        }
        persist()
    }

    fun wrongBookEntriesForCurrentScope(): List<WrongQuestionEntry> {
        // 题库范围已改由错题本页面临时选择。旧设置字段仅保留数据兼容，不再裁剪全局错题数据。
        return wrongBook.toList()
    }

    fun currentWrongBookScopeLabel(): String = "全部题库"

    fun reviewDueWrongEntries(): List<WrongQuestionEntry> {
        return wrongBookEntriesForCurrentScope()
            .filter { it.status != WrongStatus.MASTERED.label }
            .filterNot { isQuestionSlashed(it.bankId, it.question) }
    }

    fun todayWrongBookSmartReviewEntries(now: Long = System.currentTimeMillis()): List<WrongQuestionEntry> {
        if (!wrongBookSmartReviewEnabled) return emptyList()
        return wrongBookEntriesForCurrentScope()
            .filterNot { isQuestionSlashed(it.bankId, it.question) }
            .filter { entry -> isWrongEntryDueForSmartReview(entry, now) }
            .sortedWith(
                compareBy<WrongQuestionEntry> { if (it.status == WrongStatus.MASTERED.label) 1 else 0 }
                    .thenBy { it.nextReviewAt ?: 0L }
                    .thenByDescending { it.wrongCount }
                    .thenByDescending { it.lastWrongAt }
            )
    }

    fun todayWrongBookSmartReviewSummary(now: Long = System.currentTimeMillis()): WrongBookSmartReviewSummary {
        val entries = todayWrongBookSmartReviewEntries(now)
        return WrongBookSmartReviewSummary(
            total = entries.size,
            notMastered = entries.count { it.status != WrongStatus.MASTERED.label },
            masteredReview = entries.count { it.status == WrongStatus.MASTERED.label }
        )
    }

    fun todayWrongBookSmartReviewCount(): Int = todayWrongBookSmartReviewSummary().total

    fun wrongBookActiveCount(): Int = reviewDueWrongEntries().size

    fun clearWrongBook() {
        wrongBook.clear()
        persist()
    }

    fun clearWrongBookForCurrentScope() {
        // 保留旧 API 兼容调用；页面已自行处理具体题库清空，因此这里统一视为全部范围。
        clearWrongBook()
    }

    fun slashedQuestionCount(bankId: String): Int {
        val bank = banks.firstOrNull { it.id == bankId } ?: return 0
        val validKeys = bank.questions.map(::questionKey).toSet()
        return slashedQuestions.count { it.bankId == bankId && it.questionKey in validKeys }
    }

    fun slashedQuestionsForBank(bankId: String): List<Question> {
        val bank = banks.firstOrNull { it.id == bankId } ?: return emptyList()
        val slashedKeys = slashedKeysByBank[bankId] ?: return emptyList()
        return bank.questions.filter { questionKey(it) in slashedKeys }
    }

    internal fun availablePracticeCount(bank: QuizBank): Int {
        val keys = slashedKeysByBank[bank.id] ?: return bank.questions.size
        return bank.questions.count { questionKey(it) !in keys }
    }

    fun isQuestionSlashed(bankId: String, question: Question): Boolean {
        if (slashedQuestions.isEmpty()) return false
        val keys = slashedKeysByBank[bankId] ?: return false
        return questionKey(question) in keys
    }

    fun slashCurrentPracticeQuestion(context: Context): Boolean {
        appContext = context.applicationContext
        val question = currentPracticeQuestion() ?: return false
        val bank = currentPracticeSourceBank() ?: return false
        val key = questionKey(question)
        val now = System.currentTimeMillis()
        if (slashedQuestions.none { it.bankId == bank.id && it.questionKey == key }) {
            slashedQuestions.add(0, SlashedQuestionEntry(bank.id, key, now))
        }

        val currentIndex = practiceIndex
        val currentSessionKey = practiceSessionKeyAt(currentIndex).orEmpty()
        practiceQuestions = practiceQuestions.toMutableList().also { if (currentIndex in it.indices) it.removeAt(currentIndex) }
        practiceQuestionSessionKeys = practiceQuestionSessionKeys.toMutableList().also { if (currentIndex in it.indices) it.removeAt(currentIndex) }
        practiceSessionResults.remove(currentSessionKey)
        practiceAnswerResults.remove(currentSessionKey)
        practiceDraftAnswers.remove(currentSessionKey)
        practiceQuestionBankIds.remove(currentSessionKey)
        practiceLastResult = null
        selectedAnswer = emptyList()

        if (practiceQuestions.isEmpty()) {
            practiceIndex = 0
            practiceBatchSubmitted = false
            practiceBatchGroupStartIndex = 0
        } else {
            practiceIndex = currentIndex.coerceAtMost(practiceQuestions.lastIndex)
            if (practiceMode == PRACTICE_MODE_BATCH) {
                practiceBatchGroupStartIndex = practiceBatchGroupStartIndex.coerceAtMost(practiceQuestions.lastIndex)
                if (practiceIndex < practiceCurrentBatchStartIndex()) practiceIndex = practiceCurrentBatchStartIndex()
                if (practiceIndex > practiceCurrentBatchEndIndex()) practiceIndex = practiceCurrentBatchEndIndex()
            }
            restorePracticeSelectionForCurrentQuestion()
        }

        persist()
        return true
    }

    fun restoreSlashedQuestion(context: Context, bankId: String, question: Question): Boolean {
        appContext = context.applicationContext
        val key = questionKey(question)
        val removed = slashedQuestions.removeAll { it.bankId == bankId && it.questionKey == key }
        if (removed) persist()
        return removed
    }

    fun isQuestionFavorited(bankId: String, question: Question): Boolean {
        return favoriteQuestions.any { it.bankId == bankId && it.question.id == question.id }
    }

    fun isCurrentPracticeQuestionFavorited(): Boolean {
        val question = currentPracticeQuestion() ?: return false
        val bank = bankForPracticeQuestion(question) ?: return false
        return isQuestionFavorited(bank.id, question)
    }

    fun toggleCurrentPracticeFavorite(context: Context): Boolean {
        appContext = context.applicationContext
        val question = currentPracticeQuestion() ?: return false
        val bank = bankForPracticeQuestion(question) ?: return false
        val index = favoriteQuestions.indexOfFirst { it.bankId == bank.id && it.question.id == question.id }
        if (index >= 0) {
            favoriteQuestions.removeAt(index)
        } else {
            favoriteQuestions.add(
                0,
                FavoriteQuestionEntry(
                    bankId = bank.id,
                    bankName = bank.name,
                    question = question,
                    favoritedAt = System.currentTimeMillis()
                )
            )
        }
        persist()
        return true
    }

    fun removeFavoriteQuestion(entry: FavoriteQuestionEntry) {
        favoriteQuestions.removeAll { it.bankId == entry.bankId && it.question.id == entry.question.id }
        persist()
    }

    fun startFavoritePractice(entries: List<FavoriteQuestionEntry> = favoriteQuestions): Boolean {
        val selectedEntries = entries.distinctBy { it.bankId + "#" + it.question.id }
        val sourceItems = selectedEntries.map { entry ->
            PracticeQuestionSource(
                bankId = entry.bankId,
                bankName = entry.bankName,
                groupName = banks.firstOrNull { it.id == entry.bankId }?.groupName ?: DEFAULT_BANK_GROUP_NAME,
                question = entry.question
            )
        }
        if (sourceItems.isEmpty()) return false
        return startPracticeSession(
            questionCount = sourceItems.size,
            allowedTypes = QuestionType.values().toSet(),
            sourceItems = sourceItems,
            sourceLabel = "收藏夹",
            randomize = false
        )
    }

    fun toggleAnswer(key: String, multiple: Boolean) {
        val nextAnswer = if (multiple) {
            if (selectedAnswer.contains(key)) selectedAnswer - key else selectedAnswer + key
        } else {
            listOf(key)
        }
        updateCurrentPracticeAnswer(nextAnswer)
    }

    fun updatePracticeTextAnswer(text: String) {
        updateCurrentPracticeAnswer(listOf(text))
    }

    fun updatePracticeClozeAnswer(index: Int, key: String) {
        val question = currentPracticeQuestion() ?: return
        if (question.type != QuestionType.CLOZE || index !in question.clozeItems.indices) return
        val item = question.clozeItems[index]
        if (item.options.none { it.key.equals(key, ignoreCase = true) }) return
        val next = ClozeSupport.padAnswers(selectedAnswer, question.clozeItems.size).toMutableList()
        next[index] = key.uppercase()
        updateCurrentPracticeAnswer(next)
    }

    fun updatePracticeBlankAnswer(index: Int, text: String) {
        val question = currentPracticeQuestion() ?: return
        if (!MultiBlankSupport.hasStructuredAnswers(question)) return
        val count = question.blankAnswers.size
        if (index !in 0 until count) return
        val next = MultiBlankSupport.padUserAnswers(selectedAnswer, count).toMutableList()
        next[index] = text
        updateCurrentPracticeAnswer(next)
    }

    private fun updateCurrentPracticeAnswer(answer: List<String>) {
        val question = currentPracticeQuestion()
        val normalizedAnswer = if (question?.type == QuestionType.CLOZE) {
            ClozeSupport.padAnswers(answer, question.clozeItems.size)
        } else if (question != null && MultiBlankSupport.hasStructuredAnswers(question)) {
            MultiBlankSupport.padUserAnswers(answer, question.blankAnswers.size)
        } else {
            answer.map { it.trim() }.filter { it.isNotBlank() }
        }
        selectedAnswer = normalizedAnswer
        if ((practiceMode == PRACTICE_MODE_BATCH && !practiceBatchSubmitted) || question?.isMatching == true) {
            val sessionKey = currentPracticeSessionKey()
            if (question != null && sessionKey != null) {
                if (normalizedAnswer.none { it.isNotBlank() }) {
                    practiceDraftAnswers.remove(sessionKey)
                } else {
                    practiceDraftAnswers[sessionKey] = normalizedAnswer
                }
            }
        }
    }

    fun setPracticeNextRequiresResult(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceNextRequiresResult = enabled
        persist()
    }

    fun setRememberPracticeSettingsEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        rememberPracticeSettingsEnabled = enabled
        persist()
    }

    fun setRememberExamSettingsEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        rememberExamSettingsEnabled = enabled
        persist()
    }

    fun setSwipeNavigationEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        swipeNavigationEnabled = enabled
        persist()
    }

    fun setPracticeAutoSubmitEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceAutoSubmitEnabled = enabled
        persist()
    }

    fun setPracticeAutoNextEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceAutoNextEnabled = enabled
        persist()
    }

    fun setPracticeBatchAutoNextEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceBatchAutoNextEnabled = enabled
        persist()
    }

    fun setBatchWrongOnlyDefault(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        batchWrongOnlyDefault = enabled
        persist()
    }

    fun setPracticeReciteModeEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceReciteModeEnabled = enabled
        persist()
    }

    internal fun setReciteOptions(context: Context, mode: String, memory: Boolean) {
        appContext = context.applicationContext
        reciteRevealMode = mode
        reciteMemoryEnabled = memory
        persist()
    }

    fun setPracticeSlashEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceSlashEnabled = enabled
        persist()
    }

    fun setPracticeQuickEditEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceQuickEditEnabled = enabled
        persist()
    }

    fun setPracticeOptionShuffleEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceOptionShuffleEnabled = enabled
        persist()
    }

    fun setPracticePreferUnseenEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practicePreferUnseenEnabled = enabled
        persist()
    }

    fun setScreenReaderAssistEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        screenReaderAssistEnabled = enabled
        persist()
    }

    fun setExamAutoNextEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        examAutoNextEnabled = enabled
        persist()
    }

    fun setExamOptionShuffleEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        examOptionShuffleEnabled = enabled
        persist()
    }

    fun setWrongBookSmartReviewEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        wrongBookSmartReviewEnabled = enabled
        persist()
    }

    fun setWrongBookScopeMode(context: Context, mode: String) {
        appContext = context.applicationContext
        wrongBookScopeMode = normalizeWrongBookScopeMode(mode)
        persist()
    }

    fun setWrongBookAdvancedReviewSettingsEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        wrongBookAdvancedReviewSettingsEnabled = enabled
        persist()
    }

    fun setRememberWrongBookStateEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        rememberWrongBookStateEnabled = enabled
        if (!enabled) resetRememberedWrongBookState()
        persistWrongBookRememberedStatePreferences()
    }

    fun rememberedWrongBookTypes(): Set<QuestionType> {
        return rememberedWrongBookTypeNames
            .split(',')
            .mapNotNull { raw -> runCatching { QuestionType.valueOf(raw.trim()) }.getOrNull() }
            .toSet()
    }

    fun rememberWrongBookState(
        context: Context,
        scopeKey: String,
        filter: String,
        sort: String,
        types: Set<QuestionType>,
        reviewCountMode: String,
        customCount: Int
    ) {
        if (!rememberWrongBookStateEnabled) return
        appContext = context.applicationContext
        rememberedWrongBookScopeKey = normalizeRememberedWrongBookScopeKey(scopeKey, banks)
        rememberedWrongBookFilter = normalizeRememberedWrongBookFilter(filter)
        rememberedWrongBookSort = normalizeRememberedWrongBookSort(sort)
        rememberedWrongBookTypeNames = types
            .map { it.name }
            .sorted()
            .joinToString(",")
        rememberedWrongBookReviewCountMode = normalizeRememberedWrongBookReviewCountMode(reviewCountMode)
        rememberedWrongBookCustomCount = customCount.coerceAtLeast(1)
        persistWrongBookRememberedStatePreferences()
    }

    fun setPreferredPracticeMode(context: Context, mode: String) {
        appContext = context.applicationContext
        practiceReciteModeEnabled = false
        preferredPracticeMode = normalizePracticeMode(mode)
        persist()
    }

    fun setPreferredPracticeBatchSize(context: Context, mode: String, customSize: Int? = null) {
        appContext = context.applicationContext
        preferredPracticeBatchSizeMode = normalizePracticeBatchSizeMode(mode)
        customSize?.let { preferredPracticeBatchCustomSize = it.coerceAtLeast(1) }
        persist()
    }

    fun preferredPracticeTypes(): Set<QuestionType> {
        if (preferredPracticeTypeNames.isBlank()) return emptySet()
        return preferredPracticeTypeNames
            .split(',')
            .mapNotNull { raw -> runCatching { QuestionType.valueOf(raw.trim()) }.getOrNull() }
            .toSet()
    }

    fun rememberPracticeSettings(
        context: Context,
        questionCountMode: String? = null,
        customQuestionCount: Int? = null,
        orderMode: String? = null,
        types: Set<QuestionType>? = null,
        practiceMode: String? = null,
        batchSizeMode: String? = null,
        customBatchSize: Int? = null
    ) {
        if (!rememberPracticeSettingsEnabled) return
        appContext = context.applicationContext
        questionCountMode?.let { preferredPracticeQuestionCountMode = normalizePracticeCountMode(it) }
        customQuestionCount?.let { preferredPracticeCustomQuestionCount = it.coerceAtLeast(1) }
        orderMode?.let { preferredPracticeOrderMode = normalizePracticeOrderMode(it) }
        practiceMode?.let { preferredPracticeMode = normalizePracticeMode(it) }
        batchSizeMode?.let { preferredPracticeBatchSizeMode = normalizePracticeBatchSizeMode(it) }
        customBatchSize?.let { preferredPracticeBatchCustomSize = it.coerceAtLeast(1) }
        types?.let { selectedTypes ->
            preferredPracticeTypeNames = selectedTypes
                .map { it.name }
                .sorted()
                .joinToString(",")
        }
        persist()
    }

    fun preferredExamTypeCountTexts(typeAvailableCounts: Map<QuestionType, Int>): Map<QuestionType, String> {
        val savedCounts = decodeQuestionTypeTextMap(preferredExamTypeCountsText)
        return QuestionType.values().associateWith { type ->
            val max = typeAvailableCounts[type] ?: 0
            val count = savedCounts[type]?.toIntOrNull()?.coerceIn(0, max) ?: 0
            count.toString()
        }
    }

    fun preferredExamTypeScoreTexts(): Map<QuestionType, String> {
        val savedScores = decodeQuestionTypeTextMap(preferredExamTypeScoresText)
        return QuestionType.values().associateWith { type ->
            val saved = savedScores[type]?.takeIf { it.toDoubleOrNull() != null }
            saved ?: (defaultExamTypeScores()[type] ?: 1.0).toPreferenceNumberText()
        }
    }

    fun rememberExamSettings(
        context: Context,
        questionCountMode: String? = null,
        customQuestionCount: Int? = null,
        durationMinutes: Int? = null,
        groupMode: String? = null,
        typeCountTexts: Map<QuestionType, String>? = null,
        typeScoreTexts: Map<QuestionType, String>? = null
    ) {
        if (!rememberExamSettingsEnabled) return
        appContext = context.applicationContext
        questionCountMode?.let { preferredExamQuestionCountMode = normalizeExamCountMode(it) }
        customQuestionCount?.let { preferredExamCustomQuestionCount = it.coerceAtLeast(1) }
        durationMinutes?.let { preferredExamDurationMinutes = it.coerceIn(1, 999) }
        groupMode?.let { preferredExamGroupMode = normalizeExamGroupMode(it) }
        typeCountTexts?.let { preferredExamTypeCountsText = encodeQuestionTypeTextMap(it) }
        typeScoreTexts?.let { preferredExamTypeScoresText = encodeQuestionTypeTextMap(it) }
        persist()
    }

    fun setStartupSplashEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        startupSplashEnabled = enabled
        persist()
        saveStartupAppearance(context)
    }

    fun setDarkThemeEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        followSystem = false
        darkThemeEnabled = enabled
        persist()
        saveStartupAppearance(context)
    }

    fun setCardAnimationEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        cardAnimationEnabled = enabled
        persist()
    }

    fun setShirohaModeEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        shirohaModeEnabled = enabled
        persist()
        saveStartupAppearance(context)
        LauncherIconSwitcher.applyShirohaMode(context, enabled)
    }

    internal fun setTabletNavigation(context: Context, mode: TabletNavigation) {
        tabletNavigation = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_TABLET_NAVIGATION_MODE, mode.name)
            .remove(KEY_TABLET_SIDE_NAVIGATION_ENABLED)
            .apply()
    }

    fun rememberInkVisibility(visible: Boolean) {
        inkVisible = visible
        requireNotNull(appContext).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_INK_VISIBLE, visible).apply()
    }

    fun setPhoneInkAnnotationsEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        phoneInkAnnotationsEnabled = enabled
        persist()
    }

    fun setQuestionFontSizeMode(context: Context, mode: String) {
        appContext = context.applicationContext
        questionFontSizeMode = normalizeReadingSizeMode(mode)
        persist()
    }

    fun setOptionFontSizeMode(context: Context, mode: String) {
        appContext = context.applicationContext
        optionFontSizeMode = normalizeReadingSizeMode(mode)
        persist()
    }

    fun setCompactOptionsEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        compactOptionsEnabled = enabled
        persist()
    }

    fun setFixedPracticeActions(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        fixedPracticeActions = enabled
        persist()
    }

    fun setPracticeQuestionFade(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        practiceQuestionFade = enabled
        persist()
    }

    fun setCodeHighlightEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        codeHighlightEnabled = enabled
        persist()
    }

    fun questionFontSizeSp(): Int = when (questionFontSizeMode) {
        "small" -> 18
        "large" -> 26
        else -> 22
    }

    fun questionLineHeightSp(): Int = when (questionFontSizeMode) {
        "small" -> 25
        "large" -> 34
        else -> 29
    }

    fun optionFontSizeSp(): Int = when (optionFontSizeMode) {
        "small" -> 14
        "large" -> 19
        else -> 16
    }

    fun optionLineHeightSp(): Int = when (optionFontSizeMode) {
        "small" -> 19
        "large" -> 25
        else -> 21
    }

    private fun aiKeyStore(context: Context): AiApiKeyStore = AiApiKeyStore(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), SecureSecretStore(context)
    )

    internal var aiHeaders: Map<String, String> = emptyMap()
        private set

    internal fun headersFor(address: String, provider: String = aiProvider): Map<String, String> =
        if (address.trim() == aiApiBaseUrl && provider == aiProvider) aiHeaders else emptyMap()

    fun setAiInterfaceConfig(
        context: Context,
        provider: String,
        apiBaseUrl: String,
        apiKey: String,
        modelName: String,
        headers: Map<String, String> = headersFor(apiBaseUrl, provider)
    ): Boolean {
        val configuration = AiKeyConfiguration(provider.ifBlank { "DeepSeek" }, apiBaseUrl.trim(), modelName.trim(),
            com.yiqiu.shirohaquiz.ai.AiHeaders.validate(headers.toList()))
        val result = aiKeyStore(context).save(apiKey, configuration)
        aiCredentialWarning = result.warning
        if (!result.success) return false
        appContext = context.applicationContext
        aiHeaders = configuration.headers
        aiProvider = provider.ifBlank { "DeepSeek" }
        aiApiBaseUrl = apiBaseUrl.trim()
        aiApiKey = apiKey.trim()
        aiModelName = modelName.trim()
        persist()
        return true
    }

    fun setAiRefactorEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiRefactorEnabled = enabled
        persist()
    }

    fun setAiReviewEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiReviewEnabled = enabled
        persist()
    }

    fun setAiAnalysisEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiAnalysisEnabled = enabled
        persist()
    }

    fun setAiSingleQuestionAnalysisEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiSingleQuestionAnalysisEnabled = enabled
        persist()
    }

    fun setAiMissingAnswerReferenceEnabled(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiMissingAnswerReferenceEnabled = enabled
        persist()
    }

    fun setAiOnlyAnomaly(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiOnlyAnomaly = enabled
        persist()
    }

    fun setAiRequireConfirm(context: Context, enabled: Boolean) {
        appContext = context.applicationContext
        aiRequireConfirm = enabled
        persist()
    }

    fun setAiProcessingLimits(context: Context, maxQuestions: Int, timeoutSeconds: Int) {
        appContext = context.applicationContext
        aiMaxQuestions = maxQuestions.coerceIn(5, 100)
        aiTimeoutSeconds = timeoutSeconds.coerceIn(15, 180)
        persist()
    }

    fun setAiRefactorMaxChars(context: Context, maxChars: Int) {
        appContext = context.applicationContext
        aiRefactorMaxChars = maxChars.coerceIn(5000, 80000)
        persist()
    }

    fun clearAiConfig(context: Context): Boolean {
        val result = aiKeyStore(context).clear()
        aiCredentialWarning = result.warning
        if (!result.success) return false
        appContext = context.applicationContext
        aiHeaders = emptyMap()
        aiApiBaseUrl = ""
        aiApiKey = ""
        aiModelName = ""
        aiRefactorEnabled = false
        aiReviewEnabled = false
        aiAnalysisEnabled = false
        aiSingleQuestionAnalysisEnabled = false
        aiMissingAnswerReferenceEnabled = false
        persist()
        return true
    }

    fun isAiConfigured(): Boolean {
        return com.yiqiu.shirohaquiz.ai.AiEndpointPolicy.isConfigured(aiApiBaseUrl, aiApiKey, aiModelName)
    }

    fun submitPracticeQuestion(
        temporaryReferenceAnswer: List<String>? = null,
        temporaryReferenceAnswerText: String? = null
    ): QuestionCheckResult? {
        if (practiceMode == PRACTICE_MODE_BATCH && !practiceBatchSubmitted) return null
        val question = currentPracticeQuestion() ?: return null
        if (isWholeSequence && currentPracticeSessionKey() in practiceAnswerResults) return null
        val result = evaluateQuestion(
            question = question,
            userAnswer = selectedAnswer,
            temporaryReferenceAnswer = temporaryReferenceAnswer,
            temporaryReferenceAnswerText = temporaryReferenceAnswerText,
            skipAutoScoreWhenReferenceMissing = aiMissingAnswerReferenceEnabled
        )
        val sessionKey = currentPracticeSessionKey() ?: return null
        val bank = currentPracticeSourceBank()
        practiceLastResult = result
        practiceSessionResults[sessionKey] = result.correct
        practiceAnswerResults[sessionKey] = StudyQuestionResult(
            elapsedMs = practiceTime.read(sessionKey),
            question = question,
            userAnswer = result.userAnswer,
            userBlankAnswers = result.userBlankAnswers,
            correct = result.correct,
            answerText = if (temporaryReferenceAnswer != null) "AI 临时参考答案" else result.answerText,
            autoScored = result.autoScored,
            sourceBankId = bank?.id,
            sourceBankName = bank?.name
        )

        // AI 临时答案只用于当前练习会话判定，不写回题库，也不据此改动错题本。
        if (temporaryReferenceAnswer == null) {
            if (result.autoScored && result.correct) {
                markWrongQuestionRight(bank = bank, question = question)
            } else if (result.autoScored) {
                addWrongQuestion(
                    bank = bank,
                    question = question,
                    userAnswer = result.userAnswer,
                    source = currentPracticeWrongSource()
                )
            }
        }
        // Checkpoint the current visit in the same preferences write as wrong-book changes.
        if (isWholeSequence) finishPracticeSessionIfNeeded(saveNow = false)
        persist()
        return result
    }

    internal fun pendingPracticeGrade(index: Int): Boolean {
        val key = practiceSessionKeyAt(index) ?: return false
        val item = practiceAnswerResults[key] ?: return false
        return key !in carriedAnswers &&
            item.question.type == QuestionType.SHORT && !item.autoScored && item.userAnswer.any { it.isNotBlank() }
    }

    internal fun canGradePractice(key: String, item: StudyQuestionResult): Boolean =
        key == currentPracticeSessionKey() && practiceAnswerResults[key] === item && pendingPracticeGrade(practiceIndex)

    // Only a confirmed mark changes the current attempt. Carried answers belong to earlier records.
    internal fun confirmPracticeGrade(key: String, item: StudyQuestionResult, score: Double,
                                      suggestion: Double?, note: String, points: List<ReviewPoint>): Boolean {
        if (!canGradePractice(key, item)) return false
        val maximum = item.practiceMaximum
        if (score !in 0.0..maximum || (suggestion != null && suggestion !in 0.0..maximum)) return false
        val correct = score == maximum
        practiceAnswerResults[key] = item.copy(earnedScore = score, maxScore = maximum,
            autoScored = true, correct = correct, suggestedScore = suggestion, reviewNote = note,
            reviewedBy = if (suggestion == score) "AI 建议已确认" else "自评", reviewPoints = points)
        practiceLastResult = practiceLastResult?.copy(correct = correct, autoScored = true)
        practiceSessionResults[key] = correct
        val bank = currentPracticeSourceBank()
        if (correct) markWrongQuestionRight(bank, item.question)
        else addWrongQuestion(bank, item.question, item.userAnswer, currentPracticeWrongSource())
        if (isWholeSequence) finishPracticeSessionIfNeeded(saveNow = false)
        persist()
        return true
    }

    fun submitPracticeBatch(
        temporaryReferenceAnswers: Map<String, List<String>> = emptyMap(),
        temporaryReferenceAnswerTexts: Map<String, String> = emptyMap()
    ): Boolean {
        if (practiceMode != PRACTICE_MODE_BATCH || practiceQuestions.isEmpty() || practiceBatchSubmitted) return false
        practiceCurrentBatchIndexes().forEach { index ->
            val question = practiceQuestions.getOrNull(index) ?: return@forEach
            val sessionKey = practiceSessionKeyAt(index) ?: return@forEach
            val userAnswer = practiceDraftAnswers[sessionKey].orEmpty()
            val temporaryAnswer = temporaryReferenceAnswers[sessionKey]
            val result = evaluateQuestion(
                question = question,
                userAnswer = userAnswer,
                temporaryReferenceAnswer = temporaryAnswer,
                temporaryReferenceAnswerText = temporaryReferenceAnswerTexts[sessionKey],
                skipAutoScoreWhenReferenceMissing = aiMissingAnswerReferenceEnabled
            )
            val bank = bankForPracticeIndex(index)
            practiceSessionResults[sessionKey] = result.correct
            practiceAnswerResults[sessionKey] = StudyQuestionResult(
                elapsedMs = practiceTime.read(sessionKey),
                question = question,
                userAnswer = result.userAnswer,
                userBlankAnswers = result.userBlankAnswers,
                correct = result.correct,
                answerText = if (temporaryAnswer != null) "AI 临时参考答案" else result.answerText,
                autoScored = result.autoScored,
                sourceBankId = bank?.id,
                sourceBankName = bank?.name
            )
            if (temporaryAnswer == null) {
                if (result.autoScored && result.correct) {
                    markWrongQuestionRight(bank = bank, question = question)
                } else if (result.autoScored) {
                    addWrongQuestion(
                        bank = bank,
                        question = question,
                        userAnswer = result.userAnswer,
                        source = currentPracticeWrongSource()
                    )
                }
            }
        }
        practiceBatchSubmitted = true
        val firstWrong = if (batchReviewWrongOnly) practiceWrongQuestionIndexes().firstOrNull() else null
        practiceIndex = firstWrong ?: practiceCurrentBatchStartIndex()
        restorePracticeSelectionForCurrentQuestion()
        persist()
        return true
    }

    fun isPracticeDraftAnswered(index: Int): Boolean {
        val question = practiceQuestions.getOrNull(index) ?: return false
        val sessionKey = practiceSessionKeyAt(index) ?: return false
        return MultiBlankSupport.isUserAnswerComplete(question, practiceDraftAnswers[sessionKey].orEmpty())
    }

    fun practiceResultCorrectAt(index: Int): Boolean? {
        return practiceSessionKeyAt(index)?.let { key -> practiceAnswerResults[key]?.correct }
    }

    fun practiceDraftAnsweredCount(): Int {
        val indexes = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchIndexes() else practiceQuestions.indices.toList()
        return indexes.count(::isPracticeDraftAnswered)
    }

    fun practiceCurrentBatchSubmittedCount(): Int {
        return practiceCurrentBatchIndexes().count { index -> practiceSessionKeyAt(index)?.let(practiceAnswerResults::containsKey) == true }
    }

    fun practiceCurrentBatchAutoScoredSubmittedCount(): Int {
        return practiceCurrentBatchIndexes().count { index -> practiceSessionKeyAt(index)?.let { practiceAnswerResults[it]?.autoScored == true } == true }
    }

    fun practiceCurrentBatchCorrectCount(): Int {
        return practiceCurrentBatchIndexes().count { index ->
            val result = practiceSessionKeyAt(index)?.let { practiceAnswerResults[it] }
            result?.autoScored == true && result.correct
        }
    }

    fun toggleBatchReviewWrongOnly() {
        if (!practiceBatchSubmitted) return
        val wrong = practiceWrongQuestionIndexes()
        if (wrong.isEmpty()) return
        batchReviewWrongOnly = !batchReviewWrongOnly
        if (batchReviewWrongOnly && practiceIndex !in wrong) goToPracticeQuestion(wrong.first())
    }

    fun practiceWrongQuestionIndexes(): List<Int> {
        val indexes = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchIndexes() else practiceQuestions.indices.toList()
        return indexes.mapNotNull { index ->
            practiceQuestions.getOrNull(index) ?: return@mapNotNull null
            val result = practiceSessionKeyAt(index)?.let { practiceAnswerResults[it] }
            if (result?.autoScored == true && !result.correct) index else null
        }
    }

    fun practiceUnsubmittedQuestionIndexes(): List<Int> {
        if (practiceMode == PRACTICE_MODE_BATCH) return emptyList()
        return practiceQuestions.indices.filter { index ->
            val sessionKey = practiceSessionKeyAt(index) ?: return@filter true
            !practiceAnswerResults.containsKey(sessionKey)
        }
    }

    fun submitUnansweredPracticeQuestionsAsBlank(): Int {
        if (practiceMode == PRACTICE_MODE_BATCH || practiceQuestions.isEmpty()) return 0
        val unsubmittedIndexes = practiceUnsubmittedQuestionIndexes()
        if (unsubmittedIndexes.isEmpty()) return 0

        unsubmittedIndexes.forEach { index ->
            val question = practiceQuestions.getOrNull(index) ?: return@forEach
            val sessionKey = practiceSessionKeyAt(index) ?: return@forEach
            val result = evaluateQuestion(question, emptyList())
            val bank = bankForPracticeIndex(index)
            practiceSessionResults[sessionKey] = result.correct
            practiceAnswerResults[sessionKey] = StudyQuestionResult(
                elapsedMs = practiceTime.read(sessionKey),
                question = question,
                userAnswer = result.userAnswer,
                userBlankAnswers = result.userBlankAnswers,
                correct = result.correct,
                answerText = result.answerText,
                autoScored = result.autoScored,
                sourceBankId = bank?.id,
                sourceBankName = bank?.name
            )
            if (result.autoScored && result.correct) {
                markWrongQuestionRight(bank = bank, question = question)
            } else if (result.autoScored) {
                addWrongQuestion(
                    bank = bank,
                    question = question,
                    userAnswer = result.userAnswer,
                    source = currentPracticeWrongSource()
                )
            }
        }
        restorePracticeSelectionForCurrentQuestion()
        persist()
        return unsubmittedIndexes.size
    }

    fun goToPracticeQuestion(index: Int) {
        val questions = activePracticeQuestions()
        if (questions.isEmpty()) return
        val minIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchStartIndex() else 0
        val maxIndex = if (practiceMode == PRACTICE_MODE_BATCH) practiceCurrentBatchEndIndex() else questions.lastIndex
        practiceIndex = index.coerceIn(minIndex, maxIndex)
        restorePracticeSelectionForCurrentQuestion()
    }

    fun preferredPracticeBatchGroupSize(): Int {
        return resolvePracticeBatchGroupSize(preferredPracticeBatchSizeMode, preferredPracticeBatchCustomSize)
    }

    fun resolvePracticeBatchGroupSize(mode: String, customSize: Int): Int {
        return when (normalizePracticeBatchSizeMode(mode)) {
            "20" -> 20
            "custom" -> customSize.coerceAtLeast(1)
            else -> 10
        }
    }

    fun practiceCurrentBatchStartIndex(): Int {
        if (practiceQuestions.isEmpty()) return 0
        return practiceBatchGroupStartIndex.coerceIn(0, practiceQuestions.lastIndex)
    }

    fun practiceCurrentBatchEndIndex(): Int {
        if (practiceQuestions.isEmpty()) return 0
        val start = practiceCurrentBatchStartIndex()
        return batchEnd(start)
    }

    private fun batchEnd(start: Int): Int {
        var end = (start + practiceBatchGroupSize - 1).coerceAtMost(practiceQuestions.lastIndex)
        val q = practiceQuestions[end]
        if (q.isMatching) {
            fun bank(i: Int) = practiceSessionKeyAt(i)?.let { practiceQuestionBankIds[it] }
            while (end < practiceQuestions.lastIndex && practiceQuestions[end + 1].matchingGroupId == q.matchingGroupId &&
                bank(end) == bank(end + 1)) end++
        }
        return end
    }

    private fun batchStarts() = generateSequence(0) { start ->
        (batchEnd(start) + 1).takeIf { it < practiceQuestions.size }
    }

    fun practiceCurrentBatchIndexes(): List<Int> {
        if (practiceQuestions.isEmpty()) return emptyList()
        return (practiceCurrentBatchStartIndex()..practiceCurrentBatchEndIndex()).toList()
    }

    fun practiceCurrentBatchQuestions(): List<Question> {
        return practiceCurrentBatchIndexes().mapNotNull { index -> practiceQuestions.getOrNull(index) }
    }

    fun practiceCurrentBatchTotal(): Int = practiceCurrentBatchQuestions().size

    fun practiceBatchGroupNumber(): Int {
        if (practiceQuestions.isEmpty()) return 0
        if (practiceMode != PRACTICE_MODE_BATCH) return 1
        return batchStarts().takeWhile { it < practiceCurrentBatchStartIndex() }.count() + 1
    }

    fun practiceBatchGroupCount(): Int {
        if (practiceQuestions.isEmpty()) return 0
        if (practiceMode != PRACTICE_MODE_BATCH) return 1
        return batchStarts().count()
    }

    fun canStartNextPracticeBatchGroup(): Boolean {
        return practiceMode == PRACTICE_MODE_BATCH &&
            practiceBatchSubmitted &&
            practiceCurrentBatchEndIndex() < practiceQuestions.lastIndex
    }

    fun startNextPracticeBatchGroup(): Boolean {
        if (!canStartNextPracticeBatchGroup()) return false
        practiceBatchGroupStartIndex = practiceCurrentBatchEndIndex() + 1
        practiceIndex = practiceBatchGroupStartIndex
        selectedAnswer = emptyList()
        practiceLastResult = null
        practiceBatchSubmitted = false
        restorePracticeSelectionForCurrentQuestion()
        return true
    }

    fun isAllPracticeBatchGroupsSubmitted(): Boolean {
        return practiceMode == PRACTICE_MODE_BATCH &&
            practiceBatchSubmitted &&
            practiceCurrentBatchEndIndex() >= practiceQuestions.lastIndex &&
            practiceQuestions.indices.all { index -> practiceSessionKeyAt(index)?.let(practiceAnswerResults::containsKey) == true }
    }


    fun startExam(questionCount: Int, durationMinutes: Int): Boolean {
        return startExam(
            questionCount = questionCount,
            durationMinutes = durationMinutes,
            allowedTypes = QuestionType.values().toSet(),
            typeScores = defaultExamTypeScores()
        )
    }

    fun startExam(
        questionCount: Int,
        durationMinutes: Int,
        allowedTypes: Set<QuestionType>,
        typeScores: Map<QuestionType, Double>,
        randomize: Boolean = false
    ): Boolean {
        val selectedTypes = allowedTypes.ifEmpty { objectiveQuestionTypes() }
        val source = activePracticePoolSources().filter { it.question.type in selectedTypes }
        if (source.isEmpty()) return false

        val count = questionCount.coerceIn(1, source.size)
        val pickedItems = source.pickGroups(count, randomize)
        return beginExam(pickedItems, durationMinutes, typeScores)
    }

    fun startExamByTypeCounts(
        typeCounts: Map<QuestionType, Int>,
        durationMinutes: Int,
        typeScores: Map<QuestionType, Double>
    ): Boolean {
        val source = activePracticePoolSources()
        val pickedItems = typeCounts.entries.flatMap { (type, count) ->
            if (count <= 0) emptyList() else source.filter { it.question.type == type }.pickGroups(count, true)
        }.pickGroups(Int.MAX_VALUE, true)
        if (pickedItems.isEmpty()) return false
        return beginExam(pickedItems, durationMinutes, typeScores)
    }

    internal fun startAllocatedExam(bankCounts: Map<String, Int>, typeCounts: Map<QuestionType, Int>?,
                                   minutes: Int, scores: Map<QuestionType, Double>): Boolean {
        val picked = allocatedExamItems(activePracticePoolSources(), bankCounts, typeCounts) ?: return false
        return beginExam(picked, minutes, scores)
    }

    internal fun repeatExam(items: List<PracticeQuestionSource>, minutes: Int): Boolean {
        if (examQuestions.isNotEmpty() && !examFinished) return false
        if (!beginExam(items, minutes, defaultExamTypeScores())) return false
        examSessionScopeType = if (items.distinctBy { it.bankId }.size > 1) MULTI else PRACTICE_SCOPE_BANK
        examSessionScopeName = "考试复盘"
        return true
    }

    private fun beginExam(
        sourceItems: List<PracticeQuestionSource>,
        durationMinutes: Int,
        typeScores: Map<QuestionType, Double>
    ): Boolean {
        if (sourceItems.isEmpty()) return false
        examQuestions = sourceItems.map { it.question }
        finishedRecordId = null
        examTypeScores = defaultExamTypeScores() + typeScores.mapValues { it.value.coerceAtLeast(0.0) }
        examIndex = 0
        examDurationSeconds = durationMinutes.coerceAtLeast(1) * 60
        examRemainingSeconds = examDurationSeconds
        examDeadlineMs = android.os.SystemClock.elapsedRealtime() + examDurationSeconds * 1000L
        examFinished = false
        examAutoSubmitted = false
        examOptionShuffleSessionEnabled = examOptionShuffleEnabled
        examOptionShuffleSeed = System.currentTimeMillis()
        examTime.reset()
        examKeys.clear()
        examAnswers.clear()
        examQuestionBankIds.clear()
        examQuestionBankNames.clear()
        val duplicateIds = sourceItems.groupingBy { it.question.id }.eachCount().filterValues { it > 1 }.keys
        sourceItems.forEach { item ->
            if (item.question.id in duplicateIds) examKeys[item.question] = practiceHistoryKey(item.bankId, item.question.id)
            if (item.bankId.isNotBlank()) examQuestionBankIds[examKey(item.question)] = item.bankId
            if (item.bankName.isNotBlank()) examQuestionBankNames[examKey(item.question)] = item.bankName
        }
        examSessionScopeType = practiceScopeType
        examSessionScopeName = currentPracticeScopeLabel()
        return true
    }

    fun resetExam() {
        examGradingMode = "self"
        finishedRecordId = null
        examQuestions = emptyList()
        examIndex = 0
        examDurationSeconds = 0
        examRemainingSeconds = 0
        examDeadlineMs = null
        examFinished = false
        examAutoSubmitted = false
        examOptionShuffleSessionEnabled = false
        examOptionShuffleSeed = 0L
        examTypeScores = defaultExamTypeScores()
        examTime.reset()
        examKeys.clear()
        examAnswers.clear()
        examQuestionBankIds.clear()
        examQuestionBankNames.clear()
        examSessionScopeType = null
        examSessionScopeName = null
    }

    fun currentExamQuestion(): Question? {
        if (examQuestions.isEmpty()) return null
        val safeIndex = examIndex.coerceIn(0, examQuestions.lastIndex)
        if (safeIndex != examIndex) examIndex = safeIndex
        return examQuestions[safeIndex]
    }

    fun nextExamQuestion() {
        if (examQuestions.isEmpty()) return
        examIndex = (examIndex + 1).coerceAtMost(examQuestions.lastIndex)
    }

    fun previousExamQuestion() {
        if (examQuestions.isEmpty()) return
        examIndex = (examIndex - 1).coerceAtLeast(0)
    }

    fun jumpToExamQuestion(index: Int) {
        if (examQuestions.isEmpty()) return
        examIndex = index.coerceIn(0, examQuestions.lastIndex)
    }

    fun toggleExamAnswer(key: String, multiple: Boolean) {
        if (!canAnswerExam()) return
        val question = currentExamQuestion() ?: return
        val current = examAnswers[examKey(question)].orEmpty()
        val updated = if (multiple) {
            if (current.contains(key)) current - key else current + key
        } else {
            listOf(key)
        }
        examAnswers[examKey(question)] = updated
    }

    fun updateExamTextAnswer(text: String) {
        if (!canAnswerExam()) return
        val question = currentExamQuestion() ?: return
        val cleanAnswer = if (question.type == QuestionType.SHORT) text else text.trim()
        if (cleanAnswer.isBlank()) {
            examAnswers.remove(examKey(question))
        } else {
            examAnswers[examKey(question)] = listOf(cleanAnswer)
        }
    }

    fun updateExamClozeAnswer(index: Int, key: String) {
        if (!canAnswerExam()) return
        val question = currentExamQuestion() ?: return
        if (question.type != QuestionType.CLOZE || index !in question.clozeItems.indices) return
        if (question.clozeItems[index].options.none { it.key.equals(key, ignoreCase = true) }) return
        val next = ClozeSupport.padAnswers(examAnswers[examKey(question)].orEmpty(), question.clozeItems.size).toMutableList()
        next[index] = key.uppercase()
        examAnswers[examKey(question)] = next
    }

    fun updateExamBlankAnswer(index: Int, text: String) {
        if (!canAnswerExam()) return
        val question = currentExamQuestion() ?: return
        if (!MultiBlankSupport.hasStructuredAnswers(question)) return
        val count = question.blankAnswers.size
        if (index !in 0 until count) return
        val next = MultiBlankSupport.padUserAnswers(examAnswers[examKey(question)].orEmpty(), count).toMutableList()
        next[index] = text
        if (next.none { it.isNotBlank() }) {
            examAnswers.remove(examKey(question))
        } else {
            examAnswers[examKey(question)] = next
        }
    }

    fun submitExam(autoSubmitted: Boolean = false) {
        if (examQuestions.isEmpty() || examFinished) return
        examRemainingSeconds = remainingExamSeconds()
        examDeadlineMs = null
        examFinished = true
        examAutoSubmitted = autoSubmitted || examRemainingSeconds == 0

        val summary = examSummary()
        val now = System.currentTimeMillis()
        val usedSeconds = summary.durationSeconds - summary.remainingSeconds
        val involvedBankIds = examQuestions.mapNotNull { examQuestionBankIds[examKey(it)] }.distinct()
        val isGroupExam = examSessionScopeType in listOf(PRACTICE_SCOPE_GROUP, MULTI)
        val recordBank = if (isGroupExam) null else involvedBankIds.singleOrNull()?.let { bankId -> banks.firstOrNull { it.id == bankId } }
        val recordName = if (isGroupExam) {
            examSessionScopeName ?: "分组考试"
        } else {
            recordBank?.name ?: examSessionScopeName ?: "未命名题库"
        }
        val detailResults = examQuestions.map { question ->
            val userAnswer = examAnswers[examKey(question)].orEmpty()
            val result = evaluateQuestion(question, userAnswer)
            val maxScore = scoreForExamQuestion(question)
            val sourceBank = bankForExamQuestion(question)
            val subjective = question.type == QuestionType.SHORT
            val emptyShort = subjective && userAnswer.none { it.isNotBlank() }
            StudyQuestionResult(
                question = question,
                userAnswer = result.userAnswer,
                userBlankAnswers = result.userBlankAnswers,
                correct = result.correct,
                answerText = result.answerText,
                earnedScore = if (emptyShort) 0.0 else if (result.autoScored) {
                    if (question.type == QuestionType.CLOZE && question.clozeItems.isNotEmpty())
                        maxScore * ClozeSupport.correctCount(question, userAnswer) / question.clozeItems.size
                    else if (result.correct) maxScore else 0.0
                } else null,
                maxScore = if (result.autoScored || subjective) maxScore else null,
                autoScored = result.autoScored || emptyShort,
                reviewedBy = if (emptyShort) "未答" else "",
                sourceBankId = sourceBank?.id,
                elapsedMs = examTime.read(examKey(question)),
                sourceBankName = sourceBank?.name ?: examQuestionBankNames[examKey(question)]
            )
        }
        studyRecords.add(
            0,
            StudyRecord(
                id = "exam_${now}",
                bankId = recordBank?.id,
                bankName = recordName,
                source = "考试",
                title = if (isGroupExam) "${recordName} · 分组考试" else "原生考试",
                total = summary.total,
                correct = summary.correct,
                timestamp = now,
                durationSeconds = usedSeconds,
                autoSubmitted = examAutoSubmitted,
                startedAt = now - usedSeconds * 1000L,
                earnedScore = summary.earnedScore,
                totalScore = detailResults.sumOf { it.maxScore ?: 0.0 },
                questionResults = detailResults,
                scopeType = examSessionScopeType,
                scopeName = examSessionScopeName
            )
        )
        finishedRecordId = studyRecords.first().id
        rememberAttempts(listOf(studyRecords.first()))

        examQuestions.forEach { question ->
            val userAnswer = examAnswers[examKey(question)].orEmpty()
            val result = evaluateQuestion(question, userAnswer)
            val sourceBank = bankForExamQuestion(question)
            if (result.autoScored && result.correct) {
                markWrongQuestionRight(bank = sourceBank, question = question)
            } else if (result.autoScored) {
                addWrongQuestion(
                    bank = sourceBank,
                    question = question,
                    userAnswer = userAnswer,
                    source = "考试"
                )
            }
        }
        persist()
    }

    fun saveExamGrade(recordId: String, index: Int, original: StudyQuestionResult, score: Double?,
                      suggestion: Double?, note: String, by: String, points: List<ReviewPoint> = original.reviewPoints): Boolean {
        val position = studyRecords.indexOfFirst { it.id == recordId }
        val record = studyRecords.getOrNull(position) ?: return false
        if (record.questionResults.getOrNull(index) !== original) return false
        studyRecords[position] = record.withExamGrade(index, score, suggestion, note, by, points)
        persist()
        return true
    }

    private fun remainingExamSeconds(): Int {
        val deadline = examDeadlineMs ?: return 0
        val remaining = (deadline - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        return ((remaining + 999L) / 1000L).toInt()
    }

    private fun canAnswerExam(): Boolean {
        if (examDeadlineMs == null) return false
        if (remainingExamSeconds() > 0) return true
        submitExam(autoSubmitted = true)
        return false
    }

    fun tickExam() {
        if (examDeadlineMs == null) return
        examRemainingSeconds = remainingExamSeconds()
        if (examRemainingSeconds == 0) submitExam(autoSubmitted = true)
    }

    fun isExamQuestionAnswered(question: Question): Boolean {
        return MultiBlankSupport.isUserAnswerComplete(question, examAnswers[examKey(question)].orEmpty())
    }

    fun examAnsweredCount(): Int = examQuestions.count(::isExamQuestionAnswered)

    fun examCorrectCount(): Int = examQuestions.count { question ->
        val result = evaluateQuestion(question, examAnswers[examKey(question)].orEmpty())
        result.autoScored && result.correct
    }

    fun examSummary(): ExamSummary {
        return ExamSummary(
            total = examQuestions.size,
            answered = examAnsweredCount(),
            correct = examCorrectCount(),
            durationSeconds = examDurationSeconds,
            remainingSeconds = examRemainingSeconds,
            autoSubmitted = examAutoSubmitted,
            totalScore = examTotalScore(),
            earnedScore = examEarnedScore()
        )
    }

    fun examTotalScore(): Double = examQuestions.sumOf { question ->
        if (isAutoScoredQuestionType(question.type) &&
            (question.type != QuestionType.CLOZE || ClozeSupport.hasCompleteReference(question)))
            scoreForExamQuestion(question) else 0.0
    }

    fun examEarnedScore(): Double = examQuestions.sumOf { question ->
        val result = evaluateQuestion(question, examAnswers[examKey(question)].orEmpty())
        if (!result.autoScored) 0.0
        else if (question.type == QuestionType.CLOZE && question.clozeItems.isNotEmpty())
            scoreForExamQuestion(question) * ClozeSupport.correctCount(question, examAnswers[examKey(question)].orEmpty()) / question.clozeItems.size
        else if (result.correct) scoreForExamQuestion(question) else 0.0
    }



    internal fun readBankSyncState(): String? =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.getString(KEY_BANK_SYNC, null)

    internal fun saveBankSyncState(state: String?): Boolean =
        commitBankValues(checkNotNull(appContext), mapOf(KEY_BANK_SYNC to state))

    internal fun syncBankBusy(bankId: String): Boolean =
        bankId in practiceQuestionBankIds.values || (!examFinished && bankId in examQuestionBankIds.values)

    private fun syncQuestionJson(q: Question): JSONObject {
        val json = questionToJson(BankSyncContent.publicFields(q))
        val images = json.getJSONArray("images")
        for (i in 0 until images.length()) images.getJSONObject(i).remove("sourceName")
        return json
    }

    private fun syncImageData(uri: String): ParsedDataImage {
        val data = backupDataImage(uri)
        require(uri.startsWith("data:" + BankSyncContent.mime(data.bytes) + ";base64,")) {
            "同步图片的格式与内容不符。"
        }
        return data
    }

    private fun validateSyncPictures(q: Question) {
        fun checkText(text: String) {
            require("[[DOCX_IMAGE_" !in text) { "题目含有未绑定的图片，请重新添加图片。" }
            if ("![" !in text && !text.contains("data:image/", true)) return
            val pictures = backupMarkdownImageRegex.findAll(text).toList()
            require(pictures.size == Regex("data:image/", RegexOption.IGNORE_CASE).findAll(text).count()) {
                "题目中的图片未完整嵌入，无法同步。"
            }
            pictures.forEach { syncImageData(it.groupValues[1]) }
        }
        checkText(q.question)
        checkText(q.analysis)
        checkText(q.commonAnalysis)
        q.answer.forEach(::checkText)
        q.options.forEach { checkText(it.text) }
        q.clozeItems.forEach { item ->
            item.options.forEach { checkText(it.text) }
            checkText(item.analysis)
        }
    }

    internal fun encodeSyncBank(bank: QuizBank, syncId: String): ByteArray =
        BankSyncContent.encode(bank, syncId, checkNotNull(appContext).filesDir, { syncImageData(it).bytes.size }) { question ->
            validateSyncPictures(question)
            syncQuestionJson(question)
        }

    private fun decodeSyncBank(bytes: ByteArray, syncId: String): QuizBank {
        val root = strictBackupJson(bytes, WebDavClient.MAX_SYNC_BANK_BYTES.toInt()) as? JSONObject
        require(root != null && root.length() == 2 && root.get("schemaVersion") == 1) { "同步文件版本不支持。" }
        val body = root.getJSONObject("bank")
        require(body.length() == 5 && body.get("id") == syncId && body.get("name") is String &&
            body.get("groupName") is String) { "同步题库信息与清单不符。" }
        val chapters = readBankChapters(body)
        require(chapters.size == body.getJSONArray("chapters").length()) { "章节标识重复或章节名称为空。" }
        chapters.forEachIndexed { index, chapter ->
            val item = body.getJSONArray("chapters").getJSONObject(index)
            require(item.length() == 2 && item.get("id") == chapter.id && item.get("title") == chapter.title) {
                "同步章节含无法保留的内容。"
            }
        }
        val rows = body.getJSONArray("questions")
        val questions = List(rows.length()) { i ->
            val row = rows.getJSONObject(i)
            val q = validateBackupQuestion(row)
            require(row.has("type") && row.has("answer") && BankSyncContent.preserved(row, syncQuestionJson(q))) {
                "第 ${i + 1} 题含有无法完整保留的字段，请检查题目格式。"
            }
            validateSyncPictures(q)
            q
        }
        return QuizBank(syncId, body.getString("name"), questions,
            normalizeBankGroupName(body.getString("groupName")), chapters).also { BankSyncContent.validate(it, syncId) }
    }

    // Only locally generated paths are used for incoming images, even when multiple questions reuse one image ID.
    private fun materializeSyncImages(q: Question, old: Question?, filesDir: File, folder: File): Question {
        if (q.images.isEmpty()) return q
        val images = q.images.mapIndexed { index, image ->
            val data = syncImageData(image.localPath)
            require(image.sizeBytes == data.bytes.size.toLong()) { "同步图片的大小不正确。" }
            // Reuse identical images in display order. A new private path alone must not invalidate recall.
            val previous = old?.images?.getOrNull(index)
            if (previous != null) {
                if (previous.localPath == image.localPath) return@mapIndexed previous
                if (!previous.localPath.startsWith("data:")) {
                    val local = BankSyncContent.localImage(filesDir, previous.localPath)
                    if (local != null && local.length() == image.sizeBytes &&
                        local.readBytes().contentEquals(data.bytes)) return@mapIndexed previous
                }
            }
            check(folder.isDirectory || folder.mkdirs()) { "无法创建同步图片目录。" }
            val file = File(folder, "${UUID.randomUUID()}.${data.extension}")
            writeSyncedFile(file, data.bytes)
            image.copy(localPath = file.absolutePath, sizeBytes = data.bytes.size.toLong())
        }
        return q.copy(images = images)
    }

    internal suspend fun applySyncBank(
        context: Context, bytes: ByteArray, syncId: String, expected: QuizBank?,
        syncState: ((QuizBank) -> String)? = null
    ): QuizBank = withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "question_assets/sync_${UUID.randomUUID()}")
        var committed = false
        try {
            val originalState = readBankSyncState()
            val remote = decodeSyncBank(bytes, syncId)
            val id = expected?.id ?: UUID.randomUUID().toString()
            val old = expected?.questions?.associateBy { it.id }.orEmpty()
            val rows = remote.questions.map { q ->
                val original = old[q.id]
                val imported = materializeSyncImages(q, original, context.filesDir, folder)
                if (original == null) imported else imported.copy(inkStrokes = original.inkStrokes)
            }
            val bank = remote.copy(
                id = id, name = uniqueBankNameForRename(remote.name, remote.groupName, id), questions = rows,
                practicedIds = expected?.practicedIds.orEmpty(), studyNotes = expected?.studyNotes.orEmpty(),
                recall = expected?.withRecallQuestions(rows)?.recall.orEmpty()
            )
            val state = syncState?.invoke(bank)
            withContext(Dispatchers.Main.immediate) {
                check(readBankSyncState() == originalState) { "本机同步关联已经变化，请重新检查。" }
                commitSyncBank(context, bank, expected, state)
                committed = true
            }
            bank
        } finally {
            if (!committed && folder.exists()) folder.deleteRecursively()
        }
    }

    private fun checkSyncLearningData(old: QuizBank, next: QuizBank) {
        val id = old.id
        check(savedRound?.referencesBank(id) != true) { "本库有未完成的练习，请先完成本轮或选择「保留两份」。" }
        val previous = old.questions.mapTo(hashSetOf()) { it.id }
        val incoming = next.questions.mapTo(hashSetOf()) { it.id }
        if (previous == incoming) return
        // Also guard orphan snapshots: a reintroduced ID must not inherit an unrelated old attempt.
        fun changed(key: String) = (key in previous) != (key in incoming)
        val affected = old.practicedIds.any(::changed) || old.studyNotes.keys.any(::changed) ||
            old.recall.keys.any(::changed) || old.questions.any { it.inkStrokes.isNotEmpty() && changed(it.id) } ||
            wrongBook.any { it.bankId == id && changed(it.question.id) } ||
            favoriteQuestions.any { it.bankId == id && changed(it.question.id) } ||
            slashedQuestions.any { it.bankId == id && changed(it.questionKey) } ||
            studyRecords.any { record -> record.questionResults.any { (it.sourceBankId ?: record.bankId) == id && changed(it.question.id) } } ||
            sequenceTrails.values.any { trail -> listOf(trail.cursor, trail.draftKey).any {
                it.startsWith("$id#") && changed(it.removePrefix("$id#"))
            } }
        check(!affected) { "云端增删的题目涉及本机学习数据，请选择「保留两份」。" }
    }

    private fun commitSyncBank(context: Context, bank: QuizBank, expected: QuizBank?, syncState: String?) {
        val id = bank.id
        val before = banks.toList()
        val index = before.indexOfFirst { it.id == id }
        check(before.getOrNull(index) == expected && uniqueBankNameForRename(bank.name, bank.groupName, id) == bank.name) {
            "预览后本机题库已变化，请重新检查。"
        }
        check(!syncBankBusy(id)) { "此题库正在练习或考试中，请退出后再同步。" }
        if (expected != null) checkSyncLearningData(expected, bank)
        val after = before.toMutableList().apply { if (index < 0) add(bank) else set(index, bank) }
        val byId = bank.questions.associateBy { it.id }
        val wrong = wrongBook.map { entry ->
            if (entry.bankId != id) entry
            else entry.copy(bankName = bank.name, question = byId[entry.question.id] ?: entry.question)
        }
        val favorites = favoriteQuestions.map { entry ->
            if (entry.bankId != id) entry
            else entry.copy(bankName = bank.name, question = byId[entry.question.id] ?: entry.question)
        }
        val keys = overwriteKeys(bank) + expected?.let(::overwriteKeys).orEmpty()
        val progress = remapOverwriteProgress(before, after, id, keys, practiceSequentialProgress)
        val recite = remapOverwriteProgress(before, after, id, keys, practiceReciteSequentialProgress)
        val obsolete = overwriteInfo?.takeIf { it.getString("bankId") == id }
        val changes = buildMap<String, String?> {
            put(KEY_BANKS, banksToJson(after))
            if (syncState != null) put(KEY_BANK_SYNC, syncState)
            if (activeBankId == null) put(KEY_ACTIVE_BANK_ID, id)
            if (obsolete != null) put(KEY_OVERWRITE, null)
            if (expected != null) {
                put(KEY_RECALL, recallStorage(after))
                put(KEY_WRONG_BOOK, wrongBookToJson(wrong))
                put(KEY_FAVORITE_QUESTIONS, favoriteQuestionsToJson(favorites))
                put(KEY_PRACTICE_SEQUENTIAL_PROGRESS, sequentialProgressToJson(progress))
                put(KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS, sequentialProgressToJson(recite))
            }
        }
        check(commitBankValues(context, changes)) { "本机题库写入失败，已保留原题库与学习记录。" }
        Snapshot.withMutableSnapshot {
            if (index < 0) banks.add(bank) else banks[index] = bank
            if (activeBankId == null) activeBankId = id
            ensureValidPracticeScope()
            if (obsolete != null) overwriteInfo = null
            if (expected != null) {
                wrongBook.clear()
                wrongBook.addAll(wrong)
                favoriteQuestions.clear()
                favoriteQuestions.addAll(favorites)
                practiceSequentialProgress.clear()
                practiceSequentialProgress.putAll(progress)
                practiceReciteSequentialProgress.clear()
                practiceReciteSequentialProgress.putAll(recite)
            }
        }
        if (obsolete != null) overwriteFile(context, obsolete.getBoolean("second")).delete()
    }

    fun exportBanksBackupJson(bankIds: Set<String>): String {
        val selectedBanks = banks.filter { bankIds.contains(it.id) }
        return buildBackupJson(
            kind = "shiroha_quiz_selected_banks",
            selectedBanks = selectedBanks,
            includeWrongBook = false,
            includeSlashedQuestions = false,
            includeFavorites = false,
            includeStudyRecords = false,
            assetMapping = null
        ).toString(2)
    }

    fun exportFullBackupJson(): String {
        return buildBackupJson(
            kind = "shiroha_quiz_full_backup",
            selectedBanks = banks,
            includeWrongBook = true,
            includeSlashedQuestions = true,
            includeFavorites = true,
            includeStudyRecords = true,
            assetMapping = null
        ).toString(2)
    }

    fun exportBanksBackupZip(bankIds: Set<String>): ByteArray {
        val selectedBanks = banks.filter { bankIds.contains(it.id) }
        return buildBackupZip(
            kind = "shiroha_quiz_selected_banks",
            selectedBanks = selectedBanks,
            includeWrongBook = false,
            includeSlashedQuestions = false,
            includeFavorites = false,
            includeStudyRecords = false
        )
    }

    fun exportFullBackupZip(): ByteArray {
        return buildBackupZip(
            kind = "shiroha_quiz_full_backup",
            selectedBanks = banks,
            includeWrongBook = true,
            includeSlashedQuestions = true,
            includeFavorites = true,
            includeStudyRecords = true
        )
    }

    /** Throws IllegalArgumentException for unsafe, unsupported or lossy input; has no side effects. */
    fun previewBackupBytes(bytes: ByteArray): BackupContentPreview = readValidatedBackup(bytes).preview

    /** Call on the repository's owning (UI) thread, with no concurrent content edits. */
    fun replaceContentFromBackupBytes(bytes: ByteArray): String {
        val context = appContext ?: return "恢复失败：原生仓库尚未初始化。"
        val incoming = runCatching { readValidatedBackup(bytes) }
            .getOrElse { return "恢复失败：${it.message ?: "备份不安全或数据损坏"}。" }
        val previous = currentBackupContent()
        val restorePracticeMetadata = capturePracticeRestoreMetadata()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousPreferences = restorePreferenceKeys.associateWith { key -> prefs.getString(key, null) }
        val safetyDir = File(context.noBackupFilesDir, "cloud_restore_safety")
        val pending = File(safetyDir, "pending.json")
        val assetDir = File(context.filesDir, "question_assets/cloud_restore_${UUID.randomUUID()}")
        var journalWritten = false
        var persistenceAttempted = false
        try {
            check(!pending.exists()) { "存在未完成恢复，请重启应用完成本地回滚" }
            check(safetyDir.isDirectory || safetyDir.mkdirs()) { "无法创建安全备份目录" }
            // Unlike the append importer, verify that the safety ZIP itself loses nothing.
            val localFiles = contentQuestions(previous).flatMap { it.images }.map { File(it.localPath) }
                .filter { it.isFile }.distinctBy { it.absolutePath }
            check(localFiles.all { it.length() in 1..BACKUP_ENTRY_LIMIT.toLong() } &&
                localFiles.sumOf { it.length() } <= BACKUP_TOTAL_LIMIT) { "本地资产超过安全备份限制" }
            val safetyBytes = exportFullBackupZip()
            val safety = readValidatedBackup(safetyBytes)
            check(safety.preview.bankCount == previous.banks.size &&
                safety.preview.questionCount == previous.banks.sumOf { it.questions.size } &&
                safety.preview.wrongCount == previous.wrong.size &&
                safety.preview.favoriteCount == previous.favorites.size &&
                safety.preview.recordCount == previous.records.size &&
                safety.preview.slashedCount == previous.slashed.size) { "本地安全备份不完整" }
            val originalQuestions = contentQuestions(previous)
            val safetyQuestions = contentQuestions(safety.content)
            check(originalQuestions.size == safetyQuestions.size) { "安全备份记录明细不完整" }
            originalQuestions.zip(safetyQuestions).forEach { (original, saved) ->
                check(original.images.size == saved.images.size) { "安全备份图片不完整" }
                original.images.zip(saved.images).forEach { (image, savedImage) ->
                    val file = File(image.localPath)
                    if (file.isFile) check(safety.assets[savedImage.localPath]?.contentEquals(file.readBytes()) == true) {
                        "安全备份资产内容不一致"
                    }
                }
            }
            pruneCloudRestoreSafety(safetyDir, keep = 2)
            val token = "${System.currentTimeMillis()}_${UUID.randomUUID()}"
            val safetyFile = File(safetyDir, "$token.zip")
            writeSyncedFile(safetyFile, safetyBytes)
            readValidatedBackup(safetyFile.readBytes())
            val rollbackJson = JSONObject()
            previousPreferences.forEach { (key, value) -> rollbackJson.put(key, value ?: JSONObject.NULL) }
            rollbackJson.put("restoreAssetDirectory", assetDir.name)
            val journalBytes = rollbackJson.toString().toByteArray(Charsets.UTF_8)
            strictBackupJson(journalBytes, BACKUP_TOTAL_LIMIT)
            writeSyncedFile(File(safetyDir, "$token.preferences.json"), journalBytes)

            // New assets get a private, unique directory; old assets are never moved or deleted.
            val replacement = materializeBackupContent(incoming, assetDir)
            val replacementPreferences = contentPreferences(replacement)
            writeSyncedFile(pending, journalBytes)
            journalWritten = true
            persistenceAttempted = true
            check(writeContentPreferences(context, replacementPreferences)) { "内容持久化失败" }
            // All observable content/session changes abort together if publishing fails.
            Snapshot.withMutableSnapshot {
                publishBackupContent(replacement)
                sequenceTrails.clear()
                practiceSequentialProgress.clear()
                practiceReciteSequentialProgress.clear()
                savedRound = null
                resetPracticeState()
                resetExam()
                check(pending.delete()) { "无法完成恢复事务日志" }
            }
            discardOverwrite(context)
            return "已覆盖恢复 ${replacement.banks.size} 个题库、${replacement.wrong.size} 条错题、" +
                "${replacement.favorites.size} 条收藏、${replacement.records.size} 条记录；本机设置与密钥保持不变。"
        } catch (failure: Exception) {
            restorePracticeMetadata()
            val rolledBack = !persistenceAttempted || runCatching {
                writeContentPreferences(context, previousPreferences)
            }.getOrDefault(false)
            if (journalWritten) {
                if (rolledBack) pending.delete()
                else if (!pending.exists()) runCatching {
                    val journal = JSONObject()
                    previousPreferences.forEach { (key, value) -> journal.put(key, value ?: JSONObject.NULL) }
                    journal.put("restoreAssetDirectory", assetDir.name)
                    writeSyncedFile(pending, journal.toString().toByteArray(Charsets.UTF_8))
                }
            }
            // A failed mutable snapshot never exposes replacement objects or resets sessions.
            assetDir.deleteRecursively()
            return "恢复失败：${failure.message ?: "恢复事务失败"}；原内容和原资产未替换。" +
                if (!rolledBack) "磁盘回滚未完成，已保留恢复日志，请重启应用重试。" else ""
        }
    }

    private val contentPreferenceKeys = listOf(
        KEY_BANKS, KEY_ACTIVE_BANK_ID, KEY_WRONG_BOOK, KEY_SLASHED_QUESTIONS,
        KEY_FAVORITE_QUESTIONS, KEY_STUDY_RECORDS
    )
    // Bookmarks stay local. Include them in the local rollback journal, never in a shared backup.
    private val restorePreferenceKeys = contentPreferenceKeys + listOf(
        KEY_RECALL, KEY_BANK_SYNC,
        KEY_SEQUENCE_TRAILS, KEY_SAVED_ROUND, KEY_PRACTICE_SEQUENTIAL_PROGRESS, KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS
    )

    private data class BackupContent(
        val banks: List<QuizBank>,
        val wrong: List<WrongQuestionEntry>,
        val favorites: List<FavoriteQuestionEntry>,
        val records: List<StudyRecord>,
        val slashed: List<SlashedQuestionEntry>,
        val activeBankId: String?
    )

    private data class ValidatedBackup(
        val content: BackupContent,
        val assets: Map<String, ByteArray>,
        val preview: BackupContentPreview
    )

    private fun currentBackupContent() = BackupContent(
        banks.toList(), wrongBook.toList(), favoriteQuestions.toList(), studyRecords.toList(),
        slashedQuestions.toList(), activeBankId
    )

    // These session metadata fields are not Compose state, so snapshot abort cannot restore them.
    private fun capturePracticeRestoreMetadata(): () -> Unit {
        val trail = activeTrailKey
        val carried = carriedAnswers
        val search = isSearchRound
        val scopeType = practiceSessionScopeType
        val scopeName = practiceSessionScopeName
        val bankId = practiceSequentialBankId
        val startIndex = practiceSequentialStartIndex
        val recite = practiceSequentialUsesReciteProgress
        val nextIndex = practiceSequentialNextIndexAfterComplete
        return {
            activeTrailKey = trail
            carriedAnswers = carried
            practiceSessionScopeType = scopeType
            isSearchRound = search
            practiceSessionScopeName = scopeName
            practiceSequentialBankId = bankId
            practiceSequentialStartIndex = startIndex
            practiceSequentialUsesReciteProgress = recite
            practiceSequentialNextIndexAfterComplete = nextIndex
        }
    }

    private fun contentPreferences(content: BackupContent): Map<String, String?> = linkedMapOf(
        KEY_BANKS to banksToJson(content.banks), KEY_ACTIVE_BANK_ID to content.activeBankId,
        KEY_BANK_SYNC to null,
        KEY_RECALL to recallStorage(content.banks),
        KEY_WRONG_BOOK to wrongBookToJson(content.wrong),
        KEY_SLASHED_QUESTIONS to slashedQuestionsToJson(content.slashed),
        KEY_FAVORITE_QUESTIONS to favoriteQuestionsToJson(content.favorites),
        KEY_STUDY_RECORDS to studyRecordsToJson(content.records),
        KEY_SEQUENCE_TRAILS to null, KEY_SAVED_ROUND to null,
        KEY_PRACTICE_SEQUENTIAL_PROGRESS to null, KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS to null
    )

    private fun writeContentPreferences(context: Context, values: Map<String, String?>): Boolean {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        values.forEach { (key, value) ->
            if (value == null) editor.remove(key) else editor.putString(key, value)
        }
        return editor.commit()
    }

    private fun publishBackupContent(content: BackupContent) {
        banks.clear()
        banks.addAll(content.banks)
        wrongBook.clear()
        wrongBook.addAll(content.wrong)
        favoriteQuestions.clear()
        favoriteQuestions.addAll(content.favorites)
        studyRecords.clear()
        studyRecords.addAll(content.records)
        rememberAttempts(content.records)
        slashedQuestions.clear()
        slashedQuestions.addAll(content.slashed)
        activeBankId = content.activeBankId
    }

    private fun recoverPendingCloudRestore(context: Context) {
        val pending = File(context.noBackupFilesDir, "cloud_restore_safety/pending.json")
        if (!pending.exists()) return
        val root = strictBackupJson(pending.readBytes(), BACKUP_TOTAL_LIMIT) as? JSONObject
            ?: error("Invalid cloud restore rollback journal")
        val journalKeys = when {
            root.has(KEY_BANK_SYNC) -> restorePreferenceKeys
            root.has(KEY_RECALL) -> restorePreferenceKeys - KEY_BANK_SYNC
            root.has(KEY_SEQUENCE_TRAILS) -> restorePreferenceKeys - KEY_RECALL - KEY_BANK_SYNC
            else -> contentPreferenceKeys
        }
        check(root.length() == journalKeys.size + 1 && journalKeys.all(root::has)) {
            "Incomplete cloud restore rollback journal"
        }
        val assetName = root.getString("restoreAssetDirectory")
        check(assetName.matches(Regex("cloud_restore_[0-9a-fA-F-]{36}"))) { "Invalid rollback asset directory" }
        val values = journalKeys.associateWith { key ->
            check(root.isNull(key) || root.get(key) is String) { "Invalid rollback preference" }
            if (root.isNull(key)) null else root.getString(key)
        }
        // Earlier versions only replaced the content keys. Leave their existing bookmarks intact.
        check(writeContentPreferences(context, values)) { "Cloud restore rollback could not be persisted" }
        val assets = File(context.filesDir, "question_assets/$assetName")
        check(!assets.exists() || assets.deleteRecursively()) { "Cloud restore assets could not be rolled back" }
        check(pending.delete()) { "Cloud restore rollback journal could not be removed" }
    }

    private fun writeSyncedFile(target: File, bytes: ByteArray) {
        check(!target.exists()) { "Safety file already exists" }
        val temp = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(temp).use { output -> output.write(bytes); output.fd.sync() }
            if (!temp.renameTo(target)) throw java.io.IOException("无法保存文件。")
        } finally {
            temp.delete()
        }
    }

    private fun pruneCloudRestoreSafety(directory: File, keep: Int) {
        val backups = directory.listFiles()?.filter { it.name.endsWith(".zip") }
            ?.sortedByDescending { it.name } ?: emptyList()
        backups.drop(keep).forEach { backup ->
            val preferences = File(directory, backup.name.removeSuffix(".zip") + ".preferences.json")
            check(!preferences.exists() || preferences.delete()) { "Cannot prune safety preferences" }
            check(backup.delete()) { "Cannot prune safety backup" }
        }
        directory.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
    }

    private const val BACKUP_ENTRY_LIMIT = 20 * 1024 * 1024
    private const val BACKUP_JSON_LIMIT = 150 * 1024 * 1024
    private const val BACKUP_TOTAL_LIMIT = 100 * 1024 * 1024
    private const val BACKUP_COUNT_LIMIT = 1000

    private data class BackupZipEntry(
        val name: String, val size: Long, val crc: Long, val offset: Long,
        val compressedSize: Long, val payloadEnd: Long, val flags: Int
    )

    // ZipInputStream alone accepts a truncated/missing central directory. Verify both views.
    private fun validatedZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        fun u16(offset: Int): Int {
            require(offset >= 0 && offset + 2 <= bytes.size) { "ZIP header truncated" }
            return (bytes[offset].toInt() and 255) or ((bytes[offset + 1].toInt() and 255) shl 8)
        }
        fun u32(offset: Int): Long = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)
        val end = (bytes.size - 22 downTo maxOf(0, bytes.size - 65557)).firstOrNull { offset ->
            u32(offset) == 0x06054b50L && offset + 22 + u16(offset + 20) == bytes.size
        } ?: throw IllegalArgumentException("ZIP central directory missing or truncated")
        require(u16(end + 4) == 0 && u16(end + 6) == 0 && u16(end + 8) == u16(end + 10)) {
            "Multi-volume ZIP is unsupported"
        }
        val count = u16(end + 10)
        require(count in 1..BACKUP_COUNT_LIMIT) { "ZIP entry count exceeded or empty ZIP" }
        val centralOffset = u32(end + 16)
        require(centralOffset + u32(end + 12) == end.toLong()) { "Invalid ZIP directory bounds" }
        var cursor = centralOffset.toInt()
        val directory = mutableListOf<BackupZipEntry>()
        val names = mutableSetOf<String>()
        var declaredTotal = 0L
        repeat(count) {
            require(cursor >= 0 && cursor + 46 <= end && u32(cursor) == 0x02014b50L) { "Invalid ZIP directory" }
            val flags = u16(cursor + 8)
            require((flags and 1) == 0 && (flags and 64) == 0) { "Encrypted ZIP is unsupported" }
            require(u16(cursor + 10) in listOf(0, 8) && u16(cursor + 34) == 0) { "Unsupported ZIP entry" }
            val size = u32(cursor + 24)
            declaredTotal += size
            require(declaredTotal <= BACKUP_TOTAL_LIMIT) { "ZIP size limit exceeded" }
            val nameLength = u16(cursor + 28)
            val next = cursor.toLong() + 46 + nameLength + u16(cursor + 30) + u16(cursor + 32)
            require(next <= end && nameLength > 0) { "Truncated ZIP entry name" }
            val name = decodeBackupUtf8(bytes.copyOfRange(cursor + 46, cursor + 46 + nameLength))
            val cleanName = name.removeSuffix("/")
            require(size <= if (cleanName.endsWith(".json", ignoreCase = true)) BACKUP_JSON_LIMIT else BACKUP_ENTRY_LIMIT) { "ZIP entry size limit exceeded" }
            require(name == name.trim() && SafeZipReader.isSafeEntryName(cleanName) && names.add(cleanName)) {
                "Unsafe or duplicate ZIP entry name"
            }
            val localOffset = u32(cursor + 42)
            require(localOffset < centralOffset && u32(localOffset.toInt()) == 0x04034b50L) { "Invalid ZIP local header" }
            val local = localOffset.toInt()
            require(u16(local + 6) == flags && u16(local + 8) == u16(cursor + 10)) { "ZIP local flags/method mismatch" }
            val localNameLength = u16(local + 26)
            val payloadStart = localOffset + 30 + localNameLength + u16(local + 28)
            require(payloadStart <= centralOffset && decodeBackupUtf8(bytes.copyOfRange(local + 30,
                local + 30 + localNameLength)) == name) { "ZIP local name mismatch" }
            val compressedSize = u32(cursor + 20)
            val payloadEnd = payloadStart + compressedSize
            require(payloadEnd <= centralOffset) { "ZIP entry overlaps central directory" }
            val crc = u32(cursor + 16)
            if ((flags and 8) == 0) require(u32(local + 14) == crc && u32(local + 18) == compressedSize &&
                u32(local + 22) == size) { "ZIP local sizes/CRC mismatch" }
            directory += BackupZipEntry(name, size, crc, localOffset, compressedSize, payloadEnd, flags)
            cursor = next.toInt()
        }
        require(cursor == end && directory.map { it.offset }.distinct().size == count &&
            directory.minOf { it.offset } == 0L) { "Ambiguous ZIP directory" }
        val ordered = directory.sortedBy { it.offset }
        ordered.forEachIndexed { index, entry ->
            val nextOffset = ordered.getOrNull(index + 1)?.offset ?: centralOffset
            val gap = nextOffset - entry.payloadEnd
            if ((entry.flags and 8) == 0) require(gap == 0L) { "Unindexed ZIP data" }
            else {
                val descriptor = entry.payloadEnd.toInt()
                val start = when (gap) {
                    12L -> descriptor
                    16L -> { require(u32(descriptor) == 0x08074b50L) { "Invalid ZIP data descriptor" }; descriptor + 4 }
                    else -> throw IllegalArgumentException("Invalid ZIP data descriptor length")
                }
                require(u32(start) == entry.crc && u32(start + 4) == entry.compressedSize && u32(start + 8) == entry.size) {
                    "ZIP data descriptor mismatch"
                }
            }
        }
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(bytes.inputStream()).use { zip ->
            ordered.forEach { expected ->
                val entry = zip.nextEntry ?: throw IllegalArgumentException("ZIP local entries missing")
                require(entry.name == expected.name) { "ZIP directory/local name mismatch" }
                val entryLimit = if (entry.name.endsWith(".json", ignoreCase = true)) BACKUP_JSON_LIMIT else BACKUP_ENTRY_LIMIT
                val data = SafeZipReader.readEntryBytes(zip, entry, entryLimit.toLong(), BACKUP_TOTAL_LIMIT - total)
                total += data.size
                require(data.size.toLong() == expected.size && entry.crc == expected.crc) { "ZIP entry size/CRC mismatch" }
                zip.closeEntry()
                if (entry.isDirectory) require(data.isEmpty()) { "ZIP directory contains data" }
                else entries[entry.name] = data
            }
            require(zip.nextEntry == null) { "ZIP entries absent from central directory" }
        }
        return entries
    }

    private fun decodeBackupUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()

    internal fun strictBackupJson(bytes: ByteArray, limit: Int = BACKUP_JSON_LIMIT): Any {
        require(bytes.isNotEmpty() && bytes.size <= limit) { "JSON empty or size limit exceeded" }
        val text = decodeBackupUtf8(bytes).removePrefix("\uFEFF")
        StrictBackupJsonSyntax(text).validate()
        return JSONTokener(text).nextValue()
    }

    // Android's org.json accepts comments, duplicate keys and trailing garbage: destructive
    // restore must reject these before using the existing canonical model parsers.
    private class StrictBackupJsonSyntax(private val text: String) {
        private var cursor = 0
        fun validate() {
            value(0)
            whitespace()
            require(cursor == text.length) { "Trailing JSON data" }
        }
        private fun whitespace() {
            while (cursor < text.length && text[cursor] in " \t\r\n") cursor++
        }
        private fun take(ch: Char): Boolean {
            whitespace()
            if (cursor >= text.length || text[cursor] != ch) return false
            cursor++
            return true
        }
        private fun value(depth: Int) {
            require(depth <= 64) { "JSON nesting limit exceeded" }
            whitespace()
            require(cursor < text.length) { "Truncated JSON" }
            when (text[cursor]) {
                '{' -> {
                    cursor++
                    val keys = mutableSetOf<String>()
                    if (!take('}')) {
                        do {
                            whitespace()
                            require(keys.add(string())) { "Duplicate JSON key" }
                            require(take(':')) { "Invalid JSON object" }
                            value(depth + 1)
                            if (take('}')) return
                            require(take(',')) { "Invalid JSON object separator" }
                        } while (true)
                    }
                }
                '[' -> {
                    cursor++
                    if (!take(']')) {
                        do {
                            value(depth + 1)
                            if (take(']')) return
                            require(take(',')) { "Invalid JSON array separator" }
                        } while (true)
                    }
                }
                '"' -> string()
                else -> {
                    val start = cursor
                    while (cursor < text.length && text[cursor] !in " \t\r\n,]}:") cursor++
                    val token = text.substring(start, cursor)
                    require(token in listOf("true", "false", "null") ||
                        token.matches(Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) &&
                        token.toDoubleOrNull()?.isFinite() == true) { "Invalid JSON value" }
                }
            }
        }
        private fun string(): String {
            val start = cursor
            require(cursor < text.length && text[cursor++] == '"') { "JSON string expected" }
            while (cursor < text.length) {
                val ch = text[cursor++]
                require(ch >= ' ') { "Unescaped JSON control character" }
                if (ch == '"') return JSONTokener(text.substring(start, cursor)).nextValue() as String
                if (ch == '\\') {
                    require(cursor < text.length) { "Truncated JSON escape" }
                    val escaped = text[cursor++]
                    require(escaped in "\"\\/bfnrtu") { "Invalid JSON escape" }
                    if (escaped == 'u') {
                        require(cursor + 4 <= text.length && text.substring(cursor, cursor + 4)
                            .all { it in "0123456789abcdefABCDEF" }) { "Invalid Unicode escape" }
                        cursor += 4
                    }
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }
    }

    private fun readValidatedBackup(bytes: ByteArray): ValidatedBackup {
        try {
            require(bytes.isNotEmpty() && bytes.size <= if (looksLikeZip(bytes)) BACKUP_TOTAL_LIMIT else BACKUP_JSON_LIMIT) { "Backup empty or size limit exceeded" }
            val entries = if (looksLikeZip(bytes)) validatedZipEntries(bytes) else emptyMap()
            val json = if (entries.isEmpty()) bytes else entries["backup.json"] ?: run {
                val candidates = entries.filterKeys { it.endsWith(".json", ignoreCase = true) }
                require(candidates.size == 1) { "ZIP must contain one unambiguous backup JSON" }
                candidates.values.single()
            }
            val raw = strictBackupJson(json)
            val root = when (raw) {
                is JSONObject -> raw
                is JSONArray -> if (looksLikeBankArray(raw)) JSONObject().put("banks", raw)
                    else JSONObject().put("id", "bank_json_preview").put("name", "导入题库").put("questions", raw)
                else -> throw IllegalArgumentException("Backup JSON must be an object or array")
            }
            validateBackupFields(root, strings = listOf("kind", "app", "exportedBy", "activeBankId"),
                integers = listOf("version", "schemaVersion", "crossPlatformSchemaVersion"))
            listOf("version", "schemaVersion").forEach { key ->
                if (root.has(key) && !root.isNull(key)) require(root.getInt(key) in 1..3) { "Unsupported backup version" }
            }
            if (root.has("crossPlatformSchemaVersion")) require(root.getInt("crossPlatformSchemaVersion") == 1) {
                "Unsupported cross-platform schema"
            }
            require(!root.has("crossPlatform") || root.optJSONObject("crossPlatform") != null) { "Invalid canonical state" }
            val bankArray = if (root.has("questions")) {
                validateQuestionArray(root.getJSONArray("questions"))
                JSONArray().put(JSONObject().put("id", root.optString("id").ifBlank { "bank_json_preview" })
                    .put("name", root.optString("name", root.optString("bankName", root.optString("title", "导入题库"))))
                    .put("groupName", root.optString("groupName", root.optString("group", DEFAULT_BANK_GROUP_NAME)))
                    .put("questions", root.getJSONArray("questions")))
            } else optionalBackupArray(root, "banks")
            val canonical = root.optJSONObject("crossPlatform") ?: root
            require(root.has("banks") || root.has("questions") ||
                listOf("wrongBook", "favoriteQuestions", "studyRecords", "favorites", "records")
                    .any(canonical::has)) { "No recognized backup content" }
            val bankIds = mutableSetOf<String>()
            for (i in 0 until bankArray.length()) {
                val bank = bankArray.getJSONObject(i)
                validateBackupFields(bank, strings = listOf("id", "name", "groupName"))
                require(bank.opt("id") is String && bank.optString("id").isNotBlank() && bankIds.add(bank.getString("id"))) { "Missing/duplicate bank ID" }
                val questions = bank.getJSONArray("questions")
                validateQuestionArray(questions)
                require(bank.optString("id") != "demo-bank" &&
                    !(bank.optString("name") == "示例题库" && questions.length() == 0)) { "Legacy demo bank would be discarded on restart" }
            }
            val parsedBanks = parseBanksJson(bankArray.toString())
            require(parsedBanks.size == bankArray.length()) { "Bank parsing would discard content" }
            val state = if (root.optJSONObject("crossPlatform") == null && isWebBackupJson(root) &&
                (root.optJSONObject("wrongBook") != null || root.has("favorites") || root.has("records"))) {
                canonicalizeLegacyWebContent(root, parsedBanks)
            } else canonical
            require(!state.has("favorites") && !state.has("records")) { "Unsupported or conflicting noncanonical state" }
            val wrongArray = optionalBackupArray(state, "wrongBook")
            val favoriteArray = optionalBackupArray(state, "favoriteQuestions")
            val recordArray = optionalBackupArray(state, "studyRecords")
            val slashedArray = optionalBackupArray(state, "slashedQuestions")
            validateBackupEntries(wrongArray, favoriteArray, recordArray, slashedArray)
            val wrong = parseWrongBookJson(wrongArray.toString())
            val favorites = parseFavoriteQuestionsJson(favoriteArray.toString())
            val records = parseStudyRecordsJson(recordArray.toString())
            val slashed = parseSlashedQuestionsJson(slashedArray.toString())
            require(wrong.size == wrongArray.length() && favorites.size == favoriteArray.length() &&
                records.size == recordArray.length() && slashed.size == slashedArray.length()) { "State parsing would discard content" }
            val repairs = parsedBanks.map(::sanitizeBankWithQuestionIdRepair).associateBy { it.bank.id }
            fun resolve(reference: Question, bankId: String?): Question {
                val repair = repairs[bankId]
                if (repair != null && reference.id in repair.affectedLegacyIds) {
                    val candidates = repair.repairs.filter { it.original.id == reference.id &&
                        questionMigrationFingerprint(it.original) == questionMigrationFingerprint(reference) }
                    require(candidates.size == 1) { "Ambiguous repaired question reference" }
                    return reference.copy(id = candidates.single().repaired.id)
                }
                return if (reference.id.isBlank()) reference.copy(id = UUID.randomUUID().toString()) else reference
            }
            // Preserve embedded snapshots, even when their source bank no longer exists.
            val repairedWrong = wrong.map { it.copy(question = resolve(it.question, it.bankId)) }.map(::sanitizeWrongEntry)
            val repairedFavorites = favorites.map { it.copy(question = resolve(it.question, it.bankId)) }.map(::sanitizeFavoriteEntry)
            require(repairedFavorites.map { it.bankId + "#" + it.question.id }.distinct().size == favorites.size) {
                "Duplicate favorites would be discarded on restart"
            }
            require(records.map { it.id }.distinct().size == records.size) { "Duplicate record ID" }
            val repairedRecords = records.map { record -> record.copy(questionResults = record.questionResults.map { result ->
                result.copy(question = resolve(result.question, result.sourceBankId ?: record.bankId))
            }) }
            val repairedSlashed = slashed.map { entry ->
                val repair = repairs[entry.bankId]
                require(repair != null) { "Slashed question source bank missing" }
                if (entry.questionKey in repair.affectedLegacyIds) require(repair.repairs.count {
                    it.original.id == entry.questionKey
                } == 1) { "Ambiguous slashed question ID" }
                entry.copy(questionKey = resolveRepairedQuestionByLegacyId(entry.questionKey, repair)?.id ?: entry.questionKey)
            }
            val repairedBanks = parsedBanks.map { repairs.getValue(it.id).bank }
            require(sanitizeSlashedEntries(repairedSlashed, repairedBanks).size == slashed.size) { "Slashed state would be discarded" }
            val content = BackupContent(repairedBanks, repairedWrong, repairedFavorites, repairedRecords, repairedSlashed,
                root.optString("activeBankId").takeIf { it in bankIds } ?: repairedBanks.firstOrNull()?.id)
            val assets = entries.filterKeys { it.startsWith("assets/") }
            contentQuestions(content).forEach { validateBackupQuestionAssets(it, assets) }
            val sourceVersion = listOf("schemaVersion", "version").firstOrNull { root.has(it) && !root.isNull(it) }
                ?.let(root::getInt)
            return ValidatedBackup(content, assets, BackupContentPreview(
                bankCount = content.banks.size, questionCount = content.banks.sumOf { it.questions.size },
                wrongCount = content.wrong.size, favoriteCount = content.favorites.size, recordCount = content.records.size,
                sourceVersion = sourceVersion, sourceKind = root.optString("kind").ifBlank { "unversioned_content" },
                exportedBy = root.optString("exportedBy").ifBlank { null },
                exportedAt = parseBackupTimeMillis(root.opt("exportedAt")), assetCount = assets.size,
                slashedCount = content.slashed.size
            ))
        } catch (failure: Exception) {
            if (failure is IllegalArgumentException) throw failure
            throw IllegalArgumentException("Backup validation failed: ${failure.message}", failure)
        }
    }

    private fun optionalBackupArray(root: JSONObject, key: String): JSONArray {
        if (!root.has(key)) return JSONArray()
        return root.optJSONArray(key) ?: throw IllegalArgumentException("$key must be an array")
    }

    private fun validateBackupFields(
        root: JSONObject,
        strings: List<String> = emptyList(),
        integers: List<String> = emptyList(),
        numbers: List<String> = emptyList(),
        booleans: List<String> = emptyList(),
        stringArrays: List<String> = emptyList()
    ) {
        strings.forEach { key ->
            require(!root.has(key) || root.isNull(key) || root.get(key) is String) { "$key must be a string" }
        }
        (integers + numbers).forEach { key ->
            if (root.has(key) && !root.isNull(key)) {
                val value = root.get(key)
                require(value is Number && value.toDouble().isFinite()) { "$key must be a finite number" }
                if (key in integers) {
                    require(value is Int || value is Long) { "$key must be an integer" }
                    val intKeys = listOf("version", "schemaVersion", "crossPlatformSchemaVersion", "order", "width", "height",
                        "total", "correct", "wrongCount", "rightCount", "reviewRightCount", "streakCorrectCount", "reviewLevel",
                        "durationSeconds", "duration")
                    if (key in intKeys) require(value.toLong() in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "$key exceeds integer range" }
                }
            }
        }
        booleans.forEach { key ->
            require(!root.has(key) || root.isNull(key) || root.get(key) is Boolean) { "$key must be boolean" }
        }
        stringArrays.forEach { key ->
            if (root.has(key)) {
                val array = root.getJSONArray(key)
                for (i in 0 until array.length()) require(array.get(i) is String) { "$key must contain only strings" }
            }
        }
    }

    private fun validateQuestionArray(array: JSONArray) {
        for (i in 0 until array.length()) validateBackupQuestion(array.getJSONObject(i))
        require(parseQuestionsArray(array).size == array.length()) { "Question parsing would discard content" }
    }

    private fun validateBackupQuestion(question: JSONObject): Question {
        // Web exports auto-numbered questions as integers. Explicit labels such as "01-A" stay strings.
        val number = question.opt("number")
        require(question.isNull("number") || number is String || number is Int || number is Long) {
            "Invalid question number"
        }
        validateBackupFields(question,
            strings = listOf("id", "type", "question", "analysis", "category", "group", "volume", "subject", "grade",
                "difficulty", "source", "sourceFileId", "reviewStatus"),
            integers = listOf("version"), numbers = listOf("score", "aiConfidence"),
            stringArrays = listOf("knowledgePoints", "tags", "warnings"))
        require(!question.has("question") || question.opt("question") is String) { "Invalid question text" }
        if (question.has("type")) {
            val type = question.optString("type").trim().lowercase(Locale.ROOT).replace("-", "_").replace(" ", "_")
            require(type in listOf("", "single", "single_choice", "singlechoice", "choice", "radio", "multiple",
                "multiple_choice", "multiplechoice", "multi", "checkbox", "judge", "judgement", "judgment", "true_false",
                "truefalse", "boolean", "matching", "cloze", "cloze_test", "clozetest", "blank", "fill_blank", "fillblank", "fill_in_blank", "short", "subjective", "essay", "qa", "question_answer")) {
                "Unknown question type would fall back to single choice"
            }
        }
        val options = question.opt("options")
        if (question.has("options")) {
            require(options is JSONArray || options is JSONObject) { "Invalid question options" }
            fun option(value: Any) {
                require(value is String && value.isNotBlank() || value is JSONObject) { "Invalid option" }
                if (value is JSONObject) {
                    validateBackupFields(value, strings = listOf("key", "text", "value", "content", "label"))
                    require(listOf("text", "value", "content", "label").any { value.optString(it).isNotBlank() } || com.yiqiu.shirohaquiz.importer.model.OptionPictures.fromJson("", value).isNotBlank()) { "Empty option would be lost" }
                }
            }
            if (options is JSONArray) for (i in 0 until options.length()) option(options.get(i))
            if (options is JSONObject) options.keys().forEach { key -> require(key.isNotBlank()); option(options.get(key)) }
        }
        listOf("answer", "answers", "correctAnswer", "correctAnswers").forEach { key ->
            if (question.has(key)) {
                val value = question.get(key)
                require(value is String || value is JSONArray) { "Invalid answer" }
                if (value is JSONArray) for (i in 0 until value.length()) require(value.get(i) is String) { "Invalid answer element" }
            }
        }
        if (question.has("clozeItems")) {
            require(parseQuestionType(question.optString("type")) == QuestionType.CLOZE) { "Cloze items on non-cloze question" }
            val items = question.getJSONArray("clozeItems")
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                validateBackupFields(item, strings = listOf("answer", "analysis"), integers = listOf("number"))
                require(item.getInt("number") > 0) { "Invalid cloze number" }
                val opts = item.getJSONArray("options")
                require(opts.length() >= 2) { "Incomplete cloze options" }
                for (j in 0 until opts.length()) {
                    val option = opts.getJSONObject(j)
                    validateBackupFields(option, strings = listOf("key", "text"))
                    require(option.optString("key").isNotBlank()) { "Invalid cloze option key" }
                }
            }
        }
        // Handwriting is optional metadata. Corrupt/oversized ink must never make the entire
        // bank restore fail: parseQuestion filters it and records an import warning.
        if (question.has("blankAnswers")) {
            val blanks = question.getJSONArray("blankAnswers")
            require(blanks.length() == 0 || parseQuestionType(question.optString("type")) == QuestionType.BLANK) {
                "Structured blank answers on non-blank question would be lost"
            }
            for (i in 0 until blanks.length()) {
                val value = blanks.get(i)
                require(value is String || value is JSONArray) { "Invalid structured blank answer" }
                if (value is JSONArray) {
                    for (j in 0 until value.length()) require(value.get(j) is String) { "Invalid blank answer element" }
                    require((0 until value.length()).map { value.getString(it).trim() }.filter { it.isNotBlank() }
                        .distinct().size <= 3) { "Blank answer alternatives would be truncated" }
                }
            }
        }
        val images = optionalBackupArray(question, "images")
        for (i in 0 until images.length()) {
            val image = images.getJSONObject(i)
            validateBackupFields(image, strings = listOf("id", "localPath", "dataUrl", "dataUri", "src", "url", "sourceName", "name", "alt"),
                integers = listOf("order", "width", "height", "sizeBytes"))
            require(listOf("localPath", "dataUrl", "dataUri", "src", "url").any { image.optString(it).isNotBlank() }) { "Image path missing" }
        }
        val parsed = parseQuestion(question)
        require(parsed.images.size == images.length()) { "Image parsing would discard content" }
        require(parsed.question.isNotBlank() || parsed.images.isNotEmpty()) { "Empty question snapshot" }
        if (options is JSONArray) require(parsed.options.size == options.length()) { "Option parsing would discard content" }
        if (options is JSONObject) require(parsed.options.size == options.length()) { "Option parsing would discard content" }
        return parsed
    }

    private fun validateBackupEntries(wrong: JSONArray, favorites: JSONArray, records: JSONArray, slashed: JSONArray) {
        for (i in 0 until wrong.length()) {
            val entry = wrong.getJSONObject(i)
            validateBackupFields(entry, strings = listOf("bankId", "bankName", "source", "status"),
                integers = listOf("timestamp", "wrongCount", "rightCount", "reviewRightCount", "streakCorrectCount", "lastWrongAt",
                    "lastCorrectAt", "lastReviewedAt", "nextReviewAt", "reviewLevel"), stringArrays = listOf("lastAnswer"))
            require(entry.opt("bankId") is String && entry.optString("bankId").isNotBlank()) { "Wrong question bank ID missing" }
            listOf("wrongCount", "rightCount", "reviewRightCount", "streakCorrectCount").forEach { key ->
                require(!entry.has(key) || entry.getInt(key) >= 0) { "Negative wrong/review counter" }
            }
            require(!entry.has("reviewLevel") || entry.getInt("reviewLevel") in 0..5) { "Review level would be clamped" }
            require(!entry.has("status") || WrongStatus.values().any { it.label == entry.optString("status") }) { "Unknown wrong question status" }
            validateBackupQuestion(entry.getJSONObject("question"))
        }
        for (i in 0 until favorites.length()) {
            val entry = favorites.getJSONObject(i)
            validateBackupFields(entry, strings = listOf("bankId", "bankName"), integers = listOf("favoritedAt"))
            require(entry.opt("bankId") is String && entry.optString("bankId").isNotBlank()) { "Favorite bank ID missing" }
            validateBackupQuestion(entry.getJSONObject("question"))
        }
        for (i in 0 until records.length()) {
            val record = records.getJSONObject(i)
            validateBackupFields(record, strings = listOf("id", "bankId", "bankName", "source", "title", "scopeType", "scopeName"),
                integers = listOf("total", "correct", "timestamp", "durationSeconds", "startedAt"),
                numbers = listOf("earnedScore", "totalScore"), booleans = listOf("autoSubmitted"))
            require(record.opt("id") is String && record.optString("id").isNotBlank()) { "Record ID missing" }
            require(record.optInt("total") >= 0 && record.optInt("correct") in 0..record.optInt("total")) { "Invalid record counts" }
            val results = optionalBackupArray(record, "questionResults")
            for (j in 0 until results.length()) {
                val result = results.getJSONObject(j)
                validateBackupFields(result, strings = listOf("answerText", "sourceBankId", "sourceBankName"),
                    numbers = listOf("earnedScore", "maxScore"), booleans = listOf("correct", "autoScored"),
                    stringArrays = listOf("userAnswer", "userBlankAnswers"))
                validateBackupQuestion(result.getJSONObject("question"))
            }
            require(parseStudyQuestionResults(results).size == results.length()) { "Record detail parsing would discard content" }
        }
        for (i in 0 until slashed.length()) {
            val entry = slashed.getJSONObject(i)
            validateBackupFields(entry, strings = listOf("bankId", "questionKey"), integers = listOf("slashedAt"))
            require(entry.optString("bankId").isNotBlank() && entry.optString("questionKey").isNotBlank()) { "Invalid slashed reference" }
        }
    }

    private fun canonicalizeLegacyWebContent(root: JSONObject, importedBanks: List<QuizBank>): JSONObject {
        require(!root.has("favoriteQuestions") && !root.has("studyRecords")) { "Conflicting legacy/canonical content" }
        val result = JSONObject()
        fun bankQuestion(bankId: String, questionId: String): Question {
            val candidates = importedBanks.firstOrNull { it.id == bankId }?.questions?.filter { it.id == questionId }.orEmpty()
            require(candidates.size == 1) { "Legacy state references missing/ambiguous question" }
            return candidates.single()
        }
        val wrong = JSONArray()
        if (root.has("wrongBook")) {
            val source = root.getJSONObject("wrongBook")
            source.keys().forEach { bankId ->
                val entries = source.getJSONArray(bankId)
                for (i in 0 until entries.length()) {
                    val entry = entries.getJSONObject(i)
                    validateBackupFields(entry, strings = listOf("id", "status"),
                        integers = listOf("wrongCount", "rightCount", "reviewRightCount", "streakCorrectCount", "reviewLevel"))
                    val question = bankQuestion(bankId, entry.getString("id"))
                    val now = System.currentTimeMillis()
                    val time = if (entry.has("lastWrongAt")) requireBackupTime(entry.get("lastWrongAt")) else now
                    val item = JSONObject(entry.toString()).put("bankId", bankId)
                        .put("bankName", importedBanks.first { it.id == bankId }.name)
                        .put("question", questionToJson(question)).put("lastAnswer", JSONArray())
                        .put("source", "web-backup").put("timestamp", time).put("lastWrongAt", time)
                    listOf("lastCorrectAt", "lastReviewedAt", "nextReviewAt").forEach { key ->
                        if (entry.has(key) && !entry.isNull(key)) item.put(key, requireBackupTime(entry.get(key)))
                    }
                    wrong.put(item)
                }
            }
        }
        val favorites = JSONArray()
        if (root.has("favorites")) {
            val source = root.getJSONObject("favorites")
            source.keys().forEach { bankId ->
                val ids = source.getJSONArray(bankId)
                for (i in 0 until ids.length()) {
                    require(ids.get(i) is String) { "Legacy favorite ID must be a string" }
                    val question = bankQuestion(bankId, ids.getString(i))
                    favorites.put(JSONObject().put("bankId", bankId)
                        .put("bankName", importedBanks.first { it.id == bankId }.name)
                        .put("question", questionToJson(question)).put("favoritedAt", System.currentTimeMillis()))
                }
            }
        }
        val records = JSONArray()
        val sourceRecords = optionalBackupArray(root, "records")
        for (i in 0 until sourceRecords.length()) {
            val record = sourceRecords.getJSONObject(i)
            validateBackupFields(record, strings = listOf("id", "bankId", "bankName", "mode", "scopeType", "scopeName"),
                integers = listOf("total", "correct", "duration"), numbers = listOf("score", "totalScore"),
                booleans = listOf("autoSubmitted"))
            val bankId = record.optString("bankId").ifBlank { null }
            val details = optionalBackupArray(record, "details")
            val results = JSONArray()
            for (j in 0 until details.length()) {
                val detail = details.getJSONObject(j)
                validateBackupFields(detail, strings = listOf("questionId", "type", "category", "sourceBankId", "sourceBankName"),
                    numbers = listOf("score", "fullScore"), booleans = listOf("correct"),
                    stringArrays = listOf("chosen", "userBlankAnswers"))
                val sourceBankId = detail.optString("sourceBankId").ifBlank { bankId }
                val nested = detail.optJSONObject("nativeQuestion") ?: detail.optJSONObject("question")
                val question = when {
                    nested != null -> { validateBackupQuestion(nested); parseQuestion(nested) }
                    importedBanks.any { it.id == sourceBankId && it.questions.any { q -> q.id == detail.optString("questionId") } } ->
                        bankQuestion(sourceBankId.orEmpty(), detail.optString("questionId"))
                    else -> {
                        require(detail.opt("question") is String && detail.getString("question").isNotBlank()) { "Legacy record detail has no usable question" }
                        val snapshot = JSONObject(detail.toString()).put("id", detail.optString("questionId").ifBlank { "record_question_${i}_$j" })
                        validateBackupQuestion(snapshot)
                        parseQuestion(snapshot)
                    }
                }
                val answers = detail.optJSONArray("answer") ?: JSONArray(question.answer)
                for (a in 0 until answers.length()) require(answers.get(a) is String) { "Legacy record answer invalid" }
                results.put(JSONObject().put("question", questionToJson(question))
                    .put("userAnswer", detail.optJSONArray("chosen") ?: JSONArray())
                    .put("userBlankAnswers", detail.optJSONArray("userBlankAnswers") ?: JSONArray())
                    .put("correct", detail.optBoolean("correct"))
                    .put("answerText", if (MultiBlankSupport.hasStructuredAnswers(question))
                        MultiBlankSupport.expectedAnswerText(question.blankAnswers) else
                        (0 until answers.length()).joinToString(" / ") { answers.getString(it) })
                    .put("earnedScore", detail.opt("score")).put("maxScore", detail.opt("fullScore"))
                    .put("autoScored", true).put("sourceBankId", sourceBankId)
                    .put("sourceBankName", detail.optString("sourceBankName")))
            }
            val timestamp = when {
                record.has("timestamp") -> requireBackupTime(record.get("timestamp"))
                record.has("date") -> requireBackupTime(record.get("date"))
                else -> System.currentTimeMillis()
            }
            records.put(JSONObject().put("id", record.optString("id").ifBlank { "record_web_$i" })
                .put("bankId", bankId).put("bankName", record.optString("bankName"))
                .put("source", "web").put("title", record.optString("mode", "练习"))
                .put("total", record.optInt("total", results.length())).put("correct", record.optInt("correct"))
                .put("timestamp", timestamp).put("durationSeconds", record.opt("duration"))
                .put("autoSubmitted", record.optBoolean("autoSubmitted"))
                .put("startedAt", if (record.has("startedAt") && !record.isNull("startedAt")) requireBackupTime(record.get("startedAt")) else null)
                .put("earnedScore", record.opt("score")).put("totalScore", record.opt("totalScore"))
                .put("scopeType", record.opt("scopeType")).put("scopeName", record.opt("scopeName"))
                .put("questionResults", results))
        }
        return result.put("wrongBook", wrong).put("favoriteQuestions", favorites).put("studyRecords", records)
            .put("slashedQuestions", optionalBackupArray(root, "slashedQuestions"))
    }

    private fun requireBackupTime(value: Any): Long = parseBackupTimeMillis(value)
        ?: throw IllegalArgumentException("Invalid backup timestamp")

    private fun contentQuestions(content: BackupContent): List<Question> = buildList {
        content.banks.forEach { addAll(it.questions) }
        content.wrong.forEach { add(it.question) }
        content.favorites.forEach { add(it.question) }
        content.records.forEach { record -> record.questionResults.forEach { add(it.question) } }
    }

    private fun validateBackupQuestionAssets(question: Question, assets: Map<String, ByteArray>) {
        question.images.forEach { image ->
            val path = image.localPath.trim()
            when {
                path.startsWith("data:image/", ignoreCase = true) -> backupDataImage(path)
                path.startsWith("assets/") -> require(SafeZipReader.isSafeEntryName(path) && assets[path]?.isNotEmpty() == true) { "Referenced ZIP asset missing/unsafe" }
                else -> require(isRemoteBackupImage(path)) { "Backup image is not self-contained; export an asset ZIP instead" }
            }
        }
        val embedded = embeddedDataImageRegex.findAll(question.question).toList()
        require(Regex("data:image/", RegexOption.IGNORE_CASE).findAll(question.question).count() == embedded.size) { "Invalid/unsupported embedded data image" }
        embedded.forEach { backupDataImage(it.groupValues[2]) }
        (listOf(question.question, question.analysis) + question.options.map { it.text }).forEach { text ->
            backupMarkdownImageRegex.findAll(text).forEach { match ->
                val path = match.groupValues[1]
                when {
                    path.startsWith("assets/") -> throw IllegalArgumentException("Local inline images must use the standard structured images field")
                    path.startsWith("data:image/", ignoreCase = true) -> backupDataImage(path)
                    else -> require(isRemoteBackupImage(path)) { "Inline backup image is not self-contained" }
                }
            }
        }
    }

    private val backupMarkdownImageRegex = Regex("""!\[[^\]]*\]\(\s*([^\s)]+)[^)]*\)""")

    private fun backupDataImage(uri: String): ParsedDataImage {
        val data = parseDataImageUri(uri) ?: throw IllegalArgumentException("Invalid data image")
        val raw = uri.substringAfter(',').replace(Regex("\\s+"), "")
        require(raw.matches(Regex("[A-Za-z0-9+/]+={0,2}")) &&
            ('=' !in raw || raw.length % 4 == 0) && data.bytes.size <= BACKUP_ENTRY_LIMIT &&
            Base64.encodeToString(data.bytes, Base64.NO_WRAP).trimEnd('=') == raw.trimEnd('=')) { "Invalid base64 image encoding" }
        return data
    }

    private fun isRemoteBackupImage(path: String): Boolean = runCatching {
        val uri = java.net.URI(path)
        uri.scheme?.lowercase(Locale.ROOT) in listOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null
    }.getOrDefault(false)

    private fun materializeBackupContent(backup: ValidatedBackup, assetDir: File): BackupContent {
        val installedImages = mutableMapOf<String, String>()
        var installedBytes = 0L
        fun save(key: String, bytes: ByteArray, extension: String): String = installedImages.getOrPut(key) {
            installedBytes += bytes.size
            check(bytes.isNotEmpty() && bytes.size <= BACKUP_ENTRY_LIMIT && installedBytes <= BACKUP_TOTAL_LIMIT) { "Restored asset size limit exceeded" }
            check(assetDir.isDirectory || assetDir.mkdirs()) { "Cannot create restore assets" }
            val file = File(assetDir, "${UUID.randomUUID()}.$extension")
            writeSyncedFile(file, bytes)
            check(file.readBytes().contentEquals(bytes)) { "Restored asset verification failed" }
            file.absolutePath
        }
        fun install(question: Question): Question {
            val images = question.images.map { image ->
                val path = image.localPath.trim()
                val installed = when {
                    path.startsWith("assets/") -> {
                        val extension = File(path).extension.replace(Regex("[^A-Za-z0-9]"), "").take(12).ifBlank { "bin" }
                        save(path, backup.assets.getValue(path), extension)
                    }
                    path.startsWith("data:image/", ignoreCase = true) -> {
                        val data = parseDataImageUri(path) ?: error("Validated data image became invalid")
                        save(path, data.bytes, data.extension)
                    }
                    else -> path
                }
                if (installed == path) image else image.copy(localPath = installed, sizeBytes = File(installed).length())
            }
            val withImages = question.copy(images = images)
            if (!question.question.contains("data:image/", ignoreCase = true)) return withImages
            // Reuse the existing embedded-image transformation, but reject its silent failure paths.
            val directory = File(assetDir, "embedded_${UUID.randomUUID()}")
            check(directory.mkdirs()) { "Cannot create embedded image assets" }
            val matches = embeddedDataImageRegex.findAll(question.question).toList()
            val converted = convertEmbeddedDataImages(withImages, directory)
            val added = converted.images.drop(images.size)
            check(added.size == matches.size && !converted.question.contains("data:image/", ignoreCase = true)) { "Embedded image conversion would lose data" }
            added.zip(matches).forEach { (image, match) ->
                val expected = parseDataImageUri(match.groupValues[2]) ?: error("Invalid embedded data image")
                val file = File(image.localPath)
                check(file.isFile && file.readBytes().contentEquals(expected.bytes)) { "Embedded asset conversion failed" }
                FileOutputStream(file, true).use { it.fd.sync() }
                installedBytes += expected.bytes.size
                check(installedBytes <= BACKUP_TOTAL_LIMIT) { "Restored asset size limit exceeded" }
            }
            return converted
        }
        val content = backup.content
        return content.copy(
            banks = content.banks.map { it.copy(questions = it.questions.map(::install)) },
            wrong = content.wrong.map { it.copy(question = install(it.question)) },
            favorites = content.favorites.map { it.copy(question = install(it.question)) },
            records = content.records.map { record -> record.copy(questionResults = record.questionResults.map {
                it.copy(question = install(it.question))
            }) }
        )
    }

    fun importBackupJson(context: Context, rawText: String): String {
        return importBackupBytes(
            context = context,
            fileName = "backup.json",
            bytes = rawText.toByteArray(Charsets.UTF_8)
        )
    }

    fun importBackupBytes(context: Context, fileName: String, bytes: ByteArray): String {
        appContext = context.applicationContext
        if (bytes.isEmpty()) return "导入失败：文件内容为空。"
        val lowerName = fileName.lowercase()
        return if (lowerName.endsWith(".zip") || looksLikeZip(bytes)) {
            importBackupZip(context, bytes)
        } else {
            importBackupJsonInternal(context, bytes.toString(Charsets.UTF_8), emptyMap())
        }
    }

    fun parseImportJsonBank(rawText: String): QuizBank? {
        return parseImportJsonPreview(rawText)?.banks?.singleOrNull()
    }

    fun parseImportJsonPreview(rawText: String): JsonImportPreview? {
        if (rawText.firstOrNull { !it.isWhitespace() } !in listOf('[', '{')) return null
        return runCatching { parseStandaloneJsonPreview(rawText) }.getOrNull()
    }

    private fun parseStandaloneJsonPreview(rawText: String): JsonImportPreview? {
        val text = rawText.trim()
        if (text.isBlank()) return null

        return if (text.startsWith("[")) {
            val array = JSONArray(text)
            if (looksLikeBankArray(array)) {
                val parsedBanks = parseBanksArray(array)
                if (parsedBanks.isEmpty()) return null
                JsonImportPreview(
                    banks = parsedBanks,
                    kind = "multi_bank_array",
                    message = "检测到多题库 JSON：共 ${parsedBanks.size} 个题库，将只导入题库内容。"
                )
            } else {
                val bank = parseStandaloneQuestionArrayBank(array) ?: return null
                JsonImportPreview(
                    banks = listOf(bank),
                    kind = "question_array",
                    message = "检测到题目数组 JSON：共 ${bank.questions.size} 题，将导入为一个新题库。"
                )
            }
        } else {
            val root = JSONObject(text)
            val banksArray = root.optJSONArray("banks")
            val standaloneBank = parseStandaloneBankJsonObject(root)
            when {
                standaloneBank != null -> JsonImportPreview(
                    banks = listOf(standaloneBank),
                    kind = "single_bank",
                    message = "检测到 JSON 单题库：${standaloneBank.name}，共 ${standaloneBank.questions.size} 题。"
                )
                banksArray != null -> {
                    val parsedBanks = parseBanksArray(banksArray)
                    if (parsedBanks.isEmpty()) return null
                    val webBackup = isWebBackupJson(root)
                    JsonImportPreview(
                        banks = parsedBanks,
                        kind = when {
                            webBackup -> "web_backup"
                            root.optString("kind") == "shiroha_quiz_full_backup" -> "full_backup"
                            else -> "multi_bank_backup"
                        },
                        message = if (webBackup) {
                            "检测到 Web 备份包：共 ${parsedBanks.size} 个题库；将同步可映射的错题本、收藏夹和学习记录，平台专用设置不会跨端覆盖。"
                        } else {
                            "检测到多题库 JSON：共 ${parsedBanks.size} 个题库，将只导入题库内容。"
                        }
                    )
                }
                else -> null
            }
        }
    }

    private fun parseStandaloneJsonBanks(rawText: String): List<QuizBank> {
        return parseStandaloneJsonPreview(rawText)?.banks.orEmpty()
    }

    private fun looksLikeBankArray(array: JSONArray): Boolean {
        if (array.length() == 0) return false
        val firstObject = array.optJSONObject(0) ?: return false
        return firstObject.optJSONArray("questions") != null
    }

    private fun isWebBackupJson(root: JSONObject): Boolean {
        if (!root.has("banks")) return false
        val kind = root.optString("kind")
        if (kind == "shiroha_quiz_selected_banks" || root.optString("exportType") == "question_banks") return false
        if (kind.startsWith("shiroha_quiz_web") || root.has("crossPlatform")) return true
        if (kind.startsWith("shiroha_quiz")) return false
        return root.optString("app").equals("Shiroha Quiz", ignoreCase = true) ||
            root.has("schemaVersion") ||
            root.has("exportType") ||
            root.has("settings") ||
            root.has("favorites") ||
            root.has("records")
    }

    private fun parseStandaloneQuestionArrayBank(array: JSONArray): QuizBank? {
        val questions = parseQuestionsArray(array)
        if (questions.isEmpty()) return null
        return sanitizeBank(
            QuizBank(
                id = "bank_json_${System.currentTimeMillis()}",
                name = "导入题库",
                groupName = DEFAULT_BANK_GROUP_NAME,
                questions = questions
            )
        )
    }

    private fun parseStandaloneBankJsonObject(root: JSONObject): QuizBank? {
        val questionsArray = root.optJSONArray("questions") ?: return null
        val questions = parseQuestionsArray(questionsArray)
        if (questions.isEmpty()) return null

        val rawName = listOf(
            root.optString("name"),
            root.optString("bankName"),
            root.optString("title")
        ).firstOrNull { it.isNotBlank() }.orEmpty()
        val rawGroupName = listOf(
            root.optString("groupName"),
            root.optString("group"),
            root.optString("category")
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        return sanitizeBank(
            QuizBank(
                id = root.optString("id").ifBlank { "bank_json_${System.currentTimeMillis()}" },
                name = rawName.ifBlank { "导入题库" },
                groupName = rawGroupName.ifBlank { DEFAULT_BANK_GROUP_NAME },
                questions = questions,
                chapters = readBankChapters(root)
            )
        )
    }

    private data class BackupAsset(
        val backupPath: String,
        val file: File
    )

    private fun buildBackupZip(
        kind: String,
        selectedBanks: List<QuizBank>,
        includeWrongBook: Boolean,
        includeSlashedQuestions: Boolean,
        includeFavorites: Boolean,
        includeStudyRecords: Boolean
    ): ByteArray {
        val assetMapping = mutableMapOf<String, BackupAsset>()
        val root = buildBackupJson(
            kind = kind,
            selectedBanks = selectedBanks,
            includeWrongBook = includeWrongBook,
            includeSlashedQuestions = includeSlashedQuestions,
            includeFavorites = includeFavorites,
            includeStudyRecords = includeStudyRecords,
            assetMapping = assetMapping
        )
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            assetMapping.values
                .distinctBy { it.backupPath }
                .forEach { asset ->
                    if (asset.file.exists() && asset.file.isFile) {
                        zip.putNextEntry(ZipEntry(asset.backupPath))
                        asset.file.inputStream().use { input -> input.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
        }
        return output.toByteArray()
    }

    private fun buildBackupJson(
        kind: String,
        selectedBanks: List<QuizBank>,
        includeWrongBook: Boolean,
        includeSlashedQuestions: Boolean,
        includeFavorites: Boolean,
        includeStudyRecords: Boolean,
        assetMapping: MutableMap<String, BackupAsset>?
    ): JSONObject {
        val root = JSONObject()
        root.put("app", "Shiroha Quiz")
        root.put("kind", kind)
        root.put("version", 3)
        root.put("schemaVersion", 3)
        root.put("crossPlatformSchemaVersion", 1)
        root.put("exportedBy", "native")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("activeBankId", activeBankId)
        root.put("banks", JSONArray(banksToJson(if (includeStudyRecords) selectedBanks else selectedBanks.map { it.copy(practicedIds = emptySet(), studyNotes = emptyMap()) }, assetMapping, includeRecall = includeStudyRecords)))
        if (includeWrongBook) root.put("wrongBook", JSONArray(wrongBookToJson(wrongBook, assetMapping)))
        if (includeSlashedQuestions) root.put("slashedQuestions", JSONArray(slashedQuestionsToJson(slashedQuestions)))
        if (includeFavorites) root.put("favoriteQuestions", JSONArray(favoriteQuestionsToJson(favoriteQuestions, assetMapping)))
        if (includeStudyRecords) root.put("studyRecords", JSONArray(studyRecordsToJson(studyRecords, assetMapping)))
        return root
    }

    private fun importBackupZip(context: Context, bytes: ByteArray): String {
        val entries = mutableMapOf<String, ByteArray>()
        var totalSize = 0L
        val maxEntrySize = 20L * 1024 * 1024
        val maxTotalSize = 100L * 1024 * 1024
        val maxEntries = 1000
        runCatching {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    if (entries.size >= maxEntries) {
                        throw IllegalArgumentException("ZIP entry count exceeded.")
                    }
                    val name = SafeZipReader.normalizeEntryName(entry.name)
                    val data = SafeZipReader.readEntryBytes(
                        zip = zip,
                        entry = entry,
                        maxSize = if (name.endsWith(".json", ignoreCase = true)) BACKUP_JSON_LIMIT.toLong() else maxEntrySize,
                        maxTotalRemaining = maxTotalSize - totalSize
                    )
                    totalSize += data.size
                    require(name == entry.name && name !in entries) { "重复或不规范的 ZIP 路径" }
                    entries[name] = data
                    zip.closeEntry()
                }
            }
        }.getOrElse { return "导入失败：ZIP 备份无法读取。" }

        val jsonBytes = entries["backup.json"]
            ?: entries.entries.firstOrNull { it.key.endsWith(".json", ignoreCase = true) }?.value
            ?: return "导入失败：ZIP 备份中没有 backup.json。"
        val assetEntries = entries.filterKeys { it.startsWith("assets/") }
        return importBackupJsonInternal(context, jsonBytes.toString(Charsets.UTF_8), assetEntries)
    }

    private fun parseBackupTimeMillis(value: Any?, fallback: Long? = null): Long? {
        if (value == null || value == JSONObject.NULL) return fallback
        if (value is Number) return value.toLong().takeIf { it > 0 } ?: fallback
        val raw = value.toString().trim()
        if (raw.isBlank()) return fallback
        raw.toLongOrNull()?.takeIf { it > 0 }?.let { return it }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss"
        )
        patterns.forEach { pattern ->
            val parsed = runCatching {
                java.text.SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return fallback
    }

    private fun importedPracticeConfig(raw: String?, idMap: Map<String, String>): String? {
        if (raw.isNullOrBlank()) return null
        val config = try { JSONArray(raw) } catch (_: org.json.JSONException) { return null }
        val platform = config.optString(0)
        if (platform != "android-1" && platform != "web-1") return null
        val banks = config.optJSONArray(1) ?: return null
        val mapped = (0 until banks.length()).map { i ->
            val id = banks.opt(i) as? String ?: return null
            idMap[id] ?: id
        }
        // Web compares a sorted set. Android also uses these positions for search results.
        config.put(1, JSONArray(if (platform == "web-1") mapped.sorted() else mapped))
        return config.toString()
    }

    private fun uniqueRecordIds(records: List<StudyRecord>): List<StudyRecord> {
        val ids = studyRecords.mapTo(mutableSetOf()) { it.id }
        val existingGroups = studyRecords.mapNotNullTo(mutableSetOf()) { it.practiceGroupId }
        val groups = mutableMapOf<String, String>()
        return records.map { source ->
            val record = source.practiceGroupId?.takeIf { it in existingGroups }?.let { id ->
                source.copy(practiceGroupId = groups.getOrPut(id) { UUID.randomUUID().toString() })
            } ?: source
            if (record.id.isNotBlank() && ids.add(record.id)) record
            else record.copy(id = UUID.randomUUID().toString().also { ids.add(it) })
        }
    }

    private fun importBackupJsonInternal(
        context: Context,
        rawText: String,
        zipAssets: Map<String, ByteArray>
    ): String = try {
        withImportAssets(importDirectory(context)) { dir -> restoreImportedBackup(context, rawText, zipAssets, dir) }
    } catch (failure: java.io.IOException) {
        "导入失败：" + failure.message
    }

    private fun restoreImportedBackup(
        context: Context, rawText: String, zipAssets: Map<String, ByteArray>, assetDir: File
    ): String {
        appContext = context.applicationContext
        val text = rawText.trim()
        if (text.isBlank()) return "导入失败：文件内容为空。"

        val root = runCatching {
            if (text.startsWith("[")) {
                val array = JSONArray(text)
                if (looksLikeBankArray(array)) {
                    JSONObject().put("banks", array)
                } else {
                    JSONObject()
                        .put("name", "导入题库")
                        .put("groupName", DEFAULT_BANK_GROUP_NAME)
                        .put("questions", array)
                }
            } else {
                JSONObject(text)
            }
        }.getOrElse { return "导入失败：不是有效的 JSON / ZIP 备份文件。" }

        // 删掉最后一个题库后，完整备份仍可带有独立的作答记录。
        val canonicalStateRoot = root.optJSONObject("crossPlatform") ?: root
        val historyOnly = root.optJSONArray("banks")?.length() == 0 &&
            root.optString("kind") in setOf("shiroha_quiz_full_backup", "shiroha_quiz_web_full_backup") &&
            (canonicalStateRoot.optJSONArray("studyRecords")?.length() ?: 0) > 0
        val sourceBanks = if (historyOnly) {
            try {
                validateBackupEntries(JSONArray(), JSONArray(), canonicalStateRoot.getJSONArray("studyRecords"), JSONArray())
            } catch (error: Exception) {
                return "导入失败：学习记录无法解析。"
            }
            emptyList()
        } else runCatching { parseStandaloneJsonPreview(text)?.banks }
            .getOrElse { return "导入失败：题库数据无法解析。" }
            ?: return "导入失败：备份中没有可用题库。"
        val importedBankRepairs = sourceBanks
            .map { bank -> normalizeImportedBankAssets(bank, zipAssets, assetDir) }
            .map(::sanitizeBankWithQuestionIdRepair)
        val importedBanks = importedBankRepairs.map { it.bank }
        val importedRepairByBankId = importedBankRepairs.associateBy { it.bank.id }
        val isWebBackup = isWebBackupJson(root)
        val crossPlatformRoot = root.optJSONObject("crossPlatform")

        val idMap = mutableMapOf<String, String>()
        val now = System.currentTimeMillis()
        val importedNamesByGroup = mutableMapOf<String, MutableSet<String>>()
        val addedBanks = importedBanks.mapIndexed { index, bank ->
            val newId = "bank_${now}_$index"
            idMap[bank.id] = newId
            val cleanGroupName = normalizeBankGroupName(bank.groupName)
            val reservedNames = importedNamesByGroup.getOrPut(cleanGroupName) { mutableSetOf() }
            val cleanName = uniqueImportedBankName(
                rawName = bank.name,
                groupName = cleanGroupName,
                reservedNames = reservedNames
            )
            reservedNames += cleanName
            bank.copy(
                id = newId,
                name = cleanName,
                groupName = cleanGroupName
            )
        }
        fun publishBanks() {
            banks.addAll(addedBanks)
            val importedActiveBankId = root.optString("activeBankId")
            val mappedActiveBankId = idMap[importedActiveBankId]
            if (mappedActiveBankId != null) activeBankId = mappedActiveBankId
            else if (activeBankId == null && addedBanks.isNotEmpty()) activeBankId = addedBanks.first().id
        }

        // 旧 Web 备份没有 crossPlatform 时，按旧对象结构映射状态。
        var importedStateCount = 0
        if (isWebBackup && crossPlatformRoot == null) {
            val importedWrongBook = mutableListOf<WrongQuestionEntry>()
            val importedFavorites = mutableListOf<FavoriteQuestionEntry>()
            val importedRecords = mutableListOf<StudyRecord>()
            // Web wrongBook: {bankId: [{id, wrongCount, rightCount, lastWrongAt, lastCorrectAt, status}]}
            val webWrongBookObj = root.optJSONObject("wrongBook")
            if (webWrongBookObj != null) {
                val bankIdKeys = webWrongBookObj.keys()
                while (bankIdKeys.hasNext()) {
                    val originalBankId = bankIdKeys.next()
                    val mappedBankId = idMap[originalBankId] ?: continue
                    val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId } ?: continue
                    val entries = webWrongBookObj.optJSONArray(originalBankId) ?: continue
                    for (k in 0 until entries.length()) {
                        val entry = entries.optJSONObject(k) ?: continue
                        val qid = entry.optString("id")
                        val repair = importedRepairByBankId[originalBankId]
                        val repairedQuestion = resolveRepairedQuestionByLegacyId(qid, repair)
                        val question = repairedQuestion
                            ?.let { repaired -> mappedBank.questions.firstOrNull { it.id == repaired.id } }
                            ?: mappedBank.questions.firstOrNull { it.id == qid }
                            ?: continue
                        importedWrongBook.add(
                            WrongQuestionEntry(
                                bankId = mappedBankId,
                                bankName = mappedBank.name,
                                question = question,
                                lastAnswer = emptyList(),
                                source = "web-backup",
                                timestamp = parseBackupTimeMillis(entry.opt("lastWrongAt"), System.currentTimeMillis()) ?: System.currentTimeMillis(),
                                wrongCount = entry.optInt("wrongCount", 1),
                                rightCount = entry.optInt("rightCount", 0),
                                reviewRightCount = entry.optInt("reviewRightCount", 0),
                                streakCorrectCount = entry.optInt("streakCorrectCount", 0),
                                lastWrongAt = parseBackupTimeMillis(entry.opt("lastWrongAt"), System.currentTimeMillis()) ?: System.currentTimeMillis(),
                                lastCorrectAt = if (entry.has("lastCorrectAt") && !entry.isNull("lastCorrectAt")) parseBackupTimeMillis(entry.opt("lastCorrectAt")) else null,
                                status = entry.optString("status", "未掌握").ifBlank { "未掌握" },
                                lastReviewedAt = if (entry.has("lastReviewedAt") && !entry.isNull("lastReviewedAt")) parseBackupTimeMillis(entry.opt("lastReviewedAt")) else null,
                                nextReviewAt = if (entry.has("nextReviewAt") && !entry.isNull("nextReviewAt")) parseBackupTimeMillis(entry.opt("nextReviewAt")) else null,
                                reviewLevel = entry.optInt("reviewLevel", 0)
                            )
                        )
                    }
                }
                importedStateCount += importedWrongBook.size
            }
            // Web favorites: {bankId: [questionId, ...]}
            val webFavoritesObj = root.optJSONObject("favorites")
            if (webFavoritesObj != null) {
                val bankIdKeys = webFavoritesObj.keys()
                while (bankIdKeys.hasNext()) {
                    val originalBankId = bankIdKeys.next()
                    val mappedBankId = idMap[originalBankId] ?: continue
                    val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId } ?: continue
                    val qids = webFavoritesObj.optJSONArray(originalBankId) ?: continue
                    for (k in 0 until qids.length()) {
                        val qid = qids.optString(k)
                        val repair = importedRepairByBankId[originalBankId]
                        val repairedQuestion = resolveRepairedQuestionByLegacyId(qid, repair)
                        val question = repairedQuestion
                            ?.let { repaired -> mappedBank.questions.firstOrNull { it.id == repaired.id } }
                            ?: mappedBank.questions.firstOrNull { it.id == qid }
                            ?: continue
                        importedFavorites.add(FavoriteQuestionEntry(question = question, bankId = mappedBankId, bankName = mappedBank.name, favoritedAt = System.currentTimeMillis()))
                    }
                }
                importedStateCount += importedFavorites.size
            }
            // Web records: resolve questionId back to the imported bank so record details remain usable.
            val webRecords = root.optJSONArray("records")
            if (webRecords != null) {
                for (k in 0 until webRecords.length()) {
                    val rec = webRecords.optJSONObject(k) ?: continue
                    val originalBankId = rec.optString("bankId")
                    val mappedBankId = idMap[originalBankId] ?: originalBankId
                    val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId }
                    val details = rec.optJSONArray("details")
                    val questionResults = if (details != null) {
                        buildList {
                            for (d in 0 until details.length()) {
                                val detail = details.optJSONObject(d) ?: continue
                                val nestedQuestion = (detail.optJSONObject("nativeQuestion") ?: detail.optJSONObject("question"))
                                    ?.let { runCatching { parseQuestion(it) }.getOrNull() }
                                val questionId = detail.optString("questionId")
                                val sourceId = detail.optString("sourceBankId").ifBlank { originalBankId }
                                val repair = importedRepairByBankId[sourceId]
                                val sourceBank = addedBanks.firstOrNull { it.id == idMap[sourceId] }
                                val resolvedQuestion = nestedQuestion?.let { reference ->
                                    val repaired = resolveRepairedQuestion(reference, repair)
                                    normalizeImportedQuestionAssets(reference.copy(id = repaired?.id ?: reference.id), zipAssets, assetDir)
                                }
                                    ?: resolveRepairedQuestionByLegacyId(questionId, repair)
                                        ?.let { repaired -> sourceBank?.questions?.firstOrNull { it.id == repaired.id } }
                                    ?: sourceBank?.questions?.firstOrNull { it.id == questionId }
                                    ?: Question(
                                        id = questionId.ifBlank { "record_question_${k}_$d" },
                                        type = parseQuestionType(detail.optString("type")),
                                        question = detail.optString("question"),
                                        answer = detail.optJSONArray("answer")?.let { arr ->
                                            buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
                                        }.orEmpty(),
                                        blankAnswers = parseNestedStringArray(detail.optJSONArray("blankAnswers")),
                                        category = detail.optString("category")
                                    )
                                val chosen = detail.optJSONArray("chosen")?.let { arr ->
                                    buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
                                }.orEmpty()
                                val referenceAnswer = detail.optJSONArray("answer")?.let { arr ->
                                    buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
                                }.orEmpty()
                                add(
                                    StudyQuestionResult(
                                        question = resolvedQuestion,
                                        userAnswer = chosen,
                                        userBlankAnswers = parseOrderedStringArray(detail.optJSONArray("userBlankAnswers")).ifEmpty {
                                            if (MultiBlankSupport.hasStructuredAnswers(resolvedQuestion)) chosen else emptyList()
                                        },
                                        correct = detail.optBoolean("correct"),
                                        answerText = if (MultiBlankSupport.hasStructuredAnswers(resolvedQuestion)) {
                                            MultiBlankSupport.expectedAnswerText(resolvedQuestion.blankAnswers)
                                        } else {
                                            referenceAnswer.joinToString(" / ")
                                        },
                                        earnedScore = if (detail.has("score") && !detail.isNull("score")) detail.optDouble("score") else null,
                                        maxScore = if (detail.has("fullScore") && !detail.isNull("fullScore")) detail.optDouble("fullScore") else null,
                                        autoScored = detail.optBoolean("autoScored", true),
                                        elapsedMs = detail.optLong("elapsedMs").takeIf { it > 0 },
                                        sourceBankId = (idMap[detail.optString("sourceBankId")]
                                            ?: detail.optString("sourceBankId").ifBlank { mappedBankId }),
                                        sourceBankName = run {
                                            val originalSourceBankId = detail.optString("sourceBankId")
                                            val resolvedSourceBankId = idMap[originalSourceBankId]
                                                ?: originalSourceBankId.ifBlank { mappedBankId }
                                            addedBanks.firstOrNull { it.id == resolvedSourceBankId }?.name
                                                ?: detail.optString("sourceBankName").ifBlank { mappedBank?.name.orEmpty() }
                                        }
                                    )
                                )
                            }
                        }
                    } else emptyList()
                    importedRecords.add(
                        StudyRecord(
                            id = rec.optString("id", "rec_${System.currentTimeMillis()}_$k"),
                            bankId = mappedBankId.ifBlank { null },
                            bankName = rec.optString("bankName").ifBlank { mappedBank?.name.orEmpty() },
                            source = if (rec.optString("mode").contains("考试")) "考试" else "练习",
                            title = rec.optString("mode", "练习"),
                            total = rec.optInt("total", questionResults.size),
                            correct = rec.optInt("correct", questionResults.count { it.correct }),
                            timestamp = parseBackupTimeMillis(rec.opt("timestamp"), null)
                                ?: parseBackupTimeMillis(rec.opt("date"), System.currentTimeMillis())
                                ?: System.currentTimeMillis(),
                            durationSeconds = rec.optInt("duration").takeIf { it > 0 },
                            autoSubmitted = rec.optBoolean("autoSubmitted"),
                            startedAt = if (rec.has("startedAt") && !rec.isNull("startedAt")) parseBackupTimeMillis(rec.opt("startedAt")) else null,
                            earnedScore = if (rec.has("score") && !rec.isNull("score")) rec.optDouble("score") else null,
                            totalScore = if (rec.has("totalScore") && !rec.isNull("totalScore")) rec.optDouble("totalScore") else null,
                            questionResults = questionResults,
                            scopeType = rec.optString("scopeType").ifBlank { null },
                            scopeName = rec.optString("scopeName").ifBlank { null },
                        practiceConfig = importedPracticeConfig(rec.opt("practiceConfig") as? String, idMap),
                        practiceGroupId = (rec.opt("practiceGroupId") as? String)?.takeIf { it.isNotBlank() }
                        )
                    )
                }
                importedStateCount += importedRecords.size
            }
            publishBanks()
            wrongBook.addAll(0, importedWrongBook)
            favoriteQuestions.addAll(0, importedFavorites)
            studyRecords.addAll(0, uniqueRecordIds(importedRecords))
            rememberAttempts(importedRecords)
            resetPracticeState()
            resetExam()
            persist()
            return if (importedStateCount > 0) {
                "已导入 ${addedBanks.size} 个题库；已同步错题本、收藏夹和记录。"
            } else {
                "已导入 ${addedBanks.size} 个题库。"
            }
        }

        val importedWrongBook = canonicalStateRoot.optJSONArray("wrongBook")?.let { array ->
            runCatching { parseWrongBookJson(array.toString()) }.getOrDefault(emptyList())
        }.orEmpty()
        val mappedWrongBook = importedWrongBook.mapNotNull { entry ->
            val mappedBankId = idMap[entry.bankId] ?: return@mapNotNull null
            val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId }
            val mappedBankName = mappedBank?.name ?: entry.bankName
            val originalBankId = entry.bankId
            val repair = importedRepairByBankId[originalBankId]
            val repairedId = resolveRepairedQuestion(entry.question, repair)?.id ?: entry.question.id
            val mappedQuestion = normalizeImportedQuestionAssets(entry.question.copy(id = repairedId), zipAssets, assetDir)
            sanitizeWrongEntry(
                entry.copy(
                    bankId = mappedBankId,
                    bankName = mappedBankName,
                    question = mappedQuestion
                )
            )
        }

        val importedSlashedQuestions = canonicalStateRoot.optJSONArray("slashedQuestions")?.let { array ->
            runCatching { parseSlashedQuestionsJson(array.toString()) }.getOrDefault(emptyList())
        }.orEmpty()
        val mappedSlashedQuestions = importedSlashedQuestions.mapNotNull { entry ->
            val mappedBankId = idMap[entry.bankId] ?: return@mapNotNull null
            val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId } ?: return@mapNotNull null
            val repair = importedRepairByBankId[entry.bankId]
            val repairedQuestionKey = resolveRepairedQuestionByLegacyId(entry.questionKey, repair)?.id ?: entry.questionKey
            if (mappedBank.questions.none { question -> questionKey(question) == repairedQuestionKey }) return@mapNotNull null
            entry.copy(bankId = mappedBankId, questionKey = repairedQuestionKey)
        }.let { sanitizeSlashedEntries(it, addedBanks) }

        val importedFavorites = canonicalStateRoot.optJSONArray("favoriteQuestions")?.let { array ->
            runCatching { parseFavoriteQuestionsJson(array.toString()) }.getOrDefault(emptyList())
        }.orEmpty()
        val mappedFavorites = importedFavorites.mapNotNull { entry ->
            val mappedBankId = idMap[entry.bankId] ?: return@mapNotNull null
            val mappedBank = addedBanks.firstOrNull { it.id == mappedBankId }
            val mappedBankName = mappedBank?.name ?: entry.bankName
            val originalBankId = entry.bankId
            val repair = importedRepairByBankId[originalBankId]
            val repairedId = resolveRepairedQuestion(entry.question, repair)?.id ?: entry.question.id
            val mappedQuestion = normalizeImportedQuestionAssets(entry.question.copy(id = repairedId), zipAssets, assetDir)
            sanitizeFavoriteEntry(
                entry.copy(
                    bankId = mappedBankId,
                    bankName = mappedBankName,
                    question = mappedQuestion
                )
            )
        }

        val importedRecords = canonicalStateRoot.optJSONArray("studyRecords")?.let { array ->
            runCatching { parseStudyRecordsJson(array.toString()) }.getOrDefault(emptyList())
        }.orEmpty()
        val mappedRecords = importedRecords.map { record ->
            val mappedBankId = record.bankId?.let { originalId -> idMap[originalId] ?: originalId }
            val mappedBank = mappedBankId?.let { id -> addedBanks.firstOrNull { it.id == id } }
            val mappedBankName = mappedBank?.name ?: record.bankName
            record.copy(
                bankId = mappedBankId,
                bankName = mappedBankName,
                practiceConfig = importedPracticeConfig(record.practiceConfig, idMap),
                questionResults = record.questionResults.map { result ->
                    val mappedSourceBankId = result.sourceBankId?.let { originalId -> idMap[originalId] ?: originalId }
                        ?: mappedBankId
                    val mappedSourceBank = mappedSourceBankId?.let { id -> addedBanks.firstOrNull { it.id == id } }
                    val originalSourceBankId = result.sourceBankId ?: record.bankId
                    val repair = originalSourceBankId?.let { importedRepairByBankId[it] }
                    // 历史作答只重映射标识和图片。题库可能已在交卷后修改。
                    val repairedId = resolveRepairedQuestion(result.question, repair)?.id
                    val snapshot = result.question.copy(id = repairedId ?: result.question.id)
                    val mappedQuestion = normalizeImportedQuestionAssets(snapshot, zipAssets, assetDir)
                    result.copy(
                        question = mappedQuestion,
                        sourceBankId = mappedSourceBank?.id ?: mappedSourceBankId,
                        sourceBankName = mappedSourceBank?.name ?: result.sourceBankName
                    )
                }
            )
        }
        publishBanks()
        wrongBook.addAll(0, mappedWrongBook)
        slashedQuestions.addAll(0, mappedSlashedQuestions)
        favoriteQuestions.addAll(0, mappedFavorites)
        studyRecords.addAll(0, uniqueRecordIds(mappedRecords))
        if (historyOnly) {
            persist()
            return "已导入 ${mappedRecords.size} 条学习记录，原题库未包含在备份中。"
        }
        rememberAttempts(mappedRecords)

        resetPracticeState()
        resetExam()
        persist()
        return "已导入 ${addedBanks.size} 个题库" +
            if (mappedWrongBook.isNotEmpty() || mappedSlashedQuestions.isNotEmpty() || mappedFavorites.isNotEmpty() || mappedRecords.isNotEmpty()) {
                "，同时恢复 ${mappedWrongBook.size} 条错题、${mappedSlashedQuestions.size} 条斩题、${mappedFavorites.size} 条收藏、${mappedRecords.size} 条记录。"
            } else {
                "。"
            }
    }

    private fun importDirectory(context: Context) = File(context.filesDir, "question_assets/import_" + UUID.randomUUID())

    private fun <T> withImportAssets(dir: File, block: (File) -> T): T {
        var completed = false
        try {
            return block(dir).also { completed = true }
        } finally {
            if (!completed && dir.exists()) dir.deleteRecursively()
        }
    }

    private fun normalizeImport(context: Context, questions: List<Question>, target: File = importDirectory(context)) =
        withImportAssets(target) { dir ->
            questions.map { normalizeImportedQuestionAssets(it, emptyMap(), dir) }
        }

    private fun storeImportedImage(dir: File, bytes: ByteArray, extension: String): File {
        if (bytes.isEmpty()) throw java.io.IOException("图片内容为空。")
        if (!dir.isDirectory && !dir.mkdirs()) throw java.io.IOException("无法创建题目图片目录。")
        val suffix = extension.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,12}")) } ?: "bin"
        val digest = overwriteDigest(bytes).replace('/', '_').replace('+', '-').trimEnd('=')
        val file = File(dir, "$digest.$suffix")
        if (file.exists()) {
            if (!file.readBytes().contentEquals(bytes)) throw java.io.IOException("图片内容校验失败。")
        } else {
            writeSyncedFile(file, bytes)
        }
        return file
    }

    private fun isExistingQuestionImage(filesDir: File, path: String): Boolean {
        val file = File(path)
        if (!file.isAbsolute || file.toPath().normalize() != file.toPath()) return false
        if (BankSyncContent.localImage(filesDir, path) != null) return true
        // Older imports also stored images directly in the private files directory.
        val local = file.canonicalFile
        return local.isFile && local.parentFile == filesDir.canonicalFile &&
            local.extension.lowercase(Locale.ROOT) in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
    }

    private fun normalizeImportedBankAssets(bank: QuizBank, zipAssets: Map<String, ByteArray>, assetDir: File): QuizBank {
        return bank.copy(questions = bank.questions.map { normalizeImportedQuestionAssets(it, zipAssets, assetDir) })
    }

    private fun normalizeImportedQuestionAssets(question: Question, zipAssets: Map<String, ByteArray>, assetDir: File): Question {
        val structured = question.images.map { image ->
            val path = image.localPath.trim()
            when {
                path.startsWith("data:image/", ignoreCase = true) -> {
                    val parsed = parseDataImageUri(path) ?: throw java.io.IOException("内嵌图片编码无效。")
                    val file = storeImportedImage(assetDir, parsed.bytes, parsed.extension)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(parsed.bytes, 0, parsed.bytes.size, bounds)
                    image.copy(
                        localPath = file.absolutePath,
                        width = image.width ?: bounds.outWidth.takeIf { it > 0 },
                        height = image.height ?: bounds.outHeight.takeIf { it > 0 },
                        sizeBytes = image.sizeBytes.takeIf { it > 0 } ?: file.length()
                    )
                }
                isRemoteBackupImage(path) -> image
                path.startsWith("assets/") && SafeZipReader.isSafeEntryName(path) -> {
                    val bytes = zipAssets[path] ?: throw java.io.IOException("备份中缺少图片：$path")
                    val file = storeImportedImage(assetDir, bytes, File(path).extension)
                    image.copy(localPath = file.absolutePath, sizeBytes = image.sizeBytes.takeIf { it > 0 } ?: file.length())
                }
                isExistingQuestionImage(assetDir.parentFile!!.parentFile!!, path) -> image
                else -> throw java.io.IOException("图片路径无效，请使用包含图片的备份。")
            }
        }
        return convertEmbeddedDataImages(question.copy(images = structured), assetDir)
    }

    private val embeddedDataImageRegex = Regex(
        """!\[([^\]]*)\]\((data:image/([A-Za-z0-9.+-]+);base64,([A-Za-z0-9+/=\r\n]+))\)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    private fun convertEmbeddedDataImages(question: Question, assetDir: File): Question {
        val rawQuestion = question.question
        if (!rawQuestion.contains("data:image/", ignoreCase = true)) return question

        var nextOrder = (question.images.maxOfOrNull { it.order } ?: question.images.size) + 1
        val addedImages = mutableListOf<QuestionImage>()
        val cleanedQuestion = embeddedDataImageRegex.replace(rawQuestion) { match ->
            val alt = match.groupValues[1].ifBlank { "题目图片$nextOrder" }
            val mimeSuffix = match.groupValues[3].lowercase(Locale.ROOT)
            val base64Text = match.groupValues[4].replace(Regex("""\s+"""), "")
            val bytes = runCatching { Base64.decode(base64Text, Base64.DEFAULT) }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                throw java.io.IOException("内嵌图片编码无效。")
            } else {
                val ext = imageExtensionForMimeSuffix(mimeSuffix)
                val safeQuestionId = question.id.ifBlank { "question" }.replace(Regex("[^A-Za-z0-9_.-]"), "_")
                val imageId = "web_${safeQuestionId}_${nextOrder}_${System.currentTimeMillis()}"
                    .replace(Regex("[^A-Za-z0-9_.-]"), "_")
                    .take(96)
                val outFile = storeImportedImage(assetDir, bytes, ext)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                addedImages.add(
                    QuestionImage(
                        id = imageId,
                        localPath = outFile.absolutePath,
                        sourceName = "$alt.$ext",
                        order = nextOrder,
                        width = bounds.outWidth.takeIf { it > 0 },
                        height = bounds.outHeight.takeIf { it > 0 },
                        sizeBytes = outFile.length()
                    )
                )
                nextOrder++
                "\n【$alt】\n"
            }
        }.replace(Regex("""\n{3,}"""), "\n\n").trim()

        if (addedImages.isEmpty()) return question
        return question.copy(
            question = cleanedQuestion,
            images = question.images + addedImages
        )
    }

    private data class ParsedDataImage(
        val extension: String,
        val bytes: ByteArray
    )

    internal fun decodeEmbeddedImage(uri: String) = parseDataImageUri(uri)?.let {
        BitmapFactory.decodeByteArray(it.bytes, 0, it.bytes.size)
    }

    private fun parseDataImageUri(dataUri: String): ParsedDataImage? {
        val match = Regex(
            "^data:image/([A-Za-z0-9.+-]+);base64,([A-Za-z0-9+/=\\r\\n\\s]+)$",
            RegexOption.IGNORE_CASE
        ).find(dataUri.trim()) ?: return null
        val mimeSuffix = match.groupValues[1].lowercase(Locale.ROOT)
        if (!isAllowedDataImageMimeSuffix(mimeSuffix)) return null
        val base64Text = match.groupValues[2].replace(Regex("\\s+"), "")
        val bytes = runCatching { Base64.decode(base64Text, Base64.DEFAULT) }.getOrNull()
        if (bytes == null || bytes.isEmpty()) return null
        return ParsedDataImage(
            extension = imageExtensionForMimeSuffix(mimeSuffix),
            bytes = bytes
        )
    }

    private fun imageExtensionForMimeSuffix(mimeSuffix: String): String {
        return when (mimeSuffix.lowercase(Locale.ROOT)) {
            "jpeg", "jpg" -> "jpg"
            "png" -> "png"
            "gif" -> "gif"
            "webp" -> "webp"
            "bmp" -> "bmp"
            else -> "bin"
        }
    }

    private fun isAllowedDataImageMimeSuffix(mimeSuffix: String): Boolean {
        return when (mimeSuffix.lowercase(Locale.ROOT)) {
            "jpeg", "jpg", "png", "gif", "webp", "bmp" -> true
            else -> false
        }
    }

    private fun looksLikeZip(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() &&
            bytes[3] == 4.toByte()
    }

    fun findStudyRecord(recordId: String?): StudyRecord? {
        if (recordId.isNullOrBlank()) return null
        return studyRecords.firstOrNull { it.id == recordId }
    }

    fun deleteStudyRecord(recordId: String): Boolean {
        if (recordId.isBlank()) return false
        val removed = studyRecords.removeAll { record -> record.id == recordId }
        if (removed) persist()
        return removed
    }

    fun clearAllLocalData(context: Context) {
        discardOverwrite(context)
        BankAnalysisDrafts.clear(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val removeUndo = prefs.edit()
        prefs.all.keys.filter { it.startsWith("batch_analysis_undo:") }.forEach { removeUndo.remove(it) }
        removeUndo.apply()
        appContext = context.applicationContext
        banks.clear()
        wrongBook.clear()
        slashedQuestions.clear()
        favoriteQuestions.clear()
        practiceSequentialProgress.clear()
        practiceReciteSequentialProgress.clear()
        savedRound = null
        sequenceTrails.clear()
        studyRecords.clear()
        resetRememberedWrongBookState()
        activeBankId = null
        resetPracticeState()
        resetExam()
        persist(clearSyncState = true)
    }

    internal fun resetForTesting() {
        reciteRevealMode = "direct"
        reciteMemoryEnabled = false
        tabletNavigation = TabletNavigation.AUTO
        masteryThreshold = 2
        progressFilter = 0
        banks.clear()
        wrongBook.clear()
        slashedQuestions.clear()
        favoriteQuestions.clear()
        practiceSequentialProgress.clear()
        practiceReciteSequentialProgress.clear()
        savedRound = null
        sequenceTrails.clear()
        studyRecords.clear()
        resetRememberedWrongBookState()
        activeBankId = null
        resetPracticeState()
        overwriteInfo = null
        initialized = false
        appContext = null
        resetExam()
    }


    private fun saveSequentialProgressForPracticeExit(): Boolean {
        val bankId = practiceSequentialBankId ?: return false
        val startIndex = practiceSequentialStartIndex ?: return false
        if (practiceQuestions.isEmpty()) return false

        if (practiceSequentialUsesReciteProgress) {
            val currentIndex = practiceIndex.coerceIn(0, practiceQuestions.lastIndex)
            practiceReciteSequentialProgress[bankId] = (startIndex + currentIndex).coerceAtLeast(0)
            return true
        }

        val targetInCurrentSession = if (practiceMode == PRACTICE_MODE_BATCH) {
            val batchStart = practiceCurrentBatchStartIndex()
            if (practiceBatchSubmitted) {
                (practiceCurrentBatchEndIndex() + 1).coerceAtMost(practiceQuestions.size)
            } else {
                batchStart
            }
        } else {
            val currentIndex = practiceIndex.coerceIn(0, practiceQuestions.lastIndex)
            val currentSubmitted = practiceSessionKeyAt(currentIndex)?.let(practiceAnswerResults::containsKey) == true
            if (currentSubmitted) {
                (currentIndex + 1).coerceAtMost(practiceQuestions.size)
            } else {
                currentIndex
            }
        }

        val nextProgressIndex = if (targetInCurrentSession >= practiceQuestions.size) {
            practiceSequentialNextIndexAfterComplete ?: (startIndex + practiceQuestions.size)
        } else {
            startIndex + targetInCurrentSession
        }
        practiceSequentialProgress[bankId] = nextProgressIndex.coerceAtLeast(0)
        return true
    }

    private fun finishPracticeSessionIfNeeded(advanceSequentialProgress: Boolean = false, saveNow: Boolean = true, saveDraft: Boolean = false) {
        if (practiceQuestions.isEmpty()) return
        val orderedResults = practiceQuestionSessionKeys.mapNotNull { key ->
            if (key in carriedAnswers) null else practiceAnswerResults[key]
        }
        if (orderedResults.isEmpty()) {
            activeTrailKey?.let {
                saveSequenceTrail(it, null, saveDraft)
                if (saveNow) persist()
            }
            return
        }
        val now = System.currentTimeMillis()
        val startedAt = practiceStartedAt ?: now
        val correctCount = orderedResults.count { it.autoScored && it.correct }
        val involvedBankIds = practiceQuestionSessionKeys.mapNotNull { practiceQuestionBankIds[it] }.distinct()
        val isGroupSession = practiceSessionScopeType in listOf(PRACTICE_SCOPE_GROUP, MULTI)
        val recordBank = if (isGroupSession) null else involvedBankIds.singleOrNull()?.let { bankId -> banks.firstOrNull { it.id == bankId } }
        val recordSource = when (practiceSourceLabel) {
            "错题本" -> "错题练习"
            "今日复习" -> "今日复习"
            "收藏夹" -> "收藏练习"
            else -> "练习"
        }
        val prior = findStudyRecord(continuedRecordId)
        val recordId = prior?.id ?: "practice_${UUID.randomUUID()}"
        continuedRecordId = recordId
        if (prior != null) studyRecords.remove(prior)
        studyRecords.add(
            0,
            StudyRecord(
                id = recordId,
                bankId = recordBank?.id,
                bankName = if (isGroupSession) {
                    practiceSessionScopeName ?: practiceSourceLabel.ifBlank { "分组练习" }
                } else {
                    recordBank?.name ?: practiceSessionScopeName ?: practiceSourceLabel.ifBlank { "未命名题库" }
                },
                source = recordSource,
                title = if (isGroupSession && !isSearchRound) "${practiceSessionScopeName.orEmpty()} · 分组练习" else practiceSourceLabel.ifBlank { "练习记录" },
                total = orderedResults.size,
                correct = correctCount,
                timestamp = now,
                // 续练时 orderedResults 已包含之前提交的题目，按毫秒合计后只取整一次。
                durationSeconds = orderedResults.practiceDurationMs()?.let { (it / 1000L).toInt() }
                    ?: prior?.durationSeconds,
                autoSubmitted = false,
                startedAt = prior?.startedAt ?: startedAt,
                questionResults = orderedResults,
                scopeType = practiceSessionScopeType,
                scopeName = practiceSessionScopeName,
                practiceConfig = practiceConfig,
                practiceGroupId = prior?.practiceGroupId
            )
        )
        rememberAttempts(listOf(studyRecords.first()))
        activeTrailKey?.let { saveSequenceTrail(it, recordId, saveDraft) }
        if (advanceSequentialProgress) {
            advanceSequentialProgressAfterComplete()
        }
        if (saveNow) persist()
    }

    private fun advanceSequentialProgressAfterComplete() {
        val bankId = practiceSequentialBankId ?: return
        val nextIndex = practiceSequentialNextIndexAfterComplete ?: return
        val progress = if (practiceSequentialUsesReciteProgress) practiceReciteSequentialProgress else practiceSequentialProgress
        progress[bankId] = nextIndex.coerceAtLeast(0)
    }

    private fun resetPracticeState() {
        activeTrailKey = null
        carriedAnswers = emptySet()
        practiceQuestions = emptyList()
        practiceSourceLabel = "当前题库"
        practiceIndex = 0
        selectedAnswer = emptyList()
        practiceLastResult = null
        practiceMode = PRACTICE_MODE_INSTANT
        practiceSessionReciteMode = false
        recallDueSession = false
        practiceBatchSubmitted = false
        batchReviewWrongOnly = false
        practiceBatchGroupSize = 10
        practiceBatchGroupStartIndex = 0
        practiceSessionResults.clear()
        practiceAnswerResults.clear()
        practiceDraftAnswers.clear()
        practiceQuestionBankIds.clear()
        practiceQuestionSessionKeys = emptyList()
        practiceOptionShuffleSeed = System.currentTimeMillis()
        practiceStartedAt = null
        continuedRecordId = null
        practiceSessionScopeType = null
        practiceConfig = null
        isSearchRound = false
        practiceSessionScopeName = null
        practiceSequentialBankId = null
        practiceSequentialStartIndex = null
        sequentialTotal = 0
        reciteVisited.clear()
        reciteRatedAt.clear()
        practiceSequentialUsesReciteProgress = false
        practiceSequentialNextIndexAfterComplete = null
    }

    private fun restorePracticeSelectionForCurrentQuestion() {
        val question = currentPracticeQuestion()
        selectedAnswer = when {
            question == null -> emptyList()
            practiceMode == PRACTICE_MODE_BATCH && !practiceBatchSubmitted -> currentPracticeSessionKey()?.let { practiceDraftAnswers[it].orEmpty() }.orEmpty()
            question.isMatching -> currentPracticeSessionKey()?.let { practiceAnswerResults[it]?.userAnswer ?: practiceDraftAnswers[it] }.orEmpty()
            question != null -> currentPracticeSessionKey()?.let { practiceAnswerResults[it]?.userAnswer ?: practiceDraftAnswers[it] }.orEmpty()
            else -> emptyList()
        }
        practiceLastResult = if (question != null && practiceMode == PRACTICE_MODE_BATCH && practiceBatchSubmitted) {
            currentPracticeSessionKey()?.let { practiceAnswerResults[it] }?.let { result ->
                QuestionCheckResult(
                    question = question,
                    userAnswer = result.userAnswer,
                    userBlankAnswers = result.userBlankAnswers,
                    correct = result.correct,
                    answerText = result.answerText,
                    autoScored = result.autoScored
                )
            }
        } else {
            null
        }
    }


    fun objectiveQuestionTypes(): Set<QuestionType> = setOf(
        QuestionType.SINGLE,
        QuestionType.MULTIPLE,
        QuestionType.JUDGE,
        QuestionType.CLOZE
    )

    fun questionTypeCounts(questions: List<Question> = activePracticePoolQuestions()): Map<QuestionType, Int> {
        return QuestionType.values().associateWith { type -> questions.count { it.type == type } }
    }

    fun practiceAnsweredCount(): Int = practiceSessionResults.size

    fun practiceAutoScoredAnsweredCount(): Int = practiceAnswerResults.values.count { it.autoScored }

    fun practiceCorrectCount(): Int = practiceAnswerResults.values.count { it.autoScored && it.correct }

    private data class QuestionIdRepair(
        val original: Question,
        val repaired: Question
    )

    private data class BankQuestionIdRepair(
        val bank: QuizBank,
        val repairs: List<QuestionIdRepair>,
        val affectedLegacyIds: Set<String>,
        val idChanged: Boolean
    )

    private fun sanitizeBank(bank: QuizBank): QuizBank {
        return sanitizeBankWithQuestionIdRepair(bank).bank
    }

    private fun sanitizeBankWithoutQuestionIdRepair(bank: QuizBank): QuizBank {
        val chapterIds = bank.chapters.map { it.id }.toSet()
        return bank.copy(
            name = bank.name.ifBlank { "未命名题库" },
            groupName = normalizeBankGroupName(bank.groupName),
            questions = bank.questions.map { question ->
                val invalidChapter = question.chapterId.isNotEmpty() && question.chapterId !in chapterIds
                sanitizeQuestion(if (invalidChapter) question.copy(chapterId = "") else question)
            }
        )
    }

    private fun sanitizeBankWithQuestionIdRepair(bank: QuizBank): BankQuestionIdRepair {
        val cleanBank = sanitizeBankWithoutQuestionIdRepair(bank)
        val cleanQuestions = cleanBank.questions
        val idCounts = cleanQuestions.groupingBy { it.id }.eachCount()
        val affectedLegacyIds = idCounts
            .filter { (id, count) -> id.isBlank() || count > 1 }
            .keys
        val usedIds = mutableSetOf<String>()
        val repairs = bank.questions.zip(cleanQuestions).map { (originalQuestion, cleanQuestion) ->
            val repairedId = if (cleanQuestion.id.isNotBlank() && usedIds.add(cleanQuestion.id)) {
                cleanQuestion.id
            } else {
                generateUniqueQuestionId(usedIds)
            }
            val repairedQuestion = if (repairedId == cleanQuestion.id) cleanQuestion else cleanQuestion.copy(id = repairedId)
            QuestionIdRepair(
                original = originalQuestion,
                repaired = repairedQuestion
            )
        }
        val questions = repairs.map { it.repaired }
        val notes = if (cleanBank.studyNotes.isEmpty()) emptyMap() else {
            val ids = questions.map { it.id }.toSet()
            cleanBank.studyNotes.filterKeys { it in ids && it !in affectedLegacyIds }
        }
        val recall = if (cleanBank.recall.isEmpty()) emptyMap() else {
            val ids = questions.map { it.id }.toSet()
            cleanBank.recall.filterKeys { it in ids && it !in affectedLegacyIds }
        }
        val repairedBank = cleanBank.copy(questions = questions, studyNotes = notes, recall = recall)
        return BankQuestionIdRepair(
            bank = repairedBank,
            repairs = repairs,
            affectedLegacyIds = affectedLegacyIds,
            idChanged = affectedLegacyIds.isNotEmpty()
        )
    }

    private fun generateUniqueQuestionId(usedIds: MutableSet<String>): String {
        while (true) {
            val candidate = UUID.randomUUID().toString()
            if (usedIds.add(candidate)) return candidate
        }
    }

    private fun questionMigrationFingerprint(question: Question): String {
        fun normalize(value: String): String {
            return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace(Regex("""\s+"""), " ")
                .trim()
                .lowercase(Locale.ROOT)
        }
        return listOf(
            normalize(question.number),
            question.type.name,
            normalize(question.question),
            question.options.joinToString("|") { option -> "${normalize(option.key)}:${normalize(option.text)}" },
            question.answer.joinToString("|") { normalize(it) },
            question.blankAnswers.joinToString("||") { answers -> answers.joinToString("|") { normalize(it) } },
            normalize(question.category),
            question.images.sortedBy { it.order }.joinToString("|") { image ->
                listOf(image.order.toString(), normalize(image.sourceName), image.width.orEmptyText(), image.height.orEmptyText())
                    .joinToString(":")
            }
        ).joinToString("#")
    }

    private fun Int?.orEmptyText(): String = this?.toString().orEmpty()

    private fun resolveRepairedQuestion(
        reference: Question,
        repair: BankQuestionIdRepair?
    ): Question? {
        if (repair == null) return null
        if (reference.id.isNotBlank() && reference.id !in repair.affectedLegacyIds) return null
        val sameLegacyId = repair.repairs.filter { item -> item.original.id == reference.id }
        val candidates = sameLegacyId.ifEmpty { repair.repairs }
        val fingerprint = questionMigrationFingerprint(reference)
        val exactMatches = candidates.filter { item -> questionMigrationFingerprint(item.original) == fingerprint }
        if (exactMatches.isNotEmpty()) return exactMatches.first().repaired

        val normalizedStem = Normalizer.normalize(reference.question, Normalizer.Form.NFKC).trim()
        if (normalizedStem.isNotBlank()) {
            val stemMatches = candidates.filter { item ->
                item.original.type == reference.type &&
                    Normalizer.normalize(item.original.question, Normalizer.Form.NFKC).trim() == normalizedStem
            }
            if (stemMatches.size == 1) return stemMatches.single().repaired
        }

        if (reference.number.isNotBlank()) {
            val numberMatches = candidates.filter { item ->
                item.original.type == reference.type && item.original.number.trim() == reference.number.trim()
            }
            if (numberMatches.size == 1) return numberMatches.single().repaired
        }

        if (reference.id.isNotBlank()) {
            repair.repairs.firstOrNull { item -> item.repaired.id == reference.id }?.let { return it.repaired }
            if (sameLegacyId.isNotEmpty()) return sameLegacyId.first().repaired
        }
        return null
    }

    private fun resolveRepairedQuestionByLegacyId(
        legacyId: String,
        repair: BankQuestionIdRepair?
    ): Question? {
        if (repair == null || legacyId !in repair.affectedLegacyIds) return null
        return repair.repairs.firstOrNull { item -> item.original.id == legacyId }?.repaired
    }

    private fun migrateWrongEntriesForQuestionIdRepair(
        entries: List<WrongQuestionEntry>,
        repairsByBankId: Map<String, BankQuestionIdRepair>
    ): List<WrongQuestionEntry> {
        return entries.map { entry ->
            val repair = repairsByBankId[entry.bankId] ?: return@map entry
            val repairedQuestion = resolveRepairedQuestion(entry.question, repair) ?: return@map entry
            entry.copy(
                bankName = repair.bank.name,
                question = repairedQuestion
            )
        }
    }

    private fun migrateFavoriteEntriesForQuestionIdRepair(
        entries: List<FavoriteQuestionEntry>,
        repairsByBankId: Map<String, BankQuestionIdRepair>
    ): List<FavoriteQuestionEntry> {
        return entries.map { entry ->
            val repair = repairsByBankId[entry.bankId] ?: return@map entry
            val repairedQuestion = resolveRepairedQuestion(entry.question, repair) ?: return@map entry
            entry.copy(
                bankName = repair.bank.name,
                question = repairedQuestion
            )
        }
    }

    private fun migrateStudyRecordsForQuestionIdRepair(
        records: List<StudyRecord>,
        repairsByBankId: Map<String, BankQuestionIdRepair>
    ): List<StudyRecord> {
        return records.map recordLoop@ { record ->
            val migratedResults = record.questionResults.map resultLoop@ { result ->
                val sourceBankId = result.sourceBankId ?: record.bankId
                val repair = sourceBankId?.let { repairsByBankId[it] } ?: return@resultLoop result
                val repairedQuestion = resolveRepairedQuestion(result.question, repair) ?: return@resultLoop result
                result.copy(
                    question = result.question.copy(id = repairedQuestion.id),
                    sourceBankId = result.sourceBankId ?: repair.bank.id,
                    sourceBankName = result.sourceBankName?.takeIf { it.isNotBlank() } ?: repair.bank.name
                )
            }
            if (migratedResults == record.questionResults) record else record.copy(questionResults = migratedResults)
        }
    }

    private fun migrateSlashedEntriesForQuestionIdRepair(
        entries: List<SlashedQuestionEntry>,
        repairsByBankId: Map<String, BankQuestionIdRepair>
    ): List<SlashedQuestionEntry> {
        return entries.map { entry ->
            val repair = repairsByBankId[entry.bankId] ?: return@map entry
            val candidates = repair.repairs.filter { item ->
                item.original.id in repair.affectedLegacyIds && questionKey(item.original) == entry.questionKey
            }
            val repairedQuestion = when {
                candidates.size == 1 -> candidates.single().repaired
                candidates.isNotEmpty() && candidates.first().repaired.id == entry.questionKey -> candidates.first().repaired
                else -> null
            } ?: return@map entry
            entry.copy(questionKey = repairedQuestion.id)
        }
    }

    private fun sanitizeWrongEntry(entry: WrongQuestionEntry): WrongQuestionEntry {
        val normalizedStatus = WrongStatus.normalize(entry.status)
        val normalizedReviewRightCount = entry.reviewRightCount.coerceAtLeast(0)
        val normalizedStreakCorrectCount = entry.streakCorrectCount.coerceAtLeast(0)
        return entry.copy(
            question = sanitizeQuestion(entry.question),
            wrongCount = entry.wrongCount.coerceAtLeast(0),
            rightCount = entry.rightCount.coerceAtLeast(0),
            reviewRightCount = normalizedReviewRightCount,
            streakCorrectCount = normalizedStreakCorrectCount,
            lastWrongAt = if (entry.lastWrongAt > 0L) entry.lastWrongAt else entry.timestamp,
            status = normalizedStatus,
            lastReviewedAt = entry.lastReviewedAt?.takeIf { it > 0L },
            nextReviewAt = entry.nextReviewAt?.takeIf { it > 0L },
            reviewLevel = entry.reviewLevel.coerceIn(0, 5)
        )
    }

    private fun sanitizeSlashedEntries(entries: List<SlashedQuestionEntry>, banks: List<QuizBank>): List<SlashedQuestionEntry> {
        if (entries.isEmpty()) return emptyList()
        val validKeysByBank = banks.associate { bank -> bank.id to bank.questions.map(::questionKey).toSet() }
        return entries
            .filter { entry -> entry.questionKey.isNotBlank() && validKeysByBank[entry.bankId]?.contains(entry.questionKey) == true }
            .distinctBy { it.bankId + "#" + it.questionKey }
    }

    private fun sanitizeFavoriteEntry(entry: FavoriteQuestionEntry): FavoriteQuestionEntry {
        return entry.copy(
            question = sanitizeQuestion(entry.question),
            favoritedAt = entry.favoritedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    private fun sanitizeFavoriteEntries(entries: List<FavoriteQuestionEntry>): List<FavoriteQuestionEntry> {
        // An embedded favorite snapshot remains usable after its source bank was removed.
        return entries
            .filter { entry -> entry.bankId.isNotBlank() && entry.question.id.isNotBlank() }
            .map(::sanitizeFavoriteEntry)
            .distinctBy { it.bankId + "#" + it.question.id }
    }

    private fun sanitizeSequentialProgress(progress: Map<String, Int>, banks: List<QuizBank>): Map<String, Int> {
        if (progress.isEmpty()) return emptyMap()
        val bankById = banks.associateBy { it.id }
        val groups = banks.groupBy { normalizeBankGroupName(it.groupName) }
        val chapterSizes = if (progress.keys.any { it.startsWith("CHAPTER:") }) buildMap {
            banks.forEach { bank ->
                bank.questions.groupingBy { it.chapterId }.eachCount().forEach { (chapterId, size) ->
                    if (chapterId.isEmpty() || bank.chapters.any { it.id == chapterId }) {
                        put(ChapterPracticeScope(bank.id, chapterId).progressKey, size)
                    }
                }
            }
        } else emptyMap()
        return progress.mapNotNull { (rawKey, index) ->
            when {
                rawKey.startsWith(ChapterPracticeScope.COMBINED_PROGRESS_MARKER) -> {
                    val bankLength = rawKey.substringAfter(':').substringBefore(':').toIntOrNull()
                        ?: return@mapNotNull null
                    val bankStart = rawKey.indexOf(':', ChapterPracticeScope.COMBINED_PROGRESS_MARKER.length) + 1
                    if (bankStart <= 0 || bankLength !in 1 until (rawKey.length - bankStart)) return@mapNotNull null
                    val bank = bankById[rawKey.substring(bankStart, bankStart + bankLength)] ?: return@mapNotNull null
                    val ids = ChapterPracticeScope.combinedChapterIds(rawKey, bank.id) ?: return@mapNotNull null
                    val scope = ChapterPracticeScope(bank.id, ids)
                    if (scope.titleIn(bank) == null) return@mapNotNull null
                    val size = bank.questions.count { it.chapterId in ids }
                    if (size == 0) return@mapNotNull null
                    scope.progressKey to index.coerceIn(0, size - 1)
                }
                rawKey.startsWith("CHAPTER:") -> {
                    val size = chapterSizes[rawKey] ?: return@mapNotNull null
                    rawKey to index.coerceIn(0, size - 1)
                }
                rawKey.startsWith("BANK:") -> {
                    val bankId = rawKey.removePrefix("BANK:")
                    val bank = bankById[bankId] ?: return@mapNotNull null
                    if (bank.questions.isEmpty()) return@mapNotNull null
                    rawKey to index.coerceIn(0, bank.questions.lastIndex)
                }
                rawKey.startsWith("MULTI:") -> {
                    val ids = runCatching { selectedIds(rawKey.removePrefix("MULTI:")) }.getOrNull() ?: return@mapNotNull null
                    if (!bankById.keys.containsAll(ids)) return@mapNotNull null
                    val total = ids.sumOf { bankById.getValue(it).questions.size }
                    if (total <= 0) return@mapNotNull null
                    rawKey to index.coerceIn(0, total - 1)
                }
                rawKey.startsWith("GROUP:") -> {
                    val groupName = normalizeBankGroupName(rawKey.removePrefix("GROUP:"))
                    val total = groups[groupName].orEmpty().sumOf { it.questions.size }
                    if (total <= 0) return@mapNotNull null
                    "GROUP:$groupName" to index.coerceIn(0, total - 1)
                }
                else -> {
                    val bank = bankById[rawKey] ?: return@mapNotNull null
                    if (bank.questions.isEmpty()) return@mapNotNull null
                    "BANK:${bank.id}" to index.coerceIn(0, bank.questions.lastIndex)
                }
            }
        }.toMap()
    }

    private fun questionKey(question: Question): String {
        return question.id.ifBlank {
            listOf(
                question.type.name,
                question.question.trim(),
                question.options.joinToString("|") { option -> "${option.key}:${option.text}" },
                question.answer.joinToString("|"),
                question.blankAnswers.joinToString("||") { it.joinToString("|") }
            ).joinToString("#").lowercase(Locale.ROOT)
        }
    }

    private fun sanitizeQuestion(question: Question): Question {
        val blankSanitized = MultiBlankSupport.sanitizeQuestion(question)
        val cleanQuestion = stripEmbeddedAnswerBracket(blankSanitized.question, blankSanitized.answer)
        return if (cleanQuestion == blankSanitized.question) blankSanitized else blankSanitized.copy(question = cleanQuestion)
    }

    private val objectiveKeysRegex = Regex("""^[A-H]{1,8}$""")
    private val embeddedAnswerRegex = Regex(
        """[（(]\s*([A-Ha-h]{1,8}|正确|错误|对|错|是|否|√|×|True|False)\s*[）)]""",
        RegexOption.IGNORE_CASE
    )

    private fun stripEmbeddedAnswerBracket(stem: String, answer: List<String>): String {
        if (answer.isEmpty() || ('(' !in stem && '（' !in stem)) return stem
        val expected = answer.flatMap(::answerToObjectiveKeys).filter { it.isNotBlank() }.sorted()
        if (expected.isEmpty()) return stem

        val match = embeddedAnswerRegex.findAll(stem).lastOrNull { hit ->
            embeddedAnswerToKeys(hit.groupValues[1]) == expected
        } ?: return stem

        return stem.removeRange(match.range)
            .replace(Regex("""\s+([?？。；;，,])"""), "$1")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd('，', ',', '；', ';', ':', '：')
            .trim()
    }

    private fun embeddedAnswerToKeys(raw: String): List<String> {
        return answerToObjectiveKeys(raw)
    }

    private fun answerToObjectiveKeys(raw: String): List<String> {
        val value = raw.trim().uppercase()
        return when {
            objectiveKeysRegex.matches(value) -> value.map { it.toString() }.distinct().sorted()
            value in listOf("正确", "对", "是", "√", "TRUE", "T") -> listOf("A")
            value in listOf("错误", "错", "否", "×", "X", "FALSE", "F") -> listOf("B")
            else -> emptyList()
        }
    }

    private fun normalizeJudgeAnswersForCompare(answer: List<String>): List<String> {
        return answer.flatMap(::answerToObjectiveKeys).distinct().sorted()
    }

    private fun scoreForExamQuestion(question: Question): Double {
        question.score?.let { return it }
        val unit = examTypeScores[question.type] ?: defaultExamTypeScores()[question.type] ?: 1.0
        return if (question.type == QuestionType.CLOZE) unit * question.clozeItems.size else unit
    }

    private fun defaultExamTypeScores(): Map<QuestionType, Double> = mapOf(
        QuestionType.SINGLE to 1.0,
        QuestionType.MULTIPLE to 2.0,
        QuestionType.JUDGE to 1.0,
        QuestionType.CLOZE to 1.0,
        QuestionType.BLANK to 2.0,
        QuestionType.SHORT to 5.0
    )

    private fun evaluateQuestion(
        question: Question,
        userAnswer: List<String>,
        temporaryReferenceAnswer: List<String>? = null,
        temporaryReferenceAnswerText: String? = null,
        skipAutoScoreWhenReferenceMissing: Boolean = false
    ): QuestionCheckResult {
        val structuredBlank = MultiBlankSupport.hasStructuredAnswers(question)
        val normalizedUserAnswer = if (question.type == QuestionType.CLOZE) {
            ClozeSupport.padAnswers(userAnswer, question.clozeItems.size)
        } else if (structuredBlank) {
            MultiBlankSupport.padUserAnswers(userAnswer, question.blankAnswers.size)
        } else if (question.type == QuestionType.SHORT) {
            userAnswer.map(::normalizeJsonAnswerText).filter { it.isNotBlank() }
        } else {
            userAnswer.map { it.trim() }.filter { it.isNotBlank() }
        }
        val referenceAnswer = temporaryReferenceAnswer
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: question.answer
        val hasReferenceAnswer = if (question.type == QuestionType.CLOZE) {
            ClozeSupport.hasCompleteReference(question)
        } else if (structuredBlank && temporaryReferenceAnswer == null) {
            question.blankAnswers.any { group -> group.any { it.isNotBlank() } }
        } else {
            referenceAnswer.isNotEmpty()
        }
        val answerText = if (question.type == QuestionType.CLOZE) {
            ClozeSupport.answerSummary(question, normalizedUserAnswer)
        } else temporaryReferenceAnswerText?.trim()?.takeIf { it.isNotBlank() } ?: if (structuredBlank) {
            MultiBlankSupport.expectedAnswerText(question.blankAnswers)
        } else {
            referenceAnswer
                .joinToString(if (question.type == QuestionType.SHORT) "\n\n" else " / ")
                .ifBlank { "未识别答案" }
        }
        val correct = when (question.type) {
            QuestionType.SINGLE,
            QuestionType.MULTIPLE,
            QuestionType.JUDGE -> hasReferenceAnswer &&
                normalizeJudgeAnswersForCompare(normalizedUserAnswer) == normalizeJudgeAnswersForCompare(referenceAnswer) &&
                normalizedUserAnswer.isNotEmpty()
            QuestionType.CLOZE -> hasReferenceAnswer &&
                ClozeSupport.correctCount(question, normalizedUserAnswer) == question.clozeItems.size &&
                ClozeSupport.allAnswered(question, normalizedUserAnswer)
            QuestionType.BLANK -> if (!hasReferenceAnswer) {
                false
            } else if (structuredBlank && temporaryReferenceAnswer == null) {
                isStructuredBlankAnswerCorrect(
                    userAnswers = normalizedUserAnswer,
                    acceptedAnswers = question.blankAnswers
                )
            } else {
                isBlankAnswerCorrect(
                    userAnswer = normalizedUserAnswer.joinToString(" "),
                    acceptedAnswers = referenceAnswer
                )
            }
            QuestionType.SHORT -> false
        }

        return QuestionCheckResult(
            question = question,
            userAnswer = normalizedUserAnswer,
            userBlankAnswers = if (structuredBlank) normalizedUserAnswer else emptyList(),
            correct = correct,
            answerText = answerText,
            autoScored = isAutoScoredQuestionType(question.type) &&
                (hasReferenceAnswer || (question.type != QuestionType.CLOZE && !skipAutoScoreWhenReferenceMissing))
        )
    }

    private fun isAutoScoredQuestionType(type: QuestionType): Boolean {
        return type == QuestionType.SINGLE ||
            type == QuestionType.MULTIPLE ||
            type == QuestionType.JUDGE ||
            type == QuestionType.CLOZE ||
            type == QuestionType.BLANK
    }


    private fun isStructuredBlankAnswerCorrect(
        userAnswers: List<String>,
        acceptedAnswers: List<List<String>>
    ): Boolean {
        if (acceptedAnswers.isEmpty() || userAnswers.size != acceptedAnswers.size) return false
        return acceptedAnswers.indices.all { index ->
            val user = normalizeBlankAnswer(userAnswers[index])
            if (user.isBlank()) return@all false
            acceptedAnswers[index]
                .map(::normalizeBlankAnswer)
                .filter { it.isNotBlank() }
                .any { it == user }
        }
    }

    private fun isBlankAnswerCorrect(userAnswer: String, acceptedAnswers: List<String>): Boolean {
        val normalizedUserAnswer = normalizeBlankAnswer(userAnswer)
        if (normalizedUserAnswer.isBlank()) return false
        return acceptedAnswers
            .flatMap(::splitAcceptedBlankAnswers)
            .map(::normalizeBlankAnswer)
            .filter { it.isNotBlank() }
            .any { it == normalizedUserAnswer }
    }

    private fun splitAcceptedBlankAnswers(answer: String): List<String> {
        return answer
            .split("/", "／", "|", "｜")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(answer.trim()) }
    }

    private fun normalizeBlankAnswer(value: String): String {
        val compactAnswer = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .trim()
            .lowercase(Locale.ROOT)
            .replace('，', ',')
            .replace('。', '.')
            .replace('；', ';')
            .replace('：', ':')
            .replace('（', '(')
            .replace('）', ')')
            .replace('！', '!')
            .replace('？', '?')
            .replace(Regex("[\\s　]+"), "")

        return compactAnswer.trim { it in blankAnswerBoundaryPunctuation }
    }

    private val blankAnswerBoundaryPunctuation = setOf('.', ',', ';', ':', '!', '?', '。', '，', '；', '：', '！', '？', '、')

    private fun recordPracticeResult(bank: QuizBank?, question: Question, result: QuestionCheckResult) {
        studyRecords.add(
            0,
            StudyRecord(
                id = "practice_${question.id}_${System.currentTimeMillis()}",
                bankId = bank?.id,
                bankName = bank?.name ?: "未命名题库",
                source = "练习",
                title = question.question.take(24),
                total = 1,
                correct = if (result.correct) 1 else 0,
                timestamp = System.currentTimeMillis()
            )
        )
        rememberAttempts(listOf(studyRecords.first()))
    }

    private fun addWrongQuestion(
        bank: QuizBank?,
        question: Question,
        userAnswer: List<String>,
        source: String
    ) {
        val bankId = bank?.id ?: return
        val bankName = bank.name
        val now = System.currentTimeMillis()
        val index = wrongBook.indexOfFirst { it.bankId == bankId && it.question.id == question.id }
        if (index >= 0) {
            val current = wrongBook[index]
            val nextWrongCount = current.wrongCount + 1
            wrongBook[index] = current.copy(
                bankName = bankName,
                question = question,
                lastAnswer = userAnswer,
                source = source,
                timestamp = now,
                reviewed = if (userAnswer.any { it.isNotBlank() }) true else current.reviewed,
                wrongCount = nextWrongCount,
                reviewRightCount = 0,
                streakCorrectCount = 0,
                lastWrongAt = now,
                status = WrongStatus.NOT_MASTERED.label,
                lastReviewedAt = now,
                nextReviewAt = nextDayStart(now),
                reviewLevel = 0
            )
        } else {
            wrongBook.add(
                0,
                WrongQuestionEntry(
                    bankId = bankId,
                    bankName = bankName,
                    question = question,
                    lastAnswer = userAnswer,
                    source = source,
                    timestamp = now,
                    reviewed = false,
                    wrongCount = 1,
                    rightCount = 0,
                    reviewRightCount = 0,
                    streakCorrectCount = 0,
                    lastWrongAt = now,
                    lastCorrectAt = null,
                    status = WrongStatus.NOT_MASTERED.label,
                    lastReviewedAt = now,
                    nextReviewAt = nextDayStart(now),
                    reviewLevel = 0
                )
            )
        }
    }

    private fun markWrongQuestionRight(bank: QuizBank?, question: Question) {
        val bankId = bank?.id ?: return
        val index = wrongBook.indexOfFirst { it.bankId == bankId && it.question.id == question.id }
        if (index < 0) return
        val now = System.currentTimeMillis()
        val current = wrongBook[index]
        val nextRightCount = current.rightCount + 1
        val nextReviewRightCount = current.reviewRightCount + 1
        val nextStreakCorrectCount = current.streakCorrectCount + 1
        val mastered = current.status == WrongStatus.MASTERED.label || nextStreakCorrectCount >= masteryThreshold
        val nextStatus = if (mastered) WrongStatus.MASTERED.label else WrongStatus.REVIEWING.label
        val nextReviewLevel = nextReviewLevelAfterCorrect(current, mastered)
        wrongBook[index] = current.copy(
            question = question,
            timestamp = now,
            rightCount = nextRightCount,
            reviewRightCount = nextReviewRightCount,
            streakCorrectCount = nextStreakCorrectCount,
            lastCorrectAt = now,
            status = nextStatus,
            reviewed = true,
            lastReviewedAt = now,
            reviewLevel = nextReviewLevel,
            nextReviewAt = nextReviewTimeForLevel(now, nextReviewLevel)
        )
    }

    private fun clampGroupSequentialProgress(groupName: String) {
        val cleanGroup = normalizeBankGroupName(groupName)
        val key = "GROUP:$cleanGroup"
        val total = banks
            .filter { normalizeBankGroupName(it.groupName) == cleanGroup }
            .sumOf { bank -> bank.questions.count { question -> !isQuestionSlashed(bank.id, question) } }
        if (total <= 0) {
            practiceSequentialProgress.remove(key)
            practiceReciteSequentialProgress.remove(key)
        } else {
            if (practiceSequentialProgress.containsKey(key)) {
                practiceSequentialProgress[key] = (practiceSequentialProgress[key] ?: 0).coerceIn(0, total - 1)
            }
            if (practiceReciteSequentialProgress.containsKey(key)) {
                practiceReciteSequentialProgress[key] = (practiceReciteSequentialProgress[key] ?: 0).coerceIn(0, total - 1)
            }
        }
    }

    private fun normalizePracticeScopeType(value: String?): String {
        return value?.takeIf { it == MULTI || it == PRACTICE_SCOPE_GROUP } ?: PRACTICE_SCOPE_BANK
    }

    private fun ensureValidPracticeScope() {
        if (practiceScopeType == MULTI) {
            val ids = runCatching { selectedIds() }.getOrNull().orEmpty()
            val valid = banks.map { it.id }.filter { it in ids }
            if (valid.isEmpty()) fallbackPracticeScopeToActiveBank()
            else if (valid.size == 1) {
                practiceScopeType = PRACTICE_SCOPE_BANK
                practiceScopeValue = valid.single()
            } else practiceScopeValue = JSONArray(valid).toString()
            return
        }
        if (practiceScopeType == PRACTICE_SCOPE_GROUP) {
            val cleanGroup = normalizeBankGroupName(practiceScopeValue)
            if (banks.any { normalizeBankGroupName(it.groupName) == cleanGroup }) {
                practiceScopeValue = cleanGroup
                return
            }
        } else if (banks.any { it.id == practiceScopeValue }) {
            return
        }
        fallbackPracticeScopeToActiveBank()
    }

    private fun fallbackPracticeScopeToActiveBank() {
        val fallbackBank = activeBank()
        practiceScopeType = PRACTICE_SCOPE_BANK
        practiceScopeValue = fallbackBank?.id.orEmpty()
    }

    private fun normalizeWrongBookScopeMode(mode: String?): String {
        return when (mode) {
            WRONG_BOOK_SCOPE_CURRENT_BANK -> WRONG_BOOK_SCOPE_CURRENT_BANK
            WRONG_BOOK_SCOPE_ALL_BANKS -> WRONG_BOOK_SCOPE_ALL_BANKS
            else -> WRONG_BOOK_SCOPE_ALL_BANKS
        }
    }

    private fun defaultWrongBookTypeNames(): String = QuestionType.entries
        .map { it.name }
        .sorted()
        .joinToString(",")

    private fun normalizeRememberedWrongBookScopeKey(value: String?, availableBanks: List<QuizBank>): String {
        val normalized = value?.trim().orEmpty()
        if (normalized == "all" || normalized == "practice") return normalized
        if (!normalized.startsWith("bank:")) return "all"
        val bankId = normalized.removePrefix("bank:")
        return normalized.takeIf { bankId.isNotBlank() && availableBanks.any { it.id == bankId } } ?: "all"
    }

    private fun normalizeRememberedWrongBookFilter(value: String?): String = when (value) {
        "MASTERED" -> "MASTERED"
        "ALL" -> "ALL"
        else -> "NOT_MASTERED"
    }

    private fun normalizeRememberedWrongBookSort(value: String?): String = when (value) {
        "RANDOM" -> "RANDOM"
        "WRONG_COUNT" -> "WRONG_COUNT"
        "MASTERY" -> "MASTERY"
        else -> "RECENT_WRONG"
    }

    private fun normalizeRememberedWrongBookTypeNames(value: String?): String {
        val raw = value ?: return defaultWrongBookTypeNames()
        return raw
            .split(',')
            .mapNotNull { name -> runCatching { QuestionType.valueOf(name.trim()) }.getOrNull() }
            .map { it.name }
            .distinct()
            .sorted()
            .joinToString(",")
    }

    private fun normalizeRememberedWrongBookReviewCountMode(value: String?): String = when (value) {
        "TEN" -> "TEN"
        "TWENTY" -> "TWENTY"
        "CUSTOM" -> "CUSTOM"
        else -> "ALL"
    }

    private fun resetRememberedWrongBookState() {
        rememberedWrongBookScopeKey = "all"
        rememberedWrongBookFilter = "NOT_MASTERED"
        rememberedWrongBookSort = "RECENT_WRONG"
        rememberedWrongBookTypeNames = defaultWrongBookTypeNames()
        rememberedWrongBookReviewCountMode = "ALL"
        rememberedWrongBookCustomCount = 10
    }

    private fun persistWrongBookRememberedStatePreferences() {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REMEMBER_WRONG_BOOK_STATE, rememberWrongBookStateEnabled)
            .putString(KEY_WRONG_BOOK_REMEMBERED_SCOPE_KEY, rememberedWrongBookScopeKey)
            .putString(KEY_WRONG_BOOK_REMEMBERED_FILTER, rememberedWrongBookFilter)
            .putString(KEY_WRONG_BOOK_REMEMBERED_SORT, rememberedWrongBookSort)
            .putString(KEY_WRONG_BOOK_REMEMBERED_TYPE_NAMES, rememberedWrongBookTypeNames)
            .putString(KEY_WRONG_BOOK_REMEMBERED_REVIEW_COUNT_MODE, rememberedWrongBookReviewCountMode)
            .putInt(KEY_WRONG_BOOK_REMEMBERED_CUSTOM_COUNT, rememberedWrongBookCustomCount)
            .apply()
    }

    private fun currentPracticeWrongSource(): String {
        return when (practiceSourceLabel) {
            "错题本" -> "错题练习"
            "今日复习" -> "今日复习"
            "收藏夹" -> "收藏练习"
            else -> "练习"
        }
    }

    private fun bankForPracticeIndex(index: Int): QuizBank? {
        val sessionKey = practiceSessionKeyAt(index)
        val mappedBankId = sessionKey?.let { practiceQuestionBankIds[it] }
        return mappedBankId?.let { bankId -> banks.firstOrNull { it.id == bankId } } ?: activeBank()
    }

    private fun bankForPracticeQuestion(question: Question): QuizBank? {
        val index = practiceQuestions.indices.firstOrNull { practiceQuestions[it] === question }
            ?: practiceQuestions.indexOfFirst { it == question }.takeIf { it >= 0 }
        return index?.let(::bankForPracticeIndex) ?: activeBank()
    }

    private fun bankForExamQuestion(question: Question): QuizBank? {
        val mappedBankId = examQuestionBankIds[examKey(question)]
        return mappedBankId?.let { bankId -> banks.firstOrNull { it.id == bankId } } ?: activeBank()
    }

    private fun isWrongEntryDueForSmartReview(entry: WrongQuestionEntry, now: Long): Boolean {
        val dueAt = entry.nextReviewAt ?: when (entry.status) {
            WrongStatus.MASTERED.label -> return false
            else -> startOfDay(now)
        }
        return dueAt <= now
    }

    private fun nextReviewLevelAfterCorrect(entry: WrongQuestionEntry, mastered: Boolean): Int {
        return if (mastered) {
            (entry.reviewLevel.coerceAtLeast(1) + 1).coerceIn(2, 5)
        } else {
            1
        }
    }

    private fun nextReviewTimeForLevel(now: Long, level: Int): Long {
        val days = when (level.coerceAtLeast(0)) {
            0, 1 -> 1
            2 -> 3
            3 -> 7
            4 -> 15
            else -> 30
        }
        return startOfDay(now) + days * DAY_MILLIS
    }

    private fun startOfDay(timestamp: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun nextDayStart(timestamp: Long): Long = startOfDay(timestamp) + DAY_MILLIS

    private fun normalizeBankGroupName(rawName: String?): String {
        return rawName?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_BANK_GROUP_NAME
    }

    private fun uniqueBankNameForRename(rawName: String, groupName: String, bankId: String): String {
        val cleanGroupName = normalizeBankGroupName(groupName)
        val baseName = rawName.ifBlank { "未命名题库" }
        val existingNames = banks
            .filterNot { it.id == bankId }
            .filter { normalizeBankGroupName(it.groupName) == cleanGroupName }
            .map { it.name }
            .toSet()
        if (baseName !in existingNames) return baseName
        var index = 2
        var candidate: String
        do {
            candidate = "$baseName $index"
            index += 1
        } while (candidate in existingNames)
        return candidate
    }

    private fun uniqueBankNameInGroup(rawName: String, groupName: String): String {
        val cleanGroupName = normalizeBankGroupName(groupName)
        val baseName = rawName.ifBlank { "导入题库" }
        val existingNames = banks
            .filter { normalizeBankGroupName(it.groupName) == cleanGroupName }
            .map { it.name }
            .toSet()
        if (baseName !in existingNames) return baseName
        var index = 2
        var candidate: String
        do {
            candidate = "$baseName $index"
            index += 1
        } while (candidate in existingNames)
        return candidate
    }

    private fun uniqueImportedBankName(
        rawName: String,
        groupName: String,
        reservedNames: Set<String> = emptySet()
    ): String {
        val cleanGroupName = normalizeBankGroupName(groupName)
        val baseName = rawName.ifBlank { "导入题库" }
        val existingNames = banks
            .filter { normalizeBankGroupName(it.groupName) == cleanGroupName }
            .map { it.name }
            .toSet()
            .plus(reservedNames)
        if (baseName !in existingNames) return baseName
        var index = 2
        var candidate: String
        do {
            candidate = "$baseName 导入$index"
            index += 1
        } while (candidate in existingNames)
        return candidate
    }

    private fun normalizeReadingSizeMode(mode: String?): String {
        return when (mode) {
            "small", "standard", "large" -> mode
            else -> "standard"
        }
    }

    private fun normalizePracticeMode(mode: String): String {
        return when (mode) {
            PRACTICE_MODE_BATCH -> PRACTICE_MODE_BATCH
            else -> PRACTICE_MODE_INSTANT
        }
    }

    private fun normalizePracticeBatchSizeMode(mode: String): String {
        return when (mode) {
            "20", "custom" -> mode
            else -> "10"
        }
    }


    private fun normalizePracticeCountMode(mode: String): String {
        return when (mode) {
            "50", "100", "half", "all" -> mode
            else -> "custom"
        }
    }

    private fun normalizePracticeOrderMode(mode: String): String {
        return when (mode) {
            PRACTICE_ORDER_SEQUENTIAL -> PRACTICE_ORDER_SEQUENTIAL
            else -> PRACTICE_ORDER_RANDOM
        }
    }

    private fun normalizeExamCountMode(mode: String): String {
        return when (mode) {
            "50", "100", "all" -> mode
            else -> "custom"
        }
    }

    private fun normalizeExamGroupMode(mode: String): String {
        return when (mode) {
            "custom" -> "custom"
            else -> "random"
        }
    }

    private fun encodeQuestionTypeTextMap(values: Map<QuestionType, String>): String {
        return values.entries
            .sortedBy { it.key.name }
            .joinToString(";") { (type, value) -> "${type.name}=${value.trim()}" }
    }

    private fun decodeQuestionTypeTextMap(raw: String): Map<QuestionType, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(';')
            .mapNotNull { pair ->
                val index = pair.indexOf('=')
                if (index <= 0) return@mapNotNull null
                val type = runCatching { QuestionType.valueOf(pair.substring(0, index)) }.getOrNull() ?: return@mapNotNull null
                type to pair.substring(index + 1)
            }
            .toMap()
    }

    private fun Double.toPreferenceNumberText(): String {
        return if (this % 1.0 == 0.0) this.toInt().toString() else this.toString().trimEnd('0').trimEnd('.')
    }

    private fun persist(clearSyncState: Boolean = false) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedId = savedRound?.optString("record")
        if (!savedId.isNullOrBlank() && findStudyRecord(savedId) == null) savedRound = null
        prefs.edit()
            .also { if (clearSyncState) it.remove(KEY_BANK_SYNC) }
            .putString(KEY_SAVED_ROUND, savedRound?.toString())
            .putString(KEY_SEQUENCE_TRAILS, JSONObject().also { obj ->
                sequenceTrails.forEach { (key, trail) -> obj.put(key, trail.encode()) }
            }.toString())
            .putString(KEY_BANKS, banksToJson(banks))
            .putString(KEY_RECALL, recallStorage(banks))
            .putString(KEY_ACTIVE_BANK_ID, activeBankId)
            .putString(KEY_PRACTICE_SCOPE_TYPE, practiceScopeType)
            .putString(KEY_PRACTICE_SCOPE_VALUE, practiceScopeValue)
            .putString(KEY_WRONG_BOOK, wrongBookToJson(wrongBook))
            .putString(KEY_SLASHED_QUESTIONS, slashedQuestionsToJson(slashedQuestions))
            .putString(KEY_FAVORITE_QUESTIONS, favoriteQuestionsToJson(favoriteQuestions))
            .putString(KEY_STUDY_RECORDS, studyRecordsToJson(studyRecords))
            .putString(KEY_PRACTICE_SEQUENTIAL_PROGRESS, sequentialProgressToJson(practiceSequentialProgress))
            .putString(KEY_PRACTICE_RECITE_SEQUENTIAL_PROGRESS, sequentialProgressToJson(practiceReciteSequentialProgress))
            .putBoolean(KEY_PRACTICE_NEXT_REQUIRES_RESULT, practiceNextRequiresResult)
            .putBoolean(KEY_REMEMBER_PRACTICE_SETTINGS, rememberPracticeSettingsEnabled)
            .putBoolean(KEY_SWIPE_NAVIGATION_ENABLED, swipeNavigationEnabled)
            .putBoolean(KEY_PRACTICE_AUTO_SUBMIT_ENABLED, practiceAutoSubmitEnabled)
            .putBoolean(KEY_PRACTICE_AUTO_NEXT_ENABLED, practiceAutoNextEnabled)
            .putBoolean(KEY_PRACTICE_BATCH_AUTO_NEXT_ENABLED, practiceBatchAutoNextEnabled)
            .putBoolean(KEY_BATCH_WRONG_ONLY_DEFAULT, batchWrongOnlyDefault)
            .putBoolean(KEY_PRACTICE_RECITE_MODE_ENABLED, practiceReciteModeEnabled)
            .putString(KEY_RECITE_REVEAL, reciteRevealMode)
            .putBoolean(KEY_RECITE_MEMORY, reciteMemoryEnabled)
            .putBoolean(KEY_PRACTICE_SLASH_ENABLED, practiceSlashEnabled)
            .putBoolean(KEY_PRACTICE_QUICK_EDIT_ENABLED, practiceQuickEditEnabled)
            .putBoolean(KEY_PRACTICE_OPTION_SHUFFLE_ENABLED, practiceOptionShuffleEnabled)
            .putBoolean(KEY_PRACTICE_PREFER_UNSEEN_ENABLED, practicePreferUnseenEnabled)
            .putBoolean(KEY_SCREEN_READER_ASSIST_ENABLED, screenReaderAssistEnabled)
            .putBoolean(KEY_EXAM_AUTO_NEXT_ENABLED, examAutoNextEnabled)
            .putBoolean(KEY_EXAM_OPTION_SHUFFLE_ENABLED, examOptionShuffleEnabled)
            .putInt(KEY_MASTERY_THRESHOLD, masteryThreshold)
            .putBoolean(KEY_WRONG_BOOK_SMART_REVIEW_ENABLED, wrongBookSmartReviewEnabled)
            .putString(KEY_WRONG_BOOK_SCOPE_MODE, wrongBookScopeMode)
            .putBoolean(KEY_WRONG_BOOK_ADVANCED_REVIEW_SETTINGS_ENABLED, wrongBookAdvancedReviewSettingsEnabled)
            .putBoolean(KEY_REMEMBER_WRONG_BOOK_STATE, rememberWrongBookStateEnabled)
            .putString(KEY_WRONG_BOOK_REMEMBERED_SCOPE_KEY, rememberedWrongBookScopeKey)
            .putString(KEY_WRONG_BOOK_REMEMBERED_FILTER, rememberedWrongBookFilter)
            .putString(KEY_WRONG_BOOK_REMEMBERED_SORT, rememberedWrongBookSort)
            .putString(KEY_WRONG_BOOK_REMEMBERED_TYPE_NAMES, rememberedWrongBookTypeNames)
            .putString(KEY_WRONG_BOOK_REMEMBERED_REVIEW_COUNT_MODE, rememberedWrongBookReviewCountMode)
            .putInt(KEY_WRONG_BOOK_REMEMBERED_CUSTOM_COUNT, rememberedWrongBookCustomCount)
            .putString(KEY_PRACTICE_PREFERRED_COUNT_MODE, preferredPracticeQuestionCountMode)
            .putInt(KEY_PRACTICE_PREFERRED_CUSTOM_COUNT, preferredPracticeCustomQuestionCount)
            .putString(KEY_PRACTICE_PREFERRED_ORDER_MODE, preferredPracticeOrderMode)
            .putString(KEY_PRACTICE_PREFERRED_TYPE_NAMES, preferredPracticeTypeNames)
            .putString(KEY_PRACTICE_PREFERRED_MODE, preferredPracticeMode)
            .putString(KEY_PRACTICE_PREFERRED_BATCH_SIZE_MODE, preferredPracticeBatchSizeMode)
            .putInt(KEY_PRACTICE_PREFERRED_BATCH_CUSTOM_SIZE, preferredPracticeBatchCustomSize)
            .putBoolean(KEY_REMEMBER_EXAM_SETTINGS, rememberExamSettingsEnabled)
            .putString(KEY_EXAM_PREFERRED_COUNT_MODE, preferredExamQuestionCountMode)
            .putInt(KEY_EXAM_PREFERRED_CUSTOM_COUNT, preferredExamCustomQuestionCount)
            .putInt(KEY_EXAM_PREFERRED_DURATION_MINUTES, preferredExamDurationMinutes)
            .putString(KEY_EXAM_PREFERRED_GROUP_MODE, preferredExamGroupMode)
            .putString(KEY_EXAM_PREFERRED_TYPE_COUNTS, preferredExamTypeCountsText)
            .putString(KEY_EXAM_PREFERRED_TYPE_SCORES, preferredExamTypeScoresText)
            .putBoolean(KEY_STARTUP_SPLASH_ENABLED, startupSplashEnabled)
            .putBoolean("followSystem", followSystem)
            .putString("palette", palette)
            .putBoolean(KEY_DARK_THEME_ENABLED, darkThemeEnabled)
            .putBoolean(KEY_CARD_ANIMATION_ENABLED, cardAnimationEnabled)
            .putBoolean(KEY_SHIROHA_MODE_ENABLED, shirohaModeEnabled)
            .putBoolean(KEY_PHONE_INK_ANNOTATIONS_ENABLED, phoneInkAnnotationsEnabled)
            .putString(KEY_QUESTION_FONT_SIZE_MODE, questionFontSizeMode)
            .putString(KEY_OPTION_FONT_SIZE_MODE, optionFontSizeMode)
            .putBoolean(KEY_COMPACT_OPTIONS_ENABLED, compactOptionsEnabled)
            .putBoolean(KEY_FIXED_PRACTICE_ACTIONS, fixedPracticeActions)
            .putBoolean(KEY_PRACTICE_QUESTION_FADE, practiceQuestionFade)
            .putBoolean(KEY_CODE_HIGHLIGHT_ENABLED, codeHighlightEnabled)
            .putString(KEY_AI_PROVIDER, aiProvider)
            .putString(KEY_AI_API_BASE_URL, aiApiBaseUrl)
            .putString(KEY_AI_MODEL_NAME, aiModelName)
            .putBoolean(KEY_AI_REFACTOR_ENABLED, aiRefactorEnabled)
            .putBoolean(KEY_AI_REVIEW_ENABLED, aiReviewEnabled)
            .putBoolean(KEY_AI_ANALYSIS_ENABLED, aiAnalysisEnabled)
            .putBoolean(KEY_AI_SINGLE_QUESTION_ANALYSIS_ENABLED, aiSingleQuestionAnalysisEnabled)
            .putBoolean(KEY_AI_MISSING_ANSWER_REFERENCE_ENABLED, aiMissingAnswerReferenceEnabled)
            .putBoolean(KEY_AI_ONLY_ANOMALY, aiOnlyAnomaly)
            .putBoolean(KEY_AI_REQUIRE_CONFIRM, aiRequireConfirm)
            .putInt(KEY_AI_MAX_QUESTIONS, aiMaxQuestions)
            .putInt(KEY_AI_TIMEOUT_SECONDS, aiTimeoutSeconds)
            .putInt(KEY_AI_REFACTOR_MAX_CHARS, aiRefactorMaxChars)
            .apply()
    }

    private fun banksToJson(banks: List<QuizBank>, assetMapping: MutableMap<String, BackupAsset>? = null,
                            includeRecall: Boolean = false): String {
        val bankArray = JSONArray()
        banks.forEach { bank ->
            val bankJson = JSONObject()
            bankJson.put("id", bank.id)
            bankJson.put("name", bank.name)
            if (includeRecall && bank.recall.isNotEmpty()) bankJson.put("recallV1", recallJson(bank.recall))
            if (bank.studyNotes.isNotEmpty()) {
                val notes = JSONObject()
                bank.studyNotes.forEach { (id, note) -> notes.put(id, note.json()) }
                bankJson.put("studyNotes", notes)
            }
            if (bank.practicedIds.isNotEmpty()) bankJson.put("practicedIds", JSONArray(bank.practicedIds))
            bankJson.put("groupName", normalizeBankGroupName(bank.groupName))
            if (bank.chapters.isNotEmpty()) {
                bankJson.put("chapters", JSONArray().also { chapters ->
                    bank.chapters.forEach { chapter ->
                        chapters.put(JSONObject().put("id", chapter.id).put("title", chapter.title))
                    }
                })
            }
            bankJson.put("questions", questionsToJsonArray(bank.questions, assetMapping))
            bankArray.put(bankJson)
        }
        return bankArray.toString()
    }

    private fun wrongBookToJson(entries: List<WrongQuestionEntry>, assetMapping: MutableMap<String, BackupAsset>? = null): String {
        val array = JSONArray()
        entries.forEach { entry ->
            val item = JSONObject()
            item.put("bankId", entry.bankId)
            item.put("bankName", entry.bankName)
            item.put("source", entry.source)
            item.put("timestamp", entry.timestamp)
            item.put("lastAnswer", JSONArray(entry.lastAnswer))
            item.put("wrongCount", entry.wrongCount)
            item.put("rightCount", entry.rightCount)
            item.put("reviewRightCount", entry.reviewRightCount)
            item.put("streakCorrectCount", entry.streakCorrectCount)
            item.put("lastWrongAt", entry.lastWrongAt)
            if (entry.lastCorrectAt != null) item.put("lastCorrectAt", entry.lastCorrectAt)
            item.put("reviewed", entry.reviewed)
            if (entry.lastReviewedAt != null) item.put("lastReviewedAt", entry.lastReviewedAt)
            if (entry.nextReviewAt != null) item.put("nextReviewAt", entry.nextReviewAt)
            item.put("reviewLevel", entry.reviewLevel)
            item.put("status", entry.status)
            item.put("question", questionToJson(entry.question, assetMapping))
            array.put(item)
        }
        return array.toString()
    }

    private fun slashedQuestionsToJson(entries: List<SlashedQuestionEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            val item = JSONObject()
            item.put("bankId", entry.bankId)
            item.put("questionKey", entry.questionKey)
            item.put("slashedAt", entry.slashedAt)
            array.put(item)
        }
        return array.toString()
    }

    private fun favoriteQuestionsToJson(entries: List<FavoriteQuestionEntry>, assetMapping: MutableMap<String, BackupAsset>? = null): String {
        val array = JSONArray()
        entries.forEach { entry ->
            val item = JSONObject()
            item.put("bankId", entry.bankId)
            item.put("bankName", entry.bankName)
            item.put("favoritedAt", entry.favoritedAt)
            item.put("question", questionToJson(entry.question, assetMapping))
            array.put(item)
        }
        return array.toString()
    }

    private fun sequentialProgressToJson(progress: Map<String, Int>): String {
        val root = JSONObject()
        progress.forEach { (bankId, index) ->
            if (bankId.isNotBlank()) root.put(bankId, index.coerceAtLeast(0))
        }
        return root.toString()
    }

    private fun studyRecordsToJson(records: List<StudyRecord>, assetMapping: MutableMap<String, BackupAsset>? = null): String {
        val array = JSONArray()
        records.forEach { record ->
            val item = JSONObject()
            item.put("id", record.id)
            item.put("bankId", record.bankId)
            item.put("bankName", record.bankName)
            item.put("source", record.source)
            item.put("title", record.title)
            item.put("total", record.total)
            item.put("correct", record.correct)
            item.put("timestamp", record.timestamp)
            item.put("durationSeconds", record.effectiveDurationSeconds)
            item.put("autoSubmitted", record.autoSubmitted)
            item.put("startedAt", record.startedAt)
            item.put("earnedScore", record.earnedScore)
            item.put("totalScore", record.totalScore)
            item.put("scopeType", record.scopeType)
            item.put("scopeName", record.scopeName)
            item.put("practiceConfig", record.practiceConfig)
            item.put("practiceGroupId", record.practiceGroupId)
            item.put("questionResults", studyQuestionResultsToJson(record.questionResults, assetMapping))
            array.put(item)
        }
        return array.toString()
    }


    private fun studyQuestionResultsToJson(results: List<StudyQuestionResult>, assetMapping: MutableMap<String, BackupAsset>? = null): JSONArray {
        val array = JSONArray()
        results.forEach { result ->
            val item = JSONObject()
            item.put("question", questionToJson(result.question, assetMapping))
            item.put("userAnswer", JSONArray(result.userAnswer))
            if (result.userBlankAnswers.isNotEmpty() || MultiBlankSupport.hasStructuredAnswers(result.question)) {
                item.put("userBlankAnswers", JSONArray(result.userBlankAnswers))
            }
            item.put("correct", result.correct)
            item.put("answerText", result.answerText)
            item.put("earnedScore", result.earnedScore)
            item.put("maxScore", result.maxScore)
            item.put("autoScored", result.autoScored)
            if (result.reviewNote.isNotEmpty()) item.put("reviewNote", result.reviewNote)
            if (result.reviewPoints.isNotEmpty()) item.put("reviewPoints", result.reviewPoints.toReviewJson())
            if (result.reviewedBy.isNotEmpty()) item.put("reviewedBy", result.reviewedBy)
            result.suggestedScore?.let { item.put("suggestedScore", it) }
            item.put("elapsedMs", result.elapsedMs)
            item.put("sourceBankId", result.sourceBankId)
            item.put("sourceBankName", result.sourceBankName)
            array.put(item)
        }
        return array
    }

    private fun parseBanksJson(text: String?): List<QuizBank> {
        if (text.isNullOrBlank()) return emptyList()
        return parseBanksArray(JSONArray(text))
    }

    private fun parseBanksArray(bankArray: JSONArray): List<QuizBank> {
        return buildList {
            for (i in 0 until bankArray.length()) {
                val bankJson = bankArray.optJSONObject(i) ?: continue
                add(
                    QuizBank(
                        id = bankJson.optString("id"),
                        name = bankJson.optString("name"),
                        questions = parseQuestionsArray(bankJson.optJSONArray("questions")),
                        groupName = normalizeBankGroupName(bankJson.optString("groupName", DEFAULT_BANK_GROUP_NAME)),
                        chapters = readBankChapters(bankJson),
                        studyNotes = StudyNote.readAll(bankJson),
                        recall = if (bankJson.has("recallV1")) readRecall(bankJson.getJSONObject("recallV1")) else emptyMap(),
                        practicedIds = bankJson.optJSONArray("practicedIds")?.let { ids ->
                            (0 until ids.length()).map { ids.getString(it) }.toSet()
                        }.orEmpty()
                    )
                )
            }
        }
    }

    private fun readBankChapters(bankJson: JSONObject): List<BankChapter> {
        val chapters = bankJson.optJSONArray("chapters") ?: return emptyList()
        return (0 until chapters.length()).mapNotNull { index ->
            val chapter = chapters.optJSONObject(index) ?: return@mapNotNull null
            val id = chapter.optString("id", "").trim()
            val title = chapter.optString("title", "").trim()
            if (id.isEmpty() || title.isEmpty()) null else BankChapter(id, title)
        }.distinctBy { it.id }
    }

    private fun parseWrongBookJson(text: String?): List<WrongQuestionEntry> {
        if (text.isNullOrBlank()) return emptyList()
        val array = JSONArray(text)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val questionJson = item.optJSONObject("question") ?: continue
                val answerArray = item.optJSONArray("lastAnswer") ?: JSONArray()
                val lastAnswer = buildList {
                    for (index in 0 until answerArray.length()) {
                        add(answerArray.optString(index))
                    }
                }
                val normalizedStatus = WrongStatus.normalize(item.optString("status", WrongStatus.NOT_MASTERED.label))
                val fallbackReviewRightCount = if (normalizedStatus == WrongStatus.MASTERED.label) 2 else 0
                val fallbackStreakCorrectCount = if (normalizedStatus == WrongStatus.MASTERED.label) 2 else 0
                add(
                    WrongQuestionEntry(
                        bankId = item.optString("bankId"),
                        bankName = item.optString("bankName"),
                        question = parseQuestion(questionJson),
                        lastAnswer = lastAnswer,
                        source = item.optString("source"),
                        timestamp = item.optLong("timestamp"),
                        wrongCount = item.optInt("wrongCount", 1),
                        rightCount = item.optInt("rightCount", 0),
                        reviewRightCount = item.optInt("reviewRightCount", fallbackReviewRightCount),
                        streakCorrectCount = item.optInt("streakCorrectCount", fallbackStreakCorrectCount),
                        lastWrongAt = item.optLong("lastWrongAt", item.optLong("timestamp")),
                        lastCorrectAt = if (item.has("lastCorrectAt") && !item.isNull("lastCorrectAt")) item.optLong("lastCorrectAt") else null,
                        status = normalizedStatus,
                        reviewed = if (item.has("reviewed")) item.optBoolean("reviewed") else null,
                        lastReviewedAt = if (item.has("lastReviewedAt") && !item.isNull("lastReviewedAt")) item.optLong("lastReviewedAt") else null,
                        nextReviewAt = if (item.has("nextReviewAt") && !item.isNull("nextReviewAt")) item.optLong("nextReviewAt") else null,
                        reviewLevel = item.optInt("reviewLevel", if (normalizedStatus == WrongStatus.MASTERED.label) 2 else 0)
                    )
                )
            }
        }
    }

    private fun parseSlashedQuestionsJson(text: String?): List<SlashedQuestionEntry> {
        if (text.isNullOrBlank()) return emptyList()
        val array = JSONArray(text)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val bankId = item.optString("bankId")
                val key = item.optString("questionKey")
                if (bankId.isBlank() || key.isBlank()) continue
                add(
                    SlashedQuestionEntry(
                        bankId = bankId,
                        questionKey = key,
                        slashedAt = item.optLong("slashedAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseFavoriteQuestionsJson(text: String?): List<FavoriteQuestionEntry> {
        if (text.isNullOrBlank()) return emptyList()
        val array = JSONArray(text)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val questionJson = item.optJSONObject("question") ?: continue
                val bankId = item.optString("bankId")
                if (bankId.isBlank()) continue
                add(
                    FavoriteQuestionEntry(
                        bankId = bankId,
                        bankName = item.optString("bankName"),
                        question = parseQuestion(questionJson),
                        favoritedAt = item.optLong("favoritedAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseSequentialProgressJson(text: String?): Map<String, Int> {
        if (text.isNullOrBlank()) return emptyMap()
        val root = JSONObject(text)
        val result = mutableMapOf<String, Int>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.isNotBlank()) result[key] = root.optInt(key, 0).coerceAtLeast(0)
        }
        return result
    }

    private fun parseStudyRecordsJson(text: String?): List<StudyRecord> {
        if (text.isNullOrBlank()) return emptyList()
        val array = JSONArray(text)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(
                    StudyRecord(
                        id = item.optString("id"),
                        bankId = if (item.has("bankId") && !item.isNull("bankId")) {
                            item.optString("bankId").ifBlank { null }
                        } else {
                            null
                        },
                        bankName = item.optString("bankName"),
                        source = item.optString("source"),
                        title = item.optString("title"),
                        total = item.optInt("total"),
                        correct = item.optInt("correct"),
                        timestamp = item.optLong("timestamp"),
                        durationSeconds = if (item.has("durationSeconds") && !item.isNull("durationSeconds")) {
                            item.optInt("durationSeconds")
                        } else {
                            null
                        },
                        autoSubmitted = item.optBoolean("autoSubmitted"),
                        startedAt = if (item.has("startedAt") && !item.isNull("startedAt")) {
                            item.optLong("startedAt")
                        } else {
                            val durationSeconds = if (item.has("durationSeconds") && !item.isNull("durationSeconds")) item.optInt("durationSeconds") else 0
                            item.optLong("timestamp") - durationSeconds * 1000L
                        },
                        earnedScore = if (item.has("earnedScore") && !item.isNull("earnedScore")) item.optDouble("earnedScore") else null,
                        totalScore = if (item.has("totalScore") && !item.isNull("totalScore")) item.optDouble("totalScore") else null,
                        questionResults = parseStudyQuestionResults(item.optJSONArray("questionResults")),
                        scopeType = item.optString("scopeType").ifBlank { null },
                        scopeName = item.optString("scopeName").ifBlank { null },
                        practiceConfig = item.opt("practiceConfig") as? String,
                        practiceGroupId = (item.opt("practiceGroupId") as? String)?.takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }


    private fun parseStudyQuestionResults(array: JSONArray?): List<StudyQuestionResult> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val questionJson = item.optJSONObject("question") ?: continue
                val userAnswerArray = item.optJSONArray("userAnswer") ?: JSONArray()
                val userAnswer = buildList {
                    for (index in 0 until userAnswerArray.length()) {
                        add(userAnswerArray.optString(index))
                    }
                }
                val question = parseQuestion(questionJson)
                val userBlankAnswers = parseOrderedStringArray(item.optJSONArray("userBlankAnswers")).ifEmpty {
                    if (MultiBlankSupport.hasStructuredAnswers(question)) userAnswer else emptyList()
                }
                add(
                    StudyQuestionResult(
                        question = question,
                        userAnswer = userAnswer,
                        userBlankAnswers = userBlankAnswers,
                        correct = item.optBoolean("correct"),
                        answerText = item.optString("answerText"),
                        earnedScore = if (item.has("earnedScore") && !item.isNull("earnedScore")) item.optDouble("earnedScore") else null,
                        maxScore = if (item.has("maxScore") && !item.isNull("maxScore")) item.optDouble("maxScore") else null,
                        autoScored = item.optBoolean("autoScored", true),
                        reviewNote = item.optString("reviewNote"),
                        reviewPoints = item.optJSONArray("reviewPoints").readReviewPoints(),
                        reviewedBy = item.optString("reviewedBy"),
                        suggestedScore = item.optDouble("suggestedScore").takeIf { it.isFinite() },
                        elapsedMs = item.optLong("elapsedMs").takeIf { it > 0 },
                        sourceBankId = item.optString("sourceBankId").ifBlank { null },
                        sourceBankName = item.optString("sourceBankName").ifBlank { null }
                    )
                )
            }
        }
    }

    private fun parseQuestionsArray(array: JSONArray?): List<Question> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val questionJson = array.optJSONObject(i) ?: continue
                add(parseQuestion(questionJson))
            }
        }
    }

    private fun optionKeyForIndex(index: Int): String {
        return ('A'.code + index).toChar().toString()
    }

    private fun parseFlexibleAnswer(questionJson: JSONObject, questionType: QuestionType): List<String> {
        val answerArray = listOf(
            questionJson.optJSONArray("answer"),
            questionJson.optJSONArray("answers"),
            questionJson.optJSONArray("correctAnswer"),
            questionJson.optJSONArray("correctAnswers")
        ).firstOrNull { it != null }
        if (answerArray != null) {
            return buildList {
                for (k in 0 until answerArray.length()) {
                    val value = normalizeJsonAnswerText(answerArray.optString(k))
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        val answerText = listOf(
            questionJson.optString("answer"),
            questionJson.optString("answers"),
            questionJson.optString("correctAnswer"),
            questionJson.optString("correctAnswers")
        ).firstOrNull { it.isNotBlank() }.orEmpty().let(::normalizeJsonAnswerText)
        if (answerText.isBlank()) return emptyList()
        if (questionType == QuestionType.SHORT) return listOf(answerText)
        return answerText
            .split(Regex("[\\s,，;；/|]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun parseQuestion(questionJson: JSONObject): Question {
        val questionType = parseQuestionType(questionJson.optString("type"))
        val matching = questionJson.optString("type").trim().equals("matching", true)
        val groupId = if (matching) questionJson.optString("matchingGroupId").trim() else ""
        require(!matching || groupId.isNotEmpty()) { "B 型题缺少 matchingGroupId" }
        val optionsArray = questionJson.optJSONArray("options")
        val optionsObject = questionJson.optJSONObject("options")

        val options = buildList {
            when {
                optionsArray != null -> {
                    for (k in 0 until optionsArray.length()) {
                        val optionJson = optionsArray.optJSONObject(k)
                        if (optionJson != null) {
                            val key = optionJson.optString("key").ifBlank { optionKeyForIndex(k) }
                            val text = listOf(
                                optionJson.optString("text"),
                                optionJson.optString("value"),
                                optionJson.optString("content"),
                                optionJson.optString("label")
                            ).firstOrNull { it.isNotBlank() }.orEmpty()
                            add(Option(key = key, text = com.yiqiu.shirohaquiz.importer.model.OptionPictures.fromJson(text, optionJson)))
                        } else {
                            val text = optionsArray.optString(k).trim()
                            if (text.isNotBlank()) add(Option(key = optionKeyForIndex(k), text = text))
                        }
                    }
                }
                optionsObject != null -> {
                    val keys = optionsObject.keys()
                    while (keys.hasNext()) {
                        val key = keys.next().toString()
                        val value = optionsObject.opt(key)
                        val text = when (value) {
                            is JSONObject -> com.yiqiu.shirohaquiz.importer.model.OptionPictures.fromJson(listOf(
                                value.optString("text"),
                                value.optString("value"),
                                value.optString("content"),
                                value.optString("label")
                            ).firstOrNull { it.isNotBlank() }.orEmpty(), value)
                            else -> value?.toString().orEmpty()
                        }.trim()
                        if (key.isNotBlank() && text.isNotBlank()) add(Option(key = key, text = text))
                    }
                }
            }
        }

        val answers = parseFlexibleAnswer(questionJson, questionType)
        val clozeItems = buildList {
            val array = questionJson.optJSONArray("clozeItems") ?: JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val optionArray = obj.optJSONArray("options") ?: JSONArray()
                val itemOptions = buildList {
                    for (j in 0 until optionArray.length()) {
                        val choice = optionArray.optJSONObject(j) ?: continue
                        val key = choice.optString("key").trim().uppercase()
                        if (key.isNotBlank()) add(Option(key, choice.optString("text")))
                    }
                }
                add(ClozeItem(
                    number = obj.optInt("number", i + 1),
                    options = itemOptions,
                    answer = obj.optString("answer").trim().uppercase(),
                    analysis = obj.optString("analysis")
                ))
            }
        }

        val imagesArray = questionJson.optJSONArray("images") ?: JSONArray()
        val images = buildList {
            for (k in 0 until imagesArray.length()) {
                val imageJson = imagesArray.optJSONObject(k) ?: continue
                val path = listOf(
                    imageJson.optString("dataUrl"),
                    imageJson.optString("localPath"),
                    imageJson.optString("dataUri"),
                    imageJson.optString("src"),
                    imageJson.optString("url")
                ).firstOrNull { it.isNotBlank() }.orEmpty()
                if (path.isBlank()) continue
                add(
                    QuestionImage(
                        id = imageJson.optString("id"),
                        localPath = path,
                        sourceName = listOf(
                            imageJson.optString("sourceName"),
                            imageJson.optString("name"),
                            imageJson.optString("alt")
                        ).firstOrNull { it.isNotBlank() }.orEmpty(),
                        order = imageJson.optInt("order", k + 1),
                        width = if (imageJson.has("width") && !imageJson.isNull("width")) imageJson.optInt("width") else null,
                        height = if (imageJson.has("height") && !imageJson.isNull("height")) imageJson.optInt("height") else null,
                        sizeBytes = imageJson.optLong("sizeBytes")
                    )
                )
            }
        }

        val rawInk = questionJson.optJSONArray("inkStrokes")
        val cleanInk = parseInkStrokes(rawInk)
        val inkWarning = if (questionJson.has("inkStrokes") &&
            (rawInk == null || cleanInk.size != rawInk.length())) {
            listOf("部分无效或超限手写批注已跳过，题目及答案已正常导入")
        } else emptyList()
        return sanitizeQuestion(
            Question(
                id = questionJson.optString("id"),
                matchingGroupId = groupId,
                commonAnalysis = if (matching) questionJson.optString("commonAnalysis") else "",
                number = questionJson.optString("number"),
                type = questionType,
                question = normalizeJsonMultilineText(questionJson.optString("question")),
                options = options,
                answer = if (questionType == QuestionType.CLOZE) clozeItems.map { it.answer } else answers,
                rubric = com.yiqiu.shirohaquiz.ai.readScoreRules(questionJson.optJSONArray("rubric")),
                clozeItems = clozeItems,
                blankAnswers = parseNestedStringArray(questionJson.optJSONArray("blankAnswers")),
                inkStrokes = cleanInk,
                analysis = normalizeJsonMultilineText(questionJson.optString("analysis")),
                category = listOf(
                    questionJson.optString("category"),
                    questionJson.optString("group"),
                    questionJson.optString("volume")
                ).firstOrNull { it.isNotBlank() }.orEmpty(),
                images = images,
                score = parseNullableFiniteDouble(questionJson, "score"),
                subject = questionJson.optString("subject"),
                grade = questionJson.optString("grade"),
                difficulty = questionJson.optString("difficulty"),
                knowledgePoints = parseStringArray(questionJson.optJSONArray("knowledgePoints")),
                tags = parseStringArray(questionJson.optJSONArray("tags")),
                source = questionJson.optString("source"),
                sourceFileId = questionJson.optString("sourceFileId"),
                chapterId = questionJson.optString("chapterId", "").trim(),
                version = questionJson.optInt("version", 1),
                reviewStatus = questionJson.optString("reviewStatus", "approved"),
                aiConfidence = parseNullableFiniteDouble(questionJson, "aiConfidence"),
                warnings = (parseStringArray(questionJson.optJSONArray("warnings")) + inkWarning).distinct()
            )
        )
    }

    private fun normalizeJsonMultilineText(value: String): String {
        return value.replace("\r\n", "\n").replace('\r', '\n')
    }

    private fun normalizeJsonAnswerText(value: String): String {
        val normalized = normalizeJsonMultilineText(value)
        if ('\n' !in normalized && '\t' !in normalized && "```" !in normalized) {
            return normalized.trim()
        }
        val rows = normalized.split('\n').toMutableList()
        while (rows.isNotEmpty() && rows.first().isBlank()) rows.removeAt(0)
        while (rows.isNotEmpty() && rows.last().isBlank()) rows.removeAt(rows.lastIndex)
        return rows.joinToString("\n")
    }

    private fun parseNullableFiniteDouble(json: JSONObject, key: String): Double? {
        if (!json.has(key) || json.isNull(key)) return null
        return json.optDouble(key).takeIf { it.isFinite() }
    }

    private fun parseQuestionType(rawType: String?): QuestionType {
        val value = rawType.orEmpty().trim()
        if (value.isBlank()) return QuestionType.SINGLE
        return when (value.lowercase(Locale.ROOT).replace("-", "_").replace(" ", "_")) {
            "matching", "single", "single_choice", "singlechoice", "choice", "radio" -> QuestionType.SINGLE
            "multiple", "multiple_choice", "multiplechoice", "multi", "checkbox" -> QuestionType.MULTIPLE
            "judge", "judgement", "judgment", "true_false", "truefalse", "boolean" -> QuestionType.JUDGE
            "cloze", "cloze_test", "clozetest" -> QuestionType.CLOZE
            "blank", "fill_blank", "fillblank", "fill_in_blank" -> QuestionType.BLANK
            "short", "subjective", "essay", "qa", "question_answer" -> QuestionType.SHORT
            else -> runCatching { QuestionType.valueOf(value.uppercase(Locale.ROOT)) }.getOrDefault(QuestionType.SINGLE)
        }
    }

    private fun parseStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private fun parseOrderedStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                add(array.optString(i))
            }
        }
    }

    private fun parseInkStrokes(array: JSONArray?): List<InkStroke> {
        if (array == null) return emptyList()
        var totalPoints = 0
        return buildList {
            for (index in 0 until minOf(array.length(), InkGeometry.MAX_STROKES)) {
                val item = array.optJSONObject(index) ?: continue
                val pointsJson = item.optJSONArray("points") ?: continue
                if (pointsJson.length() !in 1..InkGeometry.MAX_POINTS_PER_STROKE) continue
                if (totalPoints + pointsJson.length() > InkGeometry.MAX_TOTAL_POINTS) continue
                val points = buildList {
                    for (pointIndex in 0 until pointsJson.length()) {
                        val coords = pointsJson.optJSONArray(pointIndex) ?: continue
                        if (coords.length() != 2) continue
                        add(InkPoint(coords.optDouble(0).toFloat(), coords.optDouble(1).toFloat()))
                    }
                }
                val stroke = InkStroke(
                    tool = item.optString("tool", "pen"),
                    argb = item.optLong("argb", 0xFF2855B1L),
                    widthDp = item.optDouble("widthDp", 2.6).toFloat(),
                    points = points,
                    anchor = item.optString("anchor", ""),
                    referenceHeightDp = item.optDouble("referenceHeightDp", 0.0).toFloat()
                )
                if (InkGeometry.isValid(stroke)) {
                    add(stroke)
                    totalPoints += points.size
                }
            }
        }
    }

    private fun parseNestedStringArray(array: JSONArray?): List<List<String>> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val inner = array.optJSONArray(i)
                if (inner != null) {
                    add(buildList {
                        for (j in 0 until inner.length()) {
                            add(inner.optString(j))
                        }
                    })
                } else {
                    val value = array.optString(i)
                    add(if (value.isBlank()) emptyList() else listOf(value))
                }
            }
        }
    }

    private fun questionsToJsonArray(questions: List<Question>, assetMapping: MutableMap<String, BackupAsset>? = null): JSONArray {
        val questionsArray = JSONArray()
        questions.forEach { question ->
            questionsArray.put(questionToJson(question, assetMapping))
        }
        return questionsArray
    }

    private fun questionToJson(question: Question, assetMapping: MutableMap<String, BackupAsset>? = null): JSONObject {
        val questionJson = JSONObject()
        questionJson.put("id", question.id)
        questionJson.put("number", question.number)
        questionJson.put("type", question.wireType)
        if (question.isMatching) {
            questionJson.put("matchingGroupId", question.matchingGroupId)
            questionJson.put("commonAnalysis", question.commonAnalysis)
        }
        questionJson.put("question", question.question)
        questionJson.put("analysis", question.analysis)
        questionJson.put("category", question.category)
        if (question.chapterId.isNotEmpty()) questionJson.put("chapterId", question.chapterId)
        question.score?.takeIf { it.isFinite() }?.let { questionJson.put("score", it) }

        val optionsArray = JSONArray()
        question.options.forEach { option ->
            val optionJson = JSONObject()
            optionJson.put("key", option.key)
            optionJson.put("text", option.text)
            optionsArray.put(optionJson)
        }
        questionJson.put("options", optionsArray)

        val answersArray = JSONArray()
        question.answer.forEach { answersArray.put(it) }
        questionJson.put("answer", answersArray)
        if (question.inkStrokes.isNotEmpty()) {
            val ink = JSONArray()
            question.inkStrokes.forEach { stroke ->
                val points = JSONArray()
                stroke.points.forEach { point ->
                    points.put(JSONArray()
                        .put(kotlin.math.round(point.x * 1000f) / 1000.0)
                        .put(kotlin.math.round(point.yDp * 4f) / 4.0))
                }
                ink.put(JSONObject()
                    .put("tool", stroke.tool)
                    .put("argb", stroke.argb)
                    .put("widthDp", stroke.widthDp.toDouble())
                    .put("points", points)
                    .also { item ->
                        if (stroke.anchor.isNotEmpty()) {
                            item.put("anchor", stroke.anchor)
                            item.put("referenceHeightDp", stroke.referenceHeightDp.toDouble())
                        }
                    })
            }
            questionJson.put("inkStrokes", ink)
        }
        if (question.rubric.isNotEmpty()) questionJson.put("rubric", com.yiqiu.shirohaquiz.ai.scoreRulesJson(question.rubric))
        if (question.clozeItems.isNotEmpty()) {
            questionJson.put("clozeItems", JSONArray().also { array ->
                question.clozeItems.forEach { item ->
                    array.put(JSONObject()
                        .put("number", item.number)
                        .put("answer", item.answer)
                        .put("analysis", item.analysis)
                        .put("options", JSONArray().also { opts ->
                            item.options.forEach { option ->
                                opts.put(JSONObject().put("key", option.key).put("text", option.text))
                            }
                        }))
                }
            })
        }
        if (question.blankAnswers.isNotEmpty()) {
            val blankAnswersArray = JSONArray()
            question.blankAnswers.forEach { answers ->
                blankAnswersArray.put(JSONArray(answers))
            }
            questionJson.put("blankAnswers", blankAnswersArray)
        }

        val imagesArray = JSONArray()
        question.images.forEach { image ->
            val imageJson = JSONObject()
            imageJson.put("id", image.id)
            val exportPath = registerBackupAsset(image, assetMapping, question.id)
            imageJson.put("localPath", exportPath ?: image.localPath)
            imageJson.put("sourceName", image.sourceName)
            imageJson.put("order", image.order)
            imageJson.put("width", image.width)
            imageJson.put("height", image.height)
            imageJson.put("sizeBytes", image.sizeBytes)
            imagesArray.put(imageJson)
        }
        questionJson.put("images", imagesArray)
        if (question.subject.isNotBlank()) questionJson.put("subject", question.subject)
        if (question.grade.isNotBlank()) questionJson.put("grade", question.grade)
        if (question.difficulty.isNotBlank()) questionJson.put("difficulty", question.difficulty)
        if (question.knowledgePoints.isNotEmpty()) questionJson.put("knowledgePoints", JSONArray(question.knowledgePoints))
        if (question.tags.isNotEmpty()) questionJson.put("tags", JSONArray(question.tags))
        if (question.source.isNotBlank()) questionJson.put("source", question.source)
        if (question.sourceFileId.isNotBlank()) questionJson.put("sourceFileId", question.sourceFileId)
        questionJson.put("version", question.version)
        if (question.reviewStatus != "approved") questionJson.put("reviewStatus", question.reviewStatus)
        question.aiConfidence?.takeIf { it.isFinite() }?.let { questionJson.put("aiConfidence", it) }
        if (question.warnings.isNotEmpty()) questionJson.put("warnings", JSONArray(question.warnings))
        return questionJson
    }
    private fun registerBackupAsset(image: QuestionImage, assetMapping: MutableMap<String, BackupAsset>?, questionId: String): String? {
        if (assetMapping == null || image.localPath.isBlank()) return null
        // Repeated snapshots may share a file but have different question/image IDs.
        // Every JSON reference must use the one path actually included in the ZIP.
        assetMapping[image.localPath]?.let { return it.backupPath }
        val file = File(image.localPath)
        if (!file.exists() || !file.isFile) return null
        val ext = file.extension.ifBlank { File(image.sourceName).extension.ifBlank { "bin" } }
        val safeQuestionId = questionId.ifBlank { "question" }
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(80)
            .ifBlank { "question" }
        val safeId = image.id.ifBlank { file.nameWithoutExtension }
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(80)
            .ifBlank { "asset" }
        val pathHash = java.lang.Integer.toUnsignedString(image.localPath.hashCode(), 36)
        val basePath = "assets/${safeQuestionId}_${image.order.coerceAtLeast(1)}_${safeId}_${pathHash}"
        var backupPath = "$basePath.$ext"
        if (assetMapping.values.any { it.backupPath == backupPath }) {
            backupPath = "${basePath}_${UUID.randomUUID()}.$ext"
        }
        assetMapping[image.localPath] = BackupAsset(backupPath = backupPath, file = file)
        return backupPath
    }

}
