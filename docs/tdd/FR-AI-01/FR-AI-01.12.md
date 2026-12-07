# FR-AI-01.12 켤 때 복구

이슈 #784 · PR (미정) (01.8 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.12」](../../requirements/AI.md) · 결정 D-89 · 커밋 Red `641519b3` / Green `3e8aa528` · `--fast`

## 빈틈 질문

- 복구를 작업자보다 먼저 끝내는 방법: A. 작업자 빈을 만들 때 복구 먼저 / B. 작업자에 「준비 끝」 스위치 + ApplicationRunner / C. SmartLifecycle 단계 → **A** (지은). 빈 만들기는 예약 작업 시작보다 항상 앞이라 순서가 저절로 지켜지고 코드가 가장 짧다. 정한 것 54번.
- 정한 것(작은 선택): 켜진 시각 = 주입 시계 현재 시각을 초 단위로 자름(01.7 `created_at`과 같은 기준), 복구는 `UPDATE … WHERE status IN ('PENDING','RUNNING') AND created_at < 켜진 시각` 한 번, 로그에는 바꾼 수만.

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

켜진 시각 = 고정 시계 2026-12-07 10:00:00 KST.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 경계 | PENDING·RUNNING, `created_at` 09:59:59 | 복구 | 둘 다 FAILED `SERVER_RESTARTED`, `finished_at` 10:00:00, 반환 2 | 1, 5 |
| 2 | 경계 | PENDING 둘, `created_at` 10:00:00·10:00:01 | 복구 | 둘 다 PENDING 그대로, `error_code`·`finished_at` NULL | 2, 5 |
| 3 | 경계 | 앞선 시각의 DONE·FAILED(`AI_TIMEOUT`) | 복구 | 상태·코드·`finished_at`·`answer_json` 그대로 | 1 |
| 4 | 정상 | 작업자 설정에 가짜 복구 | 작업자 빈 만들기 | 복구가 먼저 한 번 불리고 그 뒤 작업자가 만들어짐 | 3, 정한 것 54 |
| 5 | 예외 | 가짜 복구가 예외 | 작업자 빈 만들기 | 예외가 밖으로 안 나오고 작업자가 만들어짐 | 4 |

예약 작업이 빈 생성 뒤 시작하는 것은 Spring 동작이라 리뷰에서 본다.

## 결과

- 테스트 5개 추가 (`AiQuestionRecoveryTest` 3·`AiQuestionWorkerConfigRecoveryTest` 2), 전체 2542개 통과. 리뷰 ✅, 반려 0회, 리팩터링 제안 없음.
- 운영 순서: 빈 팩터리에서 복구 → 작업자 생성, `@Scheduled`는 모든 싱글톤 생성 뒤 시작 (리뷰에서 확인).
- 범위 밖: 없음.
