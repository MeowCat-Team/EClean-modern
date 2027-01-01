package org.meowcat.eclean.sync.backend

import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import java.io.ByteArrayOutputStream
import java.net.ProxySelector
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Flow
import java.util.concurrent.TimeUnit

internal class SyncHttp(private val endpoint: SyncEndpoint) {
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NEVER)
        .proxy(ProxySelector.of(null))
        .build()

    fun pull(version: ManagedVersion?): SyncOffer {
        val query = if (version == null) "revision=0" else "revision=${version.revision}&publisherId=${version.publisherId}"
        val response = exchange(request("config?$query").GET().build(), SyncWire.MAX_BODY_BYTES)
        require(response.statusCode() == 200)
        return try { SyncWire.decodeOffer(decodeUtf8(response.body())) }
        catch (_: IllegalArgumentException) { throw InvalidSyncOffer() }
        catch (_: CharacterCodingException) { throw InvalidSyncOffer() }
    }

    fun report(report: SyncReport) {
        val text = SyncWire.json.encodeToString(SyncReport.serializer(), report)
        val response = exchange(request("report").header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(text)).build(), SyncWire.MAX_REPORT_BYTES)
        require(response.statusCode() == 204)
    }

    fun shutdown() = client.shutdownNow()

    private fun request(path: String): HttpRequest.Builder = HttpRequest.newBuilder(
        endpoint.uri.resolve("${SyncWire.API_ROOT}/servers/${endpoint.serverId}/$path"),
    ).timeout(Duration.ofSeconds(8))
        .header("Authorization", "Bearer ${endpoint.token}")
        .header("Accept", "application/json")

    private fun exchange(request: HttpRequest, maxBytes: Int): HttpResponse<ByteArray> {
        val response = client.sendAsync(request) { headers ->
            val length = headers.headers().firstValueAsLong("Content-Length").orElse(-1L)
            BoundedBody(maxBytes, length > maxBytes)
        }
        try {
            // HttpRequest.timeout alone does not bound reading every response body on every JDK.
            return response.get(8, TimeUnit.SECONDS)
        } finally {
            if (!response.isDone) response.cancel(true)
        }
    }

    private class BoundedBody(private val limit: Int, private val advertisedOversize: Boolean) : HttpResponse.BodySubscriber<ByteArray> {
        private val result = CompletableFuture<ByteArray>()
        private val output = ByteArrayOutputStream()
        private val buffer = ByteArray(minOf(8192, limit))
        private lateinit var subscription: Flow.Subscription

        override fun getBody() = result

        override fun onSubscribe(subscription: Flow.Subscription) {
            this.subscription = subscription
            if (advertisedOversize) reject() else subscription.request(1)
        }

        override fun onNext(items: List<ByteBuffer>) {
            for (item in items) {
                if (item.remaining() > limit - output.size()) { reject(); return }
                while (item.hasRemaining()) {
                    val size = minOf(item.remaining(), buffer.size)
                    item.get(buffer, 0, size)
                    output.write(buffer, 0, size)
                }
            }
            subscription.request(1)
        }

        private fun reject() {
            result.completeExceptionally(IllegalArgumentException("body_too_large"))
            subscription.cancel()
        }

        override fun onError(throwable: Throwable) { result.completeExceptionally(throwable) }
        override fun onComplete() { result.complete(output.toByteArray()) }
    }
}

internal class InvalidSyncOffer : IllegalArgumentException("offer_invalid")
