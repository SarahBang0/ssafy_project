# FR-BID-02.35 사전규격 검색: 조건 · 쪽 나누기 · 응답 조립

이슈 #1711 · PR #1721 (#1720 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-02.35」](../../requirements/BID.md) · 커밋 Red 875554c8 (+ 기대값 고침 1d2983e4) / Green c26f0f43

## 빈틈 질문

- 빈틈은 `/req`(12/21)에서 정했다: BID.md FR-BID-02 정한 것 19·22·23·25번, D-117. 공고 검색 정한 것 6·8·9·10·13번과 같은 규칙.
- 모양 (작은 선택 12/21): 02.34의 `PreSpecSearchCondition`에 `keyword`·`agency`·`minPrice`·`maxPrice`·`closeFrom`·`closeTo`를 더한다. 낱말 나누기·날짜 경계는 공고의 `SearchParams`를 다시 쓴다. 응답은 `PreSpecSearchService.search(조건)` → `PreSpecSearchResponse(items, page, size, totalCount, collectedAt)`, 한 줄은 찜 목록과 같은 `PreSpecSummary`(키 8개)를 다시 쓴다.
- 테스트 수: 수용 기준이 값을 하나하나 적어 값별로 세면 약 18개다 (D-83 10개 초과, 대부분 `@ParameterizedTest` 값, 12/21 지은 「값 목록 그대로」).

## 테스트 케이스 표 (2026-12-21 승인)

`PreSpecSearchReaderFilterTest` (`@MybatisTest` + H2, 고정 시계 2026-12-03 10:00 KST) + `PreSpecSearchServiceTest` (가짜).

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 사업명 「스마트 시스템 구축」 · 「시스템 통합 구축」 · 「ICT 서비스」 · 「100% 국산」 · 「1000 장비」 · 「axb」, 수요기관만 「시스템」인 것 | `keyword` 「구축  시스템」 · 「ict」 · 「100%」 · 「a_b」 | 「시스템 통합 구축」·「스마트 시스템 구축」 / 「ICT 서비스」 / 「100% 국산」만 / 0건. 수요기관만 맞는 것은 안 나옴 |
| 2 | 경계 | 1과 같음 | `keyword` 「시스템　구축」(전각 공백) · 공백뿐 | 두 낱말 AND / 조건 없음 |
| 3 | 정상 | 수요기관 「서울특별시」 · 「서울 특별시」 · NULL, 발주기관만 「서울시」 | `agency` 「서울」 · 「서울  특별시」 | 「서울특별시」·「서울 특별시」 / 0건 |
| 4 | 경계 | 예산 100,000,000 · 99,999,999 · 2 · 1 · 0 · NULL | `minPrice=100,000,000` / `maxPrice=2`만 / `minPrice=maxPrice=2` / `minPrice=0` | 100M만 / 2만 / 2만 / 1 · 0 · NULL은 빠짐 |
| 5 | 경계 | 마감 12/02 23:59:59 · 12/03 00:00:00 · 12/31 23:59:59 · 2027-01-01 00:00:00 · NULL | `includeClosed=true` + `closeFrom=12-03` / `closeTo=12-31`만 | 12/03 00:00 · 12/31 23:59:59 · 2027-01-01 / 12/02 · 12/03 · 12/31 (승인한 표는 `closeFrom`만 줄 때 2027-01-01을 빠뜨렸다. 정한 것 10번대로 고쳐 씀, 12/21) |
| 6 | 경계 | 마감 12/01 · 12/02 · 12/04 | `closeFrom=12-01`, `includeClosed=false` / `true` | 12/04만 / 3건 |
| 7 | 정상 | 네 조건 모두 맞는 1건 + 한 조건씩만 어긋난 4건 | 네 조건 모두 | 맞는 1건만. 모두 안 맞으면 빈 목록 · 0 |
| 8 | 경계 | 25건 | `size=10`, `page=3` · `4` · `2147483647` | 5건 / 빈 / 빈, `totalCount` 25. 1~3쪽을 이으면 전체 순서 |
| 9 | 정상 | (가짜) 조회 2건(하나는 `spec_doc_url` NULL), 마지막 수집 12/03 08:00 | `search(page=2, size=8)` | `page` 2 · `size` 8 · `totalCount` 그대로 · `collectedAt` 그 시각 · 키 8개, `attachmentUrl` null, `watched` 모두 false |
| 10 | 경계 | (가짜) 수집 기록 없음, 0건 | `search(기본)` | `collectedAt` null, 빈 목록 · 0 |

## 결과

테스트 11개 통과(관련 클래스 200개 통과, 전체는 02.36 리뷰에서 한 번) · reviewer ✅ 승인(반려 0) · 리팩터링 제안 없음 · 범위 밖 없음 · SQL은 H2로만 돌렸다.
- Red 뒤 테스트를 한 번 고쳤다 (1d2983e4, 12/21 지은 승인): test-writer가 기관 「서울  특별시」 기대값을 수용 기준 2번(0건)과 반대로 「서울특별시」·「서울 특별시」 2건으로 썼고, implementer가 멈춰 보고했다.
- 처음부터 통과한 3개는 회귀 보호로 본다: 마감일+마감 지난 것 포함(02.34 숨김이 이미 동작, 마감일 시작 조건은 5번이 따로 검사), 쪽 나누기 2개(02.34에서 만듦).
- 공고의 `SearchParams` 클래스와 메서드 4개를 public으로 열었다 (로직 그대로, 복사하면 같은 규칙이 두 군데 생겨서).
