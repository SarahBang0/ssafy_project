# FR-MATCH-02.1 맞춤 공고 SQL: 키워드별 맞음 글자 · 맞은 분류
이슈 #1230 · PR (미정) (#1236 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-02.1」](../../requirements/MATCH.md) · 커밋 Red 743ddd62 / Green 35bff00d · 빠른 모드 (케이스 표 승인 뒤 끝까지 이어서)

## 빈틈 질문 (케이스 표 전, 2026-12-10)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 따로 물을 빈틈 | - | 없음 | 빈 키워드(`''`)·키워드 1개·분류 `NULL`·20개·대소문자는 `/req` 정한 것 3·5번이 이미 정했다 |
| 행 클래스 칸 이름 (작은 선택, 정한 것) | A `ScoredBidNotice`에 `matchFlags`·`matchedCategory` / B 새 행 클래스 / C 맵으로 받기 | A | 점수 칸을 붙인 같은 클래스에 두 칸만 더한다 (정한 것 구현 메모) |

## 테스트 케이스 표 (2026-12-10 승인)
H2 + `RecommendedBidReader`, 고정 시각 2026-12-03 10:00 KST. 새 테스트 클래스 `RecommendedBidReaderMatchedTest`.

| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 관심 `["AI","클라우드"]`, 공고 「AI 클라우드 구축」「AI 학습」「클라우드 이전」 | 맞춤 조회 | `matchFlags` 각각 `"11"`·`"10"`·`"01"` | 1 |
| 2 | 경계 | 관심 `["AI"]` 1개, 공고 「AI 학습」「AI ai 분석」 | 조회 | 둘 다 `"1"`, SQL 오류 없음 (같은 키워드 두 번도 한 자리) | 2 |
| 3 | 정상 | 관심 `["AI 보안"]`, 공고 「보안 강화 AI 도입」 | 조회 | `"1"` (단어 AND, 순서 무관) | 3 |
| 4 | 정상 | 관심 분류 `["소프트웨어개발"]`, 중분류 「소프트웨어개발」「SOFTWARE」(다름) 공고 + 관심 키워드로 나오는 중분류 `NULL` 공고 | 조회 | 첫 공고 `matchedCategory` = 「소프트웨어개발」, 다른 분류·`NULL` 공고는 `null` | 4 |
| 5 | 정상 | 분류 대소문자: 관심 `["software"]`, 공고 중분류 「Software」 | 조회 | `matchedCategory` = `"Software"` (공고 글자 그대로) | 4·정한 것 5 |
| 6 | 정상 | #1·#4 섞은 데이터 (키워드 2개 + 분류) | 조회 | 모든 행에서 `matchFlags`의 `'1'` 개수 + (`matchedCategory` 있으면 1) = `score` | 5 |
| 7 | 경계 | 관심 키워드·분류 둘 다 없음 (제외 키워드만) | 조회 | `matchFlags` `""`, `matchedCategory` `null`, `score` 0, 오류 없음 | 6 |
| 8 | 경계 | 관심 분류만 저장 / 관심 키워드만 저장 (두 경우) | 조회 | 분류만: `matchFlags` `""` · 키워드만: `matchedCategory` `null` | 6 |
| 9 | 경계 | 관심 키워드 20개 (1·20번째만 공고명에 있음) | 조회 | `matchFlags` 20자리, 1·20번째만 `'1'` | 7 |
| 10 | 회귀 보호 | 기존 `RecommendedBidReader*Test` | 그대로 실행 | 모두 통과 (기존 테스트 수정 없음) | 8 |

## 결과 (2026-12-10)
- 테스트: 새 11개 (#4·#8을 둘씩 나눔, 리더 H2). Red에서 9개 실패(맞음 글자·분류 null), `null`을 기대하는 2개는 껍데기로 통과(Green 뒤 실제 쿼리로 검증). 기존 테스트 수정 없음. 백엔드 전체 3,384 통과 · `spotlessCheck` 통과.
- 구현: `find`에 `match_flags` = `CONCAT('', CASE WHEN (keywordMatch) THEN '1' ELSE '0' END, …)` (키워드 없으면 상수 `''`), `matched_category` = `CASE WHEN categoryMatch THEN bn.category_mid_name END` (분류 없으면 `NULL`). 점수·거르기·정렬·건수 SQL은 그대로.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0. 리팩터링 제안 1개(점수 식과 맞음 글자 식의 같은 반복을 `<sql>` 하나로)는 적용 안 함 — 필수 아님. MySQL 실제 실행은 안 함(표준 문법).
- 막힌 것: `spotlessApply`가 JDK 25 캐시로 `NoSuchMethodError` → JDK 17 + `--rerun-tasks`로 해결 (트러블슈팅 11/28 기록 그대로).
