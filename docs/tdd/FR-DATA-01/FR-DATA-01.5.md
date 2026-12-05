# FR-DATA-01.5 한 회차 실행: 마지막 성공 읽기 → 구간 계산 → 받기 → 저장 → 성공 기록
이슈 #49 · PR #126 · 수용 기준 [DATA.md 「FR-DATA-01.5」](../../requirements/DATA.md) · 커밋 수용 기준 94be2d9 (+ #119 3줄) / Red 8aba075 (+ 705c909 시각 비교) / Green 42fd7ba · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 기준 브랜치 | A #119 위에 쌓기 / B develop + 케이스 표에만 / C #119 머지 뒤 develop | C | 01.5 수용 기준 3줄이 develop에 들어간 뒤 시작 |
| 빈 등록 (01.1·01.3·04.2 클래스) | A 01.5 설정 클래스 `@Bean` / B 세 클래스에 `@Component` / C 01.5가 직접 new | A | 다른 ID 파일을 고치지 않음 |
| 실패 처리 | A 구간 담은 ERROR 로그 후 다시 던짐 / B 로그만, 삼킴 / C 로그 없이 던짐 | A | 01.6·03이 실패를 앎, #95 예진 리뷰 「실패 로그」 |
| 테스트 | A `@SpringBootTest` + 가짜 Client + H2 + 고정 시계 / B 모두 가짜 / C 서비스만 가짜 | A | 한 회차 전체와 `collect_log` 행을 실제로 봄 |
| (앞서 `/req FR-DATA-03`에서) | `BidRangeIngestor` 분리 · `CollectLogMapper` SUCCESS INSERT · 트랜잭션은 저장만 | — | #119 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | SUCCESS 끝 12:00, 현재 14:00, 가짜 Client 샘플 | 한 회차 | Client 11:30~14:00, 저장, `collect_log` BID·SUCCESS 11:30~14:00 (`started_at` 14:00, `finished_at` NULL) |
| 2 | 경계 | BID SUCCESS 12:00 + 더 늦은 PRE_SPEC SUCCESS·BID FAILED·RUNNING | 한 회차 | 12:00 기준 |
| 3 | 정상 | 샘플에 취소공고 | `BidRangeIngestor` 한 구간 | CANCELED 반영, 결과(호출·저장·건너뜀) 맞음 |
| 4 | 경계 | 같은 구간 | `BidRangeIngestor` 두 번 | `bid_notice` 행 수 같음 |
| 5 | 경계 | Client 0건 | 한 회차 | SUCCESS 행, 끝 14:00 |
| 6 | 예외 | Client 예외(22) / 저장 예외 | 한 회차 | 같은 예외 다시 던짐, SUCCESS 없음, ERROR 로그에 구간 |
| 7 | 예외 | 취소 반영 예외 | 한 회차 | 저장 행 남음, SUCCESS 없음, 예외 다시 던짐 |
| 8 | 경계 | 이력 없음 / 빈 구간 | 한 회차 | Client 안 부름, `collect_log` 안 씀, 이력 없음이면 WARN |
| 9 | 경계 | SUCCESS 끝 10-01 12:00, 현재 11-30 14:00 | 한 회차 | 10-01 11:30~11-01 11:30, `range_end` 11-01 11:30 |

## 결과
테스트 11/11 통과 (케이스 9개, 전체 189) · 리뷰 ✅ 반려 0 · Green 중 테스트 실수 1건: 케이스 1이 DB 시각을 글자로 비교(`Timestamp`라 'T' 없음) → 시각 값 비교로 고침(705c909, 사용자 승인, 더 엄격) · 리팩터링 제안 2건 적용 안 함, SUCCESS INSERT 실패 로그만 backlog · 범위 밖 없음
BUG-172 반영 (12/1, 지은 승인): 조달청 조회 기간 한도(7일 미만, 11/30 실측)로 01.3이 6일 창으로 나눠 부르게 되어 케이스 9의 Client 호출 검증을 31일 한 번 → 6창으로 바꿈 (5a512ad, 테스트 이름·SUCCESS 행 검증 그대로).
