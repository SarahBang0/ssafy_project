# FR-BID-02.10 검색 API 모듈
이슈 #158 · PR (미정) · 수용 기준 [BID.md 「FR-BID-02.10」](../../requirements/BID.md) · 커밋 수용 기준 ddce55d / Red e6114b3 / Green e634483

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 함수 자리·이름 | A `api/bids.js` `searchBids(params)` / B 새 `api/search.js` / C `api/bids.js` `getBids(params)` | A | 같은 `/bids` 주소의 공고 API가 한 파일에 모인다. 검색이라는 뜻이 이름에 드러난다 |
| 받은 파라미터 처리 | A 받은 그대로 보냄 / B 빈 글자·`null`을 한 번 더 거름 / C 허용 키만 골라 보냄 | A | 값 정리는 02.9 한 곳에서 한다. `undefined`·`null` 키는 Axios가 주소에서 뺀다 |
| 앞 요청 취소 | A 없음 / B 둘째 인자로 `{ signal }` / C 모듈이 앞 요청 자동 취소 | A | 겹친 요청은 02.16이 요청 순번으로 거른다 (정한 것 33번). 모듈에 상태를 두지 않는다 |

## 테스트 케이스 표 (2026-12-01 승인, HTTP adapter를 가짜로 바꾸고 주소 쿼리는 `http.getUri`로 만든 실제 주소로 확인)
| # | 분류 | 입력 | 기대 |
|---|---|---|---|
| 1 | 정상 | 응답 `{ items: [카드 2개, 하나는 마감 지난 공고], page: 1, size: 20, totalCount: 2, collectedAt: '2026-12-03T10:00:00+09:00' }` | 같은 값 그대로(`toStrictEqual`, 거르지 않음), 요청은 GET `/bids`·baseURL `/api` |
| 2 | 경계 | 응답 `{ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null }` | 같은 값, 예외 없음 |
| 3 | 정상 | `{ keyword: '시스템', page: 2 }` | 주소 쿼리는 `keyword=시스템`·`page=2` 두 개뿐 |
| 4 | 정상 | 11칸 모두: keyword·agency·category·minPrice 1000·maxPrice 5000·closeFrom·closeTo·negotiation true·includeClosed true·sort `price`·page 3 | 주소 쿼리 11개가 같은 이름·값 |
| 5 | 경계 | `{ keyword: undefined, agency: null, page: 1 }` | 주소 쿼리는 `page=1`만 (받은 그대로 보내고 Axios가 뺌) |
| 6 | 경계 | 인자 없음 / `{}` | `/api/bids`, 쿼리 없음 |
| 7 | 실패 | 서버 400 `INVALID_INPUT` / 500 `INTERNAL_ERROR` | 같은 code·status의 `ApiError` |
| 8 | 실패 | 200인데 `success: false` | 같은 code의 `ApiError` |
| 9 | 실패 | 네트워크 실패 | `NETWORK_ERROR` `ApiError` |
| 10 | 정상 | 같은 조건으로 두 번 | 요청 두 번 (캐시 없음, 「다시 시도」가 실제로 다시 부름) |

## 결과
- 테스트: `src/api/__tests__/bids.spec.js`에 12개(케이스 10개, `it.each` 펼침) 통과. 전체 540개 통과. Red 뒤 테스트 변경 없음.
- 구현: `http.get('/bids', { params })` 한 줄. 값 거르기·취소·캐시 없음.
- 리뷰: 통과 (반려 0, 리팩터링 제안 없음). 범위 밖 발견 없음.
- 로컬 백엔드에 Vite 프록시로 `GET /api/bids`를 파라미터 10종으로 불러 모두 `success: true`, 응답 키 5개·카드 키 10개가 07과 같음을 확인했다.
