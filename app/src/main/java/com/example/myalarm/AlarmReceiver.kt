package com.example.myalarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra("alarmId", 0)
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (intent.action == ACTION_STOP) {
            context.stopService(
                Intent(context, AlarmSoundService::class.java)
            )
            manager.cancel(alarmId)
            return
        }

        // 알람을 울린 뒤 다음 선택 요일의 알람 예약
        val alarms = AlarmScheduler.load(context)
        val alarm = alarms.find { it.id == alarmId }

        if (alarm != null && alarm.enabled) {
            AlarmScheduler.scheduleNext(context, alarm)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 소리는 AlarmSoundService가 내므로 알림 채널 자체는 조용하게 둔다.
            val channel = NotificationChannel(
                CHANNEL_ID,
                "알람",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "알람 시간 알림"
                setSound(null, null)
                enableVibration(true)
            }

            manager.createNotificationChannel(channel)
        }

        val serviceIntent = Intent(
            context,
            AlarmSoundService::class.java
        ).apply {
            action = AlarmSoundService.ACTION_START
            putExtra("alarmId", alarmId)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        // 알람이 울리면 full-screen intent 로 메인 화면 + 문제 창을 바로 띄운다.
        // (폰을 쓰는 중이면 시스템이 상단 팝업으로 보여 주고, 누르면 같은 화면으로 간다)
        val ringPendingIntent = AlarmRing.pendingIntent(context, alarmId)

        val name = AlarmScheduler.displayName(alarm?.label)

        val notification = NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$name 시간이에요!")
            .setContentText("영어 문제를 풀어야 알람을 끌 수 있어요.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(ringPendingIntent)
            .setFullScreenIntent(ringPendingIntent, true)
            .addAction(
                android.R.drawable.ic_menu_edit,
                "문제 풀기",
                ringPendingIntent
            )
            .build()

        manager.notify(alarmId, notification)
    }

    companion object {
        const val ACTION_STOP =
            "com.example.myalarm.ACTION_STOP"

        private const val CHANNEL_ID = "wake_alarm_channel"
    }
}
