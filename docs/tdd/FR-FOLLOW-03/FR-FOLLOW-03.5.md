# FR-FOLLOW-03.5 내가 팔로우한 기관 목록
이슈 #1263 · PR #1318 (03.4 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.5」](../../requirements/FOLLOW.md) · 커밋 Red 08736def / Green ac1a52e5 · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10), 새로 물을 빈틈은 없었다.

작은 선택: 회사 팔로잉 목록(`MyFollowingController`·`MyFollowingTest`, FOLLOW-01.13)과 같은 방식에서 `sort`만 뺀다. 쪽 검사는 FOLLOW-01.10의 공통 부품. 응답 `MyFollowingAgenciesResponse { items, page, size, totalCount }`.

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | M1이 `A1`(T1)·`A2`(T2) 팔로우, 동료 M2가 `A3` 팔로우 | 200 `items` = A2, A1 (최신순), 줄 `{agencyCode, agencyName, followedAt "+09:00"}`, `page` 1·`size` 20·`totalCount` 2, A3 없음 | 1·2 |
| 2 | 경계 | 팔로우 없음 | 200, 빈 `items`, `totalCount` 0 | 2 |
| 3 | 경계 | `page=2&size=1` / `page=9&size=1` | A1 한 줄 / 빈 `items`·`totalCount` 2 | 3 |
| 4 | 예외 | `page=0` / `size=101` | 400 `INVALID_INPUT` | 3 |
| 5 | 예외 | Access 없음 / 만료 / 탈퇴 회원 | 401 | 4 |
| 6 | 문서 | 07 새 절 | 적혀 있음 (테스트 없음) | 함께 고침 |

## 결과 (2026-12-10)
- 테스트: 새 5개 (통합 `MyFollowingAgenciesTest`). Red에서 5개 모두 실패(서비스 미구현). **백엔드 전체 3,424 통과** · `spotlessCheck` 통과 — 03.1~03.5를 모두 담은 이 브랜치에서 한 번 돌려 03.2~03.4의 전체 확인을 겸함 (12/10 지은과 정함). 첫 실행은 PC 메모리 부족으로 중간에 끊겨 다시 돌림.
- 구현: `MyFollowingAgenciesService.list` — 탈퇴 회원 401 → `PageParams.of` 400 → 03.1의 `findMyFollowing`·`countMyFollowing`. 07 「2차 API」 표·「내가 팔로우한 기관 목록」 절, Swagger.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0, 리팩터링 제안 없음.
