# FR-REVIEW-01.4 기관 상세에 리뷰 요약

이슈 #741 · PR (미정) (03.2 위에 쌓음) · 수용 기준 [REVIEW.md 「FR-REVIEW-01.4」](../../requirements/REVIEW.md) · 결정 D-88 · 커밋 Red `b3a84651` / Green `61ffccfc` · `--fast`

## 빈틈 질문

- 상세의 키 수(4개)를 세는 기존 테스트가 있으면 Red 커밋에서 5개로 바꾼다 (01.6 선례, 지은 승인). → 그런 테스트는 없었다.

## 테스트 케이스 표 (2026-12-05 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | `A1`에 리뷰 3개(회사 둘) | `GET /api/agencies/A1`과 `/summary` | 상세 `reviewSummary`가 `/summary`의 `data`와 JSON으로 같음(`4.0` 글자 포함) | 1 |
| 2 | 경계 | 리뷰 없는 기관 `B1` | `GET /api/agencies/B1` | `reviewSummary` `{ 0, 0, 평균 세 칸 null, 분포 다섯 칸 0 }` | 2 |
| 3 | 정상 | `A1` | `GET /api/agencies/A1` | `data` 키가 정확히 `agencyCode`·`agencyName`·`reviewSummary`·`openBids`·`recentBids` (껍데기에서 칸을 더하면 바로 통과하는 모양 확인, 값은 1·2가 봄) | 3 |

## 결과

- 새 테스트 3개 (`AgencyDetailReviewSummaryTest`), Red 때 2개 실패, 3번(키 다섯 개)은 칸을 더한 껍데기에서 바로 통과. `AgencyServiceTrailingSpaceTest`(AgencyMapper 목)가 깨지지 않게 상세는 `summaryByCode`(리뷰를 기관 코드로 바로 읽음)를 쓰고, `/summary`와 같은 계산 함수를 공유. 리뷰 ✅ 승인 (반려 0회), 전체 2,375개 통과. 리팩터링 제안(두 조회 쿼리의 칸 목록을 `<sql>` 조각으로) 적용 안 함.
