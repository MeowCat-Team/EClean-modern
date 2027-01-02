package org.meowcat.eclean.velocity

import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.velocity.ConfigAction.RolloutAction
import org.meowcat.eclean.velocity.publication.BackendStatus
import org.meowcat.eclean.velocity.publication.PublicationPreview
import org.meowcat.eclean.velocity.publication.PublicationService
import org.meowcat.eclean.velocity.publication.PublicationSummary
import org.meowcat.eclean.velocity.publication.RolloutStage
import org.meowcat.eclean.velocity.publication.RolloutStatus
import org.meowcat.eclean.velocity.transport.SyncHttpSettings
import java.time.Instant

internal class ConfigAdministration(
    private val publication: PublicationService,
    private val settings: SyncHttpSettings,
) {
    fun execute(action: ConfigAction, text: AdminMessages, operator: String): List<String> = when (action) {
        ConfigAction.Preview -> describe(publication.preview(), text)
        is ConfigAction.Publish -> listOf(text("publication.published", describe(publication.publish(action.token, operator), text)))
        is ConfigAction.PreviewRollback -> describe(publication.previewRollback(action.revision), text)
        is ConfigAction.Rollback -> listOf(text("publication.published", describe(publication.rollback(action.revision, action.token, operator), text)))
        ConfigAction.Status -> status(text)
        ConfigAction.History -> history(text)
        is ConfigAction.HistoryRevision -> historyRevision(action.revision, text)
        is RolloutAction -> rollout(action, text, operator)
    }

    private fun rollout(action: RolloutAction, text: AdminMessages, operator: String): List<String> = when (action) {
        is RolloutAction.Preview -> describe(publication.previewRollout(action.canaries), text,
            "start ${action.canaries.sorted().joinToString(",")}")
        is RolloutAction.Start -> describeTransition(publication.startRollout(action.canaries, action.token, operator), text)
        RolloutAction.Status -> rolloutStatus(text)
        RolloutAction.PreviewPromotion -> describe(publication.previewPromotion(), text, "promote")
        is RolloutAction.Promote -> describeTransition(publication.promoteRollout(action.token, operator), text)
        RolloutAction.PreviewRollback -> describe(publication.previewRolloutRollback(), text, "rollback")
        is RolloutAction.Rollback -> describeTransition(publication.rollbackRollout(action.token, operator), text)
    }

    private fun describe(preview: PublicationPreview, text: AdminMessages, rolloutCommand: String? = null): List<String> = buildList {
        val rollbackOf = preview.rollbackOf
        val active = preview.baseRevision ?: text("value.none")
        val stage = preview.rolloutStage
        if (stage != null) {
            add(text("rollout.preview", stageName(stage, text), active))
            add(text("rollout.preview.targets", listed(preview.targetServerIds, text)))
            add(text("rollout.preview.untouched", listed(preview.untouchedServerIds, text)))
        } else {
            if (rollbackOf == null) add(text("preview.draft", active)) else add(text("preview.rollback", rollbackOf, active))
            add(text("preview.targets", listed(preview.targetServerIds, text)))
        }
        add(text("preview.excluded", listed(preview.excludedServerIds, text)))
        add(text("preview.sections", listed(preview.managedSections, text)))
        var detailBudget = MAX_DIFF_LINES
        var omittedDetails = 0
        val untouched = preview.untouchedServerIds.toSet()
        for (change in preview.changes) {
            val sections = if (change.sections.isEmpty()) "" else " (${listed(change.sections, text)})"
            val deferred = if (stage == RolloutStage.CANARY && change.serverId in untouched) text("rollout.preview.deferred") else ""
            add("  ${change.serverId}: ${text("change.${change.kind.name.lowercase()}")}$sections$deferred")
            val shown = change.details.take(detailBudget)
            for (detail in shown) add("    $detail")
            detailBudget -= shown.size
            omittedDetails += change.details.size - shown.size
        }
        if (omittedDetails > 0) {
            val key = when {
                stage != null -> "rollout.diff.truncated"
                rollbackOf == null -> "preview.truncated-draft"
                else -> "preview.truncated-rollback"
            }
            add("  ${text(key, omittedDetails)}")
        }
        val confirm = when {
            rolloutCommand != null -> "rollout $rolloutCommand"
            rollbackOf == null -> "publish"
            else -> "rollback $rollbackOf"
        }
        add(text("preview.confirm", "/${ConfigCommandRouter.ALIAS} config $confirm ${preview.token}"))
    }

    private fun describe(summary: PublicationSummary, text: AdminMessages): String = buildString {
        append(text("publication.revision", summary.revision, displayTime(summary.publishedAtEpochMillis)))
        summary.rollbackOf?.let { append(text("publication.rollback", it)) }
        summary.actor?.let { append(text("publication.actor", actorName(it, text))) }
        summary.rolloutStage?.let { append(text("publication.stage", stageName(it, text), summary.rolloutStartRevision ?: summary.revision)) }
        append(text("publication.targets", listed(summary.targetServerIds, text)))
    }

    private fun describeTransition(summary: PublicationSummary, text: AdminMessages): List<String> = buildList {
        add(text("publication.published", describe(summary, text)))
        addAll(describeChangedFields(summary.changedFields, text))
    }

    private fun rolloutStatus(text: AdminMessages): List<String> = buildList {
        val status = publication.rolloutStatus()
        if (status == null) {
            add(text("rollout.status.empty"))
            return@buildList
        }
        add(text("rollout.status.stage", stageName(status.stage, text), status.revision, actorName(status.actor, text)))
        add(text("rollout.status.started", status.startRevision, actorName(status.startedBy, text)))
        add(text("rollout.status.canaries", listed(status.canaries.sorted(), text)))
        add(text("rollout.status.remaining", listed(status.remaining.sorted(), text)))
        if (status.stage == RolloutStage.CANARY) add(text("rollout.status.awaiting", listed(status.awaiting.sorted(), text)))
        add(text(if (status.rollbackAvailable) "rollout.status.rollback-available" else "rollout.status.rollback-unavailable"))
        val backends = status.backends.associateBy(BackendStatus::serverId)
        for (serverId in (status.canaries + status.remaining).sorted()) {
            val backend = backends[serverId]
            add(if (backend == null) text("rollout.backend.unenrolled", serverId) else describeRolloutBackend(backend, status, text))
        }
        addAll(describeChangedFields(status.changedFields, text))
    }

    private fun describeChangedFields(fields: List<String>, text: AdminMessages): List<String> = buildList {
        if (fields.isNotEmpty()) add(text("rollout.diff.heading"))
        for (field in fields.take(MAX_DIFF_LINES)) add("  $field")
        if (fields.size > MAX_DIFF_LINES) add(text("rollout.diff.truncated", fields.size - MAX_DIFF_LINES))
    }

    private fun describeRolloutBackend(backend: BackendStatus, rollout: RolloutStatus, text: AdminMessages): String = buildString {
        val canary = backend.serverId in rollout.canaries
        val expectedRevision = when (rollout.stage) {
            RolloutStage.CANARY, RolloutStage.ABORTED -> rollout.revision.takeIf { canary }
            RolloutStage.PROMOTED -> if (canary) rollout.startRevision else rollout.revision
            RolloutStage.ROLLED_BACK -> rollout.revision
        }
        val target = backend.targetRevision
        val state = when {
            target == null -> "not-targeted"
            expectedRevision == null -> "retained"
            target > expectedRevision -> "superseded"
            target != expectedRevision -> "retained"
            backend.reportedRevision == target && backend.outcome == SyncOutcome.REJECTED -> "rejected"
            backend.appliedRevision == target -> "applied"
            else -> "waiting"
        }
        val none = text("value.none")
        append(text("backend.target", backend.serverId, text("rollout.backend.$state"), target ?: none))
        append(text("backend.applied", backend.appliedRevision ?: none))
        backend.lastCheckEpochMillis?.let { append(text("backend.last-check", displayTime(it))) }
        if (state == "rejected") backend.code?.let { append(" [$it]") }
    }

    private fun history(text: AdminMessages): List<String> {
        val history = publication.history().sortedByDescending { it.revision }
        if (history.isEmpty()) return listOf(text("history.empty"))
        return listOf(text("history.heading")) + history.map { describe(it, text) }
    }

    private fun historyRevision(revision: Long, text: AdminMessages): List<String> {
        val summary = publication.history().firstOrNull { it.revision == revision }
            ?: return listOf(text("history.not-found", revision))
        return listOf(describe(summary, text)) + describeChangedFields(summary.changedFields, text)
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

    private fun stageName(stage: RolloutStage, text: AdminMessages): String = text("rollout.stage.${stage.name.lowercase()}")

    private fun actorName(actor: String, text: AdminMessages): String = when {
        actor == "console" -> text("operator.console")
        actor.startsWith("player:") -> text("operator.player", actor.substringAfter(':'))
        actor.startsWith("source:") -> text("operator.source", actor.substringAfter(':'))
        else -> text("value.none")
    }

    private fun displayTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    private companion object {
        const val MAX_DIFF_LINES = 40
    }
}
