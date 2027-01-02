# Velocity 중앙 설정

[홈으로](index.md) · [설정 안내](Configuration.md)

Velocity 플러그인은 설정을 검토, 게시하고 배포만 합니다. **정리는 여전히 각 하위 서버가 실행**하며, 프록시는 엔티티를 스캔하거나 원격으로 명령어를 실행하지 않습니다. Velocity 4.4.2와 Java 25를 사용하세요. 이 기능은 현재 Beta이며, 먼저 화이트리스트에서 중요하지 않은 하위 서버 한두 대로 시험해 보는 것을 권장합니다.

## 이 페이지를 봐야 하는 경우

- 하위 서버가 한 대뿐이거나 각 하위 서버가 규칙을 따로 관리한다면 중앙 설정이 필요 없습니다. [설정 안내](Configuration.md)에 따라 하위 서버에서 로컬로 설정하면 됩니다.
- 여러 하위 서버의 규칙을 통일하고, 일부 서버에서 먼저 시험한 뒤 문제가 생기면 일괄 롤백하려면 계속 읽어 보세요.

중앙 설정을 활성화해도 정리는 여전히 하위 서버에서 일어나며, 프록시가 끊기면 하위 서버는 명시적으로 로컬 관리로 되돌릴 때까지 이미 적용된 마지막 관리 규칙을 계속 사용합니다.

## 먼저 알아 둘 용어

| 용어 | 의미 |
| --- | --- |
| 초안 | 프록시 `config-sync/draft/`의 설정; 초안을 저장해도 자동으로 게시되지 않음 |
| 미리보기 | 초안을 검증하고 대상 하위 서버, 제외 항목과 변경 사항을 나열하며 확인 코드를 반환; 적용하지 않음 |
| 게시 | 확인 코드로 미리 본 규칙을 새 버전으로 게시 |
| 버전 | 게시할 때마다 증가하는 버전 번호; 하위 서버는 버전별로 가져감 |
| 단계적 배포 / 파일럿 | 새 규칙을 먼저 일부 하위 서버에 보내 시험하고 확인 후 나머지 하위 서버로 확대 |
| 관리 스냅샷 | 하위 서버가 마지막으로 성공적으로 적용한 프록시 규칙; 프록시가 끊기거나 재시작해도 계속 사용 가능 |
| 로컬 관리로 되돌리기 | 하위 서버가 관리 스냅샷 사용을 중지하고 자체 로컬 설정을 다시 사용 |

## 설치와 디렉터리

1. EClean Universal JAR을 Velocity의 `plugins/`에 넣습니다. Paper, Folia, Purpur 하위 서버의 `plugins/`에도 같은 JAR을 사용합니다. Fabric과 NeoForge 하위 서버에는 같은 릴리스에서 로더와 게임 버전에 맞는 모드 JAR을 설치합니다. 재시작 전에 이전 EClean JAR을 제거하세요.
2. Velocity를 시작하면 `plugins/eclean/config-sync/` 템플릿이 생성됩니다. 디렉터리는 대략 다음과 같습니다:

```text
plugins/eclean/config-sync/
├── settings.yml          # 프록시 리스너와 하위 서버 등록
├── draft/
│   ├── default.yml       # 전체 네트워크 기본 규칙
│   ├── scope.yml         # 어떤 하위 서버에 배포할지
│   ├── groups/           # 선택 사항: 그룹 덮어쓰기
│   └── servers/          # 선택 사항: 단일 서버 덮어쓰기
└── state.json            # 실행 후 생성: 게시 기록과 상태
```

3. 동기화가 필요한 각 하위 서버는 **서로 다른 무작위 토큰**(URL 안전 문자 32자 이상)을 사용하고 프로세스 환경 변수로 Velocity와 해당 하위 서버에 주입합니다. 토큰 값을 설정, 명령어, 로그 또는 버전 관리 저장소에 쓰지 마세요.

토큰을 생성하는 두 가지 방법:

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### 환경 변수 설정

프록시 프로세스는 `settings.yml`에 나열된 모든 하위 서버 토큰 변수를 볼 수 있어야 하며, 각 하위 서버 프로세스는 자신의 `sync.yml`에서 `token-env`로 지정한 변수를 볼 수 있어야 합니다. 변수 이름은 자유롭게 정할 수 있지만 `[A-Za-z_][A-Za-z0-9_]{0,127}` 형식이어야 합니다. 설정 파일에는 변수 이름을 쓰며 토큰 값은 쓰지 않습니다.

Linux(systemd) 예:

```text
# /etc/eclean-sync.env, 권한은 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<생성한 긴 무작위 문자열>
ECLEAN_SYNC_LOBBY_TOKEN=<다른 긴 무작위 문자열>
```

```ini
# systemd 서비스 유닛에서
EnvironmentFile=/etc/eclean-sync.env
```

Windows 예:

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<생성한 긴 무작위 문자열>"
```

`setx`는 이후에 시작되는 프로세스에만 적용됩니다. 설정 후 터미널을 다시 열고 Velocity와 하위 서버를 재시작하세요. 패널 서버를 사용한다면 시작 설정의 환경 변수 영역에 같은 이름의 변수를 추가한 뒤 프로세스를 재시작하세요.

## 최소 연결 절차: 먼저 하위 서버 하나 연결

아래에서는 하위 서버 이름 `survival`, 토큰 변수 이름 `ECLEAN_SYNC_SURVIVAL_TOKEN`을 예로 듭니다.

### 1. 프록시 리스너 설정

Velocity의 `plugins/eclean/config-sync/settings.yml`을 편집합니다:

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- `backends`의 키는 Velocity에 등록된 하위 서버 이름과 정확히 일치해야 합니다. 하위 서버 이름은 소문자, 숫자, 점, 밑줄 또는 하이픈만 쓸 수 있으며 문자나 숫자로 시작해야 합니다.
- 하나의 하위 서버는 자신의 토큰만 사용할 수 있으며 서로 다른 하위 서버가 같은 토큰을 공유할 수 없습니다.
- 기본값은 `enabled: false`이며 리스너를 열지 않습니다. `bind: 127.0.0.1`은 로컬 루프백 연결만 허용하며, 다른 컴퓨터에서 연결하려면 아래 "다른 컴퓨터와 HTTPS"를 참고하세요.

### 2. 하위 서버 동기화 설정

동기화가 필요한 각 하위 서버의 EClean 데이터 디렉터리(Paper / Folia / Purpur는 `plugins/EClean-Modern/`, Fabric / NeoForge는 `config/eclean/`)에 `sync.yml`을 만듭니다:

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id`는 프록시 `backends`의 키와 일치해야 합니다.
- `token-env`는 해당 하위 서버 프로세스의 환경 변수 이름입니다.
- `endpoint`에는 프로토콜, 호스트와 선택적 포트만 씁니다. 경로는 비어 있거나 `/`만 가능하며 매개변수, 프래그먼트 또는 사용자 정보를 붙일 수 없습니다. HTTP는 `localhost`, `127.0.0.1` 또는 `[::1]`만 허용합니다.
- `poll-seconds`는 5–3600초로 설정할 수 있습니다.
- `use-local-on-start: true`는 `enabled: true`와 동시에 사용할 수 없습니다.

### 3. 초안 작성과 범위 선택

프록시의 `config-sync/draft/default.yml`은 전체 네트워크 기본 규칙이며 다음 네 스위치를 명시적으로 써야 합니다. 템플릿에서는 모두 `false`입니다:

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE"]
living:
  enabled: false
chunkDensity:
  enabled: false
trashcan:
  enabled: true
```

위 예시는 돌 드롭 아이템만 정리하고 쓰레기통은 유지합니다. [설정 안내](Configuration.md)의 필드에 따라 더 완전한 규칙을 작성할 수 있습니다.

동기화할 수 있는 부분은 `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan`, `perWorld`뿐입니다. 언어, 권한, 스케줄 용량, 업데이트 확인과 연결 자격 증명은 여전히 하위 서버에서 로컬로 관리합니다.

`config-sync/draft/scope.yml`은 누구에게 배포할지 결정합니다:

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist`는 템플릿의 기본 모드이며 목록이 비어 있으면 아무에게도 배포하지 않습니다.
- `denylist`는 동기화가 등록되었고 제외되지 않은 하위 서버에 배포합니다.
- 동기화가 등록되지 않은 하위 서버는 절대 받지 않습니다.
- 여기에는 월드 이름이 아니라 Velocity 하위 서버 이름을 쓰며 와일드카드는 지원하지 않습니다.

### 4. 미리보기, 게시, 확인

**Velocity 콘솔**에서 실행합니다:

```text
/eclnetwork config preview
/eclnetwork config publish <확인 코드>
/eclnetwork config status
```

- 초안을 저장해도 자동으로 게시되지 않습니다.
- `preview`는 초안을 검증하고 대상, 제외된 서버와 서버별 변경 사항을 나열하며 확인 코드를 반환합니다. 적용하지 않습니다.
- `publish`는 미리 본 규칙을 게시합니다. 초안을 바꾼 뒤에는 다시 미리 봐야 하며 확인 코드는 짧은 시간 동안만 유효합니다.
- `status`는 대상 버전, 최근 조회, 실제 적용 버전과 하위 서버가 거부한 이유 코드를 봅니다. 보고가 없다고 해서 적용된 것은 아닙니다.
- 게임 내에서 실행하려면 프록시 `eclean.network.config` 권한이 필요하며, 프록시 콘솔에서는 항상 사용할 수 있습니다.

`status`에 해당 하위 서버가 대상 버전을 적용했다고 표시되어야 연결 성공입니다. 거부로 표시되면 먼저 이유 코드를 보고 토큰, 하위 서버 이름, 범위와 설정 내용을 확인하세요.

## 초안, 덮어쓰기와 병합

`draft/` 아래 파일:

- `default.yml`: 전체 네트워크 기본 규칙.
- `scope.yml`: 대상 하위 서버와 그룹 선택.
- `groups/<그룹 ID>.yml`: 선택 사항, 그룹 덮어쓰기.
- `servers/<하위 서버 이름>.yml`: 선택 사항, 단일 서버 덮어쓰기.

적용 순서는 먼저 `default.yml`을 적용하고, `scope.yml`에 나열된 순서대로 일치하는 그룹을 적용한 뒤(뒤에 있는 것이 우선) 마지막으로 단일 서버 덮어쓰기를 적용합니다. 매핑은 키별로 병합하며 목록과 스칼라는 통째로 교체합니다. `{}`로 중첩 매핑을, `[]`로 목록을 비울 수 있습니다. 순서에 민감한 규칙은 덮어쓰기에서 먼저 비운 뒤 원하는 순서로 다시 작성하는 것이 좋습니다.

예:

```yaml
# scope.yml
mode: allowlist
servers: [survival, lobby]
groups:
  - id: gameplay
    servers: [survival]
```

```yaml
# groups/gameplay.yml
drop:
  matchers: ["STONE", "DIRT"]
```

```yaml
# servers/survival.yml
cleanup:
  intervalSeconds: 1200
```

`gameplay` 그룹의 `matchers`는 기본 `matchers`를 **통째로 교체**하며 추가하지 않습니다. `survival`의 `intervalSeconds`는 해당 하위 서버만 덮어씁니다.

## 일반 게시, 롤백과 기록

| 명령어 | 동작 |
| --- | --- |
| `/eclnetwork config preview` | 초안을 검증하고 대상, 제외된 서버와 서버별 변경 사항을 나열하며 확인 코드를 반환; 적용하지 않음 |
| `/eclnetwork config publish <확인 코드>` | 미리 본 규칙 게시 |
| `/eclnetwork config status` | 대상 버전, 최근 조회, 실제 적용 버전과 거부 이유 보기 |
| `/eclnetwork config history [버전]` | 저장된 게시 버전 보기, 또는 지정한 버전의 감사 상세 열기 |
| `/eclnetwork config rollback <버전>` | 롤백 미리보기 |
| `/eclnetwork config rollback <버전> <확인 코드>` | 더 높은 버전으로 이번 롤백 게시 |

일반 버전 롤백은 **현재 동기화가 허용되고 이전 버전에도 포함된** 하위 서버 규칙만 복원합니다. 제외된 서버를 다시 포함하지 않으며 이전 버전에 기록이 없는 현재 대상도 변경하지 않습니다. 롤백은 더 높은 버전을 생성하므로 잠시 오프라인이었던 영향받는 하위 서버도 온라인 후 가져갈 수 있습니다. 롤백으로 **이미 정리된 엔티티나 아이템을 복구할 수는 없습니다**.

Velocity 플러그인을 업그레이드하기 전에 `plugins/eclean/config-sync/state.json`을 백업하세요. 새 버전은 기존 Beta 아카이브를 읽을 수 있으며 게시자 신원을 재설정하지 않습니다. 구버전 플러그인은 새 버전이 쓴 아카이브를 읽지 못합니다. 하위 서버가 더 낮은 버전을 받아들이지 않으므로 구 백업으로 새 아카이브를 바로 교체하지 마세요.

## 단계적 배포

관리 중인 하위 서버가 두 대 이상이고 규칙을 바꿔야 한다면 먼저 일부만 시험 실행할 수 있습니다.

- 최초 연결 시에는 먼저 일반 `publish`로 기준선을 만듭니다.
- 단계적 배포 중에는 이미 게시된 하위 서버 범위를 바꾸지 않으며, 파일럿은 실제로 변경 사항이 있는 하위 서버 중에서만 고르고 최소 한 대는 확대 대상으로 남겨 둡니다.
- 관리 대상 하위 서버를 늘리거나 줄여야 하면 일반 게시를 따로 실행합니다.
- 단계적 배포를 시작한 뒤 초안을 편집해도 이미 고정된 규칙은 바뀌지 않습니다.

| 명령어 | 동작 |
| --- | --- |
| `/eclnetwork config rollout preview <하위 서버1,하위 서버2>` | 규칙 차이, 파일럿 서버와 잠시 배포하지 않는 서버 미리보기 |
| `/eclnetwork config rollout start <하위 서버1,하위 서버2> <확인 코드>` | 검토한 규칙을 고정해 파일럿에만 배포; 다른 서버의 규칙과 대상 버전은 그대로 |
| `/eclnetwork config rollout status` | 단계적 배포 단계와 파일럿의 적용, 거부, 미보고 상태 보기 |
| `/eclnetwork config rollout promote [확인 코드]` | 확인 코드 없이 먼저 미리보기; 모든 파일럿이 같은 단계의 설정 적용을 확인해야 확대 가능 |
| `/eclnetwork config rollout rollback [확인 코드]` | 확인 코드 없이 먼저 미리보기; 확대 전에는 파일럿 서버만, 확대 후에는 이번에 변경된 서버만 복원 |

전체 타임라인 예시:

1. 일반 `publish`로 기준선을 만들고 모든 관리 하위 서버가 적용했는지 확인합니다.
2. 초안을 수정하고 `rollout preview survival-1,survival-2`를 실행한 뒤 `rollout start survival-1,survival-2 <확인 코드>`를 실행합니다.
3. `rollout status` 또는 `config status`로 파일럿 서버가 적용을 보고할 때까지 기다립니다.
4. 파일럿에 문제가 없으면 먼저 `rollout promote`로 미리 본 뒤 `rollout promote <확인 코드>`로 나머지 서버에 확대합니다.
5. 파일럿에 문제가 생기면 먼저 `rollout rollback`으로 미리 본 뒤 `rollout rollback <확인 코드>`를 실행합니다. 롤백으로 이미 정리된 엔티티나 아이템을 복구할 수는 없습니다.

파일럿이 거부하거나 이 단계 버전을 보고하지 않으면 확대할 수 없으며 프록시도 범위를 자동으로 넓히지 않습니다. 프록시를 재시작하면 계획은 유지되지만 파일럿은 다시 보고해야 합니다. 단계적 배포 단계를 완료하거나 취소한 뒤에야 일반 게시를 실행할 수 있으며, 더 새로운 게시가 있으면 이전 단계적 배포에 부분 롤백을 다시 쓸 수 없습니다. `config history <버전>`으로 해당 단계의 실행자, 대상과 변경된 필드를 확인하세요.

## 연결 끊김, 제외와 로컬 관리로 되돌리기

- 하위 서버는 검증에 성공하고 스냅샷을 저장한 뒤에만 적용되었다고 보고합니다. 검증, 쓰기 또는 활성화에 실패하면 마지막으로 유효했던 규칙을 유지합니다.
- 프록시 연결이 끊기거나, 하위 서버를 목록에서 빼거나, 하위 서버 `sync.yml`에서 `enabled: false`를 설정하면 **이후 업데이트만 중지**되며 로컬 설정으로 돌아가지 않습니다. 유효한 스냅샷은 재시작 후에도 계속 사용할 수 있습니다.
- 최초 동기화 전에는 하위 서버가 유효한 로컬 설정을 계속 사용합니다.
- 상태 보고는 프록시 재시작 후 점진적으로 다시 수집됩니다. 게시와 기록은 프록시 데이터 디렉터리에 저장됩니다. "롤백"을 위해 게시 상태를 수동으로 비우지 마세요.

명시적으로 로컬 관리로 되돌리려면:

1. 먼저 하위 서버의 로컬 설정을 확인해 규칙이 올바른지 점검합니다.
2. 하위 서버 `sync.yml`에 다음을 함께 씁니다:

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. 하위 서버를 재시작합니다. 로컬 설정이 검증을 통과하고 활성화된 뒤에야 관리 스냅샷이 제거됩니다.

관리 스냅샷은 프록시 주소, 하위 서버 ID와 프록시 게시 기록의 영구 신원에 함께 바인딩됩니다. 같은 주소에서 프록시를 다시 구축해도 새 게시자가 기존 스냅샷을 덮어쓸 수 없습니다. 마이그레이션 시 프록시의 게시 기록을 백업해 보관하세요. 정말로 출처를 바꿔야 한다면 위 절차에 따라 먼저 로컬 관리로 되돌린 뒤 동기화를 활성화하세요.

관리 중에도 하위 서버는 로컬 언어와 다른 로컬 필드를 다시 불러올 수 있지만 프록시가 배포한 규칙은 교체되지 않습니다.

## 다른 컴퓨터와 HTTPS

기본적으로 `127.0.0.1`만 수신합니다. 다른 컴퓨터에서 연결할 때는:

- 수신 주소를 백엔드 전용 네트워크로 제한하고 방화벽에서 하위 서버만 허용하세요.
- 프록시에서 TLS를 설정하세요:

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store`는 PKCS#12 파일이며 경로는 `config-sync/` 디렉터리 기준입니다. `password-env`는 키스토어 비밀번호를 저장한 환경 변수 이름입니다.
- 인증서의 호스트 이름은 하위 서버가 사용하는 HTTPS 도메인과 일치해야 하고 인증서 체인이 하위 서버 JVM에서 신뢰되어야 합니다. 인증서 검증을 끄지 마세요.
- 하위 서버의 `endpoint`를 `https://<도메인>:8798`로 바꿉니다.
- `keytool`로 PKCS#12 인증서를 생성할 수 있으며 `CN`과 `SAN`을 하위 서버가 접속하는 도메인으로 쓰세요.

프록시가 루프백이 아닌 주소에서 수신할 때는 TLS를 반드시 설정해야 합니다. 하위 서버의 HTTP도 루프백 주소만 허용하므로 다른 컴퓨터 간 연결에는 HTTPS를 사용하세요.

## 문제 해결

**하위 서버가 설정을 가져오지 않음**

확인하세요: 프록시 `settings.yml`의 `enabled`가 `true`인지, `bind`/`port`에 접근 가능한지; `backends`의 키가 Velocity에 등록된 하위 서버 이름과 일치하는지; 프록시와 하위 서버 모두 해당 환경 변수를 볼 수 있는지; 각 토큰이 서로 다른지; 하위 서버 `sync.yml`의 `server-id`, `token-env`, `endpoint`가 올바른지; `scope.yml`의 `allowlist`에 해당 하위 서버가 포함되어 있는지; 하위 서버 `sync.yml`의 `enabled`가 `true`인지.

**`status`에 거부 또는 미보고가 표시됨**

`status`는 거부 이유 코드를 표시합니다. 보고가 없다고 적용된 것은 아니며, 프록시 재시작 후 상태 보고는 점진적으로 다시 수집됩니다. 먼저 이유 코드에 따라 수정한 뒤 다시 미리 보고 게시하세요.

**`preview` 실패**

YAML 문법, `default.yml`에 네 개의 `enabled` 스위치가 명시되었는지, 동기화가 허용되지 않는 필드가 있는지, `scope.yml`의 모드와 하위 서버 이름이 유효한지, 토큰과 `endpoint`가 요구 사항을 충족하는지 확인하세요. 오류 메시지가 구체적인 문제를 알려 줍니다.

**`publish`에서 확인 코드가 유효하지 않다고 표시됨**

확인 코드는 짧은 시간 동안만 유효하며, 미리보기 후 초안이 바뀌면 다시 미리 봐야 합니다. `preview`를 다시 실행하고 새 확인 코드로 게시하세요.

**프록시 연결이 끊긴 뒤 하위 서버에 이전 규칙이 남음**

이는 예상된 동작입니다. 관리 스냅샷이 계속 적용됩니다. 로컬 설정으로 돌아가려면 "로컬 관리로 되돌리기"에 따라 `enabled: false`와 `use-local-on-start: true`를 설정한 뒤 재시작하세요.

**롤백 후 엔티티가 돌아오지 않음**

롤백은 규칙만 복원하며 이미 정리된 엔티티나 아이템은 복구하지 않습니다.

**업그레이드 후 이전 상태를 읽을 수 없음**

업그레이드 전에 `state.json`을 백업하세요. 구버전 플러그인은 새 버전이 쓴 아카이브를 읽지 못하므로 구 백업으로 새 아카이브를 바로 교체하지 마세요.

## 명령어 권한과 언어

- 프록시 설정 명령어는 `/eclnetwork ...`입니다. 프록시 콘솔에서는 항상 사용할 수 있고, 게임 내 실행에는 프록시 `eclean.network.config` 권한이 필요합니다. 하위 서버 권한은 프록시 권한을 부여하지 않습니다.
- 프록시 관리 명령어는 중국어 간체와 영어를 지원합니다. 플레이어는 클라이언트 언어, 콘솔은 프록시 JVM 언어로 선택하며 일치하는 언어가 없으면 영어를 사용합니다. 하위 서버의 기존 다국어 지원에는 영향이 없습니다.

## 다음 단계

- 로컬 설정 필드와 전체 예시: [설정 안내](Configuration.md)
- 명령어와 메뉴: [명령어와 메뉴](Commands.md)
- 권한 노드: [권한](Permissions.md)
