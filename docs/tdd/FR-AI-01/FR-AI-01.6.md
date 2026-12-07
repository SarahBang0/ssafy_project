# FR-AI-01.6 Spring AiClient

이슈 #781 · PR (미정) (01.4 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.6」](../../requirements/AI.md) · 결정 D-89 · 커밋 Red `9a62078f` / Green `e72289cf` · `--fast`

## 빈틈 질문

- 실패 모양: A. 전용 `AiCallException` + 코드 enum / B. 기존 `BusinessException` + `ErrorCode` / C. 예외 대신 결과 값 → **A** (지은). 화면에 바로 나가지 않고 01.8 작업자가 `error_code`에 적는다. 정한 것 44번.
- 이상한 응답: A. 깨진 200은 `AI_FAILED`, 5xx는 본문 code만 봄 / B. 깨진 200은 `AI_UNAVAILABLE` / C. 500일 때만 `AI_FAILED` → **A** (지은). 정한 것 44번.
- 설정 빈 값: A. 켜지고 부를 때 `AI_UNAVAILABLE` / B. 주소 기본값 `http://ai:8000` / C. 비면 안 켜짐 → **A** (지은). 수용 기준 4번 취지. 정한 것 45번.
- 프롬프트 위치 규칙(「확인 필요」): A. 따로 하네스 PR 한 줄 / B. 이 PR에서 / C. 안 고침 → **A** (지은). 정한 것 46번.
- 정한 것(작은 선택): 패키지 `com.ssafy.bidalarm.ai.client`, 가짜 서버는 JDK `HttpServer`(새 라이브러리 없음), 브랜치는 01.4 위에 쌓음(AI.md 정한 것 번호가 이어져서).

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 환경변수 `AI_BASE_URL`·`AI_INTERNAL_KEY` 값, 제한 설정 없음 | 설정 빈 만들기 | 주소·키가 환경변수 값, 연결 3초·응답 120초 | 1 |
| 2 | 정상 | 가짜 서버 200 `{answer, citations 2개(url 하나 null), notice null, docNotice "…"}` | `ask("BID","R26BK001","질문")` | `AiAnswer` 칸 그대로, 요청은 `POST /ask`·`X-Internal-Key`=키·본문 `{targetType,targetNo,question}` | 2·5 |
| 3 | 예외 | 응답 제한(테스트 1초)보다 늦은 응답 | ask | `AI_TIMEOUT`, 요청 1번 | 3 |
| 4 | 예외 | 닫힌 포트 | ask | `AI_UNAVAILABLE` | 3 |
| 5 | 예외 | 503 빈 본문 / 500 HTML | ask | `AI_UNAVAILABLE` | 3, 정한 것 44 |
| 6 | 예외 | 500 / 502 `{"code":"AI_FAILED"}` | ask | `AI_FAILED`, 요청 1번 | 3, 정한 것 44 |
| 7 | 예외 | 404 `{"code":"TARGET_NOT_FOUND"}` | ask | `TARGET_NOT_FOUND` | 3 |
| 8 | 예외 | 401 / 400 | ask | 둘 다 `AI_FAILED`, 「AI 서버 키 거절」 로그는 401만, 키 값 없음 | 3 |
| 9 | 경계 | 200인데 JSON 아님 / `answer` 없음 | ask | `AI_FAILED` | 정한 것 44 |
| 10 | 예외 | 주소 빈 값 / 키 빈 값 | ask | 요청 0번, `AI_UNAVAILABLE`, 「AI 서버 설정이 비어 있어요」 로그 | 정한 것 45 |
| 11 | 정상 | AI 서버 꺼짐(닫힌 포트) | 컨텍스트 켜기 | 켜지고 AI 서버 요청 없음 | 4 |
| 12 | 예외 | 시간 초과·401·500 | ask(로그 잡음) | 로그에 질문 글자·키 값 없음 | 정한 것 18 |

## 결과

- 2026-12-07: 새 테스트 20개, 백엔드 전체 통과(약 2,500개, 두 번). 리뷰 반려 1회: 케이스 12가 전체 테스트에서만 다른 스레드 로그와 겹쳐 `ConcurrentModificationException` → 지은 승인 뒤 test-writer가 `allLogText()`만 잠그고 복사해 읽게 고침(기대값 그대로, 커밋 `test: 로그 읽기 경합 수정`), 재리뷰 ✅. Green 중 요청 본문을 Map으로 넘기면 Spring DEBUG 로그에 질문이 찍혀 직접 JSON 바이트로 보냄(케이스 12가 잡음). 리팩터링 제안 없음. 범위 밖 1줄(backlog: 응답 헤더 뒤 본문 읽기 시간 제한 없음).
