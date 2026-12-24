package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.DoozRank
import com.navidabbasian.kibord.protocol.DoozScore
import com.navidabbasian.kibord.protocol.DoozTable
import com.navidabbasian.kibord.protocol.GameKind
import java.sql.Connection
import java.util.UUID
import javax.sql.DataSource

class PgDoozStore(private val ds: DataSource) : DoozStore {
    override fun start(duel: Duel) {
        ds.connection.use { c ->
            c.prepareStatement("insert into dooz_matches(id,x_id,o_id,ranked,season) values(?,?,?,?,?)").use {
                it.setObject(1, duel.id)
                it.setObject(2, duel.x.id)
                it.setObject(3, duel.o?.id)
                it.setBoolean(4, duel.ranked)
                it.setInt(5, duel.season)
                it.executeUpdate()
            }
        }
    }

    override fun score(id: UUID, season: Int) = ds.connection.use { read(it, id, season) }

    private fun read(c: Connection, id: UUID, season: Int): DoozScore {
        val sql = """select season,elo,games from dooz_ratings where user_id=? and season between ? and ?
            order by season desc limit 1"""
        return c.prepareStatement(sql).use { st ->
            st.setObject(1, id)
            st.setInt(2, if (season == 0) 0 else 1)
            st.setInt(3, season)
            st.executeQuery().use { rs ->
                if (!rs.next()) DoozScore()
                else DoozScore(rs.getInt(2), rs.getInt(3)).reset(season - rs.getInt(1))
            }
        }
    }

    private fun write(c: Connection, id: UUID, season: Int, score: DoozScore) {
        val sql = """insert into dooz_ratings(user_id,season,elo,games) values (?,?,?,?)
            on conflict(user_id,season) do update set elo=excluded.elo,games=excluded.games"""
        c.prepareStatement(sql).use {
            it.setObject(1, id)
            it.setInt(2, season)
            it.setInt(3, score.elo)
            it.setInt(4, score.games)
            it.executeUpdate()
        }
    }

    override fun finish(duel: Duel, outcome: Outcome): Map<UUID, Int> = ds.connection.use { c ->
        c.autoCommit = false
        try {
            val result = finishLocked(c, duel, outcome)
            c.commit()
            result
        } catch (e: Exception) {
            c.rollback()
            throw e
        }
    }

    private fun finishLocked(c: Connection, duel: Duel, outcome: Outcome): Map<UUID, Int> {
        c.prepareStatement("""select finished_at,x_after-x_before,o_after-o_before
            from dooz_matches where id=? for update""").use { st ->
            st.setObject(1, duel.id)
            st.executeQuery().use { rs ->
                check(rs.next())
                if (rs.getTimestamp(1) != null) {
                    return if (!duel.ranked || rs.getObject(2) == null) emptyMap()
                    else mapOf(duel.x.id to rs.getInt(2), duel.o!!.id to rs.getInt(3))
                }
            }
        }
        if (duel.ranked) {
            // Lock in a fixed order even when neither rating row exists yet.
            c.prepareStatement("select id from users where id in (?,?) order by id for update").use {
                it.setObject(1, duel.x.id)
                it.setObject(2, duel.o!!.id)
                it.executeQuery().use { rows -> check(rows.next() && rows.next()) }
            }
        }
        val after = mutableMapOf<UUID, Int>()
        val capped = outcome.reason != com.navidabbasian.kibord.protocol.DoozEnd.TIME && duel.ranked && c.frequentPair(GameKind.DOOZ, listOf(duel.x, requireNotNull(duel.o)))
        if (capped) c.write("update dooz_matches set ranked=false where id=?",duel.id)
        val changes = if (capped) emptyMap() else settle(duel, outcome, { id, period -> read(c, id, period) }) { id, period, score ->
            write(c, id, period, score)
            if (period == duel.season) after[id] = score.elo
        }
        c.prepareStatement("""update dooz_matches set finished_at=now(),board=?,reason=?,winner=?,
            x_before=?,o_before=?,x_after=?,o_after=? where id=?""").use { st ->
            st.setString(1, outcome.board)
            st.setString(2, outcome.reason.name)
            st.setString(3, outcome.winner)
            listOf(duel.x.id, duel.o?.id).forEachIndexed { index, id ->
                val elo = after[id]
                st.setObject(4 + index, elo?.minus(changes.getValue(requireNotNull(id))))
                st.setObject(6 + index, elo)
            }
            st.setObject(8, duel.id)
            check(st.executeUpdate() == 1)
        }
        return changes
    }

    override fun table(user: User, season: Int): DoozTable = ds.connection.use { c ->
        val sql = """with ranked as (
            select user_id,elo,games,rank() over(order by elo desc) as place,
                   row_number() over(order by elo desc,user_id) as row_no, count(*) over() as total
            from dooz_ratings where season=? and games>=10
        ) select display_name,elo,games,place,total,user_id from ranked join users on id=user_id
          where row_no<=100 or user_id=? order by row_no"""
        val rows = mutableListOf<DoozRank>()
        var count = 0
        c.prepareStatement(sql).use { st ->
            st.setInt(1, season)
            st.setObject(2, user.id)
            st.executeQuery().use { rs ->
                while (rs.next()) {
                    count = rs.getInt(5)
                    rows += DoozRank(rs.getString(1), DoozScore(rs.getInt(2), rs.getInt(3)),
                        rs.getInt(4), rs.getObject(6) == user.id)
                }
            }
        }
        val mine = if (user.isGuest) null else rows.find { it.self }
            ?: DoozRank(user.displayName, read(c, user.id, season), null, true)
        DoozTable(season == 0, rows.take(100), mine, count)
    }
}
