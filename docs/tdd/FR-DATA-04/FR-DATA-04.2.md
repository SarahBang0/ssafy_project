# FR-DATA-04.2 공고 한 건을 `bid_notice` 칼럼 값으로 조립 (마감 대체 · 매핑 · 필수값)
이슈 #70 · PR (미정) · 수용 기준 [DATA.md 「FR-DATA-04.2」](../../requirements/DATA.md) · 커밋 수용 기준 7a2a9ea / Red 073b1d2 / Green 6523060

## 빈틈 질문 (케이스 표 전, 2026-11-30)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 결과 타입 | A 새 record `CleanedBidNotice` / B 02.1 `BidNotice`를 넓혀 같이 씀 / C `Map<String, Object>` | A | 저장할 값과 읽은 행이 섞이지 않고, 불변이라 전체 비교가 쉬움 |
| 코드 자리 | A `bid/service/BidNoticeCleaner` / B `global/parse/G2bNoticeAssembler` / C `CleanedBidNotice.from` | A | 수집 흐름과 같은 패키지, 공고 전용 규칙을 공용 패키지에 두지 않음 |
| 비정상 입력 (`fields`·`rawJson` null) | A 명세에 없음 / B 빈 맵처럼 처리 / C 예외 | A | 01.2가 항상 채움, 확장 설계 금지 |

## 테스트 케이스 표 (2026-11-30 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 샘플 R26BK01736987 000 | `clean` | 칼럼 전체가 기대값과 같음 (금액·시각·`낙030005`·`is_renotice` false·`prev_bid_no` NULL, 나머지는 샘플 값 trim) |
| 2 | 정상 | 같은 공고 001 (변경공고) | `clean` | `close_at` 2026-11-11T10:00, `registered_at` 2026-10-16T11:26:20 |
| 3 | 경계 | 직찰 R26BK01774551 `bidClseDt` `""` | `clean` | `close_at` = `open_at` = 2026-11-04T14:30 |
| 4 | 경계 | 취소 R26BK01766517 002 `bidClseDt` `""` | `clean` | `close_at` = `open_at` = 2026-10-23T18:00 |
| 5 | 경계 | 합성 ⓐ `bidClseDt` `"abc"` + 개찰 ⓑ 둘 다 `""` | `clean` | ⓐ `close_at` = `open_at` ⓑ 둘 다 NULL, 성공 |
| 6 | 정상 | 재공고 R26BK01774187 `reNtceYn` `Y` | `clean` | `is_renotice` true, `prev_bid_no` `R26BK01752222` |
| 7 | 경계 | 합성 `reNtceYn` `" N "`·`""`·`"y"`·키 없음 | `clean` | false·NULL·NULL·NULL |
| 8 | 예외 | 합성 필수 3개 중 하나가 키 없음·`""`·`"  "` / 셋 다 있음 | `clean` | `hasRequired()` false, 예외 없음 / true |
| 9 | 경계 | 합성 필수 3개만 | `clean` | 성공, 나머지 칼럼 NULL |
| 10 | 경계 | 합성 원문 `""`·`"  "`·샘플 원문 / 301자 공고명 | `clean` | `raw_json` = 원문 / 자르지 않음 |
| 11 | 정상 | 샘플 100건 | 전부 `clean` | 예외 없음, `bidClseDt` 빈 15건은 `close_at` = `open_at` |

## 결과
테스트 28/28 통과 (케이스 11개를 입력별로 펼침, 전체 140) · 리뷰 ✅ 반려 0 · 리팩터링 제안 2건: 필드 키 상수화 적용 안 함(매핑 표와 한 줄씩 보여 읽기 쉬움), `isRenotice` 이름의 MyBatis 매핑 확인은 01.4 몫이라 backlog · 범위 밖 없음
