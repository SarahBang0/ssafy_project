# D-58 보호 API 인증: Spring Security + JWT 필터, `/api/**` 기본 차단 (2026-12-01)
영역: 기술

FR-USER-02.3(보호 API 인증) `/tdd`(지은, 12/01)에서 정했다. 수용 기준이 인증 구조를 이 `/tdd`에서 고르라고 남겼다 (`docs/requirements/USER.md` FR-USER-02.3). 결정: 방지은.

## 1. 인증 구조
- 대안: A. MVC 인터셉터 + `ArgumentResolver`(`@Login` 인자) / **B. Spring Security 필터 체인 + JWT 필터 + `@AuthenticationPrincipal`** / C. 직접 만든 서블릿 필터 + URL 목록
- 선택: **B**.
- 이유: 실무 표준이고, URL 규칙으로 **기본이 차단**이라 새 API에 인증을 깜빡해도 열리지 않는다. 역할 권한(ADMIN-01)·CORS까지 같은 틀에서 다룬다. 포트폴리오에서 설명할 거리가 된다. A는 가장 빠르지만 기본이 열림이고, 찜·보드 API(12/3)가 붙은 뒤 바꾸면 그 컨트롤러까지 고쳐야 한다. C는 Security 장점 없이 직접 관리만 는다.
- D-26과의 관계: D-26은 「Spring Security·JWT가 예진에게 부담」이라 찜·보드 API를 예진이 맡는 안을 골랐다. 설정·필터는 지은이 이 세부에서 모두 만들고, 예진은 컨트롤러 인자 `@AuthenticationPrincipal AuthMember member` 하나만 쓴다.
- 대가: 새 라이브러리 `spring-boot-starter-security`. 401은 필터 단계라 공통 예외 처리기를 타지 않아 `AuthenticationEntryPoint`가 같은 `{ success: false, error: { code: "UNAUTHORIZED" } }`를 직접 쓴다.

## 2. `/api/auth/**`의 Access 헤더
- 대안: **A. 헤더를 아예 보지 않는다** / B. 다른 공개 API처럼 잘못된 토큰이면 401 / C. 프론트가 헤더를 붙이지 않게 약속
- 선택: **A**.
- 이유: 프론트 Axios는 모든 요청에 헤더를 붙여 만료된 Access를 단 재발급 요청이 생긴다. B는 재발급이 막혀 로그인 유지가 깨지고, C는 약속이 깨지면 바로 버그다.

## 3. 헤더 형식
- 대안: **A. 헤더가 있으면 어떤 값이든 검사, `Bearer `(대소문자 구분)로 시작하는 유효 토큰이 아니면 401** / B. 빈 값은 비로그인으로 보고 나머지는 A / C. A + `bearer` 대소문자 무시
- 선택: **A**.
- 이유: 수용 기준 「`Bearer `로 시작하지 않음 → 401」 그대로다. 프론트는 항상 `Bearer `로 보내 너그러울 이유가 없다. B는 「헤더가 있으면 검사」 규칙에 예외가 하나 생기고, 빈 헤더를 보내는 클라이언트 버그를 숨긴다. C는 표준(RFC 7235)에는 맞지만 우리 클라이언트는 프론트 하나뿐이라 규칙·테스트만 는다.

## 정한 것
- 세션 없음(STATELESS), CSRF·폼 로그인·HTTP Basic 끔. `/api/**`는 기본 인증 필요, 공개는 07 인증 칸 「—」: `/api/auth/**`, `GET /api/home`, `GET /api/bids`, `GET /api/bids/{bidNo}`. `/api` 밖(Swagger·`/error`)은 연다. 새 공개 API는 각 FR이 `SecurityConfig` 공개 목록에 더한다.
- CSRF를 끄는 이유: Access는 `Authorization` 헤더 토큰이라 브라우저가 자동으로 붙이지 않아 CSRF 대상이 아니다. 쿠키를 쓰는 `/api/auth/refresh`·`logout`은 응답 본문을 다른 출처가 읽지 못한다. 배포에서 프론트·백 출처가 갈리면 Refresh 쿠키의 `SameSite`가 방어선이고, 값은 OPS-01에서 정한다 (USER.md 「확인 필요」). (#198 리뷰 반영)
- Swagger: `bearerAuth` 스킴을 모든 API에 적용(`SecurityRequirement`)한다. 적용이 없으면 Authorize에 넣은 토큰이 요청에 붙지 않는다. 공개 API에도 자물쇠가 보이지만 토큰을 넣지 않으면 헤더가 가지 않는다. (#198 리뷰 반영)
