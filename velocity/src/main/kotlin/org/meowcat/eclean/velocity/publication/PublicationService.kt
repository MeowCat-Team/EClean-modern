package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.meowcat.eclean.config.AtomicFiles
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncOutcome
import org.meowcat.eclean.sync.SyncReport
import org.meowcat.eclean.sync.SyncWire
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.util.HexFormat
import java.util.UUID

/** An operator-facing failure. Neither the message nor its cause carries draft or wire input. */
class PublicationException(message: String, val reasonKey: String? = null) : IllegalStateException(message)

enum class ChangeKind { ADDED, REMOVED, CHANGED, UNCHANGED }

data class BackendChange(
    val serverId: String,
    val kind: ChangeKind,
    val sections: List<String> = emptyList(),
    val details: List<String> = emptyList(),
)

data class PublicationPreview(
    val token: String,
    val baseRevision: Long?,
    val targetServerIds: List<String>, // Immediate assignments, not the full reviewed candidate on a canary preview.
    val changes: List<BackendChange>,
    val rollbackOf: Long?,
    val excludedServerIds: List<String>,
    val managedSections: List<String>,
    val rolloutStage: RolloutStage? = null,
    val untouchedServerIds: List<String> = emptyList(),
) {
    override fun toString(): String = "PublicationPreview(baseRevision=$baseRevision, rollbackOf=$rollbackOf, " +
        "targets=${targetServerIds.size}, exclusions=${excludedServerIds.size})"
}

data class PublicationSummary(
    val revision: Long,
    val publishedAtEpochMillis: Long,
    val targetServerIds: List<String>,
    val rollbackOf: Long?,
    val actor: String? = null,
    val rolloutStage: RolloutStage? = null,
    val rolloutStartRevision: Long? = null,
    val changedFields: List<String> = emptyList(),
)

data class BackendStatus(
    val serverId: String,
    val targetRevision: Long?,
    val state: SyncOfferState,
    val lastCheckEpochMillis: Long?,
    val appliedRevision: Long?,
    val reportedRevision: Long?,
    val outcome: SyncOutcome?,
    val code: String?,
)

/** The single publication authority for one Velocity instance. Reports are process-local observations. */
class PublicationService(
    draftDirectory: Path,
    private val stateFile: Path,
    enrolledServerIds: Set<String>,
    private val historyLimit: Int = 20,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val enrolled = enrolledServerIds.sorted()
    private val enrolledSet = enrolled.toSet()
    private val draft = PublicationDraft(draftDirectory, enrolled)
    private val observations = mutableMapOf<String, BackendObservation>()
    private val approvals = linkedMapOf<String, PreviewApproval>()

    init {
        if (enrolled.size > MAX_BACKENDS || !enrolled.all(SyncWire::validServerId)) {
            throw PublicationException("Publication requires at most $MAX_BACKENDS exact lowercase backend IDs.")
        }
        if (historyLimit !in 1..100) throw PublicationException("Publication history limit must be between 1 and 100.")
    }

    private var archive = loadArchive()
    private val history get() = archive?.revisions.orEmpty()
    private val latest get() = history.lastOrNull()
    private val activeRollout get() = archive?.rollout?.state

    @Synchronized
    fun preview(): PublicationPreview = review(draftPlan())

    @Synchronized
    fun publish(token: String, actor: String? = null): PublicationSummary {
        approval(token)
        return commit(draftPlan(), token, actor)
    }

    @Synchronized
    fun previewRollback(revision: Long): PublicationPreview = review(rollbackPlan(revision))

    @Synchronized
    fun rollback(revision: Long, token: String, actor: String? = null): PublicationSummary {
        approval(token)
        return commit(rollbackPlan(revision), token, actor)
    }

    @Synchronized
    fun previewRollout(canaries: Set<String>): PublicationPreview = review(rolloutPlan(canaries))

    @Synchronized
    fun startRollout(canaries: Set<String>, token: String, actor: String): PublicationSummary {
        approval(token)
        return commit(rolloutPlan(canaries), token, actor)
    }

    @Synchronized
    fun previewPromotion(): PublicationPreview = review(promotionPlan())

    @Synchronized
    fun promoteRollout(token: String, actor: String): PublicationSummary {
        approval(token)
        return commit(promotionPlan(), token, actor)
    }

    @Synchronized
    fun previewRolloutRollback(): PublicationPreview = review(rolloutRollbackPlan())

    @Synchronized
    fun rollbackRollout(token: String, actor: String): PublicationSummary {
        approval(token)
        return commit(rolloutRollbackPlan(), token, actor)
    }

    @Synchronized
    fun rolloutStatus(): RolloutStatus? {
        val last = history.lastOrNull { it.rollout != null } ?: return null
        val audit = checkNotNull(last.rollout)
        val rollbackAvailable = last === latest && activeRollout != null && last.revision < Long.MAX_VALUE &&
            enrolledSet.containsAll(rollbackServerIds(audit))
        return RolloutStatus(audit.stage, last.revision, checkNotNull(last.actor), audit.canaries.toSet(), audit.remaining.toSet(),
            awaiting(audit), audit.startRevision, audit.startedBy, rollbackAvailable, status(), audit.changedFields.toList())
    }

    @Synchronized
    fun history(): List<PublicationSummary> = history.asReversed().map(StoredRevision::summary)

    @Synchronized
    fun status(): List<BackendStatus> = enrolled.map { id ->
        val observation = observations[id]
        val (state, revision) = availability(id, observation?.appliedRevision)
        BackendStatus(id, revision, state, observation?.lastCheckEpochMillis, observation?.appliedRevision,
            observation?.reportedRevision, observation?.outcome, observation?.code)
    }

    @Synchronized
    fun offer(serverId: String, revision: Long?, publisherId: String? = null): SyncOffer {
        val currentId = archive?.publisherId?.takeIf { serverId in enrolledSet }
        val scopedRevision = revision?.takeIf { currentId != null && publisherId == currentId && it > 0 }
        val (state, target) = availability(serverId, scopedRevision)
        if (serverId in enrolledSet) {
            val observation = observations.getOrPut(serverId, ::BackendObservation)
            observation.lastCheckEpochMillis = clock.millis()
            // An excluded backend has no target to acknowledge via POST. An authenticated check
            // in the same publisher scope can identify the snapshot it retained after a restart.
            if (state == SyncOfferState.EXCLUDED && scopedRevision != null &&
                scopedRevision <= checkNotNull(latest).revision && scopedRevision > (observation.appliedRevision ?: 0L)) {
                observation.appliedRevision = scopedRevision
            }
        }
        val config = if (state == SyncOfferState.UPDATE) {
            json.decodeFromJsonElement(ManagedConfig.serializer(), checkNotNull(latest).configs.getValue(serverId))
        } else null
        return SyncOffer(state, target, currentId, config)
    }

    /** Ignore observations from another archive, an excluded backend or a no-longer-offered revision. */
    @Synchronized
    fun report(serverId: String, report: SyncReport): Boolean {
        if (report.publisherId != archive?.publisherId) return false
        val (_, target) = availability(serverId, report.revision)
        if (target == null || report.revision != target) return false
        val observation = observations.getOrPut(serverId, ::BackendObservation)
        observation.reportedRevision = report.revision
        observation.outcome = report.outcome
        when (report.outcome) {
            SyncOutcome.APPLIED -> {
                observation.appliedRevision = report.revision
                observation.code = null
            }
            SyncOutcome.REJECTED -> {
                observation.code = report.code?.takeIf { it in rejectionCodes } ?: "rejected"
                if (observation.code == "publisher_changed") observation.appliedRevision = null
            }
        }
        return true
    }

    private fun availability(id: String, applied: Long?): Pair<SyncOfferState, Long?> {
        if (id !in enrolledSet) return SyncOfferState.EXCLUDED to null
        val current = latest ?: return SyncOfferState.UNPUBLISHED to null
        val target = current.target(id) ?: return SyncOfferState.EXCLUDED to null
        return (if (applied == target) SyncOfferState.CURRENT else SyncOfferState.UPDATE) to target
    }

    private fun draftPlan(): ReviewedPlan {
        requireNoCanary()
        return ReviewedPlan(latest?.revision, null, resolvedDraft(), PublicationAction.PUBLISH)
    }

    private fun resolvedDraft(): Map<String, JsonObject> = draft.resolve().mapValues { (id, config) ->
        publicationInput("The managed configuration for backend $id cannot be encoded.") {
            val offer = SyncOffer(SyncOfferState.UPDATE, Long.MAX_VALUE, SIZE_CHECK_PUBLISHER_ID, config)
            if (json.encodeToString(offer).toByteArray(Charsets.UTF_8).size > SyncWire.MAX_BODY_BYTES) {
                throw PublicationException("The managed configuration for backend $id exceeds the transfer size limit.")
            }
            json.encodeToJsonElement(ManagedConfig.serializer(), config) as JsonObject
        }
    }

    private fun rollbackPlan(revision: Long): ReviewedPlan {
        requireNoCanary()
        val current = latest ?: throw PublicationException("There is no publication to roll back.")
        val historical = history.find { it.revision == revision && it.revision < current.revision }
            ?: throw PublicationException("That earlier revision is not available in publication history.")
        // Roll back configuration, not eligibility: keep the current exact target set, and keep
        // current values for any currently targeted backend absent from the historical revision.
        val configs = enrolled.filter { it in current.configs }.associateWith { id ->
            historical.configs[id] ?: current.configs.getValue(id)
        }
        return ReviewedPlan(current.revision, historical.revision, configs, PublicationAction.ROLLBACK)
    }

    private fun requireNoCanary() {
        if (latest?.rollout?.stage == RolloutStage.CANARY) {
            throw PublicationException("A canary rollout is pending; promote it or roll it back before another publication.", "rollout_pending")
        }
    }

    private fun rolloutPlan(canaries: Set<String>): ReviewedPlan {
        requireNoCanary()
        val current = latest?.takeIf { it.configs.isNotEmpty() }
            ?: throw PublicationException("A rollout needs an existing managed publication as its baseline.", "rollout_no_baseline")
        if (current.revision >= Long.MAX_VALUE - 2) {
            throw PublicationException("Not enough publication revisions remain to complete and roll back a rollout.")
        }
        val candidate = resolvedDraft()
        if (candidate.keys != current.configs.keys || !enrolledSet.containsAll(current.configs.keys)) {
            throw PublicationException("Rollout targets must match the current managed enrollment. Apply scope changes with a normal publication first.",
                "rollout_scope_changed")
        }
        val changed = changedIds(current.configs, candidate)
        if (canaries.isEmpty() || canaries.size >= changed.size || !changed.containsAll(canaries)) {
            throw PublicationException("Canaries must be a nonempty proper subset of the changed managed backends.", "rollout_invalid_canaries")
        }
        return ReviewedPlan(current.revision, null, candidate, PublicationAction.START, canaries.sorted())
    }

    private fun promotionPlan(): ReviewedPlan {
        val current = latest?.takeIf { it.rollout?.stage == RolloutStage.CANARY }
            ?: throw PublicationException("There is no pending canary rollout to promote.", "rollout_no_pending")
        val rollout = checkNotNull(activeRollout)
        if (rollout.enrolledServerIds != enrolled) {
            throw PublicationException("Backend enrollment changed since the canary started; restore enrollment before promotion.", "rollout_enrollment_changed")
        }
        val audit = checkNotNull(current.rollout)
        return ReviewedPlan(current.revision, null, current.configs + rollout.remainingConfigs,
            PublicationAction.PROMOTE, audit.remaining, audit.startRevision)
    }

    private fun rolloutRollbackPlan(): ReviewedPlan {
        val rollout = activeRollout ?: throw PublicationException(
            "There is no active rollout to roll back. A newer publication makes scoped rollback unavailable to protect unrelated changes.",
            "rollout_no_rollback",
        )
        val current = checkNotNull(latest)
        val audit = checkNotNull(current.rollout)
        val affected = rollbackServerIds(audit)
        if (!enrolledSet.containsAll(affected)) {
            throw PublicationException("Some rollout targets are no longer enrolled. Restore their enrollment before rolling back safely.",
                "rollout_enrollment_changed")
        }
        val action = if (audit.stage == RolloutStage.CANARY) PublicationAction.ABORT else PublicationAction.ROLLOUT_ROLLBACK
        val configs = current.configs + affected.associateWith { rollout.baseline.getValue(it).config }
        return ReviewedPlan(current.revision, audit.startRevision - 1, configs, action, affected, audit.startRevision)
    }

    private fun rollbackServerIds(audit: RolloutAudit): List<String> = when (audit.stage) {
        RolloutStage.CANARY -> audit.canaries
        RolloutStage.PROMOTED -> (audit.canaries + audit.remaining).sorted()
        else -> emptyList()
    }

    private fun awaiting(audit: RolloutAudit): Set<String> = if (audit.stage == RolloutStage.CANARY) {
        audit.canaries.filterTo(linkedSetOf()) { id ->
            val observation = observations[id]
            id !in enrolledSet || observation == null || observation.reportedRevision != audit.startRevision ||
                observation.outcome != SyncOutcome.APPLIED
        }
    } else emptySet()

    private fun changedIds(previous: Map<String, JsonObject>, candidate: Map<String, JsonObject>): List<String> =
        candidate.keys.filter { previous[it].toString() != candidate.getValue(it).toString() }.sorted()

    private fun review(plan: ReviewedPlan): PublicationPreview {
        val previous = latest?.configs.orEmpty()
        val reviewed = when (plan.action) {
            PublicationAction.START -> changedIds(previous, plan.configs)
            else -> plan.affected ?: enrolled
        }
        val changes = reviewed.mapNotNull { id ->
            val before = previous[id]
            val after = plan.configs[id]
            when {
                before == null && after == null -> null
                before == null -> BackendChange(id, ChangeKind.ADDED, managedSections.toList(), policyChanges(null, after))
                after == null -> BackendChange(id, ChangeKind.REMOVED)
                else -> {
                    // JsonObject equality ignores map order, which matters for e.g. density rules.
                    val sections = managedSections.filter { before[it].toString() != after[it].toString() }
                    BackendChange(id, if (sections.isEmpty()) ChangeKind.UNCHANGED else ChangeKind.CHANGED, sections,
                        if (sections.isEmpty()) emptyList() else policyChanges(before, after))
                }
            }
        }
        val targets = plan.affected ?: plan.configs.keys.toList()
        return PublicationPreview(issueToken(plan), plan.baseRevision, targets.toList(), changes, plan.rollbackOf,
            enrolled.filterNot(plan.configs::containsKey), managedSections.toList(), plan.action.stage,
            if (plan.affected == null) emptyList() else enrolled.filter { it in plan.configs && it !in targets })
    }

    private fun commit(plan: ReviewedPlan, presentedToken: String, actor: String?): PublicationSummary {
        if (approval(presentedToken).fingerprint != fingerprint(plan)) staleToken()
        if (actor != null && !validPublicationActor(actor)) throw PublicationException("Invalid publication actor.", "invalid_actor")
        val ordinal = plan.baseRevision ?: 0L
        if (ordinal == Long.MAX_VALUE) throw PublicationException("Publication revision limit reached.")
        val revision = ordinal + 1
        val previous = latest
        val publisherId = archive?.publisherId ?: UUID.randomUUID().toString()
        // Reports and all transitions share this lock: a rejection that arrived since preview
        // must block commit, and a cached revision presented via GET is not an acknowledgment.
        if (plan.action == PublicationAction.PROMOTE && awaiting(checkNotNull(previous?.rollout)).isNotEmpty()) {
            throw PublicationException("Every canary must report APPLIED for its current rollout target before promotion.", "rollout_not_ready")
        }
        val stage = plan.action.stage
        val affected = plan.affected.orEmpty().toSet()
        val configs = if (plan.action == PublicationAction.START) {
            checkNotNull(previous).configs + plan.configs.filterKeys { it in affected }
        } else plan.configs
        val targets = if (stage == null) null else configs.keys.associateWith { id ->
            if (id in affected) revision else checkNotNull(previous?.target(id))
        }
        val audit = if (stage == null) null else {
            val changedFields = rolloutChangedFields(checkNotNull(previous).configs, configs, affected)
            if (plan.action == PublicationAction.START) {
                RolloutAudit(stage, revision, checkNotNull(actor), affected.sorted(),
                    changedIds(previous.configs, plan.configs).filterNot(affected::contains), changedFields)
            } else checkNotNull(previous.rollout).copy(stage = stage, changedFields = changedFields)
        }
        val next = StoredRevision(revision, clock.millis(), plan.rollbackOf, configs, targets, actor, audit)
        val rollout = when (plan.action) {
            PublicationAction.START -> {
                val source = checkNotNull(previous)
                val pending = checkNotNull(audit)
                val baseline = pending.canaries.associateWith { id ->
                    ManagedTarget(checkNotNull(source.target(id)), source.configs.getValue(id))
                }
                RolloutState(enrolled, baseline, plan.configs.filterKeys { it in pending.remaining })
            }
            PublicationAction.PROMOTE -> {
                val source = checkNotNull(previous)
                val pending = checkNotNull(activeRollout)
                val baseline = pending.baseline + affected.associateWith { id ->
                    ManagedTarget(checkNotNull(source.target(id)), source.configs.getValue(id))
                }
                pending.copy(baseline = baseline, remainingConfigs = emptyMap())
            }
            else -> null
        }?.let { StoredRollout(it, rolloutFingerprint(publisherId, next, it)) }
        val nextArchive = PublicationArchive(ARCHIVE_FORMAT, publisherId, (history + next).takeLast(historyLimit), rollout).bounded()
        val encoded = json.encodeToString(nextArchive).toByteArray(Charsets.UTF_8)
        check(encoded.size <= MAX_ARCHIVE_BYTES)
        publicationInput("Could not persist publication; the previous revision remains active.") {
            AtomicFiles.writeDurably(stateFile, encoded)
        }
        archive = nextArchive
        // Every issued token was bound to the previous base revision.
        approvals.clear()
        return next.summary()
    }

    private fun loadArchive(): PublicationArchive? = publicationInput("Invalid or unreadable publication archive; refusing to serve it.") {
        val text = readBoundedUtf8(stateFile, MAX_ARCHIVE_BYTES) ?: return@publicationInput null
        val archive = json.decodeFromString<PublicationArchive>(text).validated()
        archive.copy(revisions = archive.revisions.takeLast(historyLimit))
    }

    private fun fingerprint(plan: ReviewedPlan): String = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(json.encodeToString(plan).toByteArray(Charsets.UTF_8)),
    )

    private fun issueToken(plan: ReviewedPlan): String {
        val now = clock.millis()
        approvals.values.removeIf { !it.activeAt(now) }
        while (approvals.size >= MAX_APPROVALS) approvals.remove(approvals.keys.first())
        var token: String
        do {
            token = HexFormat.of().formatHex(ByteArray(32).apply(random::nextBytes))
        } while (token in approvals)
        approvals[token] = PreviewApproval(fingerprint(plan), now)
        return token
    }

    private fun approval(token: String): PreviewApproval {
        if (!tokenPattern.matches(token)) staleToken()
        return approvals[token]?.takeIf { it.activeAt(clock.millis()) } ?: staleToken()
    }

    private fun staleToken(): Nothing = throw PublicationException("Stale or invalid preview token; preview again before applying.", "stale_preview")

    private data class PreviewApproval(val fingerprint: String, val issuedAtEpochMillis: Long) {
        fun activeAt(now: Long) = now - issuedAtEpochMillis in 0 until PREVIEW_TTL_MILLIS
    }

    private class BackendObservation(
        var lastCheckEpochMillis: Long? = null,
        var appliedRevision: Long? = null,
        var reportedRevision: Long? = null,
        var outcome: SyncOutcome? = null,
        var code: String? = null,
    )

    companion object {
        private const val SIZE_CHECK_PUBLISHER_ID = "00000000-0000-4000-8000-000000000000"
        private const val MAX_APPROVALS = 64
        private const val PREVIEW_TTL_MILLIS = 10 * 60 * 1000L
        private val json = SyncWire.json
        private val tokenPattern = Regex("[0-9a-f]{64}")
        private val random = SecureRandom()
        private val managedSections = listOf("cleanup", "drop", "living", "chunkDensity", "trashcan", "perWorld")
        private val rejectionCodes = setOf("offer_invalid", "revision_regression", "revision_conflict", "publisher_changed", "config_invalid",
            "cache_write_failed", "activation_failed")
    }
}

@Serializable
private data class ReviewedPlan(
    val baseRevision: Long?,
    val rollbackOf: Long?,
    val configs: Map<String, JsonObject>,
    val action: PublicationAction,
    val affected: List<String>? = null,
    val startRevision: Long? = null,
)
