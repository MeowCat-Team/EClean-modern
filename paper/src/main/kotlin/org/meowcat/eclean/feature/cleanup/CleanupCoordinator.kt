package org.meowcat.eclean.feature.cleanup

import org.meowcat.eclean.PL
import org.meowcat.eclean.app.MessageService
import org.meowcat.eclean.command.PaperMessageProvider
import org.meowcat.eclean.config.Config
import org.meowcat.eclean.feature.cleanup.chunk.ChunkAlertService
import org.meowcat.eclean.feature.cleanup.chunk.ChunkDensityResult
import org.meowcat.eclean.feature.cleanup.drop.DropCleanupResult
import org.meowcat.eclean.feature.cleanup.drop.DropCleanupService
import org.meowcat.eclean.feature.cleanup.living.LivingCleanupResult
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.service.StatusSnapshotService

fun cleanupSummaryMessage(result: CleanupSummary, worlds: List<String>, dryRun: Boolean = false, locale: String? = null): String =
    formatCleanupSummary(result, worlds, dryRun) { key, args -> MLang.getFor(locale, key, *args.toTypedArray()) }

private val chunkAlertService by lazy {
    ChunkAlertService(
        messageSender = PL.services.commonPlatform.messageSender,
        serverInfo = PL.services.commonPlatform.serverInfo,
        permissionService = PL.services.commonPlatform.permissionService,
        prefixProvider = { locale -> MLang.getFor(locale, "prefix") },
        alertFormatProvider = { locale -> MLang.getOrNullFor(locale, "cleanup.alert.dense") },
        entityName = PaperMessageProvider(null)::entityName,
    )
}

/** Paper-specific operations and presentation around the common batch coordinator. */
class CleanupCoordinator(
    private val messages: MessageService,
    snapshots: StatusSnapshotService,
    announce: ((String?) -> String) -> Unit = { PL.services.cleanupAnnouncementService.announceFinish(it) },
) {
    private val delegate = CleanupBatchCoordinator(
        worldNames = { PL.services.cleanupEnvironment.worldAccess.worldNames() },
        config = { Config.current },
        operations = object : CleanupBatchOperations {
            override fun drops(world: String, dryRun: Boolean, context: CleanupContext, done: (DropCleanupResult) -> Unit) =
                DropCleanupService(context).cleanWorld(world, dryRun, done)
            override fun living(world: String, dryRun: Boolean, context: CleanupContext, done: (LivingCleanupResult) -> Unit) =
                AuditedLivingCleanup(context, PL.services.cleanupEnvironment.common()).cleanWorld(world, dryRun, done)
            override fun dense(world: String, dryRun: Boolean, context: CleanupContext, done: (ChunkDensityResult) -> Unit) =
                AuditedDenseCleanup(context, PL.services.cleanupEnvironment.common()).cleanWorld(world, dryRun, done)
        },
        snapshots = snapshots,
        resetTimer = { PL.services.cleanupTickService.reset() },
        announce = { summary, worlds -> announce { locale -> cleanupSummaryMessage(summary, worlds, locale = locale) } },
        alertDense = { entries -> chunkAlertService.alert(entries) },
        debug = { key, args -> messages.debug(key, *args.toTypedArray()) },
    )

    fun stop() = delegate.stop()
    fun cleanNow(dryRun: Boolean = false, worldName: String? = null, context: CleanupContext = CleanupContext(),
                 onComplete: ((CleanupSummary) -> Unit)? = null) = delegate.cleanNow(dryRun, worldName, context, onComplete)
    fun cleanScheduled(worlds: List<String>) = delegate.cleanScheduled(worlds)
}
