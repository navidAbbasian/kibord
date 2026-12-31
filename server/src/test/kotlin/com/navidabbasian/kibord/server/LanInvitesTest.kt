package com.navidabbasian.kibord.server

import org.junit.Assert.*
import org.junit.Test

class LanInvitesTest {
    private val offer="v=0\r\nm=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\na=candidate:1 1 udp 1 pc.local 123 typ host\r\n"

    @Test fun onlyOwnerAndAddressedGuestCanExchangeDescriptions() {
        var time=0L
        val rooms=LanInvites{time}
        val host=rooms.signal(LanSignal("create"))!!
        val code=host.getValue("code")
        val key=host.getValue("token")
        val request=LanSignal("offer",code,sdp=offer)
        assertNull(rooms.signal(request.copy(sdp=offer.replace("typ host","typ relay"))))
        assertNull(rooms.signal(request.copy(sdp=offer.replace("application","video"))))
        val peer=rooms.signal(request)!!
        val id=peer.getValue("id")
        val guest=peer.getValue("token")
        assertNull(rooms.signal(LanSignal("poll",code,guest)))
        assertNull(rooms.signal(LanSignal("close",code,guest)))
        assertEquals(offer,rooms.signal(LanSignal("poll",code,key))?.get("sdp"))
        assertNull(rooms.signal(LanSignal("answer",code,guest,id,offer)))
        assertNotNull(rooms.signal(LanSignal("answer",code,key,id,offer)))
        assertNull(rooms.signal(LanSignal("read",code,key,id)))
        val read=LanSignal("read",code,guest,id)
        assertEquals(offer,rooms.signal(read)?.get("sdp"))
        time=46_000
        assertNull(rooms.signal(read))
        time=121_000
        assertNull(rooms.signal(request))
    }

    @Test fun bridgeIsBoundedAndClosingRoomDisablesInvites(){
        val rooms=LanInvites()
        val host=rooms.signal(LanSignal("create"))!!
        val code=host.getValue("code")
        val join=LanSignal("offer",code,sdp="bridge")
        repeat(24){assertNotNull(rooms.signal(join))}
        assertNull(rooms.signal(join))
        assertNotNull(rooms.signal(LanSignal("close",code,host.getValue("token"))))
        assertNull(rooms.signal(join))
    }
}
