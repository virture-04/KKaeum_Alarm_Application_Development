package com.example.myalarm

import kotlin.random.Random

import com.example.myalarm.data.Question

/** 알람을 끌 때(또는 연습할 때) 푸는 문제 한 개 (수학 문제 & 영어 객관식 문제 지원) */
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

object ProblemGenerator {

    fun generate(difficulty: Difficulty): List<Problem> =
        generate(difficulty, difficulty.count)

    fun generate(difficulty: Difficulty, count: Int): List<Problem> =
        unique(count) {
            when (difficulty) {
                Difficulty.EASY -> easy()
                Difficulty.NORMAL -> normal()
                Difficulty.HARD -> hard()
            }
        }

    /** DB에 저장된 영어 문제와 공유된 영어 문제를 우선 사용하고, 부족하면 연산 문제로 채운다 */
    fun generateWithDbQuestions(
        questions: List<Question>,
        shared: List<SharedProblem> = emptyList(),
        difficulty: Difficulty = Difficulty.NORMAL,
        count: Int = difficulty.count
    ): List<Problem> {
        val englishProblems = mutableListOf<Problem>()

        // 1. 정답이 채워진 등록 영어 문제
        englishProblems.addAll(
            questions.filter { it.correctAnswer.isNotBlank() }.map { it.toProblem() }
        )

        // 2. 공유된 영어 문제
        englishProblems.addAll(
            shared.filter { it.correctAnswer.isNotBlank() }.map { it.toProblem() }
        )

        val shuffled = englishProblems.shuffled()
        if (shuffled.size >= count) {
            return shuffled.take(count)
        }

        // 부족한 개수만큼 수학 문제로 보충
        val remaining = count - shuffled.size
        val mathProblems = generate(difficulty, remaining)
        return shuffled + mathProblems
    }

    /** "□ + 17 = 52" 같은 빈칸 채우기 문제 */
    fun generateBlank(count: Int): List<Problem> = unique(count) { blank() }

    private fun unique(count: Int, make: () -> Problem): List<Problem> {
        val seen = HashSet<String>()
        val list = mutableListOf<Problem>()
        var guard = 0
        while (list.size < count && guard < count * 30) {
            guard++
            val problem = make()
            if (seen.add(problem.text)) list.add(problem)
        }
        return list
    }

    private fun easy(): Problem = when (Random.nextInt(3)) {
        0 -> {
            val a = Random.nextInt(10, 60)
            val b = Random.nextInt(10, 40)
            Problem("$a + $b", a + b, "빠른 계산")
        }
        1 -> {
            val a = Random.nextInt(30, 99)
            val b = Random.nextInt(10, a)
            Problem("$a − $b", a - b, "빠른 계산")
        }
        else -> {
            val a = Random.nextInt(2, 10)
            val b = Random.nextInt(2, 10)
            Problem("$a × $b", a * b, "빠른 계산")
        }
    }

    private fun normal(): Problem = if (Random.nextBoolean()) {
        // a × b − c ÷ d
        val a = Random.nextInt(4, 10)
        val b = Random.nextInt(4, 10)
        val d = Random.nextInt(2, 10)
        val q = Random.nextInt(2, 10)
        Problem("$a × $b − ${d * q} ÷ $d", a * b - q, "혼합 계산")
    } else {
        // c ÷ d + a × b
        val a = Random.nextInt(2, 10)
        val b = Random.nextInt(2, 10)
        val d = Random.nextInt(2, 10)
        val q = Random.nextInt(2, 13)
        Problem("${d * q} ÷ $d + $a × $b", q + a * b, "혼합 계산")
    }

    private fun hard(): Problem = when (Random.nextInt(3)) {
        0 -> {
            val a = Random.nextInt(3, 16)
            val b = Random.nextInt(3, 16)
            val c = Random.nextInt(3, 10)
            val d = Random.nextInt(5, 18)
            Problem("($a + $b) × $c − $d", (a + b) * c - d, "응용 연산")
        }
        1 -> {
            val a = Random.nextInt(3, 13)
            val b = Random.nextInt(3, 13)
            val c = Random.nextInt(3, 13)
            val d = Random.nextInt(3, 13)
            // 답이 음수가 되면 숫자 키패드로 입력할 수 없으므로 항상 양수가 되게 한다
            val sum = a * b + c * d
            val e = Random.nextInt(5, minOf(21, sum - 1))
            Problem("$a × $b + $c × $d − $e", sum - e, "응용 연산")
        }
        else -> {
            val a = Random.nextInt(3, 10)
            val d = Random.nextInt(3, 10)
            val q = Random.nextInt(4, 16)
            val b = Random.nextInt(5, 30)
            Problem("${d * q} ÷ $d × $a + $b", q * a + b, "응용 연산")
        }
    }

    private fun blank(): Problem = when (Random.nextInt(3)) {
        0 -> {
            val a = Random.nextInt(11, 60)
            val x = Random.nextInt(11, 60)
            Problem("$a + □ = ${a + x}", x, "빈칸 채우기")
        }
        1 -> {
            val x = Random.nextInt(30, 99)
            val b = Random.nextInt(10, 30)
            Problem("□ − $b = ${x - b}", x, "빈칸 채우기")
        }
        else -> {
            val x = Random.nextInt(2, 13)
            val b = Random.nextInt(2, 10)
            Problem("□ × $b = ${x * b}", x, "빈칸 채우기")
        }
    }
}
