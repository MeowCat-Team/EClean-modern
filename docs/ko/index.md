---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Minecraft 서버의 예약 정리, 보호 규칙, 공유 쓰레기통을 설정하세요.
  index: 문서
  preview: 정리 미리보기
  previewDetails: 엔티티를 삭제하지 않고 현재 규칙의 정리 대상을 확인합니다.
  copy: 명령어 복사
  copied: 명령어를 복사했습니다.
  copyError: 클립보드에 접근할 수 없습니다. 명령어를 직접 복사하세요.
resources:
  - title: 설정 안내
    details: 필드, 기본값, 전체 설정 예시와 자주 쓰는 시나리오.
    link: /ko/Configuration
  - title: 명령어와 메뉴
    details: 미리보기, 정리, 쓰레기통, 메뉴와 정리 기록.
    link: /ko/Commands
  - title: 권한
    details: 권한 노드, LuckPerms 역할 템플릿과 플랫폼 차이.
    link: /ko/Permissions
  - title: 플레이스홀더
    details: TAB, 스코어보드와 홀로그램에서 쓸 수 있는 통계 변수.
    link: /ko/Placeholders
  - title: Velocity 중앙 설정
    details: 개별 서버 연결, 단계적 배포, 롤백과 로컬 관리로 되돌리기.
    link: /ko/Velocity
  - title: GitHub
    details: 소스 코드, 릴리스와 문제 제보.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## 5분 만에 시작하기

<QuickPreview />

1. 플러그인 또는 모드를 설치하고(모든 플랫폼에서 Java 25 필요) 서버를 한 번 시작해 EClean이 설정 파일을 생성하게 합니다.
   - Paper / Folia / Purpur: `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge: `config/eclean/config/normal/config.yml`
2. 먼저 규칙은 바꾸지 말고 `/eclean clean --preview`를 실행해 기본 설정이 무엇을 정리하는지 확인합니다.
3. 조정이 필요하면 `normal/config.yml`을 편집한 뒤 `/eclean config validate`, `/eclean reload`를 차례로 실행합니다.
4. 다시 `/eclean clean --preview`로 정리 범위를 확인합니다. 문제가 없을 때만 자동 정리를 실행하도록 합니다.

> **참고:** 기본 설정은 일정에 따라 드롭 아이템을 정리합니다. 쓰레기통은 기본으로 켜져 있으며, 아이템은 먼저 쓰레기통에 들어가 600초 동안 보관됩니다. 서버를 재시작하면 쓰레기통 내용은 유지되지 않습니다. 자세한 내용은 [설정 안내](Configuration.md)를 참고하세요.

## 자주 쓰는 명령어

| 명령어 | 기능 | 사용 시점 |
| --- | --- | --- |
| `/eclean clean --preview` | 정리 범위를 미리 보고 엔티티를 삭제하지 않음 | 규칙을 바꾼 뒤, 적용 전 |
| `/eclean clean` | 지금 즉시 정리 한 번 실행 | 규칙을 확인한 뒤 |
| `/eclean reload` | 설정과 언어 다시 불러오기 | 설정을 바꾼 뒤 |
| `/eclean trash` | 공유 쓰레기통 열기 | 플레이어가 아이템을 되찾아야 할 때 |
| `/eclean history` | 최근 정리 기록 보기 | 정리 결과를 확인할 때 |
| `/eclean config effective` | 현재 적용 중인 규칙과 출처 보기 | 규칙이 예상대로 동작하지 않을 때 |

전체 명령어, 인자와 메뉴 조작은 [명령어와 메뉴](Commands.md)를 바로 확인하세요.
