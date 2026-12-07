# FR-AI-01.9 결과 조회 `GET /api/ai/questions/{questionId}`

이슈 #785 · PR (미정) (01.12 위에 쌓음) · 수용 기준 [AI.md 「FR-AI-01.9」](../../requirements/AI.md) · 결정 D-89 · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문

수용 기준이 응답 칸·404·168시간 경계까지 정해 두어 오래 가는 결정은 없었다.

- 정한 것(작은 선택): `answeredAt` = `finished_at`(DONE일 때만), `errorMessage`는 01.8 수용 기준 표 5개 문구(모르는 코드는 `AI_FAILED` 문구), 깨진 `answer_json`은 500(작업자만 쓰는 값이라 버그로 봄, 로그에는 번호만), 숫자 아닌 번호는 기존 공통 처리 400(그래서 탈퇴 회원 + 숫자 아닌 번호는 400), 남의 질문·168시간 판정은 서비스에서 고정 시계로.

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

고정 시계 2026-12-07 10:00 KST.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 내 공고 질문 DONE, `answer_json` 4칸 | 조회 | 200 15칸: answer·citations·notice·docNotice, `canceled` false, `collectedAt`·`createdAt`·`answeredAt` `+09:00`, `errorCode`·`errorMessage` null | 본문 |
| 2 | 정상 | 내 질문 PENDING / RUNNING | 조회 | 200, 답 쪽 7칸·`errorCode`·`errorMessage` null | 1 |
| 3 | 예외 | FAILED, `error_code` 5종 | 조회 | `errorCode`와 정해진 `errorMessage`, 답 쪽 7칸 null | 1 |
| 4 | 정상 | 사전규격 질문 DONE | 조회 | `canceled` null | 4 |
| 5 | 예외 (컨트롤러 쪽 회귀 보호) | Access 없음(컨트롤러) / 탈퇴 회원의 남은 Access(서비스) | 조회 | 401 | 2 |
| 6 | 예외 | 남의 질문 / 없는 번호 / `0` / `-1` | 조회 | 404 `AI_QUESTION_NOT_FOUND` | 3 |
| 7 | 경계 | `created_at` 167시간 59분 / 168시간 / 168시간 1분 전 | 조회 | 200 / 404 / 404 | 3 |
| 8 | 경계 (회귀 보호) | 번호 `abc` / `99999999999999999999` | 조회 | 400 | 3 |

5의 Access 없음·8은 기존 보안 설정·공통 오류 처리가 이미 막아 Red에서 처음부터 통과했다. 새 엔드포인트가 그 장치에 연결됐는지 지키는 회귀 보호로 둔다 (지은, Red 때).

07 명세 조회 절은 01.7에서 썼다. 응답 예시와 실제가 같은지 리뷰에서 본다.

## 결과

(미정)
