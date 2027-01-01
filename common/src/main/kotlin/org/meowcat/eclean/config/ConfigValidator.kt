package org.meowcat.eclean.config

import com.cronutils.model.CronType
import com.cronutils.model.definition.CronDefinitionBuilder
import com.cronutils.parser.CronParser
import org.meowcat.eclean.lang.LanguageManager

/** Reject ambiguous or unsafe values before any runtime state is changed. */
object ConfigValidator {
    fun validate(bundle: ConfigBundle): ConfigBundle = (if (bundle.cleanup.cron?.isBlank() == true)
        bundle.copy(cleanup = bundle.cleanup.copy(cron = null)) else bundle).also { c ->
        fun range(path: String, value: Long, min: Long, max: Long) {
            if (value !in min..max) invalid("diagnostic.error.range", "$path must be between $min and $max",
                "field" to path, "min" to min, "max" to max)
        }
        fun positive(path: String, value: Long) = range(path, value, 1, Long.MAX_VALUE / 2000)
        fun distance(path: String, value: Double?) {
            if (value != null && (!value.isFinite() || value < 0)) {
                invalid("diagnostic.error.distance", "$path must be a finite non-negative distance", "field" to path)
            }
        }
        fun nonnegative(path: String, value: Long) {
            if (value < 0) invalid("diagnostic.error.nonnegative", "$path must be non-negative", "field" to path)
        }
        if (LanguageManager.normalizeLocale(c.global.language) == null) {
            invalid("diagnostic.error.locale", "global.language must be a locale name, not a path", "field" to "global.language")
        }
        nonnegative("global.debugCooldownMillis", c.global.debugCooldownMillis)
        positive("cleanup.intervalSeconds", c.cleanup.intervalSeconds)
        positive("cleanup.alertCheckIntervalSeconds", c.cleanup.alertCheckIntervalSeconds)
        nonnegative("cleanup.alertEntityThreshold", c.cleanup.alertEntityThreshold.toLong())
        c.cleanup.cron?.let { expression ->
            try { CronParser(CronDefinitionBuilder.instanceDefinitionFor(CronType.QUARTZ)).parse(expression).validate() }
            catch (error: Exception) { throw ConfigurationDiagnostic("diagnostic.error.cron",
                listOf("reason" to (error.message ?: error.javaClass.simpleName)),
                "cleanup.cron: ${error.message}", error) }
            if (c.perWorld.worlds.values.any { it.intervalSeconds != null }) {
                invalid("diagnostic.error.cron_conflict", "perWorld.intervalSeconds cannot be combined with cleanup.cron")
            }
        }
        distance("drop.maxDistance", c.drop.maxDistance)
        distance("living.maxDistance", c.living.maxDistance)
        c.drop.typeRules.forEach { (type, rule) -> distance("drop.typeRules.$type.maxDistance", rule.maxDistance) }
        c.living.typeRules.forEach { (type, rule) -> distance("living.typeRules.$type.maxDistance", rule.maxDistance) }
        nonnegative("chunkDensity.alertThreshold", c.chunkDensity.alertThreshold.toLong())
        c.chunkDensity.entityLimits.forEach { (pattern, limit) -> nonnegative("chunkDensity.entityLimits.$pattern", limit.toLong()) }
        c.trashcan.clearIntervalSeconds?.let { positive("trashcan.clearIntervalSeconds", it) }
        c.perWorld.worlds.forEach { (name, rule) ->
            if (name.isBlank()) invalid("diagnostic.error.blank_world", "perWorld.worlds contains a blank world name")
            rule.intervalSeconds?.let { positive("perWorld.$name.intervalSeconds", it) }
            distance("perWorld.$name.dropMaxDistance", rule.dropMaxDistance)
            distance("perWorld.$name.livingMaxDistance", rule.livingMaxDistance)
        }
        val scheduler = c.advanced.scheduler
        range("advanced.scheduler.chunkScanBatchSize", scheduler.chunkScanBatchSize.toLong(), 1, 1000)
        range("advanced.scheduler.chunkScanIntervalTicks", scheduler.chunkScanIntervalTicks, 1, 1200)
        range("advanced.scheduler.cleanupTickIntervalTicks", scheduler.cleanupTickIntervalTicks, 1, 1200)
        range("advanced.scheduler.trashcanTickIntervalTicks", scheduler.trashcanTickIntervalTicks, 1, 1200)
        val color = Regex("<(?:#[0-9a-fA-F]{6}|black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|dark_gray|blue|green|aqua|red|light_purple|yellow|white)>")
        listOf(c.advanced.menu.primaryColor, c.advanced.menu.secondaryColor, c.advanced.menu.accentColor).forEach {
            if (!color.matches(it)) invalid("diagnostic.error.menu_color", "advanced.menu colors must be a single MiniMessage color tag")
        }
    }

    private fun invalid(key: String, detail: String, vararg values: Pair<String, Any?>): Nothing =
        throw ConfigurationDiagnostic(key, values.toList(), detail)
}
