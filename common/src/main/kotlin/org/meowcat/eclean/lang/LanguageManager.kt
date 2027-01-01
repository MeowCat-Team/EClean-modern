package org.meowcat.eclean.lang

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.meowcat.eclean.config.AtomicFiles
import org.meowcat.eclean.config.ConfigurationDiagnostic
import org.meowcat.eclean.util.placeholder
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

data class LanguageSnapshot(
    val language: String = "zh_cn",
    val templates: Map<String, String> = emptyMap(),
    val localizedTemplates: Map<String, Map<String, String>> = emptyMap(),
)

class LanguageManager(
    private val dataDirectory: Path,
    private val bundledLanguages: List<String> = BUNDLED_LOCALES,
    private val logger: (String) -> Unit = {},
) {
    @Volatile private var snapshot = LanguageSnapshot()
    private var readSnapshot: () -> LanguageSnapshot = { snapshot }
    private var writeSnapshot: (LanguageSnapshot) -> Unit = { snapshot = it }
    val currentLanguage: String get() = readSnapshot().language
    private val bundleCatalog by lazy {
        (bundledLanguages + DEFAULT_LOCALE + "en_us").distinct().associateWith { code ->
            flattenToMap(bundled(code) ?: error("Missing bundled language: $code"))
        }
    }

    /** The platform can publish config and language together through a single immutable state. */
    fun bindSnapshots(read: () -> LanguageSnapshot, write: (LanguageSnapshot) -> Unit) {
        readSnapshot = read
        writeSnapshot = write
    }

    operator fun get(key: String, vararg placeholder: Pair<String, Any?>): String =
        getFor(null, key, *placeholder)

    fun getOrNull(key: String, vararg placeholder: Pair<String, Any?>): String? =
        getOrNullFor(null, key, *placeholder)

    fun getFor(locale: String?, key: String, vararg placeholder: Pair<String, Any?>): String =
        getOrNullFor(locale, key, *placeholder) ?: key

    fun hasAnyTranslation(key: String): Boolean = readSnapshot().let { current ->
        key in current.templates || current.localizedTemplates.values.any { key in it }
    }

    /** Pure lookup: never loads files or modifies the server-wide language from a player request. */
    fun getOrNullFor(locale: String?, key: String, vararg placeholder: Pair<String, Any?>): String? =
        template(locale, key)?.placeholder(*placeholder)

    internal fun getPlainFor(locale: String?, key: String, vararg args: Pair<String, Any?>): String? {
        val values = args.toMap()
        return template(locale, key)?.let { format ->
            parameters.replace(format) { match -> values[match.groupValues[1]]?.toString() ?: match.value }
        }
    }

    private fun template(locale: String?, key: String): String? {
        val current = readSnapshot()
        val requested = locale?.let(::normalizeLocale)
        val primary = normalizeLocale(current.language)
        fun lookup(code: String): String? = if (code == primary) current.templates[key]
            else current.localizedTemplates[code]?.get(key)
        return if (requested == null || requested == primary) current.templates[key]
            else lookup(requested) ?: familyLocale(requested)?.takeIf { it != requested }?.let(::lookup)
                ?: current.templates[key]
    }

    /** Parsing a candidate never changes the active language. */
    fun prepare(language: String, persistMissing: Boolean = true): LanguageSnapshot {
        val code = normalizeLocale(language) ?: throw ConfigurationDiagnostic("diagnostic.error.locale",
            listOf("field" to "global.language"), "Invalid language name: $language")
        val directory = dataDirectory.resolve("lang")
        val target = directory.resolve("$code.yml")
        val legacy = dataDirectory.resolve("lang.yml")
        val overrides = localFiles(directory)
        val defaults = bundleCatalog[code] ?: familyLocale(code)?.let(bundleCatalog::get)
        val configFile = overrides[code]
        val source = when {
            configFile != null -> Files.readString(configFile, Charsets.UTF_8)
            Files.exists(legacy) -> Files.readString(legacy, Charsets.UTF_8)
            defaults != null -> bundled(code) ?: familyLocale(code)?.let(::bundled) ?: error("Missing bundled language: $code")
            else -> throw ConfigurationDiagnostic("diagnostic.error.missing_file", listOf("file" to "lang/$code.yml"),
                "Missing language file: lang/$code.yml")
        }
        // An invalid primary language rejects the configuration transaction. Invalid optional packs
        // are reported without preventing the other players (or the console) from using the plugin.
        val primary = try {
            merge(code, source, defaults ?: bundleCatalog.getValue(DEFAULT_LOCALE))
        } catch (error: Exception) {
            val file = configFile?.fileName?.let { "lang/$it" }
                ?: if (Files.exists(legacy)) "lang.yml" else "lang/$code.yml"
            throw ConfigurationDiagnostic("diagnostic.error.yaml",
                listOf("file" to file, "reason" to (error.message ?: error.javaClass.simpleName)),
                "$file: ${error.message}", error)
        }
        val localized = bundleCatalog.toMutableMap()
        overrides.filterKeys { it != code }.forEach { (other, file) ->
            try {
                val exact = bundleCatalog[other]
                val contract = exact ?: familyLocale(other)?.let(bundleCatalog::get) ?: primary
                localized[other] = merge(other, Files.readString(file, Charsets.UTF_8), exact.orEmpty(), contract)
            } catch (failure: Exception) {
                logger("Language $other: could not load ${file.fileName}; using fallback (${failure.message})")
            }
        }
        // Retain the original legacy file, including its comments and custom values.
        if (persistMissing && configFile == null) AtomicFiles.write(target, source)
        return LanguageSnapshot(code, primary, localized.toMap())
    }

    private fun localFiles(directory: Path): Map<String, Path> {
        if (!Files.isDirectory(directory)) return emptyMap()
        return Files.list(directory).use { paths ->
            val files = paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".yml") }
                .sorted().toList()
            buildMap {
                for (file in files) {
                    val name = file.fileName.toString().removeSuffix(".yml")
                    val code = normalizeLocale(name) ?: continue
                    // Prefer canonical filenames to alternatives such as fr-FR.yml.
                    if (code !in this || name == code) put(code, file)
                }
            }
        }
    }

    private fun merge(language: String, source: String, fallback: Map<String, String>,
                      contract: Map<String, String> = fallback): Map<String, String> {
        val user = flattenToMap(source).mapValues { (_, value) -> LegacyLangMigrator.legacyToMiniMessage(value) }
        // Only exact previous defaults are refreshed; server-customized wording remains intact.
        val previousDefaults = bundled("previous/$language")?.let(::flattenToMap).orEmpty()
        val compatible = user.filter { (key, value) ->
            val expected = contract[key]
            val valid = expected == null || parameterNames(value) == parameterNames(expected)
            if (!valid) logger("Language $language: placeholder mismatch at $key; using bundled translation")
            valid
        }
        val upgraded = compatible.mapValues { (key, value) ->
            if (value == previousDefaults[key]) fallback[key] ?: value
            else DefaultMessageMigrations.upgrade(key, value, fallback[key])
        }
        return fallback + upgraded
    }

    fun bundledSnapshot(language: String = DEFAULT_LOCALE): LanguageSnapshot {
        val code = requireNotNull(normalizeLocale(language))
        return LanguageSnapshot(code, bundleCatalog[code] ?: error("Missing bundled language: $code"), bundleCatalog)
    }

    fun publish(candidate: LanguageSnapshot) = writeSnapshot(candidate)
    fun load(language: String = "zh_cn") = publish(prepare(language))
    fun reload(language: String = "zh_cn") = load(language)
    @Synchronized fun put(key: String, value: String) {
        val previous = readSnapshot()
        publish(previous.copy(templates = previous.templates + (key to value)))
    }

    private fun bundled(language: String): String? =
        javaClass.classLoader.getResourceAsStream("lang/$language.yml")?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }

    internal fun flattenToMap(text: String): Map<String, String> {
        val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
        val root = Yaml(SafeConstructor(options)).load<Any?>(text)
        require(root is Map<*, *>) { "Language YAML must be a map" }
        val result = mutableMapOf<String, String>()
        fun flatten(node: Map<*, *>, prefix: String) {
            node.forEach { (key, value) ->
                require(key is String) { "Language keys must be strings" }
                val path = if (prefix.isEmpty()) key else "$prefix.$key"
                when (value) {
                    is Map<*, *> -> flatten(value, path)
                    is String -> {
                        require(path !in result) { "Duplicate language key: $path" }
                        result[path] = value
                    }
                    else -> error("Language value $path must be a string")
                }
            }
        }
        flatten(root, "")
        return result.toMap()
    }

    companion object {
        private const val DEFAULT_LOCALE = "zh_cn"
        val BUNDLED_LOCALES: List<String> = listOf(
            DEFAULT_LOCALE, "en_us", "zh_tw", "ja_jp", "ko_kr", "de_de", "fr_fr", "es_es", "pt_br", "ru_ru",
        )
        private val validLocale = Regex("[A-Za-z][A-Za-z0-9]*(?:[-_][A-Za-z0-9]+)*")
        private val parameters = Regex("\\{([A-Za-z0-9_]+)\\}")

        internal fun normalizeLocale(locale: String): String? =
            locale.takeIf { it.length in 2..32 && validLocale.matches(it) }?.lowercase(Locale.ROOT)?.replace('-', '_')

        private fun familyLocale(code: String): String? = when (code.substringBefore('_')) {
            "zh" -> if (code.split('_').any { it in setOf("hant", "tw", "hk", "mo") }) "zh_tw" else DEFAULT_LOCALE
            "en" -> "en_us"
            "ja" -> "ja_jp"
            "ko" -> "ko_kr"
            "de" -> "de_de"
            "fr" -> "fr_fr"
            "es" -> "es_es"
            "pt" -> "pt_br"
            "ru" -> "ru_ru"
            else -> null
        }

        private fun parameterNames(value: String) = parameters.findAll(value).map { it.groupValues[1] }.toSet()
    }
}
