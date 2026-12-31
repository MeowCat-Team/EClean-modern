package org.meowcat.eclean.feature.trashcan

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.GZIPInputStream

/** Vanilla item/block names for trash search, independent of EClean's own menu language. */
object ItemSearchLanguages {
    private const val RESOURCE_PREFIX = "/eclean/trash-search/"
    private const val CACHE_SIZE = 16
    private val localeCode = Regex("[A-Za-z0-9]+(?:[_-][A-Za-z0-9]+)*")
    private val cache = LinkedHashMap<String, Map<String, String>>(CACHE_SIZE, 0.75f, true)

    private data class Span(val offset: Int, val length: Int)
    private data class Archive(val keys: List<String>, val members: ByteArray)

    private fun resource(name: String) = ItemSearchLanguages::class.java.getResourceAsStream(RESOURCE_PREFIX + name)

    private val locales: Map<String, Span> by lazy {
        try {
            resource("locales.tsv")?.bufferedReader()?.useLines { lines ->
                buildMap {
                    for (line in lines) {
                        val fields = line.split('\t')
                        if (fields.size != 3) continue
                        val offset = fields[1].toIntOrNull() ?: continue
                        val length = fields[2].toIntOrNull() ?: continue
                        if (offset >= 0 && length > 0) put(fields[0], Span(offset, length))
                    }
                }
            }.orEmpty()
        } catch (_: IOException) {
            emptyMap()
        }
    }

    private val archive: Archive? by lazy {
        try {
            val keys = resource("keys.txt")?.bufferedReader()?.use { it.readLines() } ?: return@lazy null
            val members = resource("names.bin")?.use { it.readBytes() } ?: return@lazy null
            Archive(keys, members)
        } catch (_: IOException) {
            null
        }
    }

    /** Unknown locales return an empty map. Call with `en_us` separately for fallback names. */
    fun names(locale: String): Map<String, String> {
        if (locale.length !in 1..32 || !localeCode.matches(locale)) return emptyMap()
        val canonical = locale.lowercase(Locale.ROOT).replace('-', '_')
        val span = locales[canonical] ?: return emptyMap()
        return synchronized(cache) {
            cache[canonical]?.let { return@synchronized it }
            val names = readNames(span)
            cache[canonical] = names
            if (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
            names
        }
    }

    private fun readNames(span: Span): Map<String, String> {
        val (keys, members) = archive ?: return emptyMap()
        if (span.length > members.size - span.offset) return emptyMap()
        return try {
            val names = GZIPInputStream(ByteArrayInputStream(members, span.offset, span.length)).bufferedReader().use {
                Json.decodeFromString<List<String?>>(it.readText())
            }
            if (names.size != keys.size) return emptyMap()
            buildMap(keys.size) {
                for (index in keys.indices) names[index]?.let { put(keys[index], it) }
            }
        } catch (_: IOException) {
            emptyMap()
        } catch (_: SerializationException) {
            emptyMap()
        }
    }
}
