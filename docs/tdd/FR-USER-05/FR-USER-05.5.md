# FR-USER-05.5 탈퇴
이슈 #243 · PR (미정) · 수용 기준 [USER.md 「FR-USER-05.5」](../../requirements/USER.md) · 결정 [D-62](../../decisions/D-62-내-정보-수정과-탈퇴-규칙.md)·[D-63](../../decisions/D-63-Refresh-쿠키·발급-공용-클래스.md) · 커밋 Red 18f54c4 / Green 9a1085e · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| INACTIVE 회원이 본문 없이 보내면? (본문 없음 400과 검사 순서 회원 401 → 입력 400이 둘 다 해당) | A. 401 (본문 선택으로 받아 서비스가 회원부터) / B. 400 `INVALID_CURRENT_PASSWORD` (본문 없음 먼저) / C. 테스트에서 빼기 | **A** | 정한 것 12번 순서 그대로. 본문 없음을 `INVALID_CURRENT_PASSWORD`로 내리려면 어차피 본문을 선택으로 받아야 한다. 05.2의 400은 Spring이 먼저 막은 결과일 뿐 |

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 트랜잭션 범위 | 새 `WithdrawService`(`TransactionTemplate`)가 INACTIVE 전환 → Refresh 전체 삭제를 묶고, 쿠키는 커밋 뒤 컨트롤러가 `RefreshCookies.clear` | 05.4 `PasswordChangeService`와 같은 모양, 정한 것 13번 |
| 케이스 11개 (10개 초과) | 쪼개지 않음 | 9번은 회귀 보호, 나머지는 수용 기준 한 줄씩 |

## 테스트 케이스 표 (2026-12-02 승인)
H2에 김철수(ACTIVE, 비밀번호 `abcd1234`)와 그의 Refresh 행 2개, 이영희(ACTIVE)와 그의 행 1개.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 김철수 Access | `DELETE /api/members/me` `{password:"abcd1234"}` | 200, `data: null`. 김철수 status INACTIVE, Refresh 행 0개. `Set-Cookie: refresh_token` Max-Age 0, Path `/api/auth`, HttpOnly. `member`·`company` 행 남음. 이영희 ACTIVE·행 1개 그대로 |
| 2 | 정상 | #1 뒤 | 같은 이메일·비밀번호 로그인 / 같은 이메일 가입 / 중복 확인 | 401 `INVALID_CREDENTIALS` / 409 `EMAIL_ALREADY_EXISTS` / `available: false` |
| 3 | 경계 | 김철수 Refresh 행 0개 | 맞는 비밀번호로 탈퇴 | 200, INACTIVE, 쿠키 지움 |
| 4 | 예외 | 김철수 | 비밀번호 `abcd1235` | 400 `INVALID_CURRENT_PASSWORD` 「현재 비밀번호가 맞지 않아요」. ACTIVE·행 2개 그대로, `Set-Cookie` 없음 |
| 5 | 예외 | 김철수 | `password` null / `""` / 본문 `{}` / `" abcd1234 "`(10자) | 넷 다 #4와 같음 |
| 6 | 예외 | 김철수 | 본문 없음 | 400 `INVALID_CURRENT_PASSWORD`, 그대로 |
| 7 | 예외 | 탈퇴자 Access (그의 Refresh 행 1개) | 맞는 비밀번호 / 틀린 비밀번호 / 본문 없음 | 셋 다 401 `UNAUTHORIZED`, 행 그대로, `Set-Cookie` 없음 |
| 8 | 예외 | 김철수 | 같은 Access로 두 번 탈퇴 | 첫 번째 200, 두 번째 401 |
| 9 | 예외 (회귀 보호) | Access 없음 | 탈퇴 | 401 |
| 10 | 경계 (동시) | 단위: 비밀번호 확인 땐 ACTIVE 해시, INACTIVE 전환은 0행인 가짜 매퍼 | 탈퇴 | 401, Refresh 삭제 호출 없음 |
| 11 | 예외 (되돌리기) | `deleteRefreshTokensByMember`만 예외인 매퍼 (진짜 매퍼에 위임) | 탈퇴 | 500 `INTERNAL_ERROR`. status ACTIVE, 행 2개 그대로, `Set-Cookie` 없음 |

## 결과
테스트 16/16 통과 (9번은 회귀 보호로 처음부터 통과, 전체 782) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 (참고: `withdraw`·`changePassword`의 ACTIVE 해시 확인 → 비밀번호 비교가 비슷하나 두 곳뿐이고 검사 순서가 달라 합치지 않음) · 범위 밖 없음 · `--fast`로 진행
