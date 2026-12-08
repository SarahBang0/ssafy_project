# FR-BID-06.5 회사 프로필 칸 (기업 규모·직접생산)

이슈 #831 · PR (미정) · 수용 기준 [BID.md 「FR-BID-06.5」](../../requirements/BID.md) · 커밋 Red `9e2652be` / Green `b896c3e2` · `--fast` (지은 12/08, 06.1 기록과 같음). `chore/profile-key-tests`(정한 것 13번 chore) 위에 쌓음.

## 빈틈 질문

- 수용 기준이 값·검사 순서·403까지 정해서 사람에게 물을 빈틈은 없었다. 작은 선택만 지휘자가 정했다 (다르게 하려면 말해 주세요).
- 400 문구: 규모 「기업 규모는 목록에서 골라 주세요」, 직접생산 「직접생산 여부는 예·아니오로 골라 주세요」. 지역 문구(「목록에서 골라 주세요」)와 같은 말투.
- 타입이 틀린 값(`scale: 1`, `directProduction: "true"`)도 JSON 깨짐이 아니라 그 칸의 문구로 400이다. 그래야 검사 순서(앞 칸이 틀리면 앞 칸 문구)가 지켜진다.
- 직접생산은 `null`·`true`·`false` 세 값 (`null` = 모름·안 고름). 문자열 `"true"`·숫자 `1`은 400.
- ALTER는 `로컬-실행-초기-적재.md`에 절 하나, `배포.md` 11단계에 한 절 (기관 코드 인덱스 절과 같은 모양).

## 테스트 케이스 표

H2 + MockMvc. USER-03 테스트와 같은 회사 10(대표 김철수, 구성원 1명).

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 | 가입 직후 회사(두 칸 NULL) GET | 200, 키 8개 정확히 (`id, name, businessNo, region, industry, licenses, scale, directProduction`), `scale null`·`directProduction null` | 2 |
| 2 | 정상 | DB에 `SMALL`·`TRUE` 인 회사 GET | `scale "SMALL"`, `directProduction true` | 1·2 |
| 3 | 정상 | 대표 PUT `scale "MEDIUM"`, `directProduction false` | 200, 응답과 바로 뒤 GET이 같은 값, DB `MEDIUM`·`FALSE` | 3 |
| 4 | 정상 | 대표 PUT `MICRO` / `LARGE` | 둘 다 200, 그 값 저장 (양 끝 값) | 1·3 |
| 5 | 정상 | `MIDDLE`·`true`가 있던 회사에 두 키 없이 PUT / 두 키 `null`로 PUT | 둘 다 200, 두 칸 `null` (전체 교체) | 3 |
| 6 | 예외 | `scale` `" SMALL"` / `"small"` / `"HUGE"` / `1` | 400 `INVALID_INPUT` 규모 문구, DB 그대로 | 3·4 |
| 7 | 예외 | `directProduction` `"true"` / `1` | 400 `INVALID_INPUT` 직접생산 문구, DB 그대로 | 3·4 |
| 8 | 예외 | 업종 101자 + `scale "HUGE"` / `scale "HUGE"` + `directProduction "true"` | 업종 문구 / 규모 문구 (USER-03 9번 뒤에 규모 → 직접생산). 업종 쪽은 회귀 보호 | 3 |
| 9 | 예외 | 구성원 PUT `scale "SMALL"` | 403 `FORBIDDEN`, DB 그대로 (회귀 보호: 기존 권한 검사가 막음) | 4 |

## 결과

- 테스트 15개 추가 (회귀 보호 2개: 업종 문구 먼저·구성원 403), 전체 2,852개 통과·포맷 검사 통과. 리뷰 ✅, 반려 0회.
- 요청의 두 칸은 `JsonNode`로 받는다. Jackson 기본 설정이 숫자 `1`→`"1"`, `"true"`→`true`로 바꿔 400이 안 나기 때문 (`AgencyReviewRequest`와 같은 방법).
- `CompanyProfileRequest`에 5개 인자 보조 생성자를 남겼다: 기존 `CompanyProfileValidatorTest`가 5개로 만들어서, 테스트를 고치지 않으려고. 리뷰어도 괜찮다고 봄.
- 07 명세의 규모 이름표는 지휘자가 BID.md와 같게 고침 (소상공인·중견기업).
- 리팩터링 제안 3개(보조 생성자는 그 테스트를 고칠 때 지우기, 규모 enum은 쓰는 곳이 생기면, schema 정렬 폭)는 안 함.
- 범위 밖: 없음.
