package org.meowcat.eclean.velocity

import com.velocitypowered.api.command.CommandSource
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import net.kyori.adventure.text.Component
import org.meowcat.eclean.velocity.publication.PublicationException
import org.slf4j.Logger
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.MissingResourceException
import java.util.UUID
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
    private val otherSources = mutableListOf<Pair<WeakReference<CommandSource>, String>>()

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
            send(source, text("command.usage"))
            send(source, text("command.usage-rollout"))
            return
        }
        if (!acceptingCommands()) {
            send(source, text("command.stopping"))
            return
        }
        try {
            executor.execute task@{
                if (!acceptingCommands()) return@task
                if (!authorized(source)) {
                    send(source, text("command.denied"))
                    return@task
                }
                val admin = runtime()
                if (admin == null) {
                    send(source, text("command.unavailable"))
                    return@task
                }
                try {
                    for (line in admin.execute(action, text, operator(source))) send(source, line)
                } catch (failure: PublicationException) {
                    val detail = try {
                        failure.reasonKey?.let { text("rejection.$it") }
                    } catch (_: MissingResourceException) {
                        null
                    } ?: failure.message ?: text("command.rejected-fallback")
                    send(source, text("command.rejected", detail))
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

    private fun operator(source: CommandSource): String = when {
        source === console -> "console"
        source is Player -> "player:${source.uniqueId}"
        else -> opaqueOperator(source)
    }

    @Synchronized
    private fun opaqueOperator(source: CommandSource): String {
        // Velocity has no portable account identity for other sources. Keep them distinct for
        // the lifetime of each source instance, without trusting a name, address or toString().
        otherSources.removeIf { (reference, _) -> reference.get() == null }
        return otherSources.firstOrNull { (reference, _) -> reference.get() === source }?.second
            ?: "source:${UUID.randomUUID()}".also { otherSources += WeakReference(source) to it }
    }

    private fun send(source: CommandSource, line: String) {
        source.sendMessage(Component.text(line))
    }
}
