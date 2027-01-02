package org.meowcat.eclean.velocity

import org.meowcat.eclean.velocity.ConfigAction.RolloutAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class ConfigCommandRouterTest {
    @Test
    fun `routes only supported subcommands`() {
        assertEquals(ConfigAction.Preview, parse("config", "preview"))
        assertEquals(ConfigAction.Status, parse("CONFIG", "StAtUs"))
        assertEquals(ConfigAction.History, parse("config", "history"))
        assertNull(parse())
        assertNull(parse("config"))
        assertNull(parse("network", "preview"))
        assertNull(parse("config", "execute", "survival", "op @a"))
        assertNull(parse("config", "preview", "survival"))
        assertNull(parse("config", "status", "survival"))
        assertEquals(ConfigAction.HistoryRevision(1), parse("config", "history", "1"))
        assertNull(parse("config", "history", "1", "extra"))
    }

    @Test
    fun `publish and rollback require exact arguments and redact token in action descriptions`() {
        val credential = "preview_Token-01"
        val publish = assertIs<ConfigAction.Publish>(parse("config", "publish", credential))
        assertEquals(credential, publish.token)
        assertFalse(publish.toString().contains(credential))

        assertEquals(ConfigAction.PreviewRollback(42), parse("config", "rollback", "42"))
        val rollback = assertIs<ConfigAction.Rollback>(parse("config", "rollback", "42", credential))
        assertEquals(42L, rollback.revision)
        assertEquals(credential, rollback.token)
        assertFalse(rollback.toString().contains(credential))

        assertNull(parse("config", "publish"))
        assertNull(parse("config", "publish", credential, "extra"))
        assertNull(parse("config", "rollback", "42", credential, "extra"))
        for (invalid in listOf("", "first second", "first\nsecond", "x".repeat(257))) {
            assertNull(parse("config", "publish", invalid))
            assertNull(parse("config", "rollback", "42", invalid))
        }
    }

    @Test
    fun `rollback and history revisions must be positive ASCII integers without overflow`() {
        assertEquals(ConfigAction.PreviewRollback(Long.MAX_VALUE), parse("config", "rollback", Long.MAX_VALUE.toString()))
        assertEquals(ConfigAction.HistoryRevision(Long.MAX_VALUE), parse("config", "history", Long.MAX_VALUE.toString()))
        for (revision in listOf("", "0", "-1", "+1", "1.2", " 1", "one", "１", "9223372036854775808")) {
            assertNull(parse("config", "rollback", revision), revision)
            assertNull(parse("config", "history", revision), revision)
        }
    }

    @Test
    fun `rollout routes only exact previews and confirmations without exposing tokens`() {
        val credential = "preview_Token-02"
        val canaries = setOf("lobby", "survival-2.b_1")
        assertEquals(RolloutAction.Preview(canaries), parse("CONFIG", "rOlLoUt", "PrEvIeW", canaries.joinToString(",")))
        assertEquals(RolloutAction.Status, parse("config", "rollout", "status"))
        assertEquals(RolloutAction.PreviewPromotion, parse("config", "rollout", "promote"))
        assertEquals(RolloutAction.PreviewRollback, parse("config", "rollout", "rollback"))
        val start = assertIs<RolloutAction.Start>(parse("config", "rollout", "start", canaries.joinToString(","), credential))
        val promote = assertIs<RolloutAction.Promote>(parse("config", "rollout", "promote", credential))
        val rollback = assertIs<RolloutAction.Rollback>(parse("config", "rollout", "rollback", credential))
        assertEquals(canaries, start.canaries)
        assertEquals(credential, start.token)
        assertEquals(credential, promote.token)
        assertEquals(credential, rollback.token)
        for (action in listOf(start, promote, rollback)) assertFalse(credential in action.toString())

        assertNull(parse("config", "rollout"))
        assertNull(parse("config", "rollout", "foo"))
        assertNull(parse("config", "rollout", "preview"))
        assertNull(parse("config", "rollout", "preview", "lobby", credential))
        assertNull(parse("config", "rollout", "start", "lobby"))
        assertNull(parse("config", "rollout", "start", "lobby", credential, "actor:console"))
        assertNull(parse("config", "rollout", "status", "lobby"))
        assertNull(parse("config", "rollout", "promote", credential, "actor:console"))
        assertNull(parse("config", "rollout", "rollback", "42", credential))
        for (invalid in listOf("", "two tokens", "two\nlines", "x".repeat(257))) {
            assertNull(parse("config", "rollout", "start", "lobby", invalid))
            assertNull(parse("config", "rollout", "promote", invalid))
            assertNull(parse("config", "rollout", "rollback", invalid))
        }
    }

    @Test
    fun `canary input is a bounded list of exact lowercase backend IDs without duplicates`() {
        val maxId = "x".repeat(64)
        assertEquals(RolloutAction.Preview(setOf(maxId)), parse("config", "rollout", "preview", maxId))
        val manyIds = (1..128).map { "backend-$it" }.toSet()
        assertEquals(RolloutAction.Preview(manyIds), parse("config", "rollout", "preview", manyIds.joinToString(",")))
        for (invalid in listOf("", "*", "Lobby", "lobby ", "lobby, survival", "lobby,", ",lobby", "lobby,,survival",
            "lobby,lobby", "lobby/west", "lobby;survival", "-lobby", "后端", "$maxId-x", manyIds.joinToString(",") + ",extra")) {
            assertNull(parse("config", "rollout", "preview", invalid), invalid)
            assertNull(parse("config", "rollout", "start", invalid, "token"), invalid)
        }
    }

    @Test
    fun `tab completion returns only fixed command labels`() {
        assertEquals(listOf("config"), ConfigCommandRouter.suggest(emptyList()))
        assertEquals(listOf("config"), ConfigCommandRouter.suggest(listOf("Con")))
        assertEquals(listOf("preview", "publish", "rollback", "status", "history", "rollout"), ConfigCommandRouter.suggest(listOf("config", "")))
        assertEquals(listOf("preview", "publish"), ConfigCommandRouter.suggest(listOf("config", "P")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "publish", "")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollback", "")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollback", "42", "")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "history", "")))
        assertEquals(listOf("preview", "start", "status", "promote", "rollback"), ConfigCommandRouter.suggest(listOf("config", "rollout", "")))
        assertEquals(listOf("promote"), ConfigCommandRouter.suggest(listOf("CONFIG", "ROLLOUT", "PrO")))
        for (command in listOf("preview", "start", "promote", "rollback")) {
            assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollout", command, "")))
        }
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollout", "start", "lobby", "")))
    }

    private fun parse(vararg args: String): ConfigAction? = ConfigCommandRouter.parse(args.asList())
}
