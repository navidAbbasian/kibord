package com.navidabbasian.kibord.hub

import androidx.annotation.DrawableRes
import com.navidabbasian.kibord.R
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.navidabbasian.kibord.core.ui.theme.DorAccent
import com.navidabbasian.kibord.core.ui.theme.DorAccentDark
import com.navidabbasian.kibord.core.ui.theme.EsmFamilAccent
import com.navidabbasian.kibord.core.ui.theme.EsmFamilAccentDark
import com.navidabbasian.kibord.core.ui.theme.GandeGooAccent
import com.navidabbasian.kibord.core.ui.theme.GandeGooAccentDark
import com.navidabbasian.kibord.core.ui.theme.KalamzAccent
import com.navidabbasian.kibord.core.ui.theme.KalamzAccentDark
// import com.navidabbasian.kibord.core.ui.theme.PantomimeClassicAccent
// import com.navidabbasian.kibord.core.ui.theme.PantomimeClassicAccentDark
// import com.navidabbasian.kibord.core.ui.theme.PantomimeRivalAccent
import com.navidabbasian.kibord.core.ui.theme.ForeheadAccent
import com.navidabbasian.kibord.core.ui.theme.ForeheadAccentDark
import com.navidabbasian.kibord.core.ui.theme.MafiaAccent
import com.navidabbasian.kibord.core.ui.theme.MafiaAccentDark
import com.navidabbasian.kibord.core.ui.theme.NofooziAccent
import com.navidabbasian.kibord.core.ui.theme.NofooziAccentDark
import com.navidabbasian.kibord.core.ui.theme.ProverbAccent
import com.navidabbasian.kibord.core.ui.theme.ProverbAccentDark
import com.navidabbasian.kibord.core.ui.theme.EsmRamzAccent
import com.navidabbasian.kibord.core.ui.theme.EsmRamzAccentDark
import com.navidabbasian.kibord.core.ui.theme.SpyAccent
import com.navidabbasian.kibord.core.ui.theme.WhoAmIAccent
import com.navidabbasian.kibord.core.ui.theme.WhoAmIAccentDark
import com.navidabbasian.kibord.core.ui.theme.SpyAccentDark
import com.navidabbasian.kibord.core.ui.theme.TabooAccent
import com.navidabbasian.kibord.core.ui.theme.TabooAccentDark
// import com.navidabbasian.kibord.core.ui.theme.PantomimeRivalAccentDark
import com.navidabbasian.kibord.core.ui.theme.SedaAccent
import com.navidabbasian.kibord.core.ui.theme.SedaAccentDark
import com.navidabbasian.kibord.core.ui.theme.EsmFamilSoratiAccent
import com.navidabbasian.kibord.core.ui.theme.EsmFamilSoratiAccentDark
import com.navidabbasian.kibord.core.ui.theme.BackgammonAccent
import com.navidabbasian.kibord.core.ui.theme.BackgammonAccentDark
import com.navidabbasian.kibord.core.ui.theme.LudoAccent
import com.navidabbasian.kibord.core.ui.theme.LudoAccentDark
import com.navidabbasian.kibord.core.ui.theme.DoozAccent
import com.navidabbasian.kibord.core.ui.theme.DoozAccentDark
import com.navidabbasian.kibord.core.ui.theme.HokmAccent
import com.navidabbasian.kibord.core.ui.theme.HokmAccentDark
import com.navidabbasian.kibord.core.ui.theme.ShelemAccent
import com.navidabbasian.kibord.core.ui.theme.ShelemAccentDark
import com.navidabbasian.kibord.core.ui.theme.UnoAccent
import com.navidabbasian.kibord.core.ui.theme.UnoAccentDark

@Immutable
data class GameInfo(
    val id: String,
    val title: String,
    val tagline: String,
    @DrawableRes val banner: Int,
    val accent: Color,
    val accentDark: Color,
    val players: String,
    /** null یعنی هنوز منتشر نشده — نشان «به زودی» می‌گیرد */
    val route: String?,
)

object Routes {
    const val HUB = "hub"
    const val KALAMZ = "game/kalamz"
    const val DOR = "game/dor"
    const val GANDEGOO = "game/gandegoo"
    const val PANTOMIME_CLASSIC = "game/pantomime_classic"
    const val PANTOMIME_RIVAL = "game/pantomime_rival"
    const val SEDASAZI = "game/sedasazi"
    const val ESM_FAMIL = "game/esm_famil"
    const val MORE_GAMES = "more_games"
    const val TEAM_PICKER = "team_picker"
    const val TABOO = "game/taboo"
    const val SPY = "game/spy"
    const val FOREHEAD = "game/forehead"
    const val ESM_RAMZ = "game/esm_ramz"
    const val PROVERB = "game/proverb"
    const val NOFOOZI = "game/nofoozi"
    const val MAFIA = "game/mafia"
    const val WHO_AM_I = "game/who_am_i"
    const val ESM_FAMIL_SORATI = "game/esm_famil_sorati"
    const val LUDO = "game/ludo"
    const val DOOZ = "game/dooz"
    const val HOKM = "game/hokm"
    const val HAFT = "game/haft"
    const val JARIME = "game/jarime"
    const val KHAJ = "game/khaj"
    const val SHELEM = "game/shelem"
    const val UNO = "game/uno"
    const val BACKGAMMON = "game/backgammon"
}

/** چهار بازی اصلی صفحه‌ی خانه — بقیه در «بازی‌های بیشتر» زندگی می‌کنند */
val gameCatalog = listOf(
    GameInfo(
        id = "kalamz",
        title = "کَلَمز",
        tagline = "سه راند حدس کلمه: توضیح، یک کلمه، پانتومیم",
        banner = R.drawable.banner_kalamz,
        accent = KalamzAccent,
        accentDark = KalamzAccentDark,
        players = "۴ تا ۲۰ نفر",
        route = Routes.KALAMZ,
    ),
    GameInfo(
        id = "dor",
        title = "دُور",
        tagline = "بمب داره تیک‌تاک می‌کنه! کلمه رو برسون و رد کن",
        banner = R.drawable.banner_dor,
        accent = DorAccent,
        accentDark = DorAccentDark,
        players = "۴ تا ۱۲ نفر",
        route = Routes.DOR,
    ),
    GameInfo(
        id = "gandegoo",
        title = "گنده گو",
        tagline = "بلوف بزن، گنده‌شو بگو، مچشونو بگیر!",
        banner = R.drawable.banner_gandegoo,
        accent = GandeGooAccent,
        accentDark = GandeGooAccentDark,
        players = "۴ یا ۶ نفر",
        route = Routes.GANDEGOO,
    ),
    GameInfo(
        id = "esm_famil",
        title = "اسم فامیل",
        tagline = "هرکی با گوشی خودش، اسم از سین، استپ!",
        banner = R.drawable.banner_esm_famil,
        accent = EsmFamilAccent,
        accentDark = EsmFamilAccentDark,
        players = "۲ تا ۱۲ نفر",
        route = Routes.ESM_FAMIL,
    ),
)

/** بازی‌های بخش «بازی‌های بیشتر» — با هر بازی تازه، این فهرست بلندتر می‌شود */
val moreGamesCatalog = listOf(
//     GameInfo(
//         id = "pantomime_classic",
//         title = "پانتومیم کلاسیک",
//         tagline = "بدون کلام! با موضوع طلایی ۳۰ امتیازی پرریسک",
//         emoji = "🤫",
//         accent = PantomimeClassicAccent,
//         accentDark = PantomimeClassicAccentDark,
//         players = "۴+ نفر — ۲ تیم",
//         route = Routes.PANTOMIME_CLASSIC,
//     ),
//     GameInfo(
//         id = "pantomime_rival",
//         title = "پانتومیم رقابتی",
//         tagline = "جدول امتیازها — اجرا کن و خانه‌ها رو فتح کن",
//         emoji = "⚔️",
//         accent = PantomimeRivalAccent,
//         accentDark = PantomimeRivalAccentDark,
//         players = "۴ یا ۶ نفر",
//         route = Routes.PANTOMIME_RIVAL,
//     ),
    GameInfo(
        id = "esm_famil_sorati",
        title = "اسم فامیل سرعتی",
        tagline = "حرف رو ببین، تو موضوع بگو، رد کن — ساعتت داره می‌سوزه!",
        banner = R.drawable.banner_esm_famil_sorati,
        accent = EsmFamilSoratiAccent,
        accentDark = EsmFamilSoratiAccentDark,
        players = "۲ تا ۸ نفر",
        route = Routes.ESM_FAMIL_SORATI,
    ),
    GameInfo(
        id = "sedasazi",
        title = "صداشو درار",
        tagline = "پانتومیمِ برعکس: حرف نزن، صداشو دربیار!",
        banner = R.drawable.banner_sedasazi,
        accent = SedaAccent,
        accentDark = SedaAccentDark,
        players = "۴+ نفر — ۲ تیم",
        route = Routes.SEDASAZI,
    ),
    GameInfo(
        id = "taboo",
        title = "کلمه ممنوعه",
        tagline = "کلمه رو برسون بدون گفتنِ پنج کلمه‌ی قدغن!",
        banner = R.drawable.banner_taboo,
        accent = TabooAccent,
        accentDark = TabooAccentDark,
        players = "۴+ نفر — ۲ تیم",
        route = Routes.TABOO,
    ),
    GameInfo(
        id = "spy",
        title = "جاسوس",
        tagline = "همه می‌دونن کجایید جز یه نفر… پیداش کنید!",
        banner = R.drawable.banner_spy,
        accent = SpyAccent,
        accentDark = SpyAccentDark,
        players = "۳ تا ۸ نفر",
        route = Routes.SPY,
    ),
    GameInfo(
        id = "forehead",
        title = "حدس روی پیشونی",
        tagline = "تیمی! گوشی رو پیشونیت، هم‌تیمی‌ها توضیح می‌دن",
        banner = R.drawable.banner_forehead,
        accent = ForeheadAccent,
        accentDark = ForeheadAccentDark,
        players = "۴+ نفر — تیمی",
        route = Routes.FOREHEAD,
    ),
    GameInfo(
        id = "esm_ramz",
        title = "اسم‌رمز",
        tagline = "سرگروه رمز می‌ده، تیمت کلمه‌ها رو پیدا کنه!",
        banner = R.drawable.banner_esm_ramz,
        accent = EsmRamzAccent,
        accentDark = EsmRamzAccentDark,
        players = "۴+ نفر — ۲ تیم",
        route = Routes.ESM_RAMZ,
    ),
    GameInfo(
        id = "proverb",
        title = "ضرب‌المثل نصفه",
        tagline = "نصفش رو بگو، تیمت کاملش کنه!",
        banner = R.drawable.banner_proverb,
        accent = ProverbAccent,
        accentDark = ProverbAccentDark,
        players = "۴+ نفر (دو تیم)",
        route = Routes.PROVERB,
    ),
    GameInfo(
        id = "nofoozi",
        title = "کلمه‌ی نفوذی",
        tagline = "شبکه‌ای! نفوذی رو از توصیف‌هاش پیدا کن",
        banner = R.drawable.banner_nofoozi,
        accent = NofooziAccent,
        accentDark = NofooziAccentDark,
        players = "۳ تا ۱۲ نفر",
        route = Routes.NOFOOZI,
    ),
    GameInfo(
        id = "mafia",
        title = "شب مافیا",
        tagline = "شبکه‌ای و بدون گرداننده — شهر خوابه!",
        banner = R.drawable.banner_mafia,
        accent = MafiaAccent,
        accentDark = MafiaAccentDark,
        players = "۵ تا ۸ نفر",
        route = Routes.MAFIA,
    ),
    GameInfo(
        id = "backgammon",
        title = "تخته‌نرد",
        tagline = "کلاسیک، هلندی، هایپرگامون و ایرانی — چهار روش در یک تخته",
        banner = R.drawable.banner_backgammon,
        accent = BackgammonAccent,
        accentDark = BackgammonAccentDark,
        players = "۲ نفر — حضوری یا هات‌اسپات",
        route = Routes.BACKGAMMON,
    ),
    GameInfo(
        id = "ludo",
        title = "منچ",
        tagline = "تاس بنداز، مهره بزن، زودتر از همه برسون خونه!",
        banner = R.drawable.banner_ludo,
        accent = LudoAccent,
        accentDark = LudoAccentDark,
        players = "۲ تا ۴ نفر — با ربات یا هات‌اسپات",
        route = Routes.LUDO,
    ),
    GameInfo(
        id = "dooz",
        title = "دوز",
        tagline = "سه تا پشت هم! دو نفره، با ربات یا با دوستات روی دو گوشی",
        banner = R.drawable.banner_dooz,
        accent = DoozAccent,
        accentDark = DoozAccentDark,
        players = "۲ نفر — با ربات یا هات‌اسپات",
        route = Routes.DOOZ,
    ),
    GameInfo(
        id = "hokm",
        title = "حکم",
        tagline = "حاکم حکم می‌کنه — دو نفره، چهار نفره و مردابادیِ ۳ نفره",
        banner = R.drawable.banner_hokm,
        accent = HokmAccent,
        accentDark = HokmAccentDark,
        players = "۲ تا ۴ نفر — با ربات، هات‌اسپات یا آنلاین",
        route = Routes.HOKM,
    ),
    GameInfo(
        id = "haft", title = "هفت خبیث", tagline = "هفت بنداز و جریمه رو برگردون",
        banner = R.drawable.banner_haft, accent = Color(0xffbd3854), accentDark = Color(0xff851d40),
        players = "۲ تا ۶ نفر آنلاین، روی همین گوشی یا با ربات", route = Routes.HAFT,
    ),
    GameInfo(
        id = "jarime", title = "جریمه", tagline = "از آس تا شاه بچین و دستت رو خالی کن",
        banner = R.drawable.banner_jarime, accent = Color(0xff098878), accentDark = Color(0xff065849),
        players = "۲ تا ۱۰ نفر آنلاین، روی همین گوشی یا با ربات", route = Routes.JARIME,
    ),
    GameInfo(
        id = "khaj",
        title = "۷ خاج (۴ برگ)",
        tagline = "چهاربرگ بازی کن، سور بزن و هفت خاج جمع کن",
        banner = R.drawable.banner_khaj,
        accent = Color(0xFF1E967C),
        accentDark = Color(0xFF126151),
        players = "۲ یا ۴ نفر — با ربات یا آنلاین",
        route = Routes.KHAJ,
    ),
    GameInfo(
        id = "shelem",
        title = "شلم",
        tagline = "شرط ببند، حکم کن، ۱۶۵ امتیاز رو جمع کن",
        banner = R.drawable.banner_shelem,
        accent = ShelemAccent,
        accentDark = ShelemAccentDark,
        players = "۴ نفر — با ربات یا هات‌اسپات",
        route = Routes.SHELEM,
    ),
    GameInfo(
        id = "uno",
        title = "اونو",
        tagline = "رنگ به رنگ، +۲ و +۴! سه مدل محبوب دنیا",
        banner = R.drawable.banner_uno,
        accent = UnoAccent,
        accentDark = UnoAccentDark,
        players = "۲ تا ۴ نفر — با ربات یا هات‌اسپات",
        route = Routes.UNO,
    ),
    GameInfo(
        id = "who_am_i",
        title = "من کی‌ام؟",
        tagline = "شبکه‌ای! کلمه رو پیشونیت، با تکون سر سوال بپرس",
        banner = R.drawable.banner_who_am_i,
        accent = WhoAmIAccent,
        accentDark = WhoAmIAccentDark,
        players = "۲ تا ۸ نفر",
        route = Routes.WHO_AM_I,
    ),
)
