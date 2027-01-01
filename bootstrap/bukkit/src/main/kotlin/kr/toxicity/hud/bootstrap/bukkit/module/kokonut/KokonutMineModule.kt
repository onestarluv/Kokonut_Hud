package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import kr.gomsv.kokonutCore.api.util.ServerNicknameUtil
import kr.toxicity.hud.api.bukkit.trigger.HudBukkitEventTrigger
import kr.toxicity.hud.api.listener.HudListener
import kr.toxicity.hud.api.placeholder.HudPlaceholder
import kr.toxicity.hud.api.update.UpdateEvent
import kr.toxicity.hud.api.yaml.YamlObject
import kr.toxicity.hud.bootstrap.bukkit.module.BukkitModule
import org.bukkit.Bukkit
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.function.Function

/**
 * 에고광산의 층·남은 시간과 파티원(컴파일 의존 없음, Kokonut_Mine이 탐험 중인 플레이어에게 단 메타데이터로 받는다).
 *
 * `kokonut_mine_hud` = Object[]{층 String, 지형 String, 남은 ms Long, 전체 ms Long, 멈춤 Boolean, 파티원 Map<UUID, 층 String>}
 *
 * [mine_visible](1이면 표시), 시계 [mine_clock_panel]·[mine_clock_label]·[mine_clock_value]·[mine_clock_bar],
 * 파티원 [mine_mate1_panel]…(같은 네 가지)와 머리 [mine_mate1_head](계정 이름, 빈 칸이면 ""), [mine_down](그 플레이어가 쓰러졌으면 1).
 *
 * 메인 스레드가 5틱마다 카드를 만들고 렌더링은 만들어 둔 카드만 읽는다.
 */
class KokonutMineModule : BukkitModule {
    private val cards = MineCards(NoticeFont.load())

    /** 플레이어마다 [시계, 파티원…]. */
    @Volatile
    private var shown: Map<UUID, List<MineCard>> = emptyMap()

    @Volatile
    private var down: Set<UUID> = emptySet()

    override val triggers: Map<String, (YamlObject) -> HudBukkitEventTrigger<*>> = emptyMap()
    override val listeners: Map<String, (YamlObject) -> (UpdateEvent) -> HudListener> = emptyMap()
    override val booleans: Map<String, HudPlaceholder<Boolean>> = emptyMap()

    override val strings: Map<String, HudPlaceholder<String>> = (0..MineCards.MATES).flatMap { slot ->
        val name = if (slot == 0) "clock" else "mate$slot"
        listOf(
            "${name}_panel" to text(slot) { panel },
            "${name}_label" to text(slot) { label },
            "${name}_value" to text(slot) { value },
            "${name}_bar" to text(slot) { bar },
        ) + if (slot == 0) emptyList() else listOf("${name}_head" to text(slot) { head })
    }.toMap()

    override val numbers: Map<String, HudPlaceholder<Number>> = mapOf(
        "visible" to HudPlaceholder.of { _, _ -> Function { player -> if (player.uuid() in shown) 1 else 0 } },
        "down" to HudPlaceholder.of { _, _ -> Function { player -> if (player.uuid() in down) 1 else 0 } },
    )

    override fun start() {
        val plugin = JavaPlugin.getProvidingPlugin(KokonutMineModule::class.java)
        Bukkit.getScheduler().runTaskTimer(plugin, Runnable { tick() }, 20L, 5L)
    }

    private fun tick() {
        val fallen = HashSet<UUID>()
        val next = HashMap<UUID, List<MineCard>>()
        for (player in Bukkit.getOnlinePlayers()) {
            if (player.hasMetadata(HUD_OFF_KEY)) continue
            val state = MineState.of(player.getMetadata(KEY).firstOrNull()?.value()) ?: continue
            next[player.uniqueId] = buildList {
                add(cards.clock(state.floor, state.theme, state.left, state.limit, state.paused))
                for ((id, floor) in state.mates) {
                    if (size > MineCards.MATES) break
                    val mate = Bukkit.getPlayer(id) ?: continue
                    val card = mate(mate, floor.takeIf { it != state.floor })
                    if (card.down) fallen += id
                    add(card)
                }
            }
        }
        down = fallen
        shown = next
    }

    private fun mate(mate: Player, away: String?) = cards.mate(
        mate.name, ServerNicknameUtil.displayName(mate), if (mate.isDead) 0.0 else mate.health,
        mate.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0, away,
    )

    private fun text(slot: Int, select: MineCard.() -> String): HudPlaceholder<String> = HudPlaceholder.of { _, _ ->
        Function { player -> shown[player.uuid()]?.getOrNull(slot)?.select() ?: "" }
    }

    companion object {
        const val KEY = "kokonut_mine_hud"

        /** Kokonut_UI 설정 "광산 HUD 표시"를 끈 동안 달려 있는 메타데이터. */
        const val HUD_OFF_KEY = "kokonut_ui.mine_hud_off"
    }
}

/** 메타데이터를 읽은 값. 형식이 다르면(옛 버전) null. */
class MineState(val floor: String, val theme: String, val left: Long, val limit: Long, val paused: Boolean, val mates: Map<UUID, String>) {
    companion object {
        fun of(raw: Any?): MineState? {
            val parts = raw as? Array<*> ?: return null
            if (parts.size < 6) return null
            return MineState(
                parts[0] as? String ?: return null, parts[1] as? String ?: return null,
                parts[2] as? Long ?: return null, parts[3] as? Long ?: return null, parts[4] as? Boolean ?: return null,
                (parts[5] as? Map<*, *> ?: return null).entries.mapNotNull { (id, floor) ->
                    if (id is UUID && floor is String) id to floor else null
                }.toMap(),
            )
        }
    }
}
