# FR-FOLLOW-03.2 기관 팔로우
이슈 #1260 · PR #1315 (03.1 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.2」](../../requirements/FOLLOW.md) · 커밋 Red 7e1dc461 / 테스트 수정 9448a655 / Green 67fe9698 · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다. 수용 기준과 「정한 것」 1~14번으로 케이스를 만들었다.

작은 선택: 회사 팔로우(`FollowController`·`FollowCreateTest`)와 같은 방식. 새 컨트롤러 `AgencyFollowController`, 서비스 `AgencyFollowService`(시계 주입), 응답 `AgencyFollowResult { following, alreadyFollowing }`. 기관 찾기는 기존 `AgencyMapper`의 코드 조회를 쓴다.

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 회원 M1이 있는 기관 `A1` 팔로우, 시계 고정 | 200 `{following:true, alreadyFollowing:false}`, 행 1개, `created_at`=고정 시각(KST) | 1 |
| 2 | 경계 | M1이 `A1`을 이미 팔로우, 다시 | 200 `alreadyFollowing:true`, 행 1개, `created_at` 그대로 | 2 |
| 3 | 예외 | 없는 코드 `NOPE` / 대소문자만 다른 `a1` / 앞뒤 공백 `%20A1` / 한글 `기관` / `.` 든 `A.1` | 404 `AGENCY_NOT_FOUND`, 행 없음 | 3 |
| 4 | 예외 | 넣기가 `DuplicateKeyException` / 다른 `DataAccessException` | 200 `alreadyFollowing:true` / 500 | 4 |
| 5 | 예외 | Access 없음 / 잘못된 Access / 탈퇴 회원의 Access (있는 기관, 없는 기관) | 401, 행 없음 | 5 |
| 6 | 정상 | M2가 이미 `A1` 팔로우, M1이 `A1` 팔로우 | M1 `alreadyFollowing:false`, 행 2개 | 정한 것 1 |
| 7 | 문서 | 07 「2차 API」 표·새 절 | 요청·응답·오류가 적혀 있음 (테스트 없음) | 함께 고침 |

## 결과 (2026-12-10)
- 테스트: 새 7개 (통합 `AgencyFollowCreateTest`). Red에서 6개 실패(서비스 미구현), 「유일 키가 아닌 DB 예외는 500」 1개는 회귀 보호로 처음부터 통과. 관련 테스트(`*Follow*`·`*Agency*`·`*Security*`) 238 통과 · `spotlessCheck` 통과. 백엔드 전체는 03.5에서 한 번 돈다 (한 번에 27분이라 12/10 지은과 정함).
- **Red 뒤 테스트 수정 1회 (9448a655, 지은 승인)**: 요청 헬퍼가 주소를 문자열로 이어 `%20A1`이 `%2520A1`로 이중 인코딩돼 Spring Security 방화벽이 400으로 막았다. 레포 관례대로 `URI.create`로 보내고, 한글 코드는 브라우저처럼 퍼센트 인코딩한 값으로 바꿨다. 케이스·기대값(404, 행 0)은 그대로. 방화벽을 푸는 안은 운영 보안을 약하게 해서 고르지 않았다.
- 구현: `AgencyFollowService.follow` — 탈퇴 회원 401 → `findIdByCode`(받은 코드 그대로) 없으면 404 → `exists`면 `alreadyFollowing` → KST 시계로 넣기, `DuplicateKeyException`만 `alreadyFollowing`. 보안 설정은 고치지 않음 (POST는 이미 `/api/**` 로그인 필요). 07 「2차 API」 표·「기관 팔로우」 절, Swagger.
- 리뷰: ✅ 승인, 반려 0, 범위 밖 0. 리팩터링 제안 2개(Swagger `ApiResponse` 전체 이름, exists·insert 사이 경쟁은 이미 안전)는 적용 안 함.
