# FR-DATA-03.2 전체 실행: 구간마다 적재하고 모두 성공하면 SUCCESS(BID) 한 행
이슈 #116 · PR #147 (#144 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-03.2」](../../requirements/DATA.md) · 커밋 수용 기준 956bef2 / Red 36bd7f1 / Green 67459e6 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 기준 브랜치 | A #144(03.1) 위에 쌓기 / B #144 머지 뒤 develop | A | 03.1 계산기가 필요, 12/1 일정 (D-48 쌓기) |
| 코드 자리 | A 새 서비스 `InitialBidLoader` / B `BidCollectRound`에 메서드 추가 / C 03.3 Runner 안에 직접 | A | 01.5와 나란히, 03.3은 부르기만, 다른 ID 파일 안 고침 |
| 03.1 계산기 빈 | A 새 `InitialLoadConfig` / B `BidCollectConfig`(01.5)에 추가 / C 서비스가 직접 new | A | 다른 ID 파일을 고치지 않음 (01.5와 같은 이유) |
| 결과 타입 | A 01.5 `IngestResult` 그대로 / B 새 record / C 구간별 목록 | A | 칸이 같고 수용 기준은 합계 |
| 실패 로그 | A 실패 구간 ERROR 후 다시 던짐 / B 로그 없이 던짐 / C WARN 후 던짐 | A | 01.5와 같음, 어느 구간에서 멈췄는지 남김 |
| 테스트 | `@SpringBootTest` + 가짜 Client(`docs/samples`) + H2 + 고정 시계 (01.5와 같음) | — | `collect_log` 행을 실제로 봄 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 이력 없음, 현재 2026-11-30 14:00(KST), 가짜 Client 샘플 | `load()` | Client 3번 오래된 순(08-30 14:00~09-30 14:00 → 09-30~10-30 → 10-30~11-30 14:00), 저장, `collect_log` BID·SUCCESS 1행 08-30 14:00~11-30 14:00·`started_at` 14:00·`finished_at`·`error_*` NULL, `findLastBidSuccessEnd()` = 11-30 14:00 |
| 2 | 정상 | 세 구간 결과 (호출 1·저장 2·건너뜀 0), (1·0·0), (1·3·1) | `load()` | (3·5·1) 반환 |
| 3 | 경계 | 세 구간 모두 Client 0건 | `load()` | 성공, SUCCESS 행, (3·0·0) |
| 4 | 예외 | 두 번째 구간 예외 | `load()` | 같은 예외 던짐, 세 번째 구간 안 부름, SUCCESS 없음, 첫 구간 데이터 남음, ERROR 로그에 실패 구간 |
| 5 | 경계 | 4번 뒤 Client 정상 | 다시 `load()` | 처음부터 같은 3구간, `bid_notice` 행 수 = 한 번에 성공했을 때, SUCCESS 1행 |
| 6 | 경계 | BID SUCCESS 이미 있음 | `load()` | Client 안 부름, `collect_log` 행 수 그대로, (0·0·0) |
| 7 | 경계 | PRE_SPEC SUCCESS·BID FAILED·BID RUNNING만 | `load()` | 이력 없음으로 3구간 적재, BID SUCCESS 1행 |
| 8 | 경계 | 적재 중 시계가 14:00 → 14:05 | `load()` | 구간 계산 1번, `started_at`·`range_end`는 14:00 기준 |

## 결과
테스트 8/8 통과 (전체 241) · 리뷰 ✅ 반려 0 · 리팩터링 제안 3건 적용 안 함: `load()` 메서드 나누기(짧아서 둠), `IngestResult` 합치기(01.5 파일), `started_at`·`range_end` 시계 따로 읽기 → backlog · 범위 밖 없음
BUG-172 반영 (12/1, 지은 승인): 조달청 조회 기간 한도(7일 미만, 11/30 실측)로 01.3이 6일 창으로 나눠 부르게 되어 케이스 1·5 호출 순서(월 3구간 → 17창)·3 결과 (3·0·0) → (17·0·0)·7 호출 수 3 → 17로 바꿈 (5a512ad, 테스트 이름·DB 검증 그대로).
