# FR-USER-01.2 이메일 중복 확인
이슈 #190 · PR #222 (#212 위에서 만들고 그 머지 뒤 develop 대상) · 수용 기준 [USER.md 「FR-USER-01.2」](../../requirements/USER.md) · 결정 [D-57](../../decisions/D-57-가입-규칙과-응답.md) · 커밋 Red 1ec2490 / Green 2a455c7 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준·정한 것 5·6·13번이 응답·INACTIVE·400을 정해 사람에게 물을 빈틈은 없었다. 지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| `email` 파라미터가 아예 없을 때 | Spring 기본 400이 아니라 01.1 이메일 메시지와 같은 400 `INVALID_INPUT` | 수용 기준 「파라미터 없음·빈 값·형식 오류 → 400 (01.1 이메일 메시지)」 |
| 중복 판정 조회 | `MemberMapper.existsByEmail` 하나 (INACTIVE 포함), 01.3 가입도 같이 씀 | 정한 것 13번 |

## 테스트 케이스 표 (2026-12-01 승인)
H2에 `a@b.com`(ACTIVE)·`gone@b.com`(INACTIVE) 회원

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 없는 이메일 `new@b.com` | Access 없이 `GET /api/auth/email-check?email=new@b.com` | 200 `data: { available: true }` |
| 2 | 정상 | 있는 이메일 | `?email=a@b.com` | 200 `{ available: false }` |
| 3 | 경계 | 앞뒤 공백·대문자 | `?email=%20A@B.COM` | 200 `{ available: false }` |
| 4 | 경계 | INACTIVE 회원 | `?email=gone@b.com` | 200 `{ available: false }` |
| 5 | 예외 | 파라미터 없음 | `GET /api/auth/email-check` | 400 `INVALID_INPUT` 「이메일 형식이 올바르지 않아요」 |
| 6 | 예외 | 빈 값 · `abc` · 101자 | `?email=…` | 400 + 같은 메시지, `available` 없음 |
| 7 | 정상 | 유효한 이메일 + 만료된 Access 헤더 | 중복 확인 | 200 |

## 결과
테스트 9/9 통과 (케이스 6을 빈 값·형식·101자로 나눔, 전체 514) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음
