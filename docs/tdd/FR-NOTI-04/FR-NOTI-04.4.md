# FR-NOTI-04.4 종류 하나 켜기·끄기

이슈 #1255 · PR (미정) (#1274 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-04.4」](../../requirements/NOTI.md) · 커밋 Red 3548ce02 / Green 11b98434

## 빈틈 질문

- API 모양 → GET 목록 + 종류 하나씩 PUT (요구사항 정한 것 6번, 2026-12-10 지은).
- 확인 순서 → 401 → 주소의 종류 400 → 본문 400, 모두 `INVALID_INPUT` (정한 것 7번).
- 문자열 `"false"`·숫자 `1` → Jackson 기본 설정은 불리언으로 바꿔 받아들이므로, `enabled`가 JSON 불리언인지 따로 확인한다 (케이스 6번, 작은 선택).
- 테스트가 값으로 19개 → 저장 API라 10개 상한(D-83) 밖.

## 테스트 케이스 표 (2026-12-10 지은 승인, 빠른 모드)

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | `PUT …/WATCH_CHANGED {"enabled":false}` | 200 `{type:"WATCH_CHANGED", enabled:false}`, 끈 행 1개 | 1 |
| 2 | 경계 | 같은 요청 한 번 더 | 200, 행 1개 | 1 |
| 3 | 정상 | 끈 종류에 `{"enabled":true}` | 200 `enabled:true`, 행 0개 | 2 |
| 4 | 경계 | 끈 적 없는 종류에 `{"enabled":true}` | 200 | 2 |
| 5 | 예외 | 주소 `watch_changed`·`FOO`·`%20WATCH_CHANGED` (값 3개) | 400 `INVALID_INPUT` | 3 |
| 6 | 예외 | 본문 없음·깨진 JSON·`{}`·`{"enabled":"false"}`·`{"enabled":1}`·`{"enabled":""}`·`{"enabled":null}` (값 7개) | 400 `INVALID_INPUT` | 3 |
| 7 | 예외 | 끈 상태에서 잘못된 본문 | 400, 끈 행 그대로 | 3 |
| 8 | 예외 | 주소·본문 둘 다 틀림 | 400 하나 | 4 |
| 9 | 회귀 보호 | Access 없음 (보안 설정이 먼저 막음) | 401 `UNAUTHORIZED` | 4 |
| 10 | 예외 | 탈퇴 회원 | 401, 행 없음 | 4 |
| 11 | 회귀 보호 | Access 없음 + 틀린 주소 | 401 | 4 |

## 결과

테스트 19개 추가(9·11번은 Red에서 처음부터 통과해 회귀 보호로 표시), 알림 쪽 152 통과 · 전체는 PR CI (PC 메모리 부족) · 리뷰 ✅ (반려 0) · 리팩터링 제안 3개 중 적용 없음 (Swagger 본문 예시는 알림 API 전체에 한 번에 → backlog) · 본문을 원문 글자로 받아 서비스에서 `isBoolean()` 확인: `@RequestBody JsonNode`면 깨진 JSON이 탈퇴 401보다 먼저 400이 돼 정한 것 7번 순서가 깨짐
