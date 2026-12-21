# FR-BID-08.2 최근 본 공고 목록 API

이슈 #1700 · PR #1706 (#1704 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-08.2」](../../requirements/BID.md) · 커밋 Red e3e545ba / Green 96bcd8fb

## 빈틈 질문

- 08.1(#1704) 위에 쌓는다. 빈틈은 `/req`(12/21)에서 정했다: 최근 3개, 항목 `{ bid, closed, canceled }`, 마감·취소도 보임, 비정상 줄은 빼서 2개 이하 가능, 비로그인 401 (BID.md 「정한 것」 1~13번, D-115).
- 모양 (작은 선택 12/21): `RecentBidController`에 `GET /api/members/me/recent-bids`, `RecentBidListService.list(AuthMember)`(Green 때 기록 서비스와 나눔: 한 서비스에 두면 08.1 단위 테스트용 생성자에 null을 넘겨야 해서), 응답 `bid/dto/RecentBidListResponse`(+ 항목 `RecentBidItem { bid, closed, canceled }`).
- `closed`·`canceled`는 찜 목록(`WatchListService.toBidItem`)과 같은 식: `closeAt != null && closeAt < now`(now는 요청당 한 번, KST), 최신 차수 `status == CANCELED`. 공통 함수로 떼지 않는다(범위 밖 리팩터링).
- `watched`는 찜 조회(`WatchMapper.findWatchedBidNos`)를 카드가 있을 때만 한 번 부른다. `collectedAt`은 `CollectLogMapper.findLastBidSuccessEnd`.
- 함께 고침: 07 명세(기록·목록 두 주소), Swagger 예시, `docs/runbook/배포.md` 배포 전 CREATE TABLE.

## 테스트 케이스 표 (2026-12-21 승인)

컨트롤러 통합(`@SpringBootTest` + MockMvc + H2, 고정 시계 12/21 10:10 KST). 찜 조회 횟수는 `WatchMapper` spy로 센다. 회원 A의 회사 = 회사 1.

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | A: X(10:00)·Y(10:01)·Z(10:02), 수집 기록 있음 | 목록 | 200, Z·Y·X 순, `collectedAt` `…+09:00` |
| 2 | 경계 | A의 줄 4개 (W 10:03 직접 넣음) | 목록 | W·Z·Y 3개 |
| 3 | 정상 | 공고 X 차수 000·001 | 목록 | X 카드 제목·마감 = 001 값 |
| 4 | 정상 | 회사 1이 Y 찜 | 목록 | Y만 `watched: true`, 찜 조회 1번 |
| 5 | 경계 | A의 줄 0개 | 목록 | 200 `items: []`, 찜 조회 0번 |
| 6 | 정상 | B만 X를 봄 | A가 목록 | `items: []` |
| 7 | 정상 | 마감 지난 · 최신 차수 `CANCELED` · 정상 공고 | 목록 | `closed`/`canceled` = true/false · false/true · false/false |
| 8 | 경계 | A의 줄 3개 중 하나는 공고 행 없음 | 목록 | 200, 2개 |
| 9 | 예외 (회귀 보호) | 토큰 없음 · 잘못된 Access (값 2개) | 목록 | 401 |

## 결과

테스트 10개 통과(401 2개는 회귀 보호), 백엔드 전체 4,094 통과 · reviewer ✅ 승인(반려 0) · 리팩터링 제안 2개(찜 표시를 `WatchedBidMarker`로 재사용, Swagger 예시 상수 분리)는 적용 안 함(12/21 지은) · 범위 밖 없음 · SQL은 H2로만 돌렸고 MySQL은 코드로만 확인.
