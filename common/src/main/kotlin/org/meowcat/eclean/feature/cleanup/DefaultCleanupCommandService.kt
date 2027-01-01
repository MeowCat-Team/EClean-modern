package org.meowcat.eclean.feature.cleanup

import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.common.api.ServerInfo
import org.meowcat.eclean.common.api.WorldAccess
import org.meowcat.eclean.util.RichText
import org.meowcat.eclean.util.miniMessage

/** Command behavior shared by loaders; native drop recovery and batch dispatch are injected. */
class DefaultCleanupCommandService(
    private val environment: CleanupRuntimeEnvironment,
    private val serverInfo: ServerInfo,
    private val worldAccess: WorldAccess,
    private val worldExists: (String) -> Boolean,
    private val cleanBatch: (Boolean, String?, CleanupContext, (CleanupSummary) -> Unit) -> Unit,
    private val dropService: (CleanupContext) -> DropCleanupOperations,
    private val trashCount: () -> Long,
    private val clearTrash: () -> Long,
    private val translate: (String?, String, List<Pair<String, Any?>>) -> String,
) : CleanupCommandService {
    override fun worldExists(world: String) = worldExists.invoke(world)

    private fun context(sender: CommonCommandSender) = CleanupContext("command", sender.name)
    private fun text(locale: String?, key: String, vararg args: Pair<String, Any?>) = translate(locale, key, args.toList())

    private fun send(sender: CommonCommandSender, render: (String?) -> String) {
        val locale = sender.locale
        sender.sendMessage(miniMessage.deserialize("${text(locale, "prefix")} ${render(locale)}"))
    }

    private fun sendKey(sender: CommonCommandSender, key: String, vararg args: Pair<String, Any?>) =
        send(sender) { locale -> text(locale, key, *args) }

    private fun sendSummary(sender: CommonCommandSender, result: CleanupSummary, worlds: List<String>, dryRun: Boolean) =
        send(sender) { locale ->
            formatCleanupSummary(result, worlds, dryRun) { key, args -> translate(locale, key, args) }
        }

    override fun cleanAll(sender: CommonCommandSender, dryRun: Boolean) {
        val worlds = worldAccess.worldNames()
        cleanBatch(dryRun, null, context(sender)) { result ->
            if (dryRun || (!environment.config().cleanup.broadcastWhenNoPlayers && !serverInfo.hasOnlinePlayers)) {
                sendSummary(sender, result, worlds, dryRun)
            }
        }
    }

    override fun cleanAllInWorld(sender: CommonCommandSender, world: String, dryRun: Boolean) {
        cleanBatch(dryRun, world, context(sender)) { result ->
            if (dryRun || (!environment.config().cleanup.broadcastWhenNoPlayers && !serverInfo.hasOnlinePlayers)) {
                sendSummary(sender, result, listOf(world), dryRun)
            }
        }
    }

    private fun result(sender: CommonCommandSender, dryRun: Boolean, cleaned: Int, failed: Int, skipped: Int, incomplete: Boolean) =
        send(sender) { locale ->
            text(locale, if (dryRun) "command.clean_preview_result" else "command.clean_result",
                "cleaned" to cleaned, "failed" to failed, "skipped" to skipped,
                "status" to RichText(text(locale, if (incomplete) "common.incomplete" else "common.complete")))
        }

    override fun cleanEntity(sender: CommonCommandSender, world: String?, dryRun: Boolean) {
        val service = AuditedLivingCleanup(context(sender), environment)
        if (world == null) service.cleanAllWorlds(dryRun) { entries ->
            result(sender, dryRun, entries.sumOf { it.cleaned }, entries.sumOf { it.failed },
                entries.sumOf { it.skippedChunks }, entries.any { it.incomplete })
        } else service.cleanWorld(world, dryRun) { result(sender, dryRun, it.cleaned, it.failed, it.skippedChunks, it.incomplete) }
    }

    override fun cleanDrop(sender: CommonCommandSender, world: String?, dryRun: Boolean) {
        val service = dropService(context(sender))
        if (world == null) service.cleanAllWorlds(dryRun) { entries ->
            result(sender, dryRun, entries.sumOf { it.cleaned }, entries.sumOf { it.failed },
                entries.sumOf { it.skippedChunks }, entries.any { it.incomplete })
        } else service.cleanWorld(world, dryRun) { result(sender, dryRun, it.cleaned, it.failed, it.skippedChunks, it.incomplete) }
    }

    override fun cleanChunk(sender: CommonCommandSender, world: String?, dryRun: Boolean) {
        val service = AuditedDenseCleanup(context(sender), environment)
        if (world == null) service.cleanAllWorlds(dryRun) { result(sender, dryRun, it.cleaned, it.failed, it.skippedChunks, it.incomplete) }
        else service.cleanWorld(world, dryRun) { result(sender, dryRun, it.cleaned, it.failed, it.skippedChunks, it.incomplete) }
    }

    override fun cleanTrash(sender: CommonCommandSender, dryRun: Boolean) {
        if (dryRun) sendKey(sender, "command.trash_preview", "count" to trashCount())
        else {
            val started = context(sender)
            val count = clearTrash()
            environment.audit.publish(CleanupRecord(
                System.currentTimeMillis(), null, 0, 0, 0, kind = "trash", context = started,
                configRevision = environment.config().revision, trashItems = count,
            ))
            sendKey(sender, "command.trash_cleared", "count" to count)
        }
    }
}
