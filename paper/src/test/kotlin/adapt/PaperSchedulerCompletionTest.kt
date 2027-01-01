package adapt

import io.papermc.paper.threadedregions.scheduler.EntityScheduler
import io.papermc.paper.threadedregions.scheduler.ScheduledTask as NativeTask
import org.bukkit.Server
import org.bukkit.entity.Entity
import org.bukkit.plugin.Plugin
import org.bukkit.scheduler.BukkitScheduler
import org.bukkit.scheduler.BukkitTask
import org.meowcat.eclean.paper.adapt.PaperScheduler
import java.lang.reflect.Proxy
import java.util.function.Consumer
import java.util.logging.Logger
import kotlin.test.*

class PaperSchedulerCompletionTest {
    private val plugin = Proxy.newProxyInstance(Plugin::class.java.classLoader, arrayOf(Plugin::class.java)) { _, method, _ ->
        when (method.name) { "getLogger" -> Logger.getAnonymousLogger(); "getName" -> "EClean-test"; else -> null }
    } as Plugin

    @Test fun `retired entity resolves cancellation instead of leaving an unfinished task`() {
        val entity = entity { _, args -> (args!![2] as Runnable).run(); null }
        var calls = 0
        val future = PaperScheduler(plugin).submitForEntity(entity) { calls++ }
        assertTrue(future.isCancelled)
        assertEquals(0, calls)
    }

    @Test fun `shutdown cancels queued entity task and resolves its future`() {
        var cancelled = false
        val native = Proxy.newProxyInstance(NativeTask::class.java.classLoader, arrayOf(NativeTask::class.java)) { _, method, _ ->
            if (method.name == "cancel") cancelled = true
            method.returnType.enumConstants?.firstOrNull()
        } as NativeTask
        val scheduler = PaperScheduler(plugin)
        val future = scheduler.submitForEntity(entity { _, _ -> native }) { error("Must not run") }
        assertFalse(future.isDone)
        scheduler.cancelAll()
        assertTrue(cancelled)
        assertTrue(future.isCancelled)
        val rejected = scheduler.submitForEntity(entity { _, _ -> error("Disabled scheduler must not submit") }) {}
        assertTrue(rejected.isCancelled)
    }

    @Test fun `entity task exception is observable and completes once`() {
        val entity = entity { _, args ->
            @Suppress("UNCHECKED_CAST")
            (args!![1] as Consumer<NativeTask?>).accept(null)
            null
        }
        val scheduler = PaperScheduler(plugin)
        var calls = 0
        val future = scheduler.submitForEntity(entity) { calls++; error("test failure") }
        assertTrue(future.isCompletedExceptionally)
        scheduler.cancelAll()
        assertEquals(1, calls)
    }

    @Test fun `Paper configuration uses Bukkit's pause-aware owner queue and cancels on shutdown`() {
        val pending = ArrayDeque<Runnable>()
        var cancellations = 0
        val handle = Proxy.newProxyInstance(BukkitTask::class.java.classLoader, arrayOf(BukkitTask::class.java)) { _, method, _ ->
            if (method.name == "cancel") cancellations++
            null
        } as BukkitTask
        val queue = Proxy.newProxyInstance(BukkitScheduler::class.java.classLoader, arrayOf(BukkitScheduler::class.java)) { _, method, args ->
            assertEquals("runTask", method.name)
            pending.add(args!![1] as Runnable)
            handle
        } as BukkitScheduler
        val server = Proxy.newProxyInstance(Server::class.java.classLoader, arrayOf(Server::class.java)) { _, method, _ ->
            if (method.name == "getScheduler") queue else null
        } as Server
        val plugin = Proxy.newProxyInstance(Plugin::class.java.classLoader, arrayOf(Plugin::class.java)) { _, method, _ ->
            when (method.name) { "getServer" -> server; "getLogger" -> Logger.getAnonymousLogger(); else -> null }
        } as Plugin

        val scheduler = PaperScheduler(plugin)
        var commits = 0
        val first = scheduler.submitConfiguration { commits++ }
        assertFalse(first.isDone)
        pending.removeFirst().run()
        first.join()
        val second = scheduler.submitConfiguration { commits++ }
        scheduler.cancelAll()
        pending.removeFirst().run()
        assertTrue(second.isCancelled)
        assertEquals(1, commits)
        assertEquals(1, cancellations)
    }

    private fun entity(dispatch: (java.lang.reflect.Method, Array<out Any?>?) -> Any?): Entity {
        val entityScheduler = Proxy.newProxyInstance(EntityScheduler::class.java.classLoader, arrayOf(EntityScheduler::class.java)) { _, method, args ->
            dispatch(method, args)
        }
        return Proxy.newProxyInstance(Entity::class.java.classLoader, arrayOf(Entity::class.java)) { _, method, _ ->
            if (method.name == "getScheduler") entityScheduler else null
        } as Entity
    }
}
