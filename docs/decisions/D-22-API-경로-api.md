# D-22 백엔드 API 경로는 모두 `/api/...`로 시작 (2026-11-25)

- 대안: **A. 모든 API를 `/api/...`로 시작** (예: `/api/bids`, `/api/auth/login`) / B. 접두어 없이(`/bids`) 두고 프론트 프록시가 `/api`를 떼서 넘김 / C. 버전까지 넣어 `/api/v1/...`
- 선택: **A**. 결정: 방지은 (이슈 #17).
- 이유: 프론트 개발 서버가 `/api` 요청만 백엔드(`localhost:8080`)로 넘긴다 (D-20, `frontend/vite.config.js`). A면 프론트 설정을 바꾸지 않는다.
  배포 때도 화면 경로(`/bids/1`)와 API 경로(`/api/bids/1`)가 겹치지 않아 프록시·보안 설정이 한 줄로 끝난다.
  버전(`v1`)은 앱 하나·팀 2명이라 쓸 일이 없다.
- 정한 것: 접두어는 각 Controller의 `@RequestMapping("/api/<도메인>")`에 쓴다 (`context-path`는 쓰지 않는다. Swagger·정적 파일 경로까지 바뀌기 때문).
- 대가: Controller마다 `/api`를 반복해 쓴다.
- 영향: `backend/CLAUDE.md` 「구조」, `frontend/CLAUDE.md` 「구조」.
  프론트 `api/` 모듈은 `http.js`(`baseURL: '/api'`)로 `/bids`처럼 `/api` 없이 호출한다 (`/api/bids`로 쓰면 `/api/api/bids`가 된다).
