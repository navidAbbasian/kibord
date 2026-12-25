package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.coroutines.channels.Channel
import org.slf4j.LoggerFactory
import java.sql.SQLException
import java.util.UUID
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
        var ratings = emptyMap<GameKind,DoozScore>()
        var invitations = emptyList<Invite>()
        var board: Standings? = null
        var found: Person? = null
        var previous: ArenaState? = null
        var lastChat: Long? = null
        var blocked = emptySet<String>()
        fun person() = user.person(frame = wallet.wearing)
    }

    private data class Ticket(val game: GameKind,val size: Int,val ranked: Boolean,val since: Long,
                              val room: String = "", val host: Boolean = false, val variant: GameVariant = GameVariant.DEFAULT,
                              val goal: Int = game.defaultGoal(size),
                              val teamToken: String = "", val partner: UUID? = null) {
        fun sameQueue(other: Ticket) = game == other.game && size == other.size && ranked == other.ranked && variant == other.variant && goal == other.goal
        fun seconds(t: Long) = ((t - since) / 1000).toInt()
        fun window(t: Long) = minOf(400, 100 + seconds(t) / 5 * 50)
        fun canFill(t: Long) = !game.party && (host || (room.isEmpty() && seconds(t) >= if (game.hasTeams(size,variant)) 60 else 30))
    }

    private class Table(val game: GameKind, val members: List<User?>, var players: List<Person>,
                        val ranked: Boolean, t: Long, val variant: GameVariant, val goal: Int,
                        val fixedTeams: Boolean) {
        val id = UUID.randomUUID()
        val period = season()
        val round = round(game, players.map { it.name }, variant, goal)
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
        var deadline = startsAt + 30_000L
        var botAt = startsAt + 800
        var voteEnd=0L
        var ending: Completed? = null
        var awards: Map<UUID,Award>? = null
        var ended = 0L
        val again = mutableSetOf<Int>()
        val chat = ArrayDeque<Pair<String,String>>()

        fun resume(seat: Int, t: Long) {
            val since = away.remove(seat) ?: return
            grace[seat] = maxOf(0L,grace[seat]-(t-since))
            if (away.isEmpty()) {
                val pause = t - requireNotNull(paused)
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
                    deadline=maxOf(deadline, maxOf(now,startsAt)+turnBudget(misses[seat]))
                }
            }
        }

        fun next(t: Long, previous: Int, key: String, automatic: Boolean = false) {
            seq++
            startsAt = t + round.breakMillis
            val continuing = previous == round.turn && round.winners == null && round.continuesTurn(key)
            lastAuto = previous.takeIf { automatic }
            auto = lastAuto?.takeIf { continuing }
            if (!continuing) deadline = startsAt + turnBudget(misses[round.turn])
            else deadline += round.breakMillis
            botAt = startsAt + 800
        }
    }

    private val log = LoggerFactory.getLogger(ArenaService::class.java)
    private val online = mutableMapOf<UUID,Client>()
    private val pending = linkedMapOf<UUID,Ticket>()
    private val active = mutableMapOf<UUID,Table>()
    private var day = today()
    private val starts = RateLimiter(60,3_600_000,clock)

    private fun load(c: Client) {
        c.contacts = store.contacts(c.user)
        c.blocked = c.contacts.blocked.map { it.username }.toSet()
        c.wallet = store.wallet(c.user)
        c.ratings = store.ratings(c.id)
    }

    internal fun allowed(id: UUID) = store.allowed(id)

    // Serialize the short DB update with lobby actions. Image processing occurs outside the lobby lock.
    @Synchronized internal fun setAvatar(id: UUID, key: String, jpeg: ByteArray?): User? {
        val updated = users.changeAvatar(id,key,jpeg) ?: return null
        online[id]?.user = updated
        fun refresh(p: Person) = if (p.username == updated.username) p.copy(avatar=key) else p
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
        if (table != null) {
            table.reconnect(table.ids.indexOf(c.id),t)
            publish(table,t)
        } else emit(c,t)
        notifyFriends(c,t)
    }

    @Synchronized fun close(c: Client) {
        c.out.close()
        if (!online.remove(c.id,c)) return
        val t = clock()
        cancel(c.id,t)
        active[c.id]?.let { table ->
            advance(table,t)
            val seat = table.ids.indexOf(c.id)
            table.again.remove(seat)
            if (table.ending == null && seat !in table.bots && table.round.winners == null && table.round.competing(seat)) {
                if (table.away.isEmpty()) table.paused = t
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
        if (online[c.id] !== c) return
        val t = clock()
        try {
            val table = active[c.id]
            if (table != null) advance(table,t)
            val ticket = pending[c.id]
            when {
                cmd.op == Op.OPEN -> { c.board = null; c.found = null; emit(c,t) }
                cmd.op == Op.DECLINE -> {
                    c.invitations = c.invitations.filterNot { it.code == cmd.value }
                    emit(c,t)
                }
                cmd.op in listOf(Op.REPORT,Op.BLOCK) -> community(c,cmd,t)
                table != null -> play(c,table,cmd,t)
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
        }
    }

    private fun community(c: Client,cmd: Command,t: Long) {
        val person = users.findByUsername(Validation.normalizeUsername(cmd.target))?.user
        if (person == null || person.id == c.id) {
            c.found = null
            return emit(c,t,"بازیکن پیدا نشد.")
        }
        if (cmd.op == Op.SEARCH) {
            c.found = person.takeUnless { it.isGuest || store.blocked(c.id,it.id) }?.person()
            return emit(c,t,if (c.found == null) "بازیکن پیدا نشد." else null)
        }
        if (cmd.op == Op.REPORT && cmd.id.isNotBlank()) {
            val table = requireNotNull(active[c.id])
            require(cmd.id==table.id.toString() && person.id in table.ids)
        }
        require(cmd.op in listOf(Op.REPORT,Op.BLOCK,Op.UNBLOCK,Op.FRIEND,Op.ACCEPT,Op.REMOVE))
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
        val guest = online.values.find { it.user.username==cmd.target }
            ?: return emit(c,t,"دوستت الان آنلاین نیست.")
        if (!guest.supports(ticket.game,ticket.size,ticket.variant,ticket.goal)) return emit(c,t,"دوستت برای این میز باید بازی رو به‌روز کنه.")
        require(!blocked(c,guest) && guest.id !in active && guest.id !in pending)
        val invitation = Invite(c.user.username,ticket.room,ticket.game,ticket.variant,ticket.size,ticket.goal,c.user.avatar)
        guest.invitations = (guest.invitations + invitation).distinct().takeLast(10)
        emit(guest,t)
        emit(c,t,"دعوت فرستاده شد.")
    }

    private fun code(): String {
        var key: String
        do {
            key = buildString { repeat(6) { append("ABCDEFGHJKLMNPQRSTUVWXYZ".random(shuffle)) } }
        } while (pending.values.any { it.room==key })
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

    private fun start(people: List<Client>,ticket: Ticket,t: Long, seats: List<Client?>? = null) {
        val peopleAt = seats ?: people.shuffled(shuffle).let { humans -> List(ticket.size) { humans.getOrNull(it) } }
        val waited = people.mapNotNull { pending[it.id]?.seconds(t) }.maxOrNull() ?: 0
        log.info("Arena start game={} wait_s={} seats={} robots={}",ticket.game,waited,ticket.size,ticket.size-people.size)
        val players = peopleAt.mapIndexed { i,c -> c?.person() ?: Person("","ربات ${i+1}","ربات") }
        val table = Table(ticket.game,peopleAt.map { it?.user },players,ticket.ranked && ticket.size==people.size,t,ticket.variant,ticket.goal,seats!=null)
        people.forEach {
            pending.remove(it.id)
            active[it.id] = table
            it.board = null
            it.invitations = emptyList()
        }
        clearInvites(ticket.room,t)
        publish(table,t)
        people.forEach { notifyFriends(it,t) }
    }

    private fun play(c: Client,table: Table,cmd: Command,t: Long) {
        val seat = table.ids.indexOf(c.id)
        if (cmd.id!=table.id.toString()) return emit(c,t,"وضعیت بازی تغییر کرده.")
        when {
            cmd.op == Op.QUICK -> {
                require(cmd.value in ArenaWire.phrases)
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
                Op.AGAIN -> {
                    require(canReplay(table))
                    table.again.add(seat)
                    if (table.again.size == table.humans.size)
                        start(table.humans.map { online.getValue(it) },Ticket(table.game,table.players.size,false,t,variant=table.variant,goal=table.goal),t,
                            if (table.fixedTeams) table.ids.map { id -> id?.let { online.getValue(it) } } else null)
                    else publish(table,t)
                }
                else -> emit(c,t)
            }
            table.ending != null -> emit(c,t,"نتیجه در حال ثبت است.")
            table.round.winners != null -> emit(c,t)
            cmd.op == Op.RESIGN && seat !in table.bots && table.round.competing(seat) -> forfeit(table,seat,"تسلیم",t)
            cmd.op == Op.PLAY && (t >= table.startsAt || (table.round is PenaltyRound &&
                cmd.value.startsWith("fine:") && table.round.reviewable && table.startsAt-t<=2000)) && table.auto == null && seat !in table.bots && table.away.isEmpty() && cmd.seq == table.seq+1 -> {
                val fine=table.round as? PenaltyRound
                if(fine!=null && ':' in cmd.value) {
                    // Ballots are keyed by turn. Concurrent voters can share the same play sequence.
                    val voting=fine.voting
                    fine.social(seat,cmd.value,table.bots)
                    if(!voting) {
                        table.startsAt=t
                        table.voteEnd=t+25_000
                    }
                    if(!fine.voting) table.next(t,table.round.turn,"vote")
                    publish(table,t)
                    return
                }
                table.round.act(seat,cmd.value,cmd.target)
                table.misses[seat] = 0
                table.next(t,seat,cmd.value)
                completedTurn(table,t)
            }
            else -> emit(c,t,"نوبت یا شمارهٔ حرکت تغییر کرده.")
        }
    }

    private fun canReplay(table: Table) = table.replaced.isEmpty() && table.humans.all { it in online && active[it] === table }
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
        table.ending = Completed(table.id,table.game,table.members,table.ranked,table.period,winners - table.replaced,quit + table.replaced,reason,today(),table.usedCover,inactive,table.variant)
        save(table,t)
    }

    private fun save(table: Table,t: Long) {
        try {
            val awards = store.settle(requireNotNull(table.ending))
            table.humans.mapNotNull { online[it] }.forEach { load(it) }
            table.awards = awards
            table.ended = t
            publish(table,t)
        } catch (e: SQLException) {
            log.warn("Retrying settlement {}",table.id,e)
            table.humans.mapNotNull { online[it] }.forEach { emit(it,t,"در حال ثبت نتیجه…") }
        }
    }

    @Synchronized fun tick() {
        val t = clock()
        active.values.toSet().forEach { table ->
            advance(table,t)
            if (table.awards!=null && t-table.ended>300_000) {
                table.humans.filter { it !in online }.forEach { active.remove(it,table) }
            } else if (table.ending==null) publish(table,t,true)
        }
        if (day!=today()) {
            online.values.forEach { store.awardSeason(it.user); load(it); emit(it,t) }
            day=today()
        }
        pair(t)
        pending.keys.forEach { emit(online.getValue(it),t,changedOnly=true) }
    }

    private fun advance(table: Table,t: Long) {
        val seat = table.round.turn
        when {
            table.awards!=null -> return
            table.ending!=null -> save(table,t)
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
                table.round.expire()
                table.next(t,seat,"vote")
                publish(table,t)
            }
            table.round is PenaltyRound && table.round.pendingPlacement -> {
                table.round.settle()
                table.botAt=t+800
                completedTurn(table,t)
            }
            seat in table.bots || table.auto == seat -> if (t>=table.botAt) {
                val key = table.round.stepBot(practice = seat in table.bots && table.game.party)
                table.next(t,seat,key,automatic = table.auto == seat)
                completedTurn(table,t)
            }
            table.round is PenaltyRound -> return // Human draws, plays and handoffs are manual.
            t >= table.deadline -> {
                if (++table.misses[seat] >= 3) {
                    finish(table,emptyList(),AFK_REASON,setOf(seat),t,inactive = seat)
                } else {
                    val key = table.round.stepBot()
                    table.next(t,seat,key,automatic = true)
                    completedTurn(table,t)
                }
            }
        }
    }

    private fun publish(table: Table,t: Long,changedOnly: Boolean=false) {
        table.humans.filter { active[it]===table }.forEach { id ->
            online[id]?.let { emit(it,t,changedOnly=changedOnly) }
        }
    }

    private fun emit(c: Client,t: Long,note: String?=null,changedOnly: Boolean=false) {
        val table = active[c.id]
        val wait = pending[c.id]?.let { q ->
            val participants = if (q.room.isNotEmpty()) room(q.room) else pending.filterValues {
                it.room.isEmpty() && it.sameQueue(q)
            }.keys.mapNotNull { online[it] }
            val host = if (q.room.isNotEmpty()) participants.firstOrNull()?.let { pending[it.id] } else null
            QueueView(q.game,q.size,q.ranked,q.seconds(t),participants.size,q.window(t),q.room,q.host,
                q.canFill(t),if (q.room.isNotEmpty()) participants.map { it.user.displayName } else emptyList(), q.variant, q.goal,
                if(q.room.isNotEmpty()) participants.map { it.user.avatar } else emptyList(),
                teamToken=host?.teamToken.orEmpty(),partner=participants.indexOfFirst { it.id == host?.partner })
        }
        val contacts = c.contacts.copy(friends=c.contacts.friends.map { person ->
            val peer = online.values.find { it.user.username==person.username }
            person.copy(status=when {
                peer==null -> "آفلاین"
                peer.id in active -> "در بازی"
                peer.id in pending -> "در صف"
                else -> "آنلاین"
            })
        })
        val ratings = c.ratings.filterKeys { (c.extendedCards || it!=GameKind.KHAJ) && (c.modernCards || !it.traditional) }
        val supported = table == null || c.supports(table.game,table.players.size,table.variant,table.goal)
        val state = ArenaState(c.wallet,ratings,wait,table?.takeIf { supported }?.let { view(c,it,t) },
            c.board,contacts,c.invitations,c.found,if (supported) note else "برای برگشت به میز بازی رو به‌روز کن.",
            extendedCards = c.extendedCards, variantsEnabled = c.variantsEnabled,teamKhaj = c.draftEnabled, manualTeams = true, extraUno = c.extraUno,modernCards=c.modernCards,fineVotes=c.fineVotes)
        if (!changedOnly || state!=c.previous) c.out.trySend(state)
        c.previous=state
    }

    private fun view(c: Client,table: Table,t: Long): GameView {
        val seat=table.ids.indexOf(c.id)
        val missing=table.away.keys.minByOrNull { table.away.getValue(it)+table.grace[it] }
        val deadline=if (missing==null) when {
            table.round is PenaltyRound && table.round.voting -> table.voteEnd
            table.round is PenaltyRound -> t+30_000L
            else -> table.deadline
        } else table.away.getValue(missing)+table.grace[missing]
        val finish=table.awards?.get(c.id)?.let { award ->
            val result=requireNotNull(table.ending)
            val reason = if (result.inactive == null && table.ranked && award.change==null) result.reason+" · سقف بازی با حریف تکراری" else result.reason
            Finish(result.winners,reason,award.change,award.coins,table.again.toList(),canReplay(table),result.inactive)
        }
        val paused=if (finish==null) missing?.let { table.players[it].name } else null
        val players=table.players.mapIndexed { i,p -> if (i in table.replaced) p.copy(name="ربات جایگزین",username="",frame="",avatar="") else p }
        val chat=table.chat.filterNot { it.first in c.blocked }.map { (sender,message) ->
            table.players.first { it.username==sender }.name+" · "+message
        }
        val breakMs = if (table.ending == null) (table.startsAt - (table.paused ?: t)).coerceAtLeast(0).toInt() else 0
        val scene = if (breakMs > 0) table.round.pausedScene(seat,breakMs) else table.round.view(seat)
        return GameView(table.id.toString(),table.game,table.ranked,players,seat,table.round.turn,table.seq,
            if (table.ending==null) ((deadline-t-(if (missing==null) breakMs else 0)+999).coerceAtLeast(0)/1000).toInt() else 0,
            if (paused!=null || breakMs>0 || table.auto!=null || table.ending!=null || seat in table.bots) scene.copy(moves=emptyList()) else scene,
            paused,chat,finish,table.variant,breakMs,table.goal,table.misses[table.round.turn],table.lastAuto)
    }
}
