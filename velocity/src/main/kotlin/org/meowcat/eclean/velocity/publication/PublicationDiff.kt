package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val MAX_DETAILS = 12
private const val MAX_DETAIL_LENGTH = 150
private val important = listOf(
    "drop.enabled", "living.enabled", "chunkDensity.enabled", "trashcan.enabled",
    "cleanup.intervalSeconds", "cleanup.cron", "cleanup.alertEnabled", "cleanup.alertEntityThreshold",
    "cleanup.alertCheckIntervalSeconds", "chunkDensity.alertThreshold", "trashcan.clearIntervalSeconds",
)
private val identifier = Regex("[a-zA-Z][a-zA-Z0-9_]{0,39}")
private val safeKey = Regex("[a-zA-Z0-9_:.+*?~^$()|\\[\\]-]{1,40}")
private val safeCron = Regex("[0-9a-zA-Z*?/LW#, -]{1,64}")
private val modes = setOf("keep-matching", "remove-matching")

/** Bounded, plain-text field diffs. Do not dump arbitrary text or collection contents. */
internal fun policyChanges(before: JsonObject?, after: JsonObject?): List<String> {
    val lines = ArrayList<String>(MAX_DETAILS)
    var count = 0
    fun add(line: String) {
        count++
        if (lines.size < MAX_DETAILS) lines += if (line.length <= MAX_DETAIL_LENGTH) line else line.take(MAX_DETAIL_LENGTH - 1) + "…"
    }

    fun at(root: JsonObject?, path: String): JsonElement? = path.split('.').fold(root as JsonElement?) { value, name ->
        (value as? JsonObject)?.get(name)
    }

    fun changes(path: String, old: JsonElement?, new: JsonElement?) {
        if (old is JsonObject || new is JsonObject) {
            val oldObject = old as? JsonObject
            val newObject = new as? JsonObject
            val oldKeys = oldObject?.keys.orEmpty()
            val newKeys = newObject?.keys.orEmpty()
            if (oldKeys == newKeys && oldKeys.toList() != newKeys.toList()) add("$path: field order changed")
            if (oldKeys.isEmpty() && newKeys.isEmpty() && old != new) {
                add("$path: ${display(path, old)} → ${display(path, new)}")
            }
            for (key in oldKeys + newKeys) {
                val nestedPath = if (path.isEmpty()) key else when {
                    identifier.matches(key) -> "$path.$key"
                    safeKey.matches(key) -> "$path[\"$key\"]"
                    else -> "$path[redacted key]"
                }
                changes(nestedPath, oldObject?.get(key), newObject?.get(key))
            }
        } else if ((old == null) != (new == null) || old?.toString() != new?.toString()) {
            if (path in important) return
            add("$path: ${display(path, old)} → ${display(path, new)}")
        }
    }

    for (path in important) {
        val old = at(before, path)
        val new = at(after, path)
        if (old != new) add("$path: ${display(path, old)} → ${display(path, new)}")
    }
    changes("", before, after)
    if (count > MAX_DETAILS) lines[MAX_DETAILS - 1] = "… ${count - (MAX_DETAILS - 1)} more field changes"
    return lines
}

private fun display(path: String, value: JsonElement?): String = when (value) {
    null -> "—"
    JsonNull -> "null"
    is JsonObject -> "(${value.size} fields)"
    is JsonArray -> "(${value.size} list entries)"
    is JsonPrimitive -> when {
        !value.isString -> value.content
        path == "cleanup.cron" && safeCron.matches(value.content) -> value.content
        path.endsWith(".mode") && value.content in modes -> value.content
        else -> "(text, ${value.content.length} characters)"
    }
}
