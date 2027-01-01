package org.meowcat.eclean.velocity.transport

import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import org.junit.jupiter.api.io.TempDir
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.velocity.publication.PublicationService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncHttpServerTest {
    @TempDir lateinit var directory: Path
    private val secrets = mapOf("SURVIVAL_TOKEN" to "a".repeat(40), "LOBBY_TOKEN" to "b".repeat(40))

    @Test fun `nonloopback without TLS and duplicate credentials are rejected`() {
        val settings = directory.resolve("settings.yml")
        Files.writeString(settings, "enabled: true\nbind: 0.0.0.0\nbackends: {survival: SURVIVAL_TOKEN}\n")
        assertFailsWith<SyncSettingsException> { SyncHttpSettings.load(settings, secrets::get) }
        Files.writeString(settings, "enabled: true\nbackends: {survival: SURVIVAL_TOKEN, lobby: LOBBY_TOKEN}\n")
        val failure = assertFailsWith<SyncSettingsException> { SyncHttpSettings.load(settings) { "a".repeat(40) } }
        assertFalse(failure.message.orEmpty().contains("a".repeat(40)))
    }

    @Test fun `HTTPS works with a trusted certificate and does not serve plaintext`() {
        val port = ServerSocket(0, 1, InetAddress.ofLiteral("127.0.0.1")).use { it.localPort }
        val settingsPath = directory.resolve("settings.yml")
        val keystore = directory.resolve("test.p12")
        val password = "not-a-production-password"
        val keytool = Path.of(System.getProperty("java.home"), "bin", if (System.getProperty("os.name").startsWith("Windows")) "keytool.exe" else "keytool")
        val keygen = ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "sync", "-storetype", "PKCS12",
            "-keystore", keystore.toString(), "-storepass", password, "-keyalg", "EC", "-dname", "CN=EClean TLS Fixture",
            "-ext", "SAN=IP:127.0.0.1", "-validity", "2", "-noprompt")
            .redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start()
        try {
            assertTrue(keygen.waitFor(25, TimeUnit.SECONDS))
            assertEquals(0, keygen.exitValue())
        } finally { if (keygen.isAlive) keygen.destroyForcibly() }
        Files.writeString(settingsPath, "enabled: true\nport: $port\nbackends: {survival: SURVIVAL_TOKEN}\ntls: {key-store: test.p12, password-env: TEST_TLS_PASSWORD}\n")
        val settings = SyncHttpSettings.load(settingsPath) { name -> if (name == "TEST_TLS_PASSWORD") password else secrets[name] }
        assertTrue(settings.tls)
        val trust = KeyStore.getInstance("PKCS12").apply {
            val fixture = KeyStore.getInstance("PKCS12")
            Files.newInputStream(keystore).use { fixture.load(it, password.toCharArray()) }
            load(null, null)
            setCertificateEntry("fixture", fixture.getCertificate("sync"))
        }
        val managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(trust) }
        val context = SSLContext.getInstance("TLS").apply { init(null, managers.trustManagers, null) }
        val publication = PublicationService(directory, directory.resolve("state.json"), settings.serverIds)
        SyncHttpServer(settings, publication).use { server ->
            server.start()
            HttpClient.newBuilder().sslContext(context).connectTimeout(Duration.ofSeconds(4)).build().use { client ->
                fun request(scheme: String) = HttpRequest.newBuilder(URI.create("$scheme://127.0.0.1:$port${SyncWire.API_ROOT}/servers/survival/config"))
                    .header("Authorization", "Bearer ${secrets.getValue("SURVIVAL_TOKEN")}")
                    .timeout(Duration.ofSeconds(4)).build()
                assertFailsWith<java.io.IOException> { client.send(request("http"), HttpResponse.BodyHandlers.discarding()) }
                val response = client.send(request("https"), HttpResponse.BodyHandlers.ofString())
                assertEquals(200, response.statusCode())
                assertEquals(SyncOfferState.UNPUBLISHED, SyncWire.json.decodeFromString(SyncOffer.serializer(), response.body()).state)
            }
        }
    }

    @Test fun `auth binds requests to enrolled IDs and reports cannot change scope`() {
        val settingsPath = directory.resolve("settings.yml")
        val port = ServerSocket(0, 1, InetAddress.ofLiteral("127.0.0.1")).use { it.localPort }
        Files.writeString(settingsPath, "enabled: true\nport: $port\nbackends: {survival: SURVIVAL_TOKEN, lobby: LOBBY_TOKEN}\n")
        val settings = SyncHttpSettings.load(settingsPath, secrets::get)
        val draft = Files.createDirectories(directory.resolve("draft"))
        Files.writeString(draft.resolve("scope.yml"), "mode: allowlist\nservers: [survival]\n")
        Files.writeString(draft.resolve("default.yml"), "drop: {enabled: false}\nliving: {enabled: false}\nchunkDensity: {enabled: false}\ntrashcan: {enabled: false}\n")
        val publication = PublicationService(draft, directory.resolve("state.json"), settings.serverIds)
        publication.publish(publication.preview().token)
        val publisher = assertNotNull(publication.offer("survival", null).publisherId)
        val replacement = PublicationService(draft, directory.resolve("reconstructed-state.json"), settings.serverIds)
        replacement.publish(replacement.preview().token)
        val replacementPublisher = assertNotNull(replacement.offer("survival", null).publisherId)
        assertNotEquals(publisher, replacementPublisher)
        SyncHttpServer(settings, publication).use { server ->
            server.start()
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build().use { client ->
                fun request(path: String, token: String?, report: String? = null): HttpResponse<String> {
                    val uri = URI.create("http://127.0.0.1:$port${SyncWire.API_ROOT}/servers/$path")
                    val req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                    if (token != null) req.header("Authorization", "Bearer $token")
                    if (report != null) req.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(report))
                    return client.send(req.build(), HttpResponse.BodyHandlers.ofString())
                }
                val survival = secrets.getValue("SURVIVAL_TOKEN")
                val lobby = secrets.getValue("LOBBY_TOKEN")
                assertEquals(401, request("survival/config", null).statusCode())
                assertEquals(401, request("lobby/config", survival).statusCode())
                assertEquals(401, request("other/config", survival).statusCode())
                assertEquals(404, request("%73urvival/config", survival).statusCode())
                assertEquals(400, request("survival/config?revision=1&ignored=2", survival).statusCode())
                assertEquals(400, request("survival/config?revision=1&publisherId=${publisher.uppercase()}", survival).statusCode())
                assertEquals(400, request("survival/config?revision=0&publisherId=$publisher", survival).statusCode())
                fun offer(path: String, token: String) = request(path, token).let {
                    assertEquals(200, it.statusCode())
                    assertEquals("no-store", it.headers().firstValue("Cache-Control").orElse(null))
                    SyncWire.json.decodeFromString(SyncOffer.serializer(), it.body())
                }
                val update = offer("survival/config?revision=0", survival)
                assertEquals(SyncOfferState.UPDATE, update.state)
                assertEquals(publisher, update.publisherId)
                assertEquals(1, update.revision)
                assertEquals(SyncOfferState.UPDATE, offer("survival/config?revision=1", survival).state)
                assertEquals(SyncOfferState.UPDATE, offer("survival/config?revision=1&publisherId=$replacementPublisher", survival).state)
                assertEquals(SyncOfferState.CURRENT, offer("survival/config?revision=1&publisherId=$publisher", survival).state)
                val excluded = offer("lobby/config?revision=0", lobby)
                assertEquals(SyncOfferState.EXCLUDED, excluded.state)
                assertEquals(null, excluded.config)
                assertEquals(publisher, excluded.publisherId)
                val applied = """{"revision":1,"publisherId":"$publisher","outcome":"APPLIED"}"""
                assertEquals(409, request("lobby/report", lobby, applied).statusCode())
                assertEquals(409, request("survival/report", survival, applied.replace(publisher, replacementPublisher)).statusCode())
                assertNull(publication.status().single { it.serverId == "survival" }.appliedRevision)
                assertEquals(400, request("survival/report", survival, """{"revision":1,"outcome":"APPLIED"}""").statusCode())
                assertEquals(400, request("survival/report", survival, "{").statusCode())
                assertEquals(413, request("survival/report", survival, "a".repeat(2049)).statusCode())
                assertEquals(204, request("survival/report", survival, applied).statusCode())
                assertEquals(1, publication.status().single { it.serverId == "survival" }.appliedRevision)
            }
        }
        // Reconstruct the proxy publication at the exact same authenticated URL and colliding revision.
        SyncHttpServer(settings, replacement).use { server ->
            server.start()
            HttpClient.newHttpClient().use { client ->
                fun send(method: String, path: String, body: String? = null): HttpResponse<String> {
                    val uri = URI.create("http://127.0.0.1:$port${SyncWire.API_ROOT}/servers/survival/$path")
                    return client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                        .header("Authorization", "Bearer ${secrets.getValue("SURVIVAL_TOKEN")}")
                        .header("Content-Type", "application/json")
                        .method(method, if (body == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(body))
                        .build(), HttpResponse.BodyHandlers.ofString())
                }
                val response = send("GET", "config?revision=1&publisherId=$publisher")
                assertEquals(200, response.statusCode())
                val offer = SyncWire.decodeOffer(response.body())
                assertEquals(SyncOfferState.UPDATE, offer.state)
                assertEquals(replacementPublisher, offer.publisherId)
                val stale = """{"revision":1,"publisherId":"$publisher","outcome":"APPLIED"}"""
                assertEquals(409, send("POST", "report", stale).statusCode())
                val rejected = """{"revision":1,"publisherId":"$replacementPublisher","outcome":"REJECTED","code":"publisher_changed"}"""
                assertEquals(204, send("POST", "report", rejected).statusCode())
                val pending = replacement.status().single { it.serverId == "survival" }
                assertEquals(SyncOfferState.UPDATE, pending.state)
                assertEquals(SyncOutcome.REJECTED, pending.outcome)
                assertEquals("publisher_changed", pending.code)
                assertNull(pending.appliedRevision)
            }
        }
    }
}
