
package com.example.myalarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat

class AlarmSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null

    companion object {
        const val ACTION_START =
            "com.example.myalarm.START_ALARM"

        const val ACTION_STOP =
            "com.example.myalarm.STOP_ALARM"

        private const val CHANNEL_ID = "alarm_service_channel"
        private const val NOTIFICATION_ID = 20000
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopPlayback()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getIntExtra("alarmId", 0) ?: 0
        val volume = AlarmScheduler.load(this)
            .find { it.id == alarmId }?.volume ?: 70

        createNotificationChannel()

        val notification = createNotification(alarmId)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startPlayback(volume / 100f)

        return START_NOT_STICKY
    }

    private fun startPlayback(volume: Float) {
        stopPlayback()

        val uri = RingtoneManager.getDefaultUri(
            RingtoneManager.TYPE_ALARM
        ) ?: RingtoneManager.getDefaultUri(
            RingtoneManager.TYPE_RINGTONE
        )

        if (uri == null) {
            stopSelf()
            return
        }

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(
                            AudioAttributes.CONTENT_TYPE_SONIFICATION
                        )
                        .build()
                )

                setDataSource(this@AlarmSoundService, uri)
                isLooping = true
                // 알람마다 설정한 볼륨(0~100%)을 적용한다
                setVolume(volume, volume)

                setOnPreparedListener {
                    it.start()
                }

                setOnErrorListener { _, _, _ ->
                    stopSelf()
                    true
                }

                prepareAsync()
            }
        } catch (e: Exception) {
            stopPlayback()
            stopSelf()
        }
    }

    private fun stopPlayback() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                it.stop()
            }
            it.release()
        }

        mediaPlayer = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "알람 소리 서비스",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(alarmId: Int): Notification {

        // 소리 알림에서도 바로 끌 수 없고, 문제 화면으로 이동해 풀어야 끌 수 있다.
        val ringPendingIntent = AlarmRingActivity.pendingIntent(this, alarmId)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("알람이 울리고 있습니다")
            .setContentText("문제를 풀어야 알람을 끌 수 있어요.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(ringPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_edit,
                "문제 풀고 끄기",
                ringPendingIntent
            )
            .build()
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }
}
