# FR-PRESPEC-02.3 저장 테이블 + 조회 `GET /api/pre-specs/{preSpecNo}/checklist`

이슈 #798 · PR #810 (#809 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-02.3」](../../requirements/PRESPEC.md) · Red `e7cd4bc9` / Green `2cf7bcea` · `--fast`

## 빈틈 질문

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 번호 칸 대소문자 구분과 FK | A. `utf8mb4_bin`, FK 없음 / B. 기본 콜레이션 + FK / C. `pre_spec`도 bin + FK | A (지은) | 수용 기준 그대로, `agency.code`와 같은 방식. 만들기는 404 확인 뒤에만 저장해 고아 행이 생길 길이 없음 |
| 저장본 읽는 모양 | A. 정해진 record / B. `JsonNode` 그대로 / C. 칸을 나눠 저장 | A (지은) | 모양이 코드·Swagger에 드러나고 02.5가 같은 record로 저장 |
| (작은 선택) 자리 | `prespec` 패키지에 `PreSpecChecklistService`·`PreSpecChecklistMapper`, 번호 정리·400·404는 `PreSpecFinder` 재사용, 보안 공개 GET에 `/api/pre-specs/*/checklist` 추가 | - | `/api/pre-specs/*`는 한 단계만 맞음 |

## 테스트 케이스 표 (2026-12-07 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | H2에 한 행(번호, 세 칸 JSON, 2026-12-07 10:00) | 매퍼 `findByNo` | `result_json`·`made_at` 읽음 | 1 |
| 2 | 예외 | H2에 행 없음 | 매퍼 `findByNo` | 빈 값 | 1 |
| 3 | 정상 | 가짜 finder가 사전규격 행, 가짜 매퍼가 저장본 | 서비스 `get(" r26bd00271675 ")` | `preSpecNo`는 DB 값, 세 칸(순서 유지)·`citations`·`notice`·`madeAt`이 record로 | 2 |
| 4 | 정상 | 저장본 없음 | 서비스 `get` | `checklist` `null` | 2 |
| 5 | 예외 | finder가 `PRE_SPEC_NOT_FOUND` | 서비스 `get` | 그대로 올라감, 매퍼 안 불림 | 3 |
| 6 | 정상 | 비로그인, 저장본(`notice` `null`, 근거 `url` `null`) | `GET /api/pre-specs/{no}/checklist` | 200, `madeAt` `"2026-12-07T10:00:00+09:00"`, `notice`·`url` `null` | 2 |
| 7 | 예외 | 비로그인 | 번호 `"   "` / 없는 번호 | 400 `INVALID_INPUT` / 404 `PRE_SPEC_NOT_FOUND` | 3 |
| 8 | 회귀 보호 | 비로그인 | `GET /api/pre-specs/recommended`, `GET /api/pre-specs/{no}` | 401 / 200 그대로 | - |

## 결과

- 2026-12-07: 새 테스트 10개(케이스 7은 둘로, 8은 둘로), 백엔드 전체 2,484 통과·spotlessCheck 통과. 처음부터 통과: 8번 둘(회귀 보호). 리뷰 ✅ 반려 0회. 리팩터링 제안 3개: 07 명세 빈 줄 두 개(고침), Swagger `ApiResponse` 전체 이름(다른 컨트롤러와 같아 안 함), 깨진 `result_json`은 500(02.4·02.5에서 정함). 범위 밖 없음. 참고: H2 테스트는 JSON 칸에 `? FORMAT JSON`으로 넣음, MySQL 저장 쿼리는 02.5에서 확인.
