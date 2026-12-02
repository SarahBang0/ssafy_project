# FR-DATA-09.6 초기 적재 + 실행 방법
이슈 #328 · PR (미정, #327 09.5 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-09.6」](../../requirements/DATA.md) · 커밋 케이스 표 160bb41 / Red 0499e13 / Green 05840e8 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 전용 플래그 이름 (정한 것 7번) | A `collect.initial-load.prespec.enabled` / B `collect.prespec.initial-load.enabled` / C 공고 플래그 하나로 둘 다 | A (지은) | 정한 것 7번 예시, 공고 플래그 바로 아래에 묶여 보임. C는 전용 플래그 결정과 어긋남 |
| 결과 타입 | A 09.5 `PreSpecIngestResult` 재사용 / B 새 타입 | A | 지휘자 결정. 구간 서비스 결과를 더한 것이라 같은 모양 |
| 클래스 | A 공고와 같은 모양 `prespec/service/InitialPreSpecLoader`·`prespec/scheduler/InitialPreSpecLoadRunner` / B 09.5 한 회차에 합침 | A | 지휘자 결정. 정한 것 5번 (공고 옆 전용 클래스) |
| 더미 데이터에 PRE_SPEC SUCCESS가 있으면 (확인 필요) | 코드 확인 | 건너뜀 (INFO) | `db/dummy-data.sql` 571행에 PRE_SPEC SUCCESS 행이 있음. 수용 기준대로라 바꿀 것 없음 |

## 테스트 케이스 표 (2026-12-02 승인, `@SpringBootTest` H2, 가짜 사전규격 Client(샘플 `prespec/…__20260907-day.json` 10건), 고정 시계 12-02 14:00 KST)
3구간 = `202609021400`~`202610021400` · `202610021400`~`202611021400` · `202611021400`~`202612021400`
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | PRE_SPEC 이력 없음 | 초기 적재 `load()` | Client 3번(위 3구간, 오래된 순), `pre_spec` 10행, PRE_SPEC·SUCCESS 1행(시작 09-02 14:00, 끝 12-02 14:00, `started_at` 12-02 14:00) |
| 2 | 정상 | 1번 직후 (같은 시계) | 09.5 한 회차 `runOnce()` | 구간 `202611251400`~`202612021400` (지금 − 7일) |
| 3 | 정상 | 구간 서비스가 (1·2·0), (1·0·0), (1·3·1) | `load()` | 결과 (3·5·1), 0건 구간이 있어도 SUCCESS 1행 |
| 4 | 예외 | 두 번째 구간에서 Client `G2bCallException` | `load()` | 같은 예외, Client 2번만(세 번째 안 부름), SUCCESS 없음, 첫 구간 10행 남음, ERROR 로그에 `202610021400~202611021400` |
| 5 | 예외 | 4번 뒤 Client 정상 | `load()` 다시 | 첫 구간부터 3번, `pre_spec` 10행(늘지 않음), SUCCESS 1행 |
| 6 | 경계 | PRE_SPEC SUCCESS 있음 | `load()` | Client 안 부름, `collect_log` 그대로, INFO, 결과 (0·0·0) |
| 7 | 경계 | BID SUCCESS·PRE_SPEC FAILED·PRE_SPEC RUNNING만 | `load()` | 이력 없음으로 3구간 적재, PRE_SPEC SUCCESS 1행, BID 행 그대로 |
| 8 | 경계 | 첫 구간 받는 동안 시계가 15:00으로 흐름 | `load()` | 구간은 한 번만 계산, `started_at`·끝은 14:00 |
| 9 | 정상 | 플래그 없음 / `false` / `application.yml` | 앱 컨텍스트 | 러너 빈 없음, `application.yml`에 이 플래그가 `true` 아님 |
| 10 | 정상 | 플래그 켬 / 켰는데 적재 예외 / 두 플래그 다 켰는데 공고 초기 적재 예외 / 기본 설정 | 앱 시작 | 적재 정확히 한 번 / 앱 뜨고 ERROR 한 줄(예외 메시지만) / 사전규격 적재 한 번 불림(정한 것 12번) / 러너 없음·안 부름 |

9번과 10번 「기본 설정」은 껍데기에 `@ConditionalOnProperty`만 있어도 처음부터 통과한다 (설정이 껍데기에 있어서, 회귀 보호 아님).

## 결과
테스트 15/15 통과 (케이스 10개, 케이스 9·10을 여러 테스트로 나눔, 전체 백엔드 1114) · 리뷰 ✅ 반려 0 · Red 뒤 테스트 변경 없음 · Red 때 처음부터 통과 4개(러너 빈 없음 2·`application.yml` 플래그·기본 설정, 껍데기에 설정이 있어서, 회귀 보호 아님) · 리팩터링 제안 1건(적재 ERROR 스택 + 러너 ERROR 한 줄로 같은 예외가 두 번 기록, 공고와 같고 수용 기준대로라 적용 안 함) · 범위 밖: 공고 초기 적재·러너와 같은 모양 → 09.5 backlog 줄에 묶음
