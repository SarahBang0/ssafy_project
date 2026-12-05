# FR-MATCH-01.10 맞춤 API 모듈
이슈 #437 · PR #474 · 수용 기준 [MATCH.md 「FR-MATCH-01.10」](../../requirements/MATCH.md) (정한 것 16번) · 커밋 Red `34dfcef` / Green `039e938` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
사람에게 물을 빈틈은 없었다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 인자 없이 부르면 | 오류 없이 쿼리 없는 GET (인자 기본값 `{}`) | 검색 `searchBids`(「인자가 없으면 쿼리 없이 GET /bids」)와 같게 |

## 테스트 케이스 표 (2026-12-02 승인)
조회 API라 대표 경우와 꼭 필요한 경계만 둔다 (D-70). 테스트는 `api/__tests__/watches.spec.js`처럼 http 어댑터를 바꿔 본다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서버가 한 쪽(5키) 응답 | `getRecommendedBids({ sort: 'closeAt', page: 2 })` | `GET /bids/recommended`(`/api` 없음), params `{ sort: 'closeAt', page: 2 }`, 돌려받은 값 = 응답 data (기준 1·5) |
| 2 | 정상 | 같음 | `getRecommendedPreSpecs({ page: 3 })` | `GET /pre-specs/recommended`, params `{ page: 3 }`, 돌려받은 값 = data (기준 2·5) |
| 3 | 경계 | - | `getRecommendedPreSpecs({ page: 2, sort: 'closeAt', size: 50 })` | params가 `{ page: 2 }`뿐 (기준 2) |
| 4 | 경계 | - | `getRecommendedBids({ sort: 'score' })` | 실제 주소 쿼리에 `page`가 없음 (기준 3) |
| 5 | 경계 | - | `getRecommendedBids({ sort: 'CLOSEAT', page: 0 })` | 고치지 않고 그대로 보냄 (기준 3) |
| 6 | 경계 | - | 인자 없이 두 함수 | 오류 없이 쿼리 없는 GET (명세에 없음 → 정함) |
| 7 | 예외 | 400 `INVALID_INPUT`·401(재발급도 실패)·500·응답 없음 | 각 함수 | `ApiError`(code·status·message)로 reject, 삼키지 않음 (기준 4) |

## 결과
새 테스트 15개(`api/__tests__/recommended.spec.js`) 모두 통과 · 프론트 전체 1997 통과 · `npm run check` 통과 · Red에서 15개 모두 실패(빈 껍데기가 요청을 보내지 않음), 처음부터 통과한 테스트 없음 · 구현은 첫 시도에 통과, Green에서 테스트 변경 없음 · reviewer ✅ (반려 0) · 범위 밖 없음.

케이스 7의 401은 다른 API 모듈 테스트(`watches.spec.js`·`bids.spec.js`)처럼 인증 인터셉터를 붙이지 않고, 서버 401이 `ApiError`로 오고 모듈이 다시 부르지 않는지(호출 1회)만 본다. 재발급과 재발급 실패 뒤 401은 `authInterceptor.spec.js`가 본다. reviewer도 수용 기준 4에 충분하다고 봤다.
