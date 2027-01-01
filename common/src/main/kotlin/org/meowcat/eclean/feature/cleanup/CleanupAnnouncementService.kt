package org.meowcat.eclean.feature.cleanup

import org.meowcat.eclean.common.api.MessageSender
import org.meowcat.eclean.common.api.ServerInfo
import org.meowcat.eclean.util.miniMessage

/**
 * Broadcasts cleanup countdown and finish messages.
 *
 * This is platform-agnostic: all configuration values are supplied as
 * functions by the loader so common does not depend on a paper-specific
 * config singleton.
 */
class CleanupAnnouncementService(
    private val messageSender: MessageSender,
    private val serverInfo: ServerInfo,
    private val prefixProvider: (String?) -> String,
    private val countdownMessageProvider: (String?, Long) -> String?,
    private val shouldBroadcastWhenNoPlayers: () -> Boolean,
    private val countdownAvailable: (Long) -> Boolean = { true },
) {
    fun announceCountdown(remainingSeconds: Long) {
        if (countdownAvailable(remainingSeconds)) {
            broadcast { locale -> countdownMessageProvider(locale, remainingSeconds) }
        }
    }

    fun announceFinish(render: (String?) -> String?) = broadcast(render)

    private fun broadcast(render: (String?) -> String?) {
        if (!serverInfo.hasOnlinePlayers && !shouldBroadcastWhenNoPlayers()) return
        messageSender.broadcastLocalized { locale ->
            val message = render(locale)?.takeUnless(String::isBlank) ?: return@broadcastLocalized null
            miniMessage.deserialize("${prefixProvider(locale)} $message")
        }
    }
}
