# FR-USER-03.9 회사 프로필·지역·면허 API 함수 (프론트)
이슈 #493 · PR #502 · 수용 기준 [USER.md 「FR-USER-03.9」](../../requirements/USER.md) (요구사항 PR #500) · 커밋 Red 98c87e8 / Green 8feceb9 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-03)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| `saveProfile(profile)`에 4키 중 하나가 빠진(`undefined`) 객체가 오면? PUT은 전체 교체라 빠진 칸은 서버가 `null`로 저장한다 (정한 것 8번) | A. 4키를 골라 그대로 보낸다 (`undefined` 키는 JSON에서 빠진다), 테스트 없음 · B. 요청 없이 `ApiError`로 거절 · C. 빠진 키를 `null`로 채워 보낸다 | A (묻지 않음, 04.6 빈틈 질문과 같은 선례) | 수용 기준 「값 가공 없음」과 맞다. 화면(03.13 2번)이 늘 4키를 채운다. B는 수용 기준 밖 검사, C는 서버 결과와 같고 가공이다 |

## 테스트 케이스 표 (2026-12-03 승인)
http 어댑터를 가짜로 바꿔 요청 설정을 붙잡는다 (`api/__tests__/companies.spec.js` 방식). 새 파일 `api/__tests__/companyProfile.spec.js` 하나에 네 함수를 둔다 (04.6 테스트 파일은 고치지 않는다). 401 재발급(인터셉터 02.7 몫)은 테스트하지 않는다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서버가 6키 응답 (`businessNo`·`region`·`industry` `null`, `licenses: []`) | `getProfile()` | `GET /companies/me` 한 번, 본문 없음, 결과는 응답 6키 그대로 |
| 2 | 정상 | 서버가 정리된 6키로 응답 | `saveProfile({ name: ' 새이름 ', businessNo: '123-45-67890', region: '경기도 수원시', industry: null })` | `PUT /companies/me` 한 번, 본문 JSON이 입력과 똑같다 (공백·하이픈·`null` 그대로), 결과는 입력이 아니라 응답 6키 |
| 3 | 경계 | 4키에 `id: 99`·`licenses: [{ code: '0036' }]`가 섞인 객체 | `saveProfile(그 객체)` | 본문 키는 정확히 `name`·`businessNo`·`region`·`industry` 4개 (정한 것 19번) |
| 4 | 정상 | 서버가 `{ regions: [서울특별시(구 2개), 세종특별자치시 []] }` | `getRegions()` | `GET /regions` 한 번, 결과는 `regions` 배열 그대로 |
| 5 | 정상 | 서버가 `{ licenses: [{ code: '0036', name: '정보통신공사업' }] }` | `searchLicenses('정보통신공사')` | `GET /licenses` 한 번, `params`가 `{ keyword: '정보통신공사' }`, 결과는 `licenses` 배열 그대로 |
| 6 | 경계 | 표: `' 정보 통신 '`, `''` | `searchLicenses(값)` | 요청을 한 번 보내고 `params.keyword`가 넣은 값 그대로 (고치거나 거르지 않음) |
| 7 | 경계 | 네 함수 (표) | 각각 호출 | URL에 `/api`가 없고(`/companies/me`·`/regions`·`/licenses`), `baseURL`은 `/api`, `timeout`은 0 (정하지 않음) |
| 8 | 예외 | `saveProfile` × 400 `INVALID_INPUT`·401 `UNAUTHORIZED`·403 `FORBIDDEN`·500 `INTERNAL_ERROR`, `getProfile`·`getRegions`·`searchLicenses` × 401·500 (표) | 각각 호출 | 삼키지 않고 `ApiError`로 거절, `code`·`status` 그대로, `message`는 서버 메시지 |
| 9 | 예외 | 네 함수, 응답 없음 (네트워크) (표) | 각각 호출 | `ApiError` `NETWORK_ERROR` |

## Red 메모
- 테스트 25개 (케이스 9개, 6·7·8·9번은 표 테스트). 25개 모두 「기능 미구현」(요청 안 감·거절 안 됨)으로 실패, 회귀 보호 없음.

## 결과
- 케이스 9개(테스트 25개) 통과, 프론트 전체 2,245개 통과, `npm run check`(oxlint·eslint·prettier) 통과.
- 리뷰: ✅ 승인, 반려 0번. 리팩터링 제안 없음. 범위 밖 발견 없음.
