# FR-USER-07.1 칸 두 개와 내 정보의 회원 종류

이슈 #1293 · PR #1334 (#1300 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-07.1」](../../requirements/USER.md) · 커밋 Red 6ccb2b34 / Green 1a51c0bd

## 빈틈 질문

- 회원 종류를 둘 곳 → 대안: `company.type` / `member.member_type` / 칸 없이 추론. **`member.member_type`** (D-101 2번, 2026-12-10 지은).
- `memberType`을 내리는 곳 → 내 정보만, 로그인·가입 응답은 그대로 (정한 것 7번, 작은 선택).
- 사용자가 「TDD 한 번에 돌리고 마지막에 PR 승인」을 골라(12/10) 케이스 표는 기록에 남기고 마지막에 함께 보인다.

## 테스트 케이스 표 (2026-12-10, 마지막에 함께 승인)

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 예외 | 두 회사에 같은 `invite_code` | H2에서 무결성 위반 | 1 |
| 2 | 경계 | 두 회사 모두 `invite_code` NULL | 저장됨 | 1 |
| 3 | 예외 | `member_type = 'FOO'` | CHECK 위반 | 2 |
| 4 | 정상 | `member_type` 없이 회원 행 넣기 | `COMPANY` | 2 |
| 5 | 정상 | `PERSONAL` 회원이 `GET /api/members/me` | `data.memberType = "PERSONAL"` | 3 |
| 6 | 정상 | 기존 회원이 내 정보 | `memberType = "COMPANY"`, 다른 칸 그대로 | 3 |

- 기존 `MemberMeTest`를 Red에서 함께 맞춤 (요구사항 변경): 내 정보 키 8개 → `memberType` 포함 9개, 로그인 `member`와 비교할 때 `memberType`도 뺌 (로그인 응답엔 안 넣음, 정한 것 7번). BOARD-03.8 때 키 목록에 `bid`를 더한 것과 같은 방식.

## 결과

테스트 새 8개(스키마 4·내 정보 2·기존 `MemberMeTest` 2곳 맞춤) 모두 통과, `member.*` 488개 통과 (전체는 PR CI). reviewer ✅ 반려 0, 리팩터링 제안 없음. 정한 것: 로그인·가입 응답을 그대로 두려고 회원 종류만 읽는 쿼리 `findActiveMemberTypeById`를 따로 둠 (내 정보 쿼리 하나 더). 범위 밖: 07 명세 `PATCH /me` 행 「위와 같은 모양」 모순 → backlog.
