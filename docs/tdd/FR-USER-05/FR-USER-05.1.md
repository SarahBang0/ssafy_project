# FR-USER-05.1 내 정보 조회
이슈 #239 · PR #249 (#245 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-05.1」](../../requirements/USER.md) · 결정 [D-62](../../decisions/D-62-내-정보-수정과-탈퇴-규칙.md) · 커밋 Red 6589e10 / Green 08b9460 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 4줄과 정한 것 1·9번이 응답 키·INACTIVE·401을 정해 사람에게 물을 빈틈은 없었다. 지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 코드 자리 | 새 `MemberController`(`/api/members`)·`MemberService`. `AuthService`는 로그인·가입만 | 마이페이지 API 4개(05.1~05.5)가 모일 곳 |
| 응답 값의 출처 | 토큰이 아니라 DB (이름·회사명은 토큰에 없음) | 정한 것 1번 (로그인 `member`와 같은 값) |
| 회원 조회 | `id` + `status = 'ACTIVE'` 매퍼 쿼리 하나, 없으면 401 `UNAUTHORIZED` | 정한 것 9번 |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | ACTIVE 회원 `kim@a.com`(김철수, OWNER, 회사 「가나다건설」) Access | `GET /api/members/me` | 200, `data` = `{ id, name: 김철수, email: kim@a.com, role: OWNER, companyId, companyName: 가나다건설 }` |
| 2 | 정상 | #1 | 같음 | `data` 키가 정확히 6개, `passwordHash`·`status` 없음 |
| 3 | 정상 | 회원 A·B, A의 Access | 같음 | A의 정보만 |
| 4 | 정상 | #1 + 로그인 응답 | 로그인 → 그 Access로 조회 | 조회 `data` = 로그인 응답 `member` |
| 5 | 예외 | Access 유효, 회원 INACTIVE | 같음 | 401 `UNAUTHORIZED` |
| 6 | 예외 | Access 유효, 그 id 회원 없음 | 같음 | 401 `UNAUTHORIZED` |
| 7 | 예외 (회귀 보호) | Authorization 헤더 없음 | 같음 | 401 `UNAUTHORIZED` (02.3) |
| 8 | 예외 (회귀 보호) | 만료된 Access (시계 주입) | 같음 | 401 `UNAUTHORIZED` (02.3) |

## 결과
테스트 8/8 통과 (7·8번은 회귀 보호로 처음부터 통과, 전체 598) · 리뷰 ✅ 반려 0 · 리팩터링 제안 2건(XML 줄바꿈 경고, `findByEmail`과 SELECT 비슷함) 적용 안 함 · 범위 밖 없음 · 새 쿼리 `findActiveInfoById`가 해시·상태를 읽지 않고 `MemberInfo`로 바로 받음
