# FR-DATA-09.5 한 회차 실행 + 2시간마다
이슈 #327 · PR (미정) · 수용 기준 [DATA.md 「FR-DATA-09.5」](../../requirements/DATA.md) · 커밋 케이스 표 60b70be / Red 30039d3 / Green 5204ecb · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
수용 기준이 공고 01.5·01.6과 같은 모양이고 구간 규칙은 정한 것 4번에 다 있어, 사람에게 물을 빈틈은 없었다. 아래는 지휘자가 정하고 케이스 표와 함께 승인받은 것.
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 결과 타입 | A 새 `PreSpecIngestResult` / B 공고 `IngestResult` 재사용 | A | 09.4와 같음 (정한 것 5번) |
| 7일 보정 위치 | A 한 회차 안에서 공고 계산기 결과의 시작만 바꿈 / B 새 계산기 클래스 / C 공고 계산기 고침 | A | 정한 것 4번 「결과에 덧붙임」, 공고 코드 안 고침 |
| 빈 구간(시작 ≥ 끝) | A 공고처럼 INFO 후 건너뜀 / B 7일 보정으로 그래도 받음 | A | 정한 것 4번 「이력 없음·빈 구간 판정」은 공고 계산기를 따름 |
| 빈(bean) | A 새 `prespec/config/PreSpecCollectConfig`에서 정제기·받기 서비스 빈 / B 클래스에 `@Service` | A | 공고 `BidCollectConfig`와 같은 방식 |

## 테스트 케이스 표 (2026-12-02 승인, `@SpringBootTest` H2, 가짜 사전규격 Client(샘플 `prespec/…__20260907-day.json` 10건), 고정 시계 12-02 14:00 KST)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | PRE_SPEC SUCCESS 끝 12-02 12:00 | `runOnce` | Client가 `202611251400`~`202612021400`, `pre_spec` 10행, `collect_log` PRE_SPEC·SUCCESS 1행(구간·`started_at` 14:00, 건수 0, `finished_at`·`error_*` NULL) |
| 2 | 경계 | 끝 11-20 10:00 | `runOnce` | Client가 `202611200930`~`202612021400` (끝 − 30분이 더 이름) |
| 3 | 경계 | 끝 10-01 10:00 | `runOnce` 3번 (시계 그대로) | ① `202610010930`~`202611010930`, SUCCESS 끝 11-01 09:30 → ② `202611010900`~`202612020900` → ③ `202611251400`~`202612021400` |
| 4 | 경계 | PRE_SPEC SUCCESS 끝 12-02 12:00 + 더 늦은 BID SUCCESS·PRE_SPEC FAILED·PRE_SPEC RUNNING 행 | `runOnce` | 1번과 같은 구간 (PRE_SPEC SUCCESS만 읽음) |
| 5 | 경계 | 같은 구간 | `runOnce` 2번 | `pre_spec` 행 수 같음 (10) |
| 6 | 경계 | 시계 UTC 12-02 05:00Z | `runOnce` | 1번과 같은 구간 |
| 7 | 예외 | PRE_SPEC 이력 없음, BID SUCCESS만 | `runOnce` | Client 안 부름, `collect_log` 행 수 그대로, WARN |
| 8 | 예외 | Client가 `G2bCallException` | `runOnce` | 같은 예외, PRE_SPEC SUCCESS 없음, ERROR에 구간. 다시 `runOnce`하면 같은 구간으로 Client 호출 |
| 9 | 정상 | 구간 서비스에 구간 직접 | `ingest(range)` | 결과 호출 1·저장 10·건너뜀 0 |
| 10 | 경계 | 스케줄러 | 설정·다음 실행 시각·실행 | cron `0 0 0/2 * * *`·zone `Asia/Seoul`, 13:05 → 14:00, 23:30 → 다음 날 00:00, `collect.schedule.enabled` 없거나 false면 빈 없음, 회차 예외는 WARN 한 줄로 삼킴, 공고 스케줄러 회차가 예외여도 사전규격 회차는 불림 |

## 결과
테스트 18/18 통과 (케이스 10개, 스케줄러 케이스 10을 9개로 나눔, 전체 백엔드 1099) · 리뷰 ✅ 반려 0 · Red 뒤 테스트 변경 없음 · Red 때 처음부터 통과 6개(스케줄러 cron/zone·다음 실행 시각 2·플래그 3, 껍데기에 설정 값이 있어서, 회귀 보호 아님) · 리팩터링 제안 3건 적용 안 함(공고 회차와 공통화·상수 중복 → backlog, 매퍼 XML CRLF → 지휘자가 LF로 맞춤) · 범위 밖 1줄 backlog · 막힌 것: Red 확인 중 Mockito self-attach로 테스트가 네 번 멈춤 → [#377](https://github.com/SarahBang0/ssafy_project/pull/377) (테스트 JVM에 Mockito 에이전트)을 이 브랜치에 받아 해결
