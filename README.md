# Kokonut_HUD

에고버스 전용 HUD (Paper 26.3 / Java 25). Kokonut-Core가 필요합니다.
원본: [BetterHud](https://github.com/toxicity188/BetterHud), MIT 라이선스(LICENSE 참고).

## 표시 내용

기본 HUD `currency_hud`가 화면 왼쪽 위에 **실버·골드·코코넛** 잔액을 틀 없는 어두운 띠 한 줄(190×15)로 표시합니다. 띠는 화면 왼쪽 끝에 붙고(왼쪽 2px 하늘색 선) 오른쪽으로 갈수록 옅어집니다. 아이콘은 실버·골드 8×8 동전(`art/icons/{silver,gold}_hud.png`)과 코코넛 미니 아이콘(`art/icons/kokonut_mini.png`), 숫자는 갈무리11에서 만든 7px 흰색 숫자에 오른쪽 아래 1px 그림자(`outline: "FF15181C"`, 그림자 색 ARGB)입니다. 원본 크기(scale 1.0)로 그려 픽셀이 고르게 보입니다. 실버 999,999.99, 골드·코코넛 9,999까지 옆 아이콘과 겹치지 않으며, 실버는 소수점 최대 두 자리까지 표시합니다.

- 아이콘 원본: 실버·골드 `art/icons/{silver,gold}_hud.png`(8×8, `D:\kokonut\resource\hud_{silver,gold}_8x8.png`), 코코넛 `art/icons/kokonut_mini.png`(9×9). 9×9 칸의 오른쪽 아래에 맞춰 놓아 셋의 높이와 숫자까지의 간격이 같습니다. `{silver,gold}_hud.png`는 메인 메뉴·상점(`Kokonut_UI/tools/main_menu_art.py`)도 읽습니다. `{silver,gold}_mini.png`는 쓰지 않는 옛 아이콘입니다. 16×16 원본 `art/icons/{silver,gold,kokonut}.png`는 Nexo 아이템 `icon_*`와 같은 그림
- 띠 생성: `java tools/HudChips.java art/icons common-resources/default/assets/currency common-resources/default/fonts/galmuri11.ttf` → `bar.png`(띠 + 아이콘), `balance.png`(숫자)

- 설정: `common-resources/config.yml`, HUD·레이아웃·이미지: `common-resources/default`
- 내장 리소스만 읽습니다. 바꾸려면 소스를 수정하고 다시 빌드합니다.
- 플레이스홀더: `[currency_silver]`, `[currency_gold]`, `[currency_kokonut]`
  - 렌더링은 캐시만 읽고, 2초마다 별도 스레드에서 Core `CurrencyUtil`로 다시 조회합니다.
  - 잔액 변경은 최대 약 2초 뒤 반영되며, 첫 조회 전에는 0으로 표시합니다.

### 글자 판 공통 (입장 알림·공지·시스템 메시지)

- 미리보기: `hud-preview.png`(게임 화면이 아닌 합성 그림). 테스트 `HudCardsTest`가 실제 레이아웃·그림으로 그리고 `py tools/hud_preview.py [스크린샷]`이 배경에 얹습니다.
- 판은 글자 폭에 맞춰 조각 글자를 이어 붙인 것입니다(`HudPanel`). 조각 그림·글꼴 생성: `py tools/hud_panels.py` → `default/assets/panel/*.png`, `default/texts/panel-font.yml`
- 글꼴은 셋 다 `notice_font`입니다. scale 0.75 = 채팅과 같은 갈무리 7.5, scale 1.0 = 입장 알림 제목. BetterHud의 TTF 방식은 7.5에서 흐려져 비트맵으로 굽습니다. 생성: `py tools/notice_font.py`(글꼴, 폭 표 `notice-widths.properties`·`title-widths.properties`)

### 입장 알림 (`location_hud`)

화면 왼쪽 끝, 재화 띠 바로 아래(pixel y 28)에 6초 동안 표시합니다. 하늘색 선과 오른쪽으로 옅어지는 판, 큰 흰 제목이고 구조물 이름은 아래에 작은 하늘색 글자로 붙습니다(높이 20 / 31).

- **영역**: Kokonut_Guard의 모든 영역은 들어설 때 이름을 한 줄 배너로 표시합니다(`__global__` 제외, 겹치면 우선순위가 가장 높은 영역). 어느 월드든 동작하며 야생 표시보다 우선합니다.
  이름은 영역의 `kokonut-hud` 플래그 값이며, 플래그가 없으면 영역 ID를 그대로 씁니다. 값이 `none` 또는 `숨김`이면 그 영역은 표시하지 않습니다.
  예: `/영역 플래그 market kokonut-hud 코코넛 항구 시장` (GUI 이름: `HUD 지역 이름`)
- **야생**: 이름이 `wild`로 시작하는 월드(와 시험 차원 `kokonut_test:`, 이름은 `TestPackNames.kt`)에서는 바이옴을 제목으로, 플레이어가 들어가 있는(경계 상자 안) 구조물이 있으면 그 아래 작은 글자로 표시합니다.
  바이옴·구조물이 1초 이상 유지될 때만 알리고(강을 건널 때 깜빡임 방지), 다른 곳을 알린 뒤 돌아오면 앞 알림이 떠 있어도 새로 알립니다. 마지막으로 알린 곳에 30초 안에 그대로 돌아오거나 구조물만 벗어난 때는 다시 알리지 않습니다. 영역(마을 포함)은 들어갈 때마다 알립니다.
- **접속**: 서버에 접속할 때마다(서버 이동 포함) 지형을 불러오는 화면이 닫히고 1초 뒤에 지금 있는 곳을 한 번 알립니다.
- 소리: 배너가 뜰 때 본인에게만 `item.book.page_turn`(볼륨 0.6), 야생 구조물(두 줄)은 `ui.cartography_table.take_result`를 재생합니다.
- 이름이 200px보다 길면 `…`로 끝냅니다.
- 한국어 이름: `LocationNames.kt`. 목록에 없는 데이터팩 키는 경로를 띄어쓰기로 바꿔 표시합니다. 묻힌 보물·네더 화석은 표시하지 않습니다.
- 플레이스홀더: `[location_panel]`, `[location_title]`, `[location_subtitle]`, `[location_lines]`(0 숨김 · 1 한 줄 · 2 두 줄)

### 공지 배너 (`notice_hud`)

Core의 `/g 공지`·`/g 경고`를 화면 위쪽 가운데(pixel y 62, 입장 알림보다 아래)에 5~10초 동안 표시합니다. 왼쪽에 색 선이 있는 판이고 글은 왼쪽 정렬입니다. 채팅 공지도 그대로 나갑니다.

- 연결: Core가 서버마다 `NoticeBroadcastEvent`(종류, 태그를 뺀 글)를 부르고 `KokonutNoticeModule`이 받습니다. `/g 시스템`과 `NoticeUtil.publishSystem`은 자주 오므로 채팅에만 표시합니다.
- 공지는 주황, 경고는 빨강입니다. 본문은 최대 3줄이고 넘치면 `…`로 끝냅니다. `\n`으로 줄을 바꿀 수 있고, 글꼴에 없는 이모지·한자는 뺍니다.
- 여러 개가 오면 차례로 보여 줍니다(최대 5개 대기).
- 플레이스홀더: `[notice_visible]`(1이면 표시), `[notice_panel]`, `[notice_title]`, `[notice_line1]`~`[notice_line3]`
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all notice_hud`.

### 시스템 메시지 (`system_hud`)

핫바 위 액션바 자리에 본인에게만 보이는 안내입니다. 양쪽에 하늘색 선이 있는 판에 가운데 정렬한 글을 최대 4줄까지 표시하고, 줄이 늘면 위로 자랍니다.

- Core `MessageUtil.sendActionBar(player, component)`로 보낸 글만 그립니다(`SystemMessageEvent`). `player.sendActionBar`를 직접 부르는 곳은 바닐라 액션바 그대로입니다.
- 폭 212px에서 줄을 바꾸고, `\n`도 쓸 수 있습니다. 4줄을 넘으면 `…`로 끝냅니다. 글자색은 흰색 하나입니다.
- 3초 동안 보이고 글이 길면 최대 8초입니다. 새 메시지가 앞의 것을 바꾸고, 액션바 글이 새로 오면 그쪽이 보이도록 사라집니다(`ActionBarWatcher`, `v26_R2` 패킷 감시).
- HUD를 껐거나 다시 불러오는 중이거나, 서버가 읽을 수 없는 번역 글자가 들어 있으면 Core가 예전처럼 액션바에 한 줄로 보냅니다. 바닐라 생물 이름은 `entity-names.properties`로 읽습니다(생성 `py tools/entity_names.py`).
- 개인 경고: Core `MessageUtil.sendWarning(player, component)`은 같은 자리에 붉은 판, 붉은 선, 왼쪽 경고 표시로 그립니다. 첫 `\n` 뒤의 글은 붉은색이라 "한 번 더 부수면 …"처럼 할 일을 적을 때 씁니다. 거절·위험·재확인에만 쓰고, 오류나 진행 안내는 `sendActionBar`로 보냅니다.
- 플레이스홀더: `[system_visible]`(1이면 표시), `[system_panel]`, `[system_warning]`·`[system_sign]`(경고일 때 판과 표시), `[system_line1]`~`[system_line4]`(짧은 글은 아래 칸부터)

### 숙련도 경험치 (`skill_hud`)

숙련도가 오르면 화면 왼쪽(pixel y 112, 공지보다 아래)에 이름·레벨, 얻은 경험치, 다음 레벨까지의 막대를 표시합니다.

- 연결: Core가 숙련도를 더할 때마다 `SkillXpEvent`(종류, 실제로 오른 양, 오른 뒤 상태)를 부르고 `KokonutSkillModule`이 받습니다. Core와 HUD를 함께 올려야 합니다.
- 3.5초 동안 보입니다. 그 안에 또 오르면 얻은 양을 더하고 시간을 다시 잽니다. 두 가지가 함께 오르면 두 칸으로 보입니다.
- 플레이어는 Kokonut_UI 설정의 "숙련도 HUD 표시"로 끌 수 있습니다(`kokonut_ui.skill_xp_hud_off`).
- 승급 퀘스트를 기다려 경험치를 얻지 못하면 주황색 `승급 대기`를 표시합니다.
- 플레이스홀더: `[skill_visible]`(1이면 표시), 칸마다 `[skill_panel1]`, `[skill_name1]`, `[skill_gain1]`, `[skill_bar1]`(둘째 칸은 2)
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all skill_hud`.

### 에고광산 층·남은 시간·파티원 (`mine_status_hud`)

에고광산을 탐험하는 동안 재화 띠 아래 왼쪽(pixel y 28~108)에 지금 층·지형·남은 시간 카드와, 광산에 있는 파티원 카드를 세 장까지 표시합니다. 판과 막대 그림은 숙련도 카드의 것을 같이 씁니다.

- 시간 색: 보통은 하늘색 선에 흰 글자, 10분 이하 분홍색, 3분 이하 빨간색. 시간이 멈춘 동안은 지형 대신 하늘색 `멈춤`.
- 파티원: 16×16 머리, 별명, 체력 숫자와 막대(최대 체력의 40% 이하면 빨간색). 다른 층에 있으면 숫자 자리에 금색으로 그 층, 쓰러지면 회색 `쓰러짐`.
- 값: Kokonut_Mine의 `MineStatus`가 메타데이터 `kokonut_mine_hud`(층, 지형, 남은 ms, 전체 ms, 멈춤, 파티원 UUID별 층)에 0.25초마다 넣고, `KokonutMineModule`이 카드로 만듭니다. 체력과 별명은 HUD가 직접 읽습니다. 광산 플러그인이 없는 서버에서는 표시되지 않습니다.
- 플레이어는 Kokonut_UI 설정의 "광산 HUD 표시"로 끌 수 있습니다(`kokonut_ui.mine_hud_off`).
- 플레이스홀더: `[mine_visible]`, `[mine_clock_panel|label|value|bar]`, `[mine_mate1_panel|label|value|bar|head]`(3까지), `[mine_down]`(쓰러졌으면 1)
- 머리 크기: `common-resources/default/heads/mine-heads.yml`
- 기본 HUD 목록에 추가했습니다. 이미 접속 기록이 있는 플레이어에게 안 보이면 `/hud hud add all mine_status_hud`.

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

### 광산 상태 이상 (`mine_ailment_hud`)

해골광산에서 걸린 산소 부족·골절·출혈·화상·동상을 핫바 왼쪽(보조 손 칸 바깥)에 20×20 아이콘으로 최대 3개까지 표시합니다. 아이콘 위의 숫자는 저절로 나을 때까지 남은 시간입니다.

- 이 저장소에는 그림과 배치만 있습니다. 값은 Kokonut_Mine의 `MineAilments`가 플레이스홀더를 등록하고 0.25초마다 갱신합니다. 광산 플러그인이 없는 서버에서는 표시되지 않습니다.
- 플레이스홀더: `[mine_ailments]`(개수), `[mine_ailment_icon_1]`~`[mine_ailment_icon_3]`, `[mine_ailment_time_1]`~`[mine_ailment_time_3]`
- 파일: `common-resources/default/{huds,layouts,texts}/mine-ailments.yml`, 그림 `assets/mine/ailments.png`(생성: Kokonut_Mine `tools/GenerateAilmentIcons.py hud`). 시간 글꼴은 다중 투척 칸의 `multicast_font`를 같이 씁니다.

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

## 펼침 효과 (입장 알림·공지·시스템 메시지)

판이 0.4초 동안 펼쳐지고 사라질 때 0.3초 동안 접힙니다. 입장 알림은 왼쪽 끝에서, 공지·시스템 메시지는 가운데에서 양옆으로 펼쳐지며 글자는 판이 거의 펼쳐졌을 때 나타납니다. 시스템 메시지가 떠 있는 동안 새 글이 오면 다시 펼치지 않고 내용만 바꿉니다.

- HUD는 초당 10번만 갱신되므로 움직임은 글자 셰이더가 게임 프레임마다 계산합니다(`common-resources/shaders/betterhud_26_3/text.{vsh,fsh}`의 Unfold). 서버는 시작 틱·판 길이·색을 글자 색 24비트에 담아 보냅니다(`module/kokonut/Unfold.kt`, 비트 배치는 그 주석).
- 레이아웃 텍스트에 `properties: [unfold]`가 있을 때만 색을 코드로 읽습니다. 이 텍스트에서는 `color`를 `#FFFFFF`로 두고, 색을 더하려면 `Tint`와 셰이더에 함께 넣습니다.
- 월드가 바뀌거나 시계가 튀어도 판이 가려진 채 남지 않도록, 펼친 뒤 1초가 지나면 멈춘 상태를 보냅니다(`UnfoldClock`).
- 셰이더는 늘 JAR 안의 것을 씁니다. 예전 버전이 서버 `plugins/Kokonut_HUD/shaders/`에 만든 사본은 읽지 않습니다.
- 셰이더를 고치면 검사를 돌립니다. `py tools/compose_text_shader.py <서버 pack.zip> <새 zip> [서버 팩을 만든 커밋]`이 서버 없이 셰이더를 만들고(이전 셰이더를 똑같이 재현하지 못하면 멈춤), `Kokonut_UI/tools/SmithyFxPreview.java check <include 폴더> <.minecraft/versions> <새 zip>`이 전 버전 컴파일을, `tools/UnfoldPreview.java`가 다른 HUD와의 픽셀 비교와 영상(`docs/unfold-preview.mp4`)을 만듭니다.
