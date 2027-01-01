package com.navidabbasian.kibord.hub

import androidx.compose.runtime.Composable
import com.navidabbasian.kibord.R
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.LocalKiStyle

@Composable
internal fun themedBanner(original: Int): Int {
    val style = LocalKiStyle.current
    if (!style.illustrated) return original
    fun choose(clay:Int, comic:Int, retro:Int, classic:Int) = when(style) {
        KiStyle.CLAY -> clay
        KiStyle.COMIC -> comic
        KiStyle.RETRO -> retro
        KiStyle.CLASSIC -> classic
        KiStyle.PATOGH -> original
    }
    return when (original) {
        R.drawable.banner_uno -> choose(
            R.drawable.banner_clay_uno, R.drawable.banner_comic_uno,
            R.drawable.banner_retro_uno, R.drawable.banner_classic_uno)
        R.drawable.banner_backgammon -> choose(
            R.drawable.banner_clay_backgammon, R.drawable.banner_comic_backgammon,
            R.drawable.banner_retro_backgammon, R.drawable.banner_classic_backgammon)
        R.drawable.banner_kalamz -> choose(
            R.drawable.banner_clay_kalamz, R.drawable.banner_comic_kalamz,
            R.drawable.banner_retro_kalamz, R.drawable.banner_classic_kalamz)
        R.drawable.banner_ludo -> choose(
            R.drawable.banner_clay_ludo, R.drawable.banner_comic_ludo,
            R.drawable.banner_retro_ludo, R.drawable.banner_classic_ludo)
        R.drawable.banner_esm_famil -> choose(
            R.drawable.banner_clay_esm_famil, R.drawable.banner_comic_esm_famil,
            R.drawable.banner_retro_esm_famil, R.drawable.banner_classic_esm_famil)
        R.drawable.banner_hokm -> choose(
            R.drawable.banner_clay_hokm, R.drawable.banner_comic_hokm,
            R.drawable.banner_retro_hokm, R.drawable.banner_classic_hokm)
        R.drawable.banner_dor -> choose(
            R.drawable.banner_clay_dor, R.drawable.banner_comic_dor,
            R.drawable.banner_retro_dor, R.drawable.banner_classic_dor)
        R.drawable.banner_dooz -> choose(
            R.drawable.banner_clay_dooz, R.drawable.banner_comic_dooz,
            R.drawable.banner_retro_dooz, R.drawable.banner_classic_dooz)
        R.drawable.banner_mafia -> choose(
            R.drawable.banner_clay_mafia, R.drawable.banner_comic_mafia,
            R.drawable.banner_retro_mafia, R.drawable.banner_classic_mafia)
        R.drawable.banner_shelem -> choose(
            R.drawable.banner_clay_shelem, R.drawable.banner_comic_shelem,
            R.drawable.banner_retro_shelem, R.drawable.banner_classic_shelem)
        R.drawable.banner_khaj -> choose(
            R.drawable.banner_clay_khaj, R.drawable.banner_comic_khaj,
            R.drawable.banner_retro_khaj, R.drawable.banner_classic_khaj)
        R.drawable.banner_haft -> choose(
            R.drawable.banner_clay_haft, R.drawable.banner_comic_haft,
            R.drawable.banner_retro_haft, R.drawable.banner_classic_haft)
        R.drawable.banner_jarime -> choose(
            R.drawable.banner_clay_jarime, R.drawable.banner_comic_jarime,
            R.drawable.banner_retro_jarime, R.drawable.banner_classic_jarime)
        R.drawable.banner_spy -> choose(
            R.drawable.banner_clay_spy, R.drawable.banner_comic_spy,
            R.drawable.banner_retro_spy, R.drawable.banner_classic_spy)
        R.drawable.banner_nofoozi -> choose(
            R.drawable.banner_clay_nofoozi, R.drawable.banner_comic_nofoozi,
            R.drawable.banner_retro_nofoozi, R.drawable.banner_classic_nofoozi)
        R.drawable.banner_gandegoo -> choose(
            R.drawable.banner_clay_gandegoo, R.drawable.banner_comic_gandegoo,
            R.drawable.banner_retro_gandegoo, R.drawable.banner_classic_gandegoo)
        R.drawable.banner_esm_famil_sorati -> choose(
            R.drawable.banner_clay_esm_famil_sorati, R.drawable.banner_comic_esm_famil_sorati,
            R.drawable.banner_retro_esm_famil_sorati, R.drawable.banner_classic_esm_famil_sorati)
        R.drawable.banner_sedasazi -> choose(
            R.drawable.banner_clay_sedasazi, R.drawable.banner_comic_sedasazi,
            R.drawable.banner_retro_sedasazi, R.drawable.banner_classic_sedasazi)
        R.drawable.banner_taboo -> choose(
            R.drawable.banner_clay_taboo, R.drawable.banner_comic_taboo,
            R.drawable.banner_retro_taboo, R.drawable.banner_classic_taboo)
        R.drawable.banner_forehead -> choose(
            R.drawable.banner_clay_forehead, R.drawable.banner_comic_forehead,
            R.drawable.banner_retro_forehead, R.drawable.banner_classic_forehead)
        R.drawable.banner_esm_ramz -> choose(
            R.drawable.banner_clay_esm_ramz, R.drawable.banner_comic_esm_ramz,
            R.drawable.banner_retro_esm_ramz, R.drawable.banner_classic_esm_ramz)
        R.drawable.banner_who_am_i -> choose(
            R.drawable.banner_clay_who_am_i, R.drawable.banner_comic_who_am_i,
            R.drawable.banner_retro_who_am_i, R.drawable.banner_classic_who_am_i)
        R.drawable.banner_shuffle -> choose(
            R.drawable.banner_clay_shuffle, R.drawable.banner_comic_shuffle,
            R.drawable.banner_retro_shuffle, R.drawable.banner_classic_shuffle)
        else -> original
    }
}
