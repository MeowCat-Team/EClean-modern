# PlaceholderAPI 플레이스홀더

[홈으로](index.md) · [설정 안내](Configuration.md)

Paper, Folia, Purpur에서 PlaceholderAPI를 설치하고 `advanced.papi.enabled`를 활성화하면 다음 플레이스홀더를 사용할 수 있습니다. `advanced.papi.enabled`의 기본값은 `true`이므로 일반적으로 PlaceholderAPI를 설치하면 바로 사용할 수 있습니다. EClean은 Velocity, Fabric 또는 NeoForge에서 이 플레이스홀더를 등록하지 않습니다.

## 사용 방법

PlaceholderAPI를 지원하는 텍스트라면 어디에나 플레이스홀더를 넣을 수 있습니다. 예를 들어 TAB의 header/footer, 스코어보드 플러그인의 줄 텍스트 또는 홀로그램 텍스트가 그렇습니다. 아래는 텍스트 예시일 뿐이며 구체적인 설정 형식은 해당 플러그인이 결정합니다:

```text
&6다음 정리: &f%eclean_before_next_formatted%
&7서버 전체 엔티티: &f%eclean_total_entities%
&7서버 전체 로드된 청크: &f%eclean_total_chunks%
&7쓰레기통 아이템: &f%eclean_trashcan_total%
&7마지막 드롭 아이템 정리: &f%eclean_last_drop%
```

PlaceholderAPI에 내장된 파싱 명령어로 테스트할 수 있습니다. 예:

```text
/papi parse me %eclean_total_entities%
```

## 플레이스홀더 목록

| 플레이스홀더 | 의미 | 설명 |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | 다음 예약 정리까지 남은 초 | 두 이름은 동일; 월드가 여러 개면 가장 가까운 시각 사용 |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | 형식화된 남은 시간 | 형식은 플레이어 클라이언트 언어를 따름; 플레이어 컨텍스트가 없으면 서버 언어 사용 |
| `%eclean_last_drop%` | 가장 최근에 완료된 드롭 아이템 정리 요청이 실제로 삭제한 엔티티 수 | 서버 전체 요청은 월드별 합계; 드롭 아이템 한 묶음은 엔티티 하나; 미리보기는 갱신하지 않음 |
| `%eclean_last_living%` | 가장 최근에 완료된 생물 정리 요청이 실제로 삭제한 엔티티 수 | 서버 전체 요청은 월드별 합계; 미리보기는 갱신하지 않음 |
| `%eclean_last_chunk%` | 가장 최근에 완료된 밀집 정리 요청 또는 밀집 엔티티 메뉴가 실제로 삭제한 엔티티 수 | 서버 전체 요청은 월드별 합계; 미리보기는 갱신하지 않음 |
| `%eclean_trashcan_countdown%` | 가장 먼저 만료되는 항목의 남은 초 | 쓰레기통이 비어 있거나 모든 항목에 시간 만료가 없으면 0 |
| `%eclean_trashcan_countdown_formatted%` | 형식화된 쓰레기통 카운트다운 | 형식은 플레이어 클라이언트 언어를 따름 |
| `%eclean_trashcan_entries%` | 쓰레기통 항목 수 | 병합된 항목 수이며 아이템 총 개수가 아님 |
| `%eclean_trashcan_total%` | 쓰레기통 아이템 총 개수 | 병합된 항목 내 모든 아이템 수량의 합 |
| `%eclean_total_entities%` | 서버 전체 엔티티 수 | 로드된 청크 캐시에서 가져옴 |
| `%eclean_total_chunks%` | 서버 전체 로드된 청크 수 | 로드된 청크 캐시에서 가져옴 |
| `%eclean_world_<월드 이름>_entities%` | 지정한 월드의 엔티티 총수 | 월드 이름은 대소문자 구분; 해당 월드 캐시가 없으면 내용을 반환하지 않음 |
| `%eclean_last_clean_time%` | 감사 기록이 있는 가장 최근 실행의 종료 시각 | 형식 `yyyy-MM-dd HH:mm:ss`; 기록이 없으면 내용을 반환하지 않음; 삭제 0건 또는 실패 기록일 수 있음 |
| `%eclean_last_removal_time%` | 가장 최근에 엔티티를 실제로 삭제한 시각 | 형식은 위와 동일; 삭제 기록이 없으면 내용을 반환하지 않음 |
| `%eclean_total_removed_entities%` | 이번 프로세스에서 누적 실제 삭제된 엔티티 수 | 쓰레기통 비우기의 아이템 개수는 포함하지 않음; 재시작 시 초기화 |
| `%eclean_history_count%` | 현재 보관 중인 기록 수 | 최대 100건; 재시작 시 초기화 |

## 집계 기준과 갱신

- `total_entities`, `total_chunks`와 `world_*_entities`는 로드된 청크 통계 캐시에서 가져오며 10초마다 갱신됩니다. 첫 스캔이 완료되기 전까지 총수는 0입니다. 플레이스홀더 요청은 월드 스캔을 트리거하거나 청크를 로드하지 않습니다.
- 월드 이름은 대소문자를 유지하며 `%eclean_world_<월드 이름>_entities%`의 월드 이름은 서버의 월드 이름과 일치해야 합니다.
- 통계 수집 중 청크 언로드나 작업 실패가 발생하면 수집 실패를 보고하고 마지막으로 완전했던 캐시를 유지합니다.
- `last_drop`, `last_living`, `last_chunk`는 실제 정리가 완료된 후 갱신되며 미리보기는 갱신하지 않습니다. 서버 전체 정리 요청의 값은 월드별 합계입니다.
- 쓰레기통 항목 수, 아이템 총수와 카운트다운은 현재 메모리에 있는 쓰레기통에서 가져옵니다. 새 아이템을 병합해도 기존 항목의 만료 시간은 연장되지 않습니다.
- 기록과 누적 삭제 수는 재시작 후 초기화되며 기록은 최대 100건까지 보관합니다.
- `last_clean_time`과 `last_removal_time`은 서버 로컬 시간대를 사용하며 형식은 `yyyy-MM-dd HH:mm:ss`로 고정입니다.

## 시간과 언어

형식화된 시간(`*_formatted`와 쓰레기통 카운트다운)은 해당 플레이스홀더의 온라인 플레이어 클라이언트 언어를 우선 사용하며, 플레이어 컨텍스트가 없거나 해당 언어가 없으면 서버에 설정된 언어를 사용합니다. 쓰레기통 만료 시간은 항목별로 계산되며 새 아이템을 병합해도 기존 항목의 만료 시간은 연장되지 않습니다.

쓰레기통 내용, 기록과 누적 삭제 수는 서버 재시작 후 초기화됩니다. `last_clean_time`과 `last_removal_time`도 메모리의 기록에서 가져오므로 재시작 후에는 비어 있습니다.

## 표시되지 않거나 계속 0일 때 확인

1. 플랫폼이 Paper, Folia 또는 Purpur인지 확인하세요. Velocity, Fabric, NeoForge는 이 플레이스홀더를 등록하지 않습니다.
2. 서버에 PlaceholderAPI가 설치되어 활성화되었고 EClean 확장이 등록되었는지 확인하세요.
3. 설정의 `advanced.papi.enabled`가 `true`인지 확인하세요. 수동으로 `false`로 바꿨다면 되돌린 뒤 `/eclean reload`를 실행하세요.
4. 플레이스홀더 철자를 확인하세요. `%eclean_` 접두사와 끝의 `%`에 주의하고 `/papi parse me <플레이스홀더>`로 하나씩 테스트하세요.
5. `total_entities`와 `total_chunks`는 첫 스캔이 완료되기 전까지 0이므로 시작 후 잠시 기다렸다가 확인하세요.
6. `world_<월드 이름>_entities`는 해당 월드를 찾을 수 없으면 내용을 반환하지 않습니다. 월드 이름의 대소문자가 맞는지 확인하세요.
7. 재시작 후 기록, 누적 삭제 수와 최근 시각이 비어 있거나 0인 것은 예상된 동작입니다. 쓰레기통 내용도 재시작을 넘어 유지되지 않습니다.
8. `last_drop`, `last_living`, `last_chunk`가 0이면 먼저 해당 모듈이 활성화되었는지, 월드가 제외되지 않았는지, `--preview`가 아닌 실제 정리를 실행했는지 확인하세요.

## 다음 단계

- 명령어와 메뉴: [명령어와 메뉴](Commands.md)
- 설정 필드와 전체 예시: [설정 안내](Configuration.md)
- 권한 노드: [권한](Permissions.md)
