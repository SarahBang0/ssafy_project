# D-49 테스트 H2에서 JSON 칸(raw_json)은 매퍼가 `FORMAT JSON`을 붙인다 (2026-11-30)
영역: 기술

FR-DATA-01.4(upsert) Green 중 발견: H2(테스트, MySQL 모드)는 `JSON` 칼럼에 문자열 파라미터를 넣으면 그 값을 JSON 문자열 하나로 저장한다. `{"a":1}`이 `"{\"a\":1}"`로 들어가 「`raw_json`은 원문 그대로」 수용 기준이 깨졌다. 운영 MySQL 8은 같은 뜻의 JSON으로 저장한다 (글자 그대로는 아니다: 키를 정렬하고 `:`·`,` 뒤에 공백을 넣고 중복 키는 마지막 값만 남긴다, MySQL 8.0 문서 「Normalization, Merging, and Autowrapping of JSON Values」). 「원문 그대로」는 **같은 뜻의 JSON**으로 본다 (지은 11/30, #84 예진 리뷰 1번). `CAST(? AS JSON)`도 같고, H2의 `? FORMAT JSON`은 MySQL에서 문법 오류라 H2·MySQL 둘 다 되는 SQL은 없었다 (implementer가 H2 2.3.232에서 확인). 결정: 방지은 (11/30).

## 1. `raw_json`을 어떻게 넣을지
- 대안: **A. 매퍼에 DB별 한 마디** (`#{rawJson}<if test="_databaseId == 'h2'"> FORMAT JSON</if>` + `global/config/MyBatisConfig`의 `VendorDatabaseIdProvider`) / B. 이 테스트만 Testcontainers(MySQL) / C. 테스트 스키마에서만 `raw_json`을 문자열 칸으로 / D. 테스트를 JSON 뜻 비교로 완화
- 선택: **A** (지은 11/30).
- 이유: 테스트와 `schema.sql`은 그대로 두고, 운영 MySQL SQL도 표준 그대로다. 바뀌는 곳이 매퍼 한 줄과 설정 빈 하나라 2인 팀·12/1 일정에 맞다.
  - B는 새 라이브러리·Docker가 필요하고 CI·두 PC에 영향이 있다 (`backend/CLAUDE.md`는 MySQL 전용 문법일 때 허용하지만, upsert 문법 자체는 H2에서 돌았다).
  - C는 스키마가 두 벌이 되어 어긋날 수 있다. D는 따옴표로 감싸 저장하는 잘못을 테스트가 못 잡는다.
- 정한 것: JSON 칸에 값을 넣는 매퍼 문장은 같은 `<if test="_databaseId == 'h2'"> FORMAT JSON</if>`를 붙인다. `_databaseId`는 H2 → `h2`, MySQL → `mysql`. `databaseId`가 없는 다른 문장은 영향이 없다.
- 대가: 운영 매퍼에 테스트 DB용 분기가 한 마디 남는다. 실제 MySQL로 돌리는 테스트는 아직 없어서, MySQL에서의 동작은 운영 DB에서 처음 확인된다. 운영에서 다른 차이가 나오면 그때 B를 다시 본다.
  - `raw_json`을 글자로 비교하는 테스트(01.4 케이스 1·2의 `isEqualTo("{\"a\":1}")`)는 H2에서만 맞다. B로 옮기면 JSON 뜻 비교로 바꿔야 한다.
  - 검토했지만 고르지 않은 대안 E: 운영·테스트 모두 `raw_json`을 `MEDIUMTEXT`로 (글자 그대로 남고 분기가 필요 없지만, `schema.sql`·03 ERD를 고치고 MySQL의 JSON 형식 검사를 잃는다).
