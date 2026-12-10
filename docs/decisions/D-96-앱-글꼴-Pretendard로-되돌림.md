# D-96 앱 글꼴을 Pretendard로 되돌림 (D-95 1절만 바꿈) (2026-12-08)
영역: 기술

김예진 결정(12/08, 디자이너 검수 뒤 추가 지시). D-95의 **1절(앱 글꼴)만** 바꾼다. D-95의 2절(1440px 기준 두 단계 크기) · 3절(로그인 메인 AI 상자 빼기)과 굵기는 그대로다. D-95 파일은 고치지 않는다.
세부 요구사항: `MYPAGE.md` FR-MYPAGE-01.9 1번 · FR-MYPAGE-01.11.

## 1. 앱 글꼴
- 대안:
  - **A. D-69 방식 그대로 Pretendard: npm `pretendard`(가변 글꼴, 동적 서브셋 CSS) + `settings.scss`의 `$body-font-family` + `tokens.css`의 `--font-sans`. `@fontsource-variable/noto-sans-kr`는 뺌**
  - B. D-95 그대로 Noto Sans KR (시안 v2 글꼴)
  - C. 두 패키지를 모두 두고 Noto Sans KR을 대체 글꼴로
- 선택: **A** (김예진 12/08).
- 이유: 화면은 Pretendard로 맞추고, 시안 v2는 글꼴만 Pretendard로 바꿔 본다. 적용 방식(npm 패키지 + SASS 변수 한 곳)은 D-69 · D-95와 같아 바뀌는 파일이 적다. C는 쓰지 않는 글꼴 파일을 빌드에 남긴다.
- 정한 것:
  - 글꼴 목록: `'Pretendard Variable', Pretendard, -apple-system, BlinkMacSystemFont, system-ui, 'Apple SD Gothic Neo', 'Noto Sans KR', 'Malgun Gothic', sans-serif` (D-69와 같다).
  - 글자 크기 두 단계와 굵기는 D-95 그대로, 글자 사이(자간)는 0.
  - 금액 · 날짜 · D-day · 건수는 `font-variant-numeric: tabular-nums`로 숫자 폭을 맞춘다.
- 대가: 시안(Noto Sans KR)과 글자 폭이 달라 버튼 · 뱃지 · 표의 줄바꿈 위치가 시안과 조금 다를 수 있다 (검수 캡처로 확인).

## 영향
- 바뀐 파일: `frontend/package.json` · `package-lock.json`, `frontend/src/main.js`, `frontend/src/styles/settings.scss` · `tokens.css`, `settings.spec.js`의 글꼴 기대값.

## 상태
- 확정 12/9 · 지은 공유 (김예진 12/09, 디자이너 3차 정리). Pretendard 유지, 피그마의 Noto Sans KR은 크기 · 굵기 참고용. 세부: `MYPAGE.md` FR-MYPAGE-01.16 1번.
