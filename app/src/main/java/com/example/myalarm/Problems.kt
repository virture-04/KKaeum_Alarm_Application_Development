package com.example.myalarm

import com.example.myalarm.data.Question

/** 알람을 끌 때(또는 연습할 때) 푸는 문제 한 개 (영어 객관식 문제 / 보기가 없는 공유 문제는 글자 입력) */
data class Problem(
    val text: String,
    val answer: Int = 0,
    val category: String = "영어 문제",
    val choiceA: String = "",
    val choiceB: String = "",
    val choiceC: String = "",
    val stringAnswer: String = "",
    val isMultipleChoice: Boolean = false,
    val explanation: String = ""
)

fun Question.toProblem(): Problem = Problem(
    text = questionText,
    answer = 0,
    category = "등록한 영어 문제",
    choiceA = choiceA,
    choiceB = choiceB,
    choiceC = choiceC,
    stringAnswer = correctAnswer,
    isMultipleChoice = true,
    explanation = explanation
)

fun SharedProblem.toProblem(): Problem = Problem(
    text = problem,
    answer = 0,
    category = category,
    choiceA = choiceA,
    choiceB = choiceB,
    choiceC = choiceC,
    stringAnswer = correctAnswer,
    isMultipleChoice = choiceA.isNotBlank() || correctAnswer.isNotBlank(),
    explanation = ""
)

/** "내 문제로 저장"으로 가져온 공유 문제는 해설이 이 글자로 시작한다. (OCR 문제와 구분하는 표시) */
const val SHARED_IMPORT_PREFIX = "공유받은 문제"

/** 사진(OCR)으로 등록한 문제인지. 공유 문제를 가져와 저장한 것은 제외한다. */
fun Question.isFromOcr(): Boolean = !explanation.startsWith(SHARED_IMPORT_PREFIX)

object ProblemGenerator {

    /**
     * 사진(OCR)으로 등록하고 정답까지 정해진 영어 문제만 무작위로 골라 낸다.
     * 등록된 문제가 count 보다 적으면 있는 만큼만, 하나도 없으면 빈 목록을 돌려준다.
     */
    fun ocrProblems(questions: List<Question>, count: Int): List<Problem> =
        questions
            .filter { it.correctAnswer.isNotBlank() && it.isFromOcr() }
            .shuffled()
            .take(count)
            .map { it.toProblem() }
}
