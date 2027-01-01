package org.meowcat.eclean.command

import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.feature.cleanup.CleanupHistoryService
import org.meowcat.eclean.util.miniMessage
import org.meowcat.eclean.util.richText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val historySources = setOf("internal", "command", "scheduled", "menu")
private val historyKinds = setOf("all", "drop", "living", "density", "trash")

/**
 * Platform-agnostic history command handler.
 */
fun historyCommandHandler(
    messageProvider: MessageProvider,
    history: CleanupHistoryService,
): (CommonCommandSender, Array<out String>) -> Boolean {
    fun execute(sender: CommonCommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission(Permissions.HISTORY)) {
            sender.sendMessage(miniMessage.deserialize(messageProvider.get("command.no_permission")))
            return true
        }
        if (args.size > 2) {
            sender.sendMessage(miniMessage.deserialize(messageProvider.get("command.usage.history")))
            return true
        }
        val rawLimit = args.getOrNull(1)
        val limit = when {
            rawLimit == null -> 10
            rawLimit.toIntOrNull() in 1..100 -> rawLimit.toInt()
            else -> {
                sender.sendMessage(
                    miniMessage.deserialize(messageProvider.get("command.invalid.number", "number" to rawLimit))
                )
                return true
            }
        }
        val records = history.recent(limit)
        if (records.isEmpty()) {
            sender.sendMessage(miniMessage.deserialize(messageProvider.get("command.history_empty")))
            return true
        }
        sender.sendMessage(miniMessage.deserialize(messageProvider.get("command.history_header")))
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        val unspecified = messageProvider.get("command.history.unspecified").richText()
        records.forEach { record ->
            val source = record.context.source
            val kind = record.kind
            val line = messageProvider.get(
                "command.history_line",
                "time" to format.format(Date(record.timestamp)),
                "drop" to record.drop,
                "living" to record.living,
                "chunk" to record.chunk,
                "world" to (record.worldName ?: unspecified),
                "kind" to (if (kind in historyKinds) messageProvider.get("command.history.kind.$kind").richText() else kind),
                "source" to (if (source in historySources) messageProvider.get("command.history.source.$source").richText() else source),
                "actor" to (record.context.actor ?: unspecified),
                "failed" to record.failed,
                "skipped" to record.skippedChunks,
                "status" to messageProvider.get(if (record.incomplete) "common.incomplete" else "common.complete").richText(),
                "scope" to (record.scope ?: unspecified),
                "revision" to record.configRevision,
                "duration" to (record.timestamp - record.context.startedAt).coerceAtLeast(0),
                "trash" to record.trashItems,
            )
            sender.sendMessage(miniMessage.deserialize(line))
        }
        return true
    }
    return { sender, args -> execute(sender, args) }
}
