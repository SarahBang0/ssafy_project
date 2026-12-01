# FR-BID-02.16 검색 상태 (컴포저블)
이슈 #164 · PR #250 · 수용 기준 [BID.md 「FR-BID-02.16」](../../requirements/BID.md) · 커밋 수용 기준 4d6199c / Red 5c71a08 / Green cd9ac71

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 코드 자리 | A `composables/useBidSearch.js` / B Pinia `stores/search.js` / C 02.17 화면 안 | A | 화면마다 새 상태이고 `/bids`만 쓴다. 라우터·화면에 기대지 않아 요청 경쟁을 단위 테스트로 본다 |
| 조건 → 요청 파라미터 변환 | A 컴포저블이 02.9 `toSearchParams` / B 02.17이 바꿔 넘김 / C 02.10이 조건을 받게 바꿈 | A | 02.17은 조건만 다룬다. 머지된 02.10 결정(받은 그대로)을 건드리지 않는다 |
| 새 검색 시작 때 이전 상태 | A `error`만 비우고 결과는 새 응답까지 둠 / B 결과·건수까지 비움 / C 아무것도 안 비움 | A | 로딩 중 화면은 스켈레톤이라 옛 결과가 보이지 않고(정한 것 39번), 건수·기준 시각이 깜빡이지 않는다 |
| 불러오는 중 `retry()` | A `loading`이면 무시 / B 다시 시도 중일 때만 무시 / C 앞 요청 버리고 새로 | A | 요청은 늘 한 번이다. 화면도 로딩 중엔 버튼이 막힌다. 부른 적이 없으면 아무것도 안 한다 |

## 테스트 케이스 표 (2026-12-01 승인, `api/bids`의 `searchBids`를 목으로 바꾸고 응답 순서를 테스트가 정함)
| # | 분류 | 상황 → 동작 | 기대 |
|---|---|---|---|
| 1 | 정상 | `search({ keyword: '시스템', page: 1, sort: 'latest' })` | `searchBids`가 `{ keyword: '시스템', sort: 'latest', page: 1 }`로 한 번 불림, 응답 전 `loading` true |
| 2 | 정상 | 응답 `{ items: [카드 2], page: 1, size: 20, totalCount: 2, collectedAt }` | 다섯 값이 그대로 상태에, `loading` false, `error` null |
| 3 | 경계 | 응답 `{ items: [], totalCount: 0, collectedAt: null, … }` | 그대로, `error` null |
| 4 | 실패 | 500 `INTERNAL_ERROR` / `NETWORK_ERROR` | `error`에 `code`·`message`, `loading` false |
| 5 | 경계 | 실패 뒤 새 `search` | 시작하자마자 `error` null, 이전 `items`는 새 응답까지 그대로 |
| 6 | 경쟁 | A 뒤 B, 응답 B → A | 상태는 B, B 뒤 `loading` false, A가 와도 그대로 |
| 7 | 경쟁 | A 뒤 B, 응답 A → B | A가 와도 상태 안 바뀌고 `loading` true, B가 오면 B |
| 8 | 경쟁 | A 뒤 B, A 실패 → B 성공 | A 실패 때 `error` null·`loading` true, 끝에 B |
| 9 | 다시 시도 | C 실패 뒤 `retry()` | 같은 파라미터로 한 번 더 불림, 성공하면 결과 들어가고 `error` null |
| 10 | 다시 시도 | 불러오는 중 `retry()` 두 번 / 처음 `search` 전 `retry()` / 첫 검색 중 `retry()` | 모두 추가 요청 없음 |

## 결과
- 브랜치: 02.9(#247) 위에 쌓았다. Red 전에 develop을 머지해(`87feecb`) 02.10 `searchBids`를 받았다.
- 테스트: `src/composables/__tests__/useBidSearch.spec.js` 13개(케이스 10개, 4번은 두 줄, 10번은 세 개로 나눔) 통과. 전체 750개 통과. Red 뒤 테스트 변경 없음. `searchBids`는 호출마다 테스트가 쥔 promise를 돌려줘 응답 순서를 테스트가 정한다.
- 구현: 요청마다 번호를 올리고, 마지막 번호의 응답만 상태에 반영한다. 앞 요청의 성공·실패는 버려 `error`·`loading`을 건드리지 않는다. `error`는 `{ code, message }` 일반 객체다.
- 리뷰: 통과 (반려 0). 제안 1개 반영: 조건 변환을 `loading` true보다 먼저 해서, 변환이 던져도 `loading`이 남지 않게 했다 (테스트 변경 없음).
- 반영 안 한 제안: 상태를 `readonly`로 내보내기, 「마지막 요청 실패 → retry 중 앞 응답 늦게 도착」 증명 테스트. 승인된 케이스 밖이라 02.17 조립 때 필요하면 본다.
