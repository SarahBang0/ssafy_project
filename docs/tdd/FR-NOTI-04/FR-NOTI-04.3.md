# FR-NOTI-04.3 내 알림 설정 보기

이슈 #1254 · PR (미정) (#1273 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-04.3」](../../requirements/NOTI.md) · 커밋 Red 1aa0a0e2 / Green 0235cea2

## 빈틈 질문

- API 모양 → 대안: GET 목록 + 종류 하나씩 PUT / GET + 전체 PUT / 끈 종류 목록만. **GET 목록 + 하나씩 PUT** (요구사항 정한 것 6번, 2026-12-10 지은).
- 종류 목록의 원본 → 정한 것 1번: 서버 enum 한 곳, 02.7 묶음 표와 설정 응답이 거기서 읽는다. enum 이름·위치 `com.ssafy.bidalarm.notification.NotificationType`, 값마다 알림함 묶음(BID·COMMUNITY) (작은 선택, FOLLOW-03 세션에 알림).
- 응답 DTO → `NotificationSettingsResponse(items)` · `NotificationSettingItem(type, enabled)` (작은 선택).

## 테스트 케이스 표 (2026-12-10 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 끈 것 없음 → GET | 6개 모두 `enabled: true`, 순서 `PRE_SPEC_BID_OPENED`·`WATCH_DEADLINE`·`WATCH_CHANGED`·`WATCH_CANCELED`·`COMMENT_NEW`·`MATCH_NEW` | 1 |
| 2 | 정상 | `MATCH_NEW` 끈 행 | 그 줄만 `false` | 2 |
| 3 | 경계 | 다른 회원만 `COMMENT_NEW`를 끔 | 내 것 6개 모두 `true` | 2 |
| 4 | 회귀 보호 | Access 없음 (보안 설정이 먼저 막음) | 401 `UNAUTHORIZED` | 3 |
| 5 | 예외 | 탈퇴 회원 | 401 | 3 |
| 6 | 정상 | `NotificationType` 6개의 묶음 | `COMMENT_NEW`만 `COMMUNITY`, 나머지 `BID` | 정한 것 1 |
| 7 | 회귀 보호 | 묶음 표를 enum에서 읽게 바꾼 뒤 `group=BID`·`COMMUNITY` | 기존 02.7 테스트(`NotificationGroupFilterTest` 등) 그대로 통과 | 정한 것 1 |

## 결과

테스트 7개 추가(4번은 Red에서 처음부터 통과해 회귀 보호로 표시, 7번은 기존 02.7 테스트), 알림 쪽 132 통과 · 전체는 PR CI (PC 메모리 부족) · 리뷰 ✅ (반려 0) · 리팩터링 제안 없음 (묶음 표 `Map.copyOf`는 선택이라 안 함) · 범위 밖 없음 · enum 값은 schema CHECK 두 곳과 글자·순서 같음 (리뷰 확인)
