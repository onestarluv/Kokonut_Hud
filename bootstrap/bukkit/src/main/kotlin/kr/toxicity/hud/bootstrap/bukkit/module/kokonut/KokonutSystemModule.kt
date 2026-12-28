package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.notice.SystemMessageEvent
import kr.toxicity.hud.api.BetterHudAPI
import kr.toxicity.hud.api.bukkit.nms.ActionBarWatcher
import kr.toxicity.hud.api.bukkit.trigger.HudBukkitEventTrigger
import kr.toxicity.hud.api.listener.HudListener
import kr.toxicity.hud.api.placeholder.HudPlaceholder
import kr.toxicity.hud.api.update.UpdateEvent
import kr.toxicity.hud.api.yaml.YamlObject
import kr.toxicity.hud.bootstrap.bukkit.module.BukkitModule
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import java.util.function.Function

/**
 * 핫바 위 시스템 메시지. Core `MessageUtil.sendActionBar`와 `sendWarning`이 부르는 [SystemMessageEvent]를 받아 그린다.
 * HUD가 꺼져 있거나 그릴 수 없는 글이면 받지 않으며, 그때는 Core가 액션바에 한 줄로 보낸다.
 *
 * [system_visible](1이면 표시), [system_panel](판), [system_warning](경고 판), [system_sign](경고 표시),
 * [system_line1]~[system_line4](위에서 아래로, 짧은 글은 아래 칸부터).
 */
class KokonutSystemModule : BukkitModule {
    private val messages = SystemMessages(NoticeFont.load())
    private val clock = UnfoldClock()

    override val triggers: Map<String, (YamlObject) -> HudBukkitEventTrigger<*>> = emptyMap()
    override val listeners: Map<String, (YamlObject) -> (UpdateEvent) -> HudListener> = emptyMap()
    override val booleans: Map<String, HudPlaceholder<Boolean>> = emptyMap()

    override val strings: Map<String, HudPlaceholder<String>> = mapOf(
        "panel" to text { panel(it) },
        "warning" to text { warningPanel(it) },
        "sign" to text { sign(it) },
    ) + (0..<SystemPanel.MAX_LINES).associate { slot -> "line${slot + 1}" to text { line(slot, it) } }
    override val numbers: Map<String, HudPlaceholder<Number>> = mapOf(
        "visible" to HudPlaceholder.of { _, _ -> Function { if (messages.visible(it.uuid(), System.currentTimeMillis()) == null) 0 else 1 } },
    )

    override fun start() {
        val plugin = JavaPlugin.getProvidingPlugin(KokonutSystemModule::class.java)
        val listener = object : Listener {}
        val manager = Bukkit.getPluginManager()
        manager.registerEvent(SystemMessageEvent::class.java, listener, EventPriority.NORMAL, { _, event ->
            if (event is SystemMessageEvent && !event.isShown) event.isShown = show(event)
        }, plugin)
        manager.registerEvent(PlayerQuitEvent::class.java, listener, EventPriority.MONITOR, { _, event ->
            if (event is PlayerQuitEvent) {
                messages.forget(event.player.uniqueId)
                clock.forget(event.player.uniqueId)
            }
        }, plugin)
        ActionBarWatcher.listen { messages.yieldToActionBar(it, System.currentTimeMillis()) }
    }

    private fun show(event: SystemMessageEvent): Boolean {
        val hud = BetterHudAPI.inst()
        val player = hud.playerManager.getHudPlayer(event.player.uniqueId) ?: return false
        if (hud.isOnReload || !player.isHudEnabled || player.huds.none { it.name == HUD }) return false
        val text = SystemMessages.plain(event.message()) ?: return false
        if (!messages.show(event.player.uniqueId, text, System.currentTimeMillis(), event.isWarning)) return false
        event.player.sendActionBar(Component.empty()) // 같은 자리에 남아 있는 앞의 액션바를 지운다
        return true
    }

    private fun text(select: SystemPanel.(Unfold) -> String): HudPlaceholder<String> = HudPlaceholder.of { _, _ ->
        Function { player ->
            val now = System.currentTimeMillis()
            messages.visible(player.uuid(), now)?.let {
                it.panel.select(clock.state(player.uuid(), it.card, now, it.until - UnfoldClock.CLOSE_MILLIS, player.gameTick()))
            } ?: ""
        }
    }

    private companion object {
        const val HUD = "system_hud"
    }
}
