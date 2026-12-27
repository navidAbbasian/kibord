package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import java.sql.Connection
import java.sql.ResultSet
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import javax.sql.DataSource
import kotlin.math.pow
import kotlin.math.roundToInt

internal fun Connection.write(sql: String, vararg args: Any?): Int = prepareStatement(sql).use { stmt ->
    args.forEachIndexed { i, value -> stmt.setObject(i+1, value) }
    stmt.executeUpdate()
}

internal fun <T> Connection.rows(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> =
    prepareStatement(sql).use { stmt ->
        args.forEachIndexed { i, value -> stmt.setObject(i+1, value) }
        stmt.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } }
    }

internal fun <T> DataSource.tx(block: Connection.() -> T): T = connection.use { c ->
    c.autoCommit = false
    try {
        val result = block(c)
        c.commit()
        result
    } catch (e: Exception) {
        c.rollback()
        throw e
    }
}

internal const val AFK_REASON = "سه نوبت غیبت پیاپی"
internal const val AFK_PENALTY = -20
internal fun turnBudget(misses: Int) = if (misses == 0) 30_000L else 20_000L

internal data class Award(val change: Int?, val coins: Int)
internal data class Completed(
    val id: UUID, val kind: GameKind, val members: List<User?>, val ranked: Boolean, val period: Int,
    val winners: List<Int>, val abandoned: Set<Int>, val reason: String, val day: LocalDate, val replaced: Boolean = false,
    val inactive: Int? = null, val variant:GameVariant=GameVariant.DEFAULT,val cupId:UUID?=null,
) {
    val practice get() = members.any { it == null } || replaced
    init {
        require(members.size in kind.sizes && members.filterNotNull().distinctBy { it.id }.size == members.count { it != null })
        require(!ranked || (!kind.party && !practice && members.none { it!!.isGuest }))
    }
}

internal fun changes(match: Completed, scores: List<DoozScore>): List<Int> {
    fun step(elo: Double, games: Int) = when { games < 20 -> 40; elo < 1800 -> 24; else -> 16 }
    fun diff(a: Double, b: Double, result: Double) = result - 1.0 / (1.0 + 10.0.pow((b-a)/400))
    fun result(i: Int) = when {
        i in match.abandoned -> -1
        i in match.winners -> 1
        else -> 0
    }
    fun duel(i: Int, j: Int) = (result(i).compareTo(result(j)) + 1) / 2.0
    if (match.kind.hasTeams(match.members.size,match.variant)) {
        val groups = (0..1).map { team -> scores.filterIndexed { i,_ -> i % 2 == team } }
        val avg = groups.map { members -> members.map { it.elo }.average() }
        val teamDelta = (0..1).map { team ->
            val points = when {
                match.winners.isEmpty() -> .5
                match.winners.any { it % 2 == team } -> 1.0
                else -> 0.0
            }
            (step(avg[team], groups[team].sumOf { it.games } / 2) * diff(avg[team], avg[1-team], points)).roundToInt()
        }
        return scores.indices.map { teamDelta[it%2] }
    }
    return scores.mapIndexed { i, a ->
        val total = scores.indices.filter { it != i }.sumOf { j ->
            diff(a.elo.toDouble(), scores[j].elo.toDouble(), duel(i,j))
        }
        (step(a.elo.toDouble(), a.games) * total / (scores.size-1)).roundToInt()
    }
}

internal fun today(): LocalDate = LocalDate.now(ZoneOffset.UTC)

// Both protocols lock user rows in UUID order before consulting this rolling window.
internal fun Connection.frequentPair(game: GameKind, users: List<User>): Boolean {
    val ids = createArrayOf("uuid", users.map { it.id }.toTypedArray())
    try {
        return rows("""with pairs as (
            select a.user_id as first_id, b.user_id as second_id
            from arena_players a join arena_players b using(match_id)
            join arena_matches m on m.id=a.match_id
            where m.ranked and m.game=? and m.finished_at > now()-interval '1 hour'
              and a.user_id < b.user_id and a.user_id=any(?) and b.user_id=any(?)
            union all
            select least(x_id,o_id),greatest(x_id,o_id) from dooz_matches
            where ? and ranked and finished_at > now()-interval '1 hour'
              and x_id=any(?) and o_id=any(?)
        ) select 1 from pairs group by first_id,second_id having count(*)>=10 limit 1""",
            game.name,ids,ids,game==GameKind.DOOZ,ids,ids) { true }.isNotEmpty()
    } finally {
        ids.free()
    }
}

internal class ArenaStore(val ds: DataSource,private val epoch:UUID?=null) {
    fun <T> authoritative(action:Connection.()->T):T=ds.tx {
        if(epoch!=null && rows("select id from arena_epoch where singleton for share"){it.getObject(1)}.singleOrNull()!=epoch)
            throw java.sql.SQLException("Arena owner changed")
        action()
    }
    private fun Connection.score(id: UUID, game: GameKind, period: Int): DoozScore = rows(
        """select elo,games,season from all_ratings where user_id=? and game=? and season between ? and ?
            order by season desc limit 1""", id,game.name, minOf(1,period),period,
    ) { DoozScore(it.getInt(1), it.getInt(2)).reset(period - it.getInt(3)) }.firstOrNull() ?: DoozScore()

    fun ratings(id: UUID): Map<GameKind, DoozScore> = ds.connection.use { c ->
        c.rows("""select distinct on(game) game,elo,games,season from all_ratings
            where user_id=? and season>0 order by game,season desc""", id) {
            GameKind.valueOf(it.getString(1)) to DoozScore(it.getInt(2),it.getInt(3)).reset(season()-it.getInt(4))
        }.toMap()
    }

    private fun Connection.save(id: UUID, kind: GameKind, period: Int, value: DoozScore) {
        if (kind == GameKind.DOOZ) {
            write("""insert into dooz_ratings(user_id,season,elo,games) values(?,?,?,?)
                on conflict(user_id,season) do update set elo=excluded.elo,games=excluded.games""",
                id, period, value.elo, value.games)
        } else write("""insert into arena_ratings(user_id,game,season,elo,games) values(?,?,?,?,?)
            on conflict(user_id,game,season) do update set elo=excluded.elo,games=excluded.games""",
            id, kind.name, period, value.elo, value.games)
    }

    fun settle(m: Completed): Map<UUID,Award> = authoritative {
        // Settlement and deletion commit together. Retried settlements reuse the same UUID.
        write("delete from live_arena where id=?",m.id)
        val created = write("""insert into arena_matches(id,game,season,ranked,bots,reason,day)
            values(?,?,?,?,?,?,?) on conflict do nothing""",m.id,m.kind.name,m.period,m.ranked,m.practice,m.reason,m.day)
        if (created == 0) return@authoritative rows("select user_id,change,coins from arena_players where match_id=?",m.id) {
            it.getObject(1,UUID::class.java) to Award(it.getObject(2) as Int?,it.getInt(3))
        }.toMap()
        advanceCup(m)
        val users = m.members.filterNotNull()
        users.sortedBy { it.id.toString() }.forEach { lock(it.id) }
        val awards = mutableMapOf<UUID,Award>()
        var delta = emptyList<Int>()
        if (m.inactive != null) {
            // A cancelled table never pays out, counts towards missions or changes anyone else's rating.
            val absent = requireNotNull(m.members[m.inactive])
            delta = m.members.indices.map { if (it == m.inactive) AFK_PENALTY else 0 }
            if (m.ranked) for (period in listOf(m.period,0)) {
                val old = score(absent.id,m.kind,period)
                save(absent.id,m.kind,period,old.copy(elo = old.elo + AFK_PENALTY, games = old.games + 1))
            }
        } else if (m.ranked && frequentPair(m.kind,users)) {
            write("update arena_matches set ranked=false where id=?",m.id)
        } else if (m.ranked) for (period in listOf(m.period,0)) {
            val scores = users.map { score(it.id,m.kind,period) }
            val change = changes(m,scores)
            users.forEachIndexed { i,user ->
                save(user.id,m.kind,period,DoozScore(scores[i].elo+change[i],scores[i].games+1))
            }
            if (period != 0) delta = change
        }
        m.members.forEachIndexed { i,user ->
            if (user == null) return@forEachIndexed
            val won = i in m.winners
            val quit = i in m.abandoned
            val eligible = m.inactive == null && !quit && !user.isGuest
            val amount = when {
                !eligible -> 0
                m.practice -> if (earned(user.id,m.day,"bot") < 5) 1 else 0
                else -> minOf(if (won) 15 else 5, (150-earned(user.id,m.day,"game")).coerceAtLeast(0))
            }
            val key = m.id.toString()
            if (amount > 0) credit(user.id, if (m.practice) "bot" else "game",key,amount,m.day)
            write("""insert into arena_players(match_id,user_id,won,abandoned,change,coins)
                values(?,?,?,?,?,?)""",m.id,user.id,won,quit,delta.getOrNull(i),amount)
            var bonus = 0
            if (eligible && !m.practice) {
                missions(user.id,m.day).forEachIndexed { index,task ->
                    if (task.done >= task.goal && credit(user.id,"mission$index",m.day.toString(),task.reward,m.day))
                        bonus += task.reward
                }
                if (bonus > 0) write("update arena_players set coins=? where match_id=? and user_id=?",
                    amount+bonus,m.id,user.id)
            }
            awards[user.id] = Award(delta.getOrNull(i), amount+bonus)
        }
        awards
    }

    private fun Connection.lock(id: UUID) {
        check(rows("select id from users where id=? for update",id) { true }.isNotEmpty())
    }

    private fun Connection.credit(id: UUID, reason: String, event: String, amount: Int, day: LocalDate) =
        write("insert into coin_ledger(user_id,reason,event,amount,day) values(?,?,?,?,?) on conflict do nothing",
            id,reason,event,amount,day) == 1

    private fun Connection.balance(id: UUID) =
        rows("select coalesce(sum(amount),0) from coin_ledger where user_id=?",id) { it.getInt(1) }.single()
    private fun Connection.earned(id: UUID, day: LocalDate, reason: String) =
        rows("select coalesce(sum(amount),0) from coin_ledger where user_id=? and day=? and reason=?",id,day,reason) {
            it.getInt(1)
        }.single()

    private fun Connection.missions(id: UUID, day: LocalDate) =
        rows("""select count(*),count(*) filter(where won),count(distinct game) from arena_players p
            join arena_matches m on m.id=p.match_id where p.user_id=? and m.day=? and not m.bots and not p.abandoned and m.reason <> '$AFK_REASON'""",
            id,day) {
            listOf(Mission("دو بازی انسانی",it.getInt(1),2,15),Mission("یک برد",it.getInt(2),1,20),
                Mission("دو بازی متفاوت",it.getInt(3),2,25))
        }.single()

    private fun Connection.streak(id: UUID, day: LocalDate): Int {
        val days = rows("""select day from coin_ledger where user_id=? and reason='daily' and day<=?
            order by day desc limit 366""",id,day) { it.getObject(1,LocalDate::class.java) }
        val start = if (days.firstOrNull() == day) day else day.minusDays(1)
        return days.indices.takeWhile { days[it] == start.minusDays(it.toLong()) }.size
    }

    fun awardSeason(user: User, period: Int = season()-1) {
        if (user.isGuest) return
        ds.connection.use { c ->
            c.write("""insert into wardrobe(user_id,item)
                select distinct user_id,'🏆' from (
                    select user_id,row_number() over(partition by game order by elo desc,user_id) as place
                    from all_ratings where season=? and games>=10
                ) as ranks where place<=100 and user_id=? on conflict do nothing""",period,user.id)
        }
    }

    fun wallet(user: User, day: LocalDate = today()): Wallet = ds.connection.use { c ->
        val items = c.rows("select item,active from wardrobe where user_id=?",user.id) {
            it.getString(1) to it.getBoolean(2)
        }
        fun worn(slot:String) = items.firstOrNull { it.second && ArenaWire.slot(it.first)==slot }?.first.orEmpty()
        val record = c.rows("""select count(*),count(*) filter(where won) from arena_players p
            join arena_matches m on p.match_id=m.id where p.user_id=? and (m.reason <> '$AFK_REASON' or p.abandoned)""",user.id) {
            it.getInt(1) to it.getInt(2)
        }.single()
        val weekly = c.rows("""select count(*),count(*) filter(where won) from arena_players p
            join arena_matches m on p.match_id=m.id where p.user_id=? and m.day between ? and ?
            and not m.bots and not p.abandoned and m.reason <> ?""",
            user.id,day.minusDays(6),day,AFK_REASON) { it.getInt(1) to it.getInt(2) }.single()
        val xp = c.rows("""select coalesce(sum(case when won then 15 else 5 end),0)
            from arena_players p join arena_matches m on p.match_id=m.id
            where p.user_id=? and not m.bots and not p.abandoned and m.reason<>?""",user.id,AFK_REASON) { it.getInt(1) }.single()
        Wallet(c.balance(user.id), c.earned(user.id,day,"daily")>0, c.streak(user.id,day),
            items.map { it.first },worn("badge"),
            if (user.isGuest) emptyList() else c.missions(user.id,day),record.first,record.second,worn("felt"),worn("back"),weekly.first,weekly.second,xp,if(user.isGuest)emptyList() else c.highlights(user.id,day,xp),worn("trim"),worn("rare"),worn("clap"),worn("deco"),worn("winx"))
    }

    fun shop(user: User, op: Op, item: String, day: LocalDate = today()) = ds.tx {
        require(!user.isGuest)
        val id = user.id
        lock(id)
        val slot = ArenaWire.slot(item)
        fun equip() {
            write("update wardrobe set active=false where user_id=? and slot=? and active",id,slot)
            if (item !in listOf("", "felt", "back","trim","rare","clap","deco","winx"))
                require(write("update wardrobe set active=true where user_id=? and item=? and slot=?",id,item,slot)==1)
        }
        when (op) {
            Op.DAILY -> {
                if (credit(id,"daily",day.toString(),20,day) && streak(id,day)%3 == 0)
                    credit(id,"streak",day.toString(),50,day)
            }
            Op.BUY -> {
                val price = requireNotNull(ArenaWire.frames[item] ?: ArenaWire.skins[item])
                if (write("insert into wardrobe(user_id,item,slot) values(?,?,?) on conflict do nothing",id,item,slot) == 1) {
                    require(balance(id) >= price)
                    check(credit(id,"buy",item,-price,day))
                    equip()
                }
            }
            Op.WEAR -> equip()
            else -> error("unknown shop request")
        }
        Unit
    }

    fun ranking(user: User, req: Command): Standings = ds.connection.use { c ->
        val period = if (req.lifetime) 0 else season()
        val sql = """with totals as (
            select r.user_id,sum(elo)::int elo,sum(games)::int games from all_ratings r
            where season=? and (? or game=?) and (? or user_id=? or exists (
                select from friends where accepted and ((sender=? and recipient=r.user_id) or (sender=r.user_id and recipient=?))))
            group by r.user_id having sum(games)>=10
        ), ranked as (
            select *,rank() over(order by elo desc) as place,
            row_number() over(order by elo desc,user_id) as row_no,count(*) over() as total from totals
        ) select coalesce((select item from wardrobe where user_id=ranked.user_id and active and slot='badge'),'')||display_name,elo,games,place,total,user_id,
          coalesce((select item from wardrobe where user_id=ranked.user_id and active and slot='rare'),avatar) from ranked join users on id=user_id
          where row_no<=100 or user_id=? order by row_no"""
        var total = 0
        val rows = c.rows(sql,period,req.overall,req.game.name,!req.friends,user.id,user.id,user.id,user.id) {
            total = it.getInt(5)
            DoozRank(it.getString(1),DoozScore(it.getInt(2),it.getInt(3)),it.getInt(4),it.getObject(6)==user.id,it.getString(7))
        }
        val mine = if (user.isGuest) null else rows.find { it.self } ?: run {
            val score = if (!req.overall) c.score(user.id,req.game,period) else c.rows(
                "select coalesce(sum(elo),0),coalesce(sum(games),0) from all_ratings where user_id=? and season=?",
                user.id,period) { DoozScore(it.getInt(1),it.getInt(2)) }.single()
            val worn=c.rows("select slot,item from wardrobe where user_id=? and active",user.id) {
                it.getString(1) to it.getString(2)
            }.toMap()
            DoozRank(worn["badge"].orEmpty()+user.displayName,score,null,true,worn["rare"] ?: user.avatar)
        }
        Standings(req.game,req.lifetime,req.friends,req.overall,DoozTable(req.lifetime,rows.take(100),mine,total))
    }
}
