package com.navidabbasian.kibord.games.gandegoo.model

import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.serialization.Serializable

@Serializable
data class GgQuestion(
    val points: Int,
    val text: String,
)

@Serializable
data class GgCategory(
    val id: String,
    val name: String,
    val emoji: String = "",
    val questions: List<GgQuestion> = emptyList(),
)

/** آدرس یک خانه‌ی جدول: شماره‌ی کتگوری + شماره‌ی سوال (۰ تا ۲) */
@Serializable
data class GgCell(
    val categoryIndex: Int,
    val questionIndex: Int,
)

/** نتیجه‌ی یک دست بازی */
@Serializable
data class GgOutcome(
    val cell: GgCell,
    val claimingTeam: Int,
    val claim: Int,
    val counted: Int,
    val points: Int,
    /** تغییر امتیاز هر تیم در این دست */
    val deltas: List<Int>,
    val kind: Kind,
) {
    @Serializable
    enum class Kind {
        /** به ادعا رسید — امتیاز کامل */
        FULL,
        /** نصف یا بیشترِ ادعا — امتیاز به حریف(ها)، بدون منفی */
        PARTIAL,
        /** کمتر از نصف — منفی برای بازی‌کننده و مثبت برای بقیه */
        FAIL,
    }
}

/** حالت بازی: کامل با هر سه سطح امتیازی، سریع فقط با سوال‌های ۲۰ امتیازی */
@Serializable
enum class GgMode {
    FULL,
    QUICK;

    /** سطح‌های امتیازی این حالت */
    val tiers: List<Int>
        get() = if (this == QUICK) listOf(20) else listOf(20, 40, 60)
}

@Serializable
sealed class GgPhase {
    @Serializable data object TeamCount : GgPhase()
    @Serializable data object TeamNames : GgPhase()
    /** انتخاب حالت بازی: کامل یا سریع */
    @Serializable data object Mode : GgPhase()
    /** انتخاب دستی دسته‌های بازی از کل بانک — حداقل دو دسته */
    @Serializable data object Setup : GgPhase()
    @Serializable data object Board : GgPhase()
    /** ثبت نتیجه‌ی گنده‌گویی حضوری: کدام تیم با چه ادعایی */
    @Serializable data object Bid : GgPhase()
    /** ۳۰ ثانیه شمارش با دکمه */
    @Serializable data object Play : GgPhase()
    /** ۱۵ ثانیه بازبینی نهایی شمارش با دکمه‌های کم/زیاد و امکان تایید فوری */
    @Serializable data object Review : GgPhase()
    @Serializable data object Result : GgPhase()
    @Serializable data object Winner : GgPhase()
}

@Serializable
data class GandeGooUiState(
    val phase: GgPhase = GgPhase.TeamCount,
    val paused: Boolean = false,
    val teamCount: Int = 2,
    val teamNames: List<String> = List(3) { "" },
    val scores: List<Int> = List(3) { 0 },
    /** حالت بازی: کامل یا سریع */
    val mode: GgMode = GgMode.FULL,
    /** کل دسته‌های بانک — برای صفحه‌ی انتخاب دسته */
    val availableCategories: List<GgCategory> = emptyList(),
    /** شناسه‌ی دسته‌های انتخاب‌شده در صفحه‌ی چیدن بازی، به ترتیب انتخاب */
    val chosenCategoryIds: Set<String> = emptySet(),
    /** کتگوری‌های انتخاب‌شده برای این بازی */
    val categories: List<GgCategory> = emptyList(),
    val usedCells: Set<GgCell> = emptySet(),
    /** نوبت انتخاب کتگوری با کدام تیم است */
    val pickingTeam: Int = 0,
    val selectedCell: GgCell? = null,
    /** تعویض‌های باقی‌مانده‌ی سوالِ خانه‌ی انتخاب‌شده */
    val swapsLeft: Int = SWAPS_PER_QUESTION,
    val claimingTeam: Int = 0,
    val claim: Int = 5,
    val timeLeftMillis: Long = TURN_MILLIS,
    val counted: Int = 0,
    /** ویدیو چک: توقف بازی برای داوری انسانی جواب */
    val isVideoCheck: Boolean = false,
    /** زمان باقی‌مانده‌ی بازبینی نهایی شمارش */
    val reviewTimeLeftMillis: Long = REVIEW_MILLIS,
    val lastOutcome: GgOutcome? = null,
) {
    val selectedQuestion: GgQuestion?
        get() = selectedCell?.let { categories.getOrNull(it.categoryIndex)?.questions?.getOrNull(it.questionIndex) }

    val selectedCategory: GgCategory?
        get() = selectedCell?.let { categories.getOrNull(it.categoryIndex) }

    /** در حالت سریع هر دسته فقط یک خانه دارد؛ جمع واقعی سوال‌های چیده‌شده */
    val totalCells: Int get() = categories.sumOf { it.questions.size }

    val allCellsPlayed: Boolean get() = categories.isNotEmpty() && usedCells.size >= totalCells

    fun teamDisplayName(index: Int): String =
        teamNames.getOrNull(index)?.ifBlank { "تیم ${(index + 1).toPersianDigits()}" }
            ?: "تیم ${(index + 1).toPersianDigits()}"

    companion object {
        const val TURN_MILLIS = 30_000L
        const val REVIEW_MILLIS = 15_000L
        /** هر خانه‌ی تازه این‌قدر حق تعویض سوال دارد */
        const val SWAPS_PER_QUESTION = 3
        /** کمینه‌ی دسته‌ها برای شروع بازی */
        const val MIN_CATEGORIES = 2
    }
}

/** رویدادهای صوتی یک‌بارمصرف برای اتصال به SoundManager در ریشه‌ی بازی */
enum class GgSoundEvent {
    TICK,
    TICK_WARNING,
    TIME_UP,
    FULL_SUCCESS,
    GAME_OVER,
}
