# FR-FOLLOW-03.6 알림 종류 `AGENCY_NEW`
이슈 #1264 · PR #1319 (NOTI-04.4 #1275가 머지돼 develop에서 시작) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.6」](../../requirements/FOLLOW.md) · 커밋 Red 6aa7bb4f / Green 2df03dd7 · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다.

작은 선택: NOTI-04.3이 만든 `NotificationType` enum 끝에 `AGENCY_NEW("BID")`. 알림함 묶음 표는 04.3이 enum에서 읽게 바꿔 따로 고칠 것이 없다. 이 세부는 03.1~03.5와 상관없어 최신 develop(NOTI-04.1~04.4 머지됨)에서 한다 (03.7이 둘을 합친다).

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | enum 값 목록 | 7개, 마지막이 `AGENCY_NEW`, 묶음 `BID` (`NotificationTypeTest` 기대값 6→7) | 1 |
| 2 | 정상 | enum의 모든 값을 `notification`·`notification_mute`에 넣기 (H2) | 7개 모두 들어감, 모르는 종류(`FOO`)는 CHECK 예외 | 2 |
| 3 | 정상 | 알림 설정 보기 (끈 것 없음) | 7개 모두 `enabled: true`, enum 순서 (`NotificationSettingServiceTest`·`ControllerTest` 기대값 6→7) | 3 |
| 4 | 정상 | `PUT /api/notifications/settings/AGENCY_NEW {"enabled":false}` 뒤 설정 보기 | 200, `AGENCY_NEW`만 `false` | 3 |
| 5 | 정상 | `AGENCY_NEW`를 끈 회원에게 `AGENCY_NEW` 저장 | 만든 건수 0 | 3 |
| 6 | 정상 | 회원에게 `AGENCY_NEW` 알림(공고번호 링크)과 `COMMENT_NEW`가 있음, `group=BID`로 목록 | `AGENCY_NEW`만 나오고 `title`은 그 공고의 최신 차수 공고명 | 4 |
| 7 | 문서 | `배포.md` ALTER 두 묶음, `로컬-실행-초기-적재.md`, 03-ERD, 07 종류 목록 | 적혀 있음 (테스트 없음) | 함께 고침 |

기존 테스트의 「6개」 기대값을 7로 고치는 것은 종류가 늘어나는 요구사항 변경이다 (수용 기준 5번). Red 커밋에서 함께 고치고 결과에 적는다.

## 결과 (2026-12-10)
- 테스트: 새 4개 (`AgencyNewNotificationTypeTest`: #2 CHECK·#4 설정 끄기·#5 끈 회원 저장 0건·#6 `group=BID` 목록 title) + 기존 3개 파일의 「6개」 기대를 7개로 (`NotificationTypeTest`·`NotificationSettingServiceTest`·`NotificationSettingControllerTest`, 수용 기준 5번). Red에서 9개 실패(`AGENCY_NEW` 없음). 알림 쓰는 곳 관련 테스트(`*Notification*`·`*Match*`·`*Comment*`·`*Watch*`·`*PreSpec*`) 824 통과 · `spotlessCheck` 통과. 백엔드 전체는 03.8에서.
- 구현: enum 끝에 `AGENCY_NEW("BID")`, `schema.sql` CHECK 두 곳. 알림함 묶음은 NOTI-04.3이 enum에서 읽어 따로 고칠 것 없음. 배포.md·로컬 runbook에 ALTER 두 묶음, 03-ERD·07 종류 목록.
- 리뷰: 반려 1회 — 07 `group` 설명 「공고 알림 5종」, 03-ERD `notification_mute` 「6종」이 남음. 지휘자가 문서 두 줄을 고치고 배포.md에 「`notification_mute`가 먼저 있어야 함」 한 줄을 더해 재판정 ✅ (코드·테스트 변경 없어 테스트는 다시 안 돌림). Red 이후 테스트 변경 없음, 범위 밖 0.
- 알아 둘 것: runbook에 NOTI-01.6의 `MATCH_NEW` CHECK ALTER가 없었다. 이 절의 ALTER가 7개 전체로 다시 만들어 운영 DB에 `MATCH_NEW`가 빠져 있어도 함께 채운다.
