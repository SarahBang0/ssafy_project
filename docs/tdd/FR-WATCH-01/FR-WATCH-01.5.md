# FR-WATCH-01.5 찜 API 모듈·하트 토글
이슈 #286 · PR #305 · 수용 기준 [WATCH.md 「FR-WATCH-01.5」](../../requirements/WATCH.md) · 커밋 Red 7664772 / Green 6e8c689 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 14줄과 WATCH 정한 것 12~14번이 경로·되돌리기·연타·실패 종류를 정했다. 수용 기준이 정하지 않은 composable 모양은 지휘자가 정하고 케이스 표와 함께 승인받았다:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| composable이 실패 종류·비로그인을 알리는 방법 | `toggle(no, 서버값)`이 결과를 돌려준다: `null`·`'watch-failed'`·`'unwatch-failed'`·`'not-found'`·`'login-required'` | 문구는 누른 카드가(01.7), 비로그인 안내는 01.6이 띄운다 (정한 것 12번 「누른 하트 옆에만」) |
| 같은 공고 카드 두 개(홈 두 구역) | composable이 번호별로 누른 값을 덮어쓰고 `isWatched(no, 서버값)`로 읽는다 | 카드 객체가 달라도 같은 번호면 같이 바뀐다 (수용 기준 12번) |
| 상태를 어디까지 공유 | 화면마다 하나 (`useWatchToggle`을 부른 화면 안). 화면이 서버 값을 다시 불러오면 `reset()` | 화면을 떠났다 오면 서버 값이 기준 (01.7 3번) |
| `aria-busy` | composable은 `isPending(no)`만 준다. 버튼에 붙이는 것은 01.7 | 하트 버튼은 `BidCard`·`BidDetailHeader`에 있다 |

## 테스트 케이스 표 (2026-12-01 승인)
API 모듈 `src/api/watches.js` (http 어댑터를 바꿔 요청 확인)

| # | 분류 | 동작 (When) | 기대 (Then) |
|---|---|---|---|
| 1 | 정상 | `watchBid`·`unwatchBid`·`watchPreSpec`·`unwatchPreSpec` | `POST`/`DELETE /watches/{no}`, `/watches/pre-specs/{no}` |
| 2 | 경계 | 번호 `'A/B C'` | `/watches/A%2FB%20C` (`encodeURIComponent`) |
| 3 | 정상 | `saveBidMemo(no, '  메모 ')`·`savePreSpecMemo`·`memo` `null` | `PATCH …/memo` 본문 `{ memo }` 그대로 |
| 4 | 정상 | `getWatches({ page: 2, size: 20, sort: 'closeAt' })` / `undefined` 조건 / 인자 없음 | `GET /watches` 쿼리 / `undefined`는 빠짐 |
| 5 | 예외 | 번호 `''`·`null`·`undefined` (번호 받는 6개 함수) | 요청 없이 `ApiError` 400 `INVALID_INPUT` |
| 6 | 예외 | 404 `BID_NOT_FOUND`·`PRE_SPEC_NOT_FOUND`·`WATCH_NOT_FOUND`·401·네트워크 | `ApiError.code` 그대로, 요청 1번 (재시도 없음) |

composable `useWatchToggle('bid')` (API는 `vi.mock`)

| # | 분류 | 상황·동작 | 기대 |
|---|---|---|---|
| 7 | 정상 | 로그인, `false` 누름 | 응답 전 `isWatched` true, `watchBid` 1번, 성공 뒤 그대로, 결과 `null` |
| 8 | 정상 | `true` 누름 | 즉시 false, `unwatchBid` 1번 (확인 없음) |
| 9 | 예외 | 찜 실패(네트워크·500) / 해제 실패 | 누르기 전으로, `'watch-failed'` / `'unwatch-failed'` |
| 10 | 정상 | 실패 뒤 다시 누름·성공 | 결과 `null` |
| 11 | 경계 | 요청 중 다시 누름 | 요청 안 더 감, 값 그대로, 끝나면 다시 가능 |
| 12 | 예외 | 404 `BID_NOT_FOUND` | 되돌림, `'not-found'` |
| 13 | 예외 | 401 (재발급 실패, 로그인 비움) | 되돌림, 결과 `null` (실패 종류·안내 없음) |
| 14 | 정상 | 같은 번호 두 카드 (서버값 둘 다 false) | 한쪽 누르면 둘 다 true, 실패하면 둘 다 false |
| 15 | 정상 | 요청 중 | `isPending(no)` true, 끝나면 false (`aria-busy` 연결은 01.7) |
| 16 | 예외 | 비로그인 누름 | 요청 없음, 값 그대로, `'login-required'` |
| 17 | 정상 | `useWatchToggle('preSpec')` | `watchPreSpec`·`unwatchPreSpec` 부름 |
| 18 | 정상 | `reset()` | 덮어쓴 값이 사라져 서버값을 다시 따름 |

## 결과
테스트 59/59 통과 (API 29 + composable 30, 케이스를 관점별로 나눠 18→59, 프론트 전체 1092, `npm run check` 통과) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음
- API 모듈: 번호 받는 6개 함수가 파일 안 `withNo` 하나로 빈 번호를 막는다 (`getBidDetail`과 같은 400 `INVALID_INPUT`)
- composable: 부른 쪽마다 `reactive(Map)`(번호별 덮어쓴 값)·`reactive(Set)`(진행 중). 실패하면 누르기 전에 보이던 값으로 되돌린다 (덮어쓴 값이 없었으면 지워서 서버값을 다시 따름)
- 실패 판정 순서: 401 + 로그인 비워짐 → `null` / 404 + 그 종류의 NOT_FOUND 코드 → `'not-found'` / 그 밖 → `'watch-failed'`·`'unwatch-failed'`. 401인데 로그인이 남아 있으면(재발급 뒤 다시 401) `*-failed` — USER 정한 것 25번 「401 뒤에도 화면에 남아 있으면 실패로 보임」과 같다
- 요청 중 다시 누르면 요청·값 변경 없이 `null` (01.7이 받으면 그 카드 문구를 지운다, 수용 기준 8번)
- 리뷰 참고 (01.7에서 확인): 요청 중 `reset()`(화면 재조회)이 불리고 그 요청이 실패하면, 되돌림이 reset 전 덮어쓴 값을 다시 넣을 수 있다. 직전 성공 값이라 서버값과 거의 같지만, 01.7 연결 때 재조회·로그인 변화 순서를 보고 필요하면 「reset 뒤 끝난 요청은 되돌리지 않기」(세대 번호)로 막는다
