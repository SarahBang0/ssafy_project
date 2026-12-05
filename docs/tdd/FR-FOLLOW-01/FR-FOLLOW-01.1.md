# FR-FOLLOW-01.1 `follow` 테이블과 매퍼
이슈 #745 · PR (미정, #748 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-01.1」](../../requirements/FOLLOW.md) · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-05)
지은 님이 01.1~01.3을 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/05), 새로 물을 빈틈은 없었다. 수용 기준과 「정한 것」 1~10번으로 케이스를 만들었다.

작은 선택: 새 도메인 패키지 `follow`(`mapper`), 매퍼 `FollowMapper`. `created_at`은 넣는 쪽이 값으로 넘긴다 (시계는 01.2 서비스가 주입받음). 외래 키 이름 `fk_follow_member`·`fk_follow_company`, 유일 키 `uk_follow_member_company`. 팔로워 수 조회를 위해 `company_id` 인덱스를 둔다.

## 테스트 케이스 표 (2026-12-05, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 회원 M1이 회사 C2를 시각 T로 넣기 | `follow` 1행, `member_id`·`company_id`·`created_at`=T |
| 2 | 예외 | 같은 (M1, C2)를 두 번 넣기 | 두 번째가 `DuplicateKeyException`, 행 1개 |
| 3 | 정상 | (M1, C2) 뒤 (M2, C2)와 (M1, C3) | 모두 들어가 3행 |
| 4 | 예외 | 없는 회원 번호 / 없는 회사 번호로 넣기 | `DataIntegrityViolationException` (외래 키), 행 없음 |
| 5 | 정상 | (M1, C2)·(M2, C2)가 있을 때 (M1, C2) 지우기 | 1을 돌려주고 (M1, C2)만 없어짐, (M2, C2)는 그대로 |
| 6 | 경계 | 없는 (M1, C3) 지우기 | 0, 다른 행 그대로 |
| 7 | 정상 | 있는지: 넣은 (M1, C2) / 안 넣은 (M1, C3) / 지운 뒤 (M1, C2) | 참 / 거짓 / 거짓 |
| 8 | 정상 | C2를 ACTIVE 2명 + INACTIVE 1명이 팔로우, C3을 ACTIVE 1명이 팔로우 | C2 팔로워 수 2 (C3 것은 세지 않음) |
| 9 | 경계 | 팔로우가 없는 회사 / 없는 회사 번호 | 0 |
| 10 | 정상·경계 | ACTIVE 회원이 있는 회사 / 회원이 모두 INACTIVE인 회사 / 없는 회사 번호 | 참 / 거짓 / 거짓 |

## 결과
(미정)
