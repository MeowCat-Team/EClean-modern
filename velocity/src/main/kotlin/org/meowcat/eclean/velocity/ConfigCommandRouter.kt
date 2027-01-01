package org.meowcat.eclean.velocity

internal sealed interface ConfigAction {
    data object Preview : ConfigAction
    class Publish(val token: String) : ConfigAction
    data class PreviewRollback(val revision: Long) : ConfigAction
    class Rollback(val revision: Long, val token: String) : ConfigAction
    data object Status : ConfigAction
    data object History : ConfigAction
}

internal object ConfigCommandRouter {
    const val ALIAS = "eclnetwork"
    const val PERMISSION = "eclean.network.config"
    const val USAGE = "/eclnetwork config preview | publish <token> | rollback <revision> [token] | status | history"
    private val subcommands = listOf("preview", "publish", "rollback", "status", "history")

    fun parse(arguments: List<String>): ConfigAction? {
        if (!"config".equals(arguments.firstOrNull(), ignoreCase = true)) return null
        return when (val action = subcommands.firstOrNull { it.equals(arguments.getOrNull(1), ignoreCase = true) }) {
            "preview", "status", "history" -> if (arguments.size == 2) {
                when (action) {
                    "preview" -> ConfigAction.Preview
                    "status" -> ConfigAction.Status
                    else -> ConfigAction.History
                }
            } else null
            "publish" -> if (arguments.size == 3 && validToken(arguments[2])) {
                ConfigAction.Publish(arguments[2])
            } else null
            "rollback" -> {
                if (arguments.size !in 3..4) return null
                val revisionText = arguments[2]
                if (revisionText.isEmpty() || revisionText.any { it !in '0'..'9' }) return null
                val revision = revisionText.toLongOrNull()?.takeIf { it > 0 } ?: return null
                if (arguments.size == 3) ConfigAction.PreviewRollback(revision)
                else if (validToken(arguments[3])) ConfigAction.Rollback(revision, arguments[3])
                else null
            }
            else -> null
        }
    }

    fun suggest(arguments: List<String>): List<String> = when {
        arguments.size <= 1 -> listOf("config").filter { it.startsWith(arguments.firstOrNull().orEmpty(), ignoreCase = true) }
        arguments.size == 2 && "config".equals(arguments[0], ignoreCase = true) ->
            subcommands.filter { it.startsWith(arguments[1], ignoreCase = true) }
        else -> emptyList() // Never suggest tokens or revisions.
    }

    private fun validToken(token: String): Boolean = token.length in 1..256 && token.all { it in '!'..'~' }
}
