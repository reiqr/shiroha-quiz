package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType

internal fun chapterPracticeSampleBank(): QuizBank {
    val chapters = listOf(
        BankChapter("addition", "第一章 加法"),
        BankChapter("comparison", "第二章 数量比较"),
        BankChapter("parity", "第三章 奇数和偶数的判断与综合练习")
    )
    val questions = buildList {
        for (n in 1..6) {
            val total = n + 3
            add(Question(
                id = "addition-$n", type = QuestionType.SINGLE, chapterId = "addition",
                question = "$n 加 3 等于多少？",
                options = listOf(Option("A", "$total"), Option("B", "${total + 1}"), Option("C", "${total + 2}")),
                answer = listOf("A"), analysis = "$n + 3 = $total。"
            ))
        }
        for (n in 1..7) {
            val greater = n % 2 == 1
            val compared = if (greater) n - 1 else n + 1
            add(Question(
                id = "comparison-$n", type = QuestionType.JUDGE, chapterId = "comparison",
                question = "$n 大于 $compared。",
                options = listOf(Option("A", "正确"), Option("B", "错误")),
                answer = listOf(if (greater) "A" else "B")
            ))
        }
        for (n in 1..7) {
            add(Question(
                id = "parity-$n", type = QuestionType.MULTIPLE, chapterId = "parity",
                question = "以下哪些数是偶数？",
                options = listOf(Option("A", "${2 * n}"), Option("B", "${2 * n + 1}"), Option("C", "${2 * n + 2}")),
                answer = listOf("A", "C"), analysis = "偶数可以被 2 整除。"
            ))
        }
        for (n in 1..4) {
            add(Question(
                id = "review-$n", type = QuestionType.SINGLE,
                question = "$n 乘 2 等于多少？",
                options = listOf(Option("A", "${2 * n - 1}"), Option("B", "${2 * n}"), Option("C", "${2 * n + 1}")),
                answer = listOf("B")
            ))
        }
    }
    return QuizBank("practice-layout-sample", "章节练习示例", questions, chapters = chapters)
}
