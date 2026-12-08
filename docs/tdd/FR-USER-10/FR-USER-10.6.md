# FR-USER-10.6 비밀번호 없는 회원의 비밀번호 찾기 (안내 메일)
이슈 #560 · PR #979 · 수용 기준 [USER.md 「FR-USER-10.6」](../../requirements/USER.md) · 결정 [D-79](../../decisions/D-79-구글-로그인-흐름과-비밀번호-없는-회원.md) 7번 · 커밋 Red `f1591cec` / Green `59ad9b7f` · `--fast` (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)
새로 물을 것이 없었다. 메일 제목·본문 문구, 반복 제한, 발송 실패, `confirm` 결과가 수용 기준에 모두 있다.

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 비밀번호 없는 회원은 develop 기준(10.5 머지 전)으로 `password_hash`를 NULL로 넣어 만든다.

## 테스트 케이스 표 (2026-12-08, `--fast`)

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 비밀번호 없는 ACTIVE 회원 | `POST /api/auth/password-reset/request` 그 이메일 | 200 `data: null`, 안내 메일 1통(받는·보내는 사람 08.2와 같음, 제목 「[{app.name}] 구글로 가입한 계정이에요」, 본문 안내 문구·`{APP_BASE_URL}/login`·「요청하지 않았다면 이 메일을 무시해 주세요」, `reset-password`·토큰 없음), 재설정 메일 없음, 토큰 행 1 |
| 2 | 경계 | 1번 회원, 12:00:00에 요청함 | 12:00:59 / 12:01:00에 다시 | 429 / 200 (안내 메일 2통째) |
| 3 | 예외 | 1번 회원, 메일 발송 실패 | 요청 | 503 `MAIL_SEND_FAILED`, 토큰 행 없음 |
| 4 | 예외 (회귀 보호, Red 때 확인) | 1번 회원의 요청으로 만든 토큰 | `POST /api/auth/password-reset/confirm` 그 토큰 + 규칙 맞는 새 비밀번호 | 400 `INVALID_RESET_TOKEN`, `password_hash` NULL 그대로 |
| 5 | 회귀 보호 | 비밀번호 있고 구글을 이은 회원 | 요청 | 200, 재설정 링크 메일 (안내 메일 아님) |
| 6 | 회귀 보호 | 비밀번호 없는 INACTIVE 회원 | 요청 | 200, 메일 없음 |
| 7 | 회귀 보호 | 가입되지 않은 이메일 | 요청 | 404 그대로 |

07 명세는 reviewer가 확인한다.

Red 때 확인 (지휘자): 4번은 처음부터 통과했다. 08.5 `confirm`이 `findActivePasswordHashById`가 NULL이면 이미 `INVALID_RESET_TOKEN`을 준다 (08 정한 것 3번 「쓰더라도 08.5가 막는다」와 같음). 그래서 회귀 보호로 바꿨다. 3번은 503·행 0만 보면 지금도 통과해서, 시도한 메일 제목이 안내 메일인지도 본다 (test-writer).

## 결과

- 새 테스트 7개(`PasswordlessResetTest`, 회귀 보호 4: 4~7번) 통과, 전체 백엔드 2,932 통과·`spotlessCheck` 통과.
- 구현: `PasswordResetService.request`에서 ACTIVE 회원의 `passwordHash`가 NULL이면 `PasswordResetMailer.sendGoogleGuide`. 토큰 행·60초 제한·발송 실패 503과 행 삭제는 08.4 경로 그대로. 메일 발송은 `deliver`로 묶어 두 메일이 같이 쓴다.
- 안내 메일 문장 끝에 마침표를 붙임 (수용 기준 문장과 같다고 리뷰어 판단).
- 리뷰 ✅ 승인, 반려 0회, 리팩터링 제안 없음. 범위 밖: 없음.
- 지휘자 실수: 케이스 표를 화면에 보여 주기 전에 승인을 물었다. 승인 뒤 표를 보여 드림 (12/08).
