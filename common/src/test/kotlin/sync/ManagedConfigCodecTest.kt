package sync

import org.meowcat.eclean.config.ConfigBundle
import org.meowcat.eclean.config.model.AdvancedConfig
import org.meowcat.eclean.config.model.DropConfig
import org.meowcat.eclean.config.model.GlobalConfig
import org.meowcat.eclean.config.model.SchedulerAdvancedConfig
import org.meowcat.eclean.sync.ManagedConfigCodec
import org.meowcat.eclean.sync.SyncOffer
import org.meowcat.eclean.sync.SyncOfferState
import org.meowcat.eclean.sync.SyncWire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ManagedConfigCodecTest {
    private val publisher = "12345678-aaaa-4bbb-8ccc-ddddeeeeffff"
    private val base = """
        drop: {enabled: false, disabledWorlds: [hub], maxDistance: 10}
        living: {enabled: false}
        chunkDensity:
          enabled: true
          entityLimits: {ZOMBIE: 10, '.*': 50}
        trashcan: {enabled: false}
        cleanup: {intervalSeconds: 600}
        perWorld:
          worlds:
            nether: {enabled: false}
    """.trimIndent()

    @Test fun `ordered overlays replace lists and only final explicit empty mappings clear maps`() {
        val config = ManagedConfigCodec.overlay(base, listOf(
            "drop: {enabled: true, disabledWorlds: [lobby]}\ncleanup: {intervalSeconds: 300}",
            "drop: {disabledWorlds: [], maxDistance: null}\nperWorld: {worlds: {}}\nchunkDensity: {entityLimits: {ZOMBIE: 9, COW: 15}}",
        ))
        assertTrue(config.drop.enabled)
        assertTrue(config.drop.disabledWorlds.isEmpty())
        assertEquals(null, config.drop.maxDistance)
        assertEquals(300, config.cleanup.intervalSeconds)
        assertTrue(config.perWorld.worlds.isEmpty())
        assertEquals(listOf("ZOMBIE", ".*", "COW"), config.chunkDensity.entityLimits.keys.map { it.pattern })
        assertEquals(listOf(9, 50, 15), config.chunkDensity.entityLimits.values.toList())
    }

    @Test fun `managed policy cannot overwrite local engine and language settings`() {
        val local = ConfigBundle(global = GlobalConfig(language = "fr_fr", debug = true), drop = DropConfig(enabled = true),
            advanced = AdvancedConfig(scheduler = SchedulerAdvancedConfig(chunkScanBatchSize = 21)), revision = 7)
        val config = ManagedConfigCodec.decode(base).applyTo(local)
        assertEquals(local.global, config.global)
        assertEquals(local.advanced, config.advanced)
        assertEquals(7, config.revision)
        assertFalse(config.drop.enabled)
    }

    @Test fun `rejects foreign fields defaulted module flags unsafe values and duplicate keys`() {
        for (suffix in listOf("\nglobal: {language: en_us}", "\nadvanced: {}", "\ndrop: {enabled: true}")) {
            assertFails { ManagedConfigCodec.decode(base + suffix) }
        }
        assertFails { ManagedConfigCodec.decode("{}") }
        assertFails { ManagedConfigCodec.overlay(base, listOf("drop: {}")) }
        assertFails { ManagedConfigCodec.overlay(base, listOf("cleanup: {intervalSeconds: -5}")) }
        assertFails { ManagedConfigCodec.overlay(base, listOf("living: {enabled: true, unknownKey: true}")) }
        assertFails { ManagedConfigCodec.overlay(base, listOf("drop: &x {enabled: false}\nliving: *x")) }
    }

    @Test fun `wire round trip retains ordered density rules and version metadata`() {
        val config = ManagedConfigCodec.decode(base)
        val wire = SyncWire.json.encodeToString(SyncOffer.serializer(), SyncOffer(SyncOfferState.UPDATE, 4, publisher, config))
        val decoded = SyncWire.decodeOffer(wire)
        assertEquals(4, decoded.revision)
        assertEquals(publisher, decoded.publisherId)
        assertEquals(listOf("ZOMBIE", ".*"), assertNotNull(decoded.config).chunkDensity.entityLimits.keys.map { it.pattern })
    }

    @Test fun `the wire requires a typed UUID and full published policy for each state`() {
        val config = ManagedConfigCodec.decode(base)
        val update = SyncWire.json.encodeToString(SyncOffer.serializer(), SyncOffer(SyncOfferState.UPDATE, 4, publisher, config))
        val unpublished = SyncWire.json.encodeToString(SyncOffer.serializer(), SyncOffer(SyncOfferState.UNPUBLISHED, null))
        assertFalse("publisherId" in unpublished)
        assertEquals(SyncOfferState.UNPUBLISHED, SyncWire.decodeOffer(unpublished).state)
        for (malformed in listOf(
            update.replace("\"publisherId\":\"$publisher\",", ""),
            update.replace("\"enabled\":false,", ""),
            update.replace("\"revision\":4", "\"revision\":\"4\""),
            update.replace(publisher, "12345678-aaaa-4bbb-0ccc-ddddeeeeffff"),
            update.replace(publisher, publisher.uppercase()),
            update.replace("UPDATE", "CURRENT"),
            update.replace("UPDATE", "EXCLUDED"),
            """{"state":"CURRENT","revision":4}""",
            """{"state":"CURRENT","revision":0,"publisherId":"$publisher"}""",
            """{"state":"UPDATE","revision":4,"publisherId":"$publisher"}""",
            """{"state":"UNPUBLISHED","revision":null,"publisherId":"$publisher"}""",
        )) assertFails(malformed) { SyncWire.decodeOffer(malformed) }
    }
}
