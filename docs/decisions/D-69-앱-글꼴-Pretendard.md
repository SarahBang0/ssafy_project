# D-69 앱 글꼴 Pretendard: npm `pretendard` + Vuetify SASS 변수 (2026-12-02)
영역: 기술

앱이 글꼴을 정한 곳이 없어 Vuetify 기본값 `"Roboto", sans-serif`를 쓰는데, Roboto를 불러오지 않는다. 그래서 영문·숫자는 Helvetica, 한글은 Apple SD Gothic Neo로 섞여 보인다 (FR-USER-04.9 미리보기에서 「키워드 입력 후 Enter」 줄로 발견). Figma 시안·와이어프레임은 Pretendard다. D-31은 「색·글꼴은 구현 때 정한다」였다. 결정: 김예진 (12/02).

## 1. 글꼴을 어떻게 적용하나
- 대안: **A. npm `pretendard`(동적 서브셋 CSS) + Vuetify SASS 변수 `$body-font-family`(개발 의존성 `sass-embedded`)** / B. npm `pretendard` + 전역 CSS로 `.v-application`·글자 클래스(`.text-h5` 등)의 font-family를 덮어쓰기 / C. CDN(jsdelivr) 링크 + CSS 덮어쓰기
- 선택: **A** (김예진, 12/02).
- 이유:
  - Vuetify 공식 방식이라 모든 컴포넌트·글자 클래스(`.text-h1`~`.text-button`, `html`)가 한 곳에서 바뀐다. B는 Vuetify 기본값과 싸우는 선택자를 계속 관리해야 하고, Vuetify를 올리면 어긋날 수 있다.
  - 디자인 기간(12/12~17)에 다른 SASS 변수(모서리·간격 등)도 같은 파일(`src/styles/settings.scss`)에서 바꿀 수 있다.
  - 패키지라 버전이 `package-lock.json`에 고정되고, 발표장·오프라인에서도 글꼴이 나온다. C는 네트워크가 막히면 다시 Helvetica·Apple SD Gothic Neo로 돌아간다.
- 정한 것:
  - 글꼴 목록: `'Pretendard Variable', Pretendard, -apple-system, BlinkMacSystemFont, system-ui, 'Apple SD Gothic Neo', 'Noto Sans KR', 'Malgun Gothic', sans-serif`. Pretendard를 못 불러와도 한글이 시스템 글꼴로 나온다.
  - `$heading-font-family`는 Vuetify가 `$body-font-family`를 따르므로 따로 넣지 않는다.
  - `main.js`에서 `pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css`를 불러온다 (화면에 쓰는 글자 조각만 내려받는 동적 서브셋). `vite.config.js`의 `vuetify({ styles: { configFile } })`가 `vuetify/styles`를 설정 파일 기준으로 다시 만든다.
- 대가:
  - 의존성 둘: `pretendard`(런타임, 1.3.9) · `sass-embedded`(개발, 1.108.2). `node_modules`가 약 100MB 늘고 `npm ci`가 조금 오래 걸린다. 빌드는 약 0.7초에서 약 1.3초로 느려졌다.
  - 빌드 결과(`dist/`)에 서브셋 `woff2`가 93개 생긴다 (합계 약 3.4MB, 전체 `dist` 4.9MB → 7.9MB). 사용자는 화면에 나온 글자의 조각만 내려받는다. CSS는 708KB → 765KB.

## 영향
- 새 파일: `frontend/src/styles/settings.scss`. 바뀐 파일: `frontend/package.json`·`package-lock.json`, `frontend/vite.config.js`, `frontend/src/main.js`.
- 글꼴은 단위 테스트 대상이 아니라 테스트는 바꾸지 않았다.
