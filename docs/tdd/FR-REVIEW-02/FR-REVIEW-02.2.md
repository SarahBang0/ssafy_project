# FR-REVIEW-02.2 기관별 리뷰 목록

이슈 #735 · PR #768 (02.1 위에 쌓음) · 수용 기준 [REVIEW.md 「FR-REVIEW-02.2」](../../requirements/REVIEW.md) · 결정 D-88 · 커밋 Red `958c4f4c` / Green `c929a321` · `--fast`

## 빈틈 질문

- 없음. `size` 기본값은 정한 것 18번대로 와이어프레임(12/6) 전이라 20.

## 테스트 케이스 표 (2026-12-05 지은 승인, 빠른 모드)

동작은 모두 `GET /api/agencies/{agencyCode}/reviews`.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | `A1`에 리뷰 3개(시각 다름), `B1`에 1개, 비로그인 | 200, `A1`의 3개만 최신순, `page` 1·`size` 20·`totalCount` 3, 19번 모양(키 9개), 회원 이름·이메일·번호 없음, `mine` 모두 false | 1·2·4·6 |
| 2 | 정상 | 별점 합이 다른 3개, 둘은 합이 같고 시각 다름, `sort=rating` | 합이 높은 순, 같으면 최신이 앞 | 2 |
| 3 | 예외 | `sort` `LATEST`·` latest`·`rating_desc` / `page=0`·`size=0`·`size=101`·`size=abc` | 모두 400 `INVALID_INPUT`. `sort=`(빈 값)은 최신순 200 | 2 |
| 4 | 경계 | 3개, `size=2`, `page=2` / `page=3` | 1개 / 빈 `items`, `totalCount` 3 | 2 |
| 5 | 경계 | 리뷰 없는 기관 / 없는 기관 `ZZ` | 200 빈 `items`·`totalCount` 0 / 404 `AGENCY_NOT_FOUND` | 3 |
| 6 | 정상 | 쓴 회원이 탈퇴 | 리뷰가 남고 `author` `{ companyId: null, companyName: null, withdrawn: true }` | 4 |
| 7 | 정상 | 쓴 회원 / 같은 회사 다른 회원 / 탈퇴한 회원의 남은 Access | 쓴 회원만 `mine: true`, 나머지 false(탈퇴 Access도 200) | 5 |
| 8 | 예외 | 만료·잘못된 Access | 401 (회귀 보호: 인증 필터가 먼저 막음) | 1 |

## 결과

- 새 테스트 8개 (`AgencyReviewListTest`), Red 때 7개 실패, 8번은 회귀 보호. Green 중 01.2의 `AgencyControllerTest.로그인_없이_리뷰_경로를_부르면_401이다`(비로그인 GET 401)가 이번 기준(비로그인 200)과 충돌해, 지은 승인으로 비로그인 쓰기 401 확인으로 바꿈 (`5b930807`). 리뷰 ✅ 승인 (반려 0회), 전체 2,335개 통과. 리팩터링 제안(한 줄 변환 메서드, 정렬·쪽 상수) 적용 안 함, 06.1 때 다시 봄.
