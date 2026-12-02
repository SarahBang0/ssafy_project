# FR-DATA-05.1 이력 기록기 (공고·사전규격 공통)
이슈 #394 · PR (미정, #406 위에 쌓음) · 수용 기준 [DATA.md 「FR-DATA-05.1」](../../requirements/DATA.md) · 커밋 케이스 표 2f7822f / Red 873f81f / Green 7d368d6 / Refactor cf1b4c7 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 기록기 위치·매퍼 | A `bid/service/CollectLogRecorder` + 기존 `bid/mapper/CollectLogMapper`에 추가 / B 새 패키지 `collectlog/` + 새 매퍼 / C `global/collect/` | A (지은) | `collect_log` 쿼리가 한 매퍼에 모이고 09.5와 같은 방식. 위치 문제는 09.5 backlog 줄(매퍼 위치)에 이미 있음 |
| `job_type` 넘기는 법 | A enum `CollectJobType` / B 문자열 / C 메서드를 BID·PRE_SPEC으로 나눔 | A (지은) | 오타를 컴파일에서 막고 테이블 CHECK 값과 같음. C는 정한 것 13번(인자로)과 다름 |
| RUNNING이 아닌 행·없는 id에 끝내기 | A 안 바꾸고 예외 없이 WARN / B `IllegalStateException` / C true·false 반환 | A (지은) | 05.5가 실패 기록을 catch 안에서 불러서, 새 예외가 원래 예외(22 등)를 가리면 안 됨 |
| 시각의 초 미만 | A 기록기가 초 단위로 자름 / B 그대로 (DB에 맡김) / C `DATETIME(3)` | A (지은) | MySQL DATETIME은 반올림, H2와 결과를 같게. C는 `schema.sql` 변경이라 범위 밖 |
| 메서드 모양 | `start`·`succeed`·`fail` (건수는 int 인자) | 지휘자 결정 | 작은 구현 선택 |
| 1,000자 기준 (확인 필요) | Java 글자 수 기준, 두 칸짜리 글자는 쪼개지 않음 | 지휘자 결정 | H2는 Java 글자 수, MySQL utf8mb4는 코드 포인트로 세서 둘 다 넘치지 않는 기준 |
| 서비스키 가리기 (확인 필요) | 코드 확인 | Client 몫 | `G2bBidClient`가 메시지의 키를 `***`로 바꿈. 기록기는 받은 메시지 그대로 |

## 테스트 케이스 표 (2026-12-02 승인, `@SpringBootTest` H2, `JdbcTemplate`으로 행 확인, 날짜 2026-12-02 KST)
메서드: `long start(CollectJobType, rangeStart, rangeEnd, startedAt)` · `void succeed(id, 신규, 변경, 실패, 재시도, finishedAt)` · `void fail(id, errorCode, errorMessage, 신규, 변경, 실패, 재시도, finishedAt)`
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 빈 `collect_log` | `start(BID, 11:30, 14:00, 14:00:30)` | id를 돌려줌. 그 id의 행 1개: BID·RUNNING·구간 11:30~14:00·`started_at` 14:00:30, 건수 3종·`retry_count` 0, `finished_at`·`error_code`·`error_message` NULL (실제 지금 시각과 무관하게 인자 그대로) |
| 2 | 정상 | 1번 행 | `succeed(id, 3, 2, 1, 1, 14:00:45)` | 같은 행이 SUCCESS, 신규 3·변경 2·실패 1·재시도 1·`finished_at` 14:00:45, `error_*` NULL, 전체 행 수 1 |
| 3 | 정상 | RUNNING 행 | `fail(id, "22", "한도 초과", 0, 0, 0, 3, 14:01:10)` | 같은 행이 FAILED, `error_code` '22'·`error_message` '한도 초과'·재시도 3·`finished_at` 14:01:10, 건수 0 |
| 4 | 경계 | RUNNING 행 | `fail(id, null, "조달청 응답이 JSON이 아닙니다.", 5, 1, 0, 0, …)` / 메시지도 null | FAILED, `error_code` NULL, 건수 5·1·0 / `error_message`도 NULL |
| 5 | 경계 | RUNNING 행 3개 | `fail`에 메시지 「가」×1,000 / 「가」×1,001 / 「가」×999 + 「😀」 | 저장 길이 1,000(그대로) / 1,000(자름) / 999(이모지를 쪼개지 않고 뺌). 예외 없음 |
| 6 | 경계 | SUCCESS 행 · FAILED 행 · 없는 id 9999 | SUCCESS 행에 `fail`, FAILED 행에 `succeed`, 9999에 `succeed` | 두 행의 모든 칸이 그대로, 행 수 그대로, 예외 없음, 호출마다 WARN 로그 (id 포함) |
| 7 | 정상 | BID RUNNING 행 하나 | `start(PRE_SPEC, …)` → `succeed(그 id, …)` | PRE_SPEC 행만 SUCCESS, BID 행은 RUNNING 그대로 (서로 안 섞임) |
| 8 | 회귀 보호 | (`JdbcTemplate`으로 넣음) BID SUCCESS 끝 12:00 · BID FAILED 끝 14:00 · BID RUNNING 끝 16:00, PRE_SPEC도 같은 세 행 | `findLastBidSuccessEnd()` / `findLastPreSpecSuccessEnd()` | 둘 다 12:00 (SUCCESS만 봄) |
| 9 | 경계 | 빈 `collect_log` | `start(BID, …, 14:00:59.700)` → `succeed(id, …, 14:01:00.999)` | `started_at` 14:00:59, `finished_at` 14:01:00 (초 미만은 자름) |

8번은 지금 쿼리가 이미 SUCCESS만 봐서 처음부터 통과한다 (회귀 보호).

## 결과
테스트 14/14 통과 (케이스 9개, 케이스 4·5·6을 여러 테스트로 나눔, 전체 백엔드 1149) · 리뷰 ✅ 반려 0 · Red 뒤 테스트 변경 없음 · Red 때 처음부터 통과 1개(8번 회귀 보호) · 리팩터링 제안 2건: 매퍼 `insertRunning`의 `java.util.Map` import 정리 → 적용 (cf1b4c7, 지은), 1,000자 기준이 H2 글자 수라 MySQL 확인 때 다시 보기 → 「확인 필요」와 같아 적용 안 함 · 범위 밖 발견 없음
