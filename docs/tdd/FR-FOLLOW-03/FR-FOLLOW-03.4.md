# FR-FOLLOW-03.4 기관 상세에 `following`
이슈 #1262 · PR #1317 (03.3 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.4」](../../requirements/FOLLOW.md) · 커밋 Red 1120b161 / Green 16c7538b · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다.

작은 선택: `AgencyDetail` 레코드 끝에 `boolean following`을 더한다 (`collectedAt` 뒤). 값은 기관 상세 서비스가 로그인 회원이 있을 때 03.1의 `exists`로 채운다. 회사 카드(FOLLOW-01.9)의 `following`과 같은 방식.

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | M1이 `A1`을 팔로우, M1의 Access로 상세 | 200, `following: true` | 1 |
| 2 | 정상 | M1이 팔로우 안 함 / 같은 회사 동료 M2만 팔로우 | `following: false` | 1·2 |
| 3 | 경계 | 비로그인 / 탈퇴 회원의 남은 Access | 200, `following: false` | 3 |
| 4 | 예외 | 만료·잘못된 Access | 401 | 3 |
| 5 | 회귀 보호 | 기존 기관 상세 테스트 (`AgencyDetail*Test`·`AgencyService*Test`) | 기존 기대값 그대로 통과 (레코드 생성자 인자만 고침) | 4 |
| 6 | 문서 | 07 「기관 상세」 표 | `following` 한 줄 (테스트 없음) | 함께 고침 |

## 결과 (2026-12-10)
- 테스트: 새 4개 (통합 `AgencyDetailFollowingTest`). Red에서 #1(내가 팔로우 → `true`)만 실패, #2·#3(`false` 기대)·#4(만료 401)는 `false` 고정·기존 필터로 처음부터 통과 — 음성 경계·회귀 보호로 남김. 기존 `AgencyDetailReviewSummaryTest`의 「키 정확히 7개」를 8개(`following` 추가)로만 고침 (수용 기준 4번). 관련 테스트(`*Follow*`·`*Agency*`·`*Watch*`·`*Security*`) 544 통과 · `spotlessCheck` 통과. 백엔드 전체는 03.5에서.
- 구현: `AgencyDetail` 끝에 `following`, `AgencyService.getDetail(code, viewer)` — 로그인한 ACTIVE 회원일 때만 `findIdByCode` + `exists`. 비로그인은 쿼리가 늘지 않음. 기존 `getDetail(code)`는 기존 테스트가 불러서 남김. 07 「기관 상세」 표·Swagger 예시.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0. 리팩터링 제안 2개(나중에 `getDetail(code)` 지우기, 탈퇴 회원 판정 헬퍼 묶기)는 적용 안 함.
