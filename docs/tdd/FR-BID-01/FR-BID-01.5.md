# FR-BID-01.5 `GET /api/home`
이슈 #91 · PR (미정) · 수용 기준 [BID.md 「FR-BID-01.5」](../../requirements/BID.md) · 커밋 수용 기준 (미정) / Red (미정) / Green (미정) · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 서비스 예외의 코드·상태 (수용 기준 "(확인 필요)") | 새로 정하지 않음 — D-52가 정함 | 500 `INTERNAL_ERROR` | #96 `GlobalExceptionHandler`의 모르는 예외 처리 그대로 |

작은 선택 (알림): `@WebMvcTest` + `@Import(GlobalExceptionHandler, JacksonConfig)` (#96 `CommonResponseTest`와 같은 방식), `HomeService`는 가짜. 컨트롤러 `bid/controller/HomeController`. null 칸도 키 유지를 확인.

## 테스트 케이스 표 (2026-11-30 승인, `--fast`)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 서비스가 카드 있는 홈 응답 | Authorization 없이 `GET /api/home` | 200, `success: true`, `error: null` |
| 2 | 정상 | 〃 | 〃 | `data` 키 `collectedAt`·`closingSoon`·`today`, 구역 키 `totalCount`·`items` |
| 3 | 정상 | 〃 | 〃 | `items[0]` 키 정확히 10개 (`isNegotiation` 그대로, `negotiation` 없음) |
| 4 | 경계 | 기준 시각 12/03 10:00, 카드 마감 12/03 17:00 | 〃 | `"2026-12-03T10:00:00+09:00"`, `"2026-12-03T17:00:00+09:00"` |
| 5 | 경계 | 기준 시각 null, 카드 수요기관·종류·마감·금액 null | 〃 | 키는 있고 값 `null` |
| 6 | 예외 | 서비스가 RuntimeException | 〃 | 500, `success: false`, `data: null`, `error.code` `INTERNAL_ERROR`, `error.message` 있음 |

## 결과
(미정)
