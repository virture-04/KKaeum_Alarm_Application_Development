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

/**
 * 알람/연습에 낼 수 있는 문제인지: 정답이 A/B/C 중 하나로 정해져 있고, 그 정답 보기가 비어 있지 않아야 한다.
 * 사진(OCR)으로 등록한 문제든 서버에서 가져와 저장한 문제든 구분하지 않는다.
 */
fun Question.isPlayable(): Boolean {
    val answer = correctAnswer.trim().uppercase()
    val answerChoice = when (answer) {
        "A" -> choiceA
        "B" -> choiceB
        "C" -> choiceC
        else -> return false
    }
    return questionText.isNotBlank() && answerChoice.isNotBlank()
}

/**
 * 서버(공유 문제)에 올릴 수 없는 이유. 올릴 수 있으면 null.
 * 정상 등록된 문제 = 문제 문장 + 보기 A/B/C + 정답 + 해설이 모두 있는 문제.
 * 서버에서 가져와 저장한 문제는 이미 서버에 있으므로 다시 올리지 않는다.
 */
fun Question.uploadBlockReason(): String? = when {
    explanation.startsWith(SHARED_IMPORT_PREFIX) -> "서버에서 가져온 문제"
    questionText.isBlank() || choiceA.isBlank() || choiceB.isBlank() || choiceC.isBlank() -> "보기 빠짐"
    !isPlayable() -> "정답 미입력"
    explanation.isBlank() -> "해설 없음"
    else -> null
}

/** 같은 질문인지 비교할 때 쓰는 열쇠: 공백 정리 + 소문자 */
fun questionKey(text: String): String = text.trim().replace(Regex("\\s+"), " ").lowercase()

object ProblemGenerator {

    /** 알람에 낼 수 있는 문제 전체: 내 기기에 저장된 문제 중 정답이 정해진 것 (같은 질문은 하나만) */
    fun savedPool(questions: List<Question>): List<Problem> =
        questions
            .filter { it.isPlayable() }
            .map { it.toProblem().copy(stringAnswer = it.correctAnswer.trim().uppercase()) }
            .distinctBy { it.text.trim().lowercase() }

    /** 저장된 문제 중에서 count 개를 무작위로 고른다. 모자라면 있는 만큼만, 없으면 빈 목록. */
    fun savedProblems(questions: List<Question>, count: Int): List<Problem> =
        savedPool(questions).shuffled().take(count)
}
