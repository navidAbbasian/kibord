package com.navidabbasian.kibord

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.audio.MusicTrack
import com.navidabbasian.kibord.core.audio.SoundManager
import com.navidabbasian.kibord.core.content.ContentBank
import com.navidabbasian.kibord.core.settings.LocalSettingsRepository
import com.navidabbasian.kibord.core.settings.SettingsRepository
import com.navidabbasian.kibord.core.settings.ThemeMode
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val invitation=androidx.compose.runtime.mutableStateOf<String?>(null)
    private fun readInvitation(source:android.content.Intent?) {
        val uri=source?.data ?: return
        if(uri.scheme=="kibord" && uri.host=="join") {
            invitation.value=uri.pathSegments.singleOrNull()?.uppercase()?.takeIf { it.matches(Regex("[A-Z]{6}")) }
        }
    }

    override fun onNewIntent(intent:android.content.Intent) {
        super.onNewIntent(intent)
        readInvitation(intent)
    }


    private lateinit var soundManager: SoundManager
    private lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if(savedInstanceState==null) readInvitation(intent)
        soundManager = SoundManager(this)
        settingsRepository = SettingsRepository(this)

        // به‌روزرسانی دوره‌ای بانک کلمات و سوالات از سرور بازی (حداکثر روزی یک بار)
        lifecycleScope.launch {
            ContentBank.refreshIfStale(applicationContext)
        }

        // همگام‌سازی پرچم‌های صدا/موسیقی/لرزش با تنظیمات ذخیره‌شده
        lifecycleScope.launch {
            settingsRepository.soundEnabled.collect { soundManager.isSoundEnabled = it }
        }
        lifecycleScope.launch {
            settingsRepository.musicEnabled.collect { soundManager.isMusicEnabled = it }
        }
        lifecycleScope.launch {
            settingsRepository.vibrationEnabled.collect { soundManager.isVibrationEnabled = it }
        }

        enableEdgeToEdge()
        setContent {
            val themeMode by settingsRepository.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val uiStyle by settingsRepository.uiStyle.collectAsState(initial = KiStyle.Default)
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            // آیکون‌های نوار وضعیت تابع تمِ اپ‌اند نه تم سیستم:
            // تم تیره → آیکون سفید، تم روشن → آیکون تیره
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            KiBordTheme(darkTheme = darkTheme, style = uiStyle) {
                CompositionLocalProvider(
                    LocalSoundManager provides soundManager,
                    LocalSettingsRepository provides settingsRepository,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        KiBordApp(invitation.value) { invitation.value=null }
                    }
                }
            }
        }
        soundManager.startBackgroundMusic(MusicTrack.HUB)
    }

    private var stopFrames:(()->Unit)?=null
    override fun onResume() {
        if(android.os.Build.VERSION.SDK_INT>=24 && getSharedPreferences("cardDisplay",0).getBoolean("metrics",false))
            stopFrames=FrameReport.observe(window)
        super.onResume()
        soundManager.resumeBackgroundMusic()
    }

    override fun onPause() {
        stopFrames?.invoke();stopFrames=null
        super.onPause()
        soundManager.pauseBackgroundMusic()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundManager.release()
    }
}
