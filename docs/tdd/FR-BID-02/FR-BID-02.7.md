# FR-BID-02.7 `GET /api/bids`
이슈 #134 · PR (미정) · 수용 기준 [BID.md 「FR-BID-02.7」](../../requirements/BID.md) · 커밋 수용 기준·케이스 표 9af24e4 / Red 5dccdc0 / Green 678f66d / Refactor b018778 · `--fast`(케이스 표 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 불리언(`includeClosed`·`negotiation`) 값 범위 (Spring 기본은 yes/no·on/off·1/0도 받음) | A Spring 기본 그대로, 07에는 true/false만 / B true/false만(대소문자 무시) / C 소문자만 | A | 코드 없이 `maybe` 400 충족. 프론트는 켰을 때 `true`만 보내 실제 차이 없음 (프론트 정한 것 28번). 외부 공개 때 B로 바꿔도 늦지 않음 |
| (작은 선택) 요청 받는 방식 | `BidSearchRequest` 하나 + `@Valid`·`@AssertTrue` / 컨트롤러에서 검사 | 요청 객체 | 정한 것 15번 "요청 객체 검사로 서비스 앞에서 막음, 컨트롤러에 로직 없음" |
| (작은 선택) `sort` 대소문자 | 글자 그대로 / 무시 | 글자 그대로 (`Latest` 400) | 07 값 3개와 정확히 같게 |
| (작은 선택) 100자 세는 기준 | 02.3과 같은 공백으로 앞뒤 지운 뒤 / `trim()` | 02.3과 같음 | 서비스가 지우는 기준과 같아야 경계가 맞음 |
| (명세에 없음) 모르는 파라미터·`page` int 초과 | 무시 / 400 | 무시 · `page=2147483648`은 400(형식 오류) | Spring 기본 동작 |

## 테스트 케이스 표 (2026-12-01 승인)
MockMvc (`@WebMvcTest`), 서비스 `BidSearchService`는 가짜. 넘어간 조건 객체를 붙잡아 확인. 400이면 서비스를 부르지 않음.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | Authorization 헤더 없음 | `GET /api/bids` (파라미터 없음) | 200 + 공통 응답. 서비스에 기본값(`page=1`·`size=20`·`LATEST`·`includeClosed=false`, 나머지 null) |
| 2 | 정상 | 모든 파라미터 지정 | `keyword`·`agency`·`minPrice`·`maxPrice`·`closeFrom`·`closeTo`·`category`·`negotiation=true`·`includeClosed=true`·`sort=price`·`page=3`·`size=50` | 조건 객체에 각 값 그대로 (날짜는 `LocalDate`) |
| 3 | 경계 | 빈 값 | `page=&size=&sort=&includeClosed=&negotiation=&keyword=&minPrice=&closeFrom=` | 200, 1번과 같은 기본값·없음 |
| 4 | 정상 | — | `sort=latest` / `closeAt` / `price` | `LATEST` / `CLOSE_AT` / `PRICE` |
| 5 | 예외 | 형식 오류 | `page=0`·`page=abc`·`size=0`·`size=101`·`sort=foo`·`sort=Latest`·`minPrice=-1`·`minPrice=abc`·`maxPrice=-1`·`closeFrom=2026-13-40`·`closeFrom=2026-12-03T00:00`·`includeClosed=maybe`·`negotiation=maybe` | 각각 400 `INVALID_INPUT`, 서비스 안 부름 |
| 6 | 예외·경계 | 모순 | `minPrice=200`·`maxPrice=100` / `closeFrom=2026-12-05`·`closeTo=2026-12-03` → 400. 같은 값(`min=max`·`from=to`)은 200 | 400이면 서비스 안 부름 |
| 7 | 경계 | 글자 수 | `keyword`·`agency`·`category` 101자 → 400. 100자 + 앞뒤 공백·전각 공백 → 200. `size=1`·`size=100` → 200 | |
| 8 | 정상 | 서비스가 카드 2개(필드 null 섞임)·`collectedAt` 반환 | `GET /api/bids` | `data`에 `items`·`page`·`size`·`totalCount`·`collectedAt`. 카드 키·시각 `+09:00`·null 키 유지 (홈 01.5와 같음) |
| 9 | 예외 | 서비스 예외 | `GET /api/bids` | 500 `INTERNAL_ERROR` |
| 10 | 경계 | — | `page=2147483647` / `page=2147483648` | 200(서비스로 넘어감) / 400 (명세에 없음) |

## 결과
테스트 35건 통과 (전체 485, JDK 17 `--rerun-tasks` spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 3개 중 2개 적용(안 쓰는 `isBlank` 삭제, Swagger 성공 예시 카드에 `budgetAmount`·`noticeKind`), `toSort` if 두 개는 그대로 · 범위 밖 1줄(backlog: `BidSearchCondition` `@Setter`). Red에서 형식 오류 7건(`abc`·날짜 형식·`maybe`·int 초과)은 기존 공통 예외 처리(D-52)가 400을 줘서 처음부터 통과 → 사용자 결정으로 회귀 테스트로 둠. Green이 100자 검사와 서비스가 같은 공백 기준을 쓰도록 `BlankText`(정적 유틸)로 02.3 공백 판정을 옮김 — 리뷰가 범위 안 최소 변경으로 판정, 02.3 테스트 통과. 07에 「공고 검색 `GET /api/bids`」 절 추가.
