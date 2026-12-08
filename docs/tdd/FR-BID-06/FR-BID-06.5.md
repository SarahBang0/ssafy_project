# FR-BID-06.5 회사 프로필 칸 (기업 규모·직접생산)

이슈 #831 · PR #940 (#939 위에 쌓음) · 수용 기준 [BID.md 「FR-BID-06.5」](../../requirements/BID.md) · 커밋 Red `9e2652be` / Green `b896c3e2` · `--fast` (지은 12/08, 06.1 기록과 같음). `chore/profile-key-tests`(정한 것 13번 chore) 위에 쌓음.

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
| 1 | 정상 | 가입 직후 회사(두 칸 NULL) GET | 200, 키 9개 정확히 (`id, name, businessNo, region, industry, licenses, scale, directProduction, directProductionItems`), 세 칸 `null` | 2 |
| 2 | 정상 | DB에 `SMALL`·`TRUE` 인 회사 GET | `scale "SMALL"`, `directProduction true` | 1·2 |
| 3 | 정상 | 대표 PUT `scale "SME"`, `directProduction false` | 200, 응답과 바로 뒤 GET이 같은 값, DB `SME`·`FALSE` | 3 |
| 4 | 정상 | 대표 PUT `SMALL` / `LARGE` | 둘 다 200, 그 값 저장 (양 끝 값) | 1·3 |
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

## 12/08 요구사항 변경 (디자인 시안 v1, 지은)

- 기업 규모를 5값(`MICRO`·`SMALL`·`MEDIUM`·`MIDDLE`·`LARGE`)에서 시안의 4값(`SMALL` 소기업·`SME` 중소기업·`MIDDLE` 중견기업·`LARGE` 대기업)으로, 직접생산 품목 글 칸(`directProductionItems`, 200자)을 더함. BID.md 정한 것 11번·06.5 수용 기준을 같은 커밋에서 고침.
- 아직 push 전이라 Red 뒤 테스트를 고친 것은 **요구사항이 바뀌어서**다 (통과시키려고 고친 것이 아님). 바뀐 테스트: 1(키 9개), 3(`SME`), 4(`SMALL`·`LARGE`).
- 작은 선택 (지휘자, 다르게 하려면 말해 주세요): 품목은 글 한 칸(쉼표로 여러 개), 앞뒤 공백을 빼고 빈 글은 `null`, 200자(업종 100자보다 길게), 문구 「직접생산 품목은 200자까지 입력할 수 있어요」, 검사는 직접생산 다음.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 10 | 예외 | 예전 코드 `MICRO` / `MEDIUM` | 400 규모 문구, DB 그대로 | 1·3 |
| 11 | 정상 | 품목 `"  소프트웨어 개발, 정보시스템 유지관리  "` / 200자 / 공백만 | 앞뒤 공백 뺀 값 저장·GET / 그대로 저장 / `null` | 1·2·3 |
| 12 | 예외 | 품목 201자 / 직접생산 `"true"` + 품목 201자 | 400 품목 문구·DB 그대로 / 직접생산 문구 먼저 | 3·4 |
