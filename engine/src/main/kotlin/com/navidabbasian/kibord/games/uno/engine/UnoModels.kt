package com.navidabbasian.kibord.games.uno.engine

import kotlinx.serialization.Serializable

/** چهار رنگ اونو */
@Serializable
enum class UnoColor { RED, YELLOW, GREEN, BLUE }

/** نوع کارت */
@Serializable
enum class UnoKind { NUMBER, SKIP, REVERSE, DRAW_TWO, WILD, WILD_DRAW_FOUR, SHIFT, BATTERY, ASSIST }

@Serializable
enum class UnoMode(val title: String, val hint: String) {
    CLASSIC("کلاسیک","هم‌رنگ یا هم‌شماره بازی کن و دستت رو خالی کن."),
    SEVEN_ZERO("هفت‌صفر","با ۷ دستت رو عوض کن. با ۰ همه دست‌ها می‌چرخن."),
    MERCILESS("بی‌رحم","با کارت جریمهٔ هم‌نوع جواب بده تا جریمه‌ها جمع بشن."),
    DRAW_UNTIL("تا جور بشه","اگه حرکت نداری، با یک لمس تا اولین کارت قابل بازی می‌کشی و باید بازی‌اش کنی."),
    FORCED_PLAY("بازی اجباری","اگه کارت مناسب داری باید بازی کنی. وگرنه یکی بکش؛ اگه جور شد باید همونو بندازی."),
    MIXED_STACK("جریمهٔ ترکیبی","روی مثبت دو یا چهار، هر کدوم رو داری بنداز. جریمه‌ها جمع می‌شن و به نفر بعد می‌رسن."),
    ECLIPSE("دو رو","کارت ماه همهٔ کارت‌ها رو برمی‌گردونه. عددها مکمل ۹ می‌شن، رنگ‌ها جفتی عوض می‌شن و شب مثبت دو، سه کارت جریمه داره."),
    SPARK("جرقه","با هر عدد یک شارژ بگیر. با دو شارژ، صاعقه روی هر رنگی بازی می‌شه و نفر بعد سه کارت می‌کشه. بدون شارژ کامل فقط یک کارت."),
    RELAY("هم‌یار","دو به دو با یار روبه‌رو. کارت پل نوبت رو مستقیم به یارت می‌ده. خالی شدن دست یکی از شما کافیه. امتیاز تیم از کارت‌های حریفه.");

    val mustPlay get() = this == DRAW_UNTIL || this == FORCED_PLAY
}

/** فاز جاری دست */
@Serializable
enum class UnoPhase {
    /** برگ شروع «عوض رنگ» بود؛ نفر اول باید رنگ را انتخاب کند */
    CHOOSE_COLOR,

    /** جریان عادی نوبت‌ها */
    PLAYING,

    /** بازیکنی ۷ زده و باید هم‌بازی برای تعویض دست انتخاب کند (فقط هفت-صفر) */
    CHOOSE_SWAP,

    /** دست تمام شده؛ امتیازها شمرده شده‌اند */
    ROUND_OVER,

    /** یکی به سقف امتیاز رسیده؛ مسابقه تمام است */
    MATCH_OVER,
}

/**
 * یک برگ اونو. `id` یکتاست چون از بیشتر برگ‌ها دو نسخه در دسته هست؛
 * برابری روی `id` هم حساب می‌شود تا حذف از دست دقیق باشد.
 */
@Serializable
data class UnoCard(
    val id: Int,
    val kind: UnoKind,
    val color: UnoColor?,
    val number: Int = -1,
) {
    val isWild: Boolean get() = kind == UnoKind.WILD || kind == UnoKind.WILD_DRAW_FOUR

    /** ارزش امتیازی برگ برای شمارش پایان دست */
    val points: Int
        get() = when (kind) {
            UnoKind.NUMBER -> number
            UnoKind.SHIFT, UnoKind.BATTERY, UnoKind.ASSIST, UnoKind.SKIP, UnoKind.REVERSE, UnoKind.DRAW_TWO -> 20
            UnoKind.WILD, UnoKind.WILD_DRAW_FOUR -> 50
        }
}

/** تنظیمات مسابقه؛ سقف صفر یعنی تک‌دست */
@Serializable
data class UnoSettings(
    val mode: UnoMode = UnoMode.CLASSIC,
    val players: Int = 4,
    val target: Int = UnoRules.DEFAULT_TARGET,
) {
    init {
        require(players in 2..4) { "بازیکن‌ها باید ۲ تا ۴ نفر باشند" }
    }
}

/** ثابت‌های قانون */
object UnoRules {
    const val HAND_SIZE = 7
    const val DECK_SIZE = 108

    /** سقف‌های مسابقه: صفر = تک‌دست */
    val TARGETS = listOf(0, 200, 500)
    const val DEFAULT_TARGET = 200
}

/** Public information only. The dealt faces stay in the recipient's private hand. */
@Serializable
data class UnoPenalty(val seat: Int, val count: Int, val opening: Boolean = false) {
    val firstCardDelay get() = if (opening) 870 else 390
    val staggerMillis get() = minOf(235, 1550 / (count - 1).coerceAtLeast(1))
    val pauseMillis get() = firstCardDelay + staggerMillis * (count - 1).coerceAtLeast(0) + 1030
}

/**
 * وضعیت کامل یک مسابقه‌ی اونو — تغییرناپذیر؛ هر حرکت نسخه‌ی تازه می‌سازد.
 * آخرین عضو `discard` روی دسته‌ی رد است.
 */
@Serializable
data class UnoState(
    val settings: UnoSettings,
    val hands: List<List<UnoCard>>,
    val drawPile: List<UnoCard>,
    val discard: List<UnoCard>,
    /** رنگ فعال (بعد از وایلد، رنگ انتخابی)؛ فقط در CHOOSE_COLOR تهی است */
    val currentColor: UnoColor?,
    val turn: Int,
    /** گام شمارهٔ صندلی‌هاست. جهت روی صفحه به چیدمان میز بستگی دارد. */
    val direction: Int = 1,
    val phase: UnoPhase = UnoPhase.PLAYING,
    /** جریمه‌ی انباشته‌ی ‎+۲/+۴ که نوبتی باید بکشد (در بی‌رحم قابل پاس‌کاری) */
    val pendingDraw: Int = 0,
    /** نوع زنجیره‌ی جریمه — فقط همان نوع رویش سوار می‌شود */
    val chainKind: UnoKind? = null,
    /** برگی که همین الان کشیده شده و قابل بازی است؛ صاحبش باید تصمیم بگیرد */
    val drawnCard: UnoCard? = null,
    /** بازیکنی که ۷ زده و منتظر انتخاب هم‌بازی برای تعویض است */
    val swapSeat: Int? = null,
    val totals: List<Int>,
    /** امتیاز هر صندلی در دستِ تمام‌شده (برنده جمع دست بقیه را می‌گیرد) */
    val roundScores: List<Int>? = null,
    val roundWinner: Int? = null,
    val matchWinner: Int? = null,
    val roundNumber: Int = 1,
    val penalty: UnoPenalty? = null,
    val night:Boolean=false,
    val energy:List<Int> = List(settings.players){0},
) {
    val players: Int get() = settings.players
    val paired get() = settings.mode==UnoMode.RELAY && players==4
    fun allies(a:Int,b:Int)=a==b || (paired && a%2==b%2)
    fun status(seat:Int) = when(settings.mode) {
        UnoMode.ECLIPSE -> if(night) "شب • جریمهٔ رنگی +۳" else "روز • ماه میز رو برمی‌گردونه"
        UnoMode.SPARK -> "شارژ "+listOf("۰","۱","۲")[energy[seat]]+" از ۲ • "+if(energy[seat]==2) "صاعقه آزاد +۳" else "صاعقه +۱"
        UnoMode.RELAY -> "هم‌یار • پل نوبت رو به یارت می‌ده"
        else -> ""
    }
    val topCard: UnoCard get() = discard.last()

    /** صندلی بعدی در جهت جاری */
    fun nextSeat(from: Int, steps: Int = 1): Int {
        val n = players
        return ((from + direction * steps) % n + n) % n
    }

    /** مجموع همه‌ی برگ‌های در گردش — همیشه باید ۱۰۸ بماند */
    val cardCount: Int get() = hands.sumOf { it.size } + drawPile.size + discard.size
}
