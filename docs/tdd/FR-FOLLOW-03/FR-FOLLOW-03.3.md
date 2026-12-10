# FR-FOLLOW-03.3 기관 팔로우 취소
이슈 #1261 · PR #1316 (03.2 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.3」](../../requirements/FOLLOW.md) · 커밋 Red fae2031c / Green 9c8a1c9a · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다.

작은 선택: 회사 팔로우 취소(`FollowDeleteTest`)와 같은 방식, 03.2의 컨트롤러·서비스에 `DELETE`를 더한다. 응답 `{ following: false }`.

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | M1·M2가 `A1` 팔로우, M1이 취소 | 200 `{following:false}`, M1 행만 지워짐, M2 행 그대로 | 1 |
| 2 | 경계 | 팔로우하지 않은 `A1` 취소 / 없는 코드 `NOPE` 취소 | 200 `{following:false}` | 2 |
| 3 | 예외 | Access 없음 / 잘못된 Access / 탈퇴 회원의 Access | 401, 행 그대로 | 3 |
| 4 | 문서 | 07 같은 절에 `DELETE` | 적혀 있음 (테스트 없음) | 함께 고침 |

## 결과 (2026-12-10)
- 테스트: 새 3개 (통합 `AgencyFollowDeleteTest`). Red에서 3개 모두 실패(서비스 미구현). 관련 테스트(`*Follow*`·`*Agency*`·`*Security*`) 241 통과 · `spotlessCheck` 통과. 백엔드 전체는 03.5에서.
- 구현: `AgencyFollowService.unfollow` — 탈퇴 회원 401 → 기관이 있으면 내 행만 지움, 없는 코드는 그냥 200 `{following:false}`. 07 「기관 팔로우 취소」 절·Swagger.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0, 리팩터링 제안 없음.
