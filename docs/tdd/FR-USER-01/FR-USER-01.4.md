# FR-USER-01.4 가입 직후 바로 로그인
이슈 #192 · PR #226 (#225 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-01.4」](../../requirements/USER.md) · 결정 [D-57](../../decisions/D-57-가입-규칙과-응답.md) · 커밋 Red 2481b87 / Green f6fafb2 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준·정한 것 1·7·9번이 응답·쿠키·순서를 정해 사람에게 물을 빈틈은 없었다. 지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 토큰 발급 시점 | 회사·회원 저장 트랜잭션이 끝난 뒤 발급·Refresh 행 저장 | 정한 것 9번. 토큰 단계 실패 때 회원이 남는 것은 backlog(12/01)에 적힌 동작 |
| 응답 객체 | 가입 응답을 로그인과 같은 `LoginResponse`로 | 「로그인 응답을 만드는 코드는 02.2와 같은 것」, 01.3 테스트는 `data.member`만 봄 |

## 테스트 케이스 표 (2026-12-01 승인)
고정 시계 KST 12/01 10:00

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 빈 DB, 정상 입력 | `POST /api/auth/signup` | 201, `data.accessToken` 있음, `data.member` = {id, name, email, role OWNER, companyId, companyName} |
| 2 | 정상 | #1 | 가입 | `accessToken`을 풀면 새 회원 id·새 회사 id·OWNER |
| 3 | 정상 | #1 | 가입 | `Set-Cookie: refresh_token=…; HttpOnly; Path=/api/auth; Max-Age=1209600` |
| 4 | 정상 | #1 | 가입 | `refresh_token` 1행: 해시 = 쿠키 값 SHA-256, 만료 12/15 10:00 |
| 5 | 정상 | #1 | 가입 | 본문에 Refresh 원문·`refreshToken` 키 없음 |
| 6 | 정상 | 가입 응답의 쿠키 | `POST /api/auth/refresh` | 200 |
| 7 | 정상 | 가입한 회원 | 같은 이메일·비밀번호로 로그인 | 로그인 `data.member` = 가입 `data.member` |
| 8 | 예외 | 이미 있는 이메일 | 가입 | 409, `Set-Cookie` 없음, `refresh_token` 0행 |
| 9 | 예외 | 비밀번호 규칙 위반 | 가입 | 400, `Set-Cookie` 없음, `refresh_token` 0행 |

## 결과
테스트 9/9 통과 (7·8·9는 회귀 보호로 Red 때부터 통과, 전체 534) · 리뷰 ✅ 반려 0 · 리팩터링 제안 3건 중 1건 적용(`AuthService` 클래스 설명), 2건 적용 안 함(쿠키 메서드 이름, 14일 상수) · 범위 밖 없음 · 저장만 `TransactionTemplate`으로 감싸 커밋 뒤 토큰 발급, 로그인과 같은 `issueLogin`·쿠키 코드 사용 · 안 쓰이게 된 `SignupResponse` 삭제
