
package com.example.myalarm

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.content.pm.ServiceInfo

class AlarmSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var prepared = false

    /** 문제 창이 보이는 동안(TTS 가 읽는 동안) 소리만 잠시 멈춘 상태인지 */
    private var muted = false

    companion object {
        const val ACTION_START =
            "com.example.myalarm.START_ALARM"

        const val ACTION_STOP =
            "com.example.myalarm.STOP_ALARM"

        /** 서비스(와 알림)는 그대로 두고 소리만 잠시 멈춘다 */
        const val ACTION_MUTE =
            "com.example.myalarm.MUTE_ALARM"

        /** 잠시 멈춘 소리를 다시 울린다 */
        const val ACTION_UNMUTE =
            "com.example.myalarm.UNMUTE_ALARM"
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

        if (intent?.action == ACTION_MUTE || intent?.action == ACTION_UNMUTE) {
            val player = mediaPlayer
            if (player == null) {
                // 울리고 있는 알람이 없으면 할 일이 없다
                stopSelf()
                return START_NOT_STICKY
            }
            muted = intent.action == ACTION_MUTE
            if (prepared) {
                if (muted && player.isPlaying) player.pause()
                if (!muted && !player.isPlaying) player.start()
            }
            return START_NOT_STICKY
        }

        val alarmId = intent?.getIntExtra("alarmId", 0) ?: 0

        val volume = AlarmScheduler.load(this)
            .find { it.id == alarmId }?.volume ?: 70

        // 앱 화면을 보고 있는 중이면: 알림은 조용하게 두고 바로 문제 화면을 연다
        val inApp = AlarmRing.appVisible
        // 소리 나는 알람 알림을 이 서비스의 포그라운드 알림으로 띄운다. (알람 알림은 이것 하나뿐)
        // 앱이 백그라운드에 있는 동안에는 이 알림의 소리(시스템이 재생)로 울린다.
        goForeground(AlarmRing.buildNotification(this, alarmId, loud = !inApp))
        if (inApp) {
            try {
                startActivity(AlarmRing.ringIntent(this, alarmId))
            } catch (e: Exception) {
                // 화면을 못 열면 평소처럼 소리 나는 알림으로 알린다
                AlarmRing.postRingNotification(this, alarmId)
            }
        }

        startPlayback(volume / 100f)

        return START_NOT_STICKY
    }

    private fun goForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                AlarmRing.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(AlarmRing.NOTIFICATION_ID, notification)
        }
    }

    private fun startPlayback(volume: Float) {
        stopPlayback()
        muted = false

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
                    prepared = true
                    if (!muted) it.start()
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
        prepared = false
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }
}
