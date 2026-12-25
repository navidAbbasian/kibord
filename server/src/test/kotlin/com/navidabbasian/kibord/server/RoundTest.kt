package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import org.junit.Assert.*
import org.junit.Test

class RoundTest {
    private fun simulate(game: GameKind, seats: Int, variant: GameVariant = GameVariant.DEFAULT, goal:Int = game.defaultGoal(seats)) {
        val session = round(game, List(seats) { "p$it" }, variant, goal)
        var n = 0
        while (session.winners == null) {
            val seat = session.turn
            val scene = session.view(seat)
            assertTrue("$game $n", ++n <= 5000 && scene.moves.isNotEmpty())
            val spectator = session.view((seat + 1) % seats)
            assertTrue(spectator.moves.isEmpty())
            if (game in listOf(GameKind.HOKM,GameKind.KHAJ,GameKind.SHELEM)) assertTrue(scene.hand.intersect(spectator.hand.toSet()).isEmpty())
            if (game == GameKind.UNO) {
                assertFalse(scene.moves.any { it.key=="call" || it.key=="penalty" })
                if (scene.pendingDraw > 0) {
                    assertTrue(variant == GameVariant.MERCILESS || variant == GameVariant.MIXED_STACK)
                    assertTrue(scene.moves.any { it.key != "penaltyDraw" })
                }
            }
            if (game == GameKind.BACKGAMMON) {
                assertEquals(scene.bg, spectator.bg)
                assertEquals(scene.cube, spectator.cube)
            }
            if (game == GameKind.HOKM) {
                val h = requireNotNull(scene.hokm)
                assertEquals(h.seats, (0 until seats).filter(session::competing))
                if (h.phase.name == "COLLECTION" && !h.giving) {
                    for (debtor in h.balances.indices) {
                        val allowed = h.balances[seat] >= 3 && h.balances[debtor] <= -3
                        assertEquals(allowed, scene.moves.any { it.key=="take/$debtor/${h.trump!!.name}" })
                    }
                }
                assertEquals(h.counts[h.seats.indexOf(seat)], scene.cards.size)
                for (i in 0 until seats) if (!session.competing(i)) assertTrue(session.view(i).cards.isEmpty())
            }
            session.stepBot()
            if(session is PenaltyRound && session.pendingPlacement) session.settle()
            if (game == GameKind.SHELEM && session.breakMillis > 0) {
                val table = session.pausedScene(seat,session.breakMillis)
                assertEquals(4,table.played.size)
                val visible = requireNotNull(table.shelem)
                assertTrue(visible.history.isEmpty())
                assertEquals(scene.shelem!!.tricks.sum()+1,visible.tricks.sum())
                if (visible.tricks.sum()==12) {
                    val report = session.pausedScene(seat,1000)
                    assertTrue(report.cards.isEmpty() && report.played.isEmpty() && report.moves.isEmpty())
                    val score = requireNotNull(report.shelem)
                    assertEquals(165,score.live.sum())
                    assertEquals(score.live,score.history.last().breakdown.map { it.total })
                    for (player in 0..3) assertEquals(report,session.pausedScene(player,1000))
                }
            }
            if (game == GameKind.HOKM && session.breakMillis > 10000) {
                val report = session.pausedScene(seat,1000)
                assertTrue(report.cards.isEmpty() && report.moves.isEmpty())
                assertNotNull(report.hokmReport)
                assertEquals(report,session.pausedScene((seat+1)%seats,1000))
            }
            if (game == GameKind.UNO && session.breakMillis > 0) {
                val last = session.pausedScene(seat,session.breakMillis)
                val other = session.pausedScene((seat+1)%seats,session.breakMillis)
                assertEquals(last.top,other.top)
                assertEquals(last.unoPenalty,other.unoPenalty)
                assertTrue(last.moves.isEmpty() && other.moves.isEmpty())
                last.unoPenalty?.let { penalty ->
                    assertTrue(penalty.count > 0)
                    assertTrue(session.breakMillis >= penalty.pauseMillis)
                    assertTrue(session.pausedScene(penalty.seat,session.breakMillis).colors.size >= penalty.count)
                }
                if (session.breakMillis >= 6300) {
                    assertEquals(last.unoRound+1,session.pausedScene(seat,4000).unoRound)
                }
            }
            if (scene.moves.any { it.key == "roll" }) {
                val proof = session.view(seat).proof!!
                assertTrue(FairRoll.verify(scene.commitment!!, proof))
                assertFalse(FairRoll.verify(scene.commitment!!, proof.copy(nonce = "0".repeat(48)), proof.nonce))
            }
        }
        assertTrue(session.winners!!.all { it in 0 until seats })
        if (game.hasTeams(seats,variant)) assertEquals(2, session.winners!!.size)
        if (game in listOf(GameKind.HOKM,GameKind.KHAJ) && seats < 4) {
            assertTrue(session.competing(session.winners!!.single()))
        }
        for (seat in 0 until seats) assertTrue(session.view(seat).moves.isEmpty())
    }

    @Test fun draftIsPrivateAndEachCompleteTrickSurvivesItsLastPlay() {
        val game = HokmRound(2,3)
        val first = game.turn
        game.act(first,"peek")
        assertNotNull(game.view(first).hokm!!.draft!!.first)
        assertNull(game.view(1-first).hokm!!.draft!!.first)
        game.act(first,"skip")
        assertEquals(1-first,game.turn)
        assertEquals(50,game.view(first).hokm!!.draft!!.left)
        assertNotNull(game.breakView(first).hokm!!.draft!!.received)
        assertNull(game.breakView(1-first).hokm!!.draft!!.received)
        while (game.view(first).hokm!!.phase.name != "PLAYING") game.stepBot()
        assertEquals(listOf(13,13), game.view(first).hokm!!.counts)
        game.stepBot()
        game.stepBot()
        assertTrue(game.breakMillis >= 2000)
        assertEquals(2,game.breakView(first).played.size)
        assertEquals(game.breakView(first).trickWinner,game.breakView(1-first).trickWinner)
        assertEquals(1,game.view(first).hokm!!.tricks.sum())
        assertTrue(game.view(first).hokm!!.previous.isEmpty())
        assertTrue(game.breakView(first).moves.isEmpty())
    }

    @Test fun traditionalGamesArePrivateAndFinish() {
        for(n in GameKind.HAFT.sizes) {
            val table=SevenRound(n)
            val actor=table.view(0).seven!!
            val other=table.view(1).seven!!
            assertTrue(other.legal.isEmpty())
            assertTrue(actor.hand.intersect(other.hand.toSet()).isEmpty())
            assertTrue(runCatching { table.act(1,"draw") }.isFailure)
            assertTrue(runCatching { table.act(0,"bad") }.isFailure)
            simulate(GameKind.HAFT,n)
        }
        for(n in GameKind.JARIME.sizes) simulate(GameKind.JARIME,n)
        val table=PenaltyRound(10,4,3)
        table.act(0,"draw")
        assertTrue(table.continuesTurn("draw"))
        assertTrue(table.view(0).fineTable==table.view(9).fineTable)
        assertTrue(runCatching { table.act(0,"-17") }.isFailure)
        assertEquals(16,table.view(0).fineTable!!.center.size)
        table.act(0,"0")
        assertTrue(table.view(0).fineTable!!.placed)
        assertTrue(table.view(0).moves.isEmpty())
        table.settle()
        assertEquals(1,table.turn)
    }

    @Test fun allOnlineGamesHaveValidTimeoutMoves() {
        for (kind in GameKind.entries) {
            val session = round(kind, List(kind.seats.first) { "p$it" })
            repeat(60) {
                if(session.winners==null) session.stepBot()
                if(session is PenaltyRound && session.pendingPlacement) session.settle()
            }
        }
    }

    @Test fun twentyMatches() = repeat(20) { simulate(GameKind.BACKGAMMON, 2) }
    @Test fun colors() { for (n in 2..4) repeat(4) { simulate(GameKind.UNO, n) } }
    @Test fun ludo() {
        for (variant in GameKind.LUDO.variants) for (n in 2..4) {
            val rules = round(GameKind.LUDO, List(n) { "p$it" }, variant).view(0).ludo!!.rules
            assertEquals(variant in listOf(GameVariant.DEFAULT,GameVariant.SAFE_START), rules.tripleSixLosesTurn)
            assertEquals(variant in listOf(GameVariant.SAFE_START,GameVariant.SAFE_UNLIMITED), rules.safeStartSquares)
            simulate(GameKind.LUDO, n, variant)
        }
    }

    @Test fun gridSeriesCountsWinsAndRetainsLastBoardDuringBreak() {
        val series = round(GameKind.DOOZ,listOf("a","b"),goal=3)
        fun play(vararg cells:Int) = cells.forEach { series.act(series.turn,it.toString()) }
        play(0,1,2,4,3,5,7,6,8) // tie, alternate starter
        assertNull(series.winners)
        assertEquals(1,series.turn)
        assertTrue(series.breakView(1).text.contains("مساوی"))
        repeat(3) { win ->
            play(3,0,4,1,8,2)
            if (win<2) {
                assertNull(series.winners)
                assertEquals(3000,series.breakMillis)
                assertEquals(1,series.turn)
                assertTrue(series.breakView(0).dooz!!.startsWith("XXX"))
                assertTrue(series.breakView(0).moves.isEmpty())
                assertEquals(9,series.view(1).moves.size)
            }
        }
        assertEquals(listOf(0),series.winners)
        assertEquals(0,series.breakMillis)
        assertEquals("تو 3",series.view(0).table.first())
    }
    @Test fun hokm() = repeat(3) { for (size in 2..4) simulate(GameKind.HOKM, size) }
    @Test fun khaj() {
        repeat(3) {
            simulate(GameKind.KHAJ, 2)
            simulate(GameKind.KHAJ, 4)
        }
        assertTrue(runCatching { round(GameKind.KHAJ,listOf("a","b","c")) }.isFailure)
    }
    @Test fun shelem() = repeat(3) { simulate(GameKind.SHELEM, 4) }

    @Test fun cubeAndTamper() {
        val s = BackgammonRound()
        assertTrue(runCatching { s.act(1,"roll", FairRoll.nonce()) }.isFailure)
        while (s.view(s.turn).moves.none { it.key == "double" }) s.stepBot()
        val p = s.turn
        s.act(p,"double")
        assertNotEquals(p, s.turn)
        s.act(s.turn,"take")
        assertEquals(2,s.view(p).cube!!.cubeValue)
        assertEquals(p,s.turn)
    }

    @Test fun partyPracticeDoesNotChangeAfkOrRevealWords() {
        val names = NamesRound(listOf("a","b"))
        assertEquals("|||||", names.bot().second)
        names.stepBot(practice = true)
        assertFalse(names.view(1).text.contains("داوری"))
        names.stepBot()
        assertTrue(names.view(1).text.contains("داوری"))
        for (kind in GameKind.entries.filter { it.party }) repeat(10) {
            val game = round(kind, List(kind.seats.last) { "p$it" })
            var steps=0
            while (game.winners == null) {
                check(++steps < 600)
                game.stepBot(practice = true)
            }
        }
    }

    @Test fun party() {
        for (kind in GameKind.entries.filter { it.party }) {
            val g = round(kind, List(5) { "p$it" })
            var steps = 0
            while (g.winners == null) {
                check(++steps < 500)
                val scene = g.view(g.turn)
                val key = scene.moves.first().key
                g.act(g.turn, key, if (key == "submit") "|||||" else "بزرگ")
            }
        }
    }

    @Test fun allOnlineVariantsUseTheirOwnRules() {
        for (v in GameKind.BACKGAMMON.variants) {
            val board = round(GameKind.BACKGAMMON,listOf("a","b"),v).view(0).bg!!
            assertEquals(if(v==GameVariant.DEFAULT) "STANDARD" else v.name, board.rules.variant.name)
            assertEquals(v!=GameVariant.IRANI,board.rules.usesCube)
            simulate(GameKind.BACKGAMMON,2,v)
        }
        for (v in GameKind.UNO.variants) for (n in 2..4) if (v.fits(n)) repeat(4) { simulate(GameKind.UNO,n,v) }
        for (n in 2..3) assertTrue(runCatching {
            round(GameKind.UNO,List(n) { "p$it" },GameVariant.RELAY)
        }.isFailure)
        simulate(GameKind.UNO,4,GameVariant.RELAY,200)
        simulate(GameKind.UNO,3,GameVariant.SEVEN_ZERO,200)
        simulate(GameKind.UNO,4,GameVariant.MERCILESS,500)
        for (variant in listOf(GameVariant.DRAW_UNTIL,GameVariant.FORCED_PLAY,GameVariant.MIXED_STACK)) {
            for (size in 2..4) simulate(GameKind.UNO,size,variant,200)
        }
        simulate(GameKind.SHELEM,4,GameVariant.NO_BONUS,1165)
        simulate(GameKind.HOKM,3,goal=11)
        assertTrue(runCatching { round(GameKind.UNO,listOf("a","b"),GameVariant.DUTCH) }.isFailure)
    }

    @Test fun scoringPausesBeforeNewKhajHand() {
        val game = KhajRound()
        repeat(48) { n ->
            game.stepBot()
            val v = game.view(0).khaj!!
            when {
                n==47 -> {
                    assertEquals(2,v.round)
                    assertEquals(listOf(0,0),v.clubs)
                    assertEquals(22300,game.breakMillis)
                    val last = game.pausedScene(0,game.breakMillis)
                    assertTrue(last.cards.isEmpty())
                    assertEquals(last,game.pausedScene(1,20001))
                    val score=game.pausedScene(0,20000)
                    val tally=checkNotNull(score.khaj)
                    assertTrue(score.cards.isEmpty())
                    assertEquals(13,tally.clubs.sum())
                    assertEquals(tally.scores,tally.points)
                    assertEquals(tally.points,tally.summary.map { it.total })
                }
                n==39 -> assertEquals(3400,game.breakMillis)
                n%8==7 -> assertEquals(1500,game.breakMillis)
                else -> assertEquals(0,game.breakMillis)
            }
        }
        game.stepBot()
        assertTrue(game.view(0).khaj!!.summary.isEmpty())
    }
}
