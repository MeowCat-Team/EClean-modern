package org.meowcat.eclean.sync.backend

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.meowcat.eclean.sync.SyncWire
import java.net.URI
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

internal class SyncEndpoint(val uri: URI, val serverId: String, val token: String, val pollSeconds: Long) {
    val source: SyncSource get() = SyncSource(uri.toString(), serverId)
}

internal data class SyncStartup(val endpoint: SyncEndpoint? = null, val useLocalOnStart: Boolean = false)

internal object SyncSettings {
    @Serializable
    private data class SettingsFile(
        val enabled: Boolean = false,
        val endpoint: String = "",
        @SerialName("server-id") val serverId: String = "",
        @SerialName("token-env") val tokenEnv: String = "ECLEAN_SYNC_TOKEN",
        @SerialName("poll-seconds") val pollSeconds: Long = 30,
        @SerialName("use-local-on-start") val useLocalOnStart: Boolean = false,
    )

    private val yaml = Yaml(configuration = YamlConfiguration(strictMode = true))
    private val variableName = Regex("[A-Za-z_][A-Za-z0-9_]{0,127}")

    fun read(directory: Path, environment: (String) -> String? = System::getenv): SyncStartup {
        val text = readBoundedFile(directory.resolve("sync.yml"), 16 * 1024) ?: return SyncStartup()
        val settings = yaml.decodeFromString(SettingsFile.serializer(), text)
        require(!settings.enabled || !settings.useLocalOnStart)
        if (!settings.enabled) return SyncStartup(useLocalOnStart = settings.useLocalOnStart)

        require(SyncWire.validServerId(settings.serverId) && settings.pollSeconds in 5..3600)
        val endpoint = origin(settings.endpoint)
        require(variableName.matches(settings.tokenEnv))
        val token = environment(settings.tokenEnv) ?: throw MissingSyncToken()
        if (!SyncWire.validToken(token)) throw MissingSyncToken()
        return SyncStartup(SyncEndpoint(endpoint, settings.serverId, token, settings.pollSeconds))
    }

    fun origin(text: String): URI {
        val uri = URI(text)
        require(!uri.isOpaque && uri.host != null && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null)
        require(uri.rawPath == "" || uri.rawPath == "/")
        require(uri.port == -1 || uri.port in 1..65535)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host.lowercase()
        require(scheme == "https" || (scheme == "http" && host in setOf("localhost", "127.0.0.1", "[::1]")))
        // Never let DNS/hosts-file resolution or an HTTP proxy turn a plain-text exception into a remote hop.
        val port = if (scheme == "https" && uri.port == 443 || scheme == "http" && uri.port == 80) -1 else uri.port
        return URI(scheme, null, if (scheme == "http" && host == "localhost") "127.0.0.1" else host, port, null, null, null)
    }
}

internal class MissingSyncToken : IllegalArgumentException()

internal fun readBoundedFile(path: Path, maxBytes: Int): String? {
    val input = try { Files.newInputStream(path) } catch (_: NoSuchFileException) { return null }
    return input.use {
        val bytes = it.readNBytes(maxBytes + 1)
        require(bytes.size <= maxBytes)
        decodeUtf8(bytes)
    }
}

internal fun decodeUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
