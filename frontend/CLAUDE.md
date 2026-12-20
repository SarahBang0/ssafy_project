# 프론트엔드 규칙 (Vue 3)

루트 `CLAUDE.md`의 공통 규칙(작업 범위·의사결정·Git·코드 규칙)을 먼저 따른다.
이 파일은 `frontend/` 작업에만 해당한다.
화면 작업은 `/ui <ID>`로 한다 (화면 체크리스트 → 구현 → 컴포넌트 테스트 → 리뷰).

## 스택
- Vue 3 (JavaScript) · Vue Router · Pinia · Axios · Vuetify 3 + Lucide 아이콘 `@lucide/vue` 1.0.1 고정 (D-113, 전에는 MDI 글꼴 D-20)
- 빌드 도구: Vite. npm, Node `^22.18` 또는 `>=24.12` (`package.json` engines).
- 실행: `cd frontend && npm install` 뒤 `npm run dev` (http://localhost:5173). `/api` 요청은 `localhost:8080`으로 프록시된다.
- 빌드: `npm run build` (결과 `frontend/dist/`)
- 가짜 데이터(목) 구역: `VITE_USE_MOCK=true|false`로 켜고 끈다. 없으면 개발 서버·테스트에서만 켜지고 배포 빌드에서는 꺼져 「준비 중입니다」로 보인다 (`utils/mockMode.js`).

## 구조
- `src/` 아래 화면 `views/` · 재사용 컴포넌트 `components/` · API 호출 `api/` · 상태 `stores/` · 라우트 `router/` · Vuetify 설정 `plugins/vuetify.js`
- Axios 인스턴스는 `api/http.js` 하나 (`baseURL: '/api'`, `withCredentials: true`). 각 API 모듈은 이것만 쓴다 (호출 경로는 `/bids`처럼 `/api` 없이, D-22).
- 목록 응답은 `items`·`page`·`size`·`totalCount`로 공통 페이지 컴포넌트에 넘긴다. "○시 기준"은 응답의 `collectedAt`. 공고 상세 라우트는 `/bids/:bidNo` (D-24).
- 화면 배치는 Vuetify 그리드(`v-row`·`v-col`)로 한다. 360px는 `cols="12"`, PC는 `md`·`lg` 값으로 나눈다.
  Vuetify 컴포넌트는 자동 import라 따로 import하지 않는다 (`vite-plugin-vuetify`).
  단, `<component :is>`로 고를 때는 `'v-row'` 같은 글자가 앱에서 풀리지 않으므로 `VRow`처럼 `vuetify/components`에서 직접 import한다 (동작만 보는 테스트는 그대로 통과하므로 배치를 보는 테스트를 하나 둔다, FR-MATCH-01.22).
- 글꼴·Vuetify SASS 변수는 `src/styles/settings.scss` 한 곳에서 바꾼다 (D-69). 화면·컴포넌트에 `font-family`를 따로 적지 않는다.
- 색은 `src/styles/tokens.css`의 CSS 변수만 쓰고 hex·rgb를 직접 적지 않는다. 여러 화면이 쓰는 부품은 `components/ui/`에 `Ui` 접두사로 둔다 (D-91).

## 규칙
- API 호출은 `api/` 모듈에서만 한다. 컴포넌트에서 Axios를 직접 부르지 않는다.
- 응답 `{ success, data, error }` 처리는 Axios 인터셉터(`api/http.js`) 한 곳에서 한다. 성공이면 `data`만 돌려주고(`null`도 성공), 실패면 `ApiError`(`code`·`message`·`status`)를 던진다.
  토스트 같은 공통 안내는 띄우지 않는다. 사용자에게 보일 문구는 각 화면이 정한다 (서버 `message`는 개발자용, `BID.md` 정한 것 30번).
  예외: 가입 400은 서버 `message`를 01.1 칸 문구 4개(`utils/signupRules.js` 상수)와 글자로 비교해 그 칸에 보일지만 정한다. 서버 문구를 그대로 화면에 쓰지는 않고, 서버 문구를 바꿀 때는 함께 고친다 (`USER.md` FR-USER-01 정한 것 18번).
  예외: 비밀번호 찾기(08.7 429·503·400, 08.8 400 `INVALID_INPUT`)는 서버 `message`를 그대로 보인다. 비었거나 `UNKNOWN_ERROR`면 「잠시 후 다시 시도해 주십시오」 (`utils/serverMessage.js`, `USER.md` FR-USER-08 정한 것 24번).
- 인증: Access 토큰은 Pinia(메모리)에만 둔다. Refresh는 HttpOnly 쿠키라 JS에서 읽지 않는다.
  401이면 재발급을 한 번 시도하고, 실패하면 로그인 화면으로 보낸다.
  앱 시작 시(라우터 가드보다 먼저) 재발급을 호출해 Access를 복구한다. 새로고침해도 로그인이 유지돼야 한다.
  Axios는 `withCredentials: true`로 쿠키를 함께 보낸다.
  개발 서버는 Vite 프록시로 API와 같은 출처를 쓴다 (쿠키 SameSite 문제 방지).
- 로그인 없이 보는 화면과 로그인 후 화면을 구분한다. 로그인이 필요한 동작은 로그인 후 원래 화면으로 돌아온다.
- 모든 화면에 로딩·빈 데이터·에러 상태를 둔다.
- 공공데이터 화면은 "○시 기준" 수집 시각을 표시한다. 날짜는 ISO 8601로 받아 KST로 보여 준다.
- 반응형으로 만든다: PC 웹 기준 레이아웃, 360px 폭에서도 가로 스크롤 없이 주요 화면을 쓸 수 있게 한다 (D-14).
- API 명세(설계 단계는 `docs/산출물/07-REST-API-명세서.md`, 구현부터는 Swagger)에 응답 모양이 있으면 그대로 목을 만들고 "API 연결 전"으로 표시한다.
  모양이 없으면 추측하지 말고 멈춰서 백엔드와 모양부터 정한다 (정한 모양은 API 명세에 기록).

## 테스트
- 도구: Vitest + Vue Test Utils (jsdom) (D-20)
- 위치: 테스트할 파일 옆 `__tests__/<이름>.spec.js` (예: `src/__tests__/App.spec.js`)
- 실행: `cd frontend && npm test` (한 번 실행). 고치면서 계속 돌리려면 `npm run test:unit`.
- Vuetify는 `vitest.setup.js`가 모든 `mount`에 등록한다. 테스트마다 넣지 않는다.
- 꼭 테스트할 것: 컴포넌트의 로딩·빈·에러 상태, `api/` 모듈(요청 형식·에러 처리), 라우터 가드(비로그인).
- 포맷·린트: Prettier + ESLint(+ oxlint). 커밋 전 `npm run format` → `npm run lint` (둘 다 자동 수정).
  검사만 하려면 `npm run check` (CI가 쓰는 명령. 고치지 않고 문제가 있으면 실패).
