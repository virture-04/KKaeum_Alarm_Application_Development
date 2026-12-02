package com.example.myalarm

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.view.WindowManager
import androidx.core.app.NotificationCompat

/**
 * 알람이 울린 뒤의 흐름을 모아 둔 곳.
 *
 * 1. 알람 시간 → 소리가 울리고, full-screen intent 로 메인 화면(MainActivity)이 바로 뜬다.
 *    (잠금 화면 위에도 뜨고 화면도 켠다. 폰을 쓰고 있을 때는 시스템이 상단 팝업으로 보여 준다)
 * 2. MainActivity 는 EXTRA_ALARM_ID 를 보고 메인 화면 위에 문제 창(AlarmRingOverlay)을 띄운다.
 * 3. "준비됐어요"를 누르면 소리를 잠시 멈추고(mute) 카운트다운 → TTS 로 문제를 읽는다.
 * 4. 문제를 다 풀기 전에 다른 화면으로 나가면 알림을 다시 소리 나는 알림으로 바꾼다.
 *    (화면이 안 보이는 앱의 소리는 최신 안드로이드가 음소거하므로, 백그라운드에서는 알림 소리로 울린다)
 * 5. 다 풀면 소리 서비스와 알림을 모두 정리한다(dismiss).
 */
object AlarmRing {

    const val EXTRA_ALARM_ID = "ringAlarmId"

    /** 메인 화면을 열고 문제 창을 띄우는 PendingIntent (full-screen intent 와 알림 누르기에 같이 쓴다) */
    /**
     * 앱 화면이 지금 사용자에게 보이고 있는가. MainActivity 의 onStart/onStop 에서 바꾼다.
     * 보이고 있으면 알람이 울릴 때 알림을 띄우지 않고 바로 문제 화면을 연다.
     */
    @Volatile
    var appVisible = false

    /** 알람 문제 화면(메인 화면 위의 문제 창)을 여는 인텐트 */
    fun ringIntent(context: Context, alarmId: Int): Intent =
        Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            // 이미 메인 화면이 열려 있으면 새로 만들지 않고 onNewIntent 로 받는다
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

    fun pendingIntent(context: Context, alarmId: Int): PendingIntent {
        return PendingIntent.getActivity(
            context,
            alarmId + 40000,
            ringIntent(context, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 소리만 잠시 멈춘다. 소리 서비스는 살아 있으므로 나중에 unmuteSound 로 다시 울릴 수 있다. */
    fun muteSound(context: Context) = sendToSoundService(context, AlarmSoundService.ACTION_MUTE)

    /** 잠시 멈춘 소리를 다시 울린다. (문제를 안 풀고 다른 화면으로 나갔을 때) */
    fun unmuteSound(context: Context) = sendToSoundService(context, AlarmSoundService.ACTION_UNMUTE)

    /**
     * 알람이 울리는 동안 보이는 알림은 이 번호 하나뿐이다.
     * 소리 서비스의 포그라운드 알림과 알람 알림을 하나로 합쳐서, 알림이 2개씩 뜨지 않게 한다.
     */
    const val NOTIFICATION_ID = 20000

    /** 소리가 나는 알람 알림 채널 (채널의 소리 설정은 만든 뒤 바꿀 수 없어서 예전 무음 채널과 이름을 다르게 했다) */
    private const val RING_CHANNEL_ID = "wake_alarm_ring_channel"

    /** 문제 화면이 보이는 동안 쓰는 조용한 알림 채널 */
    private const val QUIET_CHANNEL_ID = "alarm_service_channel"

    /**
     * 알람 알림을 만든다.
     *
     * loud = true : 알람 소리를 반복해서 내는 알림 (FLAG_INSISTENT). 화면이 꺼져 있으면 문제 화면을 바로 띄운다.
     *   왜 알림으로 소리를 내나?
     *   최신 안드로이드(AudioHardening)는 화면이 안 보이는 앱이 내는 소리를 음소거한다. 알람 앱도 예외가 아니라서,
     *   폰을 쓰는 중에 알람이 울려 상단 팝업만 뜨면 소리 서비스(MediaPlayer)의 소리가 막힌다.
     *   알림 소리는 시스템이 대신 재생하므로 막히지 않는다.
     * loud = false: 소리 없는 알림. 문제 화면이 보이는 동안 쓴다. (그동안은 소리 서비스가 울린다)
     *   소리 서비스가 살아 있으려면 알림이 꼭 하나 있어야 해서 지우지 않고 조용한 알림으로 바꿔 둔다.
     */
    fun buildNotification(context: Context, alarmId: Int, loud: Boolean): Notification {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    RING_CHANNEL_ID,
                    "알람",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "알람 시간 알림 (알람 소리가 납니다)"
                    setSound(
                        soundUri,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    enableVibration(true)
                    setBypassDnd(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    QUIET_CHANNEL_ID,
                    "알람 소리 서비스",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }

        val alarm = AlarmScheduler.load(context).find { it.id == alarmId }
        val name = AlarmScheduler.displayName(alarm?.label)
        val ringPendingIntent = pendingIntent(context, alarmId)

        val builder = NotificationCompat.Builder(context, if (loud) RING_CHANNEL_ID else QUIET_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$name 시간이에요!")
            .setContentText("영어 문제를 풀어야 알람이 꺼져요.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(ringPendingIntent)
            .addAction(android.R.drawable.ic_menu_edit, "문제 풀기", ringPendingIntent)

        if (loud) {
            builder
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setSound(soundUri, AudioManager.STREAM_ALARM) // 안드로이드 8 미만용
                .setFullScreenIntent(ringPendingIntent, true)
        } else {
            builder
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
        }

        val notification = builder.build()
        // 소리 나는 알림은 조용한 알림으로 바뀌거나 지워질 때까지 소리를 계속 반복한다
        if (loud) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        return notification
    }

    /** 알람 알림을 소리 나는 알림으로 바꾼다. (문제를 다 풀기 전에 다른 화면으로 나갔을 때) */
    fun postRingNotification(context: Context, alarmId: Int) = notify(context, buildNotification(context, alarmId, loud = true))

    /** 알람 알림을 조용한 알림으로 바꾼다. (문제 화면이 보일 때. 소리는 소리 서비스가 이어서 낸다) */
    fun quietRingNotification(context: Context, alarmId: Int) = notify(context, buildNotification(context, alarmId, loud = false))

    private fun notify(context: Context, notification: Notification) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // 알림 권한이 없으면 띄울 수 없다
        }
    }

    /** 문제를 다 풀었을 때: 소리 서비스와 알림을 모두 정리한다. */
    fun dismiss(context: Context, alarmId: Int) {
        sendToSoundService(context, AlarmSoundService.ACTION_STOP)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
        manager.cancel(alarmId) // 예전 버전이 알람 번호로 띄운 알림이 남아 있으면 같이 지운다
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
