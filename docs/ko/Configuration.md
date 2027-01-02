# 설정 안내

[홈으로](index.md) · [명령어와 메뉴](Commands.md)

이 문서에서는 설정 파일 위치, 각 필드의 의미, 변경 후 적용 확인 방법을 다룹니다. 명령어 전체 사용법은 [명령어와 메뉴](Commands.md)를 참고하세요.

## 먼저 기본 동작 확인

EClean을 설치하고 아무 설정도 바꾸지 않았을 때 normal 프리셋의 실제 동작입니다:

| 모듈 | 템플릿 기본값 | 실제 동작 |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | 보호되지 않은 모든 드롭 아이템을 정리 |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | 어떤 생물도 정리하지 않음 |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | 엔티티를 삭제하지 않음 |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | 정리된 드롭 아이템을 회수하며 항목은 600초 동안 유지되고 재시작 시 내용 손실 |

> **참고:** `drop.mode: keep-matching`에 `matchers: []`는 "아무것도 정리하지 않음"이 아니라 "보호되지 않은 모든 드롭 아이템을 남기지 않음"입니다. 기본값 `protectEnchanted`, `protectLore`, `protectWrittenBook`은 모두 `false`이므로 인챈트된 아이템, lore가 있는 아이템과 완성된 책도 정리됩니다(기본적으로 먼저 쓰레기통에 들어감). 적용 전에 먼저 `/eclean clean --preview`를 실행하세요.

## 설정 파일 위치

아래 표의 경로는 모두 서버의 EClean 데이터 디렉터리 기준입니다:

| 플랫폼 | 데이터 디렉터리 | 기본 설정 파일 |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity 프록시 | `plugins/eclean/config-sync/` | [Velocity 중앙 설정](Velocity.md) 참고 |

데이터 디렉터리 루트의 `config.yml`은 프리셋 선택만 담당합니다:

```yaml
profile: normal
```

- `normal`(기본값): 단일 파일 `config/normal/config.yml`이며 대부분의 서버에 적합합니다. 선택 사항인 `advanced` 노드도 여기에 쓸 수 있습니다.
- `dev`: 기능별로 여러 파일에 나눠 저장하며 전체 필드를 확인해야 하는 서버 관리자에게 적합합니다. 개발/테스트 모드가 아니며 어떤 정리 보호도 완화하지 않습니다.

`dev` 파일 대응 관계:

| 파일 | 내용 |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

두 프리셋은 동일한 전체 필드를 지원하며 서로 상속하지 않습니다. 프리셋을 바꾸면 정리 규칙 전체가 교체됩니다.

전환 방법:

- 루트 `config.yml`의 `profile: normal|dev`를 수정한 뒤 재시작, 또는
- `/eclean config profile normal|dev`를 실행해 즉시 전환하고 핫 리로드합니다.

자주 쓰는 확인 명령어:

| 명령어 | 기능 |
| --- | --- |
| `/eclean config show` | 현재 프리셋과 설정 파일 경로 보기 |
| `/eclean config validate` | 디스크의 현재 프리셋과 언어 파일을 읽기 전용으로 검증하며 마이그레이션, 파일 생성, 서비스 활성화를 하지 않음 |
| `/eclean config diff` | 실행 중인 설정과 디스크의 후보 설정을 비교해 변경 사항과 이전/새 값을 표시하며 리로드하지 않음 |
| `/eclean config effective [월드 이름]` | 실행 중인 규칙 보기; 월드를 지정하면 해당 월드의 스위치, 거리와 주기 덮어쓰기 및 출처를 나열 |
| `/eclean reload` | 설정과 언어를 검증하고 적용 |

이전 버전에서 처음 업그레이드할 때 EClean은 먼저 이전 설정을 검증하고 기존 보호 규칙, 비활성화 월드와 기능 스위치를 `normal`로 마이그레이션하며 원본 파일을 `config-backup-<타임스탬프>/`에 영구 보관합니다. 누락된 이전 기능 설정은 자동으로 정리를 활성화하지 않으며, 인식할 수 없는 필드는 먼저 수정해야 합니다.

## 전체 normal 설정 예시

아래는 normal이 지원하는 모든 필드이며 값은 모두 기본값입니다. 통째로 복사한 뒤 필요에 따라 지우거나 수정할 수 있고, 생략한 필드는 내장 기본값을 사용합니다.

```yaml
global:
  language: zh_cn
  debug: false
  debugCooldownMillis: 1000

cleanup:
  intervalSeconds: 600
  cron: null
  cleanWhenNoPlayers: true
  broadcastWhenNoPlayers: true
  alertEnabled: false
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600

drop:
  enabled: true
  disabledWorlds: []
  mode: keep-matching
  protectEnchanted: false
  protectLore: false
  protectWrittenBook: false
  matchers: []
  maxDistance: null
  typeRules: {}

living:
  enabled: true
  disabledWorlds: []
  mode: remove-matching
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  protectTamed: true
  protectAllay: true
  matchers: []
  maxDistance: null
  typeRules: {}

chunkDensity:
  enabled: true
  disabledWorlds: []
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  alertThreshold: 50
  entityLimits: {}

trashcan:
  enabled: true
  collectFromDropCleanup: true
  clearIntervalSeconds: 600
  stacking:
    enabled: true
    sortByCount: true
    showRemainingTimeInLore: true
  despawnRecovery:
    enabled: false
    disabledWorlds: []
    matchers: []

perWorld:
  worlds: {}

advanced:
  menu:
    primaryColor: "<gold>"
    secondaryColor: "<gray>"
    accentColor: "<yellow>"
  scheduler:
    cleanupTickIntervalTicks: 20
    trashcanTickIntervalTicks: 20
    chunkScanBatchSize: 100
    chunkScanIntervalTicks: 10
  papi:
    enabled: true
  bStats:
    enabled: true
  update:
    enabled: true
```

## 필드 빠른 참조

### global

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `language` | `zh_cn` | 콘솔, 비플레이어 출처와 사용 가능한 번역이 없는 플레이어가 사용하는 언어; 플레이어는 기본적으로 클라이언트 언어를 따름 |
| `debug` | `false` | 디버그 메시지 출력 여부; `/eclean debug`로 임시 전환 가능 |
| `debugCooldownMillis` | `1000` | 동일한 디버그 메시지를 병합하는 시간 창(밀리초), 0 이상이어야 함 |
| `updateCheck` | `true` | 구버전 업데이트 확인 스위치, 여전히 호환됨; 새 설정에는 `advanced.update.enabled` 사용 권장 |

### cleanup

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `intervalSeconds` | `600` | 자동 정리 간격(초), 1 이상이어야 함; `cron`을 활성화하면 무시됨 |
| `cron` | `null` | Quartz Cron, 예: `0 0 3 * * ?`; `null` 또는 빈 문자열이면 간격 스케줄 사용 |
| `cleanWhenNoPlayers` | `true` | 온라인 플레이어가 없을 때도 자동 정리를 계속할지 여부; `false`로 설정하면 자동 정리만 제한되며 관리자는 수동으로 실행 가능 |
| `broadcastWhenNoPlayers` | `true` | 온라인 플레이어가 없을 때도 정리 공지를 브로드캐스트할지 여부 |
| `alertEnabled` | `false` | 월드별, 엔티티 유형별 수량 알림 사용 여부 |
| `alertEntityThreshold` | `500` | 수량이 이 값에 도달하면 알림, 0 이상이어야 함; "월드 + 엔티티 유형"별로 각각 집계하며 도달 즉시 트리거 |
| `alertCheckIntervalSeconds` | `600` | 수량 알림 확인 간격(초), 1 이상이어야 함 |

### drop

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `enabled` | `true` | 드롭 아이템 정리 사용 여부; `false`로 설정하면 자동·수동 드롭 아이템 정리 모두 아무것도 삭제하지 않음 |
| `disabledWorlds` | `[]` | 드롭 아이템 정리에서 제외할 월드, 전체 문자열 일치 정규식 |
| `mode` | `keep-matching` | `remove-matching`은 일치 항목만 정리; `keep-matching`은 일치 항목을 보존하고 나머지를 정리 |
| `blacklistMode` | `false` | 구버전 필드; 명시적 `mode`가 우선이며 새 설정에서는 더 이상 사용하지 말 것 |
| `protectEnchanted` | `false` | 인챈트된 아이템 보호 |
| `protectLore` | `false` | lore가 있는 아이템 보호 |
| `protectWrittenBook` | `false` | 서명된 완성된 책과 내용이 있는 책과 깃펜 보호; 빈 책과 깃펜은 다른 규칙에 따라 처리 |
| `matchers` | `[]` | 아이템 유형과 일치시키는 정규식 목록, 전체 문자열 일치 |
| `maxDistance` | `null` | 가장 가까운 플레이어로부터 이 값(블록)을 초과하는 드롭 아이템만 정리; `null`은 제한 없음 |
| `typeRules` | `{}` | 아이템 유형별 정확한 덮어쓰기; 키는 정확한 유형 이름이며 `enabled`와 `maxDistance`를 쓸 수 있음 |

`typeRules` 예시:

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND`는 드롭 아이템 정리에서 제외되고, `DIRT`는 가장 가까운 플레이어로부터 4블록을 초과할 때만 정리되며, 다른 유형은 전역 `maxDistance: 8`을 사용합니다. `typeRules`의 `maxDistance`는 전역 거리와 `perWorld` 거리보다 우선합니다.

### living

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `enabled` | `true` | 생물 정리 사용 여부 |
| `disabledWorlds` | `[]` | 생물 정리에서 제외할 월드, 전체 문자열 일치 정규식 |
| `mode` | `remove-matching` | `drop.mode`와 동일 |
| `blacklistMode` | `true` | 구버전 필드; 명시적 `mode`가 우선 |
| `settings.cleanNamed` | `false` | 사용자 지정 이름이 있는 생물을 정리할지 여부 |
| `settings.cleanLeashed` | `false` | 목줄에 묶인 생물을 정리할지 여부 |
| `settings.cleanMounted` | `false` | 탑승 중이거나 탑승 대상인 생물을 정리할지 여부 |
| `protectTamed` | `true` | 길들인 생물 보호 |
| `protectAllay` | `true` | 앨레이 보호 |
| `matchers` | `[]` | 엔티티 유형과 일치시키는 정규식 목록, 전체 문자열 일치 |
| `maxDistance` | `null` | 가장 가까운 플레이어로부터 이 값을 초과하는 생물만 정리; `null`은 제한 없음 |
| `typeRules` | `{}` | 엔티티 유형별 정확한 덮어쓰기; 키는 정확한 유형 이름이며 `enabled`와 `maxDistance`를 쓸 수 있음 |

### chunkDensity

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `enabled` | `true` | 밀집 청크 정리 사용 여부 |
| `disabledWorlds` | `[]` | 밀집 정리에서 제외할 월드, 전체 문자열 일치 정규식 |
| `protectTamed` | `true` | 길들인 생물 보호; 밀집 모듈 자체의 설정이며 `living`과 서로 덮어쓰지 않음 |
| `protectAllay` | `true` | 앨레이 보호 |
| `settings.cleanNamed` | `false` | 밀집 규칙이 사용자 지정 이름이 있는 생물을 정리하도록 허용할지 여부 |
| `settings.cleanLeashed` | `false` | 목줄에 묶인 생물 정리 허용 여부 |
| `settings.cleanMounted` | `false` | 탑승 중이거나 탑승 대상인 생물 정리 허용 여부 |
| `alertThreshold` | `50` | 청크 내 단일 엔티티 유형 수량이 이 값을 엄격히 초과하면 경고; 집계에 보호된 엔티티 포함 |
| `entityLimits` | `{}` | 청크별, 엔티티 유형별 상한 설정; 키는 정규식, 값은 음이 아닌 정수; 비어 있으면 엔티티를 삭제하지 않음 |

`chunkDensity`는 생물만 집계하고 정리합니다(플레이어와 드롭 아이템 제외). 보호 설정으로 먼저 필터링한 뒤 `entityLimits`를 적용합니다: 같은 정규식과 일치하는 여러 엔티티 유형은 해당 상한을 공유하며, 겹치는 규칙은 설정 순서대로 차례로 실행되고 앞선 규칙에서 이미 삭제된 객체는 뒤의 규칙에 다시 집계되지 않습니다. `alertThreshold` 집계는 보호 필터링 전에 이루어지므로 보호된 엔티티도 경고 수량에 포함됩니다.

### trashcan

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `enabled` | `true` | 공유 쓰레기통 사용 여부; 끄면 드롭 아이템 정리 시 회수 없이 바로 삭제 |
| `collectFromDropCleanup` | `true` | 드롭 아이템 정리 시 쓰레기통으로 회수할지 여부; `trashcan.enabled`도 `true`여야 함 |
| `clearIntervalSeconds` | `600` | 각 집계 항목의 생존 시간(초), 1 이상이어야 함; `null`이면 이번 프로세스 내에서 시간으로 만료되지 않음 |
| `stacking.enabled` | `true` | 같은 아이템을 자동으로 하나의 항목으로 병합할지 여부 |
| `stacking.sortByCount` | `true` | 항목을 수량 내림차순으로 정렬할지 여부 |
| `stacking.showRemainingTimeInLore` | `true` | 항목 설명에 남은 생존 시간을 표시할지 여부 |
| `despawnRecovery.enabled` | `false` | 자연 소멸한 드롭 아이템을 회수할지 여부; `trashcan.enabled` 필요 |
| `despawnRecovery.disabledWorlds` | `[]` | 자연 소멸 회수에서 제외할 월드, 전체 문자열 일치 정규식 |
| `despawnRecovery.matchers` | `[]` | 회수할 아이템 유형 정규식, 전체 문자열 일치; 비어 있으면 아무것도 회수하지 않음 |

쓰레기통은 메모리 저장소입니다: 내용, 만료 시간, 기록과 누적 삭제 수는 서버 재시작을 넘어 유지되지 않습니다. 새 아이템을 병합해도 기존 항목의 만료 시간은 연장되지 않습니다.

### perWorld

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `worlds.<월드>.enabled` | 미설정 | `false`로 설정하면 해당 월드의 드롭 아이템, 생물과 밀집 정리가 자동·수동 정리와 자동 스케줄에서 모두 제외됨 |
| `worlds.<월드>.intervalSeconds` | 미설정 | 해당 월드의 자동 정리 간격(초) 덮어쓰기, 1 이상이어야 함; `cleanup.cron`과 동시 사용 불가 |
| `worlds.<월드>.dropMaxDistance` | 미설정 | 해당 월드의 `drop.maxDistance` 덮어쓰기 |
| `worlds.<월드>.livingMaxDistance` | 미설정 | 해당 월드의 `living.maxDistance` 덮어쓰기 |

`perWorld.worlds`의 키는 정규식이 아니라 정확한 월드 이름입니다. Paper / Folia / Purpur는 월드 폴더 이름(예: `world`, `world_nether`), Fabric / NeoForge는 차원 ID(예: `minecraft:overworld`, `minecraft:the_nether`)를 사용합니다. 콜론이 포함된 키는 YAML에서 따옴표로 감싸야 합니다.

### advanced

| 필드 | 기본값 | 설명 |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | 메뉴 제목 색상; 단일 MiniMessage 색상 태그여야 함 |
| `menu.secondaryColor` | `<gray>` | 설명 텍스트 색상 |
| `menu.accentColor` | `<yellow>` | 작업 안내 색상 |
| `scheduler.cleanupTickIntervalTicks` | `20` | 정리 타이머 확인 간격(tick), 1–1200; `intervalSeconds`의 실제 초 수를 변경하지 않음 |
| `scheduler.trashcanTickIntervalTicks` | `20` | 쓰레기통 만료 확인 간격(tick), 1–1200; 항목의 실제 만료 시간을 변경하지 않음 |
| `scheduler.chunkScanBatchSize` | `100` | 스캔 시 배치당 최대 제출 청크 수, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | 이전 배치 완료 후 다음 배치를 제출하기까지 기다리는 tick, 1–1200 |
| `papi.enabled` | `true` | PlaceholderAPI 확장 등록 여부; Paper / Folia / Purpur 전용이며 PAPI 설치 필요 |
| `bStats.enabled` | `true` | bStats 통계 보고 사용 여부 |
| `update.enabled` | `true` | 업데이트 확인 여부; 구 `global.updateCheck: false`도 확인을 끔 |

## 모드와 일치 규칙

### 두 가지 정리 모드

| `mode` | `matchers`가 비어 있을 때 | `matchers`가 비어 있지 않을 때 |
| --- | --- | --- |
| `remove-matching` | 어떤 객체도 정리하지 않음 | 일치하는 객체만 정리 |
| `keep-matching` | 보호되지 않은 모든 객체 정리 | 일치하는 객체는 보존하고 나머지 보호되지 않은 객체 정리 |

여기서 "보호"에는 해당 모듈 자체의 보호 설정인 `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*`, 그리고 `typeRules`에서 `enabled: false`인 유형이 포함됩니다.

### 정규식 작성법

`matchers`, `disabledWorlds`, `entityLimits`의 키는 모두 Java 정규식이며 **전체 문자열 일치**이고 "포함"이 아닙니다. 자주 쓰는 형식:

| 작성 | 실제 일치 대상 |
| --- | --- |
| `DIAMOND` | `DIAMOND`만, `DIAMOND_BLOCK`, `DIAMOND_ORE`와는 일치하지 않음 |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE` 등 |
| `ZOMBIE` | `ZOMBIE`만, `ZOMBIE_VILLAGER`와는 일치하지 않음 |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER` 등 |
| `.*` | 전부 |
| `EXAMPLE:.*` | 네임스페이스가 `EXAMPLE`인 모든 모드 유형 |
| `world.*` | `world`, `world_nether`, `world_the_end` 등 월드 이름 |

- 바닐라 유형 이름에는 네임스페이스가 없습니다(예: `DIAMOND`, `ZOMBIE`).
- 모드 유형은 대문자 `네임스페이스:경로`입니다(예: `EXAMPLE:CUSTOM_MOB`).
- `typeRules`와 `perWorld.worlds`의 키는 정규식이 아니라 정확한 문자열입니다.
- YAML에서는 정규식 키에 따옴표를 붙이는 것이 좋으며, 특히 `*`, `?`, `[` 등의 문자가 포함될 때 그렇습니다(예: `"ZOMBIE.*": 30`).

### 거리 제한

`drop.maxDistance`와 `living.maxDistance`는 가장 가까운 플레이어로부터 **초과**하는 객체만 정리한다는 뜻입니다. `null`은 제한 없음입니다. 온라인 플레이어가 없으면 "초과"로 처리되어 정리됩니다. `typeRules`의 `maxDistance`는 전역 값과 `perWorld` 덮어쓰기 값보다 우선합니다.

## 자주 쓰는 시나리오

### 돌과 흙 드롭 아이템만 정리

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE", "DIRT"]
living:
  enabled: false
chunkDensity:
  enabled: false
```

`STONE`은 `STONE_SLAB`과 일치하지 않습니다. 변형까지 함께 정리하려면 `STONE.*`로 작성합니다.

### 좀비만 정리(좀비 주민 등 포함)

```yaml
drop:
  enabled: false
chunkDensity:
  enabled: false
living:
  enabled: true
  mode: remove-matching
  matchers: ["ZOMBIE.*"]
```

일반 좀비만 정리하려면 `ZOMBIE`로 작성합니다.

### 특정 월드는 전혀 정리하지 않음

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge:

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

각 모듈의 `disabledWorlds`에서 따로 제외할 수도 있습니다(예: `drop.disabledWorlds: ["world_nether"]`). 그러나 `perWorld.worlds.<월드>.enabled: false`는 해당 월드의 드롭 아이템, 생물과 밀집 정리를 한꺼번에 끕니다.

### 자동 정리 간격 변경

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

기존에 `cron`을 썼다면 먼저 `null`로 바꿔야 합니다. `perWorld`의 어떤 월드에 `intervalSeconds`를 썼다면 `cleanup.cron`을 동시에 활성화할 수 없습니다.

### 매일 새벽 3시에 정리

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

`cron`을 활성화하면 `intervalSeconds`는 더 이상 자동 정리 시각을 결정하지 않습니다. `cron`은 Quartz 형식이며 Linux crontab의 5필드 형식이 아닙니다. `perWorld`에 `intervalSeconds`를 다시 쓸 수 없으며, 쓰면 검증이 실패합니다.

### 이름, 길들임, 목줄, 탑승 생물 보호

```yaml
living:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
chunkDensity:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
```

`living`과 `chunkDensity`는 각각 별도의 보호 설정을 가지며 서로 상속하지 않습니다. 한 모듈만 바꿔도 다른 모듈에는 영향을 주지 않습니다.

### 플레이어와 먼 드롭 아이템만 정리

```yaml
drop:
  maxDistance: 8
```

가장 가까운 플레이어로부터 8블록을 초과하지 않는 드롭 아이템은 정리되지 않고, 8블록을 초과할 때만 정리됩니다. 온라인 플레이어가 없으면 모든 드롭 아이템이 "초과"로 처리됩니다.

### 업데이트 확인과 bStats 끄기

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

구 설정의 `global.updateCheck: false`도 여전히 업데이트 확인을 끕니다. 새 설정에서는 `advanced.update.enabled` 사용을 권장합니다.

### 드롭 아이템 정리 시 회수 없이 바로 삭제

```yaml
trashcan:
  enabled: false
```

또는 쓰레기통은 유지하되 드롭 아이템 회수만 끌 수 있습니다:

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

둘 중 하나라도 끄면 드롭 아이템 정리는 쓰레기통에 넣지 않고 바로 삭제합니다.

### 쓰레기통 시간 만료 비활성화

```yaml
trashcan:
  clearIntervalSeconds: null
```

현재 서버 프로세스 내에서만 만료되지 않으며, 재시작하면 여전히 모두 사라집니다.

### 자연 소멸한 드롭 아이템 회수

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

일치하는 아이템 유형만 회수하며 `matchers`가 비어 있으면 아무것도 회수하지 않습니다. 자연 소멸만 처리하고 플레이어가 줍거나 정리된 드롭 아이템은 처리하지 않습니다.

### 엔티티 수량 알림 켜기

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

월드별, 엔티티 유형별로 집계하며 수량이 임계값에 도달하면 `eclean.alerts` 권한이 있는 온라인 플레이어에게 알립니다. 이는 `chunkDensity.alertThreshold`와 다른 기능입니다: 후자는 청크 내 단일 엔티티 유형을 집계하며 밀집 정리 결과에서만 안내합니다.

### 모든 정리 일시 비활성화

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

모듈을 끄면 수동 `/eclean clean ...`도 해당 모듈의 객체를 더 이상 삭제하지 않습니다. 현재 "자동 정리만 끄기" 스위치는 따로 없습니다. 수동 정리를 유지해야 한다면 모듈을 끄지 말고, 자동 정리가 간격 또는 Cron에 따라 계속 실행된다는 점에 주의하세요.

## 변경 후 검증과 문제 발생 시 대응

권장 순서:

1. `/eclean config validate`: 디스크의 현재 프리셋과 언어 파일만 검사하며 수정 사항을 적용하지 않습니다.
2. `/eclean config diff`: 실행 중인 설정과 다른 필드를 확인하며 리로드하지 않습니다.
3. `/eclean reload`: 설정과 언어를 검증하고 적용하며, 실패하면 마지막으로 유효했던 설정을 계속 사용합니다.
4. `/eclean config effective [월드 이름]`: 실행 중인 규칙, 월드 덮어쓰기와 출처를 확인합니다.
5. `/eclean clean --preview`: 실제로 정리될 객체를 미리 보며 삭제, 기록 작성 또는 카운트다운 변경이 없습니다.

최초 시작 시 로드에 실패하면 자동·수동 정리와 회수가 일시 중지되며, 파일을 수정한 뒤 `/eclean reload`를 실행하면 복구됩니다. 기존 설정 파일을 실수로 삭제한 경우에도 오류가 발생하며, 삭제 범위를 넓힐 수 있는 기본 규칙을 다시 생성하지 않습니다.

대규모 규칙을 수정하기 전에는 데이터 디렉터리나 최소한 `config/` 디렉터리를 먼저 복사해 두는 것이 좋습니다. 구버전 업그레이드로 생성된 `config-backup-<타임스탬프>/`는 영구 보관되므로 실행 설정으로 계속 편집하지 마세요.

## 언어와 인터페이스

- 하위 서버는 각 플레이어의 Minecraft 클라이언트 언어로 명령어 응답, 메뉴, 정리 공지와 경고를 표시하며 클라이언트 모드가 필요 없습니다. 언어를 바꾼 뒤 이미 열려 있는 메뉴는 닫았다가 다시 여세요.
- 콘솔, 비플레이어 명령어 출처와 사용 가능한 번역이 없는 플레이어는 `global.language`를 사용하며 기본값은 `zh_cn`입니다.
- 내장 언어: `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. 같은 언어의 다른 지역은 해당 번역을 사용합니다. 예: `zh_hk`는 번체 중국어, `es_mx`는 스페인어, `en_gb`는 영어.
- 데이터 디렉터리의 `lang/<언어 코드>.yml`에서 일부 문구를 덮어쓰거나 새 언어를 추가할 수 있습니다(예: `lang/fr_ca.yml`). `{world}` 같은 플레이스홀더와 MiniMessage 태그를 유지하고 저장한 뒤 `/eclean reload`를 실행하세요. 누락되거나 호환되지 않는 항목은 내장 또는 서버 언어로 폴백되며, 형식이 잘못된 추가 언어 파일은 경고를 기록하고 건너뛰고 기존 번역 파일은 덮어쓰지 않습니다.
- 엔티티와 아이템 이름은 Minecraft 번역을 사용하며 게임 ID와 설정 키는 번역하지 않습니다. 쓰레기통 검색은 클라이언트 언어의 바닐라 이름, 영어 이름과 아이템 ID를 지원합니다. 클라이언트 리소스 팩이나 모드의 사용자 지정 번역은 바닐라 검색 인덱스에 포함되지 않습니다.
- 메뉴 색상은 `advanced.menu`의 세 가지 색상 태그로 제어되며 아이템 자체의 메타데이터는 수정하지 않습니다.

## 스케줄링, 스캔 및 기타 동작

- 정리와 통계는 청크를 배치로 나눠 스캔하며 기본적으로 배치당 최대 100개 청크를 처리하고, 이전 배치가 끝난 뒤 10 tick을 기다렸다가 다음 배치를 제출합니다. 정리는 언로드된 청크를 건너뛰고 결과에 집계하며, 통계는 청크 언로드나 작업 실패를 만나면 수집 실패를 보고하고 기존의 완전한 캐시를 유지합니다.
- Fabric과 NeoForge에서 정리 모듈이 활성화되어 있고 `cleanup.cleanWhenNoPlayers: true`이면 예약 정리를 실행하기 위해 빈 서버가 계속 실행됩니다. 그렇지 않으면 `pause-when-empty-seconds` 일시 중지 설정을 따릅니다. 완료되지 않은 수동 정리는 먼저 끝까지 실행됩니다.
- 업데이트 확인은 시작 또는 활성화 후 약 20초에 처음 실행되고 이후 6시간마다 확인합니다. 버전은 SemVer로 비교하며 `v` 접두사를 허용합니다. 정식 버전은 더 높은 정식 버전만 알리고, 사전 릴리스 설치에는 더 높은 사전 릴리스 버전을 알릴 수 있습니다. 확인 실패 시 알림이 제한되며 업데이트를 자동으로 다운로드하거나 설치하지 않습니다.

## 다음 단계

- 명령어, 인자와 메뉴 조작: [명령어와 메뉴](Commands.md)
- 권한 노드와 권한 부여 예시: [권한](Permissions.md)
- TAB, 스코어보드에서 통계 표시: [PlaceholderAPI 플레이스홀더](Placeholders.md)
- 여러 하위 서버 통합 규칙: [Velocity 중앙 설정](Velocity.md)
