package org.meowcat.eclean.velocity

import org.meowcat.eclean.sync.SyncWire
import org.meowcat.eclean.velocity.publication.MAX_BACKENDS

internal sealed interface ConfigAction {
    data object Preview : ConfigAction
    class Publish(val token: String) : ConfigAction
    data class PreviewRollback(val revision: Long) : ConfigAction
    class Rollback(val revision: Long, val token: String) : ConfigAction
    data object Status : ConfigAction
    data object History : ConfigAction
    data class HistoryRevision(val revision: Long) : ConfigAction

    sealed interface RolloutAction : ConfigAction {
        data class Preview(val canaries: Set<String>) : RolloutAction
        class Start(val canaries: Set<String>, val token: String) : RolloutAction
        data object Status : RolloutAction
        data object PreviewPromotion : RolloutAction
        class Promote(val token: String) : RolloutAction
        data object PreviewRollback : RolloutAction
        class Rollback(val token: String) : RolloutAction
    }
}

internal object ConfigCommandRouter {
    const val ALIAS = "eclnetwork"
    const val PERMISSION = "eclean.network.config"
    private val subcommands = listOf("preview", "publish", "rollback", "status", "history", "rollout")
    private val rolloutSubcommands = listOf("preview", "start", "status", "promote", "rollback")

    fun parse(arguments: List<String>): ConfigAction? {
        if (!"config".equals(arguments.firstOrNull(), ignoreCase = true)) return null
        return when (subcommands.firstOrNull { it.equals(arguments.getOrNull(1), ignoreCase = true) }) {
            "preview" -> ConfigAction.Preview.takeIf { arguments.size == 2 }
            "status" -> ConfigAction.Status.takeIf { arguments.size == 2 }
            "history" -> when (arguments.size) {
                2 -> ConfigAction.History
                3 -> parseRevision(arguments[2])?.let { ConfigAction.HistoryRevision(it) }
                else -> null
            }
            "publish" -> if (arguments.size == 3 && validToken(arguments[2])) {
                ConfigAction.Publish(arguments[2])
            } else null
            "rollback" -> {
                if (arguments.size !in 3..4) return null
                val revision = parseRevision(arguments[2]) ?: return null
                if (arguments.size == 3) ConfigAction.PreviewRollback(revision)
                else if (validToken(arguments[3])) ConfigAction.Rollback(revision, arguments[3])
                else null
            }
            "rollout" -> parseRollout(arguments)
            else -> null
        }
    }

    private fun parseRollout(arguments: List<String>): ConfigAction.RolloutAction? = when (
        rolloutSubcommands.firstOrNull { it.equals(arguments.getOrNull(2), ignoreCase = true) }
    ) {
        "preview" -> if (arguments.size == 4) {
            parseCanaries(arguments[3])?.let { ConfigAction.RolloutAction.Preview(it) }
        } else null
        "start" -> if (arguments.size == 5 && validToken(arguments[4])) {
            parseCanaries(arguments[3])?.let { ConfigAction.RolloutAction.Start(it, arguments[4]) }
        } else null
        "status" -> ConfigAction.RolloutAction.Status.takeIf { arguments.size == 3 }
        "promote" -> when {
            arguments.size == 3 -> ConfigAction.RolloutAction.PreviewPromotion
            arguments.size == 4 && validToken(arguments[3]) -> ConfigAction.RolloutAction.Promote(arguments[3])
            else -> null
        }
        "rollback" -> when {
            arguments.size == 3 -> ConfigAction.RolloutAction.PreviewRollback
            arguments.size == 4 && validToken(arguments[3]) -> ConfigAction.RolloutAction.Rollback(arguments[3])
            else -> null
        }
        else -> null
    }

    fun suggest(arguments: List<String>): List<String> = when {
        arguments.size <= 1 -> listOf("config").filter { it.startsWith(arguments.firstOrNull().orEmpty(), ignoreCase = true) }
        arguments.size == 2 && "config".equals(arguments[0], ignoreCase = true) ->
            subcommands.filter { it.startsWith(arguments[1], ignoreCase = true) }
        arguments.size == 3 && "config".equals(arguments[0], ignoreCase = true) &&
            "rollout".equals(arguments[1], ignoreCase = true) ->
            rolloutSubcommands.filter { it.startsWith(arguments[2], ignoreCase = true) }
        else -> emptyList() // Never suggest credentials, revisions, or enrollment data.
    }

    private fun parseCanaries(value: String): Set<String>? {
        // With 64 characters per ID, this is the largest list that could match enrollment.
        if (value.length !in 1 until MAX_BACKENDS * 65) return null
        val ids = value.split(',', limit = MAX_BACKENDS + 1)
        if (ids.size > MAX_BACKENDS || !ids.all(SyncWire::validServerId)) return null
        return ids.toSet().takeIf { it.size == ids.size }
    }

    private fun parseRevision(value: String): Long? {
        if (value.isEmpty() || value.any { it !in '0'..'9' }) return null
        return value.toLongOrNull()?.takeIf { it > 0 }
    }

    private fun validToken(token: String): Boolean = token.length in 1..256 && token.all { it in '!'..'~' }
}
