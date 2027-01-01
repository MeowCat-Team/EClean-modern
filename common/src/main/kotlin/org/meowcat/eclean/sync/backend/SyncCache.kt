package org.meowcat.eclean.sync.backend

import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import org.meowcat.eclean.config.AtomicFiles
import org.meowcat.eclean.config.model.AdvancedConfig
import org.meowcat.eclean.config.model.GlobalConfig
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.SyncWire
import java.nio.file.Files
import java.nio.file.Path

@Serializable
internal data class SyncSource(val origin: String, val serverId: String)

internal data class ManagedVersion(val revision: Long, val publisherId: String)

private const val CACHE_FORMAT = 2

@Serializable
internal data class SyncSnapshot(
    val revision: Long,
    val publisherId: String,
    val source: SyncSource,
    val config: ManagedConfig,
    val localProfile: String,
    // Last accepted local settings are only a startup fallback if the editable files are invalid/unavailable.
    val localGlobal: GlobalConfig,
    val localAdvanced: AdvancedConfig,
    @Required val format: Int = CACHE_FORMAT,
)

internal class SyncCache(directory: Path) {
    private val target = directory.resolve("sync-cache.json").toAbsolutePath()
    private val maxBytes = SyncWire.MAX_BODY_BYTES * 4

    fun read(): SyncSnapshot? = readBoundedFile(target, maxBytes)?.let {
        SyncWire.json.decodeFromString<SyncSnapshot>(it).also { snapshot ->
            val source = snapshot.source
            // ID-less prototype caches cannot safely be attributed to the currently configured endpoint.
            require(snapshot.format == CACHE_FORMAT && snapshot.revision > 0L && SyncWire.validPublisherId(snapshot.publisherId) &&
                SyncWire.validServerId(source.serverId) &&
                SyncSettings.origin(source.origin).toString() == source.origin)
        }
    }

    fun write(snapshot: SyncSnapshot) {
        val bytes = SyncWire.json.encodeToString(SyncSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes)
        AtomicFiles.writeDurably(target, bytes)
    }

    fun clear() {
        if (Files.deleteIfExists(target)) AtomicFiles.flushDirectory(target.parent)
    }
}
