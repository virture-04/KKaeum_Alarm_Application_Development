package com.example.myalarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.myalarm.data.AppDatabase
import com.example.myalarm.ui.ChallengeScreen
import com.example.myalarm.ui.NoProblemsScreen
import com.example.myalarm.ui.WakeTheme

/**
 * 알람이 울릴 때 뜨는 문제 풀이 화면.
 * 잠금 화면 위에서도 보이고, 뒤로가기로 닫을 수 없으며,
 * 저장된 영어 문제(사진 등록 + 서버에서 가져온 문제)를 난이도 개수만큼 모두 맞혀야 알람 소리가 꺼진다.
 * 등록된 문제가 없으면 버튼 하나로 바로 끌 수 있다.
 *
 * EXTRA_TEST = true 이면 "알람 테스트"용으로, 소리/알림은 건드리지 않고 문제만 풀어본다.
 */
class AlarmRingActivity : ComponentActivity() {

    private var currentAlarmId = 0
    private var currentIsTest = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newId = intent.getIntExtra(EXTRA_ALARM_ID, 0)
        val newTest = intent.getBooleanExtra(EXTRA_TEST, false)

        // 이미 열려 있는 화면과 다른 알람(또는 테스트<->실제)이면 새 알람 기준으로 다시 시작한다.
        // 같은 알람의 알림을 다시 눌렀을 때는 풀던 문제를 그대로 둔다.
        if (newId != currentAlarmId || newTest != currentIsTest) {
            setIntent(intent)
            recreate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 잠금 화면 위에 표시하고 화면을 켠다
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge()

        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 0)
        val isTest = intent.getBooleanExtra(EXTRA_TEST, false)
        currentAlarmId = alarmId
        currentIsTest = isTest
        val alarm = AlarmScheduler.load(this).find { it.id == alarmId }
        val difficulty = alarm?.difficulty ?: Difficulty.NORMAL
        val name = AlarmScheduler.displayName(alarm?.label)

        setContent {
            WakeTheme {
                // 알람 해제 전에는 뒤로가기로 나갈 수 없다
                BackHandler(enabled = true) { }

                // null = 아직 DB 에서 불러오는 중
                var problems by remember { mutableStateOf<List<Problem>?>(null) }

                LaunchedEffect(Unit) {
                    val db = AppDatabase.getInstance(applicationContext)
                    val dbQuestions = db.questionDao().getAll()
                    problems = ProblemGenerator.savedProblems(dbQuestions, difficulty.count)
                }

                val loaded = problems
                if (loaded != null && loaded.isEmpty()) {
                    // 정답이 정해진 저장 문제가 없으면 알람을 끌 수 없게 되므로 바로 끌 수 있게 한다
                    NoProblemsScreen(
                        title = "$name 시간이에요!",
                        onDismiss = {
                            if (!isTest) stopAlarm(alarmId)
                            finish()
                        }
                    )
                } else if (loaded != null) {
                    ChallengeScreen(
                        ringing = true,
                        heading = if (isTest) "ALARM TEST" else "ALARM MISSION · 해제 불가",
                        title = "$name 시간이에요!",
                        subtitle = "정답을 맞혀야 알람을 끌 수 있어요.",
                        problems = loaded,
                        onClose = null,
                        onProblemDone = { problem, firstWrong ->
                            if (!isTest) {
                                AppStore.recordProblemResult(applicationContext, problem, firstWrong)
                            }
                        },
                        onFinished = { perfect ->
                            if (!isTest) {
                                stopAlarm(alarmId)
                                // 한 번도 안 틀리고 끈 날만 "한 번에 끈 날"로 기록
                                if (perfect) AppStore.markSuccessDay(applicationContext)
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun stopAlarm(alarmId: Int) {
        startService(
            Intent(this, AlarmSoundService::class.java).apply {
                action = AlarmSoundService.ACTION_STOP
            }
        )
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(alarmId)
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarmId"
        const val EXTRA_TEST = "test"

        /** 알림에서 이 화면을 여는 PendingIntent */
        fun pendingIntent(context: Context, alarmId: Int): PendingIntent {
            val intent = Intent(context, AlarmRingActivity::class.java).apply {
                putExtra(EXTRA_ALARM_ID, alarmId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                context,
                alarmId + 30000,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** "알람 테스트"로 이 화면을 여는 Intent */
        fun testIntent(context: Context, alarmId: Int): Intent =
            Intent(context, AlarmRingActivity::class.java).apply {
                putExtra(EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_TEST, true)
            }
    }
}
