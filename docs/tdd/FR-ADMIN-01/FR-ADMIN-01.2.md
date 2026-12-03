# FR-ADMIN-01.2 수집 이력 꺼내기 (서비스·매퍼)
이슈 #527 · PR (미정) · 수용 기준 [ADMIN.md 「FR-ADMIN-01.2」](../../requirements/ADMIN.md) · 결정 D-77 · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 목록을 어떻게 나눌까 | 20줄씩 + 거르기 2개 / 쪽 나눔만 / 최근 7일만 | **20줄씩 + 종류·상태 거르기** (사용자) | 이 화면을 여는 이유는 대부분 실패를 찾으려는 것 |
| 실패 오류 글을 어디까지 줄까 | 그대로 / 앞 200자 / 오류 코드만 | **앞 200자** (사용자) | D-77 4번 |
| 코드를 어디에 둘까 | 새 `admin` 패키지 / 기존 `bid` 패키지 / `global` | **새 `admin` 패키지** (지휘자) | 주소가 `/api/admin/…`이고 공고·사전규격 이력을 함께 다룬다. 수집이 쓰는 `CollectLogMapper`는 안 건드린다 |

## 테스트 케이스 표 (2026-12-03 승인)
H2, `admin/service/CollectLogListServiceTest` (실제 매퍼). 서비스 `CollectLogListService.list(jobType, status, page, size)`, 거르기 값이 null이면 전체

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 시작 시각이 10:00, 14:00, 12:00인 행과 14:00에 시작한 행 하나 더 (id가 더 큼) | 전체 조회 | 14:00(큰 id) → 14:00(작은 id) → 12:00 → 10:00 |
| 2 | 경계 | 21건 | 1쪽 20건, 2쪽 20건 요청 | 20건·1건, 겹치거나 빠진 id 없음, 둘 다 `totalCount` 21, `page`·`size`는 요청한 값 |
| 3 | 경계 | 0건 / 3건에 2쪽 / 3건에 `page` = int 최댓값 | 조회 | 모두 `items` 빈 목록, `totalCount`는 0 / 3 / 3 |
| 4 | 정상 | BID·PRE_SPEC × RUNNING·SUCCESS·FAILED를 서로 다른 건수로 | 종류만 / 상태만 / 둘 다 거름 | 맞는 행만, `totalCount`도 거른 수. 둘 다면 모두 맞는 것만 |
| 5 | 정상 | 모든 칸이 서로 다른 값인 FAILED 행 (23:59:50 시작, 다음 날 00:01:05 끝), 시작과 끝이 같은 SUCCESS 행 | 조회 | 저장된 값 그대로, `durationSeconds` 75 / 0. SUCCESS 행의 `errorCode`·`errorMessage`는 null |
| 6 | 경계 | RUNNING 행 (끝 시각 없음) | 조회 | `finishedAt`·`durationSeconds` 둘 다 null, 건수는 0 |
| 7 | 경계 | 오류 글이 200자 / 201자 / 199자 + 이모지 + 글자 / 198자 + 이모지 + 글자 | 조회 | 200자 그대로 / 앞 200자 / 이모지를 뺀 199자 / 이모지까지 200자. DB의 글은 그대로 |
