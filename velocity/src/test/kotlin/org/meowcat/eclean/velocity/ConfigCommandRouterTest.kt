package org.meowcat.eclean.velocity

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
        assertNull(parse("config", "history", "1"))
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
    fun `rollback revisions must be positive ASCII integers without overflow`() {
        assertEquals(ConfigAction.PreviewRollback(Long.MAX_VALUE), parse("config", "rollback", Long.MAX_VALUE.toString()))
        for (revision in listOf("", "0", "-1", "+1", "1.2", " 1", "one", "１", "9223372036854775808")) {
            assertNull(parse("config", "rollback", revision), revision)
        }
    }

    @Test
    fun `tab completion returns only fixed command labels`() {
        assertEquals(listOf("config"), ConfigCommandRouter.suggest(emptyList()))
        assertEquals(listOf("config"), ConfigCommandRouter.suggest(listOf("Con")))
        assertEquals(listOf("preview", "publish", "rollback", "status", "history"), ConfigCommandRouter.suggest(listOf("config", "")))
        assertEquals(listOf("preview", "publish"), ConfigCommandRouter.suggest(listOf("config", "P")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "publish", "")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollback", "")))
        assertEquals(emptyList(), ConfigCommandRouter.suggest(listOf("config", "rollback", "42", "")))
    }

    private fun parse(vararg args: String): ConfigAction? = ConfigCommandRouter.parse(args.asList())
}
