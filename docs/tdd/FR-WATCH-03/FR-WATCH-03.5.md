# FR-WATCH-03.5 라우트와 헤더 메뉴
이슈 #291 · PR #315 · 수용 기준 [WATCH.md 「FR-WATCH-03.5」](../../requirements/WATCH.md) · 커밋 Red 03dcc3b / Green 1986c87 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 3줄이 라우트·메뉴·없는 주소를 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 03.7 전 `/watches` 화면 | 제목 「내 찜」만 있는 새 `WatchListView`를 그린다 | 03.7이 목록을 채운다 |
| 헤더 메뉴 모양 | 기존 「공고 검색」과 같은 방식으로 메뉴 목록에 더한다 (PC 상단·360px 서랍) | 같은 강조·이동 동작을 그대로 쓴다 |
| 브랜치 | develop에서 바로 | 찜 코드가 필요 없어 다른 찜 PR과 맞물리지 않는다 |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 예외 | 비로그인으로 `/watches` | `/login?redirect=/watches` |
| 2 | 정상 | 로그인 뒤 redirect | `/watches`로 돌아옴 |
| 3 | 정상 | 로그인, PC 헤더 | 「내 찜」 메뉴, 누르면 `/watches` |
| 4 | 정상 | 로그인, 360px 서랍 | 「내 찜」 메뉴, 누르면 `/watches` |
| 5 | 정상 | 비로그인 (PC·서랍) | 「공고 검색」만 |
| 6 | 정상 | `/watches`에 있음 | 「내 찜」 강조(`aria-current`) |
| 7 | 예외 | `/watches/abc` | 「페이지를 찾을 수 없어요」 |
| 8 | 정상 | 로그인 → 로그아웃 | 메뉴가 「공고 검색」만으로 |
| 9 | 회귀 | 기존 `AppHeader`·router 테스트 | 그대로 |

## 결과
테스트 13/13 통과 (`watchesRoute.spec.js` 5·`AppHeaderWatch.spec.js` 8. Red 실패 10개, 5번 비로그인 PC·서랍과 7번 없는 주소는 처음부터 통과해 회귀 가드로 남김, 프론트 전체 1083) · Green 1회 · 리뷰 ✅ 반려 0
- 라우트: `/watches`(`name: 'watches'`, `meta.requiresAuth: true`)를 not-found 바로 위에. 기존 라우트처럼 정적 import
- 헤더: `menus`를 상수에서 `computed`로 바꿔 로그인일 때만 「내 찜」을 「공고 검색」 뒤에 더한다. PC 상단과 360px 서랍이 같은 목록을 써서 강조(`aria-current`)·이동이 「공고 검색」과 같다
- 2번(로그인 뒤 돌아옴)은 실제 라우터에서 비로그인으로 `/watches`를 열고 `LoginView`로 로그인하는 방식. 가짜 라우터에 `redirect=/watches`만 넣으면 처음부터 통과해 Red가 되지 않는다
- `WatchListView`는 제목 「내 찜」만 (목록은 03.7)
