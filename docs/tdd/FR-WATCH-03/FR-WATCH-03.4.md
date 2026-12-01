# FR-WATCH-03.4 내 찜 목록에 사전규격 찜 포함
이슈 #285 · PR #314 (01.2 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-03.4」](../../requirements/WATCH.md) · 커밋 Red f32f93a (+ 03.1 [9] 변경 6244eda) / Green d868119 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 7줄과 WATCH 정한 것 4번이 항목 모양·섞인 정렬을 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| `PreSpecSummary` 자리 | 새 `prespec/dto` 패키지에 둔다. `WatchItem.preSpec` 타입을 `Object`에서 `PreSpecSummary`로 바꾼다 | MATCH-01(맞춤 목록)도 같은 DTO를 쓴다 |
| 쿼리 | 공고 찜과 사전규격 찜을 `UNION ALL` 한 쿼리로 합치고, 03.3 조각 `closeSortColumns`로 같은 정렬 값을 만들어 바깥에서 `ORDER BY`·`LIMIT` | 수용 기준 3번 「DB에서 한 쿼리」 |
| 03.3 테스트 | 고치지 않는다 | 수용 기준 7번 |
| MySQL 차이 | 같은 UNION 쿼리를 로컬 MySQL에서 읽기 전용으로 돌려 본다 | H2가 못 잡는 문법·문자셋 차이 |
| 브랜치 | 01.2 위에 쌓는다 | 사전규격 찜 행을 만드는 API가 01.2 |
| #306·#308 리뷰 참고 | `noticeColumns`는 `HomeBidMapper`의 같은 조각을 include로 쓴다. 「요청당 now 1번」은 `WatchListService` 단위 테스트(목 `Clock`)로도 본다 | 목록 쿼리·서비스를 다시 쓰는 세부라 여기서 함께 한다 |

## 테스트 케이스 표 (2026-12-01 승인)
고정 시계 2026-12-03 10:00 KST

| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 사전규격 찜 1개 | `{ targetType: PRE_SPEC, bid: null, preSpec: {preSpecNo·title·demandAgencyName·budgetAmount·opinionCloseAt·registeredAt·attachmentUrl·watched true}, memo, stage, gaveUpAt, closeAt = opinionCloseAt, closed, canceled: false }` |
| 2 | 정상 | `attachmentUrl` | `spec_doc_url` 값 |
| 3 | 정상 | 공고·사전규격 섞어 마감 여럿 | 03.3 규칙으로 한 줄 정렬 |
| 4 | 경계 | 공고와 사전규격 같은 마감 | `watch.id` 큰 쪽 먼저 |
| 5 | 경계 | 의견 마감 정각 / 1초 전 / null | `closed` false·마감 전 맨 앞 / `closed` true / `closed` false·맨 뒤 |
| 6 | 정상 | 공고 2 + 사전규격 2, `size=3` | 1쪽 3건·2쪽 1건, `totalCount` 4, 이어 붙이면 전체 순서 |
| 7 | 정상 | 다른 회사 사전규격 찜 | 안 나옴, `totalCount`에 없음 |
| 8 | 정상 | 포기한 사전규격 찜 | 나옴, `gaveUpAt` |
| 9 | 정상 | 본공고 연결된 사전규격 | 사전규격 카드로 나옴 |
| 10 | 회귀 | 03.1~03.3 테스트 | 고치지 않고 통과 |
| 11 | 정상 | 요청당 now 1번 | 세는 시계 1 |
| 12 | 확인 | 로컬 MySQL | 같은 UNION SELECT 읽기 전용 실행 |
| 13 | 변경 | (Green 중 발견, 2026-12-01 승인) 03.1 `WatchListTest` [9] 「사전규격 찜은 items·totalCount에 없다 (03.4 전)」 | 「사전규격 찜도 든다」로: 두 항목·각 `targetType`·`totalCount` 2 (`6244eda`) |

## 결과
테스트 15/15 통과 (`WatchListPreSpecTest` 13·`WatchListServiceTest` 1 + 03.1 [9] 변경. Red 실패 12개, 7번 「다른 회사 안 나옴」과 서비스 단위 테스트는 처음부터 통과, 백엔드 전체 836) · Green 1회 · 리뷰 ✅ 반려 0
- 쿼리: `UNION ALL` 두 갈래가 상대 테이블을 `LEFT JOIN … ON 1 = 0`으로 붙여 같은 칼럼 목록을 고른다 (`CAST(NULL …)` 없이 칼럼 수·순서·타입이 같다). 두 갈래가 03.3 조각 `closeSortColumns`(공고 `bn.close_at`, 사전규격 `ps.opinion_close_at`)를 같이 쓰고, 바깥에서 `ORDER BY sort_zone, sort_key, watch_id DESC LIMIT … OFFSET`. 건수는 두 갈래 합
- 매핑: `WatchBidRow` → `WatchRow`(`targetType`·`bid`·`preSpec` association `columnPrefix="ps_"`). `PreSpecSummary.from(PreSpec, watched)`는 `prespec` 패키지에 둬서 MATCH-01도 쓴다
- #306 약속: `noticeColumns`를 `HomeBidMapper.noticeColumns` include로 바꾸고 watch 쪽 복사본을 지웠다 (27칸·순서·별칭이 글자까지 같음을 확인). #308 약속: `WatchListServiceTest`(목 `Clock`)가 `instant()` 1번을 본다
- 로컬 MySQL 8.4 확인 (읽기 전용, 회사 9001 공고 찜 4·사전규격 찜 1): 한 줄로 정렬되고(의견 마감이 가장 빠른 사전규격이 맨 앞) 건수 5. 결과 칼럼 타입이 DATETIME·BIGINT로 유지된다
- 리뷰 참고: ① 서비스 단위 테스트는 빈 결과일 때만 `Clock` 횟수를 본다 ② `ck_watch_target`은 두 번호가 모두 있는 행을 허용한다 (API로는 못 만듦, 수동 SQL이면 두 줄로 나옴)
