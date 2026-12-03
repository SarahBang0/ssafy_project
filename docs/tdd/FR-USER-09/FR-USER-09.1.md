# FR-USER-09.1 탈퇴한 날짜 저장과 탈퇴 응답의 날짜
이슈 #537 · PR #552 (#542 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-09.1」](../../requirements/USER.md) · 결정 [D-78](../../decisions/D-78-탈퇴-30일-뒤-지우는-것과-날짜.md) · 커밋 Red d538119c / Green e46b9a7d · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
같은 날 `/req`에서 물어 정한 것(D-78, USER.md FR-USER-09 「정한 것」) 밖에 물은 것은 하나다.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 응답이 바뀌어 기존 탈퇴 테스트를 어디까지 고칠까 | **3곳을 Red 커밋에서 고침** / 꼭 필요한 2곳만 / 응답을 바꾸지 않음 | 3곳 | `MemberWithdrawTest`의 `data: null` 단언, `MemberWithdrawRaceTest`의 `WithdrawService` 생성자에 시계 추가, `MemberWithdrawRollbackTest`에 케이스 6 확인 한 줄. 나머지 단언은 그대로 |

지휘자가 정하고 알린 것: 시계는 `WithdrawService`가 받고 날짜를 `MemberService`에 넘긴다 (`MemberService` 생성자가 그대로라 경합 테스트 2개를 고치지 않아도 된다).

## 테스트 케이스 표 (2026-12-03 승인)
API를 실제로 부르고(H2) 시계를 고정한다. 김철수·이영희 ACTIVE, 비밀번호 `abcd1234`.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상·경계 | 시계 2026-12-03 00:00:00 · 23:59:59 KST | 김철수가 각각 탈퇴 | 둘 다 200, `data`는 `{ rejoinableOn: "2027-01-02" }`뿐, `withdrawn_on` 2026-12-03 |
| 2 | 경계 | 시계 2028-01-30 (윤년) | 탈퇴 | `rejoinableOn` 2028-02-29, `withdrawn_on` 2028-01-30 |
| 3 | 정상 (회귀 보호) | 김철수가 탈퇴함, 새 회원이 가입함 | 이영희와 새 회원의 행을 봄 | 둘 다 `withdrawn_on` NULL |
| 4 | 예외 (회귀 보호) | 김철수 ACTIVE | 틀린 비밀번호로 탈퇴 | 400 `INVALID_CURRENT_PASSWORD`, `withdrawn_on` NULL, 응답에 날짜 없음 |
| 5 | 예외 | 김철수가 12/3에 탈퇴함 | 12/4에 같은 회원으로 다시 탈퇴 | 401 `UNAUTHORIZED`, `withdrawn_on` 2026-12-03 그대로 |
| 6 | 예외 (회귀 보호) | Refresh 삭제가 실패함 | 탈퇴 | 500, ACTIVE 그대로, `withdrawn_on` NULL (`MemberWithdrawRollbackTest`에 한 줄) |

## 결과
새 테스트 6/6 통과 (전체 1,635) · 리뷰 ✅ 반려 0 · 리팩터링 제안(컨트롤러 `var` → `LocalDate`) 적용, 그 뒤 탈퇴 테스트 22개만 다시 통과 · 실제 MySQL의 칸 추가·채우기 SQL·탈퇴는 돌리지 않고 코드로만 봄 (H2) · 범위 밖 없음 · 시간: test-writer 5분 58초, implementer 2분 3초, reviewer 4분 34초
