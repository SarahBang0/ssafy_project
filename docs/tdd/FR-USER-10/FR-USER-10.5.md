# FR-USER-10.5 비밀번호 없는 회원의 탈퇴·로그인·비밀번호 변경
이슈 #559 · PR (미정) · 수용 기준 [USER.md 「FR-USER-10.5」](../../requirements/USER.md) · 결정 [D-79](../../decisions/D-79-구글-로그인-흐름과-비밀번호-없는-회원.md) · 커밋 Red (미정) / Green (미정) · `--fast` (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)
새로 물을 것이 없었다. 수용 기준에 답이 이미 있다 (어느 칸을 볼지는 회원의 비밀번호 유무, 실패 코드·순서, 더미 해시 비교, `hasPassword`가 나오는 응답).

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 「비밀번호 있고 구글 연결도 있는 회원」(10번)은 10.4(잇기)가 아직 없어 `member_oauth` 행을 테스트에서 직접 넣는다.

## 테스트 케이스 표 (2026-12-08, `--fast`)

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 비밀번호 없는 ACTIVE 회원 (Refresh 행 있음) | `DELETE /api/members/me` `{ email: 자기 이메일 }` | 200, `rejoinableOn`, INACTIVE·`withdrawn_on`, Refresh 행 삭제, 쿠키 지움 |
| 2 | 경계 | 같은 회원 | `email` 앞뒤 공백·대문자 | 200 (01.1 정규화) |
| 3 | 예외 | 같은 회원 | 다른 이메일 / null / `""` / 형식 오류 / `{ password }`만 / 본문 없음 (파라미터 6) | 400 `EMAIL_MISMATCH`, ACTIVE 그대로 |
| 4 | 예외 | 비밀번호 있는 회원 | `{ email: 자기 이메일 }`만 | 400 `INVALID_CURRENT_PASSWORD`, ACTIVE 그대로 (회귀 보호, Red 때 확인) |
| 5 | 예외 | 비밀번호 없는 회원 | 깨진 JSON | 400 `INVALID_INPUT` (회귀 보호) |
| 6 | 예외 | 비밀번호 없는 INACTIVE 회원 (Access 유효) | `{ email }` | 401 (회귀 보호, Red 때 확인) |
| 7 | 정상 | 1번으로 탈퇴한 구글 회원 | 같은 구글 계정으로 `POST /api/auth/google` | `WITHDRAWN` |
| 8 | 예외 | 비밀번호 없는 회원 | `PATCH /api/members/me/password` (새 비밀번호 규칙 맞음) | 400 `INVALID_CURRENT_PASSWORD`, `password_hash` NULL 그대로 |
| 9 | 예외 | 비밀번호 없는 회원 | `POST /api/auth/login` | 401 `INVALID_CREDENTIALS`, 비교기가 더미 해시로 한 번 불림 (D-56) |
| 10 | 정상 | 비밀번호 없음 / 있음 / 있고 구글 연결 행도 있음 (파라미터 3) | `GET /api/members/me` | `hasPassword` false / true / true |
| 11 | 회귀 | 비밀번호 있는 회원 | `POST /api/auth/login` | `member`에 `hasPassword` 키 없음 |

기존 `MemberMeTest`의 키 7개 단언을 8개로 바꾼다 (수용 기준, Red 커밋에서).

## 결과

(미정)
