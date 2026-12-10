# FR-USER-10.13 처음 온 사람의 네이버 가입 `POST /api/auth/naver/signup`
이슈 #1279 · PR #1330 (#1329 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-10.13」](../../requirements/USER.md) · 결정 [D-100](../../decisions/D-100-네이버-로그인은-구글과-같은-틀로-따로-두고-다른-쪽-가입-회원은-안내한다.md) 6·11번 · 커밋 Red cd75a7ef / Green 2cbb143a · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은이 「백엔드 USER-10은 TDD를 쭉 돌리고 PR만 마지막에 승인」으로 정해, 지휘자가 정하고 알린다.

| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 구글 10.3의 경쟁 테스트(동시 가입)도 옮기나 | 옮기지 않음. UNIQUE에 걸리면 409이고 `company`가 남지 않는 것만 본다 | 같은 저장 방식이라 구글 경쟁 테스트가 이미 지킨다. 수용 기준은 「UNIQUE 409」 |
| USER-07(회사 합류)의 `memberType`·`inviteCode` | 넣지 않음. #1285 요구사항 그대로 | USER-07 세션과 12/10 합의: 네이버 머지 뒤 USER-07 세부로 붙인다 |

## 테스트 케이스 표 (2026-12-10, 지휘자 작성)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 네이버 `signup` 확인표 | `POST /api/auth/naver/signup` `{ticket,name,companyName}` | 201, `data`는 `accessToken`·`member`뿐, Refresh 쿠키. `company`·`member`(OWNER·ACTIVE, `password_hash` NULL, 이메일은 확인표 값)·`member_oauth`(`NAVER`, 확인표의 id)·`refresh_token` 한 행씩 |
| 2 | 경계 | 요청에 다른 `email`이 같이 옴 | 가입 | 확인표의 이메일로 가입 |
| 3 | 정상 | 가입한 뒤 | 같은 네이버 계정으로 10.12 로그인 | `LOGGED_IN`, 같은 회원 |
| 4 | 예외 | 이름·회사명이 01.1에 어긋남 (둘 다 틀리면 이름 문구) | 가입 | 400 `INVALID_INPUT`, 행·쿠키 없음. 같은 확인표로 고쳐 보내면 201 |
| 5 | 예외 | 확인표 null·`""`·위조·만료(10:00 지남)·용도 `link`·구글 확인표(provider `GOOGLE`·없음) | 가입 | 400 `INVALID_NAVER_TICKET`, 행·쿠키 없음. 9분 59초 된 확인표는 201 |
| 6 | 예외 | 본문 없음 · JSON 깨짐 | 가입 | 400 `INVALID_INPUT` |
| 7 | 예외 | 같은 이메일 회원 있음(ACTIVE·INACTIVE · 비밀번호 없는 구글 회원 포함) | 가입 | 409 `EMAIL_ALREADY_EXISTS`, 행 없음 |
| 8 | 예외 | 이메일은 다르고 같은 네이버 계정이 이미 이어짐 · 이메일과 네이버 계정 둘 다 걸림 | 가입 | 409 `NAVER_ACCOUNT_CONFLICT` · 이메일이 먼저라 409 `EMAIL_ALREADY_EXISTS`. `company` 행이 남지 않음 |
| 9 | 예외 | 같은 확인표로 두 번 · 같은 이메일로 구글 가입 → 네이버 가입 | 가입 | 두 번째는 409이고 회원은 하나 |
| 10 | 예외 | 400·409를 냄 | 로그를 잡음 | 확인표·이메일이 없음 |
| 11 | 회귀 | 네이버 회원이 탈퇴하고 30일이 지남 | 09.3 지우기 → 같은 네이버 계정으로 10.12 | 그 회원의 `NAVER` 행이 지워지고 `SIGNUP_REQUIRED` |

- 테스트가 아니라 리뷰로 보는 것: 07 명세에 API, `schema.sql`·`03-ERD`의 `member_oauth.provider` 설명에 `NAVER`.

## 결과
테스트 35/35 통과 (NaverSignupTest 34·NaverSignupRollbackTest 1, 전체 3,625) · 리뷰 ✅ 반려 0 · 리뷰 지적 「03-ERD `member_oauth` 설명에 NAVER 없음」은 수용 기준 그대로라 이 기록 커밋에서 고침 · 리팩터링 제안(구글·네이버 가입 저장 흐름 묶기)은 적용 안 함(D-100 2번), 매퍼 XML 빈 줄은 PR 전에 정리 · 범위 밖 없음
- 정한 것 (지휘자, 지은 지시 「쭉 돌리기」): 매퍼 이름 `existsByNaverId`·`insertNaver` 그대로, 구글의 500 롤백·Refresh 실패 테스트는 옮기지 않음(같은 트랜잭션 코드 모양이라 UNIQUE 롤백 하나로 봄)
