# FR-BID-02.9 검색 조건 → 주소 쿼리·요청 파라미터 (순수 함수)
이슈 #157 · PR #247 · 수용 기준 [BID.md 「FR-BID-02.9」](../../requirements/BID.md) · 커밋 수용 기준 781c13c / Red c5c3e19 / Green d06a2f2

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 함수 모양 | A 두 함수 `toSearchQuery`·`toSearchParams` / B 한 함수가 `{ query, params }` / C 주소용 하나, 요청은 주소에 기본값만 더함 | A | 쓰는 곳(02.17 주소, 02.16 요청)이 필요한 것만 부른다 |
| 요청 파라미터 값 타입 | A 원래 타입 그대로 / B 주소처럼 모두 글자 / C 숫자만 숫자, 켜짐은 `'true'` | A | 수용 기준 예 「요청 `{ page: 1, sort: 'latest' }`」과 같다. Axios가 글자로 바꿔 보낸다 |
| 주소 쿼리 키 순서 | A 07 쿼리 순서 고정 / B 들어온 순서 / C 알파벳 순 | A | 같은 조건이면 늘 같은 주소 글자라 정한 것 32번 비교가 쉽다 |
| 받은 조건 다시 검사 | A 검사 없이 믿음 / B 02.8 규칙 한 번 더 / C `page`만 다시 보정 | A | 조건은 02.8·패널 검증·검색창이 이미 정리한다. 수용 기준의 빈 값·꺼짐·`latest`·`page` 1·없는 `page`만 다룬다 |

## 테스트 케이스 표 (2026-12-01 승인, 07 키 순서 = keyword·agency·minPrice·maxPrice·closeFrom·closeTo·category·negotiation·includeClosed·sort·page)
| # | 분류 | 입력 조건 | 주소 쿼리 `toSearchQuery` | 요청 `toSearchParams` |
|---|---|---|---|---|
| 1 | 정상 (기준 예 1) | `{ keyword: '시스템 구축', minPrice: 1000000, negotiation: true, sort: 'price', page: 2 }` | `{ keyword: '시스템 구축', minPrice: '1000000', negotiation: 'true', sort: 'price', page: '2' }` | 같은 키, 원래 타입 (`1000000`·`true`·`2`) |
| 2 | 정상 (기준 예 2) | `{ closeFrom: '2026-12-03', closeTo: '2026-12-03', includeClosed: true, page: 3 }` | `{ closeFrom, closeTo, includeClosed: 'true', page: '3' }` | 같은 값 + `sort: 'latest'`, `page: 3` |
| 3 | 경계 기본값 | `{}` / 02.8 기본 출력 `{ page: 1, sort: 'latest', negotiation: false, includeClosed: false }` | `{}` | `{ sort: 'latest', page: 1 }` |
| 4 | 경계 값 없음 | keyword·agency·category `''`, negotiation·includeClosed `false`, minPrice `undefined`, maxPrice `null` | 그 키 모두 없음 | 그 키 모두 없음 (`sort`·`page`만) |
| 5 | 경계 sort | `closeAt` / `price` / `latest` | 그대로 / 그대로 / 없음 | 그대로 / 그대로 / `latest` |
| 6 | 경계 page | `1` / `2` / 없음 | 없음 / `'2'` / 없음 | `1` / `2` / `1` |
| 7 | 경계 예산 0 | `{ minPrice: 0, maxPrice: 0 }` | `{ minPrice: '0', maxPrice: '0' }` (0은 값이라 빼지 않음) | `0`·`0` + `sort`·`page` |
| 8 | 정상 11칸·순서 | 11칸을 거꾸로 된 순서로 넣음 | `Object.keys`가 07 순서, 값은 모두 글자 | `Object.keys`가 07 순서, 원래 타입 |
| 9 | 경계 모르는 키 | `{ size: 50, foo: 'x', page: 2 }` | `{ page: '2' }` (`size` 안 씀, 정한 것 40번) | `{ sort: 'latest', page: 2 }` |
| 10 | 왕복 | 02.8 모양 조건 3개: `{ page: 2, sort: 'closeAt', negotiation: false, includeClosed: false, category: '정보통신' }` · 11칸 모두 · 기본 | `parseSearchQuery(toSearchQuery(c))`가 `c`와 같음 (`toStrictEqual`) | — |

## 결과
- 테스트: `src/utils/__tests__/searchQuery.spec.js`에 33개(케이스 10개를 주소·요청으로 나누고 묶음 펼침) 통과. 전체 659개 통과. Red 뒤 테스트 변경 없음.
- 구현: 07 키 순서 상수 `QUERY_KEYS`와 값 있음 판정 `hasValue`를 두 함수가 같이 쓴다. 주소는 기본값(`page` 1·`sort` `latest`)을 빼고 글자로, 요청은 `sort`·`page`를 채워 원래 타입으로. 02.8 코드는 그대로.
- 리뷰: 통과 (반려 0, 리팩터링 제안 없음). 범위 밖 발견 없음.
- 02.12(#246)가 같은 파일에서 `parsePrice`에 `export`만 붙였는데, 서로 다른 줄이라 충돌 없음을 머지 시뮬레이션으로 확인했다.
