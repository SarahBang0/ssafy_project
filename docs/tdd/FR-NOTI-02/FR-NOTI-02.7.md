# FR-NOTI-02.7 내 알림 목록에 종류 묶음 거르기 `group`

이슈 #1014 · PR (미정, 요구사항 브랜치 docs/req-review-noti-server 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-02.7」](../../requirements/NOTI.md) · Red `59ef579c` / Green `5330b192` · REVIEW-01.9·NOTI-02.7 케이스 표를 한 번에 승인

## 빈틈 질문 (2026-12-08 `/req` 때 함께 정함)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 거르기 모양 | `group=BID\|COMMUNITY` / `types=종류 여러 개` / 탭별 새 주소 | `group` | 화면 탭과 1:1, 새 종류가 생겨도 화면 요청은 그대로 |
| 잘못된 값 | 400 대문자만 / 대소문자 무시 / 무시하고 전체 | 400 `INVALID_INPUT`, 대문자만 | 다른 목록 API의 값 규칙과 같고 오타를 바로 알 수 있음 |
| (analyst 점검) 여러 번·쉼표·공백 붙은 값 | 400 / 첫 값 / 무시 | 400 | 같은 규칙 |

## 테스트 케이스 표 (2026-12-08 승인)

회원 A 알림 7개(공고 묶음 5종류 1개씩, `COMMENT_NEW` 2개), 회원 B 알림 1개(`COMMENT_NEW`).

| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 위 | A가 `group=BID` | 공고 5종류만 최신순, `totalCount` 5 |
| 2 | 정상 | 위 | A가 `group=COMMUNITY` | A의 `COMMENT_NEW` 2개만(B 것 없음), `totalCount` 2 |
| 3 | 경계 | 위 | A가 `group=BID&page=3&size=2` | 1건, `totalCount` 5 |
| 4 | 경계 | 위 | A가 `group` 없이 | 7건 전체 (회귀 보호) |
| 5 | 예외 | – | `group=foo` · `group=` · `group=bid` · `group=%20BID` · `group=BID&group=COMMUNITY` · `group=BID,COMMUNITY` | 각각 400 `INVALID_INPUT` (값마다 하나, 6개) |

## 결과
새 테스트 10개(실패 9·회귀 보호 1), 백엔드 전체 3,005 통과 / 실패 0 · 리뷰 ✅ 승인, 반려 0번 · 리팩터링 제안 적용 안 함(`group` 없는 서비스 메서드는 기존 `NotificationQueryServiceTest`가 써서 남김, 묶음 표가 DB 제약·07과 따로 있는 것은 수용 기준에 「둘 다 고친다」로 적음) · 범위 밖 없음 · 막힌 것 없음 · MySQL은 코드로만 확인 (`IN` + MyBatis 바인딩)
