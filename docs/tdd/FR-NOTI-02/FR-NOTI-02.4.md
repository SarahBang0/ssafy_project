# FR-NOTI-02.4 모두 읽음

이슈 #857 · PR #869 (02.3 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-02.4」](../../requirements/NOTI.md) · 커밋 Red `c1363ad1` / Green `0d925507` · `--fast`

## 빈틈 질문

- 새로 물을 빈틈 없음. 지은 님이 「NOTI-02 세부를 모두 빠른 모드로 돌리고 마지막에 PR 한 번에 승인」으로 정해 케이스 표는 따로 승인받지 않았다 (12/07).
- 정한 것(작은 선택): `PATCH /api/notifications/read-all`, `data: { updatedCount }`. 02.3의 `NotificationReadService`에 더한다. `updatedCount`는 `WHERE … read_at IS NULL`인 UPDATE의 행 수라 Connector/J 기본(찾은 행 수)과 바뀐 행 수가 같다. Access 없음 401은 회귀 보호.

## 테스트 케이스 표

고정 시계 2026-12-07 10:00 KST.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 내 안 읽음 3, 12/06 09:00에 읽은 1 | 모두 읽음 | `updatedCount` 3, 셋 `read_at` = 시계, 읽은 1은 12/06 09:00 그대로 | 1 |
| 2 | 경계 | 안 읽은 내 알림 없음 | 모두 읽음 | `updatedCount` 0 | 1 |
| 3 | 정상 | 같은 회사 다른 회원의 안 읽음 2 | 내가 모두 읽음 | 남의 것 `read_at` NULL 그대로 | 2 |
| 4 | 정상 | 내 안 읽음 3 | 모두 읽음 뒤 안 읽은 수 | 0 | 2 |
| 5 | 정상 | 내 안 읽음 1 | `PATCH /read-all` (컨트롤러) | 200 `data.updatedCount` 1 (`{id}`로 해석돼 400이 되지 않음) | 3 |
| 6 | 예외 | Access 없음 (회귀 보호) / 탈퇴 회원 | 모두 읽음 | 401 `UNAUTHORIZED` | 2 |

## 결과

- 테스트 7개 추가 (서비스 H2 5·컨트롤러 2, 그중 Access 없음 401은 회귀 보호), 전체 2651개 통과. 리뷰 ✅, 반려 0회, 리팩터링 제안 없음.
- 탈퇴 확인과 KST 시각 만들기를 `checkActiveAndNow`로 묶어 02.3과 함께 쓴다 (02.3 테스트 그대로 통과).
- Green 중 매퍼 XML 편집에서 공백 하나가 빠져 앱이 안 떴다가 되돌림 (리뷰가 `existsByIdAndMember`가 원래대로인지 확인).
- 범위 밖: 없음.
