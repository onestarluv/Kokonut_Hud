package kr.toxicity.hud.bootstrap.bukkit.module.kokonut

import java.util.UUID

/** 위치 배너에 표시할 장소. [region]이면 영역 이름(한 줄), 아니면 바이옴 + 선택적 구조물(두 줄). */
data class Place(val title: String, val subtitle: String? = null, val region: Boolean = false) {
    val lines: Int get() = if (subtitle == null) 1 else 2

    /** 화면에 그릴 글자. 렌더링 스레드가 매번 다시 만들지 않도록 한 번만 만든다. */
    val card: LocationCard by lazy { LocationCard(this) }
}

/**
 * 접속한 플레이어의 화면이 보이기 시작했는지. 접속 직후에 알리면 지형을 불러오는 화면 뒤에서 배너 시간이 지나가 버린다.
 * 화면이 열리고 [delayMillis] 뒤부터 위치를 확인하므로 접속할 때마다 지금 있는 곳을 알린다.
 */
class ArrivalGate(private val delayMillis: Long = 1_000) {
    private val opensAt = HashMap<UUID, Long>()

    /** 월드를 옮길 때도 불리지만 접속 후 첫 번째만 쓴다. */
    fun loaded(player: UUID, now: Long) {
        opensAt.putIfAbsent(player, now + delayMillis)
    }

    fun left(player: UUID) {
        opensAt.remove(player)
    }

    fun open(player: UUID, now: Long): Boolean = opensAt[player]?.let { now >= it } ?: false
}

/**
 * 한 플레이어의 위치 배너 상태. 메인 스레드에서 [sample]로 갱신하고, HUD 렌더링 스레드는 [visible]만 읽는다.
 *
 * - 영역은 들어서는 즉시, 야생 바이옴·구조물은 [settleMillis] 동안 그대로일 때 알린다(강을 건널 때마다 깜빡이지 않도록).
 * - 영역은 들어설 때마다 알린다. 야생 바이옴·구조물은 [repeatMillis] 안에 다시 들어와도 다시 알리지 않는다(강·경계를 오갈 때 반복 방지).
 * - 배너는 [showMillis] 동안 보인다.
 */
class LocationBanner(
    private val showMillis: Long = 6_000,
    private val settleMillis: Long = 1_000,
    private val repeatMillis: Long = 30_000,
) {
    private class Display(val place: Place, val until: Long)

    private var sampled = false
    private var candidate: Place? = null
    private var candidateSince = 0L
    private var current: Place? = null
    private val announced = LinkedHashMap<Place, Long>()

    @Volatile
    private var display: Display? = null

    /** @return 이번 호출로 새로 알린 장소(배너가 뜨는 순간), 없으면 null. */
    fun sample(place: Place?, now: Long): Place? {
        if (!sampled || place != candidate) {
            candidate = place
            candidateSince = now
        }
        val immediate = !sampled || place == null || place.region
        sampled = true
        if (place == current || (!immediate && now - candidateSince < settleMillis)) return null
        current = place
        if (place == null) return null
        val last = announced[place]
        if (!place.region && last != null && now - last < repeatMillis) return null
        announced.remove(place)
        announced[place] = now
        if (announced.size > 16) announced.entries.removeIf { now - it.value >= repeatMillis }
        display = Display(place, now + showMillis)
        return place
    }

    fun visible(now: Long): Place? = display?.takeIf { now < it.until }?.place
}
