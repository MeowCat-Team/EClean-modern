package org.meowcat.eclean.velocity.publication

import com.charleskorn.kaml.AnchorsAndAliases
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.ManagedConfigCodec
import org.meowcat.eclean.sync.SyncWire
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal const val MAX_BACKENDS = 128
private const val MAX_DRAFT_BYTES = 2 * 1024 * 1024

@Serializable
private enum class ScopeMode {
    @SerialName("allowlist") ALLOWLIST,
    @SerialName("denylist") DENYLIST,
}

@Serializable
private data class Scope(
    val mode: ScopeMode,
    val servers: List<String>,
    val groups: List<Group> = emptyList(),
)

@Serializable
private data class Group(val id: String, val servers: List<String>)

internal class PublicationDraft(private val directory: Path, private val enrolled: List<String>) {
    private val yaml = Yaml(configuration = YamlConfiguration(
        strictMode = true,
        anchorsAndAliases = AnchorsAndAliases.Forbidden,
        codePointLimit = SyncWire.MAX_BODY_BYTES,
    ))

    fun resolve(): Map<String, ManagedConfig> {
        var remaining = MAX_DRAFT_BYTES
        fun read(relative: String, optional: Boolean = false): String? {
            val text = publicationInput("Could not read $relative as a UTF-8 configuration file.") {
                readBoundedUtf8(directory.resolve(relative), SyncWire.MAX_BODY_BYTES)
            }
            if (text == null && !optional) throw PublicationException("Missing required draft file $relative.")
            remaining -= text?.toByteArray(Charsets.UTF_8)?.size ?: 0
            if (remaining < 0) throw PublicationException("The active draft exceeds the total size limit.")
            return text
        }

        publicationInput("The publication draft directory is invalid.") { isRealDirectory(directory) }
        val scopeText = checkNotNull(read("scope.yml"))
        val scope = publicationInput("Invalid scope.yml: expected mode, servers and optional groups.") {
            yaml.decodeFromString(Scope.serializer(), scopeText)
        }
        val listed = checkedMembership(scope.servers)
        if (scope.groups.size > MAX_BACKENDS || scope.groups.map(Group::id).toSet().size != scope.groups.size ||
            scope.groups.any { !SyncWire.validServerId(it.id) }) {
            throw PublicationException("scope.yml requires unique lowercase group IDs and at most $MAX_BACKENDS groups.")
        }
        val membership = scope.groups.associate { it.id to checkedMembership(it.servers) }
        val targets = enrolled.filter { (it in listed) == (scope.mode == ScopeMode.ALLOWLIST) }

        val defaults = checkNotNull(read("default.yml"))
        val base = publicationInput("Invalid default.yml: use a valid managed mapping with explicit drop, living, chunkDensity and trashcan enabled flags.") {
            ManagedConfigCodec.decode(defaults)
        }
        val hasGroups = publicationInput("Invalid groups overlay directory.") { isRealDirectory(directory.resolve("groups")) }
        val hasServers = publicationInput("Invalid servers overlay directory.") { isRealDirectory(directory.resolve("servers")) }
        val groupFiles = if (hasGroups) scope.groups.mapNotNull { group ->
            val servers = membership.getValue(group.id)
            if (targets.none { it in servers }) return@mapNotNull null
            read("groups/${group.id}.yml", optional = true)?.let { servers to it }
        } else emptyList()

        val groupCache = mutableMapOf<List<String>, ManagedConfig>()
        return targets.associateWith { id ->
            val groups = groupFiles.filter { id in it.first }.map { it.second }
            val server = if (hasServers) read("servers/$id.yml", optional = true) else null
            publicationInput("Invalid effective managed configuration for backend $id.") {
                when {
                    server != null -> ManagedConfigCodec.overlay(defaults, groups + server)
                    groups.isNotEmpty() -> groupCache.getOrPut(groups) { ManagedConfigCodec.overlay(defaults, groups) }
                    else -> base
                }
            }
        }
    }

    private fun checkedMembership(ids: List<String>): Set<String> {
        val result = ids.toSet()
        if (result.size != ids.size || !enrolled.containsAll(result)) {
            throw PublicationException("scope.yml server lists must contain unique, exact enrolled backend IDs.")
        }
        return result
    }
}

private fun isRealDirectory(path: Path): Boolean {
    val attributes = attributes(path) ?: return false
    if (!attributes.isDirectory) throw IOException("Not a directory")
    return true
}

internal fun readBoundedUtf8(path: Path, maxBytes: Int): String? {
    val attributes = attributes(path) ?: return null
    if (!attributes.isRegularFile || attributes.size() > maxBytes) throw IOException("Invalid file or file size")
    val bytes = Files.newInputStream(path, NOFOLLOW_LINKS).use { it.readNBytes(maxBytes + 1) }
    if (bytes.size > maxBytes) throw IOException("File too large")
    return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
}

private fun attributes(path: Path): BasicFileAttributes? = try {
    Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
} catch (_: NoSuchFileException) {
    null
}

/** Do not retain parser exceptions: their messages may include verbatim input. */
internal inline fun <T> publicationInput(reason: String, read: () -> T): T = try {
    read()
} catch (error: PublicationException) {
    throw error
} catch (_: Exception) {
    throw PublicationException(reason)
}
