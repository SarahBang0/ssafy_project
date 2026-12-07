# FR-BID-05.4 「변경됨」 따로 묻기 `GET /api/bids/changed?bidNos=`
이슈 #822 (05.5 #823을 합침) · PR (미정, FR-BID-05.3 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-05.4」](../../requirements/BID.md) · Red (미정) / Green (미정) · `--fast` (지은 12/07 「BID-05.1~05.5 순서대로 TDD, PR은 마지막에 승인」)

## 빈틈 질문 (케이스 표 전, 2026-12-07)
- 응답 안에 넣으면 1차 홈·검색 컨트롤러 테스트(부품 목록)와 서비스 테스트(`@InjectMocks`)를 고치거나 운영 코드를 비틀어야 했다. 대안: **따로 묻는 API** / 1차 테스트 설정 줄만 고침 / 「있으면 쓰는」 선택 주입. 고른 것: 따로 묻는 API (지은). 기존 코드·테스트를 하나도 고치지 않고 05.5가 합쳐진다. 화면은 호출이 하나 늘어난다 (BID.md 정한 것 16번).
- 지휘자가 정한 것 (다르게 하려면 말해 주세요): 서비스 `BidChangedService.find(String bidNos)` → `ChangedBidsResponse(changedBidNos)`, 매퍼는 05.2의 `BidChangeReadMapper`에 `findChangedBidNos(List<String>)`를 더한다 (같은 새 매퍼). 주소 `/api/bids/changed`는 공개 목록 `/api/bids/*`에 이미 들어 있다. 컨트롤러는 새 `BidChangedController`로 둔다 (05.3 컨트롤러 테스트의 부품 목록을 건드리지 않으려고).

## 테스트 케이스 표 (2026-12-07, `--fast`)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 (H2 매퍼) | A에 변경 행 2개, B는 정정 차수만 있고 행 없음, C는 없는 번호. `[A, B, C]` | `[A]` 한 번 |
| 2 | 정상 | `" r26bk0001 , R26BK0002,,R26BK0001"`, 가짜 매퍼가 0002·0001 반환 | 매퍼는 `[R26BK0001, R26BK0002]`로 한 번, 응답은 요청 순서 `[R26BK0001, R26BK0002]` |
| 3 | 경계 | `null` / `""` / `" , "` | 매퍼를 부르지 않고 `[]` |
| 4 | 경계 | 20자 넘는 조각 하나 + 정상 하나 | 정상 번호만 매퍼로 |
| 5 | 예외 | 서로 다른 번호 101개 / 100개 | 400 `INVALID_INPUT` / 정상 |
| 6 | 정상 (컨트롤러) | 토큰 없이 `GET /api/bids/changed?bidNos=A,B` | 200 `data.changedBidNos` 배열 |
| 7 | 정상 (보안·주소 통합) | 실제 설정으로 토큰 없이 GET | 401 아님, 공고 상세(`/api/bids/{bidNo}`)로 가지 않음 |
