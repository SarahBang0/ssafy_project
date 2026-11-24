# 백엔드 규칙 (Spring Boot)

루트 `CLAUDE.md`의 공통 규칙(작업 범위·의사결정·Git·코드 규칙)을 먼저 따른다.
이 파일은 `backend/` 작업에만 해당한다.
서버 로직은 `/tdd`(빠르게는 `/tdd <ID> --fast`), 버그는 `/fix`로 한다.

## 스택
- Spring Boot (JDK 17) · MyBatis · MySQL · Spring Security(JWT) · Swagger(springdoc-openapi)
- 빌드 도구: (셋업 후, Gradle/Maven)

## 구조
- 패키지: 도메인별(`bid/`, `user/`, `company/`, `match/`, `watch/` …) 안에 `controller`·`service`·`mapper`·`dto`.
- 공통(응답·예외·설정·보안·조달청 Client)은 `global/`.
- 계층: Controller → Service → Mapper. Controller에는 로직을 두지 않는다.
- 조달청 API 호출은 Client 하나로만 한다. Service가 직접 HTTP를 부르지 않는다.
- SQL은 MyBatis mapper XML에 둔다 (위치: 셋업 후).

## 규칙
- 응답 `{ success, data, error }`. 에러 코드는 `대상_이유` (예: `BID_NOT_FOUND`). 예외는 공통 처리기에서 변환한다.
- 금액은 정수(원, `long`). 금액·통계 계산에는 단위 테스트 필수.
- 시간은 KST. 현재 시각은 `Clock`을 주입받는다. API 날짜는 ISO 8601 + `+09:00`.
- 수집: (공고번호, 차수)로 upsert, 실패 3회 재시도, 수집 로그 기록. 공공 API 필드는 `docs/samples/` 근거만.
- 비밀값은 환경변수로만 읽는다. `.env`·`application-secret.yml`은 커밋하지 않는다.
- 모든 API는 Swagger에 요약·예시를 단다. 인증이 필요한 API는 Swagger에서 JWT를 넣어 호출할 수 있게 한다.

## AI 기능 (2차)
- 계산은 서버, AI는 요약·설명만. AI 응답에 숫자가 나오면 서버 값으로 다시 표시한다.
- LLM·RAG 호출은 Client 하나로 분리하고, 프롬프트는 파일(`resources/prompts/`)로 관리한다.
- AI가 실패해도 다른 기능은 정상 동작한다 (1회 재시도 후 생략).

## 테스트
- 도구: JUnit 5 · AssertJ · Mockito
- 위치: (셋업 후 채운다, 예: `backend/src/test/java/**`)
- 실행: (셋업 후 채운다, 예: `./gradlew test`)
- 꼭 테스트할 것: 금액·통계 계산(정상·경계·예외), 수집·정제(빈 응답·중복·형식 오류), 권한(비로그인·남의 데이터 수정).
- 포맷: Spotless (셋업 때 추가).
