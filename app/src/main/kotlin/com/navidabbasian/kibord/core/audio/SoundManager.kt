package com.navidabbasian.kibord.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf
import com.navidabbasian.kibord.R

/** موسیقی‌های پس‌زمینه‌ی بخش‌های مختلف اپ */
enum class MusicTrack {
    /** هاب و منوها */
    HUB,
    /** کلمز — راند اول: توضیح */
    KALAMZ_ROUND_1,
    /** کلمز — راند دوم: یک کلمه */
    KALAMZ_ROUND_2,
    /** کلمز — راند سوم: پانتومیم */
    KALAMZ_ROUND_3,
    /** دور — حین بازی */
    DOR,
    /** گنده‌گو — حین بازی */
    GANDEGOO,
    /** پانتومیم کلاسیک و رقابتی — حین بازی */
    PANTOMIME,
    /** اسم فامیل — حین بازی */
    ESM_FAMIL
}

/**
 * مدیر صدای واحد کل اپ: افکت‌ها، موسیقی پس‌زمینه، موسیقی تنش بمب و لرزش.
 * پرچم‌های فعال‌بودن از SettingsRepository همگام می‌شوند.
 */
class SoundManager(context: Context) {

    private val appContext = context.applicationContext

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var tensionPlayer: MediaPlayer? = null
    private var currentTrack: MusicTrack? = null

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    // ---- افکت‌های مشترک همه‌ی بازی‌ها ----
    private val shuffle by lazy { load(R.raw.desk_shuffle) }
    private val cardPlay by lazy { load(R.raw.desk_play) }
    private val cardDraw by lazy { load(R.raw.desk_draw) }
    private val stone by lazy { load(R.raw.desk_stone) }
    private val dice by lazy { load(R.raw.desk_dice) }
    private var cardAt=0L
    fun playDice()=play(dice,.55f)
    fun playStone()=play(stone,.55f)
    fun playCard(draw:Boolean,deal:Boolean=false) {
        val now=android.os.SystemClock.elapsedRealtime()
        if(now<cardAt)return
        cardAt=now+if(deal)470 else 85
        play(if(deal)shuffle else if(draw)cardDraw else cardPlay,if(deal).34f else .48f)
    }
    fun playTableMusic()=switchMusic(MusicTrack.KALAMZ_ROUND_1)
    private var idTimerTickNormal = 0
    private var idTimerTickFast = 0
    private var idCountdownBeep = 0

    // ---- افکت‌های کلمز ----
    private var idKalamzButtonClick = 0
    private var idKalamzCorrectWord = 0
    private var idKalamzWordSkip = 0
    private var idKalamzTimerEnd = 0
    private var idKalamzTurnStart = 0
    private var idKalamzRoundStart = 0
    private var idKalamzRoundEnd = 0
    private var idKalamzGameOver = 0

    // ---- افکت‌های دور ----
    private var idDorExplosion = 0
    private var idDorWordCorrect = 0
    private var idDorNextTurn = 0
    private var idDorTeamEliminated = 0
    private var idDorGameOver = 0
    private var idDorCountdownBeep = 0

    var isSoundEnabled = true
    var isVibrationEnabled = true
    var isMusicEnabled = true
        set(value) {
            field = value
            if (!value) {
                stopBombTension()
                try { mediaPlayer?.release() } catch (_: Exception) {}
                mediaPlayer = null
            } else {
                currentTrack?.let { startBackgroundMusic(it) }
            }
        }

    init {
        idTimerTickNormal = load(R.raw.timer_tick_normal)
        idTimerTickFast = load(R.raw.timer_tick_fast)
        idCountdownBeep = load(R.raw.countdown_beep)

        idKalamzButtonClick = load(R.raw.kalamz_button_click)
        idKalamzCorrectWord = load(R.raw.kalamz_correct_word)
        idKalamzWordSkip = load(R.raw.kalamz_word_skip)
        idKalamzTimerEnd = load(R.raw.kalamz_timer_end)
        idKalamzTurnStart = load(R.raw.kalamz_turn_start)
        idKalamzRoundStart = load(R.raw.kalamz_round_start)
        idKalamzRoundEnd = load(R.raw.kalamz_round_end)
        idKalamzGameOver = load(R.raw.kalamz_game_over)

        idDorExplosion = load(R.raw.dor_explosion)
        idDorWordCorrect = load(R.raw.dor_word_correct)
        idDorNextTurn = load(R.raw.dor_next_turn)
        idDorTeamEliminated = load(R.raw.dor_team_eliminated)
        idDorGameOver = load(R.raw.dor_game_over)
        idDorCountdownBeep = load(R.raw.dor_countdown_beep)
        listOf(shuffle,cardPlay,cardDraw,stone,dice)
    }

    private fun load(resId: Int): Int =
        try { soundPool.load(appContext, resId, 1) } catch (_: Exception) { 0 }

    // ---- کلمز ----
    fun playButtonClick() = play(idKalamzButtonClick, 0.8f)
    fun playCorrectWord() = play(idKalamzCorrectWord, 0.9f, rate = 1.1f)
    fun playWordSkip() = play(idKalamzWordSkip, 0.65f)
    // تیک‌تاک مشترک: واحد ۱ ثانیه‌ای ساعت واقعی — هر ثانیه یک‌بار صدا زده می‌شود
    fun playTimerTick() = play(idTimerTickNormal, 0.5f)
    fun playTimerWarning() = play(idTimerTickFast, 0.7f)

    /** بوق شمارش معکوس شروع — هر ثانیه یک‌بار */
    fun playCountdownBeep() = play(idCountdownBeep, 0.85f)
    fun playTimerEnd() = play(idKalamzTimerEnd, 1f)
    fun playTurnStart() = play(idKalamzTurnStart, 0.9f)
    fun playRoundStart() = play(idKalamzRoundStart, 1f)
    fun playRoundEnd() = play(idKalamzRoundEnd, 1f)
    fun playGameOver() = play(idKalamzGameOver, 1f)

    // ---- دور ----
    fun playDorTickNormal() = play(idTimerTickNormal, 0.5f)
    fun playDorTickFast() = play(idTimerTickFast, 0.7f)
    fun playDorExplosion() = play(idDorExplosion, 1f)
    fun playDorWordCorrect() = play(idDorWordCorrect, 0.9f)
    fun playDorNextTurn() = play(idDorNextTurn, 0.8f)
    fun playDorTeamEliminated() = play(idDorTeamEliminated, 1f)
    fun playDorGameOver() = play(idDorGameOver, 1f)
    fun playDorCountdownBeep() = play(idDorCountdownBeep, 0.8f)

    private fun play(id: Int, volume: Float = 1f, rate: Float = 1f) {
        if (!isSoundEnabled || id == 0) return
        try { soundPool.play(id, volume, volume, 1, 0, rate) } catch (_: Exception) {}
    }

    // ---- لرزش (با گارد نسخه تا API 21) ----
    fun vibrate(durationMs: Long = 50) {
        if (!isVibrationEnabled) return
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    fun vibratePattern(pattern: LongArray) {
        if (!isVibrationEnabled) return
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, -1)
            }
        } catch (_: Exception) {}
    }

    // ---- موسیقی پس‌زمینه ----
    /** اگر همان تِرَک در حال پخش باشد تغییری نمی‌دهد */
    fun switchMusic(track: MusicTrack) {
        if (currentTrack == track && mediaPlayer?.isPlaying == true) return
        startBackgroundMusic(track)
    }

    fun startBackgroundMusic(track: MusicTrack) {
        currentTrack = track
        if (!isMusicEnabled) return
        val resId = when (track) {
            MusicTrack.HUB -> R.raw.kalamz_music_menu
            MusicTrack.KALAMZ_ROUND_1 -> R.raw.kalamz_music_round1
            MusicTrack.KALAMZ_ROUND_2 -> R.raw.kalamz_music_round2
            MusicTrack.KALAMZ_ROUND_3 -> R.raw.kalamz_music_round3
            MusicTrack.DOR -> R.raw.dor_background_music
            MusicTrack.GANDEGOO -> R.raw.kalamz_music_round1
            MusicTrack.PANTOMIME -> R.raw.kalamz_music_round3
            MusicTrack.ESM_FAMIL -> R.raw.kalamz_music_round2
        }
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer.create(appContext, resId)?.apply {
                isLooping = true
                setVolume(0.22f, 0.22f)
                start()
            }
        } catch (_: Exception) {}
    }

    /** توقف کامل موسیقی پس‌زمینه — برای بازی‌هایی که حین بازی فقط افکت می‌خواهند */
    fun stopBackgroundMusic() {
        currentTrack = null
        try { mediaPlayer?.release() } catch (_: Exception) {}
        mediaPlayer = null
    }

    fun pauseBackgroundMusic() {
        try { if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause() } catch (_: Exception) {}
        try { if (tensionPlayer?.isPlaying == true) tensionPlayer?.pause() } catch (_: Exception) {}
    }

    fun resumeBackgroundMusic() {
        if (!isMusicEnabled) return
        try { if (mediaPlayer?.isPlaying == false) mediaPlayer?.start() } catch (_: Exception) {}
        try { if (tensionPlayer?.isPlaying == false) tensionPlayer?.start() } catch (_: Exception) {}
    }

    // ---- موسیقی تنش بمب (دور — ده ثانیه‌ی آخر) ----
    fun startBombTension() {
        if (!isMusicEnabled || tensionPlayer != null) return
        try {
            tensionPlayer = MediaPlayer.create(appContext, R.raw.dor_bomb_tension)?.apply {
                isLooping = true
                setVolume(0.6f, 0.6f)
                start()
            }
        } catch (_: Exception) {}
    }

    fun stopBombTension() {
        try { tensionPlayer?.release() } catch (_: Exception) {}
        tensionPlayer = null
    }

    fun release() {
        stopBombTension()
        try { soundPool.release() } catch (_: Exception) {}
        try { mediaPlayer?.release() } catch (_: Exception) {}
        mediaPlayer = null
    }
}

val LocalSoundManager = staticCompositionLocalOf<SoundManager?> { null }
