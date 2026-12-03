# FR-MATCH-01.11 맞춤 주소 쿼리 함수 (순수 함수)
이슈 #438 · PR #475 · 수용 기준 [MATCH.md 「FR-MATCH-01.11」](../../requirements/MATCH.md) (정한 것 20·25번) · 커밋 Red `0cb70cc` / Green `ab9dcc6` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
사람에게 물을 빈틈은 없었다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 함수 이름 | `parseRecommendedQuery` · `parseRecommendedPreSpecQuery` · `toRecommendedQuery`(두 탭 공용) · `isEmptyConditions`, 파일 `utils/recommendedQuery.js` | 검색 `parseSearchQuery`·`toSearchQuery`와 맞춤 |
| 요청 파라미터 만들기 (기준 5) | 따로 함수 없이 읽은 값을 그대로 쓴다 | 읽은 값에 `sort`·`page`(사전규격은 `page`)가 늘 들어 있다 |
| `page` `'007'` | 7 | 검색 `parsePage`와 같은 규칙 (`/^[0-9]+$/`) |

## 테스트 케이스 표 (2026-12-02 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `sort` `closeAt`·`price`·`score` | `parseRecommendedQuery` | 그 값 (기준 1) |
| 2 | 경계 | `sort` `CLOSEAT`·`latest`·`''`·`abc`·없음 | 같음 | `score` (기준 1) |
| 3 | 정상 | `page` `'3'`·`'2147483647'`·`'007'` | 같음 | 3·2147483647·7 (기준 1) |
| 4 | 경계 | `page` `'0'`·`'-1'`·`'abc'`·`'1.5'`·`'+2'`·`' 2'`·`'2147483648'`·`''`·없음 | 같음 | 1 (기준 1) |
| 5 | 경계 | `{ sort: ['price','closeAt'], page: ['abc','3'] }` · `{ sort: null }` · `size`·모르는 키 | 같음 | 첫 값만 → `{ sort: 'price', page: 1 }`, `null`은 기본값, 결과 키는 `sort`·`page` 둘뿐 (기준 2) |
| 6 | 정상 | 빈 쿼리 `{}` | 같음 | `{ sort: 'score', page: 1 }` (그대로 요청 파라미터, 기준 5) |
| 7 | 정상 | 사전규격 `{ sort: 'price', page: '2' }` · `{}` | `parseRecommendedPreSpecQuery` | `{ page: 2 }` · `{ page: 1 }`, `sort` 키 없음 (기준 3·5) |
| 8 | 정상 | `{closeAt,1}` · `{score,2}` · `{score,1}` · `{price,3}` · 사전규격 `{page:2}` · `{page:1}` | `toRecommendedQuery` | `{sort:'closeAt'}` · `{page:'2'}` · `{}` · `{sort:'price',page:'3'}` · `{page:'2'}` · `{}` (기준 4) |
| 9 | 정상 | 저장한 적 없는 응답 모양 (`[]`·`[]`·`null`·`null`·`[]`·`false`) | `isEmptyConditions` | 참 (기준 6) |
| 10 | 경계 | 협상만 참 · 제외 키워드만 · 분류만 · 예산 최소 0 · 예산 최대만 | 같음 | 거짓 (기준 6) |

기준 7(Vue·라우터·API를 부르지 않음, `searchQuery.js` 그대로)은 reviewer가 코드로 본다.

## 결과
새 테스트 38개(`utils/__tests__/recommendedQuery.spec.js`) 모두 통과 · 프론트 전체 2020 통과 · `npm run check` 통과 · Red에서 38개 모두 실패(빈 껍데기가 `undefined`), 처음부터 통과한 테스트 없음 · 구현은 첫 시도에 통과, Green에서 테스트 변경 없음 · reviewer ✅ (반려 0, 리팩터링 제안 없음) · `searchQuery.js` 그대로, import 없음 · 범위 밖 없음.

다음 작업(01.14·01.15·01.18)에서 쓸 때 주의 (reviewer 참고, 명세 밖):
- `toRecommendedQuery`에는 `parseRecommendedQuery`가 돌려준 숫자 `page`를 넘긴다. `route.query` 값(글자 `'1'`)을 바로 넘기면 `{ page: '1' }`이 남는다. `sort`도 검사하지 않고 그대로 쓴다.
- `isEmptyConditions`는 서버 응답 6키를 전제로 한다. 응답이 오기 전이나 키가 빠진 값으로 부르지 않는다(배열 칸이 없으면 오류, 예산 칸이 없으면 「비지 않음」).
