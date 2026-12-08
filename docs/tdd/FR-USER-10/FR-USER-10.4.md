# FR-USER-10.4 이미 가입한 회원에 구글 잇기
이슈 #558 · PR #977 · 수용 기준 [USER.md 「FR-USER-10.4」](../../requirements/USER.md) · 결정 [D-79](../../decisions/D-79-구글-로그인-흐름과-비밀번호-없는-회원.md) 3·5번 · 커밋 Red `1fe33a74` / Green `d6de6c60` · `--fast` (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)
새로 물을 것이 없었다. 수용 기준에 확인 순서(비밀번호 빈 값 400 → 확인표 400 → 회원·비밀번호 401 → 409)와 실패 코드가 모두 있다.

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 「비밀번호 없는 회원」(7번)은 develop 기준(10.5 머지 전)으로 만든다. `password_hash`가 NULL이면 비밀번호가 맞을 수 없어 401이다.

## 테스트 케이스 표 (2026-12-08, `--fast`)

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 비밀번호 있는 ACTIVE 회원, 같은 이메일의 `link` 확인표 | `POST /api/auth/google/link` 맞는 비밀번호 | 200 `accessToken`·`member`(`status` 없음), Refresh 쿠키, `member_oauth` 1행, 회원 id·회사·`password_hash` 그대로 |
| 2 | 정상 | 1번 뒤 | 비밀번호 로그인 / 같은 구글 계정으로 `POST /api/auth/google` | 200 / `LOGGED_IN` |
| 3 | 예외 | 같은 상황 | 틀린 비밀번호 → 같은 확인표로 맞는 비밀번호 | 401 `INVALID_CREDENTIALS`(행·쿠키 없음) → 200 |
| 4 | 예외 | - | `password` null / `""` / 공백뿐 (파라미터 3) | 400 `INVALID_INPUT` |
| 5 | 예외 | - | 확인표 null / `""` / 위조 / 만료 / 용도 `signup` (파라미터 5) | 400 `INVALID_GOOGLE_TICKET`, 행 없음 |
| 6 | 예외 | - | 본문 없음 / 깨진 JSON | 400 `INVALID_INPUT` |
| 7 | 예외 | 확인표 뒤 탈퇴함 / 회원 없음 / 비밀번호 없는 회원 (파라미터 3) | 잇기 | 401 `INVALID_CREDENTIALS`, 행 없음 |
| 8 | 예외 | 그 회원에 다른 구글 계정 이어짐 / 그 구글 계정이 다른 회원에 이어짐 | 맞는 비밀번호로 잇기 | 409 `GOOGLE_ACCOUNT_CONFLICT`, 행 그대로 |
| 9 | 경계 | 빈 비밀번호 + 위조 확인표 / 틀린 비밀번호 + 이미 이어짐 | 잇기 | 400 `INVALID_INPUT` / 401 (확인 순서) |
| 10 | 경계 | 같은 확인표·비밀번호 | 두 요청 동시에 | 하나 200, 하나 409(500 아님), `member_oauth` 1행 |

07 명세는 reviewer가 확인한다.

## 결과

- 새 테스트 26개(`GoogleLinkTest` 25, `GoogleLinkRaceTest` 1) 통과, 전체 백엔드 2,951 통과·`spotlessCheck` 통과.
- 구현: `GoogleLinkService`가 빈 비밀번호 400 → 확인표(용도 `link`) 400 → 회원·비밀번호 401(회원 없음·해시 NULL이면 더미 해시와 비교, D-56) → 409 순서. 저장은 `insertGoogleIfActive`(`INSERT … SELECT … WHERE status='ACTIVE'`, 0행이면 401), UNIQUE 위반은 409. 토큰은 커밋 뒤 로그인과 같은 코드.
- 동시성 테스트는 실제 스레드 2개라 H2에서 차례로 처리돼도 통과할 수 있어, UNIQUE → 409 경로는 리뷰어가 코드와 `schema.sql` UNIQUE 두 개로 확인했다.
- 리뷰 ✅ 승인, 반려 0회. 리팩터링 제안 2개 중 같은 결과 분기 줄이기만 적용 (지은). 더미 해시 상수 모으기는 `AuthService`를 #966도 고쳐 충돌을 피하려고 `docs/backlog.md`로.
- 범위 밖: 위 backlog 한 줄.
