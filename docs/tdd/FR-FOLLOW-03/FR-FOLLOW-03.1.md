# FR-FOLLOW-03.1 `agency_follow` 테이블과 매퍼
이슈 #1259 · PR #1314 (#1270 위에 쌓음) · 수용 기준 [FOLLOW.md 「FR-FOLLOW-03.1」](../../requirements/FOLLOW.md) · 커밋 Red 305f8b28 / Green 26a1da1d · 빠른 모드

## 빈틈 질문 (케이스 표 전, 2026-12-10)
지은 님이 FOLLOW-03 서버를 끝까지 돌린 뒤 PR 전에 한 번에 승인하기로 해서(12/10, FOLLOW-01과 같은 방식), 새로 물을 빈틈은 없었다. 수용 기준과 「정한 것」 1~14번으로 케이스를 만들었다.

작은 선택: 패키지 `follow`(`mapper/AgencyFollowMapper`, 회사 팔로우 `FollowMapper` 옆). `created_at`은 넣는 쪽이 값으로 넘긴다 (시계는 03.2 서비스). 내 목록 줄 DTO `FollowingAgencyItem { agencyCode, agencyName, followedAt }`.

## 테스트 케이스 표 (2026-12-10, PR 전 한 번에 승인)
| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 회원 M1이 기관 A1을 시각 T로 넣기 | `agency_follow` 1행, `member_id`·`agency_id`·`created_at`=T | 1 |
| 2 | 예외 | 같은 (M1, A1)을 한 번 더 넣기 | 유일 키 예외 (`DuplicateKeyException`) | 2 |
| 3 | 정상 | M2가 A1, M1이 A2 넣기 | 둘 다 됨 | 2 |
| 4 | 정상 | (M1, A1) 지우기 | 반환 1, M2의 A1 행은 그대로 | 3 |
| 5 | 경계 | 없는 행 지우기 | 반환 0, 오류 없음 | 3 |
| 6 | 정상 | 있는지: (M1, A1) 있음 / (M1, A2) 없음 | 참 / 거짓 | 4 |
| 7 | 정상 | M1이 A1(T1)·A2(T2)·A3(T2) 팔로우, M2도 A1 팔로우 | 내 목록 = A3, A2, A1 순(시각 내림차순, 같으면 id 내림차순), M2 것 없음, 줄 `{agencyCode, agencyName, followedAt}` | 5 |
| 8 | 경계 | #7에서 `offset 1, limit 1` / 전체 건수 | A2 한 줄 / 3 | 5 |
| 9 | 경계 | 팔로우 없는 회원 | 빈 목록, 건수 0 | 5 |
| 10 | 예외 | 없는 회원 id·없는 기관 id 넣기 | FK 예외 | 6 |
| 11 | 정상 | 회원 행 지우기 | 그 회원의 팔로우 행도 지워짐 (CASCADE) | 1·6 |

## 결과 (2026-12-10)
- 테스트: 새 11개 (매퍼 H2). Red에서 11개 모두 실패(매퍼 문장·테이블 없음). 기존 테스트 수정 없음. 백엔드 전체 3,405 통과 · `spotlessCheck` 통과.
- 구현: `schema.sql`에 `agency_follow`(UK `(member_id, agency_id)`, 회원 FK `ON DELETE CASCADE`, 기관 FK, `idx_agency_follow_agency` — 회사 팔로우 `idx_follow_company`와 같은 방식, 03.7 기관 조인에 씀), `AgencyFollowMapper.xml` 다섯 문장(내 목록은 `agency` 조인, `created_at DESC, id DESC`). 03-ERD·`로컬-실행-초기-적재.md`·`배포.md`에 새 테이블 줄.
- 리뷰: ✅ 승인, 반려 0, Red 이후 테스트 변경 없음, 범위 밖 0, 리팩터링 제안 없음.
