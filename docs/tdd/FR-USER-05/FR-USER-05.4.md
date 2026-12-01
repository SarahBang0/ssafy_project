# FR-USER-05.4 비밀번호 변경 뒤 로그인 정리
이슈 #242 · PR #265 (#263 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-05.4」](../../requirements/USER.md) · 결정 [D-62](../../decisions/D-62-내-정보-수정과-탈퇴-규칙.md)·[D-63](../../decisions/D-63-Refresh-쿠키·발급-공용-클래스.md) · 커밋 Red 8c81f82 / Green 9964d43 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 로그인과 같은 쿠키·발급 코드를 어디에 둘까 (지금 `AuthController`·`AuthService` 안 private) | A. 공용 클래스 두 개(`RefreshCookies`·`RefreshTokenService`) / B. 발급만 public + 쿠키 상수 공유 / C. 비번 변경·탈퇴를 Auth 쪽으로 | **A** (D-63) | 다섯 API가 같은 쿠키, 한 곳만 고치면 됨. 05.5도 씀 |

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 트랜잭션 범위 | 해시 저장 → 회원 행 모두 삭제 → 새 행 저장이 한 트랜잭션, 쿠키는 커밋 뒤 컨트롤러가 붙임 | 정한 것 13번 |
| 응답 본문 | 05.3 그대로 `data: null`, Access는 다시 주지 않음 | 정한 것 5번 |

## 테스트 케이스 표 (2026-12-01 승인)
H2에 김철수(ACTIVE, 비밀번호 `abcd1234`)와 그의 Refresh 행 2개(기기 A·B), 이영희와 그의 행 1개. 시계 2026-12-01 10:00 KST 고정.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 김철수 Access | `PATCH /api/members/me/password` (맞는 입력) | 200. `Set-Cookie: refresh_token` HttpOnly, Path `/api/auth`, Max-Age 1209600. 김철수 행 정확히 1개 (해시 = 쿠키 값의 해시, `expires_at` 2026-12-15 10:00). 이영희 행 그대로 |
| 2 | 정상 | #1 뒤 | 기기 A·B 옛 Refresh로 `POST /api/auth/refresh` · 새 쿠키로 재발급 | 옛 것 둘 다 401, 새 것 200 |
| 3 | 경계 | 김철수 행 0개 | 비밀번호 변경 | 200, 새 쿠키, 행 1개 |
| 4 | 예외 (회귀 보호) | 김철수 | 현재 비밀번호 틀림 (05.3의 400) | 400, 김철수 행 2개 그대로, `Set-Cookie` 없음 |
| 5 | 예외 (회귀 보호) | 탈퇴자 Access (그의 행 1개) | 맞는 입력 | 401, 행 그대로, `Set-Cookie` 없음 |
| 6 | 예외 | `insertRefreshToken`만 예외인 매퍼 (진짜 매퍼에 위임) | 비밀번호 변경 | 500 `INTERNAL_ERROR`. 해시 그대로(옛 비밀번호 로그인 200), 김철수 행 2개 그대로, `Set-Cookie` 없음 |
| 7 | 회귀 보호 | 기존 `AuthLoginTest`·`SignupLoginTest`·`AuthLogoutTest`·`AuthRefreshTest` | 쿠키·발급 코드를 공용 클래스로 옮긴 뒤 | 모두 그대로 통과 (새 테스트 없음) |

## 결과
테스트 6/6 통과 (4·5번은 회귀 보호로 처음부터 통과, 7번은 기존 로그인·가입·로그아웃·재발급 테스트로 확인, 전체 640) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 (사소: `RefreshCookies.PATH` private 가능, 적용 안 함) · 범위 밖 없음 · 구현 때 트랜잭션을 `MemberService`가 아니라 새 `PasswordChangeService`(`TransactionTemplate`)가 묶음: `MemberService` 생성자를 바꾸면 05.2·05.3 단위 테스트가 깨져서 (D-63 영향 칸에 적음) · 시간: test-writer 1분 38초, implementer 1분 50초(리팩터링 포함), reviewer 약 1분
