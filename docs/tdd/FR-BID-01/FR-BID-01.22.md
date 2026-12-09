# FR-BID-01.22 안 읽은 수 응답에 「새 댓글」 수
이슈 #1190 · PR #1203 · 수용 기준 [BID.md 「FR-BID-01.22」](../../requirements/BID.md) · 커밋 Red 36d1bafa / Green 70add9d3 · 케이스 표 승인 뒤 끝까지 이어서 (01.23과 함께)

## 빈틈 질문 (케이스 표 전, 2026-12-09)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 따로 물을 빈틈 | - | 없음 | 셀 종류(`COMMENT_NEW`)·읽음 기준(`read_at` NULL)·남의 알림·읽음 뒤 감소·401이 수용 기준 1~5번에 이미 있다 |
| 쿼리 모양 (작은 선택, 정한 것) | A `countUnread` 옆에 종류 하나를 세는 쿼리 / B 한 쿼리로 두 수 / C 목록을 받아 서비스에서 셈 | A | 기존 쿼리·테스트를 건드리지 않는다. 두 번 세도 회원 한 명의 알림이라 가볍다 |

## 테스트 케이스 표 (2026-12-09 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) | 위치 |
|---|---|---|---|---|---|
| 1 | 정상 | 내 알림: 안 읽은 `COMMENT_NEW` 2 · 읽은 `COMMENT_NEW` 1 · 안 읽은 `WATCH_DEADLINE` 3 | 안 읽은 수 조회 | `unreadCount` 5, `commentUnreadCount` 2 | 매퍼 (H2) |
| 2 | 경계 | 알림 없음 / 모두 읽음 | 같음 | 둘 다 0 | 매퍼 |
| 3 | 예외 (권한) | 남의 안 읽은 `COMMENT_NEW` 2 | 같음 | 내 `commentUnreadCount` 0 | 매퍼 |
| 4 | 정상 | 안 읽은 `COMMENT_NEW` 2 → 한 건 읽음 → 모두 읽음 | 그때마다 조회 | 1 → 0 | 서비스 (H2) |
| 5 | 정상 (연결) | 로그인 회원 | `GET /api/notifications/unread-count` | `data`에 `unreadCount`·`commentUnreadCount` 둘 다 숫자. 401은 기존 테스트 그대로 | 컨트롤러 |

## 결과 (2026-12-09)
- 테스트: 새 5개 (매퍼 3 · 서비스 1 · 컨트롤러 1). Red에서 3개 실패(새 댓글 수 0), 기대 0인 2·3은 껍데기로 통과(Green 뒤 회귀 방지). 기존 테스트 변경 없음. 백엔드 전체 3,364 통과 · `spotlessCheck` 통과.
- 구현: `countUnreadByType`(`member_id`·`read_at IS NULL`·`type`)을 `COMMENT_NEW`로 불러 둘째 값을 채움. 컨트롤러에 원래 Swagger 예시가 없어 DTO 칸으로 스키마가 바뀌고, 07 「안 읽은 수」 설명·예시에 한 줄.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0. 리팩터링 제안(`"COMMENT_NEW"` 문자열을 상수로)은 적용 안 함 — 같은 클래스의 묶음 목록도 문자열이라 맞춰 둠.
