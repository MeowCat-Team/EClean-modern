package feature.trashcan

import org.meowcat.eclean.feature.trashcan.ItemSearchLanguages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ItemSearchLanguagesTest {
    @Test fun `item and block names follow the actual client locale`() {
        val pickaxe = "item.minecraft.diamond_pickaxe"
        val stone = "block.minecraft.stone"
        assertEquals("Diamond Pickaxe", ItemSearchLanguages.names("en_us")[pickaxe])
        assertEquals("钻石镐", ItemSearchLanguages.names("zh_cn")[pickaxe])
        assertEquals("鑽石鎬", ItemSearchLanguages.names("zh_tw")[pickaxe])
        assertEquals("ダイヤモンドのツルハシ", ItemSearchLanguages.names("ja_jp")[pickaxe])
        assertEquals("حجر", ItemSearchLanguages.names("ar_sa")[stone])
        assertEquals("Stein", ItemSearchLanguages.names("de_de")[stone])
        assertEquals("Stoa", ItemSearchLanguages.names("bar")[stone])
        assertEquals("Grey Dye", ItemSearchLanguages.names("en_gb")["item.minecraft.gray_dye"])
        assertEquals("迅捷药水", ItemSearchLanguages.names("zh_cn")["item.minecraft.potion.effect.swiftness"])
    }

    @Test fun `variants of the same locale code share their cached names`() {
        val names = ItemSearchLanguages.names("zh_CN")
        assertTrue(names.isNotEmpty())
        assertSame(names, ItemSearchLanguages.names("ZH-CN"))
    }

    @Test fun `unknown and unsafe locales leave fallback up to the caller`() {
        for (locale in listOf("", "unknown", "custom_pack", "../en_us", "en_us.json", "en/us", " en_us", "a".repeat(100))) {
            assertTrue(ItemSearchLanguages.names(locale).isEmpty(), locale)
        }
        assertTrue(ItemSearchLanguages.names("en_us").isNotEmpty())
    }

    @Test fun `every indexed locale has an offline name table and no unrelated strings`() {
        val directory = requireNotNull(ItemSearchLanguages::class.java.getResourceAsStream("/eclean/trash-search/locales.tsv"))
            .bufferedReader().use { it.readLines() }
        val codes = directory.map { it.substringBefore('\t') }
        assertEquals(145, codes.size)
        assertEquals(codes.size, codes.toSet().size)
        for (code in codes) {
            val names = ItemSearchLanguages.names(code)
            assertTrue(names.size >= 1_900, "$code has ${names.size} item/block labels")
            assertFalse("item.minecraft.music_disc_13.desc" in names, code)
            assertFalse("language.name" in names, code)
        }
    }
}
