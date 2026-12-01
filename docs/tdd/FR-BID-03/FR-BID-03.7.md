# FR-BID-03.7 상세 API 모듈
이슈 #182 · PR #199 · 수용 기준 [BID.md 「FR-BID-03.7」](../../requirements/BID.md) · 커밋 수용 기준·케이스 표 33a41bc / Red 50ab4cc / Green 0dcc6f8 · `--fast`(케이스 표 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 파일·함수 이름 (수용 기준이 `/tdd`에 맡김) | A `api/bids.js` · `getBidDetail(bidNo)` / B `api/bidDetail.js` · `fetchBidDetail` / C `api/bids.js` · `fetchBid` | A | `auth.js`처럼 도메인별 파일. 검색(02.10)·홈 함수도 같은 파일에 둔다 |
| 목 상수 자리 | A `src/api/mocks/bidDetail.js` · `BID_DETAIL_MOCK` / B `src/__tests__/fixtures/` / C `api/bids.js` 안 | A | API 옆이라 찾기 쉽고 03.8~03.11 컴포넌트 테스트도 같은 값을 쓴다. 화면 코드가 import하지 않으면 빌드에 안 들어간다 (정한 것 31번) |
| 빈 공고번호(`''`·null·undefined) | A 요청 없이 `ApiError`(INVALID_INPUT, 400) / B 그대로 보냄(`GET /bids/`) / C 일반 Error | A | 03.12가 400을 「찾을 수 없는 공고예요」로 보여서 화면 규칙이 하나. B는 상세가 아닌 응답이 올 수 있고, C는 다시 시도해도 같다 |
| 응답이 없을 때 제한 시간 | A 두지 않고 backlog 공통 과제 / B 이 함수만 10초 / C `http.js` 공통 기본값 | A | 다른 API와 같게 두고 공통 레이아웃에서 한 번에 정한다. C는 다른 작업 범위 |

## 테스트 케이스 표 (2026-12-01 승인)
http 인스턴스의 adapter를 가짜로 바꿔 요청 config를 붙잡고 공통 응답을 돌려준다 (`api/__tests__/auth.spec.js` 방식).

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서버가 성공 + 목 상수 `data` | `getBidDetail('R26BK01736987')` | GET, baseURL `/api`, url `/bids/R26BK01736987`. 돌려준 값이 `data`와 같음 |
| 2 | 경계 (인코딩만) | `' r26bk01773383 '` / `'A/B'` / `'  '` | `getBidDetail` | url `/bids/%20r26bk01773383%20` / `/bids/A%2FB` / `/bids/%20%20` (공백 정리·대문자 없음) |
| 3 | 경계 (그대로 돌려줌) | `data`의 `noticeKind`·`demandAgencyName`·`estimatedPrice`·`closeAt`·`detailUrl`·`collectedAt`이 null, `attachments: []` | `getBidDetail` | 같은 값 그대로 (null 키 남음, `attachments`는 빈 배열) |
| 4 | 예외 | 서버가 404 `BID_NOT_FOUND` / 400 `INVALID_INPUT` / 500 `INTERNAL_ERROR` | `getBidDetail` | 인터셉터의 `ApiError` 그대로 (code·status 같음) |
| 5 | 예외 | 응답 없음 (네트워크 실패) | `getBidDetail` | `ApiError` `NETWORK_ERROR` |
| 6 | 예외 (명세에 없음 → 정함) | `''` / null / undefined | `getBidDetail` | 요청 없이 `ApiError`(code `INVALID_INPUT`, status 400)로 거절 |
| 7 | 정상 (캐시 없음, 정한 것 31번) | 같은 공고번호 | `getBidDetail` 두 번 | 요청도 두 번 |
| 8 | 정상 (목 상수) | `BID_DETAIL_MOCK` | 키·값 확인 | 07 「공고 상세」 19개 키와 정확히 같음. 샘플 `001` 값(제목 「국세청 AI 시스템 구축 ISMP 수립」·변경공고·국세청·조달청·1401818182·1553562760·`2026-11-11T10:00:00+09:00`·`2026-11-11T11:00:00+09:00`·일반경쟁·협상 낙찰방법·`isNegotiation` true·원문 URL), `status` `'ACTIVE'`, `attachments` 2개(`fileName`·`url`, 지어낸 값) → #199 리뷰로 샘플 첨부 4개 그대로(아래 결과), `collectedAt` `2026-12-03T10:00:00+09:00`(지어낸 값), `watched` false, `memo` null |

## 결과 (2026-12-01)
- 테스트: `api/__tests__/bids.spec.js` 16개(묶음 펼침) 새로 통과. 전체 117개 통과, `npm run check`·`npm run build` 통과.
- 구현: `getBidDetail`은 빈 값(`bidNo === '' || bidNo == null`)이면 `Promise.reject(new ApiError(…))`, 아니면 `http.get(`/bids/${encodeURIComponent(bidNo)}`)` 결과를 그대로 돌려준다. `BID_DETAIL_MOCK`은 07 순서로 19개 키, 첨부 2개·`collectedAt`은 지어낸 값이라고 주석.
- 리뷰: ✅ 승인, 반려 0. Red 이후 테스트 변경 없음. 범위 밖 0. 리팩터링 제안 없음.
- 수용 기준 밖 경계 (리뷰 「확인 필요」, 고치지 않음): 빈 값은 동기 예외가 아니라 reject라 03.12는 `await`·`catch` 한 곳에서 처리하면 된다.
- #199 리뷰 반영 (2026-12-01, 방지은 변경 요청): 샘플 `001`에 실제 첨부 4개(`ntceSpecFileNm1~4`·`ntceSpecDocUrl1~4`)가 있어 「지어낸 값」이 틀렸다. 사용자 결정으로 목 첨부를 그 4개로 바꾸고, Red 뒤 테스트 8번(첨부)을 「길이 2·`https://`」에서 「샘플 4개와 같음(`toEqual`)」으로 고쳤다. WBS는 D-59 머지로 develop의 `진행 중`을 그대로 쓴다 (이 PR은 WBS를 고치지 않음).
