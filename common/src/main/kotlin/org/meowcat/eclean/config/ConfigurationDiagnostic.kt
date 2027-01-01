package org.meowcat.eclean.config

import org.meowcat.eclean.lang.LanguageManager

/** A configuration diagnostic keeps a plain technical message for logs and a template for the recipient. */
internal class ConfigurationDiagnostic(
    val key: String,
    val values: List<Pair<String, Any?>> = emptyList(),
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)

fun configurationDetail(locale: String?, failure: Throwable, language: LanguageManager): String {
    val diagnostic = generateSequence(failure, Throwable::cause).take(12)
        .filterIsInstance<ConfigurationDiagnostic>().firstOrNull()
    if (diagnostic != null) {
        // The result is plain data embedded in an outer MiniMessage placeholder, not trusted markup.
        return language.getPlainFor(locale, diagnostic.key, *diagnostic.values.toTypedArray())
            ?: diagnostic.message.orEmpty()
    }
    return failure.message ?: failure.javaClass.simpleName
}
