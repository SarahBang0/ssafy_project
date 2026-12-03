# FR-MATCH-01.13 맞춤 목록 상태 컴포저블
이슈 #440 · PR #478 · 수용 기준 [MATCH.md 「FR-MATCH-01.13」](../../requirements/MATCH.md) (정한 것 16·31번) · 커밋 Red `78c5ac1` / Green `d7adcc2` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
사람에게 물을 빈틈은 없었다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 이름 | `useRecommendedList(부를 함수)`, 파일 `composables/useRecommendedList.js`. 내주는 것은 `loading`·`error`·`items`·`page`·`size`·`totalCount`·`collectedAt`·`load`·`retry` | 찜 목록 `useWatchList`와 같은 모양 |
| 처음 값 | `loading` false, `error` null, `items` `[]`, 나머지 null | `useWatchList`와 같음 |
| `error`에 넣는 값 | 받은 `ApiError`를 그대로 (`status`까지) | 기준 3. 기존 두 컴포저블(`useBidSearch`·`useWatchList`)은 `{ code, message }`만 복사한다 |
| 401 판정 | 실패가 온 순간 `status === 401`이고 `stores/auth`의 `isLoggedIn`이 거짓인지 본다 | `MyPageView`·`ConditionsForm`과 같은 판정 |

## 테스트 케이스 표 (2026-12-03 승인)
테스트에서는 가짜 함수가 응답을 원하는 때에 주게 만든다. 로그인 상태는 실제 Pinia 인증 스토어로 정한다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 한 번 성공해서 값이 있음 | `load({ sort: 'closeAt', page: 2 })`, 응답 전 | `loading` true, 함수가 받은 값이 `{ sort: 'closeAt', page: 2 }` 그대로, 이전 `items`·`page`·`size`·`totalCount`·`collectedAt` 그대로 (기준 1) |
| 2 | 경계 | 앞 요청이 실패해 `error`가 있음 | 다시 `load` | `error`가 바로 null (기준 1) |
| 3 | 정상 | 응답이 5키 | 성공 | 다섯 값을 응답대로 채우고 `loading` false (기준 2) |
| 4 | 경계 | 응답에 `collectedAt`이 없음 · `null` | 성공 | `collectedAt` null (기준 2) |
| 5 | 예외 | 한 번 성공한 뒤 500 `ApiError` | 실패 | `error`가 받은 그 `ApiError`, `loading` false, 이전 값 그대로 (기준 3) |
| 6 | 경계 | 요청 A 시작 → B 시작 | 끝나는 순서 3가지: B 성공 뒤 A 성공 · B 성공 뒤 A 실패 · B 실패 뒤 A 성공 | 늘 B 결과만 남는다. 늦게 온 A는 값도 `error`도 바꾸지 않는다 (기준 4) |
| 7 | 정상 | `load({ sort: 'price', page: 3 })`가 실패 | `retry()` | 같은 값으로 한 번 더 부르고, 성공하면 채운다 (기준 5) |
| 8 | 경계 | `load`를 부른 적 없음 · 부르는 중 | `retry()` | 부르지 않는다 (호출 수 그대로) (기준 5) |
| 9 | 예외 | 401이고 로그인이 비었음 | 실패 | `error` null, `loading` true 그대로 (기준 6) |
| 10 | 예외 | 401인데 로그인은 그대로 (재발급 뒤에도 401) | 실패 | `error`가 그 401 `ApiError`, `loading` false (9번과 가르는 경계) |

기준 7(검색 `useBidSearch`는 고치지 않음)은 reviewer가 코드로 본다. 화면 상태 로직이라 겹친 요청(6번)과 401(9·10번)은 경계를 빠짐없이 넣고, 나머지는 대표 경우만 넣었다 (D-70).

## 결과
새 테스트 15개(`composables/__tests__/useRecommendedList.spec.js`) 모두 통과 · 프론트 전체 2160 통과 · `npm run check` 통과 · Red에서 13개 실패(빈 껍데기가 부를 함수를 부르지 않음), 처음부터 통과 2개(「처음 값」, 「부른 적 없으면 `retry`가 부르지 않음」 — 구현 뒤에도 의미가 있어 그대로 둠) · 구현은 첫 시도에 통과, Green에서 테스트 변경 없음 · reviewer ✅ (반려 0, 리팩터링 제안 없음) · `useBidSearch.js`·`useWatchList.js` 그대로 · 범위 밖 없음.

다음 작업(01.14·01.18)에서 쓸 때 주의 (reviewer 참고, 명세 밖):
- `error`는 `{ code, message }` 복사본이 아니라 받은 `ApiError`다. 검색·찜 화면의 오류 표시 코드를 그대로 가져다 쓰면 모양이 다르다. 대신 `error.status`를 쓸 수 있다.
- 401 + 로그인 빔 뒤에는 `loading`이 true로 남는다. `retry()`는 막히고(`error`가 없어 「다시 시도」도 안 보임) 새 `load()`는 된다. 로그인 화면으로 가는 중이라 의도대로다.
- `load`는 Promise를 돌려주지 않는다. 결과는 `loading`·`error`·값을 보고 그린다 (`useWatchList`와 같음).
- 부를 함수가 Promise 대신 바로 예외를 던지면 `loading`이 true로 남는다. 01.10의 두 함수는 늘 Promise를 돌려주므로 일어나지 않는다.
