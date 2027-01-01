package org.meowcat.eclean.velocity.transport

import org.meowcat.eclean.sync.SyncWire
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.security.MessageDigest
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

class SyncSettingsException(message: String) : IllegalArgumentException(message)

/** Credentials are held separately from the draft, published history and reports. */
class SyncHttpSettings private constructor(
    val enabled: Boolean,
    val bind: InetSocketAddress,
    private val enrolled: Map<String, ByteArray>,
    internal val sslContext: SSLContext?,
) {
    val serverIds: Set<String> = enrolled.keys.toSet()
    val tls: Boolean get() = sslContext != null

    internal fun authenticate(serverId: String, token: String): Boolean {
        if (!SyncWire.validToken(token)) return false
        val expected = enrolled[serverId] ?: return false
        return MessageDigest.isEqual(expected, token.toByteArray(Charsets.US_ASCII))
    }

    companion object {
        private val environmentName = Regex("[A-Za-z_][A-Za-z0-9_]{0,127}")

        fun load(path: Path, environment: (String) -> String? = System::getenv): SyncHttpSettings {
            val yaml = Yaml(SafeConstructor(LoaderOptions().apply {
                isAllowDuplicateKeys = false
                maxAliasesForCollections = 0
                nestingDepthLimit = 8
                codePointLimit = 32 * 1024
            }))
            val source = Files.newInputStream(path).use { it.readNBytes(32 * 1024 + 1) }
            checkSetting(source.size <= 32 * 1024, "Sync settings file is too large.")
            val config = try { yaml.load<Any?>(source.decodeToString(throwOnInvalidSequence = true)) as? Map<*, *> }
                catch (_: Exception) { throw SyncSettingsException("Sync settings must be valid YAML without duplicate keys.") }
            checkSetting(config != null, "Sync settings must be a YAML mapping.")
            val values = checkNotNull(config)
            checkSetting(values.keys.all { it in setOf("enabled", "bind", "port", "backends", "tls") }, "Unknown sync settings field.")
            val enabled = values.optional("enabled", false)
            val address = try { InetAddress.ofLiteral(values.optional("bind", "127.0.0.1")) }
                catch (_: IllegalArgumentException) { throw SyncSettingsException("bind must be an IPv4 or IPv6 address literal.") }
            val port = values.optional("port", 8798)
            checkSetting(port in 1..65535, "port must be between 1 and 65535.")
            val names = values.optional<Map<*, *>>("backends", emptyMap<String, String>())
            checkSetting(names.size <= 128, "At most 128 backends are supported.")
            if (enabled) checkSetting(names.isNotEmpty(), "Configure at least one backend to enable the sync listener.")

            val credentials = LinkedHashMap<String, ByteArray>()
            val envNames = mutableSetOf<String>()
            val seenTokens = mutableSetOf<String>()
            for ((server, env) in names) {
                checkSetting(server is String && SyncWire.validServerId(server), "Invalid backend server ID.")
                checkSetting(env is String && environmentName.matches(env), "Invalid backend token environment variable name.")
                val id = server as String
                val variable = env as String
                checkSetting(envNames.add(variable), "Each enrolled backend must use a separate token environment variable.")
                if (!enabled) {
                    credentials[id] = ByteArray(0)
                    continue
                }
                val token = environment(variable)
                checkSetting(token != null && SyncWire.validToken(token), "A backend token is missing or invalid. Use a unique URL-safe token with at least 32 characters.")
                checkSetting(seenTokens.add(checkNotNull(token)), "Each enrolled backend must have a different token.")
                credentials[id] = token.toByteArray(Charsets.US_ASCII)
            }

            val tls = values["tls"]
            checkSetting(tls == null || tls is Map<*, *>, "tls must be a YAML mapping or null.")
            checkSetting(!enabled || address.isLoopbackAddress || tls != null, "A listener outside loopback requires TLS.")
            val sslContext = if (enabled && tls is Map<*, *>) tlsContext(path, tls, environment) else null
            return SyncHttpSettings(enabled, InetSocketAddress(address, port), credentials.toMap(), sslContext)
        }

        private fun tlsContext(config: Path, properties: Map<*, *>, environment: (String) -> String?): SSLContext {
            checkSetting(properties.keys == setOf("key-store", "password-env"), "tls requires key-store and password-env.")
            val storeName = properties.optional("key-store", "")
            val envName = properties.optional("password-env", "")
            checkSetting(storeName.isNotBlank() && environmentName.matches(envName), "Invalid TLS key store or password environment variable name.")
            val password = environment(envName)?.takeIf(String::isNotEmpty)?.toCharArray()
                ?: throw SyncSettingsException("The TLS password environment variable is missing.")
            return try {
                val file = config.toAbsolutePath().parent.resolve(storeName).normalize()
                val store = KeyStore.getInstance("PKCS12")
                Files.newInputStream(file).use { store.load(it, password) }
                checkSetting(store.aliases().asSequence().any(store::isKeyEntry), "The TLS store must contain a private key and certificate chain.")
                val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(store, password) }
                SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) }
            } catch (e: SyncSettingsException) {
                throw e
            } catch (_: Exception) {
                throw SyncSettingsException("Could not load the TLS key store. Check its path, PKCS#12 format and password.")
            } finally { password.fill('\u0000') }
        }

        private inline fun <reified T> Map<*, *>.optional(key: String, fallback: T): T {
            if (!containsKey(key)) return fallback
            return get(key) as? T ?: throw SyncSettingsException("Invalid value for $key.")
        }

        private fun checkSetting(condition: Boolean, explanation: String) {
            if (!condition) throw SyncSettingsException(explanation)
        }
    }
}
