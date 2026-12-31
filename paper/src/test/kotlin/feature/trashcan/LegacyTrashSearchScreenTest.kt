package feature.trashcan

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.meowcat.eclean.common.api.ScheduledTask
import org.meowcat.eclean.common.api.Scheduler
import org.meowcat.eclean.feature.trashcan.ItemSearchCandidate
import org.meowcat.eclean.menu.trashcan.LegacyTrashSearchScreen
import org.meowcat.eclean.platform.Schedulers
import org.mockbukkit.mockbukkit.entity.PlayerMock
import plugin
import server
import setupMockBukkit
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LegacyTrashSearchScreenTest {
    companion object {
        @JvmStatic @BeforeAll fun setup() = setupMockBukkit()
    }

    private val screen = LegacyTrashSearchScreen
    private val pending = mutableListOf<() -> Unit>()
    private lateinit var viewer: PlayerMock

    @BeforeEach fun setupViewer() {
        viewer = server.addPlayer()
        viewer.inventory.clear()
        Schedulers.init(object : Scheduler by plugin.services.commonPlatform.scheduler {
            override fun runLaterForEntity(entityId: String, delayTicks: Long, task: () -> Unit): ScheduledTask? {
                assertEquals(viewer.uniqueId.toString(), entityId)
                assertEquals(1L, delayTicks)
                pending += task
                return null
            }
        })
    }

    @AfterEach fun resetScheduler() {
        screen.dismiss(viewer)
        Schedulers.init(plugin.services.commonPlatform.scheduler)
    }

    @Test fun `candidate screen blocks inventory movement and selects at most once after the click event`() {
        val item = ItemSearchCandidate("minecraft:diamond", "item.minecraft.diamond")
        val selected = mutableListOf<ItemSearchCandidate>()
        screen.showChoices(viewer, "<green>Matches", listOf(item), { selected += it }, {}, {})
        val inventory = viewer.openInventory.topInventory
        assertTrue(screen.owns(viewer, inventory))

        for (type in listOf(ClickType.NUMBER_KEY, ClickType.SWAP_OFFHAND, ClickType.DROP, ClickType.CONTROL_DROP,
                ClickType.DOUBLE_CLICK, ClickType.MIDDLE, ClickType.SHIFT_LEFT)) {
            assertTrue(click(0, type).isCancelled)
            assertTrue(click(inventory.size, type).isCancelled)
        }
        assertTrue(click(-999, ClickType.LEFT).isCancelled)
        assertTrue(InventoryDragEvent(viewer.openInventory, ItemStack(Material.AIR), ItemStack(Material.STONE, 2),
            false, mapOf(0 to ItemStack(Material.STONE), inventory.size to ItemStack(Material.STONE)))
            .also { server.pluginManager.callEvent(it) }.isCancelled)
        assertTrue(pending.isEmpty(), "Unsafe gestures must not trigger search actions")

        assertTrue(click(0, ClickType.LEFT).isCancelled)
        assertTrue(click(0, ClickType.RIGHT).isCancelled)
        assertTrue(selected.isEmpty(), "Search callbacks must not run inside an InventoryClickEvent")
        runPending()
        assertEquals(listOf(item), selected)

        screen.dismiss(viewer)
        assertTrue(inventory.contents.filterNotNull().all { it.type.isAir })
        assertTrue(viewer.inventory.contents.filterNotNull().all { it.type.isAir })
    }

    @Test fun `close clears synthetic stacks synchronously and only ESC invokes cancel`() {
        var cancels = 0
        for (reason in listOf(InventoryCloseEvent.Reason.PLUGIN, InventoryCloseEvent.Reason.PLAYER)) {
            screen.showChoices(viewer, "No matches", emptyList(), {}, {}, { cancels++ })
            val inventory = viewer.openInventory.topInventory
            assertEquals(2, inventory.contents.filterNotNull().count { !it.type.isAir })
            viewer.closeInventory(reason)
            assertTrue(inventory.contents.filterNotNull().all { it.type.isAir })
            assertEquals(0, cancels, "Close callbacks must not run inside an InventoryCloseEvent")
            runPending()
            assertEquals(if (reason == InventoryCloseEvent.Reason.PLAYER) 1 else 0, cancels)
        }
    }

    @Test fun `forget retires callbacks but keeps stale view protected until close`() {
        var actions = 0
        screen.showChoices(viewer, "No matches", emptyList(), {}, { actions++ }, { actions++ })
        val inventory = viewer.openInventory.topInventory
        assertTrue(click(inventory.size - 3, ClickType.LEFT).isCancelled)
        screen.forget(viewer)
        assertTrue(screen.owns(viewer, inventory))
        assertTrue(click(inventory.size - 1, ClickType.LEFT).isCancelled)
        viewer.closeInventory(InventoryCloseEvent.Reason.PLAYER)
        runPending()
        assertEquals(0, actions)
        assertTrue(inventory.contents.filterNotNull().all { it.type.isAir })

        val unrelated = Bukkit.createInventory(null, 9)
        viewer.openInventory(unrelated)
        screen.dismiss(viewer)
        assertSame(unrelated, viewer.openInventory.topInventory)
    }

    private fun click(slot: Int, type: ClickType): InventoryClickEvent = InventoryClickEvent(
        viewer.openInventory, InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.PICKUP_ALL,
    ).also { server.pluginManager.callEvent(it) }

    private fun runPending() {
        val tasks = pending.toList()
        pending.clear()
        tasks.forEach { it() }
    }
}
