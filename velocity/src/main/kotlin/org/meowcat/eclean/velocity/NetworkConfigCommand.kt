package org.meowcat.eclean.velocity

import com.velocitypowered.api.command.CommandSource
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import net.kyori.adventure.text.Component
import org.meowcat.eclean.velocity.publication.PublicationException
import org.slf4j.Logger
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

internal class NetworkConfigCommand(
    private val console: CommandSource,
    private val executor: Executor,
    private val acceptingCommands: () -> Boolean,
    private val runtime: () -> ConfigAdministration?,
    private val logger: Logger,
    private val messages: AdminMessageCatalog,
) : SimpleCommand {
    // Velocity forwards this command to the current backend if hasPermission() returns false.
    // Claim the alias, then deny unauthorized executions here without forwarding any arguments.
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        val locale = if (source === console) Locale.getDefault() else (source as? Player)?.effectiveLocale
        val text = messages.forLocale(locale)
        if (!authorized(source)) {
            send(source, text("command.denied"))
            return
        }
        val action = ConfigCommandRouter.parse(invocation.arguments().asList())
        if (action == null) {
            send(source, text("command.usage", ConfigCommandRouter.USAGE))
            return
        }
        if (!acceptingCommands()) {
            send(source, text("command.stopping"))
            return
        }
        try {
            executor.execute task@{
                if (!acceptingCommands() || !authorized(source)) return@task
                val admin = runtime()
                if (admin == null) {
                    send(source, text("command.unavailable"))
                    return@task
                }
                try {
                    for (line in admin.execute(action, text)) send(source, line)
                } catch (failure: PublicationException) {
                    send(source, text("command.rejected", failure.message ?: text("command.rejected-fallback")))
                } catch (failure: Exception) {
                    // Do not log command input, exception messages, filesystem contents, or tokens.
                    logger.warn("EClean network config action failed ({})", failure.javaClass.simpleName)
                    send(source, text("command.failure"))
                }
            }
        } catch (_: RejectedExecutionException) {
            send(source, text("command.busy"))
        }
    }

    override fun suggest(invocation: SimpleCommand.Invocation): List<String> =
        if (authorized(invocation.source())) ConfigCommandRouter.suggest(invocation.arguments().asList()) else emptyList()

    private fun authorized(source: CommandSource): Boolean = source === console || source.hasPermission(ConfigCommandRouter.PERMISSION)

    private fun send(source: CommandSource, line: String) {
        source.sendMessage(Component.text(line))
    }
}
