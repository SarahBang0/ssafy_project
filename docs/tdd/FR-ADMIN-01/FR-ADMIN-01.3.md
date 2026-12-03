# FR-ADMIN-01.3 관리자 전용 조회 API
이슈 #528 · PR (미정, #532·#534 위에 쌓음) · 수용 기준 [ADMIN.md 「FR-ADMIN-01.3」](../../requirements/ADMIN.md) · 결정 D-77 · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 관리자인지 어디서 확인할까 | 관리자 API마다 DB에서 / 토큰에 담기 / 설정 파일의 이메일 목록 | **관리자 API마다 DB에서** (사용자) | 해제하면 다음 요청부터 바로 막힌다 (D-77) |
| 관리자가 아닌데 값도 틀리면 | 403 먼저 / 400 먼저 / 숫자 아님까지 모두 403 | **403 먼저** (사용자) | 회사 프로필·조건 PUT과 같은 순서. 숫자가 아닌 값은 스프링이 먼저 걸러 누구든 400이다 |

## 테스트 케이스 표 (2026-12-03 승인)
H2 + MockMvc, `admin/controller/CollectLogListApiTest` (실제 서비스·매퍼·JWT). 정렬·계산·자르기는 01.2에서 봤으니 다시 보지 않는다

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 관리자(역할 MEMBER), 실패 이력 1건 | GET, 쿼리 없음 | 200, 본문이 수용 기준 1번 모양 그대로 (칸 14개, 시각 `+09:00`, `page` 1·`size` 20·`totalCount` 1, `collectedAt` 없음) |
| 2 | 예외 | 토큰 없음 / 잘못된 토큰 (회귀 보호) | GET | 401 `UNAUTHORIZED` |
| 3 | 예외 | 관리자가 아닌 대표(OWNER), 이력 1건 | GET | 403 `FORBIDDEN`, `data` null, 본문에 이력의 오류 글이 없음 |
| 4 | 예외 | 관리자로 200을 받은 뒤 DB에서 해제 / 탈퇴 | 같은 토큰으로 다시 GET | 403 `FORBIDDEN` / 401 `UNAUTHORIZED` |
| 5 | 경계 | 21건, 관리자 | 네 쿼리를 모두 빈 값으로 | 200, 20건, `page` 1·`size` 20·`totalCount` 21 |
| 6 | 정상 | 종류·상태가 섞인 이력, 관리자 | `jobType`+`status`+`page=2`+`size=1` / `size=100` | 거른 것 중 두 번째 1건, `totalCount`는 거른 수 / 200 |
| 7 | 예외 | 관리자 | `page=0` · `size=0` · `size=101` · `page=a` · `size=a` · `jobType=bid` · `jobType= BID`(앞 공백) · `status=FAILED `(뒤 공백) · `status=DONE` | 모두 400 `INVALID_INPUT` |
| 8 | 예외 | 관리자가 아닌 회원 | `size=101` / `jobType=bid` / `page=a` | 403 / 403 / 400 |
