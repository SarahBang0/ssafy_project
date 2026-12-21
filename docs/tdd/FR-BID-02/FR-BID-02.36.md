# FR-BID-02.36 사전규격 검색 API `GET /api/pre-specs`

이슈 #1712 · PR #1722 (#1721 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-02.36」](../../requirements/BID.md) · 커밋 Red cb765864 (+ 옛 테스트 POST로 2e36b7e2) / Green b585ccd6

## 빈틈 질문

- 빈틈은 `/req`(12/21)에서 정했다: BID.md FR-BID-02 정한 것 19~26번, D-117. 요청 검증은 공고 검색(`BidSearchRequest`)과 같고, `category`·`negotiation`·`agencyCode`는 받지 않는다(검증도 안 함).
- 모양 (작은 선택 12/21): `PreSpecSearchRequest` record → `toCondition()`, `PreSpecSearchController`(`GET /api/pre-specs`, 로그인 선택). 찜 표시는 공고의 `WatchedBidMarker`처럼 `watchMapper.findWatchedPreSpecNos`를 한 쪽에 한 번 부른다.
- `SecurityConfig`는 지금 `/api/pre-specs/*`만 비로그인 허용이라, GET `/api/pre-specs`를 더한다 (수용 기준 1번 「비로그인 200」).
- 테스트 수: 400 값 16개를 포함해 약 30개다 (D-83 10개 초과, 대부분 `@ParameterizedTest` 값, 12/21 지은 「값 목록 그대로」).

## 테스트 케이스 표 (2026-12-21 승인)

`PreSpecSearchControllerTest` (MockMvc, 서비스 가짜) + `PreSpecSearchWatchedTest` (H2).

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서비스 가짜 | 헤더 없이 파라미터 없음 / 빈 값(`page=&size=&sort=&includeClosed=`) | 200 공통 응답, 서비스에 기본값(1 · 20 · LATEST · false) |
| 2 | 예외 | - | `page=0` · `page=abc` · `size=0` · `size=101` · `sort=foo` · `sort=Latest` · `minPrice=-1` · `minPrice=abc` · `maxPrice=-1` · `minPrice=5&maxPrice=4` · `closeFrom=2026-13-40` · `closeFrom=2026-12-03T00:00` · `closeFrom=12-05&closeTo=12-04` · `includeClosed=maybe` · `keyword` 101자 · `agency` 101자 | 400 `INVALID_INPUT`, 서비스 안 부름 |
| 3 | 경계 | - | `size=1` · `size=100` · 100자 `keyword` | 200 |
| 4 | 정상 | - | `category=SW&negotiation=true&agencyCode=X` · 101자 `category` | 200, 서비스에 넘어간 조건이 파라미터 없을 때와 같음 |
| 5 | 정상 | - | `sort=latest` · `closeAt` · `price` | LATEST · CLOSE_AT · PRICE로 넘어감 |
| 6 | 정상 | 서비스가 한 줄(일부 null) 돌려줌 | 요청 | 한 줄 키 정확히 8개, 날짜 `+09:00`, null 키 유지 |
| 7 | 예외 | 서비스가 예외 | 요청 | 500 `INTERNAL_ERROR` |
| 8 | 정상 | (H2) 사전규격 3건, 우리 회사 찜 A, 다른 회사만 찜 B | 비로그인 / 우리 회사로 로그인 | 모두 false / A만 true (B·C false) |
| 9 | 회귀 보호 | 기존 `/recommended` · `/{번호}` · `/checklist` 테스트 | 전체 테스트 | 그대로 통과 |

## 결과

새 테스트 34개 통과 · 백엔드 전체 4149개 통과 · spotlessCheck 통과 · reviewer ❌ 반려 1회 → ✅ 승인 · 범위 밖 없음.
- 반려 사유 3개: ① 옛 테스트 충돌 ② Swagger 설명 없음 ③ 07 API 명세 절 없음. ②③은 채웠다 (Green 커밋에 포함).
- ① FR-PRESPEC-01.5의 `PreSpecDetailSecurityTest`가 「`GET /api/pre-specs`는 비로그인 401」을 확인해서, 이번 수용 기준 1번(비로그인 200)과 부딪혔다. 그 줄을 「`POST /api/pre-specs`는 401」로 바꿨다 (2e36b7e2, 12/21 지은 승인). 보안 확인은 남기고 한 단어만 바꿨다.
- Red는 34개 모두 401로 실패했다 (`/api/pre-specs`가 비로그인 허용 목록에 없어서). 기능이 없어서 실패한 것으로 본다.
- 리팩터링 제안(반려 아님): Swagger 200 예시의 `attachmentUrl`이 실제처럼 보이는 가짜 주소라 07처럼 `null`로 맞추면 좋다 · `toSort`·sort 정규식이 공고 검색과 겹친다 · `WatchedPreSpecMarker`가 `PreSpecSummary`를 8개 인자로 다시 만든다.
