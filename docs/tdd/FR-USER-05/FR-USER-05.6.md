# FR-USER-05.6 회원 API 모듈 (프론트)
이슈 #267 · PR #296 · 수용 기준 [USER.md 「FR-USER-05.6」](../../requirements/USER.md) (요구사항 PR #273) · 결정 [D-62](../../decisions/D-62-내-정보-수정과-탈퇴-규칙.md) · 커밋 Red 1444500 / Green 18f382f · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
없음. 수용 기준 6개가 경로·본문 키·결과·오류·제한 시간을 모두 정했다 (USER.md 정한 것 16·17번). 이름 가공은 화면 몫(정한 것 18번)이라 API는 받은 값 그대로 보낸다.

## 테스트 케이스 표 (2026-12-01 승인)
http 어댑터를 가짜로 바꿔 요청 설정을 붙잡는다 (`api/__tests__/auth.spec.js` 방식). 401 재발급은 인터셉터(02.7) 몫이라 여기엔 없다.

| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 서버가 `member` 6키를 돌려줌 | `getMe()` | `GET /members/me` 한 번, 본문 없음, 결과는 `member` 그대로 |
| 2 | 정상 | 같음 | `updateName('  홍길동 ')` | `PATCH /members/me`, 본문이 정확히 `{"name":"  홍길동 "}` (가공 없음), 결과는 `member` |
| 3 | 정상 | 서버가 `data: null` | `changePassword({ currentPassword: 'abc12345', newPassword: 'new12345', newPasswordConfirm: 'new12345' })` | `PATCH /members/me/password`, 본문은 두 키 `{ currentPassword, newPassword }`뿐, 결과 `null` |
| 4 | 정상 | 서버가 `data: null` | `withdraw('pw 1234')` | `DELETE /members/me`, 요청 `data`가 `{"password":"pw 1234"}`, `Content-Type`은 JSON, 결과 `null` |
| 5 | 경계 | 네 함수 (표 테스트) | 각각 호출 | URL이 `/api` 없이 `/members/me…`, `baseURL`은 `/api`, `timeout`은 0 (따로 정하지 않음) |
| 6 | 예외 | 400 `INVALID_CURRENT_PASSWORD` | `changePassword(...)`·`withdraw(...)` | `ApiError` `code` 그대로, `status` 400 |
| 7 | 예외 | 400 `INVALID_INPUT` | `updateName('')` | `ApiError` `INVALID_INPUT`, 400 |
| 8 | 예외 | 401 `UNAUTHORIZED` | `getMe()` | `ApiError` `UNAUTHORIZED`, 401 |
| 9 | 예외 | 네 함수가 500 (표 테스트) | 각각 호출 | `ApiError` `status` 500으로 거절, 삼키지 않음 |
| 10 | 예외 | 응답 없음 (네트워크) | `updateName('홍길동')`·`withdraw('pw')` | `ApiError` `NETWORK_ERROR` |

## Red 메모
- 테스트 18개 (케이스 10개, 5·6·9·10번은 표 테스트). 18개 모두 「기능 미구현」(요청 안 감·결과 `undefined`·거절 안 됨)으로 실패, 회귀 보호 없음.
- 1·2번의 `member`는 응답 `data` 자체(6키 객체)로 본다 (07 222·223행).

## 결과
- 케이스 10개(테스트 18개) 통과, 프론트 전체 956개 통과, eslint·prettier 통과.
- 리뷰: 반려 1번 (함수 주석의 오류 코드가 07과 어긋남: `changePassword`·`withdraw`에 `INVALID_CURRENT_PASSWORD` 빠짐) → 주석만 고쳐 ✅. 코드·테스트는 바뀌지 않음.
- 리팩터링 제안 1개(세 함수에 반복된 「timeout은 정하지 않는다」 설명을 파일 머리로) 적용 안 함: 함수마다 이유가 조금 달라 그대로 둔다. 범위 밖 발견 없음.
- DELETE 본문이 실서버에 도착하는지는 05.5(#243) 머지 뒤 05.11에서 로컬로 확인한다.
