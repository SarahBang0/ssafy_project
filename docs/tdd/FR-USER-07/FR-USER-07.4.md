# FR-USER-07.4 이메일 가입이 갈래대로 회사 정하기

이슈 #1296 · PR #1337 (07.3 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-07.4」](../../requirements/USER.md) · 커밋 Red e48fdb80 / Green c1bed8e8

## 빈틈 질문

- 오류 순서 → 400 `INVALID_INPUT` → 409 `EMAIL_ALREADY_EXISTS` → 400 `INVITE_CODE_INVALID` (정한 것 6번).
- 틀린 코드 종류 → 없는 코드·8자 아님·재발급 전 옛 코드·대표가 ACTIVE 아닌 회사 모두 같은 400 (정한 것 6번, 지은).
- 대표 탈퇴와 코드 가입이 동시에 오면 → 막지 않음, backlog (정한 것 10번, 12/10 지은).
- 구글 가입은 07.6에서 (이번엔 `GoogleSignupService`를 고치지 않는다).
- 사용자가 「TDD 한 번에 돌리고 마지막에 PR 승인」을 골라(12/10) 케이스 표는 기록에 남기고 마지막에 함께 보인다.

## 테스트 케이스 표 (2026-12-10, 마지막에 함께 승인)

`POST /api/auth/signup` 통합 테스트. 코드 `K7MX4QPA`인 회사 A(대표 ACTIVE)를 미리 둔다.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | `memberType` 없음 + 회사명 (기존 요청 모양) | 201, 새 회사 1행·OWNER·`COMPANY` (기존 가입 테스트도 그대로 통과) | 1 |
| 2 | 정상 | `COMPANY` + 코드 `" k7mx4qpa "` | 201, A의 MEMBER·`COMPANY`, `company` 행 수 그대로, 응답 `companyId`·`companyName` = A, `role` = `MEMBER` | 2 |
| 3 | 정상 | `PERSONAL` + 상호 「한빛상사」 / 상호 없음 | 201, 새 회사(「한빛상사」 / 가입 이름)·OWNER·`PERSONAL` | 3 |
| 4 | 예외 | 없는 코드 `ZZZZZZZZ` · 7자 `K7MX4QP` | 400 `INVITE_CODE_INVALID`, `member`·`company` 행 수 그대로 | 4 |
| 5 | 예외 | 재발급 전 옛 코드 (A의 코드를 바꾼 뒤 옛 값) | 400 `INVITE_CODE_INVALID` | 4 |
| 6 | 예외 | 대표가 INACTIVE인 회사 B의 코드 | 400 `INVITE_CODE_INVALID` | 4 |
| 7 | 순서 | 이미 있는 이메일 + 틀린 코드 | 409 `EMAIL_ALREADY_EXISTS` | 5 |
| 8 | 순서 | `COMPANY` 회사명·코드 둘 다 + 틀린 코드 | 400 `INVALID_INPUT` (조합 메시지) | 5 |
| 9 | 예외 | 4번 실패 뒤 | `Set-Cookie` 없음, `refresh_token` 행 수 그대로 | 6 |

Red(12/10): 새 테스트 12개(3·4번은 둘씩), 1번만 처음부터 통과(회귀 보호). 7번은 회사명이 없어 형식 400이 먼저라 미구현 실패. 가입은 저장이라 경계와 실패까지 둔다 (D-70).

## 결과

새 테스트 12개 통과, 가입·구글 관련 154개 통과, `member.*` 518개 통과 (전체는 PR CI). reviewer ✅ 반려 0. 구현 중 USER-01 가입 테스트(회사명 공백 → 회사명 메시지)와 07.3 「둘 다 공백 → 조합 메시지」가 부딪혀 지은이 「회사명 메시지 유지」를 고름 → 정한 것 5번 단서, 07.3 테스트 6번 고침·6-1 추가(07.3 기록 「바뀐 것」), 규칙은 검사기 안으로. 리뷰 제안: 07 명세에 단서 한 줄(반영함), 종류·역할 문자열 상수화와 `SignupRequest` 4인자 보조 생성자 정리(배치 끝에 묻기). 정한 것: 구글 가입이 쓰는 `insertMember`는 그대로 두고 `insertMemberWithRole`을 더함, 코드 조회는 「코드 일치 + 대표 ACTIVE」를 SQL 한 번에. 범위 밖: 없음.
