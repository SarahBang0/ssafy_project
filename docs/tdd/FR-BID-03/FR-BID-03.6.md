# FR-BID-03.6 상세 글자 함수 (순수 함수)
이슈 #181 · PR #195 (#188 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-03.6」](../../requirements/BID.md) · 커밋 수용 기준·케이스 표 ffea04d / Red 9413642 / Green 92af36d · `--fast`(케이스 표 승인 뒤)

## 빈틈 질문 (케이스 표 전, 2026-12-01)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 함수·값 이름 (수용 기준이 `/tdd`에 맡김) | A `formatDateTime`·`formatAmount`·`ddayUrgency` → `'urgent'`·`'normal'`·`'closed'`·null / B `formatDetailDate`·`formatDetailAmount`·`getDdayLevel` → `'danger'`·`'default'`·`'past'` / C `formatKstDateTime`·`formatWonOrHidden`·`ddayTone` → `'muted'` 등 | A | 상세 밖(찜 목록 등)에서도 말이 되는 이름. 값이 색이 아니라 뜻이라 카드(파랑)·상세(기본 글자색)가 같이 쓴다 |
| 마감 강조에 모르는 글자(`''`·`'D-'`·`'abc'`) | A null / B 예외 / C `'normal'` | A | 「네 가지 값만」 기준을 지키고, 칸은 강조 없이 보여 화면이 안 깨진다 |
| 금액이 숫자가 아님(문자열·NaN)·음수 | A 카드 `hasAmount` 기준 → 「미공개」 / B 문자열 숫자는 바꿔 보여 줌 / C 예외 | A | 카드·상세 기준이 한 곳. 「NaN원」이 보이지 않는다 |
| 카드 `formatDeadline`과 날짜 모양 코드 같이 쓰기 | A 손대지 않음 / B `formatDeadline`이 새 함수를 부름 / C 비공개 도우미만 같이 씀 | A | 수용 기준 「카드 함수는 바꾸지 않는다」 그대로. 겹치는 한 줄은 카드 강조 backlog 줄과 같이 정리 |

## 테스트 케이스 표 (2026-12-01 승인, 현재 시각 2026-12-03 10:00 KST 목 고정, 모두 TZ UTC·Asia/Seoul 두 번)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | `2026-12-03T17:00:00+09:00` / `2026-12-04T11:00:00+09:00` / 지난 시각 `2026-12-03T09:59:00+09:00` | `formatDateTime(값, now)` | 「12/03 (목) 17:00」 / 「12/04 (금) 11:00」 / 「12/03 (목) 09:59」 (「마감」 글자 없음) |
| 2 | 경계 | `2026-12-03T16:00:00Z` (UTC 날짜는 12/03) | `formatDateTime` | 「12/04 (금) 01:00」 |
| 3 | 경계 | 다른 해 `2027-01-05T17:00:00+09:00` | `formatDateTime` | 「2027/01/05 (화) 17:00」 |
| 4 | 경계 | 현재 시각 `2026-12-31T15:30:00Z` (KST 2027-01-01 00:30), 값 `2027-01-05T17:00:00+09:00` | `formatDateTime` | 「01/05 (화) 17:00」 (연도는 KST 기준) |
| 5 | 예외 | null / `'abc'` | `formatDateTime` | null |
| 6 | 정상 | 120000000 / 1401818182 / 1553562760 | `formatAmount(값)` | 「1억 2,000만원」 / 「14억 181만원」 / 「15억 5,356만원」 |
| 7 | 경계 | 2 / null·0·1 | `formatAmount` | 「2원」 / 「미공개」 |
| 8 | 예외 (명세에 없음 → 정함) | 문자열 `'120000000'` / NaN / -5 | `formatAmount` | 모두 「미공개」 |
| 9 | 정상·경계 | 「D-day」·「D-1」·「D-3」 / 「D-4」·「D-10」 / 「마감」 / null | `ddayUrgency(값)` | `'urgent'` / `'normal'` / `'closed'` / null |
| 10 | 예외 (명세에 없음 → 정함) | `''` / `'D-'` / `'abc'` / undefined | `ddayUrgency` | 모두 null |

## 결과 (2026-12-01)
- 테스트: `dateText.spec.js` 19개 + `moneyText.spec.js` 10개(묶음 펼침) × 실행 환경 시간대 UTC·Asia/Seoul = 58개 새로 통과. 전체 159개 통과, `npm run check` 통과.
- 구현: `formatDateTime`은 기존 `toDate`·`kstParts`로 KST 부분만 쓰고 연도도 KST끼리 비교한다. `ddayUrgency`는 「마감」·「D-day」 다음 `/^D-(\d+)$/`로 날수를 읽어 3 이하면 긴급이다. `formatAmount`는 카드의 `hasAmount` 기준 뒤 `formatWon`. 카드 함수 본문은 그대로.
- 리뷰: ✅ 승인, 반려 0. Red 이후 테스트 변경 없음. 범위 밖 0.
- 리팩터링 제안 1건 적용 안 함: 「3일」 기준(`URGENT_DAYS`)이 `BidCard.vue`와 `dateText.js` 두 곳 → 카드가 `ddayUrgency`를 쓰게 바꾸는 backlog 줄(12/01)에서 하나로 합친다.
- 수용 기준 밖 경계 (리뷰 「확인 필요」, 고치지 않음): 잘못된 `now`는 RangeError (`formatDday`와 같음, 화면은 열 때 `new Date()` 한 번, 정한 것 33번) · `'D-03'`도 긴급 (`formatDday`는 만들지 않음).
