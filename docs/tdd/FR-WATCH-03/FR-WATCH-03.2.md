# FR-WATCH-03.2 마감 지남·취소됨 계산
이슈 #283 · PR #308 (#306 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-03.2」](../../requirements/WATCH.md) · 커밋 Red 9816f1b / Green e9eb299 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준 6줄이 경계(마감 정각)·취소 판정·독립성·`Clock` 1회를 정했다. 지휘자가 정하고 케이스 표와 함께 승인받은 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 테스트 시계를 어디에 고정 | `WatchApiTestBase`에 `@Primary` 고정 `Clock`(`2026-12-03T01:00:00Z`, UTC 영역 = KST 10:00)을 두어 모든 watch 테스트가 같이 쓴다 (`AuthLoginTest` 방식) | 03.1 테스트가 실제 시계를 쓰면 마감 12/21 공고가 그날 지나 깨진다. UTC 영역으로 「서버 시계가 UTC여도 KST로 판정」도 함께 본다 |
| 03.1 [10]의 임시 단언 | 마감 지남·취소 공고 찜의 `closed`·`canceled`를 `false` → `true`로 바꾼다 | 03.1 수용 기준 8번이 「03.2가 채운다」고 한 예정된 변경 |
| 판정 자리 | 목록 서비스가 요청마다 한 번 읽은 `now`(KST)로 `closed = closeAt != null && closeAt < now`, 취소는 최신 차수 `bid_notice.status = 'CANCELED'` | 수용 기준 1~6번 |
| 브랜치 | 03.1(#306) 위에 쌓는다 | 같은 목록 서비스를 고친다 |

## 테스트 케이스 표 (2026-12-01 승인)
고정 `Clock` `2026-12-03T01:00:00Z` (UTC 영역 → KST 10:00)

| # | 분류 | 상황 | 기대 |
|---|---|---|---|
| 1 | 경계 | `closeAt` 12-03 10:00:00 (마감 정각) | `closed` false |
| 2 | 경계 | `closeAt` 12-03 09:59:59 | `closed` true |
| 3 | 경계 | `closeAt` 12-03 10:00:01 | `closed` false |
| 4 | 정상 | `closeAt` null | `closed` false, 항목 `closeAt` null |
| 5 | 정상 | 최신 차수 `CANCELED` | `canceled` true |
| 6 | 정상 | 000 `CANCELED` → 001 `ACTIVE` | `canceled` false |
| 7 | 정상 | 취소 + 마감 지남 / 취소 + 마감 전 | 둘 다 true / `canceled` true·`closed` false |
| 8 | 정상 | 포기한 찜(마감 지남·취소) | 같은 규칙, `gaveUpAt` 그대로 |
| 9 | 정상 | 찜 3개 목록 한 번 | `Clock`을 읽는 호출 1번 (세는 `Clock`) |
| 10 | 변경 | 03.1 [10] 마감 지남·취소 공고 찜 | `closed`·`canceled`를 true로 (임시 false에서) |
| 11 | 회귀 | 01.1·02.1·03.1 나머지 | 그대로 통과 (고정 시계에서) |

## 결과
테스트 11/11 통과 (새 `WatchListClosedTest` 10개 — 7번을 둘로 나눔 — + 03.1 [10] 변경, 1·3·4·6번은 처음부터 통과, watch 121·백엔드 전체 762) · Green 1회 · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음
- `WatchListService.list()`가 요청마다 `LocalDateTime.ofInstant(clock.instant(), KST)`로 now를 한 번 읽어 모든 항목에 넘긴다. `closed = closeAt != null && closeAt.isBefore(now)`, `canceled = 최신 차수 status == BidStatus.CANCELED`
- 테스트 시계: `WatchApiTestBase`에 `@Import`한 `@Primary` 빈 `watchTestClock`(고정 `2026-12-03T01:00:00Z`, UTC 영역). 토큰 발급·검증도 같은 시계를 써서 기존 110개가 그대로 통과했다. 이 바탕을 상속한 watch 테스트에만 걸린다
- 9번 세는 시계는 `instant()` 호출 중 스택에 `com.ssafy.bidalarm.watch` 비테스트 프레임이 있는 것만 센다 (토큰 처리도 같은 `Clock`을 읽어서)
- 03.1 [10]: `everyItem(false)` → 항목별 단언 (`CLOSED`는 closed true·canceled false, `CANCELED`는 closed false·canceled true — 시드 마감이 12/20이라 아직 안 지남)
- 리뷰 참고: 스택 검사 방식은 같은 스레드·watch 클래스 이름에 "Test" 없음을 가정한다. 03.3에서 now를 쿼리로 넘길 때 `WatchListService` 단위 테스트(`verify(clock, times(1)).instant()`)로 옮길지 본다
