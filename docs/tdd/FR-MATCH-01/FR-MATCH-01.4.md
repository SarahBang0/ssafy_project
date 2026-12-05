# FR-MATCH-01.4 응답 조립 (공고만)
이슈 #383 · PR #405 (#403 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-01.4」](../../requirements/MATCH.md) (정한 것 8·11·12·14번) · 커밋 Red `09d926b` / Green `dad0b5e` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `watched`를 어디서 채우나 (홈·검색·상세는 컨트롤러가 `watchedBidMarker.mark(member, 서비스 응답)`) | A 컨트롤러에서, 홈·검색과 같게 (01.4는 서비스 조립과 마커 메서드를 각각 단위 테스트, 연결은 01.5) / B 서비스 안에서 마커를 부름 / C 서비스가 `WatchMapper`를 직접 | A | 기존 세 화면과 같은 모양, 서비스가 찜을 몰라도 된다, 자르는 순서(`watched`를 `false`로 두기)와도 맞다 |

고른 것은 수용 기준 01.4 7번 아래와 01.5 6번 아래 「→ (12/02 … 빈틈 질문)」 줄로 반영했다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 서비스·응답 모양 | `match/service/RecommendedBidService.recommend(AuthMember, page, size)` → `match/dto/RecommendedBidResponse(preSpecs, items, page, size, totalCount, collectedAt)`, `preSpecs`는 `List<PreSpecSummary>`(지금은 늘 `[]`) | 07 「맞춤 목록」 칸 순서, 01.6이 `PreSpecSummary`를 재사용 |
| 카드 레코드 | `match/dto/RecommendedBidSummary`: `BidSummary` 10칸 같은 이름·순서(JSON `isNegotiation` 포함) + `score` | 정한 것 14번 (기존 `BidSummary`에는 `score`를 더하지 않는다) |
| 빈 조건 판정 | 서비스 안: 키워드·분류 모두 `[]`, 예산 둘 다 `null`, `negotiationOnly=false`. 예산 `0`은 값이 있는 것 | 정한 것 8번 |
| 찜 표시 | `WatchedBidMarker.mark(AuthMember, RecommendedBidResponse)` 추가 | 정한 것 12번, #386 리뷰에서 예진 동의 |
| 테스트 | Mockito (`BidSearchServiceTest`와 같은 방식). 서비스 `match/service/RecommendedBidServiceTest`, 마커는 새 파일 `watch/service/WatchedBidMarkerRecommendedTest` | 기존 마커 테스트는 고치지 않는다 |

## 테스트 케이스 표 (2026-12-02 승인)
조건 서비스·Reader·수집 기록·`WatchMapper`는 가짜. 회원 대표 1·구성원 2(회사 10), 다른 회사 회원 3(회사 20).

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 관심 `["AI"]`, Reader가 건수 25 + A(점수 2, 협상 `낙030005`)·B(점수 0) 반환 | 대표 `recommend(2쪽, 10)` | `preSpecs []` · `items` A·B(공고 칸 그대로, `isNegotiation` A true·B false, `watched` false, `score` 2·0) · `page` 2 · `size` 10 · `totalCount` 25. Reader는 (조건, 2, 10)으로 불림 (기준 1·2) |
| 2 | 정상 | 1번의 카드 하나 | Jackson으로 JSON 변환 | 키가 정확히 `bidNoticeNo·bidNoticeOrd·title·demandAgencyName·estimatedPrice·budgetAmount·closeAt·noticeKind·isNegotiation·watched·score` (기준 1, 정한 것 14번) |
| 3 | 정상 | 마지막 수집 성공 12/02 08:00 / 기록 없음 | `recommend` | `collectedAt` 그 시각 / `null`이고 목록은 정상 (기준 3) |
| 4 | 경계 | 조건이 모두 빔 | `recommend(1, 20)` | `items []`·`preSpecs []`·`totalCount 0`·`page 1`·`size 20`·`collectedAt` 정상, Reader는 안 불림 (기준 4) |
| 5 | 경계 | `negotiationOnly`만 true / 분류만 / `budgetMin=0`만 | `recommend` | 셋 다 Reader가 불림 (기준 4, 하나라도 있으면 빈 조건 아님) |
| 6 | 예외 | 조건 서비스가 401 `UNAUTHORIZED`를 던짐 | `recommend` | 같은 예외가 그대로 나감, Reader는 안 불림 (기준 6) |
| 7 | 정상 | 구성원 2 | `recommend` | 조건을 회원 2의 id로 읽음, 대표와 같은 조건이면 같은 응답 (기준 7) |
| 8 | 정상 | 응답 `items` A·B, 회사 10은 A만 찜 | 마커 `mark(회원 1, 응답)` | `findWatchedBidNos(10, [A, B])` 한 번, A true·B false, 나머지 칸(`preSpecs`·`page`·`size`·`totalCount`·`collectedAt`·`score`) 그대로 (기준 5) |
| 9 | 경계 | `items []` / 회사 20 회원 3 | 마커 `mark` | 빈 목록이면 조회 없이 그대로 (검색과 같음) / 회원 3은 회사 20으로 조회 (기준 7, 다른 회사 찜이 섞이지 않음) |

## 결과
테스트 13개(케이스 9개, 3·5·9번을 나눔: 서비스 10 · 마커 3) 모두 통과 · 전체 1126 통과 · spotlessCheck 통과 · 회귀 보호 없음(13개 모두 Red에서 기능 미구현으로 실패) · Green 1회 · reviewer ✅ 승인 (반려 0) · 리팩터링 제안 없음(빈 조건 판단은 Reader가 빈 조건도 조회하도록 정해 둬서 서비스 한 곳뿐) · 빈 조건이어도 `collectedAt`은 기준 시각을 내려준다(implementer가 정함, 케이스 4와 맞음) · 범위 밖 없음 · 막힌 것 없음

## 12/02 요구사항 변경: `preSpecs` 칸 빼기 (다시 고침)
12/02 화면 구조 변경(맞춤 목록은 공고만, 사전규격은 마이페이지 대시보드·새 API `GET /api/prespecs/recommended`)으로 기준 1·범위 밖이 바뀌었다 (`/req` 변경 PR #412, MATCH 정한 것 15번). 이미 승인된 PR #405를 다시 고친다 (사용자 결정 「지금 #405·#408 고쳐 다시 리뷰」).

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| Red 방법 | 테스트는 새 모양(칸 5개) 생성자로 바꾸고, 껍데기는 레코드에 5개짜리 생성자만 더한다 (`preSpecs`는 남김). 10·11번만 「`preSpecs` 키가 남아 있음」으로 실패 | 컴파일은 되고 기능 미구현 이유로만 실패하게 |
| 기존 1·4·8번 | `preSpecs` 단언 줄만 뺀다 | 요구사항 변경이라서 빼는 것이지 통과시키려는 수정이 아님. 나머지 단언은 회귀 보호 |

### 테스트 케이스 표 (2026-12-02 승인, 변경분)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 10 | 정상 (새) | 1번 응답 (카드 A·B, 25건, 2쪽·10개) | Jackson으로 응답 전체를 JSON 변환 | 최상위 키가 정확히 `items`·`page`·`size`·`totalCount`·`collectedAt` 5개, `preSpecs` 없음 (기준 1) |
| 11 | 경계 (새) | 4번 빈 조건 응답 | JSON 변환 | 같은 5개 키, `items []`·`totalCount 0` (기준 1·4) |
| 1·4·8 | 회귀 보호 (고침) | 기존 그대로 | 기존 그대로 | 기존 단언에서 `preSpecs` 줄만 뺀다, 나머지는 그대로 통과 |

### 결과 (변경분)
커밋 Red `4e57d44` / Green `39f90bc` · 새 테스트 2개(10·11번)는 Red에서 기능 미구현(`preSpecs` 키 남음)으로 실패, 기존 1·4·8번은 `preSpecs` 단언만 빼고 회귀 보호로 통과 · 두 테스트 클래스 15개 통과 · 전체 1160 통과 · spotlessCheck 통과 · Green 1회 · reviewer ✅ (반려 0, 리팩터링 제안 없음) · 범위 밖 없음. Swagger 예시의 `preSpecs`는 컨트롤러가 있는 01.5(#408)에서 고친다.
