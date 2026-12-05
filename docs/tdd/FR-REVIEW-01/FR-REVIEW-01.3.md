# FR-REVIEW-01.3 진행 중 공고·최근 공고

이슈 #740 · PR #759 (01.6 위에 쌓음) · 수용 기준 [REVIEW.md 「FR-REVIEW-01.3」](../../requirements/REVIEW.md) · 결정 D-88 · 커밋 Red `22df864c` / Green `e53287da` · `--fast`

## 빈틈 질문

- 새로 물은 것 없음. 조건·정렬·개수는 정한 것 14번, 카드는 검색의 `BidSummary`와 같다 (`/req`에서 정함).

## 테스트 케이스 표 (2026-12-05 지은 승인, 빠른 모드)

동작은 모두 `GET /api/agencies/A1`, 시계는 2026-12-05 10:00 KST로 고정.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 마감 전 2개(12/07, 12/06), 마감 지난 1개 | `openBids` 12/06 → 12/07, `totalCount` 2. `recentBids` 3개, 3 | 1·3 |
| 2 | 경계 | 공고가 없는 기관 | 두 목록 `items: []`, `totalCount: 0`, 키는 있음 | 1 |
| 3 | 경계 | 마감 전 11개 | `openBids` 10개·11, `recentBids` 10개·11 | 3 |
| 4 | 경계 | 마감 10:00:00, 09:59:59 | 10:00:00은 두 목록, 09:59:59는 최근에만 | 4 |
| 5 | 경계 | 마감 NULL, 마감 12/06 | 진행 중에 둘 다, NULL이 맨 끝 | 정한 것 14 |
| 6 | 경계 | 차수 3개인 공고(최신 정상), 최신 차수 취소 공고 | 앞은 한 번만, 취소는 두 목록·건수에 없음 | 5 |
| 7 | 경계 | 첫 차수 9/21·정정 10/16, 첫 차수 10/01, 첫 차수 시각 NULL | 최근 10/01 → 9/21 → NULL | 6·정한 것 14 |
| 8 | 경계 | 다른 기관 코드, 공고기관 코드만 `A1`, 옛 차수만 `A1`(최신 `B1`) | 셋 다 없음 | 7 |
| 9 | 정상 | 로그인 회원이 찜한 공고 | 로그인이면 `watched: true`, 비로그인이면 false | 2 |
| 10 | 정상 | 카드 한 줄 | 키 구성이 검색 `BidSummary`와 같음 | 2 |

## 결과

새 테스트 10/10 통과, 백엔드 전체 2276개 통과 · Green 1회 · 리뷰 ✅ 승인, 반려 0 · 리팩터링 제안 3개 모두 적용 (KST 상수, 목록 조립 메서드, 보조 생성자 주석) · 범위 밖 발견 1개 (backlog)
- SQL: 최신 차수 조각 `BidNoticeMapper.latestOrdOnly`와 카드 칸 조각 `HomeBidMapper.noticeColumns`를 include했다. 검색의 `searchFrom`·`searchWhere`는 `<if>`로 갈라지는 구조라 include하지 못하고, 첫 차수 JOIN·`ACTIVE`·최근 정렬을 같은 모양(`agencyLatest`)으로 다시 썼다. 리뷰가 검색과 줄 단위로 같은지 확인했다.
- `watched`는 찜 영역의 `WatchedBidMarker`에 기관 상세용 메서드를 하나 더해 검색과 같은 경로로 채운다 (기존 메서드는 그대로).
- #759 리뷰 반영 (12/05): MySQL의 `bid_notice.demand_agency_code`는 대소문자를 안 가려 `ABC` 기관에 `abc` 공고가 섞였다. 바이트 비교(`CAST(... AS BINARY(80))`)를 더했다. 리뷰가 제안한 `agency.code`와 칸끼리 비교는 H2에서 증명이 안 돼(대소문자 안 가리는 칸과 비교하면 H2는 안 가림) 바이트 비교를 골랐다. `AgencyBidCaseTest` 2개는 테스트 동안만 그 칸을 `VARCHAR_IGNORECASE`로 바꿔 MySQL을 흉내 낸다. MySQL 확인: (미정). 참고 1: `idx_bid_notice_demand_agency_code`와 이미 만든 DB용 `ALTER`(로컬·배포 문서). 참고 2(`collectedAt`)는 01.4에서 정한다.
