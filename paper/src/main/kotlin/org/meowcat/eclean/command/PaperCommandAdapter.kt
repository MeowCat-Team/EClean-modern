package org.meowcat.eclean.command

import net.kyori.adventure.text.Component
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.meowcat.eclean.common.api.CommonCommandSender
import org.meowcat.eclean.common.api.CommonLocation
import org.meowcat.eclean.common.api.CommonPlayer
import org.meowcat.eclean.lang.MLang
import org.meowcat.eclean.platform.captureLocale
import org.meowcat.eclean.platform.deliver

fun CommandSender.toCommon(): CommonCommandSender = PaperCommandSender(this)

private open class PaperCommandSender(private val sender: CommandSender) : CommonCommandSender {
    override val name: String = sender.name
    override val locale: String? = sender.captureLocale()
    override fun hasPermission(node: String): Boolean = sender.hasEcleanPermission(node)
    override fun sendMessage(component: Component) = sender.deliver(component)
}

fun Player.toCommonPlayer(): CommonPlayer = object : PaperCommandSender(this), CommonPlayer {
    override val uniqueId: String = this@toCommonPlayer.uniqueId.toString()
    override val worldName: String = this@toCommonPlayer.world.name
    override val location: CommonLocation = this@toCommonPlayer.location.let {
        CommonLocation(worldName, it.x, it.y, it.z)
    }
}

class PaperMessageProvider(private val locale: String?) : MessageProvider {
    override fun itemName(type: String): Any = runCatching {
        org.meowcat.eclean.util.RichText(org.meowcat.eclean.util.miniMessage.serialize(
            Component.translatable(org.bukkit.Material.valueOf(type).translationKey())
                .append(Component.text(" ($type)"))))
    }.getOrDefault(type)
    override fun entityName(type: String): Any = runCatching {
        org.meowcat.eclean.util.RichText(org.meowcat.eclean.util.miniMessage.serialize(
            Component.translatable(org.bukkit.entity.EntityType.valueOf(type).translationKey())
                .append(Component.text(" ($type)"))))
    }.getOrDefault(type)
    override fun get(key: String, vararg args: Pair<String, Any>): String = MLang.getFor(locale, key, *args)
}
