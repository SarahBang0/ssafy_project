# FR-USER-04.6 회사 조건 API 모듈 (프론트)
이슈 #425 · PR (미정) · 수용 기준 [USER.md 「FR-USER-04.6」](../../requirements/USER.md) (요구사항 PR #431) · 커밋 Red e68dd96 / Green ee08f5b · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `saveConditions(conditions)`에 6키 중 하나가 빠진(`undefined`) 객체가 오면? PUT은 전체 교체라 빠진 칸은 서버가 `[]`·`null`·`false`로 비워 저장한다 (07 「회사 조건」) | A. 6키를 골라 그대로 보낸다 (`undefined` 키는 JSON에서 빠진다), 테스트 없음 · B. 요청 없이 400 `INVALID_INPUT` `ApiError`로 거절 (`watches.js` `withNo`처럼) · C. 빠진 키를 `[]`·`null`·`false`로 채워 보낸다 | A | 수용 기준 「값 가공 없음」과 맞고 코드가 짧다. 화면(04.11 3번)이 늘 6키를 채우고 그 테스트가 본문을 본다. B는 수용 기준 밖 검사, C는 서버 기본값과 결과가 같고 가공이다 |

## 테스트 케이스 표 (2026-12-02 승인)
http 어댑터를 가짜로 바꿔 요청 설정을 붙잡는다 (`api/__tests__/members.spec.js` 방식). 빠진 키(위 빈틈 A)와 401 재발급(인터셉터 02.7 몫)은 명세에 없어 테스트하지 않는다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서버가 6키 응답 (키워드·예산·분류·`negotiationOnly: true` 모두 채움) | `getConditions()` | `GET /companies/me/conditions` 한 번, 본문 없음, 결과는 응답 6키 그대로 |
| 2 | 정상 | 서버가 저장 뒤 값(정리된 6키)으로 응답 | `saveConditions({ includeKeywords: ['  AI ', 'ai'], excludeKeywords: [], budgetMin: 0, budgetMax: null, categories: [], negotiationOnly: false })` | `PUT /companies/me/conditions` 한 번, 본문 JSON이 입력과 똑같다 (공백·대소문자 중복 그대로, `0`·`null`·`false`·`[]` 빠지지 않음), 결과는 입력이 아니라 응답 6키 그대로 |
| 3 | 경계 | 6키에 `companyId: 10`·`updatedAt`이 섞인 객체 | `saveConditions(그 객체)` | 본문 키는 정확히 6개, `companyId`·`updatedAt` 없음 |
| 4 | 경계 | 두 함수 (표 테스트) | 각각 호출 | URL이 `/api` 없이 `/companies/me/conditions`, `baseURL`은 `/api`, `timeout`은 0 (정하지 않음) |
| 5 | 예외 | 두 함수 × 400 `INVALID_INPUT`·401 `UNAUTHORIZED`·403 `FORBIDDEN`·500 `INTERNAL_ERROR` (표 테스트) | 각각 호출 | 삼키지 않고 `ApiError`로 거절, `code`·`status` 그대로, `message`는 서버 메시지 |
| 6 | 예외 | 두 함수, 응답 없음 (네트워크) (표 테스트) | 각각 호출 | `ApiError` `NETWORK_ERROR` |

## Red 메모
- 테스트 15개 (케이스 6개, 4·5·6번은 표 테스트). 15개 모두 「기능 미구현」(요청 안 감·거절 안 됨)으로 실패, 회귀 보호 없음.

## 결과
- 케이스 6개(테스트 15개) 통과, 프론트 전체 1,759개 통과, `npm run check`(oxlint·eslint·prettier) 통과.
- 리뷰: 반려 1번 (`getConditions` 주석에 07 근거 없는 403 `FORBIDDEN`. 07에서 403은 구성원의 PUT만) → 주석만 고쳐 ✅. 코드·테스트는 바뀌지 않음.
- 리팩터링 제안 없음. 범위 밖 발견 없음.
