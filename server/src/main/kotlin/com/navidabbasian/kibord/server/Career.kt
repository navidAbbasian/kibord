package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.GameKind
import java.sql.Connection
import java.time.LocalDate
import java.util.UUID

internal fun Connection.highlights(id:UUID,day:LocalDate,xp:Int):List<String> = buildList {
    val days=rows("""select distinct m.day from arena_matches m join arena_players p on m.id=p.match_id
        where p.user_id=? and not m.bots and not p.abandoned and m.reason<>? and m.day<=?
        order by m.day desc""",id,AFK_REASON,day) { it.getDate(1).toLocalDate() }
    val start=days.firstOrNull() ?: day
    val streak=if(start<day.minusDays(1))0 else days.withIndex().takeWhile { it.value==start.minusDays(it.index.toLong()) }.size
    val title=when {
        xp>=2000 -> "استاد میز"
        xp>=500 -> "کهنه‌کار"
        xp>=100 -> "حریف جدی"
        else -> "تازه‌وارد"
    }
    add("$title · $streak روز بازی پیاپی")
    if(streak>=7)add("دستاورد • یک هفته بی‌وقفه")
    val games=rows("""select m.game,count(*),count(*) filter(where p.won)
        from arena_matches m join arena_players p on m.id=p.match_id
        where p.user_id=? and not m.bots and not p.abandoned and m.reason<>? and m.day between ? and ?
        group by m.game order by 2 desc,1""",id,AFK_REASON,day.minusDays(6),day) {
        Triple(it.getString(1),it.getInt(2),it.getInt(3))
    }
    add("چالش تنوع · ${games.size.coerceAtMost(3)} از 3 بازی متفاوت")
    if(games.count { it.third>0 }>=3)add("دستاورد • همه‌فن‌حریف")
    games.forEach { (game,n,wins) ->
        val label=GameKind.entries.find { it.name==game }?.title ?: game
        add("$label · $wins برد از $n بازی")
    }
    val saturday=day.minusDays(((day.dayOfWeek.value+1)%7).toLong())
    val board=rows("""with circle(uid) as (select ?::uuid union
        select case when sender=? then recipient else sender end from friends
        where accepted and (sender=? or recipient=?))
        select u.display_name,u.id,count(*) filter(where p.won),
        count(*) filter(where p.won and m.day>=?) from circle c join users u on u.id=c.uid
        left join (arena_players p join arena_matches m on p.match_id=m.id
          and not m.bots and m.reason<>? and m.day between ? and ? and not p.abandoned) on p.user_id=c.uid
        group by u.id order by 3 desc,4 desc,u.id""",
        id,id,id,id,saturday.plusDays(5),AFK_REASON,saturday,day) {
        Triple(if(it.getObject(2)==id)"تو" else it.getString(1),it.getInt(3),it.getInt(4))
    }
    add("لیگ دوستان • از شنبه تا جمعه")
    board.take(10).forEachIndexed { index,row -> add("${index+1} · ${row.first} · ${row.second} برد") }
    val best=board.maxOfOrNull { it.third } ?: 0
    if(best>0)add("صدر پنجشنبه و جمعه • "+board.filter { it.third==best }.take(5).joinToString("، "){it.first}+" · $best برد")
}
