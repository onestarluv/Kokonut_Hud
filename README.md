# Kokonut_HUD

에고버스 전용 HUD (Paper 26.3 / Java 25). Kokonut-Core가 필요합니다.
원본: [BetterHud](https://github.com/toxicity188/BetterHud), MIT 라이선스(LICENSE 참고).

## 표시 내용

기본 HUD `currency_hud`가 화면 왼쪽 위에 **실버·골드·코코넛** 잔액을 틀 없는 어두운 띠 한 줄(190×15)로 표시합니다. 띠는 화면 왼쪽 끝에 붙고(왼쪽 2px 하늘색 선) 오른쪽으로 갈수록 옅어집니다. 아이콘은 9px 미니 아이콘(`art/icons/*_mini.png`), 숫자는 갈무리11에서 만든 7px 흰색 숫자에 오른쪽 아래 1px 그림자(`outline: "FF15181C"`, 그림자 색 ARGB)입니다. 원본 크기(scale 1.0)로 그려 픽셀이 고르게 보입니다. 실버 999,999.99, 골드·코코넛 9,999까지 옆 아이콘과 겹치지 않으며, 실버는 소수점 최대 두 자리까지 표시합니다.

- 아이콘 원본: `art/icons/{silver,gold,kokonut}_mini.png`(9×9, `D:\kokonut\resource`의 미니 아이콘). 16×16 원본 `art/icons/{silver,gold,kokonut}.png`는 Nexo 아이템 `icon_*`와 같은 그림
- 띠 생성: `java tools/HudChips.java art/icons common-resources/default/assets/currency common-resources/default/fonts/galmuri11.ttf` → `bar.png`(띠 + 아이콘), `balance.png`(숫자)

- 설정: `common-resources/config.yml`, HUD·레이아웃·이미지: `common-resources/default`
- 내장 리소스만 읽습니다. 바꾸려면 소스를 수정하고 다시 빌드합니다.
- 플레이스홀더: `[currency_silver]`, `[currency_gold]`, `[currency_kokonut]`
  - 렌더링은 캐시만 읽고, 2초마다 별도 스레드에서 Core `CurrencyUtil`로 다시 조회합니다.
  - 잔액 변경은 최대 약 2초 뒤 반영되며, 첫 조회 전에는 0으로 표시합니다.

### 위치 배너 (`location_hud`)

화면 위쪽 가운데(gui x 50, y 12)에 리본 모양 배너를 4초 동안 표시합니다. 가죽 테두리·양피지 바탕에 금색 장식을 붙였습니다.

- **영역**: Kokonut_Guard의 모든 영역은 들어설 때 이름을 한 줄 배너로 표시합니다(`__global__` 제외, 겹치면 우선순위가 가장 높은 영역). 어느 월드든 동작하며 야생 표시보다 우선합니다.
  이름은 영역의 `kokonut-hud` 플래그 값이며, 플래그가 없으면 영역 ID를 그대로 씁니다. 값이 `none` 또는 `숨김`이면 그 영역은 표시하지 않습니다.
  예: `/영역 플래그 market kokonut-hud 코코넛 항구 시장` (GUI 이름: `HUD 지역 이름`)
- **야생**: 이름이 `wild`로 시작하는 월드에서는 바이옴을 제목으로, 플레이어가 들어가 있는(경계 상자 안) 구조물이 있으면 점선 아래 부제로 표시합니다.
  바이옴·구조물이 1초 이상 유지될 때만 알리고(강을 건널 때 깜빡임 방지), 30초 안에 같은 바이옴·구조물로 돌아오면 다시 알리지 않습니다. 영역(마을 포함)은 들어갈 때마다 알립니다.
- 소리: 배너가 뜰 때 본인에게만 `item.book.page_turn`(볼륨 0.6), 야생 구조물(두 줄 배너)은 `ui.cartography_table.take_result`를 재생합니다.
- 글꼴: CoreUi 메뉴와 같은 갈무리11(`default/fonts/galmuri11.ttf`, `location_font`). 10px 격자 그대로(글꼴 1픽셀 = GUI 1픽셀) 그립니다.
- 한국어 이름: `LocationNames.kt`. 목록에 없는 데이터팩 키는 경로를 띄어쓰기로 바꿔 표시합니다. 묻힌 보물·네더 화석은 표시하지 않습니다.
- 플레이스홀더: `[location_title]`, `[location_subtitle]`, `[location_lines]`(0 숨김 · 1 한 줄 · 2 두 줄)
- 배너 생성: `java tools/HudLocationBanner.java common-resources/default/assets/location` → `banner.png`(176×20), `banner_tall.png`(176×34)

### 공지 배너 (`notice_hud`)

Core의 `/g 공지`·`/g 경고`를 화면 위쪽 가운데(위치 배너 바로 아래, gui y 12 / pixel y 38)에 5~10초 동안 표시합니다. 채팅 공지도 그대로 나갑니다. 미리보기: `notice-preview.png`(게임 화면이 아닌 합성 그림)

- 연결: Core가 서버마다 `NoticeBroadcastEvent`(종류, 태그를 뺀 글)를 부르고 `KokonutNoticeModule`이 받습니다. `/g 시스템`과 `NoticeUtil.publishSystem`은 자주 오므로 채팅에만 표시합니다.
- 공지는 주황, 경고는 빨강입니다. 본문은 최대 3줄이고 넘치면 `…`로 끝냅니다. `\n`으로 줄을 바꿀 수 있고, 글꼴에 없는 이모지·한자는 뺍니다.
- 여러 개가 오면 차례로 보여 줍니다(최대 5개 대기).
- 글꼴 `notice_font`: 채팅과 같은 갈무리 7.5. BetterHud의 TTF 방식은 이 크기에서 칸이 10.5px라 흐려져 비트맵으로 굽습니다. 생성: `py tools/notice_font.py`(글꼴·폭 표 `notice-widths.properties`), `py tools/notice_panel.py`(바탕 9장)
- 플레이스홀더: `[notice_type]`(0 없음 · 1 공지 · 2 경고), `[notice_panel]`(줄 수 × 10 + 폭 단계), `[notice_title]`, `[notice_line1]`~`[notice_line3]`
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all notice_hud`.

### 영기 축적 게이지 (`fishing_aura_hud`)

영기 축적 인챈트 낚싯대를 손에 들었을 때만 핫바 오른쪽(gui x 50, y 100 / pixel x 95, y −53)에 세로 게이지(13×52)를 표시합니다. 위쪽 기포 아이콘, 아래 홈이 아래에서 위로 찹니다(33단계, 25% 눈금).

- 값: Kokonut-Fishing이 플레이어 메타데이터 `kokonut_fishing_aura`(0~100)에 넣고, `KokonutFishingModule`이 5틱마다 캐시로 옮깁니다.
- 플레이스홀더: `[fishing_aura]`, `[fishing_aura_visible]`(1이면 표시)
- 그림 생성: `java tools/HudAuraGauge.java common-resources/default/assets/fishing` → `aura_frame.png`, `aura_fill.png`
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all fishing_aura_hud`.

### 다중 투척 스킬 칸 (`fishing_multicast_hud`)

다중 투척 인챈트 낚싯대를 **주 손**에 들었을 때만 핫바 오른쪽(gui x 50, y 100 / pixel x 95, y −21)에 20×20 스킬 칸을 표시합니다. 영기 게이지가 함께 보이면 게이지 오른쪽(pixel x 112)으로 비켜 섭니다.

- 상태: 사용 가능(아이콘만) · 쿨타임(남은 비율만큼 아래부터 어둡게 덮고 가운데에 `13m`(1분 이상) · `23s`(1분 미만)) · 예약됨(금색 테두리)
- 아이콘: `common-resources/default/assets/fishing/multicast_icon.png`(16×16). 지금은 임시 그림이며, 직접 그린 그림으로 바꾼 뒤 다시 빌드합니다.
- 값: Kokonut-Fishing이 메타데이터 `kokonut_fishing_multicast`(double[]{남은 초, 전체 초, 예약 1/0})에 넣고, `KokonutFishingModule`이 5틱마다 캐시로 옮깁니다.
- 플레이스홀더: `[fishing_multicast_visible]`, `[fishing_multicast_state]`(0 사용 가능 · 1 쿨타임 · 2 예약됨), `[fishing_multicast_cooldown]`(남은 초), `[fishing_multicast_ratio]`(0~100), `[fishing_multicast_time]`(13m · 23s)
- 그림 생성: `java tools/HudMultiCast.java common-resources/default/assets/fishing common-resources/default/fonts/galmuri11.ttf` → 틀·덮개·예약 테두리·시간 글꼴(`multicast_font`). 아이콘이 이미 있으면 덮어쓰지 않습니다.
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all fishing_multicast_hud`.

### 쿨타임 각인 스킬 칸 (`enchant_skill_hud`)

다중 투척 칸과 같은 모양(틀·쿨타임 덮개·시간 글꼴을 같이 씀)으로 Kokonut-Enchants 쿨타임 각인을 표시합니다.

- 자르반: 자르반 창을 **주 손**에 들었을 때, 다중 투척 칸 자리(pixel x 95).
- 도약: 도약 신발을 신었을 때. 주 손 스킬 칸(자르반·다중 투척)이 있으면 그 오른쪽(x 119), 영기 게이지 + 다중 투척이면 x 136.
- 아이콘: `common-resources/default/assets/enchant/leap_icon.png`·`rush_icon.png`(16×16, 원본 `D:/kokonut/resource/leap.png`·`rush.png`)
- 값: Kokonut-Enchants `effect/SkillHud`가 메타데이터 `kokonut_enchant_leap`·`kokonut_enchant_rush`(double[]{남은 초, 전체 초})에 0.25초마다 넣고, `KokonutEnchantModule`이 캐시로 옮깁니다.
- 플레이스홀더: `[enchant_<leap|rush>_visible]`, `_state`(0 사용 가능 · 1 쿨타임), `_ratio`(0~100), `_time`(3s), `[enchant_leap_slot]`(0·1·2)
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all enchant_skill_hud`.

## 명령어 (OP)

| 명령어 | 설명 |
| --- | --- |
| `/hud reload` | 설정과 리소스팩을 다시 불러옵니다. |
| `/hud hud add <플레이어\|all> <HUD>` | HUD를 추가합니다. |
| `/hud hud remove <플레이어\|all> <HUD>` | HUD를 제거합니다. |
| `/hud turn <on\|off> [플레이어]` | HUD를 켜거나 끕니다. |
| `/hud parse <텍스트>` | 플레이스홀더 출력을 확인합니다. |

## 빌드·배포

```powershell
.\gradlew.bat pluginJar test
```

- 산출물: `build/libs/Kokonut_HUD-bukkit-cbt-1.0.jar` (`core`의 `buildPlugins`로도 함께 빌드됩니다.)
- `..`(상위 `core`)를 composite build로 포함해 Core API를 컴파일합니다.
- 리소스팩은 `plugins/Nexo/pack/external_packs/Kokonut_HUD.zip`에 생성되고, Nexo가 합쳐서 배포합니다.
  HUD는 서버 로드 시 팩을 동기로 만들고 Nexo는 그 뒤 비동기로 생성하므로 로드 순서 지정은 필요 없습니다(Core가 Nexo를 softdepend하므로 지정하면 순환).
  `/hud reload` 후에는 Nexo 팩도 다시 생성해야 반영됩니다.

### 예전 HUD 이미지·좌표가 남는 경우

현재 HUD 생성 팩은 `plugins/Nexo/pack/external_packs/Kokonut_HUD.zip`으로 병합합니다. 예전에 직접 복사한 `plugins/Nexo/pack/assets/betterhud`가 함께 있으면 Nexo가 구버전 글꼴 provider와 텍스처를 먼저 병합해 최신 JAR를 설치해도 옛 이미지·좌표가 표시될 수 있습니다. 직접 복사본은 팩 입력 밖에 백업하고 `/nexo reload all`로 최종 팩을 다시 생성합니다. 새 팩 다운로드를 받은 뒤 확인하세요.

2026-11-08 확인: 최종 `pack.zip`에 같은 재화 글자 코드의 9px 구 provider와 20px 신 provider가 중복되어 있었고 구 텍스처가 남아 있었습니다. 기존 `betterhud` 직접 복사본 538개와 겹치는 bossbar 이미지 3개를 `home1/plugin-backups/Kokonut_HUD/nexo-legacy-assets-20261108-160520-948`로 옮겨 보존했습니다. `common-resources`와 최신 외부 ZIP은 수정하지 않았습니다.

## 참고

- 제거한 기능: 체력·허기 HUD, 엔티티 팝업, 나침반 기본 리소스와 명령어, Fabric·Velocity·Folia, 구버전 NMS, 외부 확장, 통계, 업데이트 조회.
- 내부 클래스·권한 이름의 `betterhud` 식별자는 엔진 호환성을 위해 유지합니다.
- DB가 필요한 기능은 Core의 `CoreDatabase`를 사용합니다. 별도 DB 풀은 두지 않습니다.
