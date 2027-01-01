package org.meowcat.eclean.velocity

import java.text.MessageFormat
import java.util.Locale
import java.util.ResourceBundle

internal class AdminMessages(private val bundle: ResourceBundle) {
    operator fun invoke(key: String, vararg args: Any): String {
        val pattern = bundle.getString(key)
        if (args.isEmpty()) return pattern
        // Keep command revisions and confirmation tokens literal, never locale-formatted numbers.
        return MessageFormat(pattern, bundle.locale).format(args.map { it.toString() }.toTypedArray())
    }
}

/** Preload both resources on the configuration worker, not on the command dispatch thread. */
internal class AdminMessageCatalog {
    private val english = load(Locale.ROOT)
    private val chinese = load(Locale.SIMPLIFIED_CHINESE)

    fun forLocale(locale: Locale?): AdminMessages =
        if (locale?.language == "zh" && locale.script != "Hant" && locale.country !in setOf("TW", "HK", "MO")) chinese else english

    private fun load(locale: Locale): AdminMessages = AdminMessages(ResourceBundle.getBundle(
        "config-sync.messages",
        locale,
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES),
    ))
}
