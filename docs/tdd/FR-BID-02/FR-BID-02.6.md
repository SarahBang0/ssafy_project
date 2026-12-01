# FR-BID-02.6 검색 응답 조립
이슈 #133 · PR #180 · 수용 기준 [BID.md 「FR-BID-02.6」](../../requirements/BID.md) · 커밋 Red 7784cf0 / Green cabcf0a · `--fast`(Red 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
새로 물을 빈틈 없음. 응답 모양은 「정한 것」 16번, `page`·`size`·`totalCount`·`collectedAt` 규칙은 수용 기준이 정함. 구조는 홈 01.4(`HomeService`)를 따름 (작은 선택으로 알림).

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 서비스·응답 이름 | `BidSearchService.search` + `dto/BidSearchResponse` / `BidSearchReader`에 합치기 | 새 서비스 + record | 홈(`HomeService`·`HomeResponse`)과 같은 층 나눔. 조회(02.1~02.5)와 조립을 따로 테스트 |
| (작은 선택) `collectedAt` 타입 | `LocalDateTime` / `OffsetDateTime` | `LocalDateTime` | 홈과 같음. `+09:00`은 Jackson 설정 |
| (명세에 없음) 조회가 예외를 던지면 | 그대로 나감 | 그대로 | 02.7에서 500 `INTERNAL_ERROR`가 되는 바탕 |

## 테스트 케이스 표 (2026-12-01 승인)
`BidSearchReader`·`CollectLogMapper`는 가짜.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 조건 `page=2`·`size=10`, 조회가 전체 25건 + 공고 2개(A, B 순), 기준 시각 12/03 08:00 | `search(조건)` | `items` = [A, B]를 `BidSummary.from`으로 바꾼 것 (순서 유지, `watched` false) · `page` 2 · `size` 10 · `totalCount` 25 · `collectedAt` 12/03 08:00 |
| 2 | 정상 | 아무 조건 객체 | `search(조건)` | 조회에 같은 조건 객체가 그대로 넘어감 |
| 3 | 경계 | 기본 조건(`new BidSearchCondition()`) | `search` | `page` 1 · `size` 20 (기본값도 그대로 담음) |
| 4 | 경계 | 기준 시각 없음(`Optional.empty`) | `search` | `collectedAt`만 `null`, 나머지는 정상 |
| 5 | 경계 | 조회 결과 0건 · 빈 목록 | `search` | `items` = 빈 목록(null 아님) · `totalCount` 0 · 정상 응답 |
| 6 | 경계 | 조회가 빈 목록 + 전체 25건 (마지막 쪽 너머) | `search` (`page=4`·`size=10`) | `items` 빈 목록 · `totalCount` 25 그대로 |
| 7 | 예외 (명세에 없음) | 조회가 예외를 던짐 | `search` | 같은 예외가 그대로 나감 (02.7에서 500이 되는 바탕) |

## 결과
테스트 7개 통과 (전체 329, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 0. 케이스 표·Red는 일반 모드로 승인받고, Green·리뷰는 사용자 결정으로 `--fast`로 이어 감.
