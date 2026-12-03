package com.navidabbasian.kibord.games.mafia

import com.navidabbasian.kibord.games.mafia.model.MF_MAX_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MF_MIN_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MfPhase
import com.navidabbasian.kibord.games.mafia.model.MfPlayer
import com.navidabbasian.kibord.games.mafia.model.MfRole
import com.navidabbasian.kibord.games.mafia.model.MfSnapshot
import com.navidabbasian.kibord.games.mafia.model.mafiaCountFor
import com.navidabbasian.kibord.games.mafia.net.MfMessage
import com.navidabbasian.kibord.games.mafia.net.decodeMfMessage
import com.navidabbasian.kibord.games.mafia.net.encode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MafiaProtocolTest {
    @Test fun mafiaCountScalesWithPlayers() {
        for (n in MF_MIN_PLAYERS..6) assertEquals(1, mafiaCountFor(n))
        for (n in 7..MF_MAX_PLAYERS) assertEquals(2, mafiaCountFor(n))
    }

    @Test fun stateRoundTrips() {
        val snap = MfSnapshot(
            phase = MfPhase.NIGHT,
            players = listOf(MfPlayer("الف", 0), MfPlayer("ب", 1, alive = false)),
            hostName = "الف",
            roles = mapOf("الف" to MfRole.MAFIA, "ب" to MfRole.DOCTOR),
            nightIndex = 2,
            dayVotes = mapOf("الف" to "ب"),
        )
        val decoded = decodeMfMessage(MfMessage.State(snap).encode()) as MfMessage.State
        assertEquals(snap, decoded.snapshot)
    }

    @Test fun commandsRoundTrip() {
        assertEquals(MfMessage.NightAction("x"), decodeMfMessage(MfMessage.NightAction("x").encode()))
        assertEquals(MfMessage.DayVote("y"), decodeMfMessage(MfMessage.DayVote("y").encode()))
        assertEquals(MfMessage.Hello("z"), decodeMfMessage(MfMessage.Hello("z").encode()))
        assertTrue(decodeMfMessage(MfMessage.Seen.encode()) is MfMessage.Seen)
    }

    @Test fun garbageIsRejected() {
        assertNull(decodeMfMessage("not json"))
        assertNull(decodeMfMessage("""{"t":"nope"}"""))
    }

    @Test fun unknownFieldsAreIgnored() {
        val m = decodeMfMessage("""{"t":"day_vote","target":"q","extra":1}""")
        assertEquals(MfMessage.DayVote("q"), m)
    }
}
