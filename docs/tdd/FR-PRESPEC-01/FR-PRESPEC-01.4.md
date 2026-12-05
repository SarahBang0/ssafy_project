# FR-PRESPEC-01.4 응답 조립
이슈 #764 · PR #791 (#790 위에 쌓음) · 수용 기준 [PRESPEC.md 「FR-PRESPEC-01.4」](../../requirements/PRESPEC.md) · 커밋 Red 43e1688a / Green e37c7eb0 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-05)
새로 물을 빈틈 없음. 수용 기준 1~5번과 「정한 것」 10·13번이 정함. 공고 상세 조립 [FR-BID-03.3](../FR-BID-03/FR-BID-03.3.md)과 같은 방식.

| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| (작은 선택) 이름 | `PreSpecDetailService` + `PreSpecRawReader.read(CleanedPreSpec)` / 다른 이름 | 앞의 것 | 정한 것 13번 이름 그대로, 공고 쪽 `BidDetailService`와 짝 |
| (작은 선택) 테스트 방식 | Mockito 단위 (찾기·읽기·수집 이력 가짜) / H2 통합 | Mockito | BID-03.3과 같음. 빈 몸체는 테스트하지 않음 (수용 기준 3번) |

## 테스트 케이스 표 (2026-12-05 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 찾기 → 샘플 R26BD00271675 행, 가짜 읽기 → 첨부 2개(1·2번 주소)·납품 일수 570·납품 기한 2026-12-18 00:00, 수집 끝 2026-12-05 10:00 | `getDetail("R26BD00271675")` | 칼럼 값, 첨부 2개 받은 순서대로, 570, 기한, `collectedAt` 2026-12-05 10:00, `watched` false, `memo` null |
| 2 | 경계 | 1과 같고 성공한 수집 없음 | 〃 | `collectedAt`만 null, 나머지 1과 같음 |
| 3 | 예외 | 찾기가 404 `PRE_SPEC_NOT_FOUND` | `getDetail("R26BD00000000")` | 같은 예외 그대로, 읽기·수집 이력 안 부름 |
| 4 | 예외 | 찾기가 400 `INVALID_INPUT` | `getDetail(" ")` | 같은 예외 그대로, 읽기·수집 이력 안 부름 |
| 5 | 정상 | 아무 입력 | `getDetail(" r26bd00271675 ")` | 찾기에 `" r26bd00271675 "` 그대로 넘김 |

## 결과
테스트 5개 통과 (Mockito 단위) · 전체 2348 통과, spotlessCheck 통과(JDK 17) · 리뷰 ✅ 반려 0 · 리팩터링 제안 없음 · 범위 밖 없음.
