package com.example.myalarm.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.myalarm.AlarmGroup
import com.example.myalarm.AlarmItem
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.AppStore
import com.example.myalarm.ProblemRecord
import com.example.myalarm.SHARED_IMPORT_PREFIX
import com.example.myalarm.questionKey
import com.example.myalarm.uploadBlockReason
import com.example.myalarm.SharedProblem
import com.example.myalarm.SharedProblemsRepository
import com.example.myalarm.data.AppDatabase
import com.example.myalarm.data.Question
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 화면이 들고 있는 상태. 값을 바꾸면 저장(SharedPreferences)과 알람 예약(AlarmManager)까지 한 번에 한다.
 * 이전에는 화면(MainActivity)에 들어 있던 "알람 목록 + 저장 + 예약" 동작을 여기로 모았다.
 */
class AppState(private val appContext: Context) {

    val alarms = mutableStateListOf<AlarmItem>()
    val groups = mutableStateListOf<AlarmGroup>()

    /** 사진으로 등록해 DB(Room)에 저장된 문제들 (최근 등록한 것이 위) */
    var questions by mutableStateOf<List<Question>>(emptyList())
        private set

    var records by mutableStateOf<List<ProblemRecord>>(emptyList())
        private set
    var successDays by mutableStateOf<Set<String>>(emptySet())
        private set
    var sharedProblems by mutableStateOf<List<SharedProblem>>(emptyList())
        private set

    /** 공유 문제를 서버에서 불러오지 못했는지 (인터넷 끊김, 서버 거절 등) */
    var sharedLoadFailed by mutableStateOf(false)
        private set

    /** 공유 문제를 불러오는 중인지 (중복 요청 방지) */
    private var sharedLoading = false

    /** 알람 알림을 눌러 들어왔을 때 문제 창을 띄울 알람 id. null 이면 문제 창 없음. */
    var ringingAlarmId by mutableStateOf<Int?>(null)

    /** 1분마다 갱신되는 현재 시각(밀리초). "다음 알람까지 남은 시간" 계산에 쓴다. */
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set

    /** 화면이 다시 보일 때마다 1씩 늘어난다. 권한 상태처럼 밖에서 바뀌는 값을 다시 읽게 하려는 용도. */
    var resumeTick by mutableIntStateOf(0)
        private set

    // DB 읽기/쓰기는 시간이 걸리므로 화면과 별도로 돌리는 작업 공간 (앱 화면이 닫히면 close()로 정리)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val questionDao get() = AppDatabase.getInstance(appContext).questionDao()

    init {
        SharedProblemsRepository.init(appContext)
        reload()
    }

    fun close() {
        scope.cancel()
    }

    fun reload() {
        alarms.clear()
        alarms.addAll(AlarmScheduler.load(appContext))
        groups.clear()
        groups.addAll(AppStore.loadGroups(appContext))
        reloadQuestions()
        records = AppStore.loadRecords(appContext)
        successDays = AppStore.loadSuccessDays(appContext)
        now = System.currentTimeMillis()
        resumeTick += 1
        // 화면에 돌아올 때마다 공유 문제도 다시 받는다 (처음에 실패했어도 다시 시도되게)
        refreshSharedProblems()
    }

    fun tick() {
        now = System.currentTimeMillis()
    }

    fun refreshSharedProblems() {
        if (sharedLoading) return
        sharedLoading = true
        SharedProblemsRepository.fetch { result ->
            sharedLoading = false
            if (result == null) {
                // 실패: 이전에 받아 둔 목록은 그대로 두고 실패 표시만 한다
                sharedLoadFailed = true
            } else {
                sharedLoadFailed = false
                sharedProblems = result
            }
        }
    }

    // ---------- 알람 ----------

    fun nextId(): Int = (alarms.maxOfOrNull { it.id } ?: 0) + 1

    fun add(alarm: AlarmItem) {
        alarms.add(alarm)
        persistAndSchedule(alarm)
    }

    fun update(alarm: AlarmItem) {
        val index = alarms.indexOfFirst { it.id == alarm.id }
        if (index < 0) return
        alarms[index] = alarm
        persistAndSchedule(alarm)
    }

    /** 마스터 스위치: 저장된 모든 알람을 한꺼번에 켜거나 끈다 */
    /**
     * 마스터 스위치.
     * 끌 때: 지금 켜져 있는 알람들을 기억해 두고 모두 끈다.
     * 켤 때: 끄기 직전에 켜져 있던 알람들만 다시 켠다. 기억된 알람이 없으면(지워졌거나 처음이면) 모두 켠다.
     */
    fun setAllEnabled(on: Boolean) {
        val targetIds: Set<Int> = if (on) {
            val remembered = AppStore.loadMasterRestoreIds(appContext)
                .filter { id -> alarms.any { it.id == id } }.toSet()
            remembered.ifEmpty { alarms.map { it.id }.toSet() }
        } else {
            AppStore.saveMasterRestoreIds(appContext, alarms.filter { it.enabled }.map { it.id }.toSet())
            emptySet()
        }
        for (i in alarms.indices) {
            val want = alarms[i].id in targetIds
            if (alarms[i].enabled != want) alarms[i] = alarms[i].copy(enabled = want)
        }
        if (on) AppStore.saveMasterRestoreIds(appContext, emptySet())
        AlarmScheduler.save(appContext, alarms.toList())
        alarms.forEach { AlarmScheduler.scheduleNext(appContext, it) }
    }

    fun toggle(id: Int) {
        val alarm = alarms.firstOrNull { it.id == id } ?: return
        update(alarm.copy(enabled = !alarm.enabled))
    }

    fun delete(id: Int) {
        val alarm = alarms.firstOrNull { it.id == id } ?: return
        AlarmScheduler.cancel(appContext, alarm)
        alarms.removeAll { it.id == id }
        AlarmScheduler.save(appContext, alarms.toList())

        // 그룹에서도 빼준다
        val cleaned = groups.map { it.copy(alarmIds = it.alarmIds.filter { a -> a != id }) }
            .filter { it.alarmIds.isNotEmpty() }
        groups.clear()
        groups.addAll(cleaned)
        AppStore.saveGroups(appContext, groups.toList())
    }

    private fun persistAndSchedule(alarm: AlarmItem) {
        AlarmScheduler.save(appContext, alarms.toList())
        AlarmScheduler.scheduleNext(appContext, alarm)
    }

    // ---------- 알람 그룹 ----------

    fun addGroup(name: String, alarmIds: List<Int>) {
        groups.add(AlarmGroup(System.currentTimeMillis(), name, alarmIds))
        AppStore.saveGroups(appContext, groups.toList())
    }

    /** 그룹에 묶인 알람을 한꺼번에 켜거나 끈다 */
    fun setGroupEnabled(group: AlarmGroup, enabled: Boolean) {
        group.alarmIds.forEach { id ->
            val alarm = alarms.firstOrNull { it.id == id } ?: return@forEach
            if (alarm.enabled != enabled) update(alarm.copy(enabled = enabled))
        }
    }

    fun isGroupEnabled(group: AlarmGroup): Boolean =
        group.alarmIds.any { id -> alarms.firstOrNull { it.id == id }?.enabled == true }

    // ---------- 사진으로 등록한 문제 (Room DB) ----------

    /** DB에서 문제 목록을 다시 읽는다 */
    fun reloadQuestions() {
        scope.launch {
            questions = questionDao.getAll().sortedByDescending { it.id }
        }
    }

    /** 문제의 정답(A/B/C)을 저장한다 */
    fun setQuestionAnswer(id: Long, answer: String) {
        scope.launch {
            questionDao.setAnswer(id, answer)
            reloadQuestions()
        }
    }

    /** 잘못 읽힌 문제를 지운다 */
    fun deleteQuestion(id: Long) {
        scope.launch {
            questionDao.delete(id)
            reloadQuestions()
        }
    }

    /** 공유받은 영어 문제를 내 DB에 등록한다 */
    fun importSharedProblem(shared: SharedProblem) {
        scope.launch {
            if (questionDao.countByQuestionText(shared.problem) == 0) {
                questionDao.insert(
                    Question(
                        questionText = shared.problem,
                        choiceA = shared.choiceA,
                        choiceB = shared.choiceB,
                        choiceC = shared.choiceC,
                        correctAnswer = shared.correctAnswer,
                        explanation = "$SHARED_IMPORT_PREFIX (${shared.authorName})"
                    )
                )
                reloadQuestions()
            }
        }
    }

    /** 이 문제가 이미 서버(공유 문제)에 올라가 있는지 */
    fun isOnServer(question: Question): Boolean {
        val key = questionKey(question.questionText)
        return sharedProblems.any { questionKey(it.problem) == key }
    }

    /**
     * 고른 문제들을 서버에 한꺼번에 올린다. 다 끝나면 onDone(성공 개수, 실패 개수).
     * 올릴 수 없는 문제(정답/해설 없음 등)는 보내지 않고 실패로 센다.
     */
    fun uploadQuestions(questions: List<Question>, onDone: (ok: Int, failed: Int) -> Unit) {
        if (questions.isEmpty()) {
            onDone(0, 0)
            return
        }
        var ok = 0
        var failed = 0
        // 결과는 메인 스레드에서 하나씩 돌아온다
        fun finishOne(success: Boolean) {
            if (success) ok++ else failed++
            if (ok + failed == questions.size) {
                refreshSharedProblems()
                onDone(ok, failed)
            }
        }
        questions.forEach { q ->
            if (q.uploadBlockReason() != null) {
                finishOne(false)
            } else {
                SharedProblemsRepository.uploadToFirebase(q, "사용자") { finishOne(it) }
            }
        }
    }

    /** 정답이 아직 입력되지 않은 문제 수 */
    fun unansweredCount(): Int = questions.count { it.correctAnswer.isEmpty() }

    /** 연습 중 틀렸던 영어 문제들 (중복 제거, 최근 순) */
    fun wrongProblems(): List<String> =
        records.filter { it.wrong }.sortedByDescending { it.timestamp }.map { it.problem }.distinct()
}
