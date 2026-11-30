# FR-DATA-03.3 실행 방법: 설정을 켜면 앱 시작 때 한 번
이슈 #117 · PR #155 (#147 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-03.3」](../../requirements/DATA.md) · 커밋 수용 기준 ffa5c47 / Red f8bd67e / Green a267169 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 기준 브랜치 | A #147(03.2) 위에 쌓기 / B #147 머지 뒤 develop | A | `InitialBidLoader`가 필요, 12/1 일정 (D-48 쌓기) |
| 플래그 이름 | A `collect.initial-load.enabled` / B `collect.initial.enabled` / C `initial-load.enabled` | A | 01.6 `collect.schedule.enabled`와 같은 묶음, 배포 환경변수 `COLLECT_INITIALLOAD_ENABLED` |
| 켜고 끄기 | A 꺼지면 빈 없음(`@ConditionalOnProperty`) / B 빈은 항상, 안에서 if / C `@Profile` | A | 01.6과 같은 방식, C는 「한 번만 켜기」에 안 맞음 |
| 코드 자리 | A `bid/scheduler/InitialLoadRunner` / B `bid/runner` / C `bid/config` | A | 실행 시점을 맡는 클래스를 01.6 스케줄러와 한곳에 |
| (정한 것) 실패 로그 | ERROR 한 줄, 예외 메시지만 (스택은 03.2가 남김) | — | 01.6 리뷰(#143 1번)와 같은 기준 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 플래그 설정 없음 | 컨텍스트 시작 | `InitialLoadRunner` 빈 없음 |
| 2 | 경계 | `collect.initial-load.enabled=false` | 컨텍스트 시작 | 빈 없음 |
| 3 | 정상 | `=true`, 가짜 `InitialBidLoader` | 앱 시작 (`@SpringBootTest`) | `load()` 정확히 1번 |
| 4 | 예외 | `=true`, 가짜 `load()`가 예외 | 앱 시작 | 앱 시작 성공, `load()` 1번, 출력에 ERROR |
| 5 | 경계 | 테스트 기본 설정 | 앱 시작 | 빈 없음, `load()` 안 부름 |
| 6 | 경계 | 개발 기본 설정 (`src/main/resources/application.yml`) | 파일 읽기 | 플래그가 `true`가 아님 |

## 결과
테스트 6/6 통과 (전체 247) · 리뷰 ✅ 반려 0 · Red에서 1·2·5·6(「꺼져 있으면 아무것도 안 함」)은 껍데기의 `@ConditionalOnProperty` 때문에 처음부터 통과 (지은 확인, 01.6과 같음) · 리팩터링 제안 2건 적용 안 함: `RuntimeException`만 잡기·`e.toString()` (리뷰어도 바꿀 필요 없다고 봄, 01.6 #143 리뷰와 같은 로그 방식) · 범위 밖 없음
리뷰 반영 (#155 예진 11/30 승인): WBS 5.1.1 `진행 12/13` → `완료 11/30` · OPS-01 플래그 체크리스트를 backlog에 · develop 받음 (01.6 스케줄러 포함 전체 테스트 다시 확인).
