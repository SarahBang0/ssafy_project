# FR-PLAN-01.2 보드 closed·canceled·칸 안 정렬
이슈 #333 · PR (미정) (#362 위에 쌓음) · 수용 기준 [PLAN.md 「FR-PLAN-01.2」](../../requirements/PLAN.md) · 결정 D-37 · 커밋 Red af6d207 / Green f35baab · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
수용 기준 5줄과 PLAN 정한 것 5·27번이 계산·정렬 규칙과 경계를 정했다. 재사용 방식은 지휘자가 정해 케이스 표와 함께 승인받았다:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 정렬 코드 재사용 (「WATCH-03.3 정렬 부분을 `LIMIT`·`OFFSET` 없이」) | 내 찜 `WatchListMapper.closeSortColumns`(3그룹 키 `sort_zone`·`sort_key`)를 include하고 `ORDER BY sort_zone, sort_key, watch.id DESC` | 같은 SQL 조각이라 내 찜과 보드 순서가 어긋나지 않는다 |
| `closed` 계산 자리 (「WATCH-03.2 계산을 쓴다」) | 같은 키에서 `sort_zone = 1`(마감 지난 그룹)이면 `closed` | `closeAt < now`, 정각은 마감 전, null은 false가 3그룹 정의와 같다. 정렬과 칩이 어긋날 수 없다 |
| `now` | 서비스가 `Clock`을 KST 벽시계로 바꿔 요청당 한 번 읽고 SQL에 `#{now}`로 넘긴다. SQL `NOW()` 금지 | 수용 기준 1번, `WatchListService`와 같은 방식 |
| 01.1의 임시 기대 | 01.1 케이스 2(`watch.id` 내림차순)·9(`closed`·`canceled` false)를 이번 규칙으로 바꾼다 (케이스 7) | 01.1이 「01.2가 바꿈」으로 둔 임시 값 |
| 브랜치 | 01.1(#362) 위에 쌓는다 | 같은 `PlanBoardMapper`·`PlanBoardService`를 고친다 |

## 테스트 케이스 표 (2026-12-02 승인)
H2: 테스트 시계는 UTC 존 `2026-12-03T01:00:00Z` = KST 2026-12-03 10:00:00. 공고 `CANCELED`는 차수 000 ACTIVE·001 CANCELED(최신)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 경계 | 공고 찜 4건: 마감 KST 09:59:59 / 10:00:00(정각) / 10:00:01 / 마감 없음 | `closed` true / false / false / false. 순서 10:00:00 → 10:00:01 → 09:59:59 → 마감 없음. 시계가 UTC 존이어도 KST로 비교 |
| 2 | 정상 | 취소 공고(최신 차수 `CANCELED`) 찜, 일반 공고 찜 | `canceled` true / false |
| 3 | 정상 | 취소이면서 마감 지난 공고 찜 | `canceled` true, `closed` true (취소여도 `closed`는 마감으로) |
| 4 | 정상 | 마감 +2일·+1일, 지난 −1일·−3일, 마감 없음 1건 (찜 순서를 섞어 넣음) | +1일 → +2일 → −1일 → −3일 → 마감 없음 |
| 5 | 경계 | 같은 마감(마감 전) 3건, 같은 마감(지난 것) 2건, 마감 없음 2건 | 그룹 안에서 `watch.id` 내림차순 |
| 6 | 정상 | 단계 NOTICE·PREP·BID·RESULT가 섞인 찜 | 칸으로 나누지 않고 마감 기준 한 줄 순서. 같은 칸끼리 골라도 마감순 |
| 7 | 바꿈 | 01.1 케이스 2(`watch.id` 내림차순)·9(`closed`·`canceled` false)의 임시 기대 | 01.2 규칙으로: 2는 마감순, 9는 마감 지난 공고 `closed` true·취소 공고 `canceled` true |

## 결과
테스트 18/18 통과 (`PlanBoardSortTest` 6 + `PlanBoardTest` 12, 백엔드 전체 922) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 미적용(`KST` 상수가 `WatchListService`와 겹침 → `watch` 코드를 건드려야 해서 보류)
- Red 뒤 테스트 변경 1건 (`9a2a02b`, 사용자 승인): 매퍼가 `findBoard(companyId, now)`가 되어 01.1 케이스 5의 검증을 `findBoard(anyLong(), any())`로 맞췄다. 「요청당 한 번」은 그대로. Green이 시그니처를 바꾸려다 이 줄이 컴파일되지 않아 멈췄고, 대안(ThreadLocal로 `now` 전달·Red 다시 만들기) 대신 이 한 줄을 골랐다
- SQL: 안쪽에서 `closeSortColumns`(`sort_zone`·`sort_key`, `#{now}`)를 다른 네임스페이스에서 include, 바깥에서 `closed = sort_zone = 1`·`canceled = bid_status = 'CANCELED'`, `ORDER BY sort_zone, sort_key, watchId DESC`
- 로컬 MySQL 8.4(`ONLY_FULL_GROUP_BY`)에서 같은 SQL을 읽기 전용으로 실행해 더미 카드 3장의 순서·체크리스트 집계·`closed`·`canceled`(0/1)를 확인했다
