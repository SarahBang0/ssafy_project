# 백엔드 규칙 (Spring Boot)

루트 `CLAUDE.md`의 공통 규칙(작업 범위·의사결정·Git·코드 규칙)을 먼저 따른다.
이 파일은 `backend/` 작업에만 해당한다.
서버 로직은 `/tdd`(빠르게는 `/tdd <ID> --fast`), 버그는 `/fix`로 한다.

## 스택
- Spring Boot 3.5 (JDK 17) · MyBatis · MySQL · Spring Security(JWT) · Swagger(springdoc-openapi) · Lombok (D-18)
- 빌드 도구: Gradle (Wrapper `backend/gradlew`). 기본 패키지 `com.ssafy.bidalarm`.
- 인증: Spring Security + jjwt 0.12.6이 `build.gradle`에 들어 있다. 토큰·필터·보안 설정은 `global/auth`(`AccessTokenProvider`·`JwtAuthenticationFilter`·`SecurityConfig`)를 쓰고 다시 넣지 않는다.

## 구조
- 패키지: 도메인별(`bid/`, `prespec/`, `member/`, `company/`, `match/`, `watch/`, `plan/` …) 안에 `controller`·`service`·`mapper`·`dto`.
- 공통(응답·예외·설정·보안·조달청 Client)은 `global/`.
- 계층: Controller → Service → Mapper. Controller에는 로직을 두지 않는다.
- API 경로는 모두 `/api/...`로 시작한다 (예: `/api/bids`, `/api/auth/login`). Controller에 `@RequestMapping("/api/<도메인>")` (D-22).
- 조달청 API 호출은 Client 하나로만 한다. Service가 직접 HTTP를 부르지 않는다.
- SQL은 MyBatis mapper XML에 둔다: `src/main/resources/mapper/<도메인>/*.xml`.

## 규칙
- 응답 `{ success, data, error }`. 에러 코드는 `대상_이유` (예: `BID_NOT_FOUND`). 예외는 공통 처리기에서 변환한다.
- 목록은 `data: { items, page, size, totalCount }`, 공공데이터 응답(홈·검색·상세·맞춤)은 `data`에 `collectedAt`(마지막 성공 수집 끝, +09:00). Refresh 쿠키 Path `/api/auth`. `/api/bids/{bidNo}`는 최신 차수로 응답 (D-24).
- 금액은 정수(원, `long`). 금액·통계 계산에는 단위 테스트 필수.
- 시간은 KST. 현재 시각은 `Clock`을 주입받는다. API 날짜는 ISO 8601 + `+09:00`.
- 수집: (공고번호, 차수)로 upsert, 실패 3회 재시도, 수집 로그 기록. 공공 API 필드는 `docs/samples/` 근거만.
- Lombok은 `@Getter`·`@RequiredArgsConstructor`·`@Builder`까지만. `@Data`·`@Setter`는 쓰지 않는다. DTO는 `record`도 된다.
- 비밀값은 환경변수로만 읽는다 (DB는 `DB_URL`·`DB_USERNAME`·`DB_PASSWORD`). `.env`·`application-secret.yml`은 커밋하지 않는다.
- 모든 API는 Swagger에 요약·예시를 단다. 인증이 필요한 API는 Swagger에서 JWT를 넣어 호출할 수 있게 한다.

## AI 기능 (2차)
- 계산은 서버, AI는 요약·설명만. AI 응답에 숫자가 나오면 서버 값으로 다시 표시한다.
- LLM·RAG는 AI 서버(Python, `ai/server`)만 부른다. 백엔드는 Client 하나(`ai/client/AiClient`)로 AI 서버를 호출하고 LLM을 직접 부르지 않는다.
  프롬프트는 `ai/server` 안에 둔다 (FR-AI-01 정한 것 46). 백엔드에 `resources/prompts/` 폴더는 없다.
- AI가 실패해도 다른 기능은 정상 동작한다 (1회 재시도 후 생략).

## 테스트
- 도구: JUnit 5 · AssertJ · Mockito
- 위치: `backend/src/test/java/com/ssafy/bidalarm/**` (설정 `src/test/resources/application.yml`)
- 실행: `cd backend && ./gradlew test` (Windows `gradlew.bat test`). 한 클래스만: `./gradlew test --tests '*클래스이름'`
- JDK 17~24 필요 (권장 17). Gradle 8.14.3은 JDK 25 이상에서 안 돈다. 더 높은 JDK만 있으면 17을 깔고 Gradle이 17을 쓰게 한다.
  - 권장: PC마다 한 번 `~/.gradle/gradle.properties`에 `org.gradle.java.home=<JDK 17 경로>` 한 줄. `JAVA_HOME`이 비거나 기본 JDK가 25여도 Claude·에이전트가 돌리는 Gradle까지 17을 쓴다. 경로 구분자는 `/` (Windows도).
  - 그 줄이 없고 기본 JDK가 25 이상이면 명령마다 앞에 `export JAVA_HOME="<JDK 17 경로>";`를 붙인다 (Claude·에이전트도). 에이전트에 일을 맡길 때 이 명령을 프롬프트에 넣는다.
  - `<JDK 17 경로>` 예: macOS `$(/usr/libexec/java_home -v 17)` (`export`에서만. Homebrew `openjdk@17`은 안 잡힐 수 있어 `/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home`), Windows `C:/Program Files/Eclipse Adoptium/jdk-17.0.17.10-hotspot`.
  - `spotlessApply`·`spotlessCheck`가 모든 파일에서 `NoSuchMethodError … DeferredDiagnosticHandler.getDiagnostics()`로 깨지면, JDK 17로 `./gradlew spotlessApply --rerun-tasks --no-daemon`을 한 번 돌린다. JDK 25로 처음 돌 때 고른 포맷 도구 버전이 캐시에 남아서다 (`docs/log/troubleshooting.md` 11/28).
- 테스트 DB: H2 MySQL 호환 모드 (D-18). MySQL 전용 문법(upsert 등)이 H2와 다르면 그 테스트만 Testcontainers로 옮긴다.
- 꼭 테스트할 것: 금액·통계 계산(정상·경계·예외), 수집·정제(빈 응답·중복·형식 오류), 권한(비로그인·남의 데이터 수정).
- 포맷: Spotless + google-java-format. 커밋 전 `./gradlew spotlessApply`, 확인은 `./gradlew spotlessCheck`.
