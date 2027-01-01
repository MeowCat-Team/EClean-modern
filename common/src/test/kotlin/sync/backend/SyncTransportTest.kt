package sync.backend

import com.sun.net.httpserver.HttpServer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.sync.backend.MissingSyncToken
import org.meowcat.eclean.sync.backend.ManagedVersion
import org.meowcat.eclean.sync.backend.SyncEndpoint
import org.meowcat.eclean.sync.backend.SyncHttp
import org.meowcat.eclean.sync.backend.SyncSettings
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.*

class SyncTransportTest {
    private val token = "a".repeat(32)
    private val publisher = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"

    @Test fun `settings require explicit activation and read credential by name only`() {
        val directory = Files.createTempDirectory("eclean-sync-settings")
        val config = directory.resolve("sync.yml")
        assertNull(SyncSettings.read(directory) { error("No env access without opt-in") }.endpoint)
        Files.writeString(config, "enabled: false\nuse-local-on-start: true\n")
        assertTrue(SyncSettings.read(directory) { error("No env access during takeover") }.useLocalOnStart)

        fun settings(origin: String, extra: String = "") = Files.writeString(config,
            "enabled: true\nendpoint: '$origin'\nserver-id: survival\ntoken-env: CUSTOM_SYNC_TOKEN\n$extra")

        for (uri in listOf("http://outside.example", "http://127.0.0.1.evil.example", "http://127.0.0.2", "https://user@host", "https://host/api", "https://host?next=x", "https://host#secret")) {
            settings(uri)
            assertFails { SyncSettings.read(directory) { error("Invalid origin must not access env") } }
        }

        settings("http://localhost:8798", "use-local-on-start: true\n")
        assertFailsWith<IllegalArgumentException> { SyncSettings.read(directory) { token } }
        settings("http://localhost:8798")
        assertFailsWith<MissingSyncToken> { SyncSettings.read(directory) { "some invalid secret" } }
        val active = assertNotNull(SyncSettings.read(directory) { key ->
            assertEquals("CUSTOM_SYNC_TOKEN", key)
            token
        }.endpoint)
        assertEquals("http://127.0.0.1:8798", active.uri.toString())
        assertEquals(30L, active.pollSeconds)
        assertFalse(Files.readString(config).contains(token))
        settings("https://example.test:443/")
        assertEquals("https://example.test", SyncSettings.read(directory) { token }.endpoint?.uri.toString())
        settings("http://[::1]:8798")
        assertEquals("http://[::1]:8798", SyncSettings.read(directory) { token }.endpoint?.uri.toString())
    }

    @Test fun `HTTP pulls and reports with auth but never follows redirects or accepts oversized streams`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val configPath = "${SyncWire.API_ROOT}/servers/survival/config"
        val reportPath = "${SyncWire.API_ROOT}/servers/survival/report"
        val seenGet = AtomicReference<Pair<String, String?>>()
        val seenPost = AtomicReference<Triple<String, String?, String>>()
        val unexpected = AtomicInteger()
        server.createContext(configPath) { exchange ->
            exchange.use {
                val query = exchange.requestURI.rawQuery
                seenGet.set(query to exchange.requestHeaders.getFirst("Authorization"))
                when (query) {
                    "revision=9&publisherId=$publisher" -> {
                        val bytes = """{"state":"CURRENT","revision":9,"publisherId":"$publisher"}""".toByteArray()
                        exchange.sendResponseHeaders(200, bytes.size.toLong())
                        exchange.responseBody.write(bytes)
                    }
                    "revision=8&publisherId=$publisher" -> {
                        exchange.responseHeaders.add("Location", "/redirect")
                        exchange.sendResponseHeaders(302, -1)
                    }
                    "revision=7&publisherId=$publisher" -> {
                        exchange.sendResponseHeaders(200, 0) // HTTP chunked: deliberately no Content-Length.
                        try { exchange.responseBody.write(ByteArray(SyncWire.MAX_BODY_BYTES + 1) { 'A'.code.toByte() }) }
                        catch (_: java.io.IOException) { /* Client can abort mid-response. */ }
                    }
                    else -> exchange.sendResponseHeaders(404, -1)
                }
            }
        }
        server.createContext(reportPath) { exchange ->
            exchange.use {
                seenPost.set(Triple(exchange.requestMethod, exchange.requestHeaders.getFirst("Authorization"),
                    exchange.requestBody.readAllBytes().toString(Charsets.UTF_8)))
                exchange.sendResponseHeaders(204, -1)
            }
        }
        server.createContext("/redirect") { exchange ->
            exchange.use { unexpected.incrementAndGet(); exchange.sendResponseHeaders(204, -1) }
        }
        server.start()
        val transport = SyncHttp(SyncEndpoint(URI("http://127.0.0.1:${server.address.port}"), "survival", token, 30))
        try {
            val offer = transport.pull(ManagedVersion(9, publisher))
            assertEquals(SyncOfferState.CURRENT, offer.state)
            assertEquals(publisher, offer.publisherId)
            assertEquals("revision=9&publisherId=$publisher" to "Bearer $token", seenGet.get())
            assertFails { transport.pull(ManagedVersion(8, publisher)) }
            assertEquals(0, unexpected.get())
            val oversized = assertFails { transport.pull(ManagedVersion(7, publisher)) }
            assertTrue(generateSequence(oversized) { it.cause }.any { it.message == "body_too_large" })
            val report = SyncReport(9, publisher, SyncOutcome.APPLIED)
            transport.report(report)
            val (method, auth, body) = seenPost.get()
            assertEquals("POST", method)
            assertEquals("Bearer $token", auth)
            assertEquals(report, SyncWire.decodeReport(body))
        } finally {
            transport.shutdown()
            server.stop(0)
        }
    }
}
