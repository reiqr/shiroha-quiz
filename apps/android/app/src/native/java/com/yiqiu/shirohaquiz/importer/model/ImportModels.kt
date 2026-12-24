package com.yiqiu.shirohaquiz.importer.model

import java.util.UUID

data class Question(
    val id: String = UUID.randomUUID().toString(),
    val number: String = "",
    val type: QuestionType,
    val question: String,
    val options: List<Option> = emptyList(),
    val answer: List<String> = emptyList(),
    val blankAnswers: List<List<String>> = emptyList(),
    val clozeItems: List<ClozeItem> = emptyList(),
    val analysis: String = "",
    val category: String = "",
    val images: List<QuestionImage> = emptyList(),
    val score: Double? = null,
    val subject: String = "",
    val grade: String = "",
    val difficulty: String = "",
    val knowledgePoints: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val source: String = "",
    val sourceFileId: String = "",
    val version: Int = 1,
    val reviewStatus: String = "approved",
    val aiConfidence: Double? = null,
    val warnings: List<String> = emptyList(),
    val inkStrokes: List<InkStroke> = emptyList(),
    val chapterId: String = "",
    val importChapterTitle: String = "",
    val rubric: List<ScoreRule> = emptyList(),
    val matchingGroupId: String = "",
    val commonAnalysis: String = ""
) {
    val isMatching get() = matchingGroupId.isNotBlank()
    val wireType get() = if (isMatching) "MATCHING" else type.name
}

data class ScoreRule(val description: String, val points: Double)

/** 每个完形填空空位拥有独立的选项、答案和可选解析。 */
data class ClozeItem(
    val number: Int,
    val options: List<Option>,
    val answer: String = "",
    val analysis: String = ""
)

data class Option(
    val key: String,
    val text: String
)

data class QuestionImage(
    val id: String = UUID.randomUUID().toString(),
    val localPath: String,
    val sourceName: String = "",
    val order: Int = 0,
    val width: Int? = null,
    val height: Int? = null,
    val sizeBytes: Long = 0L
)

enum class QuestionType {
    SINGLE,
    MULTIPLE,
    JUDGE,
    CLOZE,
    BLANK,
    SHORT
}

data class ImportResult(
    val questions: List<Question>,
    val strategyName: String,
    val warnings: List<ImportWarning>,
    val diagnostics: ImportDiagnostics
)

data class ImportWarning(
    val level: WarningLevel,
    val questionNumber: String? = null,
    val message: String
)

enum class WarningLevel {
    NORMAL,
    WARNING,
    ERROR
}

data class ImportDiagnostics(
    val normalizedLength: Int = 0,
    val blockCount: Int = 0,
    val answeredCount: Int = 0,
    val candidateCount: Int = 0,
    val notes: List<String> = emptyList()
)
