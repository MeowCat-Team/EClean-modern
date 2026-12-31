package feature.trashcan

import org.meowcat.eclean.feature.trashcan.ItemSearch
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.feature.trashcan.ItemSearchResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ItemSearchTest {
    private val diamond = candidate("minecraft:diamond")
    private val pickaxe = candidate("minecraft:diamond_pickaxe")
    private val sword = candidate("minecraft:diamond_sword")
    private val stone = candidate("minecraft:stone")

    @Test fun `empty input is distinct from an unknown term`() {
        assertEquals(ItemSearchResult.Empty, ItemSearch.find("　_-/ \t", listOf(stone), emptyMap()))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("bananas", listOf(stone), emptyMap()))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("stone", emptyList(), emptyMap()))
    }

    @Test fun `vanilla Chinese names are matched by translation key with English available too`() {
        val items = listOf(sword, pickaxe)
        val chinese = mapOf(pickaxe.translationKey to "钻石镐", sword.translationKey to "钻石剑")
        val english = mapOf(pickaxe.translationKey to "Diamond Pickaxe", sword.translationKey to "Diamond Sword")

        assertEquals(ItemSearchResult.Matches(listOf(pickaxe)), ItemSearch.find("钻石镐", items, chinese, english))
        assertEquals(ItemSearchResult.Matches(listOf(pickaxe, sword)), ItemSearch.find("钻石", items, chinese, english))
        assertEquals(ItemSearchResult.Matches(listOf(sword)), ItemSearch.find("石剑", items, chinese, english))
        assertEquals(ItemSearchResult.Matches(listOf(sword)), ItemSearch.find("ＤＩＡＭＯＮＤ　 Sword", items, chinese, english))
    }

    @Test fun `name aliases support accents separators width and a distinct English fallback`() {
        val item = candidate("minecraft:paper")
        val names = mapOf(item.translationKey to "Étiquette–du café")
        val english = mapOf(item.translationKey to "Café Ticket")

        assertEquals(ItemSearchResult.Matches(listOf(item)), ItemSearch.find("etiquette_du CAFE\u0301", listOf(item), names, english))
        assertEquals(ItemSearchResult.Matches(listOf(item)), ItemSearch.find("ＣＡＦＥ/TICKET", listOf(item), names, english))
        assertEquals(ItemSearchResult.Matches(listOf(item)), ItemSearch.find("cafe ticket", listOf(item), emptyMap(), english))
    }

    @Test fun `combining marks that distinguish non Latin words are preserved`() {
        val bed = candidate("minecraft:white_bed")
        val lead = candidate("minecraft:lead")
        val names = mapOf(bed.translationKey to "ベッド", lead.translationKey to "ペット")

        assertEquals(ItemSearchResult.Matches(listOf(bed)), ItemSearch.find("ﾍﾞｯﾄﾞ", listOf(bed, lead), names))
        assertEquals(ItemSearchResult.Matches(listOf(lead)), ItemSearch.find("ペット", listOf(bed, lead), names))
    }

    @Test fun `qualified IDs distinguish namespaces and literal paths before folded aliases`() {
        val hyphen = candidate("example:blue-stone")
        val underscore = candidate("example:blue_stone")
        val other = candidate("example_mod:blue-stone")
        val items = listOf(underscore, other, hyphen, stone)

        assertEquals(ItemSearchResult.Matches(listOf(hyphen)), ItemSearch.find("ＥＸＡＭＰＬＥ：BLUE-STONE", items, emptyMap()))
        assertEquals(ItemSearchResult.Matches(listOf(hyphen, underscore)), ItemSearch.find("example:blue sto", items, emptyMap()))
        assertEquals(ItemSearchResult.Matches(listOf(hyphen, underscore, other)), ItemSearch.find("blue stone", items, emptyMap()))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("example-mod:blue-stone", items, emptyMap()))
    }

    @Test fun `unnamespaced IDs are searchable without changing the returned candidate`() {
        val item = candidate("IRON_PICKAXE")

        assertEquals(ItemSearchResult.Matches(listOf(item)), ItemSearch.find("minecraft:iron_pickaxe", listOf(item), emptyMap()))
        assertEquals(ItemSearchResult.Matches(listOf(item)), ItemSearch.find("iron pickaxe", listOf(item), emptyMap()))
    }

    @Test fun `exact aliases beat partial results and retain collisions across sources once per candidate`() {
        val paper = candidate("minecraft:paper")
        val book = candidate("minecraft:book")
        val names = mapOf(paper.translationKey to "Diamond")
        val english = mapOf(book.translationKey to "Diamond", paper.translationKey to "Diamond")
        val items = listOf(sword, diamond, pickaxe, paper, diamond, book)

        assertEquals(ItemSearchResult.Matches(listOf(book, diamond, paper)), ItemSearch.find("diamond", items, names, english))
        assertEquals(ItemSearchResult.Matches(listOf(diamond)), ItemSearch.find("minecraft:diamond", items, names, english))
    }

    @Test fun `prefix matches precede substring matches and suppress typo suggestions`() {
        val substring = candidate("example:blue_stone")
        val prefix = candidate("minecraft:stone_bricks")
        val typo = candidate("minecraft:stove")
        val items = listOf(substring, typo, prefix)

        assertEquals(ItemSearchResult.Matches(listOf(prefix, substring)), ItemSearch.find("stone", items, emptyMap()))
    }

    @Test fun `typos produce suggestions rather than matches`() {
        val items = listOf(stone, pickaxe, sword)
        val english = mapOf(stone.translationKey to "Smooth Rock")

        assertEquals(ItemSearchResult.Suggestions(listOf(pickaxe)), ItemSearch.find("diamond pikcaxe", items, emptyMap()))
        assertEquals(ItemSearchResult.Suggestions(listOf(pickaxe)), ItemSearch.find("diamodn pikcaxe", items, emptyMap()))
        assertEquals(ItemSearchResult.Suggestions(listOf(stone)), ItemSearch.find("smoth rok", items, emptyMap(), english))
        assertEquals(ItemSearchResult.Suggestions(listOf(stone)), ItemSearch.find("sttone", items, emptyMap()))
        assertEquals(ItemSearchResult.Suggestions(listOf(stone)), ItemSearch.find("stoxe", items, emptyMap()))
        assertEquals(ItemSearchResult.Suggestions(listOf(stone)), ItemSearch.find("minecraft:stnoe", items, emptyMap()))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("other:stnoe", items, emptyMap()))
    }

    @Test fun `Chinese transpositions are suggested but unrelated and very short queries are not`() {
        val names = mapOf(diamond.translationKey to "钻石", pickaxe.translationKey to "钻石镐")
        val items = listOf(pickaxe, diamond, stone)

        assertEquals(ItemSearchResult.Suggestions(listOf(pickaxe)), ItemSearch.find("钻镐石", items, names))
        assertEquals(ItemSearchResult.Suggestions(listOf(diamond)), ItemSearch.find("石钻", items, names))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("木钻", items, names))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("地", items, names))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find("spore", items, names))
    }

    @Test fun `query bounds count code points and oversized input is not truncated into a match`() {
        val query = "𠀀".repeat(ItemSearch.MAX_QUERY_LENGTH)
        val names = mapOf(stone.translationKey to query)

        assertEquals(ItemSearchResult.Matches(listOf(stone)), ItemSearch.find(query, listOf(stone), names))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find(query + "𠀁", listOf(stone), names))
        assertEquals(ItemSearchResult.NotFound, ItemSearch.find(" ".repeat(ItemSearch.MAX_QUERY_LENGTH) + "stone", listOf(stone), names))
    }

    @Test fun `exact collisions and partial matches are bounded in deterministic order`() {
        val items = List(ItemSearch.MAX_MATCHES + 10) { index -> candidate("minecraft:stone_${index.toString().padStart(2, '0')}") }
        val names = items.associate { it.translationKey to "Rock" }
        val expected = ItemSearchResult.Matches(items.take(ItemSearch.MAX_MATCHES))

        assertEquals(expected, ItemSearch.find("rock", items.reversed(), names))
        assertEquals(expected, ItemSearch.find("stone", items.reversed(), names))
    }

    @Test fun `suggestions rank by distance and use stable bounded ID ordering for ties`() {
        val closer = candidate("z:abcdefhg")
        val items = ('i'..'p').map { candidate("example:abcde${it}xh") }
        val expected = ItemSearchResult.Suggestions(listOf(closer) + items.take(ItemSearch.MAX_SUGGESTIONS - 1))

        assertEquals(expected, ItemSearch.find("abcdefgh", (listOf(closer) + items).reversed(), emptyMap()))
    }

    private fun candidate(id: String) = ItemSearchCandidate(id, "item.${id.replace(':', '.')}")
}
