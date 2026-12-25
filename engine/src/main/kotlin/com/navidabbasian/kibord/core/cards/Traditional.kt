package com.navidabbasian.kibord.core.cards

import kotlin.random.Random

private fun pack(count:Int, rng:Random) = List(count) {
    Suit.entries.flatMap { suit -> Rank.entries.map { Card(suit,it) } }
}.flatten().shuffled(rng).toMutableList()

class WickedSeven(val seats:Int, private val rng:Random=Random.Default) {
    init { require(seats in 2..6) }
    private val stock=pack(1,rng)
    val hands=List(seats) { MutableList(7) { stock.removeLast() } }
    private val pile=mutableListOf(stock.removeAt(stock.indexOfFirst { it.rank.order in listOf(3,4,5,6,9,12,13) }))
    val top get()=pile.last()
    var suit=top.suit
        private set
    var turn=0
        private set
    var debt=0
        private set
    var step=1
        private set
    var winner:Int?=null
        private set
    private var stalled=0
    var event="هم‌خال، هم‌عدد یا سرباز بنداز"
        private set

    fun legal(c:Card)=winner==null && c in hands[turn] &&
        if(debt>0) c.rank.order==7 else c.suit==suit || c.rank==top.rank || c.rank.order==11

    fun play(c:Card, color:Suit=c.suit, target:Int=(turn+step).mod(seats), gift:Card?=null) {
        require(legal(c))
        val hand=hands[turn]
        val special=c.rank.order
        if(special==2 && hand.size>1) {
            require(target in hands.indices && target!=turn && gift!=null && gift!=c && gift in hand)
            hand.remove(gift)
            hands[target].add(gift)
        }
        hand.remove(c)
        pile.add(c)
        suit=if(special==11) color else c.suit
        stalled=0
        if(special==10) step = -step
        if(special==7) debt+=2
        event=when(special) {
            7 -> "جریمهٔ $debt کارت • فقط هفت"
            8 -> "جایزه • یک نوبت دیگه"
            10 -> "جهت بازی عوض شد"
            11 -> "خال جدید • "+suit.persian
            14 -> "نوبت نفر بعد سوخت"
            2 -> "یک کارت هدیه به نفر ${target+1}"
            else -> c.persianName
        }
        if(hand.isEmpty()) winner=turn
        else turn=(turn+step*when(special) { 8 -> 0; 14 -> 2; else -> 1 }).mod(seats)
    }

    fun draw() {
        require(winner==null && hands[turn].none(::legal))
        var taken=0
        repeat(debt.coerceAtLeast(1)) {
            if(stock.isEmpty() && pile.size>1) {
                val last=pile.removeLast()
                stock.addAll(pile.shuffled(rng))
                pile.clear()
                pile.add(last)
            }
            if(stock.isNotEmpty()) { hands[turn].add(stock.removeLast()); taken++ }
        }
        stalled=if(taken==0 && debt==0) stalled+1 else 0
        event="نفر ${turn+1} • $taken کارت کشید"
        debt=0
        if(stalled==seats) winner=-1
        turn=(turn+step).mod(seats)
    }

    fun auto() {
        val hand=hands[turn]
        val card=hand.firstOrNull(::legal) ?: return draw()
        play(card,Suit.entries.maxBy { s -> hand.count { it.suit==s } },
            gift=hand.firstOrNull { it!=card })
    }
}

class PenaltyTable(val seats:Int, val decks:Int=(seats+3)/4, val fine:Int=1,
                   private val rng:Random=Random.Default) {
    init { require(seats in 2..10 && decks in 1..4 && fine in 1..3) }
    private val stock=List(seats) { mutableListOf<Card>() }
    val shown=List(seats) { mutableListOf<Card>() }
    val center=IntArray(decks*4)
    val penalties=IntArray(seats)
    var turn=0
        private set
    var drawn:Card?=null
        private set
    var winner:Int?=null
        private set
    var event="کارت بکش و جای درستش رو پیدا کن"
        private set
    init { pack(decks,rng).forEachIndexed { index,c -> stock[index%seats].add(c) } }
    fun size(i:Int)=stock[i].size+shown[i].size
    private fun recycle(i:Int) {
        if(stock[i].isEmpty() && shown[i].size>1) {
            val face=shown[i].removeLast()
            stock[i].addAll(shown[i].shuffled(rng))
            shown[i].clear()
            shown[i].add(face)
        }
    }
    fun draw() {
        check(winner==null && drawn==null)
        recycle(turn)
        drawn=if(stock[turn].isEmpty()) shown[turn].removeLast() else stock[turn].removeLast()
        event=drawn!!.persianName
    }
    private fun Card.value()=if(rank==Rank.ACE) 1 else rank.order
    // Negative destinations identify the matching suit stack on the table.
    fun destinations():List<Int> {
        val c=checkNotNull(drawn)
        val middle=center.indices.filter { it%4==c.suit.ordinal && center[it]+1==c.value() }
        if(middle.isNotEmpty()) return middle.map { -1-it }
        return shown.indices.filter { it!=turn && shown[it].lastOrNull()?.value()==c.value()-1 }
            .ifEmpty { listOf(turn) }
    }
    fun place(destination:Int) {
        val c=checkNotNull(drawn)
        val allowed=destinations()
        val correct=destination in allowed
        val dest=if(correct) destination else allowed.first()
        if(dest<0) center[-1-dest]++ else shown[dest].add(c)
        drawn=null
        event=c.persianName+if(dest<0) " روی زمین" else " روی دستهٔ نفر ${dest+1}"
        if(!correct) {
            var paid=0
            for(i in stock.indices) if(i!=turn) repeat(fine) {
                recycle(i)
                if(size(i)>1 && stock[i].isNotEmpty()) {
                    stock[turn].add(0,stock[i].removeLast())
                    paid++
                }
            }
            penalties[turn]++
            event="نفر ${turn+1} جریمه شد • $paid کارت بیشتر • "+event
        }
        recycle(turn)
        if(size(turn)==0) winner=turn else turn=(turn+1)%seats
    }
    fun auto() {
        if(drawn==null) draw() else place(destinations().first())
    }
}
