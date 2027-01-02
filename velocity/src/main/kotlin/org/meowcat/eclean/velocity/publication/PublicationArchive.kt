package org.meowcat.eclean.velocity.publication

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.meowcat.eclean.sync.ManagedConfig
import org.meowcat.eclean.sync.ManagedConfigCodec
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncWire
import java.security.MessageDigest
import java.util.HexFormat

internal const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024
internal const val ARCHIVE_FORMAT = 2
private val json = SyncWire.json

@Serializable
internal data class PublicationArchive(
    val format: Int,
    val publisherId: String,
    val revisions: List<StoredRevision>,
    val rollout: StoredRollout? = null,
) {
    /** Keep the newest whole historical revisions; the rollback baseline is separate and cannot be pruned. */
    fun bounded(): PublicationArchive {
        var space = MAX_ARCHIVE_BYTES - json.encodeToString(copy(revisions = emptyList())).toByteArray(Charsets.UTF_8).size
        val retained = revisions.asReversed().takeWhile { entry ->
            val bytes = json.encodeToString(entry).toByteArray(Charsets.UTF_8).size
            space -= bytes + 1 // allow for the list separator
            space >= 0
        }.asReversed()
        if (retained.isEmpty()) throw PublicationException("The publication exceeds the archive size limit.")
        return copy(revisions = retained)
    }

    fun validated(): PublicationArchive {
        require(format == ARCHIVE_FORMAT && SyncWire.validPublisherId(publisherId) && revisions.size in 1..100)
        for (revision in revisions) {
            require(revision.revision > 0 && revision.rollbackOf?.let { it in 1 until revision.revision } != false)
            require(revision.configs.size <= MAX_BACKENDS && revision.configs.keys.all(SyncWire::validServerId))
            require(revision.actor?.let(::validPublicationActor) != false)
            for (config in revision.configs.values) validateConfig(config)
            val audit = revision.rollout
            if (audit == null) {
                require(revision.targetRevisions == null)
                continue
            }
            val targets = requireNotNull(revision.targetRevisions)
            require(targets.keys == revision.configs.keys && targets.values.all { it in 1..revision.revision })
            require(validIdList(audit.canaries) && audit.canaries.isNotEmpty())
            require(validIdList(audit.remaining) && audit.remaining.isNotEmpty())
            require((audit.canaries + audit.remaining).toSet().size == audit.canaries.size + audit.remaining.size)
            require(revision.configs.keys.containsAll(audit.canaries + audit.remaining))
            require(revision.actor != null && validPublicationActor(audit.startedBy) && validRolloutFields(audit.changedFields))
            require(audit.startRevision in 2..revision.revision)
            require(revision.revision - audit.startRevision == when (audit.stage) {
                RolloutStage.CANARY -> 0L
                RolloutStage.PROMOTED, RolloutStage.ABORTED -> 1L
                RolloutStage.ROLLED_BACK -> 2L
            })
            require(revision.rollbackOf == when (audit.stage) {
                RolloutStage.CANARY, RolloutStage.PROMOTED -> null
                RolloutStage.ABORTED, RolloutStage.ROLLED_BACK -> audit.startRevision - 1
            })
            require(revision.affectedServerIds() == audit.affected())
            if (audit.stage == RolloutStage.CANARY) require(revision.actor == audit.startedBy)
            // A promotion retains the canaries' earlier targets; all other untouched
            // targets must predate the rollout, even when older history was pruned.
            val newlyAffected = audit.affected().toSet()
            val canaries = audit.canaries.toSet()
            require(targets.all { (id, target) -> when {
                id in newlyAffected -> target == revision.revision
                audit.stage == RolloutStage.PROMOTED && id in canaries -> target == audit.startRevision
                else -> target < audit.startRevision
            } })
        }

        for ((before, after) in revisions.zipWithNext()) {
            require(after.revision - 1 == before.revision)
            val audit = after.rollout
            if (audit == null) {
                require(before.rollout?.stage != RolloutStage.CANARY)
                continue
            }
            val preceding = before.rollout
            when (audit.stage) {
                RolloutStage.CANARY -> require(preceding?.stage != RolloutStage.CANARY)
                RolloutStage.PROMOTED, RolloutStage.ABORTED -> require(preceding?.stage == RolloutStage.CANARY)
                RolloutStage.ROLLED_BACK -> require(preceding?.stage == RolloutStage.PROMOTED)
            }
            if (audit.stage != RolloutStage.CANARY) {
                val prior = requireNotNull(preceding)
                require(audit.copy(stage = prior.stage, changedFields = prior.changedFields) == prior)
            }
            val affected = audit.affected().toSet()
            require(before.configs.keys == after.configs.keys)
            for ((id, config) in before.configs) {
                if (id in affected) require(config.toString() != after.configs.getValue(id).toString())
                else require(before.target(id) == after.target(id) && config.toString() == after.configs.getValue(id).toString())
            }
            require(rolloutChangedFields(before.configs, after.configs, affected) == audit.changedFields)
            if (audit.stage == RolloutStage.ABORTED || audit.stage == RolloutStage.ROLLED_BACK) {
                val baseline = revisions.find { it.revision == audit.startRevision - 1 }
                if (baseline != null) require(affected.all { after.configs[it].toString() == baseline.configs[it].toString() })
            }
        }

        val latest = revisions.last()
        val audit = latest.rollout
        if (audit != null && (audit.stage == RolloutStage.CANARY || audit.stage == RolloutStage.PROMOTED)) {
            val stored = requireNotNull(rollout)
            val (enrolled, baseline, remaining) = stored.state
            require(stored.fingerprint == rolloutFingerprint(publisherId, latest, stored.state))
            require(validIdList(enrolled) && enrolled.containsAll(latest.configs.keys))
            val pending = audit.stage == RolloutStage.CANARY
            require(baseline.keys == if (pending) audit.canaries.toSet() else (audit.canaries + audit.remaining).toSet())
            require(remaining.keys == if (pending) audit.remaining.toSet() else emptySet())
            val previous = revisions.find { it.revision == audit.startRevision - 1 }
            for ((id, target) in baseline) {
                validateConfig(target.config)
                require(target.revision in 1 until audit.startRevision)
                if (previous != null) {
                    require(previous.target(id) == target.revision && previous.configs[id].toString() == target.config.toString())
                }
                require(latest.configs.getValue(id).toString() != target.config.toString())
            }
            for ((id, candidate) in remaining) {
                validateConfig(candidate)
                require(latest.configs.getValue(id).toString() != candidate.toString())
            }
        } else require(rollout == null)
        return this
    }

    private fun validateConfig(config: JsonObject) {
        val managed = ManagedConfigCodec.validate(json.decodeFromJsonElement(ManagedConfig.serializer(), config))
        // Do not allow a truncated object to revive model defaults or change order on loading.
        require(json.encodeToJsonElement(ManagedConfig.serializer(), managed).toString() == config.toString())
        require(json.encodeToString(SyncOffer(SyncOfferState.UPDATE, Long.MAX_VALUE, publisherId, managed))
            .toByteArray(Charsets.UTF_8).size <= SyncWire.MAX_BODY_BYTES)
    }

    private fun validIdList(ids: List<String>): Boolean =
        ids.size <= MAX_BACKENDS && ids == ids.distinct().sorted() && ids.all(SyncWire::validServerId)
}

@Serializable
internal data class StoredRevision(
    val revision: Long,
    val publishedAtEpochMillis: Long,
    val rollbackOf: Long?,
    val configs: Map<String, JsonObject>,
    // Missing for format-2 legacy entries and ordinary publications: every configured target is the revision.
    val targetRevisions: Map<String, Long>? = null,
    val actor: String? = null,
    val rollout: RolloutAudit? = null,
) {
    fun target(id: String): Long? = if (id !in configs) null else targetRevisions?.getValue(id) ?: revision

    fun affectedServerIds(): List<String> = configs.keys.filter { target(it) == revision }.sorted()

    fun summary() = PublicationSummary(revision, publishedAtEpochMillis, affectedServerIds(), rollbackOf,
        actor, rollout?.stage, rollout?.startRevision, rollout?.changedFields.orEmpty().toList())
}

/** Internal consistency marker for the complete persisted working plan, including active scoped targets. */
internal fun rolloutFingerprint(publisherId: String, revision: StoredRevision, state: RolloutState): String {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(publisherId.toByteArray(Charsets.UTF_8))
    digest.update(0.toByte())
    digest.update(json.encodeToString(revision).toByteArray(Charsets.UTF_8))
    digest.update(0.toByte())
    digest.update(json.encodeToString(state).toByteArray(Charsets.UTF_8))
    return HexFormat.of().formatHex(digest.digest())
}
