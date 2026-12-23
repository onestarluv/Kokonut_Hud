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
import org.bukkit.plugin.java.JavaPlugin
import java.util.function.Function

/**
 * 공지 배너. Core가 `/g 공지`·`/g 경고`를 받을 때 서버마다 부르는 [NoticeBroadcastEvent]를 화면 위쪽에 띄운다.
 *
 * [notice_type](0 없음 · 1 공지 · 2 경고), [notice_panel](줄 수 × 10 + 폭 단계), [notice_title], [notice_line1]~[notice_line3].
 */
class KokonutNoticeModule : BukkitModule {
    private val queue = NoticeQueue(NoticeFont.load())

    override val triggers: Map<String, (YamlObject) -> HudBukkitEventTrigger<*>> = emptyMap()
    override val listeners: Map<String, (YamlObject) -> (UpdateEvent) -> HudListener> = emptyMap()
    override val booleans: Map<String, HudPlaceholder<Boolean>> = emptyMap()

    override val strings: Map<String, HudPlaceholder<String>> = mapOf(
        "title" to placeholder { it?.title ?: "" },
        "line1" to placeholder { it?.line(0) ?: "" },
        "line2" to placeholder { it?.line(1) ?: "" },
        "line3" to placeholder { it?.line(2) ?: "" },
    )
    override val numbers: Map<String, HudPlaceholder<Number>> = mapOf(
        "type" to placeholder { it?.type ?: 0 },
        "panel" to placeholder { it?.panel ?: 0 },
    )

    override fun start() {
        val plugin = JavaPlugin.getProvidingPlugin(KokonutNoticeModule::class.java)
        Bukkit.getPluginManager().registerEvent(NoticeBroadcastEvent::class.java, object : Listener {}, EventPriority.MONITOR, { _, event ->
            if (event is NoticeBroadcastEvent) queue.show(event.type(), event.message(), System.currentTimeMillis())
        }, plugin)
    }

    private fun <T : Any> placeholder(select: (NoticePanel?) -> T): HudPlaceholder<T> =
        HudPlaceholder.of { _, _ -> Function { select(queue.visible(System.currentTimeMillis())) } }
}
