# FR-MATCH-02.4 맞춤 사전규격 응답에 `matchedKeywords`
이슈 #1234 · PR #1250 (#1249 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-02.4」](../../requirements/MATCH.md) · 커밋 Red 51f95967 / Green a39bd213 · 빠른 모드 (케이스 표 승인 뒤 끝까지 이어서)

## 빈틈 질문 (케이스 표 전, 2026-12-10)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 따로 물을 빈틈 | - | 없음 | 짝짓기·빈 값·키 항상·`PreSpecSummary` 불변은 `/req` 정한 것 2·6·8번과 02.2가 이미 정했다 |
| 응답 레코드 이름·칸 순서 (작은 선택, 정한 것) | A `match/dto/RecommendedPreSpecSummary` (`PreSpecSummary` 8칸 + `matchedKeywords`, 순서 `…, watched, matchedKeywords`) / B `PreSpecSummary`를 감싸는 레코드 / C `prespec/dto`에 둠 | A | 공고의 `RecommendedBidSummary`와 같은 방식. 평평한 모양(정한 것 2번) |
| 리더 결과 타입 (작은 선택, 정한 것) | A `RecommendedPreSpecResult`의 항목을 `ScoredPreSpec`으로 바꾸고 기존 서비스·컨트롤러 테스트는 타입·생성자만 고침 / B `PreSpec`으로 두고 서비스에서 캐스팅 / C 결과 레코드를 새로 | A | 캐스팅 없이 타입이 드러난다. 정한 것 10번이 허용한 범위 |
| 짝짓기 규칙 (작은 선택, 정한 것) | A 02.2의 `toKeywordTexts` + 맞음 글자 짝짓기를 다시 씀 / B 사전규격용으로 새로 씀 / C 자바로 제목을 다시 비교 | A | 같은 규칙을 한 곳에 둔다 |

## 테스트 케이스 표 (2026-12-10 승인)
| # | 분류 | 상황 (Given) | 동작 | 기대 (Then) | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 관심 `["AI","보안"]`, 리더가 `matchFlags "10"` | 서비스 `recommend` | `matchedKeywords` = `["AI"]` | 1 |
| 2 | 경계 | 관심 `["AI","  ","보안"]`, `"11"` | 서비스 | `["AI","보안"]` (02.2와 같은 목록으로 짝지음) | 1 |
| 3 | 경계 | 관심 키워드 없음 (예산만 저장), 리더 결과 1건 `""` | 서비스 | `matchedKeywords: []` | 2 |
| 4 | 정상 | 찜한 사전규격에 맞은 키워드 있음 | 서비스 | `watched` true와 `matchedKeywords`가 함께 맞음 | 3·5 |
| 5 | 정상 (연결) | 서비스가 `["AI"]` 한 건, `[]` 한 건을 돌려줌 | `GET /api/pre-specs/recommended` | JSON 항목 키 = `PreSpecSummary` 8칸 + `matchedKeywords` (순서 `…, watched, matchedKeywords`), `[]`도 키가 있음, `score` 키 없음 | 2·3 |
| 6 | 정상 | `PreSpecSummary` 한 건 (사전규격 검색·찜 등이 쓰는 모양) | JSON으로 바꿈 | `matchedKeywords` 키가 없음 | 4 |
| 7 | 회귀 보호 | 기존 `RecommendedPreSpecServiceTest`·`ControllerTest`·`SecurityTest` | 타입·생성자만 고친 뒤 실행 | 기존 기대값 그대로 통과 (`page`·`size`·`totalCount`·`collectedAt`·401·400) | 5·정한 것 10 |

## 결과 (2026-12-10)
- 테스트: 새 6개 (서비스 4 · 컨트롤러 1 · `PreSpecSummary` JSON 1). Red에서 3개 실패(맞은 키워드가 늘 `[]`), 정답이 `[]`인 1개와 키 모양·`PreSpecSummary` 불변을 막는 회귀 보호 2개는 처음부터 통과. 기존 테스트는 사전규격 서비스·컨트롤러의 타입·생성자와 「카드 8개 키 → 9개」(`matchedKeywords` 추가)만 요구사항 변경으로 고침(02.2 선례, 리뷰가 정당하다고 봄). 백엔드 전체 통과 · `spotlessCheck` 통과.
- 구현: 새 레코드 `RecommendedPreSpecSummary`(`PreSpecSummary` 8칸 + `matchedKeywords`), `RecommendedPreSpecResult` 항목을 `ScoredPreSpec`으로. 짝짓기를 `KeywordWords.matchedKeywords` 한 곳으로 옮겨 공고(02.2)·사전규격이 같이 씀(옮긴 코드는 그대로, `KeywordWords` 클래스를 public으로). 07 명세 「맞춤 사전규격」 절·Swagger 예시, MATCH.md 정한 것 14번·01.7 아래에 「→ FR-MATCH-02.4로 바뀜」 한 줄씩(추가만).
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0. 리팩터링 제안 3개(키 순서를 `containsExactly`로, dto → service 의존, 인자 이름 맞추기)는 적용 안 함 — 필수 아님.
