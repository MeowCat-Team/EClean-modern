package org.meowcat.eclean.velocity

import com.google.inject.Inject
import com.velocitypowered.api.command.CommandMeta
import com.velocitypowered.api.event.EventTask
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.plugin.annotation.DataDirectory
import com.velocitypowered.api.proxy.ProxyServer
import org.meowcat.eclean.velocity.publication.PublicationException
import org.meowcat.eclean.velocity.publication.PublicationService
import org.meowcat.eclean.velocity.transport.SyncHttpServer
import org.meowcat.eclean.velocity.transport.SyncHttpSettings
import org.meowcat.eclean.velocity.transport.SyncSettingsException
import org.slf4j.Logger
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

@Plugin(id = "eclean", name = "EClean", description = "Publishes reviewed EClean configuration to enrolled backends.", authors = ["404E"])
class ECleanVelocity @Inject constructor(
    private val proxy: ProxyServer,
    private val logger: Logger,
    @DataDirectory private val dataDirectory: Path,
) {
    private val commands = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(32),
        { task -> Thread(task, "eclean-config-admin").apply { isDaemon = true } },
    )

    @Volatile
    private var stopping = false

    @Volatile
    private var commandMeta: CommandMeta? = null

    @Volatile
    private var transport: SyncHttpServer? = null

    private var administration: ConfigAdministration? = null

    @Subscribe
    fun onProxyInitialize(@Suppress("UNUSED_PARAMETER") event: ProxyInitializeEvent): EventTask =
        // Velocity awaits this event, while file I/O and listener startup happen on our own worker.
        EventTask.resumeWhenComplete(CompletableFuture.runAsync({ initialize() }, commands))

    private fun registerCommand(): Boolean {
        val manager = proxy.commandManager
        if (manager.hasCommand(ConfigCommandRouter.ALIAS)) {
            logger.error("EClean network configuration was not started: /{} is already registered.", ConfigCommandRouter.ALIAS)
            return false
        }
        val meta = manager.metaBuilder(ConfigCommandRouter.ALIAS).plugin(this).build()
        val messages = AdminMessageCatalog()
        manager.register(meta, NetworkConfigCommand(proxy.consoleCommandSource, commands, { !stopping }, { administration }, logger, messages))
        commandMeta = meta
        return true
    }

    private fun initialize() {
        try {
            if (!registerCommand()) return
            val syncDirectory = dataDirectory.resolve("config-sync")
            copyTemplate(syncDirectory, "settings.yml")
            copyTemplate(syncDirectory, "draft/scope.yml")
            copyTemplate(syncDirectory, "draft/default.yml")

            val settings = SyncHttpSettings.load(syncDirectory.resolve("settings.yml"))
            val registered = proxy.allServers.map { it.serverInfo.name }.toSet()
            val unknown = settings.serverIds - registered
            if (unknown.isNotEmpty()) {
                logger.error("EClean network configuration was not started: these enrolled IDs are not exact registered Velocity server names: {}", unknown.sorted().joinToString(", "))
                return
            }

            val publication = PublicationService(syncDirectory.resolve("draft"), syncDirectory.resolve("state.json"), settings.serverIds)
            if (settings.enabled) {
                val server = SyncHttpServer(settings, publication)
                try {
                    server.start()
                } catch (failure: Exception) {
                    closeTransport(server)
                    throw failure
                }
                transport = server
                logger.info("EClean backend pull is listening via {} at {}.", if (settings.tls) "HTTPS" else "HTTP", settings.bind)
            } else {
                logger.info("EClean backend pull is disabled; use /{} config status to inspect configuration sync.", ConfigCommandRouter.ALIAS)
            }
            administration = ConfigAdministration(publication, settings)
        } catch (failure: SyncSettingsException) {
            logger.error("EClean network configuration was not started. Check config-sync/settings.yml: {}", failure.message)
        } catch (failure: PublicationException) {
            logger.error("EClean network configuration was not started: {}", failure.message)
        } catch (failure: Exception) {
            // Unknown exception messages can include credentials or YAML source text.
            logger.error("EClean network configuration was not started ({}). Check config-sync/settings.yml and the publication state.", failure.javaClass.simpleName)
        }
    }

    private fun copyTemplate(syncDirectory: Path, relative: String) {
        val target = syncDirectory.resolve(relative)
        if (Files.exists(target)) return
        Files.createDirectories(target.parent)
        val template = checkNotNull(javaClass.getResourceAsStream("/config-sync/$relative"))
        template.use {
            try {
                Files.copy(it, target)
            } catch (_: FileAlreadyExistsException) {
                // Preserve files created by the operator while Velocity was starting.
            }
        }
    }

    @Subscribe
    fun onProxyShutdown(@Suppress("UNUSED_PARAMETER") event: ProxyShutdownEvent): EventTask {
        stopping = true
        commandMeta?.let { proxy.commandManager.unregister(it) }
        commands.shutdown()
        return EventTask.async {
            try {
                // Once shutdown starts, queued tasks skip execution; a publication already in progress can finish.
                if (!commands.awaitTermination(5, TimeUnit.SECONDS)) commands.shutdownNow()
            } catch (_: InterruptedException) {
                commands.shutdownNow()
                Thread.currentThread().interrupt()
            } finally {
                transport?.let(::closeTransport)
            }
        }
    }

    private fun closeTransport(server: SyncHttpServer) {
        try {
            server.close()
        } catch (failure: Exception) {
            logger.warn("EClean backend pull failed to stop ({})", failure.javaClass.simpleName)
        }
    }
}
