# FR-USER-05.3 비밀번호 변경
이슈 #241 · PR (미정) · 수용 기준 [USER.md 「FR-USER-05.3」](../../requirements/USER.md) · 결정 [D-62](../../decisions/D-62-내-정보-수정과-탈퇴-규칙.md) · 커밋 Red 19ca399 / Green ac4e173 · `--fast` (케이스 표 승인 때 빠른 모드로 바꿈)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 8줄과 정한 것 3·4·11·12·14번이 규칙·코드·순서를 정해 사람에게 물을 빈틈은 없었다. 지휘자가 확인·정하고 알린 것 (수용 기준에 「→」 줄로 반영):
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 현재 비밀번호가 72바이트 초과 | 400 `INVALID_CURRENT_PASSWORD` (케이스 5) | spring-security-crypto 6.5.11에서 실제로 확인: `matches`는 72바이트 초과면 예외 없이 false, `encode`만 예외. 새 비밀번호는 64자 ASCII라 encode 예외에 안 걸림 |
| 확인 뒤 저장 전에 탈퇴 | 저장도 `status = 'ACTIVE'` 조건, 바뀐 행 0이면 401 (케이스 9) | 05.2 #255 리뷰(예진)와 같은 규칙, 정한 것 9번 |
| `MemberInfo` 주석 | 「로그인·내 정보 응답」으로 고침 (테스트 없음) | #249 리뷰 참고에 「05.3에서 고침」으로 답함 |

## 테스트 케이스 표 (2026-12-01 승인)
H2에 김철수(ACTIVE, 비밀번호 `abcd1234`의 BCrypt 해시)·탈퇴자(INACTIVE)

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 김철수 Access | `PATCH /api/members/me/password` `{ currentPassword: "abcd1234", newPassword: "newpass99" }` | 200 `data: null`. DB 해시가 바뀌고 `$2`로 시작. 로그인 `newpass99` 200, `abcd1234` 401 `INVALID_CREDENTIALS` |
| 2 | 예외 | 김철수 | `newPassword` null · `"abc1234"`(7자) · 65자(`"a1"+"b"×63`) · `"12345678"` · `"abcdefgh"` · `"abcd1234한글"`, 현재는 맞음 | 400 `INVALID_INPUT` 「비밀번호는 8~64자, 영문과 숫자를 포함해야 해요」, 해시 그대로 |
| 3 | 예외 | 김철수 | 새 규칙 위반이 먼저: ① `{ current: "wrong999", new: "abc1234" }` ② 두 칸 다 null ③ 본문 `{}` | 400 `INVALID_INPUT` 비밀번호 메시지, 해시 그대로 |
| 4 | 예외 | 김철수, 새 `newpass99` | `currentPassword` `"wrong999"` · null · `""` · `"abcd1234 "`(뒤 공백, 9자) | 400 `INVALID_CURRENT_PASSWORD` 「현재 비밀번호가 맞지 않아요」, 해시 그대로 |
| 5 | 경계 | 김철수 | `currentPassword` 100자(`"a1"×50`, 100바이트) | 400 `INVALID_CURRENT_PASSWORD` (500 아님) |
| 6 | 예외 | 김철수 | `{ current: "abcd1234", new: "abcd1234" }` | 400 `INVALID_INPUT` 「현재 비밀번호와 다른 비밀번호를 입력해 주세요」, 해시 그대로 |
| 7 | 예외 (회귀 보호) | 김철수 | 본문 없음 | 400 `INVALID_INPUT` 「요청 값이 올바르지 않습니다.」 |
| 8 | 예외 | 탈퇴자 Access | 맞는 입력 · 틀린 입력(`new: "abc"`) | 둘 다 401 `UNAUTHORIZED`, 해시 그대로 |
| 9 | 예외 | 확인 땐 ACTIVE, 저장은 0행 (가짜 매퍼, 단위) | `changePassword` | 401 `UNAUTHORIZED` |
| 10 | 예외 (회귀 보호) | Authorization 헤더 없음 | 맞는 입력 | 401 `UNAUTHORIZED` |

## 결과
테스트 21/21 통과 (케이스 10개, 2·3·4·8번 파라미터화, 7·10번 회귀 보호로 처음부터 통과, 전체 634) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음 · Red 때 표 밖 보조 테스트 1개를 빼고, `MemberService` 생성자를 하나로 합치며 05.2 `MemberUpdateNameRaceTest` 생성자 인자 한 칸을 맞춤(검증 그대로, reviewer 타당 판정) · #260 방식 첫 적용: implementer 44초·reviewer 1분 2초 (05.2는 1분 9초·1분 35초)
