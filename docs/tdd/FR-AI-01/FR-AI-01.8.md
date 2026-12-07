# FR-AI-01.8 작업자

이슈 #783 · PR (미정) (01.7 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.8」](../../requirements/AI.md) · 결정 D-89 · 커밋 Red `ef73beb3` / Green `b9a6e43f` · `--fast`

## 빈틈 질문

- 작업자 구조: A. 스레드 3개 + 빈 자리만큼 가져오기 / B. 1초마다 3개 차례로 / C. Spring `@Async` 풀 설정만 → **A** (지은). 「동시에 3개」를 지키고, 자리를 `finally`에서 돌려줘 새는지 테스트할 수 있다. 정한 것 51번.
- `answer_json`: A. AI 답 4칸 그대로 / B. answer·citations만 / C. 화면 응답 전체 → **A** (지은). 01.6 `AiAnswer`와 같고 `docNotice`는 AI 서버만 안다. 정한 것 52번.
- `DONE` 직전 대상이 없음: A. `FAILED` `TARGET_NOT_FOUND` / B. `DONE`에 기준 시각 null / C. 명세에 없음으로 둠 → **A** (지은). 기준 시각 없는 답을 보여 주지 않는다. 정한 것 53번.
- 정한 것(작은 선택): 설정 `ai.worker.enabled`(운영 켬, 테스트 설정 끔), 공고는 최신 차수 `bid_notice`의 `collected_at`·`status`, 사전규격은 `pre_spec.collected_at`, 1초는 앞 돌기가 끝난 뒤부터.

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

고정 시계 2026-12-07 10:00 KST. 「한 번 돌기」를 직접 부르고 가짜 `AiClient`를 쓴다.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 공고 질문 PENDING 1개, 최신 차수 ACTIVE, 가짜가 답 4칸 | 한 번 돌기 후 끝까지 | DONE, `answer_json` 4칸, `started_at`·`finished_at` 10:00, `collected_at` 최신 차수 값, `canceled` false, `error_code` NULL | 2, 3, 정한 것 52 |
| 2 | 정상 | 차수 000 ACTIVE, 001 CANCELED | 〃 | `canceled` true, `collected_at` 001 값 | 3 |
| 3 | 정상 | 사전규격 질문 | 〃 | DONE, `collected_at` pre_spec 값, `canceled` NULL | 3 |
| 4 | 예외 | 가짜가 `AiCallException` AI_TIMEOUT / AI_UNAVAILABLE / AI_FAILED / TARGET_NOT_FOUND | 〃 | FAILED, `error_code` 그 코드, `finished_at` 10:00, `answer_json`·`collected_at`·`canceled` NULL | 2 |
| 5 | 예외 | 가짜가 `RuntimeException` | 〃 | FAILED `AI_FAILED` | 2 |
| 6 | 경계 | 가짜는 답했으나 그 사이 대상 행 삭제 | 〃 | FAILED `TARGET_NOT_FOUND`, `answer_json` NULL | 정한 것 53 |
| 7 | 경계 | PENDING 5개 (created_at 다름, 둘은 같은 시각·id 역순), 가짜 멈춤 | 한 번 돌기 | `created_at, id` 순 앞 3개만 RUNNING(+`started_at`), 2개 PENDING, 가짜 호출 3번 | 1 |
| 8 | 경계 | 7 상태에서 멈춘 3개를 실패·시간 초과·성공으로 풂 | 끝난 뒤 한 번 더 돌기 | FAILED·FAILED·DONE, 남은 2개가 RUNNING으로 처리됨 (자리 3개 돌아옴) | 4, 5 |
| 9 | 경계 | 같은 질문을 두 번 가져가려 함 | 매퍼 PENDING→RUNNING 두 번 | 1행 / 0행, 0행이면 가짜 안 부름 (호출 1번) | 1-1 |

1초 주기·`ai.worker.enabled`는 설정이라 리뷰에서 본다.

## 결과

- 테스트 20개 추가 (`AiQuestionWorkerTest`), 전체 2537개 통과. 리뷰 ✅, 반려 0회. 리팩터링 제안 1(TimeUnit import·동시 수 3을 상수 하나로) 적용, 2(중첩 Job 클래스 정리)는 안 함.
- 자리는 `Semaphore(3)`, 저장은 `status='RUNNING'`일 때만 (01.12 복구와 안 부딪힘). 작업자는 `ai.worker.enabled: true`일 때만 켜짐 (테스트 설정 false).
- 범위 밖: 일꾼 풀 거절 시 질문이 RUNNING에 남음 → backlog.
