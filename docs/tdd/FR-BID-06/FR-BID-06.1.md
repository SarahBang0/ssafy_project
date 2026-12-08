# FR-BID-06.1 지역 판정 (순수 로직)

이슈 #827 · PR (미정) · 수용 기준 [BID.md 「FR-BID-06.1」](../../requirements/BID.md) · 커밋 Red (미정) / Green (미정) · `--fast` (지은 12/08 「NOTI-01.2·01.7 뒤 BID-06까지 빠른 모드로 끝까지, 표 승인 없이, PR은 마지막에 한 번에」)

## 빈틈 질문

- 수용 기준과 정한 것 1·3·5·14가 자세해서 사람에게 물을 빈틈은 없었다. 작은 구현 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- 모양: 3값 `QualificationStatus`(`MET`·`NOT_MET`·`UNKNOWN`), 이유 `QualificationReason(code, groupNo, required, missing, limits, companyRegion)` (06.4 응답 모양 그대로, 06.2도 같이 씀), 결과 `RegionJudgement(status, limits, reasons)`. 판정은 `RegionJudge.judge(List<String> limitNames, String companyRegion)` (`bid/domain`·`bid/service`).
- 이유 칸: `REGION_MISMATCH`는 `limits`(제한 지역 전부) + `companyRegion`. `REGION_DETAIL_UNKNOWN`은 그 결과가 난 제한 지역들 + `companyRegion`. `REGION_NAME_EMPTY`·`COMPANY_REGION_EMPTY`는 코드만. 같은 코드는 한 번만. 종합이 충족이면 이유 `[]`, 확인 필요면 확인 필요 이유만, 미충족이면 `REGION_MISMATCH` 하나.
- 결과의 `limits`는 NULL이 아닌 제한 지역 이름(공백 정리 전 원래 순서).
- 조각 나누기는 앞뒤 공백을 지우고 공백 여러 개를 하나로 본다. 회사 지역이 빈 문자열·공백뿐이면 `null`과 같다. 제한 이름이 빈 문자열이면 NULL과 같다.
- 회사 지역이 3조각 이상이면 앞 두 조각만 쓴다 (D-68상 회사는 시·군·구까지).
- 제한 목록이 비면 충족·이유 `[]` (명세에 없음, 「제한 없음 / 아직 안 받음」은 06.3이 가른다).

## 테스트 케이스 표

| # | 분류 | 제한 지역 | 회사 지역 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | `부산광역시` | `부산광역시` / `부산광역시 해운대구` | 충족, 이유 `[]` | 1 |
| 2 | 정상 | `경상남도 밀양시` | `경상남도 밀양시` / `경상남도` / `경상남도 창원시` | 충족 / 확인 필요 `REGION_DETAIL_UNKNOWN` / 미충족 `REGION_MISMATCH`(limits `[경상남도 밀양시]`, companyRegion `경상남도 창원시`) | 2 |
| 3 | 정상 | `서울특별시`, `경기도` | `경기도 수원시` | 충족 | 3 |
| 4 | 경계 | `강원특별자치도 삼척시 도계읍 고사리` | `강원특별자치도 삼척시` / `강원특별자치도` / `강원특별자치도 강릉시` / `경기도 수원시` | 확인 필요 `REGION_DETAIL_UNKNOWN` / 확인 필요 / 미충족 / 미충족 | 4 |
| 5 | 경계 | `경상남도 밀양시` + 회사 `부산광역시`, `부산광역시` + 회사 `서울특별시 강남구` | – | 둘 다 미충족 | 4-1 |
| 6 | 예외 | `부산광역시` | `null` / `""` / `"  "` | 확인 필요 `COMPANY_REGION_EMPTY` | 5 |
| 7 | 예외 | NULL + `부산광역시` / NULL 하나만 / `""` 하나만 | `부산광역시` | 충족 / 확인 필요 `REGION_NAME_EMPTY` / 확인 필요 `REGION_NAME_EMPTY` | 6 |
| 8 | 경계 | `경상남도 밀양시` + `부산광역시` | `경상남도` | 확인 필요 (이유 `REGION_DETAIL_UNKNOWN`만) | 7 |
| 9 | 경계 | `  부산광역시   해운대구 ` | `부산광역시 해운대구` / `경남` | 충족 / 미충족 (별칭은 다름) | 층·비교 |
| 10 | 경계 | 없음 (빈 목록) | `null` | 충족, 이유 `[]` | 명세에 없음 |

## 결과

(미정)
