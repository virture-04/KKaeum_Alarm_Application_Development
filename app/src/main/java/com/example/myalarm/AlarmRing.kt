package com.example.myalarm

import android.app.Activity
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.WindowManager

/**
 * 알람이 울린 뒤의 흐름을 모아 둔 곳.
 *
 * 1. 알람 시간 → 소리가 울리고, full-screen intent 로 메인 화면(MainActivity)이 바로 뜬다.
 *    (잠금 화면 위에도 뜨고 화면도 켠다. 폰을 쓰고 있을 때는 시스템이 상단 팝업으로 보여 준다)
 * 2. MainActivity 는 EXTRA_ALARM_ID 를 보고 메인 화면 위에 문제 창(AlarmRingOverlay)을 띄운다.
 * 3. "준비됐어요"를 누르면 소리를 잠시 멈추고(mute) 카운트다운 → TTS 로 문제를 읽는다.
 * 4. 문제를 다 풀기 전에 다른 화면으로 나가면 소리를 다시 울린다(unmute).
 * 5. 다 풀면 소리 서비스와 알림을 모두 정리한다(dismiss).
 */
object AlarmRing {

    const val EXTRA_ALARM_ID = "ringAlarmId"

    /** 메인 화면을 열고 문제 창을 띄우는 PendingIntent (full-screen intent 와 알림 누르기에 같이 쓴다) */
    fun pendingIntent(context: Context, alarmId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            // 이미 메인 화면이 열려 있으면 새로 만들지 않고 onNewIntent 로 받는다
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        return PendingIntent.getActivity(
            context,
            alarmId + 40000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 소리만 잠시 멈춘다. 소리 서비스는 살아 있으므로 나중에 unmuteSound 로 다시 울릴 수 있다. */
    fun muteSound(context: Context) = sendToSoundService(context, AlarmSoundService.ACTION_MUTE)

    /** 잠시 멈춘 소리를 다시 울린다. (문제를 안 풀고 다른 화면으로 나갔을 때) */
    fun unmuteSound(context: Context) = sendToSoundService(context, AlarmSoundService.ACTION_UNMUTE)

    /** 문제를 다 풀었을 때: 소리 서비스와 알림을 모두 정리한다. */
    fun dismiss(context: Context, alarmId: Int) {
        sendToSoundService(context, AlarmSoundService.ACTION_STOP)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(alarmId)
    }

    private fun sendToSoundService(context: Context, action: String) {
        try {
            context.startService(
                Intent(context, AlarmSoundService::class.java).setAction(action)
            )
        } catch (e: IllegalStateException) {
            // 소리 서비스가 이미 끝났는데 앱이 백그라운드라 새로 시작할 수 없는 경우. 울릴 소리가 없으니 무시한다.
        }
    }

    /**
     * 알람이 울리는 동안에는 메인 화면을 잠금 화면 위에 띄우고 화면을 켜 둔다.
     * 문제를 다 풀면 false 로 되돌려, 평소에는 잠금 화면 위에 뜨지 않게 한다.
     */
    fun showOverLockScreen(activity: Activity, on: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            activity.setShowWhenLocked(on)
            activity.setTurnScreenOn(on)
        } else {
            @Suppress("DEPRECATION")
            val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (on) activity.window.addFlags(flags) else activity.window.clearFlags(flags)
        }
        if (on) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
