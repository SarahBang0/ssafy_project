# FR-FOLLOW-01.2 회사 팔로우
이슈 #746 · PR #753 (#752 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-01.2」](../../requirements/FOLLOW.md) · 커밋 Red 497ab598 / Green 8f11f5d6 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-05)
지은 님이 01.1~01.3을 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/05) 아래는 지휘자가 정하고 승인 때 보인다.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 탈퇴한 회원이 숫자가 아닌 번호로 부르면 | 401 (6번 글자 그대로) / 400 (게시판처럼 Spring이 먼저 막음) / 경로를 글자로 받아 서비스에서 검사 | 400 | 정한 것 9번이 「번호 형식은 게시판 경로 번호와 같다」고 했고 게시판은 400이다. 6번 문장을 이에 맞게 고침 |
| `followerCount`를 어디서 세나 (#748 참고 2) | 서비스에 트랜잭션 없이 넣기·세기를 각각 자동 커밋 / 넣기 트랜잭션 뒤 새 트랜잭션 / 같은 트랜잭션 | 트랜잭션 없음 | 넣기 한 문장뿐이라 묶을 것이 없고, 유일 키 예외를 잡아도 롤백 전용이 남지 않으며, 세기는 새 문장이라 상대가 커밋한 행이 보인다 |

작은 선택: 패키지 `follow`(`controller`·`service`·`dto`). 응답 `FollowResult(following, alreadyFollowing, followerCount)`. 오류 코드 `COMPANY_NOT_FOUND`「회사를 찾을 수 없어요」, `CANNOT_FOLLOW_OWN_COMPANY`「내 회사는 팔로우할 수 없어요」. 확인 순서: 탈퇴 401 → 자기 회사 400 → 이미 팔로우 200 → ACTIVE 회원 없는 회사 404 → 넣기. `created_at`은 KST 초 단위로 자른 시각 (게시판과 같음).

## 테스트 케이스 표 (2026-12-05, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 정상 | 회사 10의 회원 M1이 회사 20(ACTIVE 회원 있음)을 팔로우, 시계 고정 | 200 `{following:true, alreadyFollowing:false, followerCount:1}`, 행 1개, `created_at`=고정 시각(KST, 초) |
| 2 | 정상 | 회사 20을 ACTIVE M3·INACTIVE M4가 이미 팔로우, M1이 팔로우 | `followerCount` 2 (새 팔로우 포함, INACTIVE 빼고) |
| 3 | 경계 | M1이 회사 20을 이미 팔로우, 다시 팔로우 | 200 `alreadyFollowing:true`, 행 1개, `created_at` 그대로 |
| 4 | 경계 | M1이 이미 팔로우한 회사 30의 회원이 모두 INACTIVE, 다시 팔로우 | 200 `alreadyFollowing:true` (404 아님) |
| 5 | 예외 | M1이 자기 회사 10 | 400 `CANNOT_FOLLOW_OWN_COMPANY`, 행 없음 |
| 6 | 예외 | 없는 회사 9999 / 0 / -1 / `9223372036854775807` | 404 `COMPANY_NOT_FOUND`, 행 없음 |
| 7 | 예외 | 회원이 모두 INACTIVE인 회사 30 (팔로우 안 함) | 404 `COMPANY_NOT_FOUND`, 행 없음 |
| 8 | 예외 (회귀 보호) | 번호 `abc` / `1.5` / `99999999999999999999` (탈퇴한 회원의 Access 포함) | 400 `INVALID_INPUT`, `follow` 매퍼 호출 없음 |
| 9 | 예외 | Access 없음 / 잘못된 Access / 탈퇴한 회원 M4의 Access로 회사 20, 자기 회사 10, 없는 회사 0 | 401, 행 없음 |
| 10 | 예외 | 넣기가 `DuplicateKeyException`을 던짐 (동시 요청 흉내) / 다른 `DataAccessException`을 던짐 | 200 `alreadyFollowing:true` / 500 `INTERNAL_ERROR` |
| 11 | 문서 | 07 에러 코드 목록과 팔로우 줄 | 두 코드와 요청·응답·에러가 적혀 있음 (테스트 없음) |

## 결과
새 테스트 11개(케이스 10번을 둘로 나눔, 8번은 회귀 보호로 처음부터 통과), 전체 백엔드 2,257 통과 / 실패 0 · 리뷰 ✅ 승인, 반려 0번 · 리팩터링 제안 없음 · 범위 밖 없음 · 막힌 것 없음. 테스트 DB는 H2다.
- **MySQL 8.4.11 확인 (2026-12-05, 임시로 띄운 빈 DB)**: `schema.sql`을 두 번 돌려도 오류 없이 `follow`(유일·외래 키·인덱스)가 생긴다. 팔로우 API 테스트 19개(01.2 11개·01.3 8개)가 통과했다. 같은 회원이 같은 회사를 동시에 두 번 팔로우하게 30번 보냈고, 30번 모두 둘 다 200이고 하나만 `alreadyFollowing: true`, 둘 다 `followerCount` 1, 행 1개였다 (커밋하지 않은 임시 테스트, 수용 기준 7번). 매퍼 테스트 16개 중 1개(`created_at` 읽기)는 테스트가 값을 `Timestamp`로 바꾸는데 MySQL 드라이버는 `LocalDateTime`을 돌려줘 실패한다. 테스트 쪽 형 변환 문제이고 저장된 값은 같다 (팀 테스트 DB는 H2, 07.4 테스트도 같은 방식)
