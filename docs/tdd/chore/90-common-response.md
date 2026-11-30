# #90 공통 응답 `{ success, data, error }`·예외 처리기·날짜 형식 (global/)
이슈 #90 · PR #96 · 결정 [D-52](../../decisions/D-52-공통-응답-예외-날짜.md) · 커밋 결정 739fa4a·f6030e7·d73bed3 / Red d26950e (+ 3309aab 케이스 11·12) / Green 886f86b · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 에러 코드 | A enum, 공통 2개만 / B + 07 기능 코드 / C enum 없이 | A | 정해지지 않은 상태 코드를 지금 정하지 않음 (D-52 1번) |
| 기본 예외 | A 500 `INTERNAL_ERROR`·400 `INVALID_INPUT` / B 알 수 없는 예외만 / C 서비스 예외만 | A | 모든 오류가 같은 모양 (D-52 2번) |
| 날짜 형식 | A 이 이슈에 / B 따로 / C API마다 | A | BID API가 바로 씀 (D-52 3번) |
| 진행 | A TDD처럼 `--fast` / B 바로 만들기 / C `/req` 먼저 | A | 다른 사람이 기대는 바탕이라 테스트로 고정 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 데이터 반환 | GET | 200, `success` true·`data`·`error` null |
| 2 | 정상 | 데이터 없음 | GET | 200, `data` null·`error` null |
| 3 | 예외 | `BusinessException(INVALID_INPUT)` | GET | 400, `success` false·`data` null·`error {code, message 기본}` |
| 4 | 예외 | 직접 문구 | GET | `message` = 직접 문구 |
| 5 | 예외 | `RuntimeException("내부 비밀")` | GET | 500 `INTERNAL_ERROR`, 일반 문구, 응답에 "내부 비밀" 없음, ERROR 로그 |
| 6 | 예외 | `@Valid` 실패 | POST | 400 `INVALID_INPUT` |
| 7 | 예외 | 타입 불일치 | GET | 400 `INVALID_INPUT` |
| 8 | 예외 | 필수 파라미터 없음 | GET | 400 `INVALID_INPUT` |
| 9 | 예외 | 깨진 JSON | POST | 400 `INVALID_INPUT` |
| 10 | 정상 | `LocalDateTime` 2026-11-30T14:00, NULL | GET | `"2026-11-30T14:00:00+09:00"`, `null` |
| 11 | 경계 | 없는 주소 (Green 리뷰 반려 뒤 추가, 사용자 승인) | GET | 404, `success` false·`data` null·`error.code` `NOT_FOUND`, ERROR 로그 없음 |
| 12 | 경계 | 없는 메서드 (같음) | DELETE | 405, `error.code` `METHOD_NOT_ALLOWED`, ERROR 로그 없음 |
| 13 | 예외 | 파라미터 제약 위반 `page=0` (#96 예진 리뷰, 사용자 승인) | GET | 400 `INVALID_INPUT` |
| 14 | 예외 | 필수 헤더 없음 (같음) | GET | 400 `INVALID_INPUT` |

## 결과
테스트 12/12 통과 (전체 163) · 리뷰 ❌ 1회 → ✅: 그 밖의 예외 처리기가 Spring 상태 오류(404·405·415)까지 500으로 바꿈 → D-52 4번(상태 그대로·HTTP 상태 이름 코드)으로 고치고 케이스 11·12 추가(사용자 승인, 기존 테스트 그대로) · 결정 번호 D-51 → D-52 (#92가 먼저 씀) · 리팩터링 제안 3건 적용 안 함, 비표준 상태 방어만 backlog · 범위 밖: 브랜치 종류 규칙 빈틈 backlog · #96 예진 리뷰 반영: 케이스 13·14 추가, 5(로그 문구)·12(Allow 헤더) 단언 강화, 입력 오류에 제약 위반·값 누락 추가 (전체 171)
