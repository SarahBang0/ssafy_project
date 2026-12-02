# FR-WATCH-01.3 홈·검색 카드 `watched`
이슈 #279 · PR #316 (03.4 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-01.3」](../../requirements/WATCH.md) · 커밋 Red c41c3fb / Green 86aca27 · `--fast` · **지은 리뷰 필수** (`bid` 패키지 변경)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 7줄과 WATCH 정한 것 2·30번이 회사 단위·IN 한 번·`AuthMember` 주입을 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 찜 여부 조회 자리 | `watch` 패키지의 `WatchedBidMarker`에 둔다 (공고번호 목록으로 IN 조회 한 번). 홈·검색 **컨트롤러**가 응답을 넘기기 전에 부른다 (Green 중 바로잡음) | `watch` 테이블은 찜 기능 몫. 카드 쿼리는 바꾸지 않는다 (수용 기준 5번) |
| `BidSummary`의 `watched` 채우기 | `withWatched(boolean)`를 더해 호출부가 채운다. 찜 목록(03.x)의 `BidSummary` 다시 만들기도 이걸로 바꾼다 | 수용 기준 7번 「시그니처 변경 최소」. 지은과 01.3·01.4 때 합치기로 한 것 |
| 서비스 메서드 | 홈·검색 서비스는 고치지 않는다. 컨트롤러가 `@AuthenticationPrincipal AuthMember`를 받아 표시기에 넘긴다 (Green 중 바로잡음: 처음엔 회원을 받는 서비스 메서드를 더하려 했다) | 기존 홈·검색 서비스 테스트가 그대로 돌고, `bid.service`가 `watch`를 모른다 |
| 브랜치 | 03.4 위에 쌓는다 | 같은 `WatchMapper`·`WatchListService`를 고친다 |
| 기존 슬라이스 테스트 (Green 중 발견, 2026-12-02 결정) | `HomeControllerTest`·`BidSearchControllerTest`(`@WebMvcTest`)의 `@Import`에 `WatchedBidMarker`를 더하고 `@MockitoBean WatchMapper` 한 줄 (파일당 2줄). 01.4 `BidDetailControllerTest`도 같게 | 컨트롤러가 새로 받는 표시기를 슬라이스가 몰라 41건이 깨졌다. 비로그인이면 진짜 표시기가 입력을 그대로 돌려줘 테스트 뜻이 그대로다. 대안: 표시기 목+통과 스텁(줄 많고 동작을 가림) / 서비스 안에서 부르기(테스트 더 많이 고침, `bid.service`→`watch.service`) / `ObjectProvider`(설정이 틀려도 조용히 빠짐) |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 9001이 공고 A 찜, 홈에 A·B | A true, B false |
| 2 | 정상 | 검색 결과 A·B | A true, B false, `totalCount`·정렬·`collectedAt` 그대로 |
| 3 | 정상 | 9002만 A 찜, 김철수 조회 | A false |
| 4 | 정상 | 같은 회사 이영희가 찜 | 김철수에게 true |
| 5 | 정상 | 헤더 없음 | 모두 false, 찜 조회 0번 |
| 6 | 예외(회귀) | 잘못된 토큰 | 홈·검색 401 |
| 7 | 정상 | A가 마감 임박·오늘 둘 다 | 두 곳 모두 true |
| 8 | 정상 | 포기한 찜 | true |
| 9 | 정상 | 같은 회사 사전규격 찜만 | 공고 카드 false |
| 10 | 정상 | 홈 두 구역 / 검색 / 카드 0장 | 찜 조회 1 / 1 / 0번 |
| 11 | 회귀 | 기존 홈·검색 테스트 | 그대로 |
| 12 | 회귀 | 찜 목록 `bid.watched` | true 그대로 (`withWatched`로 바꾼 뒤) |
| 13 | 회귀 (2026-12-02 승인, Green 중 추가) | 지은의 `HomeControllerTest`·`BidSearchControllerTest` 슬라이스에 표시기 `@Import` + `@MockitoBean WatchMapper` | 기존 테스트 뜻 그대로 통과 (비로그인은 표시기가 그대로 돌려줌). 고침은 `test:` 커밋 6c32642로 따로 |

## 결과
테스트 15/15 통과 (`WatchedCardHomeTest` 10·`WatchedCardSearchTest` 5, 케이스 6·11 회귀 보호는 처음부터 통과, 전체 851) · Green 1회 (슬라이스 테스트 41건 깨짐 → 케이스 13 결정 뒤 통과) · 리뷰 ✅ 반려 0 · 범위 밖 없음
- 홈은 두 구역 카드를 합쳐 공고번호를 `distinct()`로 줄인 뒤 IN 한 번, 결과는 `Set`. 비로그인·카드 0장이면 매퍼를 부르지 않는다 (`IN ()`이 나가지 않음)
- 사전규격 찜은 `bid_no`가 NULL이라 IN에 걸리지 않는다. 포기한 찜도 `status` 조건이 없어 true
- 패키지 의존: `bid.controller → watch.service`, `watch.service → bid.dto` (기존 `WatchListService`도 `BidSummary`를 씀). 빈 순환 없음
- 리팩터링 제안 미적용: `WatchedBidMarker.findWatched`가 null을 「조회 안 함」 신호로 쓴다. 이름 있는 분기로 바꾸면 더 분명하다 (동작은 맞음)
