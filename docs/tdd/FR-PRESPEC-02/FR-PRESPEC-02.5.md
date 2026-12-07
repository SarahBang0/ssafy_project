# FR-PRESPEC-02.5 작업자 처리·저장, 내 질문 조회에 세 칸

이슈 #800 · PR (미정, FR-AI-01.9 #824 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-02.5」](../../requirements/PRESPEC.md) · Red `4b4dd302` / Green `8e876275` · `--fast` (지은 12/07 「남은 PRESPEC 자동으로 TDD, 마지막에 PR 승인」)

## 빈틈 질문

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 모든 구역이 비었거나 안내 문구(문서 못 읽음)만 있을 때 사본 저장 | A. 저장 안 함, 그 질문 답으로만 / B. 빈 결과도 저장 / C. 안내 문구만 저장 안 함 | A (지은) | 문서가 생기거나 읽기가 고쳐지면 다시 눌러 제대로 만든다 |
| 작업자 생성자 | A. 기존 4개 인자 생성자를 두고 사전규격 저장용 생성자를 더함 / B. 생성자를 바꾸고 AI-01.8 테스트를 고침 | A (작은 선택) | 다른 ID(AI-01.8) 테스트를 고치지 않는다 |

## 테스트 케이스 표 (2026-12-07, 빠른 모드 자동 진행)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | H2: `task=CHECKLIST`·`target_type=PRE_SPEC`·`target_no=R26BD00310745` PENDING, 가짜 `AiClient.checklist`가 구역 3개(항목 있음) | 작업자 1회 | `checklist`만 불림(`ask` 안 불림), 질문 `DONE`, `answer_json`에 `sections`·`citations`·`notice`·`docNotice` | 1·2 |
| 2 | 정상 | 1번 + 저장본 없음 / 이미 저장본 있음 | 작업자 1회 | `pre_spec_checklist` 한 행: `result_json`이 02.3 조회로 같은 구역을 돌려줌, `made_at`=고정 시계 KST(초). 있던 행은 덮어씀(행 1개) | 2 |
| 3 | 경계 | `docNotice` 있음 (+ 있던 저장본) | 작업자 1회 | `DONE`, 저장 안 함, 있던 저장본 그대로 | 3 |
| 4 | 경계 | 구역 3개 모두 항목 `[]`, `docNotice` 없음 | 작업자 1회 | `DONE`, 저장 안 함 | 3 |
| 5 | 예외 | `checklist`가 `AI_TIMEOUT` (+ 있던 저장본) | 작업자 1회 | `FAILED`·`AI_TIMEOUT`, 저장본 그대로 | 4 |
| 6 | 예외 | 저장(`upsert`)이 예외 | 작업자 1회 | 질문은 `DONE`이 아님(`FAILED`·`AI_FAILED`), 저장본 없음 | 2 |
| 7 | 회귀 보호 | `task=CHAT` PENDING | 작업자 1회 | `ask`가 불리고 `DONE` (AI-01.8 그대로) | 1 |
| 8 | 정상 | `AiClient.checklist("R26BD00310745")` (가짜 서버) | 호출 | `POST {base}/checklist` 본문 `{"preSpecNo":…}` + `X-Internal-Key`, 응답 네 칸을 읽음. 404 → `TARGET_NOT_FOUND`, 500 → `AI_FAILED` | 1 |
| 9 | 정상 | 내 질문 조회: `CHECKLIST` `DONE` / `CHAT` `DONE` | `AiQuestionService.get` | `task`=`CHECKLIST`이고 `sections`·`citations`·`notice`·`docNotice` 있음, `answer` null / `task`=`CHAT`, `answer` 있음, `sections` null | 5 |
| 10 | 정상 | 컨트롤러 (`CHECKLIST` `DONE`) | `GET /api/ai/questions/{id}` | `$.data.task`=`CHECKLIST`, `$.data.sections[0].name`, `$.data.answer` null | 5 |

## 결과

- 2026-12-07: 새 테스트 17개(클라이언트 4 · 작업자 10 · 조회 서비스 2 · 컨트롤러 1), 백엔드 전체 2,604 통과·spotlessCheck 통과. 처음부터 통과: 3·4번(「저장 안 함」을 지키는 테스트라 껍데기에서도 통과, Green 뒤에도 그대로)·7번(회귀 보호). 리뷰 ✅ 반려 0회. 작업자 설정: 기존 복구 테스트(AI-01.12)를 고치지 않으려고 운영 빈을 저장 의존성까지 받는 메서드로 옮김(리뷰가 복구가 먼저 도는 것 확인). 리팩터링 제안 4개(작업자 `markDone` 건수 확인, 설정 메서드 이름 정리, `AiClient` 공통 헬퍼, 매퍼 import)는 적용하지 않음. 범위 밖 없음.
