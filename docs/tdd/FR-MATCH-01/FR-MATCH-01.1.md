# FR-MATCH-01.1 기본 거르기 SQL
이슈 #380 · PR #390 (#386 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-01.1」](../../requirements/MATCH.md) (정한 것 1·5·6번) · 커밋 Red `49277fe` / Green `412742c` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 조회 클래스 모양 (01.3이 같은 클래스를 키움) | A 처음부터 `read(조건, page, size)` → 전체 건수·목록 / B `read(조건)` → 통과한 공고 전부 / C 매퍼만 테스트 (기준 4번을 01.4로) | A | 01.3이 점수·정렬만 더하고 01.1 테스트를 고치지 않는다. 검색 `BidSearchReader`와 같은 모양 |

고른 것은 수용 기준 6번 아래 「→ (12/02 `/tdd` 빈틈 질문)」 줄로 반영했다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 모양 | `match/service/RecommendedBidReader(Clock, RecommendedBidMapper)`·`read(CompanyConditions, page, size)` → `match/dto/RecommendedBidResult(totalCount, items)`, 매퍼 `match/mapper/RecommendedBidMapper`(`count`·`find`), 최신 차수는 `BidNoticeMapper.latestOrdOnly` 재사용 | 검색과 같은 규칙을 같은 모양으로 (MATCH 구현 메모) |
| 지금·협상 코드 | `LocalDateTime.now(clock.withZone(KST))` · `BidSummary.NEGOTIATION_CODE` | 검색과 같다 (정한 것 5·6번) |
| `items` 원소 | 01.1은 `BidNotice`. 테스트는 `List<BidNotice>` 변수에 담지 않고 게터로만 읽는다 | 01.3이 점수를 더한 하위 타입으로 바꿔도 테스트를 고치지 않게 |
| 빈 조건 | Reader는 그대로 조회한다 | 빈 조건 처리는 01.4 서비스 (정한 것 8번) |
| 제외 키워드·예산 | 받기만 하고 쓰지 않는다 | 01.2 |
| 테스트 데이터 | match 테스트 패키지에 넣기 도우미를 따로 둔다 | `BidNoticeFixture`는 패키지 전용, BID 테스트 코드는 고치지 않는다 |

## 테스트 케이스 표 (2026-12-02 승인)
H2에 `bid_notice`를 직접 넣는다. 시계 2026-12-03 10:00 KST, `read(조건, 1, 100)`. 적지 않은 조건은 모두 빈 값·`negotiationOnly=false`. 순서는 01.3이 정하므로 목록은 공고번호 집합으로 비교한다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 예외 | A: `'000'` ACTIVE(마감 전) + `'001'` CANCELED | 읽기 | A 없음, 건수 0 (기준 1) |
| 2 | 정상 | B: `'000'` 「클라우드 구축」 + `'001'` 「클라우드 구축 (정정)」 둘 다 ACTIVE | 읽기 | B 한 행, 차수 `'001'`, 정정본 제목, 건수 1 (기준 2) |
| 3 | 예외 | C: `'000'` 마감 12/04 + `'001'` 마감 12/03 09:59:59 | 읽기 | C 없음, 이전 차수로 대신 나오지 않음 (명세에 없음, 기준 1과 같은 규칙) |
| 4 | 경계 | D1 마감 09:59:59 · D2 10:00:00 · D3 NULL | 읽기 (KST 시계) | D2·D3, 건수 2 (기준 3) |
| 5 | 경계 | 4번 데이터 | UTC 시계 `2026-12-03T01:00Z` | 4번과 같음 (기준 4) |
| 6 | 정상 | E1 `낙030005` · E2 `낙030002` · E3 NULL | `negotiationOnly=true` | E1만, 건수 1 (기준 5) |
| 7 | 정상 | 6번 데이터 | `negotiationOnly=false` | 셋 다, 건수 3 (기준 5) |
| 8 | 정상 | F1 「클라우드 구축」 중분류 「소프트웨어」 · F2 「청사 청소 용역」 중분류 NULL | 관심 `["클라우드"]` + 분류 `["소프트웨어"]` | 둘 다, 건수 2 (기준 6) |
| 9 | 경계 | 통과하는 공고 3개 | `read(조건, 1, 2)` | 목록 2개, 건수 3 (빈틈 질문, 어느 2개인지는 보지 않음) |

## 결과
테스트 9개(케이스 9개) 모두 통과 · 전체 1090 통과 · spotlessCheck 통과 · Green 2번째 시도(첫 시도 컴파일 오류) · reviewer ✅ 승인 (반려 0) · 리팩터링 제안 3개 미적용(KST 상수·SELECT 칸 중복은 backlog 163·144행에 이미 있고 BID 코드를 건드림, `page` 0 이하는 01.5 컨트롤러가 400으로 막음) · `TodayBidReader.KST`가 패키지 전용이라 Reader에 KST 상수를 따로 둠 · 범위 밖 없음 · 막힌 것 없음
