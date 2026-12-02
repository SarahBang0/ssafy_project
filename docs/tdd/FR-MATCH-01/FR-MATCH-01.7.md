# FR-MATCH-01.7 맞춤 사전규격 응답 조립
이슈 #410 · PR #424 (#422 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-01.7」](../../requirements/MATCH.md) (정한 것 8·11·12·14·15번) · 커밋 Red `91cdc51` / Green `09d5006` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
새로 물은 것 없음. 빈 조건·수집 시각·찜 표시·응답 모양은 정한 것 8·11·12·14·15번에 있다.

지휘자가 정하고 알린 것 (케이스 표와 함께 승인받음):
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 「조건이 모두 비었는지」 보는 코드가 `RecommendedBidService` 안에만 있다 | 따로 빼서 공고·사전규격 서비스가 같이 쓴다. 공고 쪽 동작과 01.4 테스트는 그대로 | 정한 것 8번이 둘에 같은 규칙. 01.6의 키워드 코드와 같은 결정 |
| 클래스 | `match/service/RecommendedPreSpecService.recommend(회원, page, size)` → `match/dto/RecommendedPreSpecResponse(items, page, size, totalCount, collectedAt)` | 공고 쪽과 짝을 맞춤 |
| 찜 표시 | `WatchMapper.findWatchedPreSpecNos(companyId, preSpecNos)`를 더하고 서비스가 `PreSpecSummary.from(…, watched)`로 만든다. 기존 조회는 고치지 않는다 | 정한 것 12번. 공고의 `findWatchedBidNos`와 같은 방식 |

## 테스트 케이스 표 (2026-12-02 승인)
| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | Reader가 A·B 2건, 전체 25건을 줌. `page = 2`·`size = 10` | 카드 2장이 값 그대로(0원·`null` 첨부도 그대로), `page` 2·`size` 10·`totalCount` 25 (기준 1·2) |
| 2 | 정상 | 1번 응답을 JSON으로 바꿈 | 최상위 키는 정확히 `items`·`page`·`size`·`totalCount`·`collectedAt`, 카드 키는 정확히 `preSpecNo`·`title`·`demandAgencyName`·`budgetAmount`·`opinionCloseAt`·`registeredAt`·`attachmentUrl`·`watched` 8개 (`score` 없음, 기준 1) |
| 3 | 경계 | ① 사전규격 수집 기록 12/03 09:00, 공고 수집 기록 12/03 08:00 ② 사전규격 수집 기록 없음 | ① `collectedAt` = 12/03 09:00 ② `null`이고 목록은 정상 (기준 3) |
| 4 | 경계 | 회사 조건이 모두 빔, 수집 기록 있음 | `[]`·0건, `page`·`size`·`collectedAt`은 정상. Reader도 찜 조회도 안 불림 (기준 4) |
| 5 | 경계 | ① 분류만 있음 ② `negotiationOnly`만 `true` ③ 예산 하한 0만 있음 | 셋 다 Reader를 부름 (기준 4) |
| 6 | 정상 | Reader가 A·B를 주고 회사 10은 A만 찜 | A `watched: true`, B `false`. 찜 조회는 회사 10과 [A, B]로 한 번 (기준 5) |
| 7 | 경계 | 조건은 있는데 Reader가 0건 | `[]`·0건, 찜 조회 안 함 (기준 5) |
| 8 | 예외 | 조건 서비스가 401 `UNAUTHORIZED`를 던짐 | 그 예외가 그대로 나가고 Reader 안 불림 (기준 6) |
| 9 | 정상 | 같은 회사 10의 대표(회원 1)와 구성원(회원 2) | 같은 응답 (기준 7) |
| 10 | 경계 | H2 `watch`: 회사 10 대표가 A 찜, 회사 10 구성원이 B를 찜하고 포기(`gave_up_at`), 회사 20이 C 찜, D는 찜 없음, 회사 10의 공고 찜 1건 | `findWatchedPreSpecNos(10, [A, B, C, D])` → A·B (기준 5) |

## 결과
새 테스트 13개(케이스 10개, 3번을 둘로, 5번을 셋으로 나눔) 모두 통과 · 전체 1278 통과 (읽지 못한 결과 XML 1개는 빼고 셈) · spotlessCheck 통과 · Red에서 13개 모두 실패 · reviewer ✅ (반려 0, 리팩터링 제안 없음) · 범위 밖 없음 · 실제 MySQL에서는 아직 안 돌려 봄 (중간 점검 때 확인).
