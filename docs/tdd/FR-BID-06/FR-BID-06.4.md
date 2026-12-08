# FR-BID-06.4 판정 서비스 + `GET /api/bids/{bidNo}/qualification`

이슈 #830 · PR #938 (#937 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-06.4」](../../requirements/BID.md) · 커밋 Red `efb2814b` / Green `33db8ea3` · `--fast` (지은 12/08, 06.1 기록과 같음). 06.2 브랜치 위에 쌓음 (06.1·06.2·06.3을 씀).

## 빈틈 질문

- 수용 기준과 정한 것 1·4·5·6·7·14가 자세해서 사람에게 물을 빈틈은 없었다. 작은 구현 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- 모양: 서비스 `BidQualificationService.getQualification(memberId, bidNo)`, 컨트롤러 `BidQualificationController`, 응답 `BidQualificationResponse`. 06.1~06.3 부품과 기존 `BidNoticeFinder.find`·`CompanyProfileService.getProfile`·`CollectLogMapper.findLastBidLimitSuccessEnd`를 그대로 쓴다.
- 06.3 상태 → 판정: `LIMITED`는 06.1·06.2 판정, `NONE`은 충족·이유 `[]`, `NOT_COLLECTED`는 확인 필요 `LIMIT_NOT_COLLECTED`(코드만). 제한 행이 없으면 `limits: []`·`groups: []`.
- 회원 확인(401)을 공고 찾기(400·404)보다 먼저 한다. 토큰 없음·만료는 보안 설정이 막는다 (`/api/**` 인증, 공개 목록에 넣지 않음).
- `collectedAt`은 `BID_LIMIT` 마지막 SUCCESS의 `range_end`(+09:00), 없으면 `null`.
- 07 명세 절(필드 표, 3값, 이유 코드 표)은 Green에서 같이 쓴다 (수용 기준 5).

## 테스트 케이스 표

H2 + MockMvc. 기본: 공고 X 000 (등록 12/07 09:00), `BID_LIMIT` SUCCESS 구간 12/07 00:00~12/07 12:00, 회사 지역 `부산광역시`·면허 없음, 대표 회원 로그인.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 지역 제한 `부산광역시`, 면허 묶음 1 `1468` | 200, `status` `UNKNOWN`, 지역 `MET`·`limits ["부산광역시"]`·`reasons []`, 면허 `UNKNOWN`·`groups [{1, [{1468, 이름}]}]`·`reasons [{code COMPANY_LICENSE_EMPTY, 나머지 키 null}]`, `canceled false`, `bidNoticeOrd "000"`, `collectedAt "2026-12-07T12:00:00+09:00"`, null 값도 키 있음 | 1·2 |
| 2 | 정상 | 지역 제한 `서울특별시` + 면허 1468 (회사 면허 없음) | `status` `NOT_MET` (지역 미충족 > 면허 확인 필요) | 2 |
| 3 | 정상 | 제한 행 없음, 등록 시각이 구간 안, 회사 지역·면허 비어 있음 | `status` `MET`, 지역·면허 모두 `MET`·이유 `[]`·`limits []`·`groups []` | 2 |
| 4 | 경계 | 제한 행 없음, 등록 시각이 구간 밖 | 지역·면허 모두 `UNKNOWN`·이유 `[{LIMIT_NOT_COLLECTED}]`, 종합 `UNKNOWN` | 정한 것 4 |
| 5 | 경계 | 000에 지역 `서울특별시`, 최신 001은 제한 행 없음·구간 안 | 001로 판정: `bidNoticeOrd "001"`, 지역 `MET`·`limits []` | 정한 것 4·7 |
| 6 | 경계 | 최신 차수 CANCELED, 지역 `부산광역시` | 200, `canceled true`, 판정은 그대로 계산 | 3 |
| 7 | 예외 | 공고번호 공백만 / 21자 / 없는 번호 | 400 `INVALID_INPUT` / 400 / 404 `BID_NOT_FOUND` | 3 |
| 8 | 예외 | 토큰 없음 / 탈퇴 회원 토큰 | 401 `UNAUTHORIZED` | 4 |
| 9 | 정상 | 같은 회사 구성원(대표 아님) 로그인, 1번 상황 | 1번과 같은 판정 | 4 |
| 10 | 경계 | `BID_LIMIT` SUCCESS 행 없음 (1번 제한 행은 그대로) | `collectedAt null`, 판정은 1번과 같음 | 정한 것 6 |

## 결과

- 테스트 13개 추가 (H2 + MockMvc, 토큰 없음 401은 회귀 보호), 전체 2,837개 통과·포맷 검사 통과. 리뷰 ✅, **반려 1회** (Swagger 요약·예시 누락 → `@Operation` 200·400·401·404 예시 추가).
- **Red 뒤 테스트 수정 1건** (`47141328`, 지은 12/08 승인): 공백 공고번호 케이스가 `"%20"`을 문자열로 넘겨 MockMvc가 다시 인코딩했고, 방화벽이 본문 없는 400을 돌려줬다. 요청만 `URI.create`로 바꾸고 기대값은 그대로 (기존 `BidDetailControllerTest`와 같은 방법).
- `collectedAt`은 `ISO_LOCAL_DATE_TIME` + `+09:00` (초 0이어도 `:00`까지).
- 리팩터링 제안 3개(NONE·NOT_COLLECTED 분기 합치기, `OffsetDateTime`, 판정기 빈 주입)는 안 함: 작고 다른 서비스도 문자열을 이어 붙임.
- 범위 밖: 없음.
