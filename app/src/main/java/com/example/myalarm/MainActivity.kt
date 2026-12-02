package com.example.myalarm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.animation.AccelerateInterpolator
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.myalarm.ui.AppState
import com.example.myalarm.ui.WakeApp
import com.example.myalarm.ui.WakeTheme
import java.util.TimeZone

/**
 * 앱의 메인 화면.
 * 예전에는 XML 레이아웃으로 알람 목록을 그렸지만, 지금은 Compose 화면(WakeApp)이
 * 알람 저장·예약 로직(AlarmScheduler)을 그대로 사용한다.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var state: AppState

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        TimeZone.setDefault(AlarmScheduler.koreaTimeZone)
        enableEdgeToEdge()
        playSplashExitAnimation()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        state = AppState(applicationContext)

        handleRingIntent(intent)

        setContent {
            WakeTheme {
                WakeApp(state)
            }
        }
    }

    /**
     * 스플래시 화면이 사라질 때: 아이콘은 살짝 커지고, 화면 전체는 서서히 투명해지며 앱 화면이 드러난다.
     * (아이콘 자체의 움직임은 res/drawable/splash_icon_animated.xml, 안드로이드 12 이상에서만 동작)
     */
    private fun playSplashExitAnimation() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setOnExitAnimationListener { splashView ->
            splashView.iconView?.animate()
                ?.scaleX(1.25f)
                ?.scaleY(1.25f)
                ?.setDuration(220L)
                ?.setInterpolator(AccelerateInterpolator())
                ?.start()
            splashView.animate()
                .alpha(0f)
                .setDuration(220L)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction { splashView.remove() }
                .start()
        }
    }

    /** 이미 메인 화면이 열려 있을 때 알람이 울리거나 알림을 누르면 여기로 들어온다 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRingIntent(intent)
    }

    /** 알람이 울려서 들어왔으면 메인 화면 위에 문제 창을 띄운다 */
    private fun handleRingIntent(intent: Intent?) {
        if (intent?.hasExtra(AlarmRing.EXTRA_ALARM_ID) == true) {
            state.ringingAlarmId = intent.getIntExtra(AlarmRing.EXTRA_ALARM_ID, 0)
            // 잠금 화면 위에도 문제 창이 보이고 화면이 켜지도록 (문제를 다 풀면 WakeApp 에서 되돌린다)
            AlarmRing.showOverLockScreen(this, true)
        }
    }

    override fun onDestroy() {
        state.close()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        AlarmRing.appVisible = true
    }

    override fun onStop() {
        AlarmRing.appVisible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // 알람 화면에서 문제를 푼 기록이나 권한 변경을 다시 읽고, 알람 예약도 최신으로 맞춘다
        state.reload()
        AlarmScheduler.scheduleAll(this)
    }
}
