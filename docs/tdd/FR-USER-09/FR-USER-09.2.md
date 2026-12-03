# FR-USER-09.2 탈퇴 창용 날짜 조회
이슈 #538 · PR #562 (#552 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-09.2」](../../requirements/USER.md) · 결정 [D-78](../../decisions/D-78-탈퇴-30일-뒤-지우는-것과-날짜.md) · 커밋 Red a74c15ba / Green 948f3cd9 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
새로 물을 것은 없었다 (D-78, USER.md FR-USER-09 「정한 것」 1·10번). 지휘자가 정하고 알린 것: 윤년은 같은 계산을 쓰는 09.1이 봤으므로 다시 테스트하지 않는다 (D-70).

## 테스트 케이스 표 (2026-12-03 승인)
API를 실제로 부르고(H2) 시계를 고정한다. 김철수 ACTIVE, 박탈퇴 INACTIVE.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 경계 | 시계 2026-12-03 23:59:59 · 2026-12-04 00:00:00 KST | 김철수가 `GET /api/members/me/rejoin-date` | 200, `data`는 `{ rejoinableOn }` 하나. `2027-01-02` · `2027-01-03`. 김철수는 ACTIVE 그대로, `withdrawn_on` NULL |
| 2 | 예외 | 유효한 Access, 회원이 INACTIVE · 없음 | 조회 | 401 `UNAUTHORIZED` |
| 3 | 예외 (회귀 보호) | Access 없음 | 조회 | 401 `UNAUTHORIZED` |

## 결과
새 테스트 5/5 통과 (케이스 3은 처음부터 통과, 회귀 보호) · 전체 1,640 · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음 · 시간: test-writer 1분 24초, implementer 1분, reviewer 2분 57초
