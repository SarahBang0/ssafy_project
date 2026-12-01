# FR-USER-02.2 로그인 API
이슈 #150 · PR #179 (#177 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-02.2」](../../requirements/USER.md) · 결정 [D-56](../../decisions/D-56-BCrypt와-로그인-입력-규칙.md) · 커밋 수용 기준 801260a / Red d0db8f5 / Green 07a905b · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| BCrypt 라이브러리 | A `spring-security-crypto`만 / B `spring-boot-starter-security` / C jBCrypt / D at.favre bcrypt | A | 필터 없이 표준 `PasswordEncoder`, 02.3 결정을 당기지 않음 (D-56 1번) |
| 비밀번호 앞뒤 공백 | A 그대로 비교 / B 빼고 비교 / C 있으면 400 | A | 표준, 가입에 규칙이 더 필요 없음 (D-56 2번) |
| 이메일 형식 판정 | A 공백 뺀 뒤 `@Email` / B A + 도메인 점 필수 / C `@`만 | A | 표준, 가입과 같게 (D-56 3번) |

## 테스트 케이스 표 (2026-12-01 승인)
고정 시계 KST 2026-12-01 10:00:00 · H2에 회사 「가나다건설」(id 10) + 회원 id 1 `name@company.com` / `Passw0rd!`(BCrypt) / OWNER / ACTIVE

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 위 회원 | `POST /api/auth/login` 맞는 값 | 200, `success: true`, `data.member` = {1, 이름, `name@company.com`, OWNER, 10, 가나다건설}, `accessToken`을 02.1로 검사하면 회원 1·회사 10·OWNER |
| 2 | 정상 | 1번 응답 | 쿠키·DB 확인 | 쿠키 `refresh_token`: HttpOnly, Path `/api/auth`, Max-Age 1209600. 본문에 그 값 없음. `refresh_token` 1행, `token_hash` = 쿠키 값의 SHA-256, `expires_at` = 12/15 10:00:00 |
| 3 | 경계 | 위 회원 | 이메일 `" Name@Company.com "` | 200, 회원 1로 로그인 |
| 4 | 정상 | 위 회원 | 두 번 로그인 | 행 2개, 첫 행(id·해시·만료) 그대로 |
| 5 | 예외 | 없는 이메일 · 틀린 비밀번호 · INACTIVE 회원 | 로그인 | 셋 다 401 `INVALID_CREDENTIALS`, 메시지 「이메일 또는 비밀번호가 맞지 않아요」 동일, `Set-Cookie` 없음, 행 수 그대로 |
| 6 | 예외 | 이메일 null·`""`·`"   "` / 비밀번호 null·`""`·`"   "` | 로그인 | 400 `INVALID_INPUT`, 행 그대로 |
| 7 | 예외·경계 | 이메일 `"abc"`·`"a@"` / `"a@b"` | 로그인 | 앞 둘은 400. `a@b`는 401 (없는 회원) |
| 8 | 경계 | 비밀번호 `" Passw0rd! "` | 로그인 | 401 |
| 9 | 경계 | 틀린 비밀번호 10번 | 그 뒤 맞는 비밀번호 | 200 (잠금 없음) |
| 10 | 예외 | 없는 이메일 / 있는 회원 틀린 비밀번호 | 로그인 | 비밀번호 비교가 각각 정확히 1번 (없는 이메일은 고정 더미 해시로) |

## 결과
테스트 23/23 통과 (전체 323) · 리뷰 ✅ 반려 0 · 리팩터링 제안 3건 적용 안 함: 쿠키 이름·경로·14일 상수 → 02.4·02.5, `"ACTIVE"` 비교 → USER-01·05, 쿠키 Secure·SameSite → OPS-01 (USER.md 확인 필요) · 범위 밖 없음 · Mockito 대신 비교 횟수를 세는 가짜 `PasswordEncoder` 빈
