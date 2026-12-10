# FR-NOTI-04.3 내 알림 설정 보기

이슈 #1254 · PR (미정) (#1273 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-04.3」](../../requirements/NOTI.md) · 커밋 Red (미정) / Green (미정)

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

(미정)
