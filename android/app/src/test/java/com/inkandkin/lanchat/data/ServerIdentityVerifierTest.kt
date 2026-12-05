package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.MobileServerKind
import com.inkandkin.lanchat.model.ServerProbe
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ServerIdentityVerifierTest {
    private fun session(url: String = "http://192.168.1.2:3000", activation: Long = 1L, token: String = "test") =
        MobileSession(url, token, MobileServerKind.MIRRAI, activation)
    private fun result() = ServerProbe(MobileServerKind.MIRRAI, 1)

    @Test fun concurrentRequestsShareOneProbe() {
        val calls = AtomicInteger()
        val verifier = ServerIdentityVerifier({ true }, { calls.incrementAndGet(); Thread.sleep(30); result() })
        val pool = Executors.newFixedThreadPool(8)
        try {
            pool.invokeAll((1..24).map { Callable { verifier.verify(session()) } }).forEach { it.get(3, TimeUnit.SECONDS) }
            assertEquals(1, calls.get())
        } finally { pool.shutdownNow() }
    }

    @Test fun expiryRequiresFreshVerification() {
        var time = 0L
        var calls = 0
        val verifier = ServerIdentityVerifier({ true }, { calls++; result() }, { time }, 100L)
        verifier.verify(session()); time = 99L; verifier.verify(session())
        assertEquals(1, calls)
        time = 100L; verifier.verify(session())
        assertEquals(2, calls)
    }

    @Test fun addressActivationAndTokenChangesDoNotReuseVerification() {
        var calls = 0
        val verifier = ServerIdentityVerifier({ true }, { calls++; result() })
        verifier.verify(session())
        verifier.verify(session(url = "http://192.168.1.3:3000"))
        verifier.verify(session(activation = 2L))
        verifier.verify(session(activation = 2L, token = "new-test"))
        assertEquals(4, calls)
    }

    @Test fun networkChangeInvalidatesVerification() {
        var calls = 0
        val verifier = ServerIdentityVerifier({ true }, { calls++; result() })
        verifier.verify(session()); verifier.invalidate(); verifier.verify(session())
        assertEquals(2, calls)
    }

    @Test fun changedIdentityIsRejectedAndDoesNotKeepOldCache() {
        var time = 0L
        var kind = MobileServerKind.MIRRAI
        val verifier = ServerIdentityVerifier({ true }, { ServerProbe(kind, 1) }, { time }, 100L)
        verifier.verify(session()); time = 101L; kind = MobileServerKind.INK_AND_KIN
        assertThrows(IdentityResponseException::class.java) { verifier.verify(session()) }
        assertThrows(IdentityResponseException::class.java) { verifier.verify(session()) }
    }

    @Test fun unavailableServerDoesNotUseExpiredIdentity() {
        var time = 0L
        var online = true
        val verifier = ServerIdentityVerifier({ true }, { if (!online) throw IOException("离线"); result() }, { time }, 100L)
        verifier.verify(session()); time = 101L; online = false
        assertThrows(IOException::class.java) { verifier.verify(session()) }
        online = true; time += 1_000_000_001L; verifier.verify(session())
    }

    @Test fun sessionSwitchDuringProbeRejectsLateResult() {
        var current = true
        val verifier = ServerIdentityVerifier({ current }, { current = false; result() })
        assertThrows(IOException::class.java) { verifier.verify(session()) }
    }

    @Test fun staleSessionNeverProbes() {
        var calls = 0
        val verifier = ServerIdentityVerifier({ false }, { calls++; result() })
        assertThrows(IOException::class.java) { verifier.verify(session()) }
        assertEquals(0, calls)
    }

    @Test fun networkChangeDuringProbeRejectsLateResult() {
        lateinit var verifier: ServerIdentityVerifier
        verifier = ServerIdentityVerifier({ true }, { verifier.invalidate(); result() })
        assertThrows(IOException::class.java) { verifier.verify(session()) }
    }

    @Test fun concurrentFailureDoesNotCauseProbeStormOrPermitRequests() {
        var calls = 0
        var time = 0L
        val verifier = ServerIdentityVerifier({ true }, { calls++; throw IOException("离线") }, { time })
        repeat(10) { assertThrows(IOException::class.java) { verifier.verify(session()) } }
        assertEquals(1, calls)
        time = 1_000_000_001L
        assertThrows(IOException::class.java) { verifier.verify(session()) }
        assertEquals(2, calls)
    }
}
