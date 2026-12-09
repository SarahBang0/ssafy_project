# FR-AI-06.3 저장 테이블 `bid_change_note` + 생성 서비스
이슈 #1146 · PR #1178 (#1170·#1169 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-06.3」](../../requirements/AI.md) · 정한 것 4·7·12 · 커밋 Red `bf279d36` / Green `8b01252e` · `--fast`처럼 표 승인 뒤 자동 (지은 12/09)

## 빈틈 질문 (케이스 표 전, 2026-12-09)

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 넘겨받은 차수가 05.1 묶음에 없을 때 | 대상 아님 / 실패 / 예외 | 대상 아님 (지은) | 06.2의 「changes 비었음」과 같은 뜻, 다시 해도 같은 답이라 AI를 부르지 않음 |
| Spring의 응답 다시 검사 | 공백만 + 앞뒤 자르기 / 300자·줄바꿈도 / 그대로 저장 | 공백만 + 앞뒤 자르기 (지은) | 검사는 AI 서버(06.1) 한 곳, AI-02.3과 같은 틀 |

반영: AI.md 06.3 8·9번.
작은 선택 (지휘자): `bid/service/BidChangeNoteService.make(bidNo, bidOrd) → BidChangeNoteResult`(SAVED·EXISTS·NOT_TARGET·FAILED), 매퍼 `bid/mapper/BidChangeNoteMapper`(`exists`·`insertIgnore`), `AiClient.changeNote(bidNo, bidOrd, BidChangeNoteInput) → AiChangeNote(text)`. AI-02.3(`BidSummaryService`·`BidSummaryMapper`·`AiClient.summary`)과 같은 자리·모양.

## 테스트 케이스 표

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) | 수용 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | DB에 공고 `"000"`·`"001"` 차수와 `"001"`의 변경 행(마감 늦어짐·첨부 추가), 해설 없음, 가짜 AiClient가 `"  해설  "` | `make(bidNo, "001")` | 저장함. `bid_change_note` 한 행(`bid_ord="001"`, `note_text="해설"`, `made_at`=고정 시계 KST). AiClient에 넘긴 facts·addedFiles가 06.2 입력과 같음 | 0, 1, 9 |
| 2 | 정상 | 같은 (공고번호, 차수) 행이 이미 있음 | `make` | 이미 있음. AiClient 호출 0번, 행 그대로 | 2 |
| 3 | 경계 | 그 차수의 변경 행이 없음 / 첫 차수 `"000"` (값 2개) | `make` | 대상 아님. 호출 0번, 저장 없음 | 6, 8 |
| 4 | 예외 | AiClient 실패 `AI_TIMEOUT`/`AI_UNAVAILABLE`/`AI_FAILED`/`TARGET_NOT_FOUND` (값 4개) | `make` | 실패. 저장 없음, 예외가 밖으로 안 나감 | 3, 4 |
| 5 | 예외 | AiClient가 뜻밖의 `RuntimeException` | `make` | 실패. 저장 없음, 예외가 밖으로 안 나감 | 4 |
| 6 | 예외 | 응답 `text`가 `""` / `"   "` (값 2개) | `make` | 실패. 저장 없음 | 3, 9 |
| 7 | 경계 | AI를 부르는 사이 같은 행이 먼저 저장됨 | `make` | 이미 있음. 행 하나, 먼저 저장된 글이 남음, 예외 없음 | 5 |
| 8 | 정상 | 진짜 HTTP 가짜 서버가 `{text:"해설"}` | `AiClient.changeNote` | `POST /change-note`, 본문 `bidNo`·`bidOrd`·`facts`·`addedFiles`, 내부 키. `"해설"`을 돌려줌 | 1 |
| 9 | 예외 | 가짜 서버가 `500 {code:DOC_UNAVAILABLE}` / `text`가 문자열 아님 (값 2개) | `AiClient.changeNote` | `AI_UNAVAILABLE` / `AI_FAILED` | 3 |

테스트 수: 값마다 15개. 저장·실패를 다루는 기능이라 경계·실패까지 넣음 (D-70). 수용 기준 7(문서)은 테스트 없이 1·7번 DB 테스트로 표가 만들어지는지만 확인.

## 결과
새 테스트 16개 통과, 백엔드 전체 3,267개·spotlessCheck 통과 (리팩터링 뒤 다시 확인) · 리뷰 ✅ (반려 0번) · Red 뒤 테스트 변경 없음 · 리팩터링 제안 2개 적용(지은): 묶음 조립기 필드, AiClient 설정 검사 `requireSettings()`로 합침 · 범위 밖 없음 · MySQL 문법(`INSERT IGNORE`)은 배포 때 확인
