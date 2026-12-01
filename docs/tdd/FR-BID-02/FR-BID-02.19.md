# FR-BID-02.19 분류 목록 조립 (서비스)
이슈 #233 · PR #258 (#257 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-02.19」](../../requirements/BID.md) · 결정 [D-61](../../decisions/D-61-분류-선택지-목록-API.md) · 커밋 수용 기준·케이스 표 27680b4 / Red 029bbc0 / Green 3793efa · `--fast`(케이스 표 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 클래스 구조 | A 서비스 하나(Clock·매퍼·수집 로그) / B Reader + Service (검색과 같음) / C 순수 함수 클래스 + 얇은 서비스 | A | 클래스가 가장 적고 수용 기준 「서비스가 매퍼(가짜)로」 그대로. 02.20이 이 서비스를 부른다 |
| (작은 선택) 이름·응답 | `BidCategoryService.read()` · record `BidCategoryResponse(groups, collectedAt)`·`BidCategoryGroup(largeName, count, categories)`·`BidCategoryItem(name, count)` | 그대로 | 정한 것 55번 응답 모양과 같은 이름 |
| (작은 선택) 비교 기준 | `String.compareTo` · `toLowerCase(Locale.ROOT)` | 그대로 | 정한 것 51번 |

## 테스트 케이스 표 (2026-12-01 승인)
매퍼·수집 로그는 Mockito 가짜. 시계 2026-12-03 10:00 KST 고정 (10번만 UTC 존). 매퍼 행은 `(대분류, 중분류, 건수)`.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `(X, SW 및 시스템 개발, 2)`·`(X, sw 및 시스템 개발, 1)` | `read()` | X 묶음에 `SW 및 시스템 개발` 3 한 줄 |
| 2 | 경계 | 같은 두 표기 2·2 | `read()` | 표시 `SW 및 시스템 개발` (사전순 앞) |
| 3 | 정상 | `(X, 임대, 3)`·`(Y, 임대, 1)` | `read()` | X에 「임대」 4, Y 묶음 없음 |
| 4 | 경계 | ① X 2·Y 2 ② X 0·Y 0 ③ 대분류 없음 2·X 2 ④ 대분류 없음 3·X 2 | `read()` | ① X에 4 ② X에 0 ③ X에 4 ④ `largeName` null 묶음에 5 |
| 5 | 정상 | 묶음 합 P 5·Q 5·R 9·null 20 | `read()` | 묶음 순서 R, P, Q, null |
| 6 | 정상 | P 안 (a 2, c 2, b 1) | `read()` | a, c, b |
| 7 | 정상 | 3번 + `(X, SW…, 2)` | `read()` | X 묶음 건수 6 (옮긴 뒤 합) |
| 8 | 정상 | 수집 로그 `2026-12-03T08:00` / 없음 | `read()` | `collectedAt` 그 값 / null |
| 9 | 경계 | 매퍼 행 없음 | `read()` | `groups` 빈 목록, `collectedAt` 그대로 |
| 10 | 경계 | 시계 `2026-12-03T01:00:00Z` (UTC 존) | `read()` | 매퍼에 `now` = `2026-12-03T10:00` |

- 테스트는 4번을 ①~④ 4개, 8번을 2개로 나눠 14개다. 8번의 「수집 로그 없음」은 Red 때 빈 껍데기에서도 통과해(기대가 null) 매퍼 행 하나를 더해 묶음까지 단언하게 강화했다 (02.18 5·6번과 같은 방식).

## 결과
- 테스트 14개 통과 (`BidCategoryServiceTest`), 백엔드 전체 613개 통과 · 리뷰 ✅ (반려 0) · 리팩터링 제안 2개(합산해 하나 고르기 공통 메서드 `pickMost`, `KST` 상수) 적용, Green 커밋에 포함 · 범위 밖: `ZoneId.of("Asia/Seoul")`이 여러 클래스에 따로 있음 → backlog.
