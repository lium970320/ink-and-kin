package com.inkandkin.lanchat.data

import com.inkandkin.lanchat.model.MobileServerKind
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors

class ServerIdentityProbeTest {
    private lateinit var server: MockWebServer
    private val mirrai = """{"ok":true,"service":"mirrai","version":"1.0.0"}"""
    private val ink = """{"ok":true,"service":"ink-and-kin","protocolVersion":1}"""
    @Before fun start() { server = MockWebServer(); server.start() }
    @After fun stop() { server.shutdown() }
    private fun probe(timeoutMs: Long = 1000, attempts: Int = 2): ServerIdentityProbe = ServerIdentityProbe(
        OkHttpClient.Builder().callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build(), attempts)
    private fun base() = server.url("/").toString().trimEnd('/')

    @Test fun bothProtocolsAreRecognizedWithoutCredentials() {
        server.enqueue(MockResponse().setBody(mirrai)); server.enqueue(MockResponse().setBody(ink))
        assertEquals(MobileServerKind.MIRRAI, probe().probe(base()).kind)
        assertEquals(MobileServerKind.INK_AND_KIN, probe().probe(base()).kind)
        repeat(2) {
            val request = server.takeRequest()
            assertNull(request.getHeader("Authorization"))
            assertEquals("/api/mobile/ping", request.path)
        }
    }

    @Test fun delayBeyondOldBudgetReproducesFailureAndNewBudgetSucceeds() {
        server.enqueue(MockResponse().setBody(mirrai).setHeadersDelay(2800, TimeUnit.MILLISECONDS))
        assertThrows(IOException::class.java) { probe(2500, 1).probe(base()) }
        server.enqueue(MockResponse().setBody(mirrai).setHeadersDelay(2800, TimeUnit.MILLISECONDS))
        assertEquals(MobileServerKind.MIRRAI, probe(8000).probe(base()).kind)
    }

    @Test fun transientHttpFailureRetriesOnlyProbe() {
        server.enqueue(MockResponse().setResponseCode(503)); server.enqueue(MockResponse().setBody(mirrai))
        assertEquals(MobileServerKind.MIRRAI, probe().probe(base()).kind)
        assertEquals(2, server.requestCount)
    }

    @Test fun timeoutRetriesOnceAndRecovers() {
        server.enqueue(MockResponse().setBody(mirrai).setHeadersDelay(500, TimeUnit.MILLISECONDS))
        server.enqueue(MockResponse().setBody(mirrai))
        assertEquals(MobileServerKind.MIRRAI, probe(150).probe(base()).kind)
        assertEquals(2, server.requestCount)
    }

    @Test fun repeatedFailureStopsAfterTwoRequestsWithStatus() {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(503)) }
        val error = assertThrows(IOException::class.java) { probe().probe(base()) }
        assertTrue(error.message!!.contains("503")); assertEquals(2, server.requestCount)
    }

    @Test fun htmlResponseIsNotAnIdentityAndIsNotRetried() {
        server.enqueue(MockResponse().setBody("<html>转发服务页面</html>"))
        assertThrows(IdentityResponseException::class.java) { probe().probe(base()) }
        assertEquals(1, server.requestCount)
    }

    @Test fun unsupportedProtocolIsNotRetried() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"service":"ink-and-kin","protocolVersion":99}"""))
        assertThrows(IdentityResponseException::class.java) { probe().probe(base()) }
        assertEquals(1, server.requestCount)
    }

    @Test fun redirectsAreRejectedWithoutFollowing() {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/other"))
        assertThrows(IdentityResponseException::class.java) { probe().probe(base()) }
        assertEquals(1, server.requestCount)
    }

    @Test fun explicitlyCanceledProbeDoesNotRetry() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.enqueue(MockResponse().setBody(mirrai))
        val client = OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
        val pool = Executors.newSingleThreadExecutor()
        try {
            val result = pool.submit<IOException> {
                assertThrows(IOException::class.java) { ServerIdentityProbe(client).probe(base()) }
            }
            assertNotNull(server.takeRequest(3, TimeUnit.SECONDS))
            client.dispatcher.cancelAll()
            result.get(3, TimeUnit.SECONDS)
            assertEquals(1, server.requestCount)
        } finally { pool.shutdownNow() }
    }
}
