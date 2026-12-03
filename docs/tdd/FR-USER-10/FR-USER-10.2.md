# FR-USER-10.2 구글 로그인
이슈 #556 · PR (미정) · 수용 기준 [USER.md 「FR-USER-10.2」](../../requirements/USER.md) · 결정 [D-79](../../decisions/D-79-구글-로그인-흐름과-비밀번호-없는-회원.md) 1·2·4·6번 · 커밋 Red 87e3dd2f / Green 51275821 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 탈퇴한 날짜(`withdrawn_on`)가 빈 탈퇴 회원에게 어떻게 답하나 | A. `rejoinableOn` 없이 `WITHDRAWN` / B. 오늘 + 30일 / C. 따로 처리하지 않음 | **A** (지은) | 이런 회원은 지워지지 않아 실제로 다시 가입할 수 없다. B는 틀린 날짜를 보이고 C는 500이 된다. 대가: 화면이 날짜가 없을 때의 문구를 준비해야 한다 |

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 구글을 기다리는 동안의 DB 연결 | 트랜잭션 밖에서 구글을 부른다 | 구글이 느려도 다른 요청이 DB 연결을 기다리지 않게 |
| 로그 확인 수준 | 앱의 기본 로그 수준 | 상세 로그를 켜면 지금 로그인 API도 응답을 그대로 남긴다 |

## 테스트 케이스 표 (2026-12-03 승인)
구글은 가짜. 실제 구글에 접속하지 않는다. 시계는 2026-12-03 12:00:00 KST.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `sub`가 ACTIVE 회원에 이어짐. 구글 이메일은 `member.email`과 다름 | `POST /api/auth/google` | 200 `LOGGED_IN`, `accessToken`·`member`가 로그인 응답과 같고 Refresh 쿠키, `refresh_token` 1행. `member.email`은 그대로 |
| 2 | 정상 | 이어진 회원도 같은 이메일의 회원도 없음 (구글 이름 있음 · 없음) | 같음 | 200 `SIGNUP_REQUIRED` + `ticket`(용도 `signup`)·`email`·`name`. 이름이 없으면 `name: ""`. 다른 키·쿠키 없음, 네 테이블의 행 수 그대로 |
| 3 | 정상 | 같은 이메일의 ACTIVE 회원, 이어진 구글 없음 | 같음 | 200 `PASSWORD_REQUIRED` + `ticket`(용도 `link`)·`email`. 다른 키·쿠키 없음, 행 수 그대로 |
| 4 | 경계 | INACTIVE 회원: `sub`로 이어짐 · 이메일만 같음 · 30일이 지났지만 안 지워짐 · `withdrawn_on`이 NULL | 같음 | 200 `WITHDRAWN`. 2026-12-03 탈퇴면 `rejoinableOn: "2027-01-02"`, 30일이 지났어도 저장된 날짜 + 30일, NULL이면 `rejoinableOn` 키 없음. 쿠키 없음, 행 수 그대로 |
| 5 | 경계 | `sub`로 이어진 회원과 구글 이메일이 같은 ACTIVE 회원이 다름 (이어진 회원이 ACTIVE · INACTIVE) | 같음 | 이어진 회원으로 `LOGGED_IN` · `WITHDRAWN` |
| 6 | 예외 | 같은 이메일의 ACTIVE 회원이 다른 구글 계정과 이어짐 | 같음 | 409 `GOOGLE_ACCOUNT_CONFLICT`, 쿠키 없음, 행 수 그대로 |
| 7 | 경계 | 12:00:00에 만든 확인표를 12:09:59 · 12:10:00에 검사 · 고친 표 · null·`""` · 다른 용도 · Access를 확인표 자리에 · 확인표를 Access 자리에 | 확인표 검사 · 보호 API 호출 | 12:09:59만 유효하고 용도·`sub`·이메일이 그대로 나옴. 나머지는 무효, 보호 API는 401 |
| 8 | 예외 | `code`·`nonce`가 각각 null·`""`·공백뿐 · 본문 없음 · JSON 깨짐 | `POST /api/auth/google` | 400 `INVALID_INPUT`, 구글을 부르지 않음. 본문 없음·JSON 깨짐 2개는 「회귀 보호」 (공통 예외 처리가 이미 400으로 바꿔 처음부터 통과, Red 때 승인) |
| 9 | 예외 | 10.1이 `GOOGLE_AUTH_FAILED`·`GOOGLE_EMAIL_NOT_VERIFIED`·`GOOGLE_UNAVAILABLE` · `SIGNUP_REQUIRED` 한 번 | 같음 | 400·400·503 그 코드 그대로, 쿠키 없음, 행 수 그대로. 로그에 확인표·`code`·이메일 없음 |
| 10 | 경계 | `member_oauth`에 같은 구글 계정 두 번 · 한 회원에 구글 두 개 · 회원 삭제 | DB에 저장·삭제 | 앞의 둘은 UNIQUE로 실패, 회원을 지우면 연결 행도 없음 |

## 결과
테스트 62/62 통과 (케이스 10개를 나눔, 전체 1,826) · 리뷰 ✅ 반려 0 · 리뷰 제안(Swagger 예시에 나머지 상태 3개 넣기, 트랜잭션 밖 호출을 backlog에 적기)은 적용하지 않음 · 범위 밖 없음
- 리뷰 뒤 고친 것: 실제 MySQL(8.4.11)은 기본 설정에서 `provider_user_id`의 대소문자를 구분하지 않아 `AbC`인 회원이 `abc`로도 찾아졌다. 그 칸을 `ascii_bin`으로 바꿨다 (지은). H2는 원래 구분해서 자동 테스트로는 이 차이를 잡지 못한다. 고친 뒤 전체 테스트를 다시 돌렸다.
- 실제 구글 확인 (2026-12-03, 지은의 Gmail 계정 하나, 이 브랜치 앱 + 확인용 MySQL 8.4.11, 화면 대신 스크립트): `SIGNUP_REQUIRED` · 같은 `code`를 다시 쓰면 400 · `nonce`가 다르면 400 · `PASSWORD_REQUIRED` · `LOGGED_IN`(받은 토큰으로 `GET /api/members/me` 200) · `WITHDRAWN`(2027-01-02)이 모두 기대대로 나왔다. 앱 로그에 이메일·토큰·`code`·시크릿이 없었다.
- 실제로 보지 못한 것: `GOOGLE_ACCOUNT_CONFLICT`(구글 계정 두 개 필요), 이메일이 확인되지 않은 계정, 이름이 없는 계정. 자동 테스트로만 확인했다.
