package org.meowcat.eclean.mod

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.levelgen.Heightmap
import org.meowcat.eclean.command.PermissionNode
import org.meowcat.eclean.command.entityCommandHandler
import org.meowcat.eclean.common.api.*
import org.meowcat.eclean.config.*
import org.meowcat.eclean.config.model.ConfigProfile
import org.meowcat.eclean.mod.menu.ModDenseEntry
import org.meowcat.eclean.mod.menu.ModMenuManager
import org.meowcat.eclean.mod.platform.*
import org.meowcat.eclean.mod.trash.ModTrashcanService
import org.meowcat.eclean.feature.cleanup.*
import org.meowcat.eclean.feature.cleanup.chunk.*
import org.meowcat.eclean.feature.cleanup.drop.DropCleanupResult
import org.meowcat.eclean.feature.cleanup.living.LivingCleanupResult
import org.meowcat.eclean.feature.stats.StatsAlertService
import org.meowcat.eclean.feature.stats.WorldStatsService
import org.meowcat.eclean.feature.trashcan.TrashcanTicker
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.platform.execution.ChunkRef
import org.meowcat.eclean.service.*
import org.meowcat.eclean.sync.backend.BackendSync
import org.meowcat.eclean.util.miniMessage
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

/** Owns native services while all cleanup policy and configuration transactions stay in common. */
class ModRuntime(val server: MinecraftServer, val directory: Path, val loader: ModLoaderHooks) {
    @Volatile private var stopped = false
    val scheduler = ModScheduler(server)
    val worlds = ModWorldAccess(server)
    val permissions = ModPermissionService(server, loader.resolvesPermissionHierarchy, loader::permission)
    val messages = ModMessageSender(server)
    val serverInfo = ModServerInfo(server)
    val players = ModPlayerProvider(server, permissions)
    val teleports = ModTeleportService(server, scheduler)
    val debuggers = ConcurrentHashMap.newKeySet<String>()
    val language = LanguageManager(directory, logger = ECleanMod.logger::info)
    val configuration: ConfigurationManager = ConfigurationManager(
        loader = ConfigLoader(directory = { directory.toFile() }), language = language,
        activate = { configuredServices.activate(it) }, deactivate = { configuredServices.stop() },
        onLoadFailure = { ECleanMod.logger.error(consoleText("system.config_rejected"), it) },
    )
    private val config: () -> ConfigBundle = { configuration.current }
    private val entityNames = ModMessageProvider(language, null)
    val snapshots = StatusSnapshotService()
    val history = CleanupHistoryService()
    private val audit = CleanupAudit(history, snapshots)
    private val environment = CleanupRuntimeEnvironment(worlds, scheduler, config, audit, snapshots)
    val statistics = WorldStatsService(worlds, scheduler, { config().advanced.scheduler },
        { type -> registryId(type)?.let(BuiltInRegistries.ENTITY_TYPE::containsKey) == true })
    private val denseCleanup = DenseCleanupService(worlds, scheduler, config, audit)
    private val hasPermission: (ServerPlayer, PermissionNode) -> Boolean = { player, node -> permissions.hasPermission(player, node.node) }
    private val nativeText: (String) -> net.minecraft.network.chat.Component = { ModText.native(miniMessage.deserialize(it), server) }
    val trashcan = ModTrashcanService(server, config, language, scheduler, hasPermission, nativeText)
    val temporaryReturns = TemporaryReturnCoordinator(object : TemporaryReturnPort<ServerPlayer, ModPosition> {
        override fun id(player: ServerPlayer): UUID = player.uuid
        override fun isOnline(player: ServerPlayer) = server.playerList.getPlayer(player.uuid) === player
        override fun position(player: ServerPlayer) = ModPosition(
            CommonLocation(ModWorldAccess.worldName(player.level()), player.x, player.y, player.z), player.yRot, player.xRot)
        override fun copy(position: ModPosition) = position.copy(location = position.location.copy())
        override fun submit(player: ServerPlayer, task: () -> Unit): CompletableFuture<Unit> = scheduler.submitGlobal(task)
        override fun schedule(player: ServerPlayer, delayTicks: Long, task: () -> Unit): ScheduledTask? =
            scheduler.runLaterForEntity(player.uuid.toString(), delayTicks, task)
        override fun teleport(player: ServerPlayer, target: ModPosition): CompletableFuture<Boolean> =
            teleports.teleport(player, target.location, target.yaw, target.pitch)
    }) { player, event ->
        val key = when (event) {
            TemporaryReturnEvent.Started -> "command.teleport.temp"
            TemporaryReturnEvent.Returned -> "command.teleport.back"
            TemporaryReturnEvent.ReturnedAfterReplace -> "command.teleport.cover"
            TemporaryReturnEvent.Failed -> "command.teleport.failed"
            TemporaryReturnEvent.ReturnFailed -> "command.teleport.return_failed"
            TemporaryReturnEvent.Busy -> "command.teleport.busy"
        }
        sendKey(player, key)
    }
    val menus = ModMenuManager(server, config, language, scheduler, trashcan, statistics, denseCleanup,
        hasPermission, nativeText,
        { done -> AuditedDenseCleanup(CleanupContext("menu"), environment).scanDenseEntries { entries ->
            done(entries.map { ModDenseEntry(it.chunk, it.entityType, it.amount) })
        } }, ::teleportChunk,
        { player, type, world ->
            val ownWorld = ModWorldAccess.worldName(player.level()) == world
            val args = if (ownWorld && hasPermission(player, PermissionNode.ENTITY_SELF)) arrayOf("entity", type)
                else arrayOf("entity", type, world)
            val sender = ModPlayer.forCommand(player, permissions)
            entityCommandHandler(ModMessageProvider(language, sender.locale), statistics)(sender, args)
        })
    private val announcements = CleanupAnnouncementService(messages, serverInfo, { locale -> language.getFor(locale, "prefix") },
        { locale, seconds -> language.getOrNullFor(locale, "cleanup.countdown.$seconds") }, { config().cleanup.broadcastWhenNoPlayers },
        countdownAvailable = { seconds -> language.hasAnyTranslation("cleanup.countdown.$seconds") })
    private val chunkAlerts = ChunkAlertService(messages, serverInfo, permissions, { locale -> language.getFor(locale, "prefix") },
        { locale -> language.getOrNullFor(locale, "cleanup.alert.dense") }, entityNames::entityName)
    val coordinator: CleanupBatchCoordinator = CleanupBatchCoordinator(worlds::worldNames, config, object : CleanupBatchOperations {
        override fun drops(world: String, dryRun: Boolean, context: CleanupContext, done: (DropCleanupResult) -> Unit) =
            drop(context).cleanWorld(world, dryRun, done)
        override fun living(world: String, dryRun: Boolean, context: CleanupContext, done: (LivingCleanupResult) -> Unit) =
            AuditedLivingCleanup(context, environment).cleanWorld(world, dryRun, done)
        override fun dense(world: String, dryRun: Boolean, context: CleanupContext, done: (ChunkDensityResult) -> Unit) =
            AuditedDenseCleanup(context, environment).cleanWorld(world, dryRun, done)
    }, snapshots, { cleanupTicker.reset() },
        { summary, worldNames -> announcements.announceFinish { locale ->
            formatCleanupSummary(summary, worldNames, false) { key, values -> translate(locale, key, values) }
        } },
        chunkAlerts::alert, ::debug)
    val cleanupCommands = DefaultCleanupCommandService(environment, serverInfo, worlds,
        { worlds.findWorld(it) != null },
        { dry, world, context, done -> coordinator.cleanNow(dry, world, context, done) }, ::drop,
        trashcan::totalCount, trashcan::clearAll, ::translate)
    private val cleanupTicker: CleanupTicker = CleanupTicker(scheduler, serverInfo, snapshots, config,
        coordinator::cleanScheduled, announcements::announceCountdown)
    private val trashTicker = TrashcanTicker(scheduler, snapshots, config, trashcan::expireEntries,
        trashcan::earliestDeadline, trashcan::refreshOpenMenus)
    private val statsAlerts = StatsAlertService(scheduler, statistics, serverInfo, permissions, messages, config,
        { locale -> language.getFor(locale, "prefix") }, { locale, key -> language.getFor(locale, key) }, entityNames::entityName)
    private val updates = ModUpdateService(this)
    private val configuredServices = ConfiguredServiceLifecycle(listOf(
        ManagedConfiguredService(cleanupTicker::start, cleanupTicker::stop),
        ManagedConfiguredService(trashTicker::start, trashTicker::stop),
        ManagedConfiguredService(statsAlerts::start, statsAlerts::stop),
        ManagedConfiguredService({ statistics.startCache() }, statistics::stopCache),
        ManagedConfiguredService({ menus.refreshTrashcanMenus() }, {}),
        ManagedConfiguredService(updates::start, updates::stop),
    ))
    private val configJobs = ConfigurationJobs(configuration, scheduler)
    private val sync = BackendSync(directory, configuration, configJobs) { code ->
        ECleanMod.logger.warn("EClean config sync: {}", code)
    }
    val commands = ModCommands(this)

    init { trashcan.bindMenus(menus) }

    fun load() {
        sync.load()
        if (configuration.ready) {
            ECleanMod.logger.info("{} loader={}, dimensions={}, config={}", consoleText("system.started"),
                loader.loaderName, worlds.worldNames(), directory)
        }
    }

    fun tick() { if (!stopped) { scheduler.tick(); menus.tick() } }

    fun shouldKeepTicking(): Boolean {
        if (stopped) return false
        if (scheduler.hasPendingDelayedWork() || configJobs.hasPendingManagedCommit) return true
        if (!configuration.ready) return false
        val bundle = config()
        return bundle.cleanup.cleanWhenNoPlayers &&
            (bundle.drop.enabled || bundle.living.enabled || bundle.chunkDensity.enabled)
    }

    private fun translate(locale: String?, key: String, values: List<Pair<String, Any?>>): String =
        language.getFor(locale, key, *values.toTypedArray())

    private fun consoleText(key: String, vararg arguments: Pair<String, Any?>): String =
        PlainTextComponentSerializer.plainText().serialize(miniMessage.deserialize(language.get(key, *arguments)))

    fun sendKey(sender: CommonCommandSender, key: String, vararg arguments: Pair<String, Any?>) {
        val locale = sender.locale
        val prefix = language.getFor(locale, "prefix")
        val message = language.getFor(locale, key, *arguments)
        sender.sendMessage(miniMessage.deserialize("$prefix $message"))
    }

    private fun sendKey(player: ServerPlayer, key: String) = server.onThread {
        if (!stopped && server.playerList.getPlayer(player.uuid) === player && !player.isRemoved && !player.hasDisconnected()) {
            sendKey(ModPlayer.forCommand(player, permissions), key)
        }
    }

    private fun drop(context: CleanupContext): DropCleanupOperations {
        val delegate = AuditedDropCleanup(context, environment) { item, bundle ->
            try {
                if (bundle.trashcan.enabled && bundle.trashcan.collectFromDropCleanup) {
                    (item as? ModCommonItem)?.transferTo(trashcan::transferFrom) ?: false
                } else { item.remove(); true }
            } catch (error: Exception) { ECleanMod.logger.warn("Failed to recover dropped item; source retained", error); false }
        }
        return object : DropCleanupOperations {
            override fun cleanAllWorlds(dryRun: Boolean, onComplete: (List<DropCleanupResult>) -> Unit) = delegate.cleanAllWorlds(dryRun, onComplete)
            override fun cleanWorld(worldName: String, dryRun: Boolean, onComplete: (DropCleanupResult) -> Unit) = delegate.cleanWorld(worldName, dryRun, onComplete)
        }
    }

    fun recoverDespawn(item: ItemEntity): Boolean {
        if (stopped || !configuration.ready || !trashcan.isMatchingRecovery(item.item, item.level().dimension().identifier().toString())) return false
        try { ModCommonItem(item).transferTo(trashcan::transferFrom) }
        catch (error: Exception) { ECleanMod.logger.warn("Natural despawn recovery failed; source retained for retry", error) }
        // Suppress expiry even if a transfer failed, so the source can retry without losing items.
        return true
    }

    private fun teleportChunk(player: ServerPlayer, ref: ChunkRef, temporary: Boolean) {
        if (!hasPermission(player, PermissionNode.SHOW_TELEPORT)) { sendKey(player, "command.no_permission"); return }
        val world = worlds.findWorld(ref.world)
        val chunk = world?.chunkSource?.getChunkNow(ref.x, ref.z)
        if (world == null || chunk == null) { sendKey(player, "command.stats_collect_failed"); return }
        val x = ref.x * 16 + 8
        val z = ref.z * 16 + 8
        val y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z).toDouble()
        val location = CommonLocation(ref.world, x + 0.5, y, z + 0.5)
        if (temporary) temporaryReturns.teleportWithReturn(player, ModPosition(location, player.yRot, player.xRot), 600)
        else teleports.teleport(player, location).thenAccept { success ->
            sendKey(player, if (success) "command.teleport.done" else "command.teleport.failed")
        }
    }

    fun reload(sender: CommonCommandSender, profile: ConfigProfile? = null) {
        configJobs.reload(profile) { outcome -> server.execute {
            if (stopped) return@execute
            when (outcome) {
                is ConfigurationReloadResult.AlreadyActive -> sendKey(sender, "command.config.already", "profile" to outcome.profile.id)
                is ConfigurationReloadResult.Applied -> outcome.profile?.let {
                    sendKey(sender, "command.config.switched", "profile" to it.id)
                } ?: sendKey(sender, "command.reload_done")
                is ConfigurationReloadResult.Failed -> {
                    val rawReason = outcome.error.cause?.message ?: outcome.error.message ?: outcome.error.javaClass.simpleName
                    ECleanMod.logger.warn(consoleText("command.reload_failed", "reason" to rawReason), outcome.error)
                    sendKey(sender, "command.reload_failed", "reason" to configurationDetail(sender.locale, outcome.error, language))
                }
            }
        } }
    }

    fun inspect(sender: CommonCommandSender, diff: Boolean) {
        configJobs.inspect(diff) { result -> server.execute {
            if (stopped) return@execute
            result.onSuccess { report ->
                if (!diff) sendKey(sender, "command.config.valid", "profile" to report.profile.id)
                else if (report.changes.isEmpty()) sendKey(sender, "command.config.diff_none")
                else {
                    sendKey(sender, "command.config.diff", "changes" to report.changes.joinToString(", "))
                    report.sections.forEach { change ->
                        sendKey(sender, "command.config.diff_section", "section" to change.section.displayName)
                        change.before.lines().forEach { sendKey(sender, "command.config.line", "line" to "- $it") }
                        change.after.lines().forEach { sendKey(sender, "command.config.line", "line" to "+ $it") }
                    }
                }
            }.onFailure { failure ->
                sendKey(sender, "command.config.invalid", "reason" to configurationDetail(sender.locale, failure, language))
            }
        } }
    }

    private var lastDebug: Pair<String, List<Pair<String, Any?>>>? = null
    private var lastDebugAt = 0L
    private fun debug(key: String, arguments: List<Pair<String, Any?>>) {
        if (!config().global.debug && debuggers.isEmpty()) return
        val event = key to arguments
        val now = System.currentTimeMillis()
        if (event == lastDebug && now - lastDebugAt < config().global.debugCooldownMillis) return
        lastDebug = event; lastDebugAt = now
        if (config().global.debug) ECleanMod.logger.info(consoleText(key, *arguments.toTypedArray()))
        debuggers.forEach { id ->
            messages.sendPlayerLocalized(id) { locale ->
                if (!permissions.hasPermission(id, PermissionNode.DEBUG.node)) {
                    debuggers.remove(id)
                    return@sendPlayerLocalized null
                }
                val prefix = language.getFor(locale, "debug_prefix")
                miniMessage.deserialize("$prefix ${translate(locale, key, arguments)}")
            }
        }
    }

    fun shutdown() {
        if (stopped) return
        stopped = true
        sync.shutdown()
        coordinator.stop()
        configuredServices.stop()
        temporaryReturns.shutdown()
        menus.shutdown()
        scheduler.cancelAll()
        debuggers.clear()
        ECleanMod.logger.info("{} loader={}", consoleText("system.stopped"), loader.loaderName)
    }
}

data class ModPosition(val location: CommonLocation, val yaw: Float, val pitch: Float)
