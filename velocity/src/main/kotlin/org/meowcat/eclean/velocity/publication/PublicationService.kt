package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.meowcat.eclean.config.AtomicFiles
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.ManagedConfigCodec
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
class PublicationException(message: String) : IllegalStateException(message)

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
    val targetServerIds: List<String>,
    val changes: List<BackendChange>,
    val rollbackOf: Long?,
    val excludedServerIds: List<String>,
    val managedSections: List<String>,
) {
    override fun toString(): String = "PublicationPreview(baseRevision=$baseRevision, rollbackOf=$rollbackOf, " +
        "targets=${targetServerIds.size}, exclusions=${excludedServerIds.size})"
}

data class PublicationSummary(
    val revision: Long,
    val publishedAtEpochMillis: Long,
    val targetServerIds: List<String>,
    val rollbackOf: Long?,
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

    @Synchronized
    fun preview(): PublicationPreview = review(draftPlan())

    @Synchronized
    fun publish(token: String): PublicationSummary {
        approval(token)
        return commit(draftPlan(), token)
    }

    @Synchronized
    fun previewRollback(revision: Long): PublicationPreview = review(rollbackPlan(revision))

    @Synchronized
    fun rollback(revision: Long, token: String): PublicationSummary {
        approval(token)
        return commit(rollbackPlan(revision), token)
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
        if (id !in current.configs) return SyncOfferState.EXCLUDED to null
        return (if (applied == current.revision) SyncOfferState.CURRENT else SyncOfferState.UPDATE) to current.revision
    }

    private fun draftPlan(): ReviewedPlan {
        val configs = draft.resolve().mapValues { (id, config) ->
            publicationInput("The managed configuration for backend $id cannot be encoded.") {
                val offer = SyncOffer(SyncOfferState.UPDATE, Long.MAX_VALUE, SIZE_CHECK_PUBLISHER_ID, config)
                if (json.encodeToString(offer).toByteArray(Charsets.UTF_8).size > SyncWire.MAX_BODY_BYTES) {
                    throw PublicationException("The managed configuration for backend $id exceeds the transfer size limit.")
                }
                json.encodeToJsonElement(ManagedConfig.serializer(), config) as JsonObject
            }
        }
        return ReviewedPlan(latest?.revision, null, configs)
    }

    private fun rollbackPlan(revision: Long): ReviewedPlan {
        val current = latest ?: throw PublicationException("There is no publication to roll back.")
        val historical = history.find { it.revision == revision && it.revision < current.revision }
            ?: throw PublicationException("That earlier revision is not available in publication history.")
        // Roll back configuration, not eligibility: keep the current exact target set, and keep
        // current values for any currently targeted backend absent from the historical revision.
        val configs = enrolled.filter { it in current.configs }.associateWith { id ->
            historical.configs[id] ?: current.configs.getValue(id)
        }
        return ReviewedPlan(current.revision, historical.revision, configs)
    }

    private fun review(plan: ReviewedPlan): PublicationPreview {
        val previous = latest?.configs.orEmpty()
        val changes = enrolled.mapNotNull { id ->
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
        return PublicationPreview(issueToken(plan), plan.baseRevision, plan.configs.keys.toList(), changes, plan.rollbackOf,
            enrolled.filterNot(plan.configs::containsKey), managedSections.toList())
    }

    private fun commit(plan: ReviewedPlan, presentedToken: String): PublicationSummary {
        if (approval(presentedToken).fingerprint != fingerprint(plan)) staleToken()
        val ordinal = plan.baseRevision ?: 0L
        if (ordinal == Long.MAX_VALUE) throw PublicationException("Publication revision limit reached.")
        val next = StoredRevision(ordinal + 1, clock.millis(), plan.rollbackOf, plan.configs)
        val persisted = (history + next).takeLast(historyLimit)
        // Keep the newest whole revisions that fit the count and disk-size bounds. A single
        // maximum-sized deployment (MAX_BACKENDS * MAX_BODY_BYTES) fits the archive by design.
        var remaining = MAX_ARCHIVE_BYTES - 1024
        val retained = persisted.asReversed().takeWhile { entry ->
            remaining -= json.encodeToString(entry).toByteArray(Charsets.UTF_8).size + 1
            remaining >= 0
        }.asReversed()
        if (retained.isEmpty()) throw PublicationException("The publication exceeds the archive size limit.")
        val nextArchive = PublicationArchive(ARCHIVE_FORMAT, archive?.publisherId ?: UUID.randomUUID().toString(), retained)
        val encoded = json.encodeToString(nextArchive)
        publicationInput("Could not persist publication; the previous revision remains active.") {
            AtomicFiles.writeDurably(stateFile, encoded.toByteArray(Charsets.UTF_8))
        }
        archive = nextArchive
        // Every issued token was bound to the previous base revision.
        approvals.clear()
        return next.summary()
    }

    private fun loadArchive(): PublicationArchive? = publicationInput("Invalid or unreadable publication archive; refusing to serve it.") {
        val text = readBoundedUtf8(stateFile, MAX_ARCHIVE_BYTES) ?: return@publicationInput null
        val archive = json.decodeFromString<PublicationArchive>(text)
        // Never silently invent an authority for a legacy or damaged archive.
        require(archive.format == ARCHIVE_FORMAT && SyncWire.validPublisherId(archive.publisherId) && archive.revisions.size in 1..100)
        require(archive.revisions.zipWithNext().all { (a, b) -> b.revision - 1 == a.revision })
        for ((revision, _, rollbackOf, configs) in archive.revisions) {
            require(revision > 0 && (rollbackOf == null || rollbackOf in 1 until revision))
            require(configs.size <= MAX_BACKENDS && configs.keys.all(SyncWire::validServerId))
            for (config in configs.values) {
                val managed = ManagedConfigCodec.validate(json.decodeFromJsonElement(ManagedConfig.serializer(), config))
                // A truncated hand-edited object must not revive model defaults during loading.
                require(json.encodeToJsonElement(ManagedConfig.serializer(), managed).toString() == config.toString())
                require(json.encodeToString(SyncOffer(SyncOfferState.UPDATE, Long.MAX_VALUE, archive.publisherId, managed))
                    .toByteArray(Charsets.UTF_8).size <= SyncWire.MAX_BODY_BYTES)
            }
        }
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

    private fun staleToken(): Nothing = throw PublicationException("Stale or invalid preview token; preview again before applying.")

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
        private const val ARCHIVE_FORMAT = 2
        private const val SIZE_CHECK_PUBLISHER_ID = "00000000-0000-4000-8000-000000000000"
        private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024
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
)

@Serializable
private data class PublicationArchive(val format: Int, val publisherId: String, val revisions: List<StoredRevision>)

@Serializable
private data class StoredRevision(
    val revision: Long,
    val publishedAtEpochMillis: Long,
    val rollbackOf: Long?,
    val configs: Map<String, JsonObject>,
) {
    fun summary() = PublicationSummary(revision, publishedAtEpochMillis, configs.keys.sorted(), rollbackOf)
}
