# FR-MATCH-02.2 맞춤 공고 응답에 `matchedKeywords` · `matchedCategory`
이슈 #1231 · PR #1248 (#1247 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-02.2」](../../requirements/MATCH.md) · 커밋 Red 286f92bd / Green fe7d4097 · 빠른 모드 (케이스 표 승인 뒤 끝까지 이어서)

## 빈틈 질문 (케이스 표 전, 2026-12-10)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 공백뿐인 키워드가 저장돼 있으면 짝짓기가 밀리나 (작은 선택, 정한 것) | A SQL에 넘긴 목록과 같은 규칙(`KeywordWords`, 공백뿐인 키워드 뺌)을 거친 목록과 짝짓기 / B 저장 목록 그대로 짝짓기 / C 공백뿐인 키워드가 있으면 예외 | A | SQL의 `'1'`·`'0'` 자리는 공백뿐인 키워드를 뺀 목록 순서다. 같은 목록이어야 순서가 어긋나지 않는다 (USER-04가 저장 때 정리해 실제로는 드묾) |
| 응답 칸 순서 (작은 선택, 정한 것) | A `…, watched, score, matchedKeywords, matchedCategory` / B `score` 앞 / C `watched` 앞 | A | 기존 칸 뒤에 더해 기존 키 순서를 바꾸지 않는다 |

## 테스트 케이스 표 (2026-12-10 승인)
| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 관심 `["AI","클라우드","Ai보안"]`, 리더가 `matchFlags "101"` | 서비스 `recommend` | `matchedKeywords` = `["AI","Ai보안"]` (저장 글자·순서 그대로) | 1 |
| 2 | 경계 | 관심 2개, `matchFlags` `""` / `null` (값 2개) | 서비스 | 둘 다 `[]` | 2 |
| 3 | 경계 | 관심 3개·`"1"`(짧음) / 관심 1개·`"11"`(김) (값 2개) | 서비스 | `["첫 키워드"]` / `["그 키워드"]`, 예외 없음 | 2 |
| 4 | 정상 | 리더 결과 2건: ① `""`·분류 「소프트웨어개발」 ② `"1"`·분류 `null` | 서비스 | ① `[]`·`"소프트웨어개발"` ② `["AI"]`·`null` | 3 |
| 5 | 경계 | 관심 키워드·분류 없음 (제외 키워드만), 리더 결과 1건 | 서비스 | `[]`·`null` | 4 |
| 6 | 경계 | 관심 `["AI","  ","보안"]` (공백뿐 하나), `matchFlags "11"` | 서비스 | `["AI","보안"]` (SQL과 같은 목록으로 짝지음) | 2·정한 것 |
| 7 | 정상 | 찜한 공고(`watched` true)에 맞은 조건이 있음 | 서비스 (`WatchedBidMarker` 거친 뒤) | `watched` true이고 `matchedKeywords`·`matchedCategory`가 그대로 | 6 |
| 8 | 정상 (연결) | 서비스가 `["AI"]`·`null` 한 건, `[]`·`"소프트웨어개발"` 한 건을 돌려줌 | `GET /api/bids/recommended` | JSON 두 키가 늘 있음 (`[]`·`null`도), 항목 키 순서 `…, watched, score, matchedKeywords, matchedCategory` | 5 |
| 9 | 회귀 보호 | 기존 `RecommendedBidServiceTest`·`ControllerTest`·`WatchedBidMarkerRecommendedTest` | 생성자 인자만 고친 뒤 실행 | 기존 기대값 그대로 통과 (구성원 같은 결과 포함) | 6·7·정한 것 10 |

## 결과 (2026-12-10)
- 테스트: 새 10개 (서비스 9 · 컨트롤러 1). Red에서 6개 실패, 껍데기 기본값(`[]`·`null`)과 같은 2개와 JSON 키 연결 1개는 처음부터 통과(Green 뒤 실제 짝짓기로 검증). 기존 테스트는 생성자 인자 3곳과 「카드 JSON 키 11개 → 13개」(두 칸 추가)만 요구사항 변경으로 고침(BID-01.23 선례, 리뷰가 정당하다고 봄). 백엔드 전체 3,394 통과 · `spotlessCheck` 통과.
- 구현: `KeywordWords.toKeywordTexts`(SQL과 같은 규칙으로 공백뿐인 키워드를 뺀 원문 목록), `RecommendedBidSummary.from(n, 키워드)`가 `matchFlags`의 `'1'` 자리를 짝지음(`min(길이)`까지, `null`·`''`면 `[]`). 07 명세 BidSummary 표·맞춤 목록 절, 컨트롤러 Swagger 예시에 두 칸.
- 리뷰: ✅ 승인, 반려 1회(Swagger `@ExampleObject` 예시에 두 칸 빠짐 → 고침). Red 이후 테스트 변경 없음, 범위 밖 0. 리팩터링 제안 2개(쓰지 않는 `from(n)` 한 인자, `toKeywordTexts`·`toKeywordWords` 두 번 순회)는 적용 안 함 — 동작 영향 없음.
