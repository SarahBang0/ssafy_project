# FR-BID-07.2 결과 저장 표 2개와 저장소

이슈 #1518 · PR (미정) · 수용 기준 [BID.md 「FR-BID-07.2」](../../requirements/BID.md) · 커밋 Red ff184634 / Green 43281163

## 빈틈 질문

- 07.3 위에 쌓는다 (정리한 줄 `BidOpeningRow`를 저장한다). 사용자 지시(12/14)로 단계 승인 없이 진행한다.
- 모양 (작은 선택 12/14, 기존 `BidChangeSaver`·`bid_summary`를 따름):
  - `bid_opening_result`: `id` BIGINT 자동 증가, `bid_no` VARCHAR(20) `utf8mb4_bin`(공고번호 대소문자 구분, `bid_summary`와 같음) UNIQUE `uk_bid_opening_result_bid_no`, `status` VARCHAR(10) NOT NULL(`OK`·`EMPTY`), `fetched_at` DATETIME NOT NULL(KST). `bid_notice`와 콜레이션이 달라 FK는 걸지 않는다(`bid_summary`와 같음).
  - `bid_opening_row`: `id`, `result_id` FK → `bid_opening_result(id)` ON DELETE CASCADE, `seq` INT NOT NULL, `opening_rank` INT NULL, `company_name` VARCHAR(200) NULL, `business_no` VARCHAR(10) NULL, `bid_amount` BIGINT NULL, `bid_rate` DECIMAL(9,3) NULL, `remark` VARCHAR(200) NULL.
  - 상태는 enum `BidOpeningStatus { OK, EMPTY }`, 읽은 결과는 record `BidOpeningResult(status, fetchedAt, rows)`. 매퍼 `BidOpeningMapper`(+ XML), 저장소 `BidOpeningStore`(`find(bidNo)` → `Optional`, `@Transactional replace(bidNo, status, fetchedAt, rows)` = 그 공고 머리를 지우고(줄은 CASCADE) 새로 넣기).
- 업체명은 샘플에 늘 있지만 없을 수도 있어 NULL을 허용한다 (작은 선택).
- 투찰률은 소수 셋째 자리까지 저장한다(정한 것 12번 `DECIMAL(9,3)`). 넷째 자리 이상 값은 샘플에 없다.
- 운영 DB DDL·runbook은 07.4에서 적는다 (수용 기준 6번).

## 테스트 케이스 표 (2026-12-14, 마지막에 함께 승인)

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 경계 | 저장한 적 없는 공고번호 | 빈 `Optional` | 1 |
| 2 | 정상 | `OK`, 시각 2026-12-14 11:20:00, 줄 3개(순위 1 · 순위 2 · 순위 `null`+금액·투찰률·비고·사업자번호 `null`) 저장 | 같은 공고번호로 읽으면 상태·시각·줄 3개가 저장 순서·값 그대로 (투찰률 88.201은 값 비교) | 2·5 |
| 3 | 경계 | `EMPTY`, 줄 0개 저장 | 읽으면 있음, 상태 `EMPTY`, 줄 빈 목록 | 3 |
| 4 | 정상 | 줄 3개 저장 뒤 같은 공고번호로 `OK` 줄 1개·다른 시각으로 다시 저장 | 줄 1개, 시각 바뀜. 머리는 하나 | 4 |
| 5 | 정상 | 공고 A·B 저장 뒤 A만 다시 저장 | B는 그대로 | 4 |
| 6 | 예외 | A 저장 뒤 A를 다시 저장하는데 줄 하나가 칸에 안 들어감(사업자번호 11자리) | 예외, A는 이전 저장분 그대로 (한 트랜잭션) | 4 |
| 7 | 정상 | `schema.sql`에 표 2개 | H2에서 위 테스트가 돈다 (표가 없으면 실패) | 6 |

## 결과

테스트 6개 통과(케이스 7은 6개가 H2에서 도는 것으로 확인) · 전체 3994 통과 · reviewer ✅ 반려 0 · 구현에서 정한 것: 머리 한 행 타입 `BidOpeningHead`, 넣은 뒤 id는 다시 읽음(useGeneratedKeys 안 씀) · 03-ERD 표 2개는 Green 커밋에 함께 · 리뷰 제안 「동시 첫 저장 UNIQUE 충돌」은 07.4 케이스 12가 다룸, 매퍼 설명 빠짐은 적용 안 함 · 범위 밖 없음
