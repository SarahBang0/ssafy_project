# FR-USER-02.6 인증 스토어 + 앱 시작 복구
이슈 #101 · PR #121 (#113 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-02.6」](../../requirements/USER.md) · 커밋 수용 기준 337f7a1 / Red e10370b (케이스 6 수정 5e6d213) / Green 034e169

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 앱 시작 재발급을 어디서 기다리나 | A 라우터에 맨 먼저 등록한 `beforeEach` / B `main.js`에서 기다린 뒤 mount / C `App.vue`에서 부르고 로딩 | A | 헤더·푸터는 바로 뜨고, 02.8 가드가 그 뒤에 그대로 붙고, 라우터 테스트로 확인하기 쉽다. B는 응답 전까지 화면 전체가 비고, C는 가드가 기다리려면 결국 A도 필요하다 |
| 401·네트워크가 아닌 실패(500 등) | A 똑같이 안내 없이 비로그인 / B 비로그인 + 안내 / C 오류 화면 | A | 규칙 하나. 안내를 띄울 공통 자리가 없고(`BID.md` 정한 것 30번), 공개 화면은 그대로 쓸 수 있다 |
| 재발급 응답이 오지 않을 때 | A 5초 넘으면 네트워크 오류 / B 상한 없음 / C 10초 | A | 서버가 멈춰도 공개 화면이 5초 안에 뜬다 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 새 스토어에 로그인 결과 `{ accessToken: 'a', member: {…} }` | `setLogin(결과)` | 처음엔 둘 다 null·`isLoggedIn` false, 넣은 뒤 토큰·회원 그대로·`isLoggedIn` true |
| 2 | 정상 | 로그인 상태 | `clear()` | `accessToken`·`member` 둘 다 null, `isLoggedIn` false |
| 3 | 정상 | `setLogin` 뒤 | 브라우저 저장소 확인 | localStorage·sessionStorage·`document.cookie`에 아무것도 없다 (메모리만) |
| 4 | 정상 | `refresh` 목이 `{ accessToken, member }`를 줌 | `restore()` | 스토어가 채워지고 `isLoggedIn` true |
| 5 | 예외 | `refresh` 목이 `ApiError` 401 `UNAUTHORIZED` / `NETWORK_ERROR` / 500 `INTERNAL_ERROR` | `restore()` | 예외 없이 끝나고 비로그인, 아무것도 던지거나 띄우지 않는다 |
| 6 | 경계 | `restore()`를 동시에 두 번, 끝난 뒤 한 번 더 | | `refresh`는 1번만. 재발급 중에 부른 두 번째 `restore()`도 재발급이 끝나야 끝난다 (2026-11-30 Red 뒤 수정, 아래) |
| 7 | 정상 | `api/auth.js` `refresh()` (HTTP는 가짜 adapter) | 호출 | `POST /auth/refresh`, 본문 없음, `timeout` 5000, 결과는 공통 응답에서 꺼낸 `data` |
| 8 | 정상 | `refresh` 목이 끝나지 않은 상태 | 첫 라우터 이동 `push('/')` | 재발급이 끝나기 전엔 이동이 끝나지 않고 끝나면 `/`. 두 번째 이동(`/abc`)에도 `refresh`는 1번 |
| 9 | 정상 | `refresh` 성공, 테스트가 뒤에 가드를 하나 더 등록 | 첫 이동 | 뒤 가드가 볼 때 이미 `isLoggedIn` true |

### Red 뒤 바꾼 것 (2026-11-30, 김예진 승인)
- 케이스 6: 「두 번 불러도 **같은 Promise**(`toBe`)」 → 「`refresh` 1번 + 재발급 중에 부른 `restore()`도 재발급이 끝나야 끝난다」. Pinia가 액션의 반환 Promise를 호출마다 새로 감싸서(`pinia.js` 액션 래퍼) `toBe`는 액션으로 만족할 수 없다. 꼭 지킬 것(재발급 한 번, 첫 이동이 결과를 기다림)은 그대로 확인한다.
- 기존 테스트(App·AppLayout·AppHeader spec)는 실제 라우터를 쓰는데 pinia가 없어 복구 가드에서 깨진다. 테스트는 고치지 않고 `vitest.setup.js`에서 테스트마다 새 pinia + 실제 네트워크 막기로 푼다.

## 결과
테스트 29/29 통과 (새 12) · 리뷰 ✅ 반려 0 · 선택 2건: `restore()` 주석(「같은 Promise」→「그 재발급을 기다린다」) 적용, `.catch(clear)`가 `setLogin` 안 오류도 비로그인으로 처리하는 것은 의도대로 둠 · 범위 밖: reviewer 확인 필요 2건(재호출·복구 중 로그인) → backlog 김예진 절 · 막힌 것 2개: Pinia 액션이 반환 Promise를 호출마다 감쌈(케이스 6 수정), 실제 라우터를 쓰는 기존 테스트에 pinia가 없음(`vitest.setup.js`) → 위 「Red 뒤 바꾼 것」
