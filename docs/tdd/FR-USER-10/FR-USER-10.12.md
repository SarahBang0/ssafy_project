# FR-USER-10.12 네이버 로그인 `POST /api/auth/naver`
이슈 #1278 · PR #1329 (#1328 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-10.12」](../../requirements/USER.md) · 결정 [D-100](../../decisions/D-100-네이버-로그인은-구글과-같은-틀로-따로-두고-다른-쪽-가입-회원은-안내한다.md) 2·7·11번 · 커밋 Red 8aaa99e1 / Green 35d7ed8c · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은이 「백엔드 USER-10은 TDD를 쭉 돌리고 PR만 마지막에 승인」으로 정해, 지휘자가 정하고 알린다.

| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 네이버 확인표를 어디서 만드나 | 네이버용 확인표 클래스를 따로 둔다. 서명 키·10분은 구글과 같다. provider 칸은 정확히 `NAVER`만 받는다(없으면 `GOOGLE`로 보므로 무효) | 정한 것 2·11번 |
| 같은 이메일 비밀번호 없는 회원이 `NAVER`·`GOOGLE`이 아닌 provider만 있음 | 생기지 않는 데이터라 테스트하지 않음 | `member_oauth`에 들어가는 값은 둘뿐 |
| 케이스가 10개를 넘음 | 쪼개지 않음 | 로그인 영역(D-70)이고 구글 10.2와 같은 틀 |

## 테스트 케이스 표 (2026-12-10, 지휘자 작성)
`NaverClient`는 가짜로 바꾼다. 시계는 고정.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `NAVER`+`id`로 이어진 ACTIVE 회원 | `POST /api/auth/naver` `{code,state}` | 200 `LOGGED_IN`, `data`는 `status`·`accessToken`·`member`, refresh 쿠키(로그인과 같은 속성), refresh 행 하나 |
| 2 | 정상 | 이어진 회원이 INACTIVE · 이어진 회원은 없고 같은 이메일 회원이 INACTIVE | 로그인 | `WITHDRAWN` + `rejoinableOn`(탈퇴일+30일), 쿠키 없음, 네 테이블 행 수 그대로 |
| 3 | 정상 | 이어진 회원도 같은 이메일 회원도 없음 | 로그인 | `SIGNUP_REQUIRED` + `ticket`·`email`·`name`. 확인표는 `signup` 용도, provider `NAVER`, `id`·이메일이 담김. 쿠키 없음, 행 수 그대로 |
| 4 | 정상 | 같은 이메일 ACTIVE 회원: 비밀번호 없음, `GOOGLE` 이어짐 | 로그인 | `data`의 키가 정확히 `status: "OTHER_PROVIDER"`·`provider: "GOOGLE"`. 쿠키·확인표 없음 |
| 5 | 예외 | 같은 이메일 ACTIVE 회원이 다른 네이버 계정과 이어짐 (비밀번호 있음 · 없음) | 로그인 | 409 `NAVER_ACCOUNT_CONFLICT`, 행 수 그대로 |
| 6 | 정상 | 같은 이메일 ACTIVE 회원: 비밀번호 있음(구글 없음 · 구글 이어짐) · 비밀번호도 provider도 없음 | 로그인 | `PASSWORD_REQUIRED` + `ticket`·`email`. 확인표는 `link` 용도, provider `NAVER` |
| 7 | 경계 | 네이버 `id`로 이어진 회원 A, 네이버 이메일은 다른 ACTIVE 회원 B와 같음 | 로그인 | A로 `LOGGED_IN` (이메일은 보지 않음) |
| 8 | 경계 | 구글 `sub` `"X"`로 이어진 회원, 네이버 `id`도 `"X"` (이메일은 다름) | 네이버 로그인 | 그 회원으로 로그인되지 않음 (`SIGNUP_REQUIRED`) |
| 9 | 예외 | `code`·`state`가 null·`""`·공백뿐, 본문 없음, JSON 깨짐 | 로그인 | 400 `INVALID_INPUT`, `NaverClient`를 부르지 않음 |
| 10 | 예외 | `NaverClient`가 `NAVER_AUTH_FAILED`·`NAVER_EMAIL_NOT_PROVIDED`·`NAVER_UNAVAILABLE` | 로그인 | 그 코드와 400·400·503 그대로, 쿠키 없음 |
| 11 | 경계 | 12:00:00에 만든 네이버 확인표 / provider `GOOGLE`·없음인 확인표 | 12:09:59·12:10:00에 네이버 확인표로 읽음 | 12:09:59 유효, 12:10:00 무효. 구글 확인표는 무효 |
| 12 | 예외 | `SIGNUP_REQUIRED`를 한 번 냄 | 로그를 잡음 | 확인표·`code`·`state`·이메일이 없음 |
| 13 | 정상 | — | `ErrorCode` | `NAVER_ACCOUNT_CONFLICT` 409 「이미 연결된 네이버 계정이 있어요」, `INVALID_NAVER_TICKET` 400 「시간이 지났어요. 네이버 로그인을 다시 해 주세요」 |

- 테스트가 아니라 리뷰로 보는 것: 07 명세에 API.

## 결과
테스트 51/51 통과 (NaverLoginTest 40·NaverTicketProviderTest 11, 처음부터 통과 3개는 본문 없음·JSON 깨짐·ErrorCode, 전체 3,590) · 리뷰 ✅ 반려 0 · 리뷰 제안: 컨트롤러 주석의 「(Red 껍데기)」 지우기(PR 전에 적용), 구글·네이버 서비스 공통 묶기는 적용 안 함(D-100 「따로 둔다」) · 범위 밖 없음 · 시간: test-writer 12분, implementer 3분, reviewer 약 20분
- 리뷰 참고: 컨트롤러는 Red 때 이미 완성본(쿠키 내리는 한 줄)이었다. 얇은 연결 코드라 반려 사유는 아님.
