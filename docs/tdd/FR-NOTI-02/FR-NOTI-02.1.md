# FR-NOTI-02.1 내 알림 목록

이슈 #854 · PR #865 (01.1 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-02.1」](../../requirements/NOTI.md) · 커밋 Red `60e11870` / Green `978c42bc` · `--fast`

## 빈틈 질문

- 새로 물을 빈틈 없음 (수용 기준과 정한 것 1~5가 자세함). 지은 님이 「NOTI-02 세부를 모두 빠른 모드로 돌리고 마지막에 PR 한 번에 승인」으로 정해 케이스 표는 따로 승인받지 않았다 (12/07).
- 정한 것(작은 선택): 목록 인덱스 `(member_id, created_at, id)`를 `notification`에 더한다(01.1에서 미룸). `title`은 조회 때 붙인다: 공고 4종은 `link_id` 공고의 최신 차수 공고명, `COMMENT_NEW`는 `link_id` 글 제목, 없으면 null. Access 없음 401은 보안 설정이 막아 회귀 보호.

## 테스트 케이스 표

고정 시계 2026-12-07 10:00 KST.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 내 알림 12/05·12/06·12/07, 12/07 같은 시각 2개 | 목록 | 12/07(id 큰 것) → 12/07 → 12/06 → 12/05 | 1 |
| 2 | 정상 | 읽음 1·안 읽음 1 | 목록 (컨트롤러) | `{id,type,linkId,title,read,createdAt}`, read true/false, `+09:00`, `targetKey` 없음 | 2 |
| 3 | 정상 | ① 공고 알림, 공고 차수 000·001 ② 새 댓글 알림 ③ 공고·글 없는 알림 | 목록 | ① 001 공고명 ② 글 제목 ③ title null, 목록에 남음 | 3 |
| 4 | 경계 | 내 알림 25건 | `page=2&size=20` / 생략 | 5건·totalCount 25 / page 1·size 20 | 4 |
| 5 | 예외 | - | `page=0`·`size=0`·`size=101`·`page=abc` | 400 `INVALID_INPUT` | 4 |
| 6 | 경계 | 25건 / 0건 | `page=99` / 목록 | 빈 items 200 / 빈 items 200 | 4 |
| 7 | 정상 | 다른 회원(같은 회사 포함) 알림 | 목록 | 안 나옴 | 5 |
| 8 | 예외 | Access 없음 (회귀 보호) / 탈퇴 회원 | 목록 | 401 `UNAUTHORIZED` | 6 |

## 결과

- 테스트 10개 추가 (서비스 H2 7·컨트롤러 3, 그중 Access 없음 401은 회귀 보호), 전체 2629개 통과. 리뷰 ✅, 반려 0회, 리팩터링 제안 없음.
- title의 글 번호 비교(`CAST(link_id AS SIGNED)`)는 `COMMENT_NEW` 분기 안에서만 돈다. H2와 코드로만 확인, 실제 MySQL은 안 돌려 봄.
- 매퍼 생성자 매핑은 javaType `_long`·`_boolean`이어야 한다 (`long`이면 래퍼로 풀려 NoSuchMethodException).
- 범위 밖: 없음.
