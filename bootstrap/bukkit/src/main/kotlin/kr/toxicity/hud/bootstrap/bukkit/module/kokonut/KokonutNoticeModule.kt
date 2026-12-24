package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.notice.NoticeBroadcastEvent
import kr.toxicity.hud.api.bukkit.trigger.HudBukkitEventTrigger
import kr.toxicity.hud.api.listener.HudListener
import kr.toxicity.hud.api.placeholder.HudPlaceholder
import kr.toxicity.hud.api.update.UpdateEvent
import kr.toxicity.hud.api.yaml.YamlObject
import kr.toxicity.hud.bootstrap.bukkit.module.BukkitModule
import org.bukkit.Bukkit
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import java.util.function.Function

/**
 * 공지 배너. Core가 `/g 공지`·`/g 경고`를 받을 때 서버마다 부르는 [NoticeBroadcastEvent]를 화면 위쪽에 띄운다.
 *
 * [notice_visible](1이면 표시), [notice_panel](판), [notice_title], [notice_line1]~[notice_line3].
 */
class KokonutNoticeModule : BukkitModule {
    private val queue = NoticeQueue(NoticeFont.load())
    private val clock = UnfoldClock()

    override val triggers: Map<String, (YamlObject) -> HudBukkitEventTrigger<*>> = emptyMap()
    override val listeners: Map<String, (YamlObject) -> (UpdateEvent) -> HudListener> = emptyMap()
    override val booleans: Map<String, HudPlaceholder<Boolean>> = emptyMap()

    override val strings: Map<String, HudPlaceholder<String>> = mapOf(
        "panel" to text { panel(it) },
        "title" to text { title(it) },
        "line1" to text { line(0, it) },
        "line2" to text { line(1, it) },
        "line3" to text { line(2, it) },
    )
    override val numbers: Map<String, HudPlaceholder<Number>> = mapOf(
        "visible" to HudPlaceholder.of { _, _ -> Function { if (queue.visible(System.currentTimeMillis()) == null) 0 else 1 } },
    )

    override fun start() {
        val plugin = JavaPlugin.getProvidingPlugin(KokonutNoticeModule::class.java)
        Bukkit.getPluginManager().registerEvent(NoticeBroadcastEvent::class.java, object : Listener {}, EventPriority.MONITOR, { _, event ->
            if (event is NoticeBroadcastEvent) queue.show(event.type(), event.message(), System.currentTimeMillis())
        }, plugin)
        Bukkit.getPluginManager().registerEvent(PlayerQuitEvent::class.java, object : Listener {}, EventPriority.MONITOR, { _, event ->
            if (event is PlayerQuitEvent) clock.forget(event.player.uniqueId)
        }, plugin)
    }

    private fun text(select: NoticePanel.(Unfold) -> String): HudPlaceholder<String> = HudPlaceholder.of { _, _ ->
        Function { player ->
            val now = System.currentTimeMillis()
            queue.visible(now)?.let {
                it.panel.select(clock.state(player.uuid(), it, now, it.until - UnfoldClock.CLOSE_MILLIS, player.gameTick()))
            } ?: ""
        }
    }
}
