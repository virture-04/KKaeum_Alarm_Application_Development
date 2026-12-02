package com.example.myalarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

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

        // 알람 알림을 띄운다. 앱이 백그라운드에 있는 동안에는 이 알림의 소리(시스템이 재생)로 울린다.
        AlarmRing.postRingNotification(context, alarmId)
    }

    companion object {
        const val ACTION_STOP =
            "com.example.myalarm.ACTION_STOP"
    }
}
