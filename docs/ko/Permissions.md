# 권한

[홈으로](index.md) · [명령어와 메뉴](Commands.md)

EClean은 각 명령어와 작업에 독립적인 권한을 등록하며 기본값은 모두 OP입니다. `eclean.admin`은 구버전 호환용 통합 관리 권한으로 모든 기능을 부여하며, `eclean.trash`는 쓰레기통 열기와 동일합니다.

## 먼저 짚어 둘 두 가지

**1. "미리보기"만 주고 "실행"은 주지 않을 수 없음**

`--preview`에는 두 가지 권한이 필요합니다: 해당 정리 대상의 권한과 `eclean.command.clean.preview`입니다. 그러나 같은 대상 권한으로 실제 정리도 직접 실행할 수 있습니다. 예를 들어 `eclean.command.clean.all`과 `eclean.command.clean.preview`를 함께 주면 미리보기도 할 수 있고 `/eclean clean`도 바로 실행할 수 있습니다.

특정 사용자에게 정리를 실행하게 하고 싶지 않다면 정리 대상 권한을 주지 마세요. 그러면 그 사용자는 `--preview`도 쓸 수 없습니다.

**2. 부모 권한이 모든 자식 권한을 포함하지는 않음**

| 부모 권한 | 부여하는 권한 | 부여하지 않는 권한 |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | 밀집 엔티티 메뉴 열기 | `show.teleport`, `show.clean` |

`stats gui <월드 이름>`으로 다른 월드를 볼 때는 `stats.gui`와 `stats.world`가 모두 필요합니다.

## 비OP에게 권한 부여(LuckPerms 예시)

아래 명령어는 LuckPerms를 예로 들며, 다른 권한 플러그인도 같은 권한 노드를 사용하고 명령어 표기만 다릅니다. 그룹 이름을 자신의 그룹 이름으로 바꾸세요.

### 읽기 전용 점검 그룹

통계, 상태, 순위, 엔티티 분포, 정리 기록과 밀집 엔티티 메뉴를 볼 수 있지만 정리, 텔레포트, 삭제는 하지 않습니다:

```text
/lp group inspector permission set eclean.command.stats.self true
/lp group inspector permission set eclean.command.stats.world true
/lp group inspector permission set eclean.command.stats.gui true
/lp group inspector permission set eclean.command.status.world true
/lp group inspector permission set eclean.command.status.all true
/lp group inspector permission set eclean.command.entity.self true
/lp group inspector permission set eclean.command.entity.world true
/lp group inspector permission set eclean.command.entity.chunk true
/lp group inspector permission set eclean.command.top.entity true
/lp group inspector permission set eclean.command.top.chunk true
/lp group inspector permission set eclean.command.show true
/lp group inspector permission set eclean.command.history true
```

`show`는 밀집 엔티티 메뉴를 여는 것만 허용하며, 메뉴의 텔레포트와 삭제에는 각각 `show.teleport`와 `show.clean`이 필요하고 여기서는 부여하지 않았습니다.

### 당직 모더레이터 그룹

미리보기와 정리 실행, 기록과 통계 보기가 가능합니다:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

참고: 이 그룹은 미리보기만이 아니라 실제로 `/eclean clean`을 실행할 수 있습니다. 특정 정리만 허용하려면 `clean.all`을 `clean.drop`, `clean.entity` 또는 `clean.chunk`로 바꾸세요.

### 쓰레기통 도우미 그룹

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

쓰레기통 비우기를 허용하려면 `eclean.command.clean.trash`를 따로 부여하세요.

### 관리자 그룹

```text
/lp group admin permission set eclean.admin true
```

또는 OP를 그대로 사용해도 됩니다. `eclean.admin`은 모든 EClean 기능을 부여합니다.

권한을 부여한 뒤 플레이어가 `/eclean`을 입력하면 완성 목록에는 해당 플레이어가 사용할 수 있는 명령어만 표시됩니다. 권한 플러그인의 확인 명령어로 노드가 적용되었는지 확인할 수도 있습니다.

## 권한 노드 전체 표

### 정리

| 권한 노드 | 허용 작업 |
| --- | --- |
| `eclean.command.clean` | 부모 권한: `all`, `entity`, `drop`, `chunk` 실행 권한 부여; `preview`와 `clean.trash` 미포함 |
| `eclean.command.clean.all` | 전체 정리 실행, `/eclean clean`과 `/eclean clean all ...` 포함 |
| `eclean.command.clean.entity` | 생물 정리 실행 |
| `eclean.command.clean.drop` | 드롭 아이템 정리 실행 |
| `eclean.command.clean.chunk` | 밀집 엔티티 정리 실행 |
| `eclean.command.clean.preview` | `--preview` 사용; 해당 정리 대상 권한도 필요 |
| `eclean.command.clean.trash` | 공유 쓰레기통 비우기 |

### 설정과 유지 관리

| 권한 노드 | 허용 작업 |
| --- | --- |
| `eclean.command.config` | 설정 보기, 검증, 비교, 프리셋 전환 |
| `eclean.command.reload` | 설정과 언어 다시 로드 |
| `eclean.command.debug` | 디버그 메시지 전환 |

### 통계와 조회

| 권한 노드 | 허용 작업 |
| --- | --- |
| `eclean.command.stats` | 부모 권한: `stats.self`, `stats.world`, `stats.gui` 부여 |
| `eclean.command.stats.self` | 현재 월드 통계 보기 |
| `eclean.command.stats.world` | 지정한 월드 통계 보기; `stats gui <월드>`로 다른 월드를 볼 때도 필요 |
| `eclean.command.stats.gui` | 통계 메뉴 열기 |
| `eclean.command.status.world` | 지정한 월드 상태 보기 |
| `eclean.command.status.all` | 서버 전체 상태 보기 |
| `eclean.command.entity.self` | 현재 월드 엔티티 분포 조회 |
| `eclean.command.entity.world` | 지정한 월드 엔티티 분포 조회 |
| `eclean.command.entity.chunk` | 지정한 청크 엔티티 상세 조회 |
| `eclean.command.players` | 온라인 플레이어 좌표 보기 |
| `eclean.command.top.entity` | 엔티티 유형 순위 보기 |
| `eclean.command.top.chunk` | 청크 순위 보기 |
| `eclean.command.history` | 정리 기록 보기 |

### 메뉴, 텔레포트와 쓰레기통

| 권한 노드 | 허용 작업 |
| --- | --- |
| `eclean.command.show` | 밀집 엔티티 통계 메뉴 열기 |
| `eclean.command.show.teleport` | 밀집 엔티티 메뉴에서 텔레포트 |
| `eclean.command.show.clean` | 밀집 엔티티 메뉴에서 엔티티 삭제 |
| `eclean.command.teleport` | `/eclean tp`로 텔레포트 |
| `eclean.command.trash` | 부모 권한: `trash.open`, `trash.stats` 부여 |
| `eclean.command.trash.open` | 공유 쓰레기통 열기; 구 별칭 `eclean.trash` |
| `eclean.command.trash.stats` | 쓰레기통 통계 보기 |
| `eclean.trash` | 구버전 호환 권한, `eclean.command.trash.open`과 동일 |
| `eclean.alerts` | 플러그인 자동 알림 수신(엔티티 수량 알림과 밀집 지역 경고) |

### 기타

| 권한 노드 | 허용 작업 |
| --- | --- |
| `eclean.admin` | 구버전 호환 통합 관리 권한, 모든 기능 부여 |
| `eclean.network.config` | Velocity 프록시 설정 명령어 사용; 프록시 콘솔에서는 항상 사용 가능 |

구 별칭은 여전히 호환됩니다(예: `eclean.clean.*`, `eclean.stats`, `eclean.history`). 새 설정에는 위 표의 표준 노드만 사용하는 것이 좋습니다.

## 플랫폼 차이

- **Paper / Folia**: 표준 Bukkit 권한을 사용합니다. 권한 플러그인이 특정 기능(부모 권한이나 호환 별칭 포함)을 명시적으로 취소하면 해당 거부가 다른 별칭, 부모 권한 또는 `eclean.admin`의 부여보다 우선합니다. 권한이 없는 비OP 플레이어의 기본 거부는 개별 리프 권한 부여를 막지 않습니다.
- **Fabric**: 기본적으로 OP 레벨 2를 요구합니다. 네이티브 권한 식별자는 첫 번째 점을 콜론으로 바꾸며(예: `eclean:command.clean.all`, `eclean:admin`), 호환 별칭도 같은 규칙으로 변환됩니다.
- **NeoForge**: 점으로 구분된 권한 노드를 네이티브 PermissionAPI에 등록합니다. 기본 핸들러는 OP 레벨 2와 부모 노드, 호환 별칭 및 `eclean.admin`의 부여를 지원합니다. 사용자 지정 권한 핸들러가 현재 기능에 대해 반환하는 불리언 값이 최종 결과이며, EClean은 자체 폴백으로 `false`를 우회하지 않습니다. 26.3 / 26.4는 `config/neoforge-synced.toml`의 `permissionHandler`를 설정하고, 26.1.2 / 26.2는 `<월드 디렉터리>/serverconfig/neoforge-server.toml`에 설정합니다.
- **Velocity**: `eclean.network.config`는 프록시 설정 명령어 사용을 허용합니다. 하위 서버 권한은 프록시 권한을 부여하지 않습니다.

## 권한이 적용되지 않을 때 확인

1. 권한 노드의 플랫폼 표기를 확인하세요: Paper / NeoForge는 점 표기, Fabric은 콜론 표기, Velocity는 프록시 권한입니다.
2. 명시적으로 취소된 권한이 없는지 확인하세요(Paper / Fabric에서는 거부가 다른 부여보다 우선합니다).
3. 추가 권한을 빠뜨리지 않았는지 확인하세요: `--preview`에는 `clean.preview`, 다른 월드 통계 메뉴에는 `stats.gui` + `stats.world`, 메뉴 텔레포트/삭제에는 `show.teleport` / `show.clean`이 필요합니다.
4. 부모 권한을 부여했다면 대상 자식 권한을 실제로 포함하는지 확인하세요. 예를 들어 `eclean.command.clean`은 `clean.preview`를 포함하지 않습니다.
5. 권한 플러그인을 수정한 뒤 저장되었는지 확인하고 플레이어가 다시 검사하도록 하세요. `/eclean`의 완성 목록이나 권한 플러그인의 확인 명령어로 결과를 확인합니다.
6. NeoForge에서 사용자 지정 권한 핸들러를 쓸 때는 해당 기능에 `true`를 반환하는지, 부모 노드 결과만 반환하지는 않는지 확인하세요.

## 다음 단계

- 명령어와 인자: [명령어와 메뉴](Commands.md)
- 설정 필드와 예시: [설정 안내](Configuration.md)
- 플레이스홀더: [PlaceholderAPI 플레이스홀더](Placeholders.md)
