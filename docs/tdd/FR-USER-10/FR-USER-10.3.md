# FR-USER-10.3 처음 온 사람의 가입
이슈 #557 · PR (미정) · 수용 기준 [USER.md 「FR-USER-10.3」](../../requirements/USER.md) · 결정 [D-79](../../decisions/D-79-구글-로그인-흐름과-비밀번호-없는-회원.md) 2·4·5번 · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
새로 물을 것이 없었다. 수용 기준에 답이 이미 있다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 이름·회사명의 글자 수 경계 | 여기서는 검사가 연결됐는지만 본다 | 규칙은 01.1의 `MemberInputValidator`를 같이 쓰고 거기서 이미 검사한다 (D-70) |
| 로그 | 성공했을 때와 409일 때 로그에 확인표·이메일이 없는지 본다 | 확인표가 새면 10분 동안 남이 먼저 가입할 수 있다 (D-79 4번) |

#594 리뷰에서 넘겨받은 것 (예진):
- 실제 MySQL 8.4에서 대소문자만 다른 `sub` 두 개가 따로 저장되고 각자 자기 회원으로 로그인되는지 보고 「결과」에 적는다. H2는 원래 구분해 자동 테스트로 잡히지 않는다.
- `03-ERD`의 「1차 테이블」 제목을 「지금 있는 테이블 (15개)」로 바꾼다 (2차인 `member_oauth`도 들어 있다).

## 테스트 케이스 표 (2026-12-03 승인)
구글은 가짜. 실제 구글에 접속하지 않는다. 시계는 2026-12-03 12:00:00 KST.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 용도 `signup` 확인표, 앞뒤 공백이 있는 이름·회사명 | `POST /api/auth/google/signup` | 201, `data`는 `accessToken`·`member`뿐이고 모양과 Refresh 쿠키가 가입(01.4)과 같다. `company`·`member`·`member_oauth`·`refresh_token` 1행씩. 이름·회사명은 공백을 빼고 저장, 이메일은 확인표의 값, `password_hash` NULL, OWNER·ACTIVE, `GOOGLE`·`sub`. 받은 Access로 `GET /api/members/me` 200. 로그에 확인표·이메일 없음 |
| 2 | 경계 | 요청에 다른 `email`이 같이 옴 | 같음 | 201, 확인표의 이메일로 가입 |
| 3 | 정상 | 1번으로 가입함 | 같은 구글 계정으로 `POST /api/auth/google` | 200 `LOGGED_IN`, 같은 회원 |
| 4 | 예외 | 이름 · 회사명이 각각 빈 값, 둘 다 빈 값, 이름과 확인표가 모두 틀림 | `POST /api/auth/google/signup` | 400 `INVALID_INPUT`과 01.1의 문구. 둘 다 틀리거나 확인표도 틀리면 이름 문구. 행·쿠키 없음. 같은 확인표로 고쳐 보내면 201 |
| 5 | 경계 | 12:00:00에 만든 확인표를 12:09:59 · 12:10:00에 보냄 · null · `""` · 고친 표 · 용도 `link` / 본문 없음 · JSON 깨짐 | 같음 | 12:09:59만 201. 나머지 표는 400 `INVALID_GOOGLE_TICKET`. 본문 없음·JSON 깨짐은 400 `INVALID_INPUT` (「회귀 보호」, 공통 예외 처리). 행·쿠키 없음 |
| 6 | 예외 | 같은 이메일의 회원이 있음(ACTIVE · INACTIVE) / 이메일은 다르고 같은 구글 계정이 이미 이어짐(ACTIVE · INACTIVE) / 둘 다 / 같은 이메일의 회원이 있고 확인표도 틀림 | 같음 | 409 `EMAIL_ALREADY_EXISTS` / 409 `GOOGLE_ACCOUNT_CONFLICT` / 409 `EMAIL_ALREADY_EXISTS` / 400 `INVALID_GOOGLE_TICKET`. 행·쿠키 없음, 409일 때 로그에 확인표·이메일 없음 |
| 7 | 경계 | 같은 확인표로 두 번 / 미리 조회를 통과했지만 저장할 때 이메일 · 구글 계정이 UNIQUE에 걸림 | 같음 | 두 번째는 409 `EMAIL_ALREADY_EXISTS`이고 회원은 하나 / 각각 409 `EMAIL_ALREADY_EXISTS` · `GOOGLE_ACCOUNT_CONFLICT`, `company`·`member` 행이 남지 않음 |
| 8 | 예외 | `member_oauth` 저장이 UNIQUE가 아닌 이유로 실패 / 저장은 됐고 Refresh 발급이 실패 | 같음 | 500이고 `company`·`member`·`member_oauth`가 모두 없음 / 500이고 셋은 남음 (토큰 발급은 커밋 뒤, 01 정한 것 9번) |
| 9 | 정상 | 비밀번호 없는 구글 회원 셋: 2026-11-03에 탈퇴(30일째) · 2026-11-04에 탈퇴(29일째) · ACTIVE | `MemberPurgeService.purge()` | 첫째만 `member_oauth` 행이 없고 `password_hash`가 빈 문자열, 나머지 둘은 그대로. 첫째의 구글 계정으로 10.2를 부르면 `SIGNUP_REQUIRED`, 그 확인표로 가입하면 201이고 회원·회사 id가 예전과 다름 |
| 10 | 예외 | 지우는 중 `member_oauth` 삭제가 실패 | 같음 | 예외가 나고 회원 정보와 연결 행이 모두 그대로 |
