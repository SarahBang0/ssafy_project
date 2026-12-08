# FR-BOARD-01.12 게시판 분류 4개 (`QUESTION`·`INFO`·`BID_REVIEW`·`FREE`)

이슈 #955 · PR #963 · 수용 기준 [BOARD.md 「FR-BOARD-01.12」](../../requirements/BOARD.md) · 커밋 Red `46219b22` / Green `082ec8cc` · `--fast` (지은 12/08). 요구사항 커밋(`/req`) 위에서 시작.

## 빈틈 질문

`/req FR-BOARD-01`(12/08)에서 정한 것을 그대로 쓴다 ([BOARD.md 「분류 바꾸기 정한 것」](../../requirements/BOARD.md)).

| 질문 | 대안 | 고른 것 (지은 12/08) | 이유 |
|---|---|---|---|
| 새 코드 값 | `QUESTION·INFO·BID_REVIEW·FREE` / `…INFO_SHARE…` / `…TIP·REVIEW…` | `QUESTION·INFO·BID_REVIEW·FREE` | 기존 두 값 유지, 짧고 `REVIEW`(기관 리뷰)와 안 헷갈림 |
| 옛 값 `BID_TALK` 요청 | 400 / `FREE`로 바꿔 받기 / 글쓰기만 400 | 400 `INVALID_INPUT` | 목록에 없는 값과 같은 규칙, 화면과 같이 배포 |
| 기존 글 옮기기 | runbook·배포 SQL / 앱 시작 때 UPDATE / `schema.sql` | runbook·배포 SQL | 지금까지 `ALTER`를 다룬 방식 |
| 옮길 때 `updated_at` | 안 바꿈 / 지금 시각 / 글 지움 | 안 바꿈 | 글쓴이가 고친 게 아니라 「수정됨」이 붙으면 안 됨. 칸에 `ON UPDATE`가 없어 UPDATE만으로 지켜짐 |

작은 선택 (지휘자, 다르게 하려면 말해 주세요):
- 기존 테스트 `PostDeleteTest`·`PostUpdateTest`의 탈퇴 회원 글 준비 값 `BID_TALK`을 `FREE`로 바꾼다 (검증은 그대로, 새 CHECK 때문에 INSERT가 막혀서).

## 테스트 케이스 표

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 로그인한 회원 | `POST /api/posts`에 `INFO`·`BID_REVIEW` (파라미터 2) | 201, 같은 `postId`로 보면 그 값 |
| 2 | 정상 | 내가 쓴 `FREE` 글 | `PUT`으로 `BID_REVIEW` | 200과 새 값, 다시 봐도 `BID_REVIEW` |
| 3 | 예외 | 로그인한 회원 | `POST`에 `BID_TALK` | 400 `INVALID_INPUT`, 글 수 그대로 |
| 4 | 예외 | 내가 쓴 `FREE` 글 | `PUT`으로 `BID_TALK` | 400 `INVALID_INPUT`, 다시 봐도 `FREE` |
| 5 | 경계 | 남의 글 | `PUT`으로 `BID_TALK` | 403 (정한 것 10번 순서, 회귀 보호) |
| 6 | 예외 | - | `GET /api/posts?category=BID_TALK` | 400 `INVALID_INPUT` |
| 7 | 정상 | `INFO` 2 · `BID_REVIEW` 1 · `FREE` 1 | `GET ?category=INFO` | 정보 공유 글 2개만, `totalCount` 2 |
| 8 | 경계 | - | `GET ?category=info` | 400 (02 정한 것 6번, 회귀 보호) |
| 9 | 예외 | 테스트 DB(H2) | `post`에 `category='BID_TALK'` 직접 INSERT | CHECK에 막혀 실패 |

수용 5번(문서 `BID_TALK` 0건)은 reviewer가 검색으로, 6번(옮기는 SQL)은 로컬 MySQL에서 직접 확인한다.

## 결과

- 새 테스트 10개(`PostCategoryChangeTest`, 회귀 보호 2) 모두 통과, 전체 2,916개 통과·`spotlessCheck` 통과. 기존 `PostDeleteTest`·`PostUpdateTest` 준비 값 1줄씩 `BID_TALK` → `FREE` (Red 커밋 안).
- 리뷰 ✅ 승인, 반려 0회, 리팩터링 제안 없음.
- 수용 5: `git grep BID_TALK`이 `backend/src/main`·`docs/산출물`에서 0건, runbook·`배포.md`의 옮기는 절에만 남음.
- 수용 6 (지은 로컬 MySQL 8.4, 12/08): 글이 없어 시험 글 2개(`BID_TALK`·`QUESTION`, `updated_at` 2026-12-08 10:00:00)를 넣고 runbook SQL 3줄 실행 → 1번 `FREE`, 2번 `QUESTION` 그대로, 두 글 `updated_at` 그대로. 오류 없음.
- 범위 밖: `02-유스케이스-다이어그램.md` S-12 옛 분류 → `docs/backlog.md` 내 절.
