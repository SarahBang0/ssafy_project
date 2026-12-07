# FR-PRESPEC-02.4 만들기 `POST /api/pre-specs/{preSpecNo}/checklist`

이슈 #799 · PR (미정, FR-AI-01.7 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-02.4」](../../requirements/PRESPEC.md) · Red (미정) / Green (미정) · `--fast`

## 빈틈 질문

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 이미 `ai_question`이 있는 DB에 `task` 칸 | A. 로컬 runbook에 `ALTER` 한 줄 / B. CREATE만 고침 / C. 01.7에서 칸을 넣게 요청 | A (지은) | 01.7 수동 확인 때 로컬에 테이블이 생겼을 수 있고, 기존 `ALTER` 목록 관례와 같음 |
| 만들기 로직 자리 | A. `PreSpecChecklistService.create` / B. `AiQuestionService.createChecklist` / C. 새 서비스 | A (지은) | 조회(02.3)와 한 클래스, 번호 정리·404·저장본 확인 재사용. 잠금·진행 중 확인·INSERT는 `AiQuestionMapper` |
| `target_no`에 저장할 번호 | A. 정리한 DB 번호 / B. 받은 글자 그대로 / C. 둘 다 | A (지은) | 02.3과 같은 정리 규칙, 02.5 작업자가 저장할 번호가 정확함 |

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 로그인 회원, 사전규격 `R26BD00310745` 있음, 저장본 없음, 진행 중 질문 없음 | 만들기 | 202 `{questionId, status:"PENDING"}`, `ai_question` 한 행: `task=CHECKLIST`·`target_type=PRE_SPEC`·`target_no=R26BD00310745`·`question`=원본 고정 문구·`created_at`=고정 시계 KST(초) | 1·2 |
| 2 | 경계 | 번호 `" r26bd00310745 "` | 만들기 | 202, `target_no`는 `R26BD00310745` | 4 |
| 3 | 정상 | 저장본 있음 + 그 회원의 진행 중 질문도 있음 | 만들기 | 200, `data`는 02.3 조회와 같음, 새 행 없음 | 2 |
| 4 | 예외 | 저장본 없음, 그 회원의 `PENDING` 질문 | 만들기 | 429 `AI_QUESTION_IN_PROGRESS`, `details.questionId`, 새 행 없음 | 2 |
| 5 | 예외 | 탈퇴 회원의 남은 Access (번호도 잘못됨) | 만들기 | 401 (400보다 먼저), 새 행 없음 | 2 |
| 6 | 예외 | 번호 공백뿐 / 21자 | 만들기 | 400 `INVALID_INPUT` | 2 |
| 7 | 예외 | 없는 사전규격 | 만들기 | 404 `PRE_SPEC_NOT_FOUND`, 새 행 없음 | 2 |
| 8 | 정상 | H2 `ai_question` | 01.7 접수 INSERT / `task='OTHER'` INSERT | `task=CHAT` / CHECK 제약으로 실패 | 1 |
| 9 | 회귀 보호 | Access 없음 | `POST /api/pre-specs/{no}/checklist` | 401 | 2 |
| 10 | 정상 | 컨트롤러 (가짜 서비스) | 만들기 → 접수 / 저장본 | HTTP 202 `{questionId,status}` / 200 `{preSpecNo, checklist}` | 2·3 |

## 결과

- (미정)
