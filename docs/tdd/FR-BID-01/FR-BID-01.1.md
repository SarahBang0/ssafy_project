# FR-BID-01.1 수집 기준 시각(collectedAt) 조회
이슈 #86 · PR (미정) · 수용 기준 [BID.md 「FR-BID-01.1」](../../requirements/BID.md) · 커밋 수용 기준 7e25c67 / Red 1f6d635 / Green c60370f

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 쿼리 자리 | A `bid/mapper/CollectLogMapper` 새 매퍼 / B 새 `collect/` 패키지 / C `BidNoticeMapper`에 추가 | A | 도메인 패키지 규칙 안, FR-DATA-01.5가 같은 메서드를 씀, 다른 세션이 고치는 `BidNoticeMapper`와 안 겹침 |
| 메서드 모양 | A BID 고정 `findLastBidSuccessEnd()` / B `job_type` 인자 / C 서비스로 감쌈 | A | 수용 기준이 BID만, 미래 대비 인자 금지(확장 설계 금지) |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | BID SUCCESS `range_end` 10:00을 먼저, 08:00을 나중에 넣음 | `findLastBidSuccessEnd()` | 10:00 |
| 2 | 정상 | 08:00을 먼저, 10:00을 나중에 넣음 (id가 큰 쪽이 10:00) | 〃 | 10:00 (넣은 순서·id와 무관) |
| 3 | 경계 | PRE_SPEC SUCCESS 12:00 + BID SUCCESS 10:00 | 〃 | 10:00 |
| 4 | 경계 | BID FAILED 12:00 + BID SUCCESS 10:00 | 〃 | 10:00 |
| 5 | 경계 | BID RUNNING 12:00 + BID SUCCESS 10:00 | 〃 | 10:00 |
| 6 | 예외 | PRE_SPEC SUCCESS 12:00, BID FAILED 11:00, BID RUNNING 10:00만 있음 | 〃 | 없음 (예외 없음) |
| 7 | 예외 | `collect_log`가 빔 | 〃 | 없음 (예외 없음) |

시각은 모두 2026-12-03 KST `LocalDateTime`. `+09:00` 문자열 변환은 01.4·#90 몫.

## 결과
테스트 7개 통과 (전체 164, JDK 17 spotlessCheck 통과) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음. 6·7번(empty 기대)은 Red 껍데기로도 통과해 회귀 테스트로 둠. `MAX()` 대신 `ORDER BY range_end DESC LIMIT 1` (행이 없을 때 0행 → empty).
