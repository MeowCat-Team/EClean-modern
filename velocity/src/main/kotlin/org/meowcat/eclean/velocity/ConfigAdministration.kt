package org.meowcat.eclean.velocity

import org.meowcat.eclean.velocity.publication.BackendStatus
import org.meowcat.eclean.velocity.publication.PublicationPreview
import org.meowcat.eclean.velocity.publication.PublicationService
import org.meowcat.eclean.velocity.publication.PublicationSummary
import org.meowcat.eclean.velocity.transport.SyncHttpSettings
import java.time.Instant

internal class ConfigAdministration(
    private val publication: PublicationService,
    private val settings: SyncHttpSettings,
) {
    fun execute(action: ConfigAction, text: AdminMessages): List<String> = when (action) {
        ConfigAction.Preview -> describe(publication.preview(), text)
        is ConfigAction.Publish -> listOf(text("publication.published", describe(publication.publish(action.token), text)))
        is ConfigAction.PreviewRollback -> describe(publication.previewRollback(action.revision), text)
        is ConfigAction.Rollback -> listOf(text("publication.published", describe(publication.rollback(action.revision, action.token), text)))
        ConfigAction.Status -> status(text)
        ConfigAction.History -> history(text)
    }

    private fun describe(preview: PublicationPreview, text: AdminMessages): List<String> = buildList {
        val rollbackOf = preview.rollbackOf
        val active = preview.baseRevision ?: text("value.none")
        if (rollbackOf == null) add(text("preview.draft", active)) else add(text("preview.rollback", rollbackOf, active))
        add(text("preview.targets", listed(preview.targetServerIds, text)))
        add(text("preview.excluded", listed(preview.excludedServerIds, text)))
        add(text("preview.sections", listed(preview.managedSections, text)))
        var detailBudget = 40
        var omittedDetails = 0
        for (change in preview.changes) {
            val sections = if (change.sections.isEmpty()) "" else " (${listed(change.sections, text)})"
            add("  ${change.serverId}: ${text("change.${change.kind.name.lowercase()}")}$sections")
            val shown = change.details.take(detailBudget)
            for (detail in shown) add("    $detail")
            detailBudget -= shown.size
            omittedDetails += change.details.size - shown.size
        }
        if (omittedDetails > 0) {
            val key = if (rollbackOf == null) "preview.truncated-draft" else "preview.truncated-rollback"
            add("  ${text(key, omittedDetails)}")
        }
        val confirm = if (rollbackOf == null) "publish" else "rollback $rollbackOf"
        add(text("preview.confirm", "/${ConfigCommandRouter.ALIAS} config $confirm ${preview.token}"))
    }

    private fun describe(summary: PublicationSummary, text: AdminMessages): String = buildString {
        append(text("publication.revision", summary.revision, displayTime(summary.publishedAtEpochMillis)))
        summary.rollbackOf?.let { append(text("publication.rollback", it)) }
        append(text("publication.targets", listed(summary.targetServerIds, text)))
    }

    private fun history(text: AdminMessages): List<String> {
        val history = publication.history().sortedByDescending { it.revision }
        if (history.isEmpty()) return listOf(text("history.empty"))
        return listOf(text("history.heading")) + history.map { describe(it, text) }
    }

    private fun status(text: AdminMessages): List<String> = buildList {
        val transport = if (settings.enabled) {
            text(if (settings.tls) "status.pull.https" else "status.pull.http", settings.bind)
        } else text("status.pull.disabled")
        add(text("status.pull", transport))
        val revision = publication.history().maxOfOrNull { it.revision }
        add(text("status.active", revision ?: text("value.none")))
        val backends = publication.status()
        if (backends.isEmpty()) add(text("status.no-backends"))
        else for (backend in backends) add(describe(backend, text))
    }

    private fun describe(backend: BackendStatus, text: AdminMessages): String = buildString {
        val none = text("value.none")
        append(text("backend.target", backend.serverId, text("backend.state.${backend.state.name.lowercase()}"), backend.targetRevision ?: none))
        append(text("backend.applied", backend.appliedRevision ?: none))
        backend.lastCheckEpochMillis?.let { append(text("backend.last-check", displayTime(it))) }
        backend.outcome?.let { append(text("backend.report", text("backend.outcome.${it.name.lowercase()}"), backend.reportedRevision ?: none)) }
        backend.code?.let { append(" [$it]") }
    }

    private fun listed(values: List<String>, text: AdminMessages): String = if (values.isEmpty()) text("value.none") else values.joinToString(", ")

    private fun displayTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()
}
