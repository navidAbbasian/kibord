package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.coroutines.channels.Channel
import org.slf4j.LoggerFactory
import java.sql.SQLException
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlin.math.abs

/** Single-process lobby. Commands and timer events are ordered before snapshots leave the server. */
class ArenaService internal constructor(
    private val store: ArenaStore,
    private val users: UserRepository,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    class Client(user: User, val extendedCards: Boolean = true, val variantsEnabled: Boolean = true, val draftEnabled: Boolean = true, val extraUno: Boolean = true,val modernCards:Boolean=true,
                 val processId:UUID?=null, val generation:Long=0,val fineVotes:Boolean=true,val web:Boolean=false, val webCardsEnabled:Boolean=false,
                 val webBoardsEnabled:Boolean=false, val webPartyEnabled:Boolean=false) {
        var user = user
            internal set
        fun supports(game: GameKind, size: Int, variant: GameVariant, goal: Int) =
            (!web || game==GameKind.DOOZ || (webCardsEnabled && game in webCards) ||
                (webBoardsEnabled && game in webBoards) || (webPartyEnabled && game.party)) && variant.fits(size) && (fineVotes || game!=GameKind.JARIME) && (modernCards || (!game.traditional && !variant.advanced)) &&
            (draftEnabled || (game != GameKind.HOKM || size == 4) && (game != GameKind.KHAJ || size == 2)) &&
                (extraUno || !variant.needsNewUnoRules) &&
                (extendedCards || !game.requiresExtendedCards(size)) &&
                (variantsEnabled || (variant == GameVariant.DEFAULT && goal == game.defaultGoal(size)))
        val id get() = user.id
        val out = Channel<ArenaState>(Channel.CONFLATED)
        var contacts = Contacts()
        var wallet = Wallet()
        internal var cup:Cup?=null
        var stamp=0L
        var watching:UUID?=null
        var acceptsUntil=0L
        var readyUntil=0L
        var ratings = emptyMap<GameKind,DoozScore>()
        var invitations = emptyList<Invite>()
        var board: Standings? = null
        var found: Person? = null
        var previous: ArenaState? = null
        var lastChat: Long? = null
        var blocked = emptySet<String>()
        fun extras() = listOfNotNull(ArenaWire.extras[wallet.clap],ArenaWire.extras[wallet.deco])
        fun person() = user.person(frame = wallet.wearing).copy(felt=wallet.felt,back=wallet.back,trim=wallet.trim,avatar=wallet.rare.ifBlank { user.avatar },winx=wallet.winx)
    }

    private data class Ticket(val game: GameKind,val size: Int,val ranked: Boolean,val since: Long,
                              val room: String = "", val host: Boolean = false, val variant: GameVariant = GameVariant.DEFAULT,
                              val goal: Int = game.defaultGoal(size),
                              val teamToken: String = "", val partner: UUID? = null, val listed:Boolean=false,val turnSeconds:Int=30) {
        val qr by lazy { if(room.isEmpty())emptyList() else inviteCode(room) }
        fun sameQueue(other: Ticket) = game == other.game && size == other.size && ranked == other.ranked && variant == other.variant && goal == other.goal
        fun seconds(t: Long) = ((t - since) / 1000).toInt()
        fun window(t: Long) = minOf(400, 100 + seconds(t) / 5 * 50)
        fun canFill(t: Long) = !game.party && (host || (room.isEmpty() && seconds(t) >= if (game.hasTeams(size,variant)) 60 else 30))
    }

    private class Table(val game: GameKind, val members: List<User?>, var players: List<Person>,
                        val ranked: Boolean, t: Long, val variant: GameVariant, val goal: Int,
                        val fixedTeams: Boolean,val id:UUID=UUID.randomUUID(),record:TableRecord?=null,val friendsOnly:Boolean=record?.friendsOnly ?: false, val turnSeconds:Int=record?.turnSeconds ?: 30, val cupId:UUID?=record?.cupId?.let(UUID::fromString)) {
        var hold=t+(record?.hold ?: 0L)
        var proposal=record?.proposal.orEmpty()
        var expires=t+(record?.expires ?: 0L)
        val spectatorsAllowed=mutableSetOf<Int>()
        var pauseUsed=record?.pauseUsed ?: false
        val votes=record?.votes.orEmpty().toMutableSet()
        fun clearProposal(){ votes.clear();proposal="" }
        fun shift(ms:Long){deadline+=ms;startsAt+=ms;botAt+=ms;voteEnd+=ms}
        fun controls(seat:Int,t:Long):Map<String,String> {
            if(!friendsOnly || ending!=null || round.winners!=null || away.isNotEmpty())return emptyMap()
            if(seat in replaced)return mapOf("return" to "پس گرفتن صندلی")
            if(hold>t)return mapOf("resume" to "ادامهٔ بازی")
            if(proposal.isNotEmpty() && expires>t){
                val label=if(proposal=="pause")"مکث" else "ربات برای "+players[proposal.toInt()].name
                return buildMap {
                    if(seat !in votes)put("yes","موافق • $label")
                    put("no","لغو • $label")
                }
            }
            return buildMap {
                if(!game.party)put("spectate",if(seat in spectatorsAllowed)"بستن تماشا" else "اجازهٔ تماشای دوستان • ${spectatorsAllowed.size}/${humans.size}")
                if(!pauseUsed)put("pause","درخواست مکث یک دقیقه‌ای")
                if(!game.party && humans.size-replaced.size>1)put("cover","درخواست ربات جایگزین")
            }
        }
        fun control(seat:Int,key:String,t:Long){
            require(key in controls(seat,t))
            when(key){
                "resume" -> {shift(t-hold);hold=t}
                "return" -> reconnect(seat,t)
                "spectate" -> if(!spectatorsAllowed.add(seat)){spectatorsAllowed.remove(seat)} else Unit
                "no" -> clearProposal()
                else -> {
                    if(key!="yes"){
                        clearProposal()
                        proposal=if(key=="cover")seat.toString() else key
                        expires=t+20000
                    }
                    votes.add(seat)
                    if(votes.size==humans.size-replaced.size){
                        if(proposal=="pause"){
                            pauseUsed=true
                            hold=t+60000
                            shift(60000)
                        }else{
                            val owner=proposal.toInt()
                            bots.add(owner);replaced.add(owner);usedCover=true
                            if(round.turn==owner)botAt=maxOf(t+800,startsAt)
                        }
                        clearProposal()
                    }
                }
            }
        }
        val period = record?.period ?: season()
        val history = record?.history ?: RoundHistory()
        val round = history.create(game,players.map { it.name },variant,goal,record!=null)
        var appearanceSeat=record?.appearanceSeat ?: round.turn
        val reactions=listOf("دمت گرم!","چه حرکتی!","یه دست دیگه؟",when(game){
            GameKind.HOKM -> "حکم دست کی بود؟"
            GameKind.SHELEM -> "به تعهد می‌رسیم؟"
            GameKind.KHAJ -> "چه سوری!"
            GameKind.UNO -> "تک‌کارت شدی؟"
            GameKind.HAFT -> "هفت دیگه نه!"
            GameKind.JARIME -> "حواسم به میز هست!"
            GameKind.LUDO -> "شش لازمم!"
            GameKind.BACKGAMMON -> "چه جفتی!"
            GameKind.DOOZ -> "راه رو بستی!"
            GameKind.NAMES -> "استپ!"
            GameKind.MAFIA -> "بهت شک دارم!"
            GameKind.SPY -> "اینجا کجاست؟"
            GameKind.INFILTRATOR -> "چه سرنخ خوبی!"
        })
        var savedAt:Long?=null
        fun act(event:RoundEvent)=history.apply(round,event)
        val ids = members.map { it?.id }
        val humans = ids.filterNotNull()
        val bots = members.indices.filter { members[it] == null }.toMutableSet()
        val grace = LongArray(players.size) { 60_000L }
        val away = mutableMapOf<Int,Long>()
        var paused: Long? = null
        val replaced = mutableSetOf<Int>()
        var usedCover = false
        var seq = 0
        val misses = IntArray(players.size)
        var auto: Int? = null
        var lastAuto: Int? = null
        var startsAt = t + round.breakMillis
        fun budget(seat:Int)=if(misses[seat]==0)turnSeconds*1000L else minOf(turnSeconds*1000L,turnBudget(misses[seat]))
        val bgSeconds=if(turnSeconds==120)120 else 180
        val bgMillis = if(game==GameKind.BACKGAMMON) LongArray(2){record?.bgMillis?.getOrNull(it) ?: bgSeconds*1000L} else null
        var deadline = startsAt + (bgMillis?.get(round.turn) ?: turnSeconds*1000L)
        var botAt = startsAt + 800
        var voteEnd=0L
        var ending: Completed? = null
        var awards: Map<UUID,Award>? = null
        var ended = 0L
        val again = mutableSetOf<Int>()
        var rematch=""
        val chat = ArrayDeque<Pair<String,String>>()

        fun resume(seat: Int, t: Long) {
            val since = away.remove(seat) ?: return
            grace[seat] = maxOf(0L,grace[seat]-(t-since))
            if (away.isEmpty()) {
                val pause = t - requireNotNull(paused)
                hold += pause
                deadline += pause
                startsAt += pause
                botAt += pause
                voteEnd += pause
                paused = null
            }
        }

        fun reconnect(seat:Int,t:Long) {
            if(ending!=null || round.winners!=null) return
            resume(seat,t)
            // Only temporary cover belongs to a returning human. Never claim a bot-only seat.
            if(replaced.remove(seat)) {
                bots.remove(seat)
                if(round.turn==seat && auto==null) {
                    // A bot turn can already be overdue when its owner reconnects.
                    val now=paused ?: t
                    deadline=maxOf(deadline, maxOf(now,startsAt)+budget(seat))
                }
            }
        }

        fun next(t: Long, previous: Int, key: String, automatic: Boolean = false) {
            seq++
            startsAt = t + round.breakMillis
            val continuing = previous == round.turn && round.winners == null && round.continuesTurn(key)
            lastAuto = previous.takeIf { automatic }
            auto = lastAuto?.takeIf { continuing }
            if (bgMillis!=null) {
                bgMillis[previous]=(deadline-t).coerceIn(0L,bgMillis[previous])
                deadline=startsAt+bgMillis[round.turn]
            } else if (!continuing) deadline = startsAt + budget(round.turn)
            else deadline += round.breakMillis
            botAt = startsAt + 800
        }
    }

    private val log = LoggerFactory.getLogger(ArenaService::class.java)
    private val online = mutableMapOf<UUID,Client>()
    private val latestBuild=System.getenv("KIBORD_ANDROID_BUILD")?.toIntOrNull() ?: releaseInfo.getProperty("code").toInt()
    private val notes=(System.getenv("KIBORD_RELEASE_NOTES") ?: "نسخهٔ ${releaseInfo.getProperty("name")} آمادهٔ دریافت است").take(400)
    private val waits=mutableMapOf<String,ArrayDeque<Int>>()
    private fun Ticket.bucket()="$game/$variant/$size/$goal/$ranked"
    private fun Ticket.typicalWait()=if(room.isNotEmpty()) null else waits[bucket()]?.takeIf { it.size>=3 }?.let { it.sorted()[it.size/2] }
    private val pending = linkedMapOf<UUID,Ticket>()
    private val active = mutableMapOf<UUID,Table>()
    private val background = mutableMapOf<UUID,MutableSet<Table>>()
    private fun allTables() = (active.values + background.values.flatten()).toSet()
    private fun hide(id:UUID,table:Table) {
        background.getOrPut(id){linkedSetOf()}.add(table)
        active.remove(id,table)
    }
    private fun unhide(id:UUID,table:Table) {
        background[id]?.let { it.remove(table);if(it.isEmpty())background.remove(id) }
        active[id]=table
    }
    @Synchronized internal fun activity(): Map<String,String> {
        val games = allTables().distinctBy { it.id }.filter { it.ending == null }
        return mapOf(
            "activeTables" to games.size.toString(),
            "playingUsers" to games.sumOf { it.humans.size - it.replaced.size }.toString(),
            "waitingUsers" to pending.size.toString()
        )
    }

    private val parked = linkedMapOf<UUID,Ticket>()
    private var restoreUntil=0L
    private var shuttingDown=false
    private var lastQueue:Map<UUID,Ticket> = emptyMap()

    private fun checkpointQueue(now:Long,force:Boolean=false) {
        if(!force && parked.isEmpty() && lastQueue==pending)return
        val all=parked+pending
        if(!force && all==lastQueue)return
        val entries=all.map { (id,q)-> WaitingRecord(id.toString(),q.game,q.size,q.ranked,now-q.since,
            q.room,q.host,q.variant,q.goal,q.teamToken,q.partner?.toString(),q.listed,q.turnSeconds) }
        store.authoritative {
            if(entries.isEmpty())write("delete from live_queue")
            else write("""insert into live_queue(state) values(?) on conflict(singleton)
                do update set state=excluded.state,updated_at=now()""",Json.encodeToString(entries))
        }
        lastQueue=all
    }

    private fun checkpoint(table:Table,now:Long,force:Boolean=false) {
        if(table.ending!=null || (!force && table.savedAt?.let { now-it<5000 }==true))return
        val t=table.paused ?: now
        val record=TableRecord(table.game,table.ids.map { it?.toString() },table.players,table.ranked,table.variant,
            table.goal,table.fixedTeams,table.period,table.history,table.round.turn,table.seq,table.misses,
            LongArray(table.grace.size) { i->(table.grace[i]-(now-(table.away[i] ?: now))).coerceAtLeast(0) },
            table.replaced,table.usedCover,table.auto,table.lastAuto,table.startsAt-t,table.deadline-t,
            table.botAt-t,table.voteEnd-t,table.chat.toList(),friendsOnly=table.friendsOnly,hold=(table.hold-t).coerceAtLeast(0),
            votes=table.votes,proposal=table.proposal,expires=(table.expires-t).coerceAtLeast(0),pauseUsed=table.pauseUsed,cupId=table.cupId?.toString(),turnSeconds=table.turnSeconds,appearanceSeat=table.appearanceSeat,bgMillis=table.bgMillis?.toList().orEmpty())
        store.authoritative {
            write("""insert into live_arena(id,state) values(?,?)
                on conflict(id) do update set state=excluded.state,updated_at=now()""",table.id,Json.encodeToString(record))
        }
        table.savedAt=now
    }

    @Synchronized internal fun shutdown() {
        if (shuttingDown) return
        shuttingDown=true
        val t=clock()
        allTables().forEach { checkpoint(it,t,true) }
        checkpointQueue(t,true)
    }

    @Synchronized internal fun restore() {
        check(active.isEmpty() && pending.isEmpty() && online.isEmpty())
        val t=clock()
        val (tables,queue)=store.authoritative {
            write("delete from live_arena where updated_at<now()-interval '6 hours' or id in(select id from arena_matches)")
            write("delete from live_queue where updated_at<now()-interval '10 minutes'")
            rows("select id,state from live_arena") { it.getObject(1,UUID::class.java) to it.getString(2) } to
                rows("select state from live_queue") { it.getString(1) }.singleOrNull()
        }
        for((id,raw) in tables) {
            val r=Json.decodeFromString<TableRecord>(raw)
            check(r.schema==1)
            val members=r.members.map { key -> key?.let { users.findById(UUID.fromString(it)) } }
            if(members.filterNotNull().size!=r.members.filterNotNull().size) {
                store.authoritative { write("delete from live_arena where id=?",id) }
                continue
            }
            val table=Table(r.game,members,r.players,r.ranked,t,r.variant,r.goal,r.fixed,id,r)
            check(table.round.turn==r.turn)
            table.seq=r.seq
            r.misses.copyInto(table.misses)
            r.grace.copyInto(table.grace)
            table.replaced.addAll(r.replaced)
            table.bots.addAll(r.replaced)
            table.usedCover=r.covered
            table.auto=r.auto
            table.lastAuto=r.lastAuto
            table.startsAt=t+r.start
            table.deadline=if(table.bgMillis!=null && r.bgMillis.isEmpty()) table.startsAt+table.bgSeconds*1000L else t+r.deadline
            table.botAt=t+r.bot
            table.voteEnd=t+r.vote
            table.chat.addAll(r.chat)
            for(seat in members.indices) {
                if(seat !in table.bots && table.round.winners==null && table.round.competing(seat)) {
                    table.away[seat]=t
                    table.paused=t
                }
            }
            table.humans.forEach { id ->
                val prior=active[id]
                if(prior!=null)hide(id,prior)
                active[id]=table
            }
        }
        restoreUntil=t+60000
        if(queue!=null)for(q in Json.decodeFromString<List<WaitingRecord>>(queue)) {
            val id=UUID.fromString(q.id)
            if(id !in active)parked[id]=Ticket(q.game,q.size,q.ranked,t-q.elapsed,q.room,q.host,q.variant,
                q.goal,q.token,q.partner?.let(UUID::fromString),q.listed,q.turnSeconds)
        }
        checkpointQueue(t,true)
    }

    private fun restoreQueue(c:Client,t:Long) {
        val q=parked[c.id] ?: return
        if(t>=restoreUntil || !c.supports(q.game,q.size,q.variant,q.goal)) {parked.remove(c.id);return}
        if(q.room.isNotEmpty() && !q.host && pending.values.none { it.host && it.room==q.room })return
        if(q.room.isNotEmpty()){
            val people=room(q.room)
            if(people.size>=q.size || people.any { blocked(c,it) }){parked.remove(c.id);return}
        }
        pending[c.id]=parked.remove(c.id)!!
        if(q.host) {
            parked.filterValues { it.room==q.room }.keys.toList().forEach { id ->
                online[id]?.let { if(!blocked(c,it))restoreQueue(it,t) }
            }
        }
        if(q.room.isNotEmpty()) room(q.room).forEach { emit(it,t) }
    }

    private var day = today()
    private var nextRefresh=Long.MIN_VALUE
    private var rollout=emptyMap<String,Int>()
    private fun enabled(feature:String,id:UUID)=
        rollout.allows(feature,id)

    private fun refreshSettings(t:Long){
        if(t<nextRefresh)return
        rollout=store.ds.connection.use { c ->
            c.readRollout()
        }
        nextRefresh=t+15000
    }
    private val starts = RateLimiter(60,3_600_000,clock)

    private fun load(c: Client) {
        c.contacts = store.contacts(c.user)
        c.blocked = c.contacts.blocked.map { it.username }.toSet()
        c.wallet = store.wallet(c.user)
        c.cup=store.cup(c.id)
        c.ratings = store.ratings(c.id)
    }

    internal fun allowed(id: UUID) = store.allowed(id)

    // Serialize the short DB update with lobby actions. Image processing occurs outside the lobby lock.
    @Synchronized internal fun setAvatar(id: UUID, key: String, jpeg: ByteArray?): User? {
        val updated = users.changeAvatar(id,key,jpeg) ?: return null
        online[id]?.user = updated
        fun refresh(p: Person) = if (p.username == updated.username) p.copy(avatar=online[id]?.person()?.avatar ?: key) else p
        active[id]?.let { table -> table.players = table.players.map(::refresh) }
        val now = clock()
        for (c in online.values) {
            val contacts = c.contacts
            val next = contacts.copy(friends=contacts.friends.map(::refresh),requests=contacts.requests.map(::refresh))
            val invitations = c.invitations.map { if(it.host==updated.username) it.copy(avatar=key) else it }
            val found = c.found?.let(::refresh)
            val affected = next != contacts || c.invitations != invitations || found != c.found ||
                active[c.id]?.ids?.contains(id) == true || pending[id]?.room?.let { it.isNotEmpty() && pending[c.id]?.room==it } == true
            if (affected) {
                c.contacts = next
                c.invitations = invitations
                c.found = found
                emit(c,now,changedOnly=true)
            }
        }
        return updated
    }

    @Synchronized fun open(c: Client) {
        if (shuttingDown) {
            c.out.close()
            return
        }
        if (!store.allowed(c.id)) {
            c.out.trySend(ArenaState(note="حساب در دسترس نیست.",terminal=true))
            return
        }
        val current=online[c.id]
        val table = active[c.id]
        val stale = current!=null && c.processId!=null && c.processId==current.processId &&
            c.generation<=current.generation
        if(stale || (table!=null && !c.supports(table.game,table.players.size,table.variant,table.goal))) {
            val message=if(stale) "اتصال تازه‌تری برای حساب فعاله." else "برای برگشت به میز بازی رو به‌روز کن."
            c.out.trySend(ArenaState(note=message,terminal=true))
            c.out.close()
            return
        }
        val t = clock()
        if (table != null) advance(table,t)
        refreshSettings(t)
        store.awardSeason(c.user)
        load(c)
        online.put(c.id,c)?.let { previous ->
            c.invitations = previous.invitations.filter { c.supports(it.game,it.size,it.variant,it.goal) }
            val waiting=pending[c.id]
            if(waiting!=null && !c.supports(waiting.game,waiting.size,waiting.variant,waiting.goal)) cancel(c.id,t)
            val sameApp=c.processId!=null && c.processId==previous.processId
            previous.out.trySend(ArenaState(note=if(sameApp) "اتصال تازه‌تری برای حساب فعاله." else "حساب روی دستگاه دیگه باز شد.",terminal=true))
            previous.out.close()
        }
        background[c.id]?.toList()?.forEach { bg ->
            advance(bg,t)
            bg.reconnect(bg.ids.indexOf(c.id),t)
            publish(bg,t)
        }
        if(table==null)restoreQueue(c,t)
        if (table != null) {
            table.reconnect(table.ids.indexOf(c.id),t)
            publish(table,t)
        } else emit(c,t)
        notifyFriends(c,t)
    }

    @Synchronized fun close(c: Client) {
        c.out.close()
        if (!online.remove(c.id,c) || shuttingDown) return
        val t = clock()
        cancel(c.id,t)
        checkpointQueue(t)
        (listOfNotNull(active[c.id])+background[c.id].orEmpty()).forEach { table ->
            advance(table,t)
            val seat = table.ids.indexOf(c.id)
            table.again.remove(seat)
            if (table.bgMillis == null && table.ending == null && seat !in table.bots && table.round.winners == null && table.round.competing(seat)) {
                if (table.away.isEmpty()) table.paused = t
                table.clearProposal()
                table.away[seat] = t
            }
            publish(table,t)
        }
        notifyFriends(c,t)
    }

    private fun notifyFriends(c: Client,t: Long) {
        val names = c.contacts.friends.map { it.username }.toSet()
        online.values.filter { it.user.username in names }.forEach { emit(it,t,changedOnly=true) }
    }

    @Synchronized fun command(c: Client, cmd: Command) {
        if (online[c.id] !== c || shuttingDown) return
        c.stamp=cmd.stamp
        val t = clock()
        if(cmd.op in listOf(Op.HOST,Op.JOIN,Op.QUEUE,Op.CANCEL))parked.remove(c.id)
        try {
            val table = active[c.id]
            if (table != null) advance(table,t)
            val ticket = pending[c.id]
            if(cmd.op in listOf(Op.QUEUE,Op.HOST,Op.JOIN,Op.CUP))c.watching=null
            if((cmd.op==Op.BUY && !enabled("shop",c.id)) ||
               (cmd.op==Op.HOST && cmd.listed && !enabled("public_rooms",c.id)) ||
               (cmd.op==Op.CONTROL && cmd.value in listOf("pause","cover") && !enabled("controls",c.id)))
                return emit(c,t,"این گزینه فعلاً غیرفعاله.")
            when {
                cmd.op==Op.CONTROL && cmd.value=="minimize" && table!=null -> {
                    require(cmd.id==table.id.toString() && table.ending==null && table.cupId==null)
                    require(background[c.id].orEmpty().size<3)
                    hide(c.id,table)
                    c.board=null
                    emit(c,t)
                }
                cmd.op==Op.CONTROL && cmd.value=="reopen" -> {
                    val target=background[c.id].orEmpty().first { it.id.toString()==cmd.id }
                    require(ticket==null && c.supports(target.game,target.players.size,target.variant,target.goal))
                    if(table!=null){
                        require(table.cupId==null && table.ending==null)
                        hide(c.id,table)
                    }
                    c.watching=null
                    c.board=null
                    unhide(c.id,target)
                    advance(target,t)
                    emit(c,t)
                }
                cmd.op == Op.OPEN -> { c.board = null; c.found = null; emit(c,t) }
                cmd.op==Op.WATCH && table==null && ticket==null -> {
                    c.watching=if(cmd.target.isBlank())null else requireNotNull(watchable(c)[cmd.target]).id
                    emit(c,t)
                }
                cmd.op==Op.PRIVACY -> {
                    require(cmd.value in listOf("hide","show"))
                    store.ds.tx { write("update users set hidden_presence=? where id=?",cmd.value=="hide",c.id) }
                    c.contacts=store.contacts(c.user)
                    emit(c,t);notifyFriends(c,t)
                }
                cmd.op == Op.DECLINE -> {
                    c.invitations = c.invitations.filterNot { it.code == cmd.value }
                    emit(c,t)
                }
                cmd.op in listOf(Op.REPORT,Op.BLOCK) -> community(c,cmd,t)
                table != null -> play(c,table,cmd,t)
                cmd.op==Op.CUP && ticket==null -> cupCommand(c,cmd.value,t)
                cmd.op == Op.CANCEL -> { cancel(c.id,t); emit(c,t); notifyFriends(c,t) }
                cmd.op == Op.INVITE && ticket?.host == true -> invite(c,ticket,cmd,t)
                ticket?.host == true && ticket.teamToken.isNotEmpty() && cmd.op in listOf(Op.PARTNER, Op.FILL) -> {
                    if (cmd.id != ticket.teamToken) return emit(c,t,"ترکیب میز تغییر کرد. دوباره بررسی کن.")
                    val people = room(ticket.room)
                    if (cmd.op == Op.PARTNER) {
                        require(cmd.seq in 1 until people.size || (cmd.seq == -1 && people.size < 4))
                        pending[c.id] = ticket.copy(partner=people.getOrNull(cmd.seq)?.id,teamToken=UUID.randomUUID().toString())
                        people.forEach { emit(it,t) }
                    } else {
                        val partner = people.firstOrNull { it.id == ticket.partner }
                        val opponents = people.filter { it != c && it != partner }
                        require(opponents.size <= 2)
                        start(people,ticket,t,listOf(c,opponents.getOrNull(0),partner,opponents.getOrNull(1)))
                    }
                }
                cmd.op == Op.FILL && ticket != null && ticket.canFill(t) -> {
                    val people = if (ticket.host) room(ticket.room) else listOf(c)
                    start(people,ticket.copy(ranked=false),t)
                }
                ticket != null -> emit(c,t,"اول از صف خارج شو.")
                cmd.op == Op.QUEUE || cmd.op == Op.HOST -> {
                    if (!c.draftEnabled && cmd.game == GameKind.HOKM && cmd.size in 2..3)
                        return emit(c,t,"برای انتخاب کارت‌های حکم بازی رو به‌روز کن.")
                    require(cmd.size in cmd.game.sizes && cmd.variant in cmd.game.variants && cmd.goal in cmd.game.goals(cmd.size) &&
                        c.supports(cmd.game,cmd.size,cmd.variant,cmd.goal))
                    val host = cmd.op == Op.HOST
                    require(!cmd.ranked || (!c.user.isGuest && !cmd.game.party && !host))
                    if (!starts.allow(c.id.toString())) return emit(c,t,"کمی بعد بازی تازه بساز.")
                    val ticketNew = Ticket(cmd.game,cmd.size,cmd.ranked,t,if (host) code() else "",host,cmd.variant,cmd.goal,
                        turnSeconds=if(cmd.game==GameKind.BACKGAMMON) (if(host && cmd.turnSeconds==120)120 else 180) else if(host && cmd.game!=GameKind.JARIME && cmd.turnSeconds in listOf(15,30,45,60))cmd.turnSeconds else 30,
                        listed=host && cmd.listed && cmd.value!="bots",
                        teamToken=if (host && cmd.game.hasTeams(cmd.size,cmd.variant) && cmd.value=="teams") UUID.randomUUID().toString() else "")
                    c.board = null
                    if (host && c.web && cmd.value=="bots") {
                        // Start privately, without exposing a joinable room or entering matchmaking.
                        start(listOf(c),ticketNew,t)
                        return
                    }
                    pending[c.id] = ticketNew
                    notifyFriends(c,t)
                    if (!host) pair(t)
                    if (c.id in pending) emit(c,t)
                }
                cmd.op == Op.JOIN -> {
                    val code = cmd.value.trim().uppercase()
                    val host = pending.values.find { it.host && it.room == code }
                        ?: return emit(c,t,"اتاق پیدا نشد یا بازی شروع شده.")
                    if (!c.supports(host.game,host.size,host.variant,host.goal)) return emit(c,t,"برای این میز بازی رو به‌روز کن.")
                    val players = room(code)
                    require(players.none { blocked(c,it) } && players.size < host.size)
                    c.board = null
                    c.invitations = c.invitations.filterNot { it.code == code }
                    pending[c.id] = host.copy(host=false,since=t,teamToken="",partner=null)
                    if (host.teamToken.isNotEmpty()) {
                        val partner = host.partner ?: c.id.takeIf { players.size == 1 || players.size == 3 }
                        pending[players.first().id] = host.copy(partner=partner,teamToken=UUID.randomUUID().toString())
                    }
                    notifyFriends(c,t)
                    if (players.size+1 == host.size && host.teamToken.isEmpty()) start(players+c,host,t)
                    else (players+c).forEach { emit(it,t) }
                }
                cmd.op == Op.RANK -> { c.board = store.ranking(c.user,cmd); emit(c,t) }
                cmd.op in listOf(Op.BUY,Op.DAILY,Op.WEAR) -> {
                    store.shop(c.user,cmd.op,cmd.value)
                    c.wallet = store.wallet(c.user)
                    notifyFriends(c,t)
                    emit(c,t,"انجام شد.")
                }
                cmd.op == Op.DELETE -> {
                    if (!c.user.isGuest) {
                        val record = users.findByUsername(c.user.username)
                        require(record?.user?.id == c.id && PasswordHasher.verify(cmd.value,requireNotNull(record.passwordHash)))
                    }
                    store.erase(c.user)
                    c.out.trySend(ArenaState(note="deleted",terminal=true))
                    online.remove(c.id)
                    c.cup?.let { deleted ->
                        online.values.filter { it.cup?.id == deleted.id }.forEach { member ->
                            member.cup = null
                            member.readyUntil = 0
                            emit(member,t,"جام به دلیل حذف حساب یکی از شرکت‌کنندگان بسته شد.")
                        }
                    }
                    online.values.filter { it.contacts.friends.any { f -> f.username == c.user.username } }.forEach {
                        it.contacts=store.contacts(it.user)
                        emit(it,t)
                    }
                }
                else -> community(c,cmd,t)
            }
        } catch (_: IllegalArgumentException) {
            emit(c,t,"درخواست معتبر نیست. اطلاعات و وضعیت بازی رو بررسی کن.")
        } catch (e: SQLException) {
            log.warn("Arena operation failed: {}",cmd.op,e)
            emit(c,t,"سرور مشغوله. دوباره امتحان کن.")
        } finally { checkpointQueue(t) }
    }

    private fun cupOptions(c:Client,t:Long)=buildMap {
        val cup=c.cup
        if(cup==null){
            if(!enabled("cup",c.id))return@buildMap
            put("accept",if(c.acceptsUntil>t)"لغو آمادگی جام" else "آمادگی برای قرعه‌کشی دوستان • ۵ دقیقه")
            if(c.contacts.friends.count { it.grouped } in listOf(3,7,15)){
                put("DOOZ","جام دوز با جمع ثابت")
                put("BACKGAMMON","جام تخته‌نرد با جمع ثابت")
            }
        }else{
            cup.rival(c.user.username)?.let { put("ready",if(c.readyUntil>t)"لغو انتظار برای $it" else "شروع با $it • یک دقیقه انتظار") }
            if(cup.done || c.user.username==cup.names.first())put("end",if(cup.done)"بستن جدول" else "لغو جام برای همه")
        }
    }

    private fun cupCommand(c:Client,key:String,t:Long) {
        require(!c.user.isGuest && key in cupOptions(c,t))
        fun idle(p:Client)=p.id !in active && p.id !in pending && p.id !in parked
        when(key){
            "accept" -> {c.acceptsUntil=if(c.acceptsUntil>t)0 else t+300000;emit(c,t)}
            "end" -> {
                val cup=requireNotNull(c.cup)
                require(allTables().none { it.cupId?.toString()==cup.id && it.ending==null })
                store.ds.tx {
                    if(cup.done)write("delete from cup_players where player=?",c.id)
                    write("delete from cups where id=?"+(if(cup.done)" and not exists(select 1 from cup_players where cup=cups.id)" else ""),UUID.fromString(cup.id))
                }
                online.values.filter { it.cup?.id==cup.id && (!cup.done || it==c) }.forEach {it.cup=null;it.readyUntil=0;emit(it,t)}
            }
            "ready" -> {
                val cup=requireNotNull(c.cup)
                val peer=online.values.find { it.user.username==cup.rival(c.user.username) }
                c.readyUntil=if(c.readyUntil>t)0 else t+60000
                if(peer==null || !idle(peer) || peer.readyUntil<=t || c.readyUntil<=t)return emit(c,t)
                require(!blocked(c,peer) && peer.cup==cup)
                val ticket=Ticket(cup.game,2,false,t)
                require(listOf(c,peer).all { it.supports(ticket.game,2,ticket.variant,ticket.goal) })
                start(listOf(c,peer),ticket,t,cupId=UUID.fromString(cup.id))
            }
            else -> {
                val group=c.contacts.friends.filter { it.grouped }.map { it.username }
                val all=listOf(c)+online.values.filter { it.user.username in group && it.acceptsUntil>t && idle(it) && it.cup==null }
                if(all.size!=group.size+1)return emit(c,t,"همهٔ اعضای جمع ثابت باید در دوستان اعلام آمادگی کنند.")
                require(all.none { a->all.any { b->blocked(a,b) } })
                val cup=store.createCup(GameKind.valueOf(key),all.map { it.user })
                all.forEach { it.acceptsUntil=0;it.cup=cup;emit(it,t,"قرعه‌کشی جام انجام شد.") }
            }
        }
    }

    private fun community(c: Client,cmd: Command,t: Long) {
        val person = users.findByUsername(Validation.normalizeUsername(cmd.target))?.user
        if (person == null || person.id == c.id) {
            c.found = null
            return emit(c,t,"بازیکن پیدا نشد.")
        }
        if (cmd.op == Op.SEARCH) {
            c.found = person.takeUnless { it.isGuest || store.blocked(c.id,it.id) }?.let { player ->
                val look=store.wallet(player)
                player.person(frame=look.wearing).copy(avatar=look.rare.ifBlank { player.avatar }) }
            return emit(c,t,if (c.found == null) "بازیکن پیدا نشد." else null)
        }
        if (cmd.op == Op.REPORT && cmd.id.isNotBlank()) {
            val table = requireNotNull(active[c.id])
            require(cmd.id==table.id.toString() && person.id in table.ids)
        }
        require(cmd.op in listOf(Op.REPORT,Op.BLOCK,Op.UNBLOCK,Op.FRIEND,Op.ACCEPT,Op.REMOVE,Op.GROUP))
        store.community(c.user,person,cmd)
        if (cmd.op == Op.REPORT) return emit(c,t,"گزارش برای بررسی ثبت شد.")
        c.found = null
        listOfNotNull(c,online[person.id]).forEach { peer ->
            peer.contacts = store.contacts(peer.user)
            peer.blocked = peer.contacts.blocked.map { it.username }.toSet()
            peer.invitations = peer.invitations.filter { inv -> peer.contacts.friends.any { it.username == inv.host } }
            emit(peer,t,if (peer == c) "انجام شد." else null)
        }
    }

    private fun blocked(a: Client,b: Client) = a.user.username in b.blocked || b.user.username in a.blocked

    private fun invite(c: Client,ticket: Ticket,cmd: Command,t: Long) {
        require(c.contacts.friends.any { it.username == cmd.target })
        val guest = online.values.find { it.user.username==cmd.target && !it.contacts.hidden }
            ?: return emit(c,t,"دوستت الان آنلاین نیست.")
        if (!guest.supports(ticket.game,ticket.size,ticket.variant,ticket.goal)) return emit(c,t,"دوستت برای این میز باید بازی رو به‌روز کنه.")
        require(!blocked(c,guest) && guest.id !in active && guest.id !in pending)
        val invitation = Invite(c.user.username,ticket.room,ticket.game,ticket.variant,ticket.size,ticket.goal,c.person().avatar)
        guest.invitations = (guest.invitations + invitation).distinct().takeLast(10)
        emit(guest,t)
        emit(c,t,"دعوت فرستاده شد.")
    }

    private fun code(): String {
        var key: String
        do {
            key = buildString { repeat(6) { append("ABCDEFGHJKLMNPQRSTUVWXYZ".random(shuffle)) } }
        } while (pending.values.any { it.room==key } || parked.values.any { it.room==key })
        return key
    }
    private fun room(code: String) = pending.filterValues { it.room == code }.keys.mapNotNull { online[it] }
    private fun clearInvites(code: String,t: Long) {
        if (code.isEmpty()) return
        online.values.filter { c -> c.invitations.any { it.code==code } }.forEach { guest ->
            guest.invitations = guest.invitations.filterNot { it.code==code }
            emit(guest,t)
        }
    }

    private fun cancel(id: UUID,t: Long) {
        val ticket = pending.remove(id) ?: return
        if (ticket.room.isEmpty()) return
        if(ticket.host)parked.entries.removeIf { it.value.room==ticket.room }
        val rest = room(ticket.room)
        if (ticket.host) {
            rest.forEach { pending.remove(it.id); emit(it,t,"میزبان اتاق رو بست."); notifyFriends(it,t) }
            clearInvites(ticket.room,t)
        } else {
            val owner = rest.firstOrNull()?.id
            val host = owner?.let { pending[it] }
            if (owner != null && host != null && host.teamToken.isNotEmpty()) {
                pending[owner] = host.copy(partner=host.partner?.takeUnless { it==id },teamToken=UUID.randomUUID().toString())
            }
            rest.forEach { emit(it,t) }
        }
    }

    private fun pair(t: Long) {
        for ((id,ticket) in pending.toMap()) {
            if (ticket.room.isNotEmpty() || id !in pending) continue
            val first = online.getValue(id)
            fun elo(c: Client) = c.ratings[ticket.game]?.elo ?: 1200
            val players = mutableListOf(first)
            val options = pending.filter { (uid,other) ->
                uid!=id && other.room.isEmpty() && other.sameQueue(ticket)
            }.keys.map { online.getValue(it) }.sortedBy { abs(elo(it)-elo(first)) }
            for (p in options) {
                if (players.any { q -> blocked(p,q) || (ticket.ranked && abs(elo(p)-elo(q)) >
                        minOf(pending.getValue(p.id).window(t),pending.getValue(q.id).window(t))) }) continue
                players += p
                if (players.size==ticket.size) break
            }
            if (players.size == ticket.size) start(players,ticket,t)
            else if (ticket.game.hasTeams(ticket.size,ticket.variant) && ticket.seconds(t)>=60 && players.size>=2 &&
                players.all { pending.getValue(it.id).seconds(t)>=60 }) start(players,ticket.copy(ranked=false),t)
        }
    }

    private fun start(people: List<Client>,ticket: Ticket,t: Long, seats: List<Client?>? = null,cupId:UUID?=null) {
        val peopleAt = seats ?: people.shuffled(shuffle).let { humans -> List(ticket.size) { humans.getOrNull(it) } }
        val waited = people.mapNotNull { pending[it.id]?.seconds(t) }.maxOrNull() ?: 0
        if(ticket.room.isEmpty() && people.size==ticket.size && people.all { pending[it.id]?.room=="" }) {
            val samples=waits.getOrPut(ticket.bucket()){ArrayDeque()}
            samples.addLast(waited)
            if(samples.size>25)samples.removeFirst()
        }
        log.info("Arena start game={} wait_s={} seats={} robots={}",ticket.game,waited,ticket.size,ticket.size-people.size)
        val players = peopleAt.mapIndexed { i,c -> c?.person() ?: Person("","ربات ${i+1}","ربات") }
        val table = Table(ticket.game,peopleAt.map { it?.user },players,ticket.ranked && ticket.size==people.size,t,ticket.variant,ticket.goal,seats!=null,friendsOnly=ticket.room.isNotEmpty() && !ticket.listed && people.size>1,turnSeconds=ticket.turnSeconds,cupId=cupId)
        people.forEach {
            it.readyUntil=0;it.acceptsUntil=0
            pending.remove(it.id)
            active[it.id] = table
            it.board = null
            it.invitations = emptyList()
        }
        clearInvites(ticket.room,t)
        publish(table,t)
        people.forEach { notifyFriends(it,t) }
    }

    private data class NextGame(val game:GameKind,val mode:GameVariant,val goal:Int,val title:String,val partner:Int?=null)
    private fun alternatives(table:Table):Map<String,NextGame> = buildMap {
        val n=table.players.size
        if(!table.friendsOnly || n!=table.humans.size || !canReplay(table))return@buildMap
        val people=table.humans.map { online.getValue(it) }
        if(people.any { a->people.any { b->blocked(a,b) } })return@buildMap
        for(game in GameKind.entries.filter { n in it.sizes }){
            val mode=if(game==table.game)table.variant else GameVariant.DEFAULT
            val goals=if(game==table.game)game.goals(n)-table.goal else listOf(game.defaultGoal(n))
            for(goal in goals)if(people.all { it.supports(game,n,mode,goal) }){
                put("${game.name}-$goal",NextGame(game,mode,goal,game.title+
                    if(game.goals(n).size==1)"" else if(game==GameKind.JARIME)" • بسته $goal" else " • هدف $goal"))
            }
        }
        if(table.game.hasTeams(n,table.variant)){
            for(i in listOf(1,3))put("partner$i",NextGame(table.game,table.variant,table.goal,
                table.game.title+" • "+table.players.first().name+" و "+table.players[i].name,i))
        }
    }

    private fun play(c: Client,table: Table,cmd: Command,t: Long) {
        val seat = table.ids.indexOf(c.id)
        if (cmd.id!=table.id.toString()) return emit(c,t,"وضعیت بازی تغییر کرده.")
        when {
            cmd.op == Op.QUICK -> {
                require(cmd.value in ArenaWire.phrases || cmd.value in table.reactions || cmd.value in c.extras())
                if (c.lastChat?.let { t-it<1500 }==true) return emit(c,t)
                c.lastChat=t
                table.chat.addLast(c.user.username to cmd.value)
                if (table.chat.size>4) table.chat.removeFirst()
                publish(table,t)
            }
            table.awards != null -> when (cmd.op) {
                Op.LEAVE -> {
                    active.remove(c.id)
                    table.again.clear()
                    emit(c,t)
                    publish(table,t)
                    notifyFriends(c,t)
                }
                Op.REMATCH -> {
                    if(cmd.value=="cancel"){
                        table.rematch="";table.again.clear()
                        return publish(table,t)
                    }
                    val next=requireNotNull(alternatives(table)[cmd.value])
                    require(table.rematch.isEmpty() || table.rematch==cmd.value)
                    if(table.rematch.isEmpty())table.again.clear()
                    table.rematch=cmd.value
                    table.again.add(seat)
                    if(table.again.size<table.humans.size)return publish(table,t)
                    val people=table.humans.map { online.getValue(it) }
                    val order=next.partner?.let { i ->
                        val rivals=people.indices.filter { it!=0 && it!=i }
                        listOf(people.first(),people[rivals.first()],people[i],people[rivals.last()])
                    }
                    start(people,Ticket(next.game,people.size,false,t,room=code(),variant=next.mode,
                        goal=next.goal,turnSeconds=if(next.game==table.game)table.turnSeconds else if(next.game==GameKind.BACKGAMMON)180 else 30),t,order)
                }
                Op.AGAIN -> {
                    require(canReplay(table) && table.rematch.isEmpty())
                    table.again.add(seat)
                    if (table.again.size == table.humans.size)
                        start(table.humans.map { online.getValue(it) },Ticket(table.game,table.players.size,false,t,room=if(table.friendsOnly)code() else "",variant=table.variant,goal=table.goal,turnSeconds=table.turnSeconds),t,
                            if (table.fixedTeams) table.ids.map { id -> id?.let { online.getValue(it) } } else null)
                    else publish(table,t)
                }
                else -> emit(c,t)
            }
            table.ending != null -> emit(c,t,"نتیجه در حال ثبت است.")
            table.round.winners != null -> emit(c,t)
            cmd.op==Op.CONTROL -> {
                table.control(seat,cmd.value,t);publish(table,t)
                if(cmd.value=="spectate")table.humans.mapNotNull { online[it] }.forEach { notifyFriends(it,t) }
            }
            table.bgMillis!=null && t>=table.deadline && table.away.isEmpty() && t>=table.hold -> forfeit(table,table.round.turn,"پایان زمان",t)
            cmd.op == Op.RESIGN && seat !in table.bots && table.round.competing(seat) -> forfeit(table,seat,"تسلیم",t)
            cmd.op == Op.PLAY && t>=table.hold && (t >= table.startsAt || (table.round is PenaltyRound &&
                cmd.value.startsWith("fine:") && table.round.reviewable && table.startsAt-t<=2000)) && table.auto == null && seat !in table.bots && table.away.isEmpty() && cmd.seq == table.seq+1 -> {
                val fine=table.round as? PenaltyRound
                if(fine!=null && ':' in cmd.value) {
                    // Ballots are keyed by turn. Concurrent voters can share the same play sequence.
                    val voting=fine.voting
                    table.act(RoundEvent("social",seat,cmd.value,bots=table.bots.toSet()))
                    if(!voting) {
                        table.startsAt=t
                        table.voteEnd=t+25_000
                    }
                    if(!fine.voting) table.next(t,table.round.turn,"vote")
                    publish(table,t)
                    return
                }
                table.act(RoundEvent("move",seat,cmd.value,cmd.target))
                table.misses[seat] = 0
                table.next(t,seat,cmd.value)
                completedTurn(table,t)
            }
            else -> emit(c,t,"نوبت یا شمارهٔ حرکت تغییر کرده.")
        }
    }

    private fun canReplay(table: Table) = table.cupId==null && table.replaced.isEmpty() && table.humans.all { it in online && active[it] === table }
    private fun completedTurn(table: Table,t: Long) {
        val winners = table.round.winners
        if (winners == null || t < table.startsAt) publish(table,t)
        else finish(table,winners,if (winners.isEmpty()) "مساوی" else "پایان بازی",emptySet(),t)
    }

    private fun forfeit(table: Table,seat: Int,reason: String,t: Long) {
        val winners = table.players.indices.filter(table.round::competing).filter { if (table.game.hasTeams(table.players.size,table.variant)) it%2 != seat%2 else it != seat }
        finish(table,winners,reason,setOf(seat),t)
    }

    private fun finish(table: Table,winners: List<Int>,reason: String,quit: Set<Int>,t: Long, inactive: Int? = null) {
        log.info("Arena finish game={} left={} actions={}",table.game,quit.isNotEmpty(),table.seq)
        table.ending = Completed(table.id,table.game,table.members,table.ranked,table.period,winners - table.replaced,quit + table.replaced,reason,today(),table.usedCover,inactive,table.variant,table.cupId)
        save(table,t)
    }

    private fun save(table: Table,t: Long) {
        try {
            val awards = store.settle(requireNotNull(table.ending))
            table.humans.mapNotNull { online[it] }.forEach { load(it) }
            if(table.cupId!=null)online.values.filter { it.cup?.id==table.cupId.toString() && it.id !in table.humans }.forEach {
                it.cup=store.cup(it.id);emit(it,t)
            }
            table.awards = awards
            table.ended = t
            publish(table,t)
        } catch (e: SQLException) {
            log.warn("Retrying settlement {}",table.id,e)
            table.humans.mapNotNull { online[it] }.forEach { emit(it,t,"در حال ثبت نتیجه…") }
        }
    }

    @Synchronized fun tick() {
        if(shuttingDown)return
        refreshSettings(clock())
        val t = clock()
        if(t>=restoreUntil)parked.clear()
        online.values.forEach { c ->
            if(c.readyUntil in 1..t || c.acceptsUntil in 1..t){
                if(c.readyUntil<=t)c.readyUntil=0
                if(c.acceptsUntil<=t)c.acceptsUntil=0
                emit(c,t)
            }
        }
        allTables().forEach { table ->
            advance(table,t)
            if (table.awards!=null && t-table.ended>300_000) {
                table.humans.forEach { id ->
                    if(id !in online)active.remove(id,table)
                    background[id]?.let { if(it.remove(table))online[id]?.let { c->emit(c,t) };if(it.isEmpty())background.remove(id) }
                }
            } else if (table.ending==null) publish(table,t,true)
        }
        if (day!=today()) {
            online.values.forEach { store.awardSeason(it.user); load(it); emit(it,t) }
            day=today()
        }
        pair(t)
        checkpointQueue(t)
        pending.keys.forEach { emit(online.getValue(it),t,changedOnly=true) }
    }

    private fun advance(table: Table,t: Long) {
        val seat = table.round.turn
        when {
            table.awards!=null -> return
            table.ending!=null -> save(table,t)
            table.away.isEmpty() && t<table.hold -> return
            table.round.winners != null -> if (t >= table.startsAt) completedTurn(table,t)
            table.away.isNotEmpty() -> {
                val missing = table.away.keys.minBy { table.away.getValue(it)+table.grace[it] }
                if (t >= table.away.getValue(missing)+table.grace[missing]) {
                    if (!table.ranked && !table.game.party && table.players.size>2 &&
                        table.humans.any { it in online && table.ids.indexOf(it) !in table.bots }) {
                        table.bots += missing
                        table.replaced += missing
                        table.usedCover=true
                        table.resume(missing,t)
                        table.again.clear()
                        publish(table,t)
                    } else forfeit(table,missing,"قطع ارتباط",t)
                }
            }
            t < table.startsAt -> return
            table.round is PenaltyRound && table.round.voting -> if(t>=table.voteEnd) {
                table.act(RoundEvent("expire"))
                table.next(t,seat,"vote")
                publish(table,t)
            }
            table.round is PenaltyRound && table.round.pendingPlacement -> {
                table.act(RoundEvent("settle"))
                table.botAt=t+800
                completedTurn(table,t)
            }
            seat in table.bots || table.auto == seat -> if (t>=table.botAt) {
                val key = table.act(RoundEvent(if(seat in table.bots && table.game.party)"practice" else "bot"))
                table.next(t,seat,key,automatic = table.auto == seat)
                completedTurn(table,t)
            }
            table.round is PenaltyRound -> return // Human draws, plays and handoffs are manual.
            table.bgMillis!=null && t>=table.deadline -> forfeit(table,seat,"پایان زمان",t)
            t >= table.deadline -> {
                if (++table.misses[seat] >= 3) {
                    finish(table,emptyList(),AFK_REASON,setOf(seat),t,inactive = seat)
                } else {
                    val key = table.act(RoundEvent("bot"))
                    table.next(t,seat,key,automatic = true)
                    completedTurn(table,t)
                }
            }
        }
    }

    private fun watchable(c:Client):Map<String,Table>{
        if(c.id in pending || c.id in active || c.id in background)return emptyMap()
        val friends=c.contacts.friends.map { it.username }.toSet()
        return buildMap {
            for(p in online.values){
                if(p.user.username !in friends || p.contacts.hidden)continue
                val game=active[p.id] ?: continue
                if(!game.friendsOnly || game.game.party || game.ending!=null ||
                    game.spectatorsAllowed.size!=game.humans.size)continue
                if(game.humans.any { id -> online[id]?.let { blocked(c,it) || it.contacts.hidden } != false })continue
                if(c.watching!=game.id && online.values.count { it.watching==game.id }>=3)continue
                put(p.user.username,game)
            }
        }
    }

    // Only public, explicitly selected fields reach observers. Never serialize a seat's Scene.
    private fun watchLines(table:Table)=buildList {
        add("تماشای "+table.game.title)
        add(table.players.joinToString(" • "){it.name})
        add("حرکت "+table.seq+" • نوبت "+table.players[table.round.turn].name)
        if(table.game==GameKind.DOOZ)table.round.view(0).dooz?.chunked(3)?.forEach { row ->
            add(row.replace('.','·').toList().joinToString("   "))
        }
    }

    private fun publish(table: Table,t: Long,changedOnly: Boolean=false) {
        if(table.paused==null && t>=table.startsAt && t>=table.hold &&
            (table.round !is PenaltyRound || !table.round.voting))table.appearanceSeat=table.round.turn
        checkpoint(table,t,!changedOnly)
        online.values.filter { it.watching==table.id }.forEach { emit(it,t,changedOnly=true) }
        table.humans.filter { active[it]===table || table in background[it].orEmpty() }.forEach { id ->
            online[id]?.let { emit(it,t,changedOnly=changedOnly) }
        }
    }

    private fun publicTables(c: Client):List<Invite> {
        val listed=pending.values.filter { it.host && it.listed }
        if(listed.isEmpty())return emptyList()
        val byRoom=pending.entries.filter { it.value.listed }.groupBy { it.value.room }
        return listed.asSequence().mapNotNull { ticket ->
            val seats=byRoom[ticket.room].orEmpty()
            if(seats.size>=ticket.size || !c.supports(ticket.game,ticket.size,ticket.variant,ticket.goal))return@mapNotNull null
            val users=seats.mapNotNull { online[it.key] }
            if(users.any { blocked(c,it) })return@mapNotNull null
            val host=users.firstOrNull() ?: return@mapNotNull null
            Invite(host.wallet.wearing+host.user.displayName,ticket.room,ticket.game,ticket.variant,ticket.size,ticket.goal,host.person().avatar)
        }.take(30).toList()
    }

    private fun emit(c: Client,t: Long,note: String?=null,changedOnly: Boolean=false) {
        val table = active[c.id]
        val wait = pending[c.id]?.let { q ->
            val participants = if (q.room.isNotEmpty()) room(q.room) else pending.filterValues {
                it.room.isEmpty() && it.sameQueue(q)
            }.keys.mapNotNull { online[it] }
            val host = if (q.room.isNotEmpty()) participants.firstOrNull()?.let { pending[it.id] } else null
            QueueView(q.game,q.size,q.ranked,q.seconds(t),participants.size,q.window(t),q.room,q.host,
                q.canFill(t),if (q.room.isNotEmpty()) participants.map { it.wallet.wearing + it.user.displayName } else emptyList(), q.variant, q.goal,
                if(q.room.isNotEmpty()) participants.map { it.person().avatar } else emptyList(),
                turnSeconds=q.turnSeconds,qr=q.qr,listed=q.listed,typicalWait=q.typicalWait(),teamToken=host?.teamToken.orEmpty(),partner=participants.indexOfFirst { it.id == host?.partner })
        }
        val contacts = c.contacts.copy(friends=c.contacts.friends.map { person ->
            val peer = online.values.find { it.user.username==person.username }
            person.copy(avatar=peer?.person()?.avatar ?: person.avatar,frame=peer?.wallet?.wearing ?: person.frame,status=when {
                peer==null || peer.contacts.hidden -> "آفلاین"
                peer.id in active -> "در بازی"
                peer.id in pending -> "در صف"
                else -> "آنلاین"
            })
        })
        val options=watchable(c)
        val observing=options.values.find { it.id==c.watching }
        if(observing==null)c.watching=null
        val ratings = c.ratings.filterKeys { (c.extendedCards || it!=GameKind.KHAJ) && (c.modernCards || !it.traditional) }
        val supported = table == null || c.supports(table.game,table.players.size,table.variant,table.goal)
        val state = ArenaState(c.wallet,ratings,wait,table?.takeIf { supported }?.let { view(c,it,t) },
            c.board,contacts,c.invitations,c.found,if (supported) note else "برای برگشت به میز بازی رو به‌روز کن.",
            openGames=background[c.id].orEmpty().associate { bg ->
                val i=bg.ids.indexOf(c.id)
                val label=when {
                    bg.ending!=null -> "نتیجه"
                    bg.away.isNotEmpty() -> "در مکث"
                    bg.round.turn==i -> "نوبت تو"
                    else -> "نوبت حریف"
                }
                val opponent=bg.players.filterIndexed { j,_->j!=i }.joinToString("، "){it.name}
                bg.id.toString() to (bg.game.title+" · "+opponent+" · "+label)
            },
            latestBuild=latestBuild,releaseNotes=notes,echo=c.stamp,watchable=options.keys.toList(),watching=observing?.let { watchLines(it) }.orEmpty(),
            cup=c.cup?.lines().orEmpty(),cupOptions=if(table==null && wait==null && !c.user.isGuest)cupOptions(c,t) else emptyMap(),
            publicTables=if(table==null && wait==null)publicTables(c) else emptyList(),
            extendedCards = c.extendedCards, variantsEnabled = c.variantsEnabled,teamKhaj = c.draftEnabled, manualTeams = true, extraUno = c.extraUno,modernCards=c.modernCards,fineVotes=c.fineVotes)
        if (!changedOnly || state!=c.previous) c.out.trySend(state)
        c.previous=state
    }

    private fun view(c: Client,table: Table,t: Long): GameView {
        val seat=table.ids.indexOf(c.id)
        val missing=table.away.keys.minByOrNull { table.away.getValue(it)+table.grace[it] }
        val holding=missing==null && table.hold>t && table.ending==null
        val deadline=if (missing==null) when {
            holding -> table.hold
            table.round is PenaltyRound && table.round.voting -> table.voteEnd
            table.round is PenaltyRound -> t+30_000L
            else -> table.deadline
        } else table.away.getValue(missing)+table.grace[missing]
        val finish=table.awards?.get(c.id)?.let { award ->
            val result=requireNotNull(table.ending)
            val reason = if (result.inactive == null && table.ranked && award.change==null) result.reason+" · سقف بازی با حریف تکراری" else result.reason
            val balance=c.wallet.coins
            val next=(ArenaWire.frames+ArenaWire.skins).filterKeys { it !in c.wallet.items }.values.minOrNull()
            val source=when {
                c.user.isGuest -> "برای سکه حساب بساز"
                result.inactive!=null -> "پایان به دلیل غیبت"
                seat in result.abandoned -> "ترک بازی"
                award.coins==0 -> "سقف پاداش امروز"
                result.practice -> "تمرین"
                seat in result.winners -> "برد"
                else -> "تکمیل بازی"
            }
            val hint=when {
                next==null || c.user.isGuest -> ""
                next<=balance -> " • امکان خرید داری"
                else -> " • تا خرید بعدی ${next-balance} سکه"
            }
            val receipt="$source • از ${balance-award.coins} به $balance سکه$hint"
            Finish(result.winners,reason,award.change,award.coins,table.again.toList(),canReplay(table),result.inactive,receipt,alternatives(table).mapValues { it.value.title },table.rematch)
        }
        val paused=if(holding)"مکث توافقی" else if (finish==null) missing?.let { table.players[it].name } else null
        val players=table.players.mapIndexed { i,p -> if (i in table.replaced) p.copy(name="ربات جایگزین",username="",frame="",avatar="",felt="",back="",trim="",winx="") else p }
        val chat=table.chat.filterNot { it.first in c.blocked }.map { (sender,message) ->
            table.players.first { it.username==sender }.name+" · "+message
        }
        val breakMs = if (table.ending == null && !holding) (table.startsAt - (table.paused ?: t)).coerceAtLeast(0).toInt() else 0
        val scene = if (breakMs > 0) table.round.pausedScene(seat,breakMs) else table.round.view(seat)
        return GameView(table.id.toString(),table.game,table.ranked,players,seat,table.round.turn,table.seq,
            if (table.ending==null) ((deadline-t-(if (missing==null) breakMs else 0)+999).coerceAtLeast(0)/1000).toInt() else 0,
            if (paused!=null || breakMs>0 || table.auto!=null || table.ending!=null || seat in table.bots) scene.copy(moves=emptyList()) else scene,
            paused,chat,finish,table.variant,breakMs,table.goal,table.misses[table.round.turn],table.lastAuto,table.controls(seat,t).filterKeys { it !in listOf("pause","cover") || enabled("controls",c.id) },holding,if(table.bgMillis!=null)table.bgSeconds else table.turnSeconds,table.appearanceSeat,table.reactions+c.extras(),
            table.bgMillis?.mapIndexed { i,left ->
                val ms=if(i==table.round.turn) (table.deadline-maxOf(table.startsAt,table.paused ?: t)).coerceIn(0L,left) else left
                ((ms+999)/1000).toInt()
            }.orEmpty())
    }
}
