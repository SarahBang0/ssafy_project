# FR-WATCH-03.1 내 찜 목록 뼈대 (공고 찜)
이슈 #282 · PR #306 (#304 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-03.1」](../../requirements/WATCH.md) · 결정 D-37 · 커밋 Red baec20e / Green 71f1821 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 8줄과 WATCH 정한 것 19번, 07 「내 찜 목록」이 응답 필드·회사 단위·데이터 이상 처리를 정했다. 수용 기준 6번이 `/tdd`로 넘긴 거르는 방식과 코드 자리는 지휘자가 정하고 케이스 표와 함께 승인받았다:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 최신 차수 `bid_notice`가 없는 찜을 거르는 방식 (수용 기준 6번) | 목록·건수 쿼리 둘 다 최신 차수 `bid_notice`와 INNER JOIN해서 뺀다. WARN 로그는 「공고 행 없는 찜」을 찾는 작은 쿼리를 하나 더 돌려 남긴다 (`watchId`·`bidNo`) | 같은 쿼리 안에서 걸러야 쪽 경계·`totalCount`가 어긋나지 않는다. 로그용 쿼리는 결과에 영향 없음 |
| `bid.watched` = `true` | 지은의 `BidSummary`를 고치지 않고 `watch` 쪽에서 `BidSummary.from()` 결과를 `watched=true`로 다시 만든다 | 한 ID 범위, `bid` 패키지 그대로 (01.1과 같은 원칙) |
| 최신 차수·`collectedAt` | 최신 차수는 `BidNoticeMapper.latestOrdOnly` SQL 조각을 홈(`HomeBidMapper`)처럼 include. `collectedAt`은 상세와 같은 `CollectLogMapper.findLastBidSuccessEnd()` | 기존 규칙 재사용, 「상세와 같은 방식」(수용 기준 5번) |
| 브랜치 | 02.1(#304) 위에 쌓는다 | 같은 `WatchController`·`WatchMapper`를 고친다 |

## 테스트 케이스 표 (2026-12-01 승인)
H2: 회사 9001(김철수·이영희), 9002(박민수). 공고 R26BK01736987(차수 000·001, 001은 제목·마감이 다름)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | 김철수, 공고 찜 1 | 200 `{ items 1, page 1, size 20, totalCount 1 }`. 항목 `watchId`·`targetType BID`·`preSpec null`·`memo`·`stage`·`gaveUpAt`·`closeAt`·`closed false`·`canceled false` |
| 2 | 정상 | 정정 차수 있는 공고 | `bid`는 001 차수 값(`bidNoticeOrd`·제목·마감), `bid.watched` true, `score` 키 없음, 항목 `closeAt` = `bid.closeAt` |
| 3 | 정상 | 공고 찜 3개 | `watch.id` 내림차순 (임시, 03.3이 바꿈) |
| 4 | 정상 | 9001·9002 둘 다 찜 | 김철수·이영희는 9001 것만, `totalCount`도 자기 회사만 |
| 5 | 정상 | 메모·PREP·포기한 찜 | `memo`·`stage PREP`·`gaveUpAt` `+09:00` ISO, 포기한 찜도 목록에 있음 |
| 6 | 경계 | 찜 없음 | 200 `items []`, `totalCount 0` |
| 7 | 정상 | 성공 수집 있음 / 없음 | `collectedAt` = 마지막 성공 끝 `+09:00` / `null`(나머지 정상) |
| 8 | 예외 | 찜은 있는데 `bid_notice`가 없는 공고 + 정상 찜 1 | 500 아님, 그 항목만 `items`·`totalCount`에서 빠짐, WARN 로그에 `watchId`·`bidNo` |
| 9 | 정상 | 사전규격 찜 | `items`·`totalCount`에 없음 (03.4 전) |
| 10 | 정상 | 마감 지남·취소 공고 찜 | 목록에 있음, `closed`·`canceled` false (임시, 03.2가 채움) |
| 11 | 예외 (회귀 보호) | 헤더 없음·잘못된 토큰 | 401 `UNAUTHORIZED` |
| 12 | 정상 | 01.1·02.1 기존 테스트 | 그대로 통과 |

## 결과
테스트 13/13 통과 (케이스 7·11을 나눠 11→13, 11번 회귀 보호 2개는 처음부터 통과, watch 전체 111·백엔드 전체 752, 02.1 리뷰 고침 합친 뒤) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 미적용(`BidSummary`를 `watched=true`로 다시 만드는 코드를 01.3·01.4와 한 곳에 모으기 → 그때 지은과 정함)
- 목록·건수가 같은 SQL 조각(`bidWatchFrom`: `watch` ⋈ 최신 차수 `bid_notice`, `latestOrdOnly` include)을 써서 쪽 경계·`totalCount`가 어긋나지 않는다. 사전규격 찜(`bid_no` NULL)도 이 JOIN에서 빠진다
- WARN 로그용 쿼리(`NOT EXISTS bid_notice`)는 INNER JOIN에서 빠지는 찜과 같은 집합이다 (행이 하나라도 있으면 최대 차수 행이 있다). 한 건마다 `watchId`·`bidNo` 한 줄
- 결과 행 `watch/domain/WatchBidRow`(찜 칸 + `association`으로 `BidNotice`), 목록 전용 서비스 `WatchListService` (`WatchService`와 책임 분리), 응답 `dto/WatchItem`·`WatchListResponse`
- `WatchItem.preSpec`은 `PreSpecSummary`가 생기기 전까지 `Object`(늘 `null`) → 03.4에서 바꾼다
- 리뷰 참고 (03.3에서 봄): 로그용 쿼리가 목록을 부를 때마다 돌아 페이지를 넘길 때마다 같은 WARN이 반복된다 / 정렬 쿼리의 filesort는 03.3에서 다시 본다
