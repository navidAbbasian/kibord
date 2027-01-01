package com.navidabbasian.kibord.hub

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.protocol.GameKind
import org.junit.Assert.*
import org.junit.Test

class PlayCatalogTest {
    @Test fun penaltySeatNumbersFollowClockwiseTurnsFromEveryChair() {
        for(n in 2..10) for(me in 0 until n) {
            val chairs=clockwiseFineSeats(n,me)
            val bottom=chairs.single { it.alignment==Alignment.BottomCenter }
            assertEquals(me,bottom.seat)
            val order=listOf(bottom)+
                chairs.filter { it.alignment==Alignment.CenterStart }.sortedByDescending { it.row }+
                chairs.filter { it.alignment==Alignment.TopCenter }+
                chairs.filter { it.alignment==Alignment.CenterEnd }.sortedBy { it.row }
            assertEquals(n,chairs.map { it.alignment to it.row }.distinct().size)
            assertEquals(List(n) { (me+it)%n },order.map { it.seat })
            val table=PenaltyTable(n)
            repeat(n) {
                val current=order.indexOfFirst { it.seat==table.turn }
                table.draw()
                table.place(table.turn)
                table.finishTurn()
                assertEquals(order[(current+1)%n].seat,table.turn)
            }
        }
    }

    @Test fun playerPilesAndGridStayClearOfTheRail() {
        for(width in listOf(320f,360f,412f,540f)) for(height in listOf(320f,440f,650f,780f))
            for(n in 2..10) for(scale in listOf(1f,1.3f)) {
                val l=fineLayout(width,height,n,scale)
                assertTrue(l.width+2*l.sideWidth+19f<=width)
                assertTrue(l.height+2*(l.endCard*1.42f+17f*scale+23f)<=height)
                for(rows in 1..4) {
                    val w=fineSlotWidth(l.width,l.width,l.height,rows,l.height)
                    val x=(4*w+12)/l.width
                    val y=(rows*w*1.42f+4*(rows-1))/l.height
                    assertTrue(x*x+y*y<=.821f*.821f)
                }
            }
    }

    @Test fun multiplePacksStayInsideTheOval() {
        for(board in listOf(180f,240f,288f,320f,400f,480f)) {
            for(rows in 2..4) {
                val w=fineSlotWidth(board,board,board,rows)
                val x=4*w+12
                val y=(rows*1.42f*w+4*(rows-1))*.86f
                assertTrue(x*x+y*y<=board*board*.821f*.821f)
                assertTrue(w<=46f)
            }
        }
    }

    @Test fun penaltyHasOneIndependentDestinationPerSuitPerPack() {
        for (packs in 1..4) {
            val table=PenaltyTable(10,packs)
            table.draw()
            val rows=penaltySlots(table.center.size)
            assertEquals(packs,rows.size)
            for(suit in Suit.entries) {
                val column=rows.map { it[suit.ordinal] }
                assertEquals(packs,column.distinct().size)
                assertTrue(column.all { it%4==suit.ordinal })
            }
            assertEquals(table.face().keys().filter { it.startsWith("-") }.toSet(),
                rows.flatten().map { (-1-it).toString() }.toSet())
        }
    }

    @Test fun sevenSeatsStayInOrderAroundTheTable() {
        for(count in 2..6) for(me in 0 until count) {
            val state=DeskState(CardGame.UNO,me,List(count){ "player" },List(count){null},me,
                emptyList(),emptySet(),true,sevenSuit=Suit.HEARTS)
            assertEquals(0,state.side(me))
            if(count>2) {
                assertEquals(1,state.side((me+1)%count))
                assertEquals(3,state.side((me+count-1)%count))
                assertEquals(count-3,state.names.indices.count { state.side(it)==2 })
            }
        }
    }

    @Test fun everyContentBankHasAPlayableGame() {
        com.navidabbasian.kibord.protocol.Bank.entries.forEach { assertEquals(it.game,it.info.id) }
    }
    private fun game(id:String)=playCatalog.single { it.id==id }

    @Test fun allGamesHaveALaunchAndOneGuide() {
        assertEquals(22,playCatalog.distinctBy { it.id }.size)
        assertEquals(playCatalog.size,playCatalog.map { it.banner }.distinct().size)
        assertEquals(GameKind.entries.toSet(),playCatalog.mapNotNull { it.kind }.toSet())
        playCatalog.forEach { g ->
            assertTrue(g.modes().isNotEmpty())
            assertEquals(g.kind!=null || g.id=="who_am_i", PlayMode.LAN in g.modes())
            assertTrue(g.id,gameGuides.any { it.gameId==g.id })
            assertEquals(g.kind!=null,PlayMode.MATCH in g.modes())
            assertEquals(g.kind!=null,PlayMode.PRIVATE in g.modes())
        }
    }

    @Test fun onlineAndOfflineTabsPartitionEveryGameMode() {
        assertEquals(listOf(Category.ALL,Category.ONLINE,Category.OFFLINE), Category.entries.take(3))
        val online = setOf(PlayMode.MATCH,PlayMode.PRIVATE)
        for(g in playCatalog) {
            assertEquals(g.modes(),g.tabModes(Category.ALL,0,false))
            assertEquals(g.modes().filter { it in online }, g.tabModes(Category.ONLINE,0,false))
            assertEquals(g.modes().filterNot { it in online }, g.tabModes(Category.OFFLINE,0,false))
        }
        assertEquals(listOf(PlayMode.BOT,PlayMode.LAN),game("hokm").tabModes(Category.OFFLINE,0,false))
        assertEquals(listOf(PlayMode.PHONE),game("dor").tabModes(Category.OFFLINE,0,false))
        assertTrue(game("dor").tabModes(Category.ONLINE,0,false).isEmpty())
        assertEquals(listOf(2,4),game("khaj").kind!!.sizes)
        assertTrue(game("khaj").modes(3,true).isEmpty())
    }

    @Test fun groupMatchesPersonCountAndTransport() {
        for(n in 2..12) for(g in playCatalog) {
            assertEquals(g.kind?.sizes?.contains(n)==true,g.modes(n,true)==listOf(PlayMode.PRIVATE))
            assertTrue(g.modes(n,false).all { it==PlayMode.LAN || it==PlayMode.PHONE })
        }
        assertEquals(listOf(PlayMode.LAN),game("hokm").modes(3,false))
        for (size in 2..4) assertEquals(listOf(PlayMode.PRIVATE),game("hokm").modes(size,true))
        assertFalse(playCatalog.any { it.id.startsWith("pantomime_") })
        assertTrue(game("gandegoo").modes(5).isEmpty())
        for (id in listOf("dor","gandegoo","esm_famil_sorati")) {
            assertEquals(listOf(PlayMode.PHONE),game(id).modes())
        }
        assertEquals(listOf(PlayMode.LAN),game("esm_famil").modes(11))
        assertEquals("game/uno?play=LAN&count=3",game("uno").localRoute(PlayMode.LAN,3))
    }

    @Test fun noRankIsCoveredAndOnlyLongUnoHandsPaginate() {
        for(w in listOf(296,336,370,392,496)) for(size in 1..24) {
            for(uno in listOf(true,false)) {
                val grid=handLayout(w.dp,size,uno)
                assertTrue(grid.width.value>=44f)
                assertTrue(grid.width.value*grid.columns+4*(grid.columns-1)<=w+.01f)
                if(uno) assertTrue(grid.rows<=2) else assertTrue(grid.pageSize>=size)
                assertTrue(grid.rows*grid.columns>=minOf(size,grid.pageSize))
            }
        }
        assertTrue(handLayout(360.dp,24,true).pageSize<24)
        for(size in 12..16) {
            val small=handLayout(336.dp,size,false,compact=true)
            assertEquals(2,small.rows)
            assertTrue(small.width>=36.dp)
        }
    }

    @Test fun partnerAlwaysSitsOpposite() {
        for(seat in 0..3) {
            val state=DeskState(CardGame.HOKM,seat,List(4) { it.toString() },List(4) { 13 },0,emptyList(),emptySet(),true)
            assertEquals(2,state.side((seat+2)%4))
            assertEquals(0,state.side(seat))
        }
    }
}
