# FR-BID-06.3 제한 읽기 + 「제한 없음 / 아직 안 받음」

이슈 #829 · PR #936 (#935 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-06.3」](../../requirements/BID.md) · 커밋 Red `9dc0f3c1` / Green `f4c88c5d` · `--fast` (지은 12/08, 06.1 기록과 같음). 06.1 브랜치 위에 쌓음 (06.4가 둘 다 씀).

## 빈틈 질문

- 수용 기준과 정한 것 4·15가 자세해서 사람에게 물을 빈틈은 없었다. 작은 구현 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- 06.3은 판정하지 않고 지역·면허를 따로 `LIMITED`(행 있음)·`NONE`(제한 없음)·`NOT_COLLECTED`(아직 안 받음) 셋으로 가른다. 충족·확인 필요 `LIMIT_NOT_COLLECTED`로 바꾸는 것은 06.4.
- 모양: 새 매퍼 `BidLimitReadMapper`(`findRegionNames`, `findLicenseLimits`), 면허 한 행 `LicenseLimitRow(groupNo, limitNo, code, name, permittedIndustries)`, 결과 `BidLimits(regionState, regionNames, licenseState, licenseRows)`, 상태 `LimitState`, 서비스 `BidLimitReader.read(bidNo, bidOrd, registeredAt)`. 구간 조회는 `CollectLogMapper.existsBidLimitSuccessCovering(at)`을 더하기만 한다.
- 지역 이름이 NULL인 행도 목록에 그대로 넣는다 (06.1이 `REGION_NAME_EMPTY`로 판정).
- 어느 차수를 읽을지(최신 차수)는 06.4가 정해 넘긴다.

## 테스트 케이스 표

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | 지역 행 A·000(limit_no 2, 1, 이름 NULL 하나 포함) + A·001 + B·000 | `findRegionNames(A, 000)` | A·000 이름만 limit_no 순, NULL 그대로 | 1 |
| 2 | 정상 | 면허 행 A·000 (묶음·순번 2·1, 1·2, 1·1) + A·001 + B·000 | `findLicenseLimits(A, 000)` | A·000만 (1·1), (1·2), (2·1) 순, 코드·이름·허용업종 그대로 | 1 |
| 3 | 정상 | 지역·면허 행 있음 | `read` | 둘 다 `LIMITED`, 행 그대로 (구간은 안 봄) | 2 |
| 4 | 경계 | 행 없음, 등록 시각이 `BID_LIMIT` SUCCESS 구간 안 / 시작과 같음 / 끝과 같음 | `read` | 둘 다 `NONE`, 빈 목록 | 2 |
| 5 | 경계 | 행 없음, 그 시각을 덮는 행이 `BID_LIMIT` RUNNING·FAILED뿐 / `BID` SUCCESS뿐 | `read` | 둘 다 `NOT_COLLECTED` | 2·3 |
| 6 | 경계 | 행 없음, SUCCESS 구간 1초 밖 / 등록 시각 NULL / `collect_log` 비어 있음 | `read` | 둘 다 `NOT_COLLECTED` | 3 |
| 7 | 정상 | 면허 행만 있음, 등록 시각 구간 안 / 밖 | `read` | 지역 `NONE` / `NOT_COLLECTED`, 면허 `LIMITED` | 4 |

## 결과

- 테스트 21개 추가 (H2, 회귀 보호 5개), 전체 2,801개 통과·포맷 검사 통과. 리뷰 ✅, 반려 0회.
- 구간 조회는 지역·면허 중 행이 없는 쪽이 있을 때만 한다. SQL은 표준 문법이라 MySQL에서도 같다 (리뷰가 코드로 확인, MySQL 실행은 안 함).
- 리팩터링 제안 3개(상태 계산 메서드 빼기, 분기 주석, 조건 중복)는 안 함: 작고 급하지 않음.
- 범위 밖: 없음.
