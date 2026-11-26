# D-13 인증은 JWT: Access는 메모리, Refresh는 HttpOnly 쿠키 (2026-11-24)

- 대안: **A. JWT (Access 메모리 + Refresh HttpOnly 쿠키)** / B. 서버 세션 + 세션 쿠키 / C. JWT Access만 (Refresh 없이 긴 만료)
- 선택: **A**. 결정: 방지은, 동의: 김예진 (PR #9 리뷰)
- 이유: 강사님 필수 1번(로그인·로그아웃)과 백·프론트 분리 구조에 맞고, Swagger에서 토큰을 넣어 호출할 수 있다.
  Access를 메모리에만 두고 Refresh를 HttpOnly 쿠키에 두면 XSS로 토큰이 읽히는 위험을 줄인다. B는 서버 상태 관리가 늘고, C는 만료 전 탈취 위험이 크다.
- 영향: `CLAUDE.md` 백·프론트 약속의 "JWT 필수 여부 확인 대기" 삭제. `backend/CLAUDE.md`(Spring Security JWT), `frontend/CLAUDE.md`(재발급·`withCredentials`), `features.md` FR-USER-02와 일치.
