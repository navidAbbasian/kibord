package com.navidabbasian.kibord.core.cards

import kotlin.random.Random

private fun pack(count:Int, rng:Random) = List(count) {
    Suit.entries.flatMap { suit -> Rank.entries.map { Card(suit,it) } }
}.flatten().shuffled(rng).toMutableList()

@kotlinx.serialization.Serializable
class WickedSeven(val seats:Int, @kotlinx.serialization.Transient private val rng:Random=Random.Default) {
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
    var transfer:SevenGift?=null
        private set
    private var giftId=0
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
            transfer=SevenGift(++giftId,turn,target,gift)
            hand.remove(gift)
            hands[target].add(gift)
        }
        else transfer=null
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
            2 -> if(transfer==null) c.persianName else "یک کارت هدیه به نفر ${target+1}"
            else -> c.persianName
        }
        if(hand.isEmpty()) winner=turn
        else turn=(turn+step*when(special) { 8 -> 0; 14 -> 2; else -> 1 }).mod(seats)
    }

    fun draw() {
        require(winner==null && hands[turn].none(::legal))
        transfer=null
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

@kotlinx.serialization.Serializable
class PenaltyTable(val seats:Int, val decks:Int=(seats+3)/4, val fine:Int=1,
                   @kotlinx.serialization.Transient private val rng:Random=Random.Default) {
    init { require(seats in 2..10 && decks in 1..4 && fine in 1..3) }
    private val stock=List(seats) { mutableListOf<Card>() }.also { piles ->
        pack(decks,rng).forEachIndexed { index,c -> piles[index%seats].add(c) }
    }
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
        check(winner==null && drawn==null && !placed && ballot==null)
        recycle(turn)
        drawn=if(stock[turn].isEmpty()) shown[turn].removeLast() else stock[turn].removeLast()
        event=drawn!!.persianName
        animate(drawn,null,1500)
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
    // Each turn remains challengeable until the following player finishes.
    var number=0
        private set
    var previous=-1
        private set
    private var bonus=false
    var placed=false
        private set
    var ballot:FineBallot?=null
        private set
    var challenged=emptyList<Int>()
        private set
    var motion:FineMotion?=null
        private set
    var pauseMs=0
        private set
    val tops=MutableList<Card?>(center.size) { null }
    private fun animate(card:Card?,to:Int?,ms:Int,payers:List<Int> = emptyList(),actor:Int=turn) {
        motion=FineMotion((motion?.id?:0)+1,actor,card,to,ms,payers)
        pauseMs=ms
    }
    fun place(destination:Int) {
        check(ballot==null && !placed)
        val c=checkNotNull(drawn)
        require(destination in -center.size until seats)
        // Do not redirect a mistaken play or infer a penalty from it.
        if(destination<0) {
            val i=-1-destination
            center[i]++
            tops[i]=c
        } else shown[destination].add(c)
        drawn=null
        placed=true
        bonus=destination!=turn
        event=c.persianName+if(destination<0) " روی زمین" else " روی دستهٔ نفر ${destination+1}"
        animate(c,destination,3000)
    }
    fun finishTurn() {
        check(placed && ballot==null && winner==null)
        recycle(turn)
        placed=false
        pauseMs=0
        if(size(turn)==0) winner=turn else {
            previous=turn
            number++
            challenged=challenged.filter { it>=number-1 }
            if(!bonus) turn=(turn+1)%seats
            event=if(bonus) "جایزه • نفر ${turn+1} دوباره کارت بکش" else "نوبت نفر ${turn+1}"
        }
    }
    fun requestFine(by:Int,id:Int,bots:Set<Int> = emptySet()) {
        val target=if(id==number) turn else previous
        require(winner==null && ballot==null && id>=0 && id in number-1..number && id !in challenged)
        val voters=stock.indices.filter { it!=target && it !in bots }
        require(by in voters)
        challenged=challenged+id
        ballot=FineBallot(id,target,by,voters)
        event="رأی‌گیری برای نفر ${target+1}"
        pauseMs=0
    }
    fun vote(by:Int,id:Int,yes:Boolean) {
        val b=requireNotNull(ballot)
        require(b.id==id && by in b.voters && by !in b.yes && by !in b.no)
        val next=if(yes) b.copy(yes=b.yes+by) else b.copy(no=b.no+by)
        ballot=next
        if(next.yes.size>=b.required) {
            ballot=null
            val paid=mutableListOf<Int>()
            for(i in stock.indices) if(i!=b.target) repeat(fine) {
                recycle(i)
                // Never remove a player's last card, including a card in flight.
                if(size(i)>1 && stock[i].isNotEmpty()) {
                    stock[b.target].add(0,stock[i].removeLast())
                    paid+=i
                }
            }
            penalties[b.target]++
            event="جریمهٔ نفر ${b.target+1} تصویب شد • ${paid.size} کارت"
            animate(null,null,2500,paid,b.target)
        } else if(b.voters.size-next.no.size<b.required) reject()
    }
    fun reject() {
        check(ballot!=null)
        ballot=null
        event="جریمه رأی نیاورد"
        animate(null,null,1300)
    }
    fun auto() {
        when {
            placed -> finishTurn()
            drawn==null -> draw()
            else -> place(destinations().first())
        }
    }
}
