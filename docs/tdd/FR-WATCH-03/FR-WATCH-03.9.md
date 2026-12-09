# FR-WATCH-03.9 찜 목록 서버 거르기·탭 건수

이슈 #1121 · PR #1150 (#1123 위에 쌓음) · 수용 기준 [WATCH.md 「FR-WATCH-03.9」](../../requirements/WATCH.md) · 커밋 Red fda93bdc / Green 3dac5d0e

## 빈틈 질문

`/req`(2026-12-09 지은)에서 정한 것이 그대로 수용 기준이 됐다 (정한 것 31~34번).
- 파라미터 모양 → 대안: `status`·`type` 두 개 / 포기·취소를 두 값으로 / 불 플래그 여러 개. **첫째** (화면 탭과 1:1).
- 탭 건수 → 대안: 응답에 `counts` / 따로 API / 안 줌. **첫째** (화면이 보드 API로 돌아서 세던 것을 없앤다).
- 겹침 → 대안: 지금 화면 규칙(포기·취소 > 마감 지남 > 진행 중) / 마감 지남 먼저 / 두 탭 모두. **첫째**.
- 값 변형(소문자·공백·같은 이름 두 번) → 대안: 정확히 맞을 때만, 나머지 400 / 공백 지우고 첫 값 / 두 번이면 OR. **첫째** (03.3 `sort`와 같은 방식).

## 테스트 케이스 표 (2026-12-09 지은 승인)

고정 시계 KST 10:00 (수용 기준은 12/09이지만 테스트는 `WatchApiTestBase` 공통 시계 UTC `2026-12-03T01:00:00Z` = KST 12/03 10:00을 쓰고 날짜만 맞춘다. 경계는 같다, Red 때 지은 승인). 기본 시드 7건: 진행 중 공고 2 · 마감 지난 공고 1 · 포기 + 마감 지난 공고 1 · 취소 + 마감 지난 공고 1 · 마감 없는 진행 중 사전규격 1 · 포기 사전규격 1.
조회지만 건수 계산과 겹침 규칙이 있어 새 테스트가 10개를 조금 넘는다 (D-83, PR 「테스트」에 한 줄).

| # | 분류 | 상황(Given) | 동작(When) | 기대(Then) |
|---|---|---|---|---|
| 1 | 정상 | 기본 시드 | `GET /api/watches` | 7건, `totalCount` 7, `counts` `{7,3,1,3}` |
| 2 | 정상 | 기본 시드 | `status=ACTIVE` · `CLOSED` · `STOPPED` | 3건(마감 없는 사전규격이 맨 뒤) · 1건 · 3건, `totalCount`도 같고 `counts`는 늘 `{7,3,1,3}` |
| 3 | 경계 | 공고·사전규격 각각 마감 10:00:00 · 09:59:59 | `status=ACTIVE` / `CLOSED` | 10:00:00은 ACTIVE, 09:59:59는 CLOSED (공고·사전규격 각각) |
| 4 | 경계 | 포기 + 취소 공고, 취소 + 마감 전 공고, 이전 차수만 취소인 공고 | `status=STOPPED` / `ACTIVE` | 앞 둘은 STOPPED에만 한 번(`counts.stopped`에 한 번), 셋째는 ACTIVE |
| 5 | 정상 | 기본 시드 | `type=BID` / `type=PRE_SPEC` | 5건 `{5,2,1,2}` / 2건 `{2,1,0,1}` |
| 6 | 정상 | 기본 시드 | `type=BID&status=STOPPED` / `type=PRE_SPEC&status=CLOSED` | 2건 / 200 `items: []`, `totalCount` 0 |
| 7 | 경계 | 찜 0건 회사 | `GET /api/watches` | `counts` `{0,0,0,0}` (`null` 아님) |
| 8 | 경계 | 기본 시드 | `status=STOPPED&size=2` 1·2쪽, `page=99` · `page=2147483647` | 2건 + 1건, 이어 붙이면 STOPPED 전체 순서. 넘긴 쪽은 빈 `items`, `totalCount` 3, `counts` 그대로 |
| 9 | 예외 | 기본 시드 | `status=active` · `status=ACTIVE&status=CLOSED` · `type=ALL` / `status=&type=` | 400 `INVALID_INPUT` (값 3개) / 빈 값은 전체 7건 |
| 10 | 예외 | 기본 시드 + 다른 회사 찜 + 공고 행 없는 찜 | `status=ACTIVE&type=BID` 등 | 둘 다 `items`·`totalCount`·`counts`에 없음 |

회귀 보호: 03.1~03.4 테스트 파일은 고치지 않고 통과해야 한다 (`counts` 키만 더해짐). 401은 기존 테스트가 본다.

## 결과

새 테스트 20개(표 1~10, 빈 값 1개는 회귀 보호) 통과 · 전체 3247개 통과 · 리뷰 ❌ 1회(포맷 한 줄, `spotlessApply`로 고침) 뒤 ✅ · 리팩터링 제안 중 import 정리만 반영 (거르기 조건 `<sql>` 묶기는 안 함) · 범위 밖 없음 · 테스트 시계는 공통 베이스의 12/03 10:00
