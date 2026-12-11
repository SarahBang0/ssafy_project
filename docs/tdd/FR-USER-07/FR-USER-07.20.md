# FR-USER-07.20 알림 종류 MEMBER_JOINED

이슈 #1451 · PR #1464 · 수용 기준 [USER.md 「FR-USER-07.20」](../../requirements/USER.md) · 커밋 Red a974a04e / Green 8b7d053e

## 빈틈 질문

- 묶음·끌 수 있나 → `COMMUNITY`, 끌 수 있음 (정한 것 4번, 예진 확인 #1447).
- `title` → 새 회원의 지금 이름, INACTIVE면 `NULL` (정한 것 6번, 지은 12/11).
- 순서 → enum 맨 뒤에 둔다. 설정 목록 순서도 enum 순서 그대로 8번째 (작은 선택, AGENCY_NEW 때와 같은 방식).
- 7종을 못 박은 기존 테스트(`NotificationTypeTest` 묶음 목록, `NotificationSettingServiceTest` 7개)는 요구사항이 바뀐 것이라 Red에서 8종으로 고친다 (FOLLOW-03.6 Red `6aa7bb4f`와 같은 방식).
- 「커뮤니티 안 읽은 수」가 무엇인가 → 서버엔 그런 칸이 없고 `commentUnreadCount`는 「새 댓글」만 센다(홈 「새 댓글 n」). 대안: 전체 수에만 셈 / 새 댓글 수에도 셈 / 새 칸 → **전체 수에만 셈** (12/11 지은, 홈 숫자가 정확하고 응답 모양 그대로). 수용 기준 4번 문구를 고침.
- 기존 `NotificationSettingServiceTest`는 7개를 못 박은 곳이 세 군데라 셋 다 8개로 고침.
- 사용자가 「07.19~07.21 연속, 단계 승인 없이, 마지막에 PR만 승인」을 골라(12/11) 케이스 표는 기록에 남기고 마지막에 함께 보인다.

## 테스트 케이스 표 (2026-12-11, 마지막에 함께 승인)

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | `NotificationType` 값 | 8개, 마지막 `MEMBER_JOINED`, 묶음 `COMMUNITY` (기존 테스트 8종으로 고침) | 1 |
| 2 | 정상 | H2에 `MEMBER_JOINED`로 `notification`·`notification_mute` 행 넣기 | 둘 다 성공 | 1 |
| 3 | 정상 | 끈 것 없는 회원의 설정 조회 | 8개, 마지막 `MEMBER_JOINED` 켜짐 (기존 테스트 8개로 고침) | 2 |
| 4 | 정상 | `PUT …/settings/MEMBER_JOINED` 끄기 → 켜기 | 200, 설정 조회에서 그 줄만 false → 다시 true | 2 |
| 5 | 정상 | `MEMBER_JOINED` 알림, `link_id` = ACTIVE 회원 id | 목록 `title` = 그 회원 이름 | 3 |
| 6 | 경계 | `link_id` 회원이 INACTIVE | `title` `null` | 3 |
| 7 | 경계 | `link_id`와 같은 값의 공고번호가 `bid_notice`에 있음 | `title`은 회원 이름 (공고명 아님) | 3 |
| 8 | 정상 | `MEMBER_JOINED` 1건 + 공고 알림 1건, `group=COMMUNITY` 목록·안 읽은 수 | 목록에 `MEMBER_JOINED`만, `unreadCount` 2, `commentUnreadCount` 0 | 4 |

저장·설정 바꾸기가 있어 경계까지 둔다 (D-70). 새 테스트 6개 + 기존 파일 2개(테스트 4개) 고침.

## 결과

새 테스트 6개 + 기존 7종 기대 고침 5곳(Red 4곳 + 리뷰 뒤 `NotificationSettingControllerTest` 1곳, 지은 승인 `06fda114`) · 리뷰 반려 1회(그 테스트와 ERD·07 명세 「7개」 3곳 → `b598fa28`) 뒤 ✅ 승인 · 전체 3816 통과 · 리팩터링 제안 없음 · 수용 기준 4번 문구 바로잡음(`8ccdfd0b`) · 범위 밖 없음 · 배포 때 서버 DB에 ALTER 4문장 (runbook 배포.md)
