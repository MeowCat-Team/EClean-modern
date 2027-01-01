package org.meowcat.eclean.app

import org.meowcat.eclean.PL
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.common.api.Platform
import org.meowcat.eclean.command.PaperMessageProvider
import org.meowcat.eclean.config.Config
import org.meowcat.eclean.config.ConfigurationJobs
import org.meowcat.eclean.config.ConfigurationReloadResult
import org.meowcat.eclean.config.ConfiguredServiceLifecycle
import org.meowcat.eclean.config.ManagedConfiguredService
import org.meowcat.eclean.config.configurationDetail
import org.meowcat.eclean.feature.cleanup.CleanupAnnouncementService
import org.meowcat.eclean.feature.cleanup.CleanupCoordinator
import org.meowcat.eclean.feature.cleanup.CleanupHistoryService
import org.meowcat.eclean.feature.cleanup.CleanupTicker
import org.meowcat.eclean.feature.stats.StatsAlertService
import org.meowcat.eclean.feature.trashcan.TrashcanItemStore
import org.meowcat.eclean.feature.trashcan.TrashcanManager
import org.meowcat.eclean.feature.trashcan.TrashcanTicker
import org.meowcat.eclean.lang.LanguageManager
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.paper.adapt.PaperPlatform
import org.meowcat.eclean.paper.adapt.PaperTeleportService
import org.meowcat.eclean.paper.adapt.PaperTrashcanService
import org.meowcat.eclean.feature.stats.WorldStatsService
import org.meowcat.eclean.platform.Schedulers
import org.meowcat.eclean.platform.execution.BukkitExecutionGateway
import org.meowcat.eclean.platform.execution.ExecutionGateway
import org.meowcat.eclean.service.PlayerTeleportService
import org.meowcat.eclean.service.StatusSnapshotService
import org.meowcat.eclean.service.TemporaryReturnEvent
import org.meowcat.eclean.service.TemporaryReturnService
import org.meowcat.eclean.sync.backend.BackendSync
import java.util.logging.Level

class RuntimeServices {
    @Volatile private var stopped = false
    val integrations = OptionalIntegrations()
    val playerSnapshots = org.meowcat.eclean.platform.PlayerSnapshots()
    val messages = MessageService()
    val language = LanguageManager(
        dataDirectory = PL.dataFolder.toPath(),
        logger = { PL.logger.info(it) },
    )
    val configuration = org.meowcat.eclean.config.ConfigurationManager(
        loader = org.meowcat.eclean.config.ConfigLoader(directory = { PL.dataFolder }, resource = PL::getResource),
        language = language,
        activate = { configuredServices.activate(it) },
        deactivate = { configuredServices.stop() },
        onLoadFailure = { PL.logger.log(Level.SEVERE, MLang["system.config_rejected"], it) },
    )
    val execution: ExecutionGateway = BukkitExecutionGateway()
    val statusSnapshots = StatusSnapshotService()
    val playerTeleportService = PlayerTeleportService(execution)
    val trashcanStore = TrashcanItemStore(
        lifetimeSeconds = { Config.current.trashcan.clearIntervalSeconds },
        stackingEnabled = { Config.current.trashcan.stacking.enabled },
    )
    val trashcanManager = TrashcanManager(trashcanStore, messages)
    private val commonScheduler = org.meowcat.eclean.paper.adapt.PaperScheduler(PL)
    private val worldAccess = org.meowcat.eclean.paper.adapt.PaperWorldAccess()
    val worldStatsService = WorldStatsService(
        worldAccess = worldAccess,
        scheduler = commonScheduler,
        schedulerOptions = { Config.current.advanced.scheduler },
        isValidEntityType = { runCatching { org.bukkit.entity.EntityType.valueOf(it) }.isSuccess },
    )
    val cleanupHistory = CleanupHistoryService()
    val cleanupAudit = org.meowcat.eclean.feature.cleanup.CleanupAudit(cleanupHistory, statusSnapshots)
    val denseCleanupService = org.meowcat.eclean.feature.cleanup.chunk.DenseCleanupService(
        worldAccess, commonScheduler, { Config.current }, cleanupAudit,
    )
    val cleanupEnvironment = org.meowcat.eclean.feature.cleanup.CleanupEnvironment(
        worldAccess, commonScheduler, { Config.current }, cleanupAudit, statusSnapshots, trashcanManager, trashcanStore, messages,
    )
    val commonPlatform: Platform = PaperPlatform(
        PL,
        PaperTeleportService(playerTeleportService),
        trashcanService = PaperTrashcanService(trashcanManager),
        worldStatsProvider = worldStatsService,
        playerProvider = org.meowcat.eclean.paper.adapt.PaperPlayerProvider(playerSnapshots::players),
        statsMenuService = org.meowcat.eclean.paper.adapt.PaperStatsMenuService(worldStatsService),
        denseShowService = org.meowcat.eclean.paper.adapt.PaperDenseShowService(cleanupEnvironment),
        cleanupCommandService = org.meowcat.eclean.paper.adapt.PaperCleanupCommandService(cleanupEnvironment) { cleanupCoordinator },
        scheduler = commonScheduler,
        worldAccess = worldAccess,
    )
    val temporaryReturnService = TemporaryReturnService(execution, playerTeleportService) { player, event ->
        val key = when (event) {
            TemporaryReturnEvent.Started -> "command.teleport.temp"
            TemporaryReturnEvent.Returned -> "command.teleport.back"
            TemporaryReturnEvent.ReturnedAfterReplace -> "command.teleport.cover"
            TemporaryReturnEvent.Failed -> "command.teleport.failed"
            TemporaryReturnEvent.ReturnFailed -> "command.teleport.return_failed"
            TemporaryReturnEvent.Busy -> "command.teleport.busy"
        }
        messages.sendKey(player, key)
    }
    val trashcanTicker = TrashcanTicker(
        scheduler = commonScheduler,
        snapshots = statusSnapshots,
        config = { Config.current },
        expireEntries = trashcanStore::expireEntries,
        earliestDeadline = trashcanStore::earliestDeadline,
        refreshMenus = org.meowcat.eclean.menu.MenuManager::refreshTrashcanMenus,
    )
    val cleanupAnnouncementService = CleanupAnnouncementService(
        messageSender = commonPlatform.messageSender,
        serverInfo = commonPlatform.serverInfo,
        prefixProvider = { locale -> MLang.getFor(locale, "prefix") },
        countdownMessageProvider = { locale, seconds -> MLang.getOrNullFor(locale, "cleanup.countdown.$seconds") },
        shouldBroadcastWhenNoPlayers = { Config.current.cleanup.broadcastWhenNoPlayers },
        countdownAvailable = { seconds -> language.hasAnyTranslation("cleanup.countdown.$seconds") },
    )
    val cleanupCoordinator = CleanupCoordinator(messages, statusSnapshots)
    val cleanupTickService: CleanupTicker = CleanupTicker(
        scheduler = commonScheduler,
        serverInfo = commonPlatform.serverInfo,
        snapshots = statusSnapshots,
        config = { Config.current },
        onDue = cleanupCoordinator::cleanScheduled,
        onCountdown = cleanupAnnouncementService::announceCountdown,
    )
    val statsAlertService = StatsAlertService(
        scheduler = commonScheduler,
        statistics = worldStatsService,
        serverInfo = commonPlatform.serverInfo,
        permissionService = commonPlatform.permissionService,
        messageSender = commonPlatform.messageSender,
        config = { Config.current },
        prefixProvider = { locale -> MLang.getFor(locale, "prefix") },
        messageProvider = { locale, key -> MLang.getFor(locale, key) },
        entityName = PaperMessageProvider(null)::entityName,
    )
    val configuredServices = ConfiguredServiceLifecycle(listOf(
        ManagedConfiguredService(cleanupTickService::start, cleanupTickService::stop),
        ManagedConfiguredService(trashcanTicker::start, trashcanTicker::stop),
        ManagedConfiguredService(statsAlertService::start, statsAlertService::stop),
        ManagedConfiguredService(
            { if (it.advanced.papi.enabled) worldStatsService.startCache() else worldStatsService.stopCache() },
            worldStatsService::stopCache,
        ),
        ManagedConfiguredService(integrations::configure, integrations::stop),
    ))
    val configJobs = ConfigurationJobs(configuration, commonPlatform.scheduler)
    private val sync = BackendSync(PL.dataFolder.toPath(), configuration, configJobs) { code ->
        PL.logger.warning("EClean config sync: $code")
    }

    init {
        MLang.bind(language)
        Schedulers.init(commonPlatform.scheduler)
    }

    fun load() {
        commonPlatform.eventBus.register(playerSnapshots)
        playerSnapshots.start()
        sync.load()
    }

    fun reload(sender: CommonCommandSender, profile: org.meowcat.eclean.config.model.ConfigProfile? = null) {
        configJobs.reload(profile) { outcome ->
            if (!stopped) when (outcome) {
                is ConfigurationReloadResult.AlreadyActive ->
                    messages.sendKey(sender, "command.config.already", "profile" to outcome.profile.id)
                is ConfigurationReloadResult.Applied -> {
                    val appliedProfile = outcome.profile
                    if (appliedProfile == null) messages.sendKey(sender, "command.reload_done")
                    else messages.sendKey(sender, "command.config.switched", "profile" to appliedProfile.id)
                }
                is ConfigurationReloadResult.Failed -> {
                    val failure = outcome.error
                    messages.warn(MLang["command.reload_failed", "reason" to configurationDetail(null, failure, language)], failure)
                    messages.sendKey(sender, "command.reload_failed", "reason" to configurationDetail(sender.locale, failure, language))
                }
            }
        }
    }

    fun inspectConfig(sender: CommonCommandSender, diff: Boolean) {
        configJobs.inspect(diff) { result ->
            if (stopped) return@inspect
            result.onSuccess { report ->
                if (!diff) messages.sendKey(sender, "command.config.valid", "profile" to report.profile.id)
                else if (report.changes.isEmpty()) messages.sendKey(sender, "command.config.diff_none")
                else {
                    messages.sendKey(sender, "command.config.diff", "changes" to report.changes.joinToString(", "))
                    for (change in report.sections) {
                        messages.sendKey(sender, "command.config.diff_section", "section" to change.section.displayName)
                        change.before.lines().forEach { messages.sendKey(sender, "command.config.line", "line" to "- $it") }
                        change.after.lines().forEach { messages.sendKey(sender, "command.config.line", "line" to "+ $it") }
                    }
                }
            }.onFailure { failure ->
                messages.sendKey(sender, "command.config.invalid", "reason" to configurationDetail(sender.locale, failure, language))
            }
        }
    }

    fun stopConfiguredServices() = configuredServices.stop()

    fun shutdown() {
        stopped = true
        sync.shutdown()
        cleanupCoordinator.stop()
        playerSnapshots.stop()
        stopConfiguredServices()
        temporaryReturnService.shutdown()
        playerTeleportService.shutdown()
        commonPlatform.shutdown()
        Schedulers.cancelPluginTasks()
    }
}
