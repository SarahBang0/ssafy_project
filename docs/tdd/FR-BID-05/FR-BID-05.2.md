# FR-BID-05.2 타임라인 서비스
이슈 #820 · PR (미정, FR-BID-05.1 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-05.2」](../../requirements/BID.md) · Red `52770d04` / Green `82dd8dec` · `--fast` (지은 12/07 「BID-05.1~05.5 순서대로 TDD, PR은 마지막에 승인」)

## 빈틈 질문 (케이스 표 전, 2026-12-07)
사람에게 물을 빈틈은 없었다. 작은 구현 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- 새 매퍼 `BidChangeReadMapper.findOrds(bidNo)` → `List<BidOrdRow>` (정한 것 3번 「새 매퍼」). 변경 행은 기존 `BidChangeMapper.findByBidNo`를 고치지 않고 부른다.
- 서비스 `BidChangeTimelineService.getTimeline(bidNo)` → `BidChangeTimelineResponse(bidNoticeNo, steps, collectedAt)`. `steps`의 `changedAt`·`collectedAt`은 `LocalDateTime`으로 두고 `+09:00`은 기존 `JacksonConfig`가 붙인다 (상세와 같다). 일시 값(`CLOSE_AT`·`OPEN_AT`의 `oldValue`·`newValue`)은 문자열이라 서비스가 끝에 `+09:00`을 붙인다.
- 응답 `bidNoticeNo`는 찾은 공고의 DB 번호 (정리된 값).

## 테스트 케이스 표 (2026-12-07, `--fast`)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | `" r26bk01736987 "`, 가짜 찾기·매퍼 | 찾기는 받은 값 그대로, 차수·변경 행 조회는 `R26BK01736987`로. `bidNoticeNo` `R26BK01736987` |
| 2 | 예외 | 찾기가 400·404를 던짐 | 그대로 전파, 차수·변경 행 매퍼를 부르지 않음 |
| 3 | 정상 | 최신 차수 취소(000 → 001 취소) | 예외 없음, `steps: []` |
| 4 | 정상 | 000·001, 변경 행 없음 / 000 하나 | `steps` 1개 `changes: []` / `steps: []` |
| 5 | 정상 | `CLOSE_AT` `2026-10-20T10:00:00` → `2026-11-11T10:00:00`, `OPEN_AT` 앞 `null`, `ESTIMATED_PRICE` `"1401818182"`, `TITLE`·첨부 이름 | 일시만 `…+09:00`, `null`은 `null`, 나머지 그대로 |
| 6 | 정상 | `collectedAt` 있음 / 없음 | 그 값 / `null`, 나머지 정상 |
| 7 | 정상 (H2 매퍼) | 공고 A에 000·001(취소)·002, 등록 시각 하나 NULL, 공고 B 차수 섞음 | A의 세 차수만 `bidOrd`·`status`·`registeredAt`(NULL 포함)으로 |

## 결과
새 테스트 8개(서비스 7: 케이스 2는 404·400 둘로 · 매퍼 H2 1), 모두 처음에는 실패. `bid.*` 테스트·spotlessCheck 통과(새 파일만, D-70) · 리뷰 ✅ 반려 0회 · 리팩터링 제안 3개(조립기 필드로, `Step`과 `BidChangeStep` 합치기, `+09:00` 상수)는 적용 안 함 · 범위 밖 없음
