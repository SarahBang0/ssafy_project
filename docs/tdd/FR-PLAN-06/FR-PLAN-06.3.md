# FR-PLAN-06.3 담기 API
이슈 #1033 · PR (미정, 06.2 #1041 위에 쌓음) · 수용 기준 [PLAN.md 「FR-PLAN-06.3」](../../requirements/PLAN.md) · 정한 것 8 · 커밋 Red `32d16c01` / Green `ddeecb59` · `--fast`처럼 표 승인 뒤 자동 (지은 12/08)

## 빈틈 질문 (케이스 표 전, 2026-12-08)

수용 기준(1~6)이 정해져 새로 물은 빈틈은 없다. 작은 선택 (지휘자, 표와 함께 승인받음):
- 번호 정리(대문자로·앞뒤 공백 지움, 공백뿐·20자 초과면 400)는 찜 메모와 같은 `WatchNumbers.normalize` 하나를 쓴다. 지금은 `watch.service` 밖에서 못 불러 `public`으로 연다 (같은 규칙은 한 곳, D-70). 06.2 서비스가 번호를 그대로 쓰던 것을 여기서 맞춘다.
- 제목 규칙은 06.1·06.2에서 봤으니 여기서는 연결 대표 하나씩만 본다. 07 명세·Swagger(기준 5)는 테스트 대신 리뷰에서 본다.

## 테스트 케이스 표 (2026-12-08)

| # | 분류 | 상황 (Given) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | 기본 4개 공고 찜, `POST /api/watches/{bidNo}/checklist` `{"titles":["면허 확인","서류 확인"]}` | 200 `data: { added: 1, skipped: 1, items: [{ itemId, title: "면허 확인", done: false, sortOrder: 5 }] }` |
| 2 | 정상 | 사전규격 찜, `POST /api/watches/pre-specs/{preSpecNo}/checklist` 2개 | 200 `added: 2` |
| 3 | 예외 | 본문 없음 / 깨진 JSON / `{}` / `{"titles":null}` / `{"titles":"면허"}` | 400 `INVALID_INPUT`, 행 수 그대로 |
| 4 | 예외 | `{"titles":["면허",""]}` (06.1 연결 대표) | 400, 하나도 안 들어감 |
| 5 | 경계 | 번호 소문자·앞뒤 공백 / 공백뿐 / 21자 | 정리해 200 / 400 / 400 |
| 6 | 예외 | 찜 안 한 번호 / 다른 회사만 찜한 공고 / 다른 회사만 찜한 사전규격 | 404 `WATCH_NOT_FOUND`, 다른 회사 체크리스트 그대로 |
| 7 | 정상 | 같은 회사 다른 회원이 찜한 공고 | 200 담김 |
| 8 | 예외 (회귀 보호) | Access 없음 (정상 본문 / 깨진 본문) | 401 — 로그인 필터가 주소보다 먼저 막아 Red 때부터 통과 (지은 12/08 회귀 보호로 둠) |
| 9 | 예외 | 탈퇴 회원 토큰 | 401 |
| 10 | 경계 | 찜 안 한 번호 + `{"titles":[]}` | 404가 아니라 400 |

## 결과

- 새 테스트 34개(`ChecklistBatchApiTest`, 두 주소 × 같은 기대라 값마다 세면 34, 권한·저장 API라 개수 제한 밖) 통과. 처음부터 통과 4개는 8번 회귀 보호(헤더 없음 401). 백엔드 전체 3,120 통과·`spotlessCheck` 통과.
- 구현: `WatchController` POST 2개(본문에서 `titles` 칸만 꺼냄) → 새 `WatchChecklistService`(탈퇴 회원 401) → `ChecklistService`(06.1 검사·`WatchNumbers.normalize` → 06.2). `WatchNumbers` `public`으로 엶. Swagger·07 명세 한 행.
- 리뷰 ❌ 1회 → ✅. 반려 사유: 탈퇴 검사를 컨트롤러에 둬 「Controller에는 로직을 두지 않는다」 위반 → 얇은 서비스로 옮김 (`ChecklistService` 생성자를 바꾸면 기존 테스트를 고쳐야 해서). 리팩터링 제안 2개(Swagger 블록 반복·탈퇴 검사 공통화) 적용 안 함 (지은).
- 범위 밖: 기존 찜·메모·체크리스트 API에 탈퇴 회원 검사가 없음 → backlog. 막힌 것 없음.
