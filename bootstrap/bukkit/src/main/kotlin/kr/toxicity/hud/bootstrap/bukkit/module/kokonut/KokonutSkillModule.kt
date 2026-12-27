package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.skill.SkillXpEvent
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
 * 숙련도 경험치 카드. Core의 [SkillXpEvent]를 받아 화면 왼쪽에 잠시 띄운다.
 *
 * [skill_visible](1이면 표시), 칸마다 [skill_panel1](판), [skill_name1](이름과 레벨), [skill_gain1](얻은 양), [skill_bar1](막대). 둘째 칸은 2.
 */
class KokonutSkillModule : BukkitModule {
    private val cards = SkillCards(NoticeFont.load())
    private val clocks = List(SkillCards.SLOTS) { UnfoldClock() }

    override val triggers: Map<String, (YamlObject) -> HudBukkitEventTrigger<*>> = emptyMap()
    override val listeners: Map<String, (YamlObject) -> (UpdateEvent) -> HudListener> = emptyMap()
    override val booleans: Map<String, HudPlaceholder<Boolean>> = emptyMap()

    override val strings: Map<String, HudPlaceholder<String>> = clocks.indices.flatMap { slot ->
        listOf(
            "panel${slot + 1}" to text(slot) { panel(it) },
            "name${slot + 1}" to text(slot) { name(it) },
            "gain${slot + 1}" to text(slot) { gain(it) },
            "bar${slot + 1}" to text(slot) { bar(it) },
        )
    }.toMap()
    override val numbers: Map<String, HudPlaceholder<Number>> = mapOf(
        "visible" to HudPlaceholder.of { _, _ ->
            Function { player ->
                val now = System.currentTimeMillis()
                if (clocks.indices.any { cards.visible(player.uuid(), it, now) != null }) 1 else 0
            }
        },
    )

    override fun start() {
        val plugin = JavaPlugin.getProvidingPlugin(KokonutSkillModule::class.java)
        val listener = object : Listener {}
        val manager = Bukkit.getPluginManager()
        manager.registerEvent(SkillXpEvent::class.java, listener, EventPriority.MONITOR, { _, event ->
            if (event is SkillXpEvent && !event.player.hasMetadata(HUD_OFF_KEY)) {
                cards.gain(event.player.uniqueId, event.skill(), event.gained(), event.progress(), System.currentTimeMillis())
            }
        }, plugin)
        manager.registerEvent(PlayerQuitEvent::class.java, listener, EventPriority.MONITOR, { _, event ->
            if (event is PlayerQuitEvent) {
                cards.forget(event.player.uniqueId)
                clocks.forEach { it.forget(event.player.uniqueId) }
            }
        }, plugin)
    }

    private fun text(slot: Int, select: SkillCard.(Unfold) -> String): HudPlaceholder<String> = HudPlaceholder.of { _, _ ->
        Function { player ->
            val now = System.currentTimeMillis()
            cards.visible(player.uuid(), slot, now)?.let {
                it.card.select(clocks[slot].state(player.uuid(), it.key, now, it.until - UnfoldClock.CLOSE_MILLIS, player.gameTick()))
            } ?: ""
        }
    }

    private companion object {
        /** Kokonut_UI `PlayerSettings.Setting.SKILL_XP_HUD`를 끈 동안 달려 있는 메타데이터. */
        const val HUD_OFF_KEY = "kokonut_ui.skill_xp_hud_off"
    }
}
