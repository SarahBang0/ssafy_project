# D-56 BCrypt 라이브러리와 로그인 입력 규칙 (2026-12-01)
영역: 기술

FR-USER-02.2(로그인 API) `/tdd`(지은, 12/01)에서 정했다. 수용 기준이 BCrypt 라이브러리를 이 `/tdd`에서 고르라고 남겼다 (`docs/requirements/USER.md` FR-USER-02.2). 가입(USER-01)도 같은 규칙을 따른다. 결정: 방지은.

## 1. BCrypt 라이브러리
- 대안: **A. `spring-security-crypto`만 (`BCryptPasswordEncoder`)** / B. `spring-boot-starter-security` 전체 / C. jBCrypt (`org.mindrot`) / D. `at.favre.lib:bcrypt`
- 선택: **A**.
- 이유: Spring 공식 `PasswordEncoder` 모양이고, 보안 필터가 따라오지 않아 기존 API가 막히지 않는다. 02.3 인증 구조(Spring Security 여부)를 미리 정하지 않는다. B는 넣자마자 모든 API가 잠겨 02.3 결정을 당겨 오고, C는 2015년 이후 갱신이 없고, C·D는 Spring 표준 인터페이스가 아니다.
- 정한 것: 강도는 기본값 10. 02.3에서 Spring Security 전체를 쓰기로 하면 starter로 바꾸고 코드는 그대로 둔다.

## 2. 비밀번호 앞뒤 공백
- 대안: **A. 그대로 비교** / B. 앞뒤 공백을 빼고 비교 / C. 앞뒤 공백이 있으면 400
- 선택: **A**.
- 이유: 사용자가 친 그대로가 표준이고, 가입(USER-01)에 따로 규칙이 필요 없다. 공백뿐인 값은 400 (USER.md 정한 것 6번).

## 3. 이메일 형식 판정
- 대안: **A. 앞뒤 공백을 뺀 뒤 Bean Validation `@Email`과 같은 규칙** / B. A + 도메인에 점 필수 / C. `@` 하나만 있으면 통과
- 선택: **A**.
- 이유: 표준 규칙이라 가입(USER-01)과 맞추기 쉽다. `a@b`처럼 느슨하게 통과해도 결국 없는 회원이라 401이다. 공백을 먼저 빼는 것은 `" Name@Company.com "` 성공 기준 때문이다.
