# FR-BID-02.34 사전규격 검색: 기본 조회 · 숨김 · 정렬

이슈 #1710 · PR (미정) (요구사항 PR #1714 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-02.34」](../../requirements/BID.md) · 커밋 Red 53ee5531 / Green f070874b

## 빈틈 질문

- 빈틈은 `/req`(12/21)에서 정했다: BID.md FR-BID-02 정한 것 19~26번, D-117. 02.34 → 02.35 → 02.36을 쌓아서 한 번에 한다 (빠른 모드, 12/21 지은).
- 모양 (작은 선택 12/21): `prespec` 패키지에 `PreSpecSearchCondition` · `PreSpecSearchReader.read(조건)` → `PreSpecSearchResult(totalCount, items)` · `PreSpecSearchMapper`(+XML). 정렬은 공고의 `BidSort`를, 낱말 나누기·날짜 경계는 `SearchParams`를 다시 쓴다. 숨김·마감 조건은 맞춤 사전규격 SQL과 같은 글자.

## 테스트 케이스 표 (2026-12-21 승인)

`PreSpecSearchReaderTest` (`@MybatisTest` + H2, 고정 시계 2026-12-03 10:00 KST).

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) |
|---|---|---|---|---|
| 1 | 경계 | 의견 마감 09:59:59 · 10:00:00 · NULL | 조건 없음 | 10:00:00 · NULL만, `totalCount` 2 |
| 2 | 경계 | 1과 같음 | `includeClosed=true` | 3건 모두 |
| 3 | 경계 | 시계 2026-12-03T15:30Z(KST 12/04 00:30), 마감 12/04 00:00:00 · 12/04 01:00 | 조건 없음 | 01:00만 |
| 4 | 정상 | `bid_notice_nos` 있음 1건 · NULL 1건 (둘 다 마감 지남) | `includeClosed=true` | NULL인 것만 |
| 5 | 정상 | 등록 12/03 09:00(A) · 12/02(B) · 12/03 08:00 C · D(C<D) · NULL(E) | `LATEST` | A, C, D, B, E |
| 6 | 정상 | 마감 12/05 · 12/03 10:00 · 12/04 · 12/02 · 11/30 · NULL | `CLOSE_AT`, `includeClosed=true` | 10:00, 12/04, 12/05, 12/02, 11/30, NULL |
| 7 | 정상 | 6과 같음 | `CLOSE_AT`, 기본 | 10:00, 12/04, 12/05, NULL |
| 8 | 정상 | 예산 120,000,000 · 50,000,000 · 2 · 1 · 0 · NULL | `PRICE` | 120M, 50M, 2, 그다음 1 · 0 · NULL은 번호 오름차순 |
| 9 | 정상 | 5와 같음 | 정렬 안 줌 | 5와 같은 순서 |

## 결과

테스트 9개 통과(관련 클래스 188개 통과, 전체는 02.36 리뷰에서 한 번) · reviewer ✅ 승인(반려 0) · 리팩터링 제안 3개(KST 상수 공용화, 정렬 분기 방식 맞추기, find 칸) 적용 안 함 · `PreSpecSearchCondition`의 Lombok `@Setter`는 기존 `BidSearchCondition`을 따른 것(backend/CLAUDE.md는 금지) → backlog · 범위 밖 없음 · SQL은 H2로만 돌렸다.
