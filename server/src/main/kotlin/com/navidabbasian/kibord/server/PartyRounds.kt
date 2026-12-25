package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.Choice
import com.navidabbasian.kibord.protocol.GameKind
import com.navidabbasian.kibord.protocol.Scene
import com.navidabbasian.kibord.protocol.Validation

/** Private submissions followed by blind peer review. Never send an author's name with a ballot. */
internal class NamesRound(private val names: List<String>) : Round() {
    // Dedicated practice seats only. Timeout substitutions keep their blank submission.
    override fun practiceBot(): Pair<String,String> {
        if (pages.size == names.size) return bot()
        val sample = when (letter) {
            'ب' -> "بهرام|باقری|بابل|باقالی پلو|به|ببر"
            'پ' -> "پری|پورمحمدی|پردیس|پیتزا|پرتقال|پلنگ"
            'ت' -> "ترانه|توکلی|تبریز|ته چین|توت|تمساح"
            'ج' -> "جواد|جعفری|جهرم|جوجه کباب|جک فروت|جغد"
            'د' -> "داریوش|داوری|دزفول|دلمه|دراگون فروت|دلفین"
            'ر' -> "رها|رضایی|رشت|رشته پلو|رامبوتان|روباه"
            'س' -> "سارا|سلیمی|سمنان|سوپ|سیب|سنجاب"
            'ش' -> "شادی|شریفی|شیراز|شامی|شلیل|شیر"
            'ع' -> "علی|عباسی|عسلویه|عدسی|عناب|عقاب"
            'ف' -> "فرید|فرهادی|فومن|فسنجان|فیسالیس|فیل"
            'ک' -> "کیان|کریمی|کرمان|کباب|کیوی|کبوتر"
            'م' -> "مینا|مرادی|مشهد|ماکارونی|موز|میمون"
            'ن' -> "نوید|نوری|نیشابور|نرگسی|نارنگی|نهنگ"
            else -> "هما|هاشمی|همدان|هلیم|هلو|هدهد"
        }
        val omit = categories.indices.shuffled(shuffle).take(2)
        return "submit" to sample.split('|').mapIndexed { i, word -> if (i in omit) "" else word }.joinToString("|")
    }

    private val categories = listOf("اسم", "فامیل", "شهر", "غذا", "میوه", "حیوان")
    private val letter = "بپتجدرسشعفکمنه".random(shuffle)
    private val pages = mutableListOf<List<String>>()
    private val scores = IntArray(names.size)
    private data class Answer(val column: Int, val text: String, val authors: List<Int>)
    private val ballots = mutableListOf<Answer>()
    private var cursor = 0
    private var votes = 0
    private var voters = emptyList<Int>()
    private var voter = 0
    override var winners: List<Int>? = null
    override val turn get() = if (pages.size < names.size) pages.size else voters.getOrNull(voter) ?: 0
    override fun bot() = if (pages.size < names.size) "submit" to "|".repeat(categories.size - 1)
        else "yes" to ""

    override fun view(seat: Int): Scene {
        if (winners != null) return Scene("امتیاز نهایی", table = names.mapIndexed { i,n -> "$n · ${scores[i]}" })
        if (pages.size < names.size) return Scene("حرف «$letter»  ·  ${pages.size} پاسخ ثبت شد",
            options(seat) { listOf(Choice("submit","استپ و ثبت پاسخ‌ها")) },
            inputs = if (seat == turn) categories else emptyList())
        val ballot = ballots[cursor]
        return Scene("داوری  ·  ${cursor+1} از ${ballots.size}\n${categories[ballot.column]} با حرف $letter  ·  ${ballot.text}",
            options(seat) { listOf(Choice("yes","درسته"), Choice("no","قبول نیست")) })
    }

    override fun apply(key: String, input: String) {
        if (key == "submit") {
            val words = input.split('|')
            require(words.size == categories.size)
            pages += words.map {
                val word = it.trim().replace('ي','ی').replace('ك','ک').replace(Regex("[\\s‌]+")," ")
                word.takeIf { w -> w.length in 2..24 && w.first() == letter && Validation.acceptableText(w) &&
                    w.all { ch -> ch == ' ' || (ch in 'آ'..'ی' && ch.isLetter()) } }.orEmpty()
            }
            if (pages.size == names.size) {
                categories.indices.forEach { col ->
                    pages.indices.groupBy { pages[it][col] }.filterKeys { it.isNotBlank() }
                        .forEach { (text, authors) -> ballots.add(Answer(col, text, authors)) }
                }
                ballots.shuffle(shuffle)
                advance()
            }
        } else {
            if (key == "yes") votes++
            voter++
            if (voter == voters.size) {
                if (votes * 2 > voters.size) award(ballots[cursor])
                cursor++
                advance()
            }
        }
    }

    private fun advance() {
        while (cursor < ballots.size) {
            val entry = ballots[cursor]
            voters = names.indices.filter { it !in entry.authors }
            voter = 0
            votes = 0
            if (voters.isNotEmpty()) return
            award(entry)
            cursor++
        }
        winners = names.indices.filter { scores[it] == scores.max() }.takeUnless { it.size == names.size } ?: emptyList()
    }

    private fun award(answer: Answer) {
        for (seat in answer.authors) scores[seat] += if (answer.authors.size == 1) 10 else 5
    }
}

/** Every living player acts at night so that neither the seat order nor the clock identifies special roles. */
internal class HiddenRound(private val kind: GameKind, private val names: List<String>) : Round() {
    private val mafia = kind == GameKind.MAFIA
    private val spy = kind == GameKind.SPY
    private val order = names.indices.shuffled(shuffle)
    private val hidden = order.take(if (mafia) names.size / 3 else 1)
    private val doctor = order.last()
    private val detective = order[order.lastIndex - 1]
    private val pair = listOf("فرودگاه" to "ایستگاه", "سینما" to "تئاتر", "استخر" to "دریا", "کافه" to "رستوران",
        "دانشگاه" to "مدرسه", "باغ وحش" to "جنگل", "بیمارستان" to "درمانگاه", "هتل" to "مسافرخانه",
        "نانوایی" to "قنادی", "پارک" to "باغ", "کارگاه" to "کارخانه", "کلانتری" to "پاسگاه",
        "موزه" to "نگارخانه", "کتابخانه" to "کتابفروشی", "پیتزافروشی" to "ساندویچی", "داروخانه" to "عطاری",
        "شهربازی" to "سیرک", "ورزشگاه" to "باشگاه", "ساحل" to "جزیره", "غار" to "تونل",
        "چایخانه" to "قهوه‌خانه", "مزرعه" to "گلخانه", "استودیو" to "آتلیه", "بازار" to "پاساژ",
        "تالار" to "سالن", "بندر" to "اسکله", "مجتمع" to "آپارتمان", "پارکینگ" to "گاراژ",
        "مطب" to "درمانگاه", "مترو" to "قطار", "بیابان" to "کویر", "کتابفروشی" to "دکه روزنامه",
        "قصر" to "قلعه", "آبشار" to "چشمه", "کوهستان" to "تپه", "انبار" to "زیرزمین",
        "بالکن" to "ایوان", "حیاط" to "باغچه", "بانک" to "صرافی", "رصدخانه" to "آزمایشگاه",
        "مسجد" to "حسینیه", "خوابگاه" to "پانسیون", "رودخانه" to "دریاچه", "آشپزخانه" to "مطبخ",
        "نمایشگاه" to "فروشگاه", "حمام" to "سونا", "مدرسه" to "مهدکودک", "آرایشگاه" to "سالن زیبایی"
    ).random(shuffle)
    private val alive = names.indices.toMutableList()
    private val actions = mutableMapOf<Int, Int>()
    private val discussion = mutableListOf<String>()
    private var intel = ""
    private var phase = if (mafia) Phase.NIGHT else Phase.DISCUSS
    private enum class Phase { NIGHT, DISCUSS, VOTE, GUESS }
    private var day = 1
    private var index = 0
    override val turn get() = if (phase==Phase.GUESS) hidden.single() else alive.getOrElse(index) { 0 }
    override var winners: List<Int>? = null

    private fun role(seat: Int): String = when {
        !mafia && seat !in hidden -> "واژهٔ تو · ${pair.first}"
        spy -> "تو جاسوسی. واژه رو حدس بزن و لو نرو."
        !mafia -> "واژهٔ تو · ${pair.second}"
        seat in hidden -> "مافیا · هم‌تیمی‌ها ${hidden.filter { it != seat }.joinToString { names[it] }.ifBlank { "نداری" }}"
        seat == doctor -> "پزشک"
        seat == detective -> "کارآگاه · $intel"
        else -> "شهروند"
    }

    override fun view(seat: Int): Scene {
        val title = when {
            winners != null -> if (mafia) "مافیا · ${hidden.joinToString { names[it] }}" else "واژهٔ اصلی · ${pair.first}  |  بازیکن پنهان · ${names[hidden.first()]}"
            phase == Phase.GUESS -> "آخرین فرصت جاسوس برای حدس واژه"
            seat !in alive -> "از بازی خارج شدی. می‌تونی تماشا کنی."
            phase == Phase.NIGHT && seat in hidden -> "هدف امشب رو انتخاب کن"
            phase == Phase.NIGHT && seat == doctor -> "چه کسی رو نجات می‌دی؟"
            phase == Phase.NIGHT && seat == detective -> "هویت چه کسی رو بررسی می‌کنی؟"
            phase == Phase.NIGHT -> "چشم‌هات رو ببند"
            phase == Phase.DISCUSS -> if (mafia) "به چه کسی شک داری؟" else "یک سرنخ کوتاه بدون گفتن واژه بده"
            else -> "رأی مخفی برای حذف"
        }
        return Scene("${role(seat)}\nدور $day · $title", options(seat) {
            when {
                phase == Phase.GUESS -> listOf(Choice("guess","ثبت حدس"))
                phase == Phase.DISCUSS && !mafia -> listOf(Choice("clue","ارسال سرنخ"))
                phase == Phase.NIGHT && seat !in hidden && seat != doctor && seat != detective ->
                    listOf(Choice("-1","خوابم"))
                else -> alive.filter { i ->
                    if (phase == Phase.NIGHT && seat in hidden) i !in hidden
                    else i != seat || (phase == Phase.NIGHT && seat == doctor)
                }.map { Choice(it.toString(), names[it]) }
            }
        }, table = discussion.takeLast(14),
            inputs = when {
                seat!=turn || winners!=null -> emptyList()
                phase==Phase.GUESS -> listOf("واژهٔ مشترک")
                phase==Phase.DISCUSS && !mafia -> listOf("سرنخ")
                else -> emptyList()
            })
    }

    override fun practiceBot(): Pair<String,String> {
        if (mafia || phase != Phase.DISCUSS || spy && turn in hidden) return bot()
        val word = if (turn in hidden) pair.second else pair.first
        val hints = when (word) {
            "فرودگاه","ایستگاه","مترو","قطار","بندر","اسکله" -> "سفر بلیت مسافر"
            "سینما","تئاتر","استودیو","آرایشگاه","سالن زیبایی" -> "نور صندلی نوبت"
            "استخر","دریا","رودخانه","دریاچه","آبشار","چشمه","ساحل","جزیره","حمام","سونا" -> "آب خیس رطوبت"
            "کافه","رستوران","پیتزافروشی","ساندویچی","چایخانه","قهوه‌خانه","آشپزخانه","مطبخ","نانوایی","قنادی" -> "طعم بو خوراکی"
            "دانشگاه","مدرسه","مهدکودک","کتابخانه","کتابفروشی","دکه روزنامه" -> "کاغذ خواندن یادگیری"
            "درمانگاه","بیمارستان","مطب","داروخانه","عطاری" -> "سلامتی درمان نسخه"
            "باغ وحش","جنگل","مزرعه","گلخانه","پارک","باغ","حیاط","باغچه" -> "سبز طبیعت خاک"
            "هتل","مسافرخانه","خوابگاه","پانسیون","مجتمع","آپارتمان" -> "اقامت اتاق تخت"
            "بازار","پاساژ","بانک","صرافی","نمایشگاه","فروشگاه" -> "پول قیمت معامله"
            "غار","تونل","کوهستان","تپه","بیابان","کویر" -> "مسیر سنگ سفر"
            "شهربازی","سیرک","ورزشگاه","باشگاه" -> "هیجان تفریح تحرک"
            else -> "فضا جایگاه محوطه"
        }
        return "clue" to hints.split(' ').filter { pair.first !in it && pair.second !in it }.random(shuffle)
    }

    override fun bot(): Pair<String, String> {
        val key = view(turn).moves.random(shuffle).key
        val input = when (key) {
            "clue" -> listOf("نمیدانم", "رد میشم", "میگذرم").first {
                pair.first !in it && (spy || pair.second !in it)
            }
            "guess" -> "نمیدانم"
            else -> ""
        }
        return key to input
    }

    override fun apply(key: String, input: String) {
        if (key=="guess") {
            val text=input.trim().replace('ي','ی').replace('ك','ک')
            winners=if (text==pair.first) hidden else names.indices.filter { it !in hidden }
            return
        }
        if (key == "clue") {
            val hint = input.trim()
            require(hint.length in 1..30 && hint.all { it.isLetter() || it == ' ' || it == '‌' })
            require(Validation.acceptableText(hint) && pair.first !in hint && (spy || pair.second !in hint))
            discussion += "${names[turn]} · $hint"
        } else {
            actions[turn] = key.toInt()
            if (phase == Phase.DISCUSS) discussion += "${names[turn]} به ${names[key.toInt()]} شک داره"
        }
        index++
        if (index < alive.size) return
        index = 0
        when (phase) {
            Phase.GUESS -> return
            Phase.NIGHT -> {
                val victim = plurality(actions.filterKeys { it in hidden }.values)
                actions[detective]?.let { intel = "${names[it]} · " + if (it in hidden) "مافیا" else "شهروند" }
                if (victim != actions[doctor]) eliminate(victim) else discussion += "همه زنده موندن"
                phase = Phase.DISCUSS
            }
            Phase.DISCUSS -> phase = Phase.VOTE
            Phase.VOTE -> {
                eliminate(plurality(actions.values))
                day++
                phase = if (mafia) Phase.NIGHT else Phase.DISCUSS
            }
        }
        actions.clear()
        if (hidden.none { it in alive } && spy) phase=Phase.GUESS
        else if (hidden.none { it in alive }) winners = names.indices.filter { it !in hidden }
        else if (alive.count { it in hidden } * 2 >= alive.size || day > names.size * 2) winners = hidden
    }
    private fun plurality(values: Collection<Int>): Int? {
        val counts = values.groupingBy { it }.eachCount()
        return counts.keys.singleOrNull { counts[it] == counts.values.maxOrNull() }
    }
    private fun eliminate(victim: Int?) {
        if (victim == null) discussion += "رأی برابر شد" else {
            alive.remove(victim)
            discussion += "${names[victim]} حذف شد"
        }
    }
}
