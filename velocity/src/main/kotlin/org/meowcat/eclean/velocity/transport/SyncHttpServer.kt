package org.meowcat.eclean.velocity.transport

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsParameters
import com.sun.net.httpserver.HttpsServer
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.velocity.publication.PublicationService
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Backend-only HTTP endpoints. Velocity command permissions are separate from per-backend credentials. */
class SyncHttpServer(private val settings: SyncHttpSettings, private val publication: PublicationService) : AutoCloseable {
    private val executor = ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, ArrayBlockingQueue(32), { task ->
        Thread(task, "EClean-ConfigSync-Request").apply { isDaemon = true }
    })
    private val deadlines = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "EClean-ConfigSync-Deadline").apply { isDaemon = true }
    }
    private var server: HttpServer? = null
    private var closed = false

    val localAddress: InetSocketAddress? @Synchronized get() = server?.address

    @Synchronized fun start() {
        check(settings.enabled && !closed && server == null) { "Sync listener cannot be started" }
        val context = settings.sslContext
        val started = if (context == null) HttpServer.create(settings.bind, 32) else HttpsServer.create(settings.bind, 32).apply {
            httpsConfigurator = object : HttpsConfigurator(context) {
                override fun configure(params: HttpsParameters) {
                    val profile = sslContext.defaultSSLParameters
                    profile.protocols = profile.protocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                    params.setSSLParameters(profile)
                }
            }
        }
        try {
            started.executor = executor
            started.createContext("${SyncWire.API_ROOT}/servers/", ::handle)
            started.start()
            server = started
        } catch (failure: Exception) {
            started.stop(0)
            throw failure
        }
    }

    private fun handle(exchange: HttpExchange) {
        try {
            exchange.responseHeaders.set("Cache-Control", "no-store")
            exchange.responseHeaders.set("X-Content-Type-Options", "nosniff")
            val path = exchange.requestURI.rawPath.removePrefix("${SyncWire.API_ROOT}/servers/").split('/')
            if (path.size != 2 || !SyncWire.validServerId(path[0]) || path[1] !in setOf("config", "report")) {
                exchange.respond(404)
                return
            }
            val serverId = path[0]
            val authorization = exchange.requestHeaders["Authorization"]?.singleOrNull()
            val token = authorization?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)
            if (token == null || !settings.authenticate(serverId, token)) {
                exchange.responseHeaders.set("WWW-Authenticate", "Bearer")
                exchange.respond(401)
                return
            }
            val config = path[1] == "config"
            val method = if (config) "GET" else "POST"
            if (exchange.requestMethod != method) {
                exchange.responseHeaders.set("Allow", method)
                exchange.respond(405)
                return
            }
            if (config) sendConfig(exchange, serverId) else receiveReport(exchange, serverId)
        } catch (_: IOException) {
            // Client disconnected or timed out; never include its request or token in logs.
        } catch (_: Exception) {
            try { exchange.respond(500) } catch (_: IOException) { }
        } finally {
            exchange.close()
        }
    }

    private fun sendConfig(exchange: HttpExchange, serverId: String) {
        val query = exchange.requestURI.rawQuery?.split('&', limit = 2)
        val revision = query?.first()?.removePrefix("revision=")?.toLongOrNull()
        val publisherId = query?.getOrNull(1)?.removePrefix("publisherId=")
        if (query != null) {
            if (revision == null || revision < 0 || query[0] != "revision=$revision" ||
                publisherId != null && (revision == 0L || !SyncWire.validPublisherId(publisherId) || query[1] != "publisherId=$publisherId")) {
                exchange.respond(400)
                return
            }
        }
        if (exchange.requestHeaders.containsKey("Transfer-Encoding") ||
            exchange.requestHeaders["Content-Length"]?.singleOrNull()?.let { it != "0" } == true) {
            exchange.respond(400)
            return
        }
        val offer = publication.offer(serverId, revision?.takeIf { it > 0L }, publisherId)
        val body = SyncWire.json.encodeToString(SyncOffer.serializer(), offer).toByteArray(Charsets.UTF_8)
        if (body.size > SyncWire.MAX_BODY_BYTES) { exchange.respond(500); return }
        exchange.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(200, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }

    private fun receiveReport(exchange: HttpExchange, serverId: String) {
        if (exchange.requestURI.rawQuery != null) { exchange.respond(400); return }
        val type = exchange.requestHeaders["Content-Type"]?.singleOrNull()?.substringBefore(';')?.trim()
        if (!type.equals("application/json", ignoreCase = true)) { exchange.respond(415); return }
        val length = exchange.requestHeaders["Content-Length"]?.singleOrNull()?.toIntOrNull()
        if (length != null && length > SyncWire.MAX_REPORT_BYTES) { exchange.respond(413); return }
        val timer = deadlines.schedule({ exchange.close() }, 5, TimeUnit.SECONDS)
        val body = try { exchange.requestBody.readNBytes(SyncWire.MAX_REPORT_BYTES + 1) }
            finally { timer.cancel(false) }
        if (body.size > SyncWire.MAX_REPORT_BYTES) { exchange.respond(413); return }
        val report = try { SyncWire.decodeReport(body.decodeToString(throwOnInvalidSequence = true)) }
            catch (_: IllegalArgumentException) { exchange.respond(400); return }
            catch (_: java.nio.charset.CharacterCodingException) { exchange.respond(400); return }
        exchange.respond(if (publication.report(serverId, report)) 204 else 409)
    }

    private fun HttpExchange.respond(status: Int) {
        if (status != 204) responseHeaders.set("Connection", "close")
        sendResponseHeaders(status, -1)
    }

    @Synchronized override fun close() {
        if (closed) return
        closed = true
        server?.stop(0)
        server = null
        deadlines.shutdownNow()
        executor.shutdownNow()
    }
}
