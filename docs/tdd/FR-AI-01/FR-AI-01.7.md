# FR-AI-01.7 질문 접수 `POST /api/ai/questions`

이슈 #782 · PR (미정) (01.6 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.7」](../../requirements/AI.md) · 결정 D-89 · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문

- 테이블 형식: A. TEXT 안(`answer_json` MEDIUMTEXT, 상태 VARCHAR+CHECK) / B. `answer_json`만 JSON 타입 / C. 답을 칼럼·근거 테이블로 풀기 → **A** (지은). H2와 MySQL이 같게 동작하고 기존 규칙과 맞다. 정한 것 47번.
- 429 응답: A. `error.details.questionId` 줌 / B. 문구만 / C. 예진에게 묻고 정하기 → **A** (지은). 내 질문 목록 API가 없어 새로고침 뒤 이어 기다리려면 번호가 필요하다. 정한 것 48번.
- 동시 접수 확인: A. H2 스레드 테스트 + MySQL 수동 1번 / B. `FOR UPDATE` SQL만 확인 / C. MySQL 수동만 → **A** (지은). 정한 것 49번.
- 정한 것(작은 선택): 패키지 `com.ssafy.bidalarm.ai`(controller·service·mapper·dto), 400 문구 칸별 하나(「질문은 1~500자로 써 주세요」·「대상 종류가 올바르지 않아요」·「대상 번호가 올바르지 않아요」), 429 문구 「답을 기다리는 질문이 있어요. 답이 나온 뒤 다시 물어봐 주세요」, 회원 행 잠금(탈퇴면 401) 뒤 입력 검사.

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

고정 시계 2026-12-07 10:00 KST.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 로그인 회원, 공고 `R26BK001` 있음, 질문 `"  질문  "` | `POST /api/ai/questions` `{BID, R26BK001, "  질문  "}` | 202 `{questionId, status:"PENDING"}`, 행: member_id·BID·번호·「질문」·PENDING·`created_at` 10:00·나머지 NULL | 6 |
| 2 | 정상 | 사전규격 `R26BD001` 있음 | `{PRE_SPEC, R26BD001, "질문"}` | 202, target_type PRE_SPEC | 6 |
| 3 | 예외 | Access 없음 / 탈퇴 회원의 남은 Access | 접수 | 401, 행 없음 | 1 |
| 4 | 경계 | 질문 500자(「가」 499 + 😀 1) | 접수 | 202, 저장된 질문 500자 그대로 | 3, 7 |
| 5 | 경계 | 질문 501자 / `"   "` | 접수 | 400 `INVALID_INPUT`, 행 없음 | 3 |
| 6 | 경계 | 종류 `"bid"` / 없음, 번호 41자 / `""` | 접수 | 400 `INVALID_INPUT`. 번호 40자·없는 번호는 404 | 3 |
| 7 | 예외 | 없는 공고 / 없는 사전규격 | 접수 | 404 `BID_NOT_FOUND` / `PRE_SPEC_NOT_FOUND` | 4 |
| 8 | 경계 | 탈퇴+틀린 입력 / 틀린 입력+없는 대상 / 없는 대상+대기 질문 | 접수 | 401 / 400 / 404 | 2 |
| 9 | 예외 | `PENDING` / `RUNNING` 질문 있음 | 접수 | 429 `AI_QUESTION_IN_PROGRESS`, `details.questionId`, 행 수 그대로. `DONE`·`FAILED`뿐이면 202 | 5, 정한 것 48 |
| 10 | 경계 | 같은 회원 스레드 2개 동시 접수 | 둘 다 끝까지 | 202 한 번·429 한 번·행 1개 | 5, 정한 것 49 |

7(`schema.sql`·03-ERD)·8(07 명세 두 절·폴링 2초)은 리뷰에서 본다. 대소문자 비교(22)는 MySQL 수동.

## 결과

(미정)
