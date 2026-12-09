# FR-BID-03.17 공고 상세 응답에 공고일
이슈 #1155 · PR (미정) · 수용 기준 [BID.md 「FR-BID-03.17」](../../requirements/BID.md) · 커밋 Red (미정) / Green (미정) · 케이스 표 승인 뒤 끝까지 이어서

## 빈틈 질문 (케이스 표 전, 2026-12-09)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 따로 물을 빈틈 | - | 없음 | 시간대(`+09:00`, D-52)·빈 값(`null`로 키 남김)·정정공고(최신 차수)가 수용 기준 1~3번에 이미 있다. 상세 쿼리 `findLatestByBidNo`는 이미 `noticed_at`을 읽어서 응답 칸만 더하면 된다 |

## 테스트 케이스 표 (2026-12-09 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) | 위치 |
|---|---|---|---|---|---|
| 1 | 정상 | 공고 행 `noticed_at` = 2026-12-05 14:00 | `BidDetail.from(...)` | `noticedAt` = 2026-12-05T14:00 | `BidDetailTest` |
| 2 | 예외 | `noticed_at` = null | `BidDetail.from(...)` | `noticedAt` null, 제목·마감 등 다른 칸 그대로 | `BidDetailTest` |
| 3 | 정상 | 서비스가 공고일 있는 공고를 조립(사전규격 값 덧붙임 포함) | `getDetail` | 결과 `noticedAt`이 공고 행 값과 같음 (`withPreSpec`·`withWatch`를 거쳐도 남음) | `BidDetailServiceTest` |
| 4 | 정상 | 상세 `noticedAt` = 2026-12-05 14:00 | `GET /api/bids/{bidNo}` | `data.noticedAt` = `"2026-12-05T14:00:00+09:00"` | `BidDetailControllerTest` |
| 5 | 경계 | 기존 「키는 정확히 22개, null도 키가 남는다」 | 같은 호출 | 키 23개에 `noticedAt` 포함, null이면 `null`로 남음 (수용 4번: 키 목록에만 더함) | `BidDetailControllerTest` (기존 고침) |
| 6 | 경계 (회귀 보호) | DB에 1차 `000` 12/01 10:00, 2차 `001` 12/05 14:00 | `findLatestByBidNo` | 2차 행의 `noticedAt` = 12/05 14:00 | `BidNoticeMapperTest` (H2) |
