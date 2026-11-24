# 관통 프로젝트: 공공입찰 알리미

SSAFY 관통 프로젝트 (2인 팀: 방지은 백엔드, 김예진 프론트엔드).
나라장터(조달청) 공공데이터 API로 입찰 공고를 모아, 회사 조건에 맞는 공고만 보여 주는 웹 서비스.
- 구현은 이 레포에서 한다. 기록·결정·문서는 노션 「관통 프로젝트 팀 공유 페이지」에 남긴다.

## 노션 연결

| 용도 | 페이지 |
|---|---|
| 🏠 메인 (팀 공유 페이지) | https://app.notion.com/p/3fe8db061a0581998b71f9936c8d0f53 |
| 🗃️ 문서 DB 「관통 PJT 문서」 | https://app.notion.com/p/64f2eb265c47446f830ee92e739dc831 |
| 📌 지침·컨텍스트 (프로젝트 기준) | https://app.notion.com/p/3fe8db061a0581bc8f07df0c5e152a0c |
| 🧪 에이전트 개발 워크플로 가이드 | https://app.notion.com/p/3ff8db061a0581888bb3d993640b8d63 |
| 🏗️ AI 개발 기록 (하네스 요약) | https://app.notion.com/p/3fe8db061a05817e9bd9d2900c8f8aed |
| 🌿 Git·협업 가이드 | https://app.notion.com/p/3fe8db061a0581918908db37877c237d |
| 🎯 작업 현황 (상위 FR·할 일의 원본) | https://app.notion.com/p/4108db061a0581978419e30fb4ad442f |
| 📋 기획·요구사항 (강사님 필수 매핑) | https://app.notion.com/p/3fe8db061a05815495dcc1626238cf29 |
| 📄 기획서(MVP) | https://app.notion.com/p/3fe8db061a0581c48217f67e1126a8e3 |
| 🔑 API 확인 기록 | https://app.notion.com/p/3fe8db061a058107a028d003f2ead2b5 |
| ⑤ 개발 (기술 스택) | https://app.notion.com/p/3fe8db061a058190a312e45c9a17afbb |

문서 DB data source: `collection://65f820c4-f5cc-475d-ab41-bd8b09889ba8`. 속성:
- `문서`(제목) · `유형`(단계 문서/가이드/기록) · `단계`(0. 기준 ~ 7. 발표, 공통) · `순서` · `설명`
- `상태`(진행 전/진행 중/작성 필요/완료)
- `카테고리`(📌 기준·시작 / 💡 기획 / 🧩 설계 / 💻 개발 / 🤖 협업·AI 개발 / 🚀 배포·발표 / 🗓️ 일정·회의)
- 메인은 `카테고리`로 묶어 보여 준다. 새 문서는 **반드시 `카테고리`를 채운다** (비우면 안 보인다).
- 노션 문서는 DB 안에 만든다. 다른 페이지의 하위 페이지로 숨기지 않는다.

## 작업 방식

1. **작업 전**: 관련 노션 문서(기획서·요구사항·ERD·API 명세)를 먼저 읽는다. 레포 `docs/`에 있으면 그것이 우선.
2. **구현**: 요구사항 ID 하나 단위로 작게 작업한다.
3. **작업 후 기록** (끄라고 하지 않는 한 기본). 구현 기록은 레포 `docs/log/`, 노션은 큰 흐름만:
   - 작업 로그 `docs/log/work-log.md`: `/pr`이 PR당 한 행. 스킬 없이 한 큰 작업도 끝날 때 한 행.
   - 하네스 변경 이유 `docs/log/harness-changelog.md` · 트러블슈팅 `docs/log/troubleshooting.md`.
   - 노션: 결정(스택·구조·규칙)은 해당 문서와 「회의록·의사결정」, 일정·상태는 「작업 현황」.
   - 새 노션 문서는 「관통 PJT 문서」 DB에 `카테고리`·`유형`·`단계`·`상태`를 채워 만든다.
4. 노션은 팀 공유 공간이다. 기존 내용은 **지우거나 덮어쓰지 말고 추가**하고, 구조 변경·삭제는 먼저 묻는다.
5. **규칙·하네스의 원본은 레포**(`CLAUDE.md`, `docs/conventions.md`, `.claude/`)다.
   노션에는 요약·사용법·결정·기록만 두고, 규칙 전문 대신 GitHub 파일 링크를 건다.
   무엇을 어디에 기록하는지는 `docs/conventions.md` 8장.
6. **지침 파일은 각각 200줄 이하**로 유지한다.
   대상: `CLAUDE.md`(하위 포함), `docs/conventions.md`, `.claude/agents/*.md`, `.claude/commands/*.md`.
   `CLAUDE.md`는 한 줄을 100자 내외로 간결하게 쓴다. 길어지면 문장을 나누거나 줄인다.
   200줄을 넘을 것 같으면 덧붙이지 말고, 줄이거나 나누는 방법을 「의사결정 규칙」으로 묻는다.

## 작업 범위 규칙 (필수, 예외 없음)

**지금 작업은 브랜치 이름이 정한다.** 메시지마다 훅이 현재 작업을 알려 준다.
- `feature/12-fr-data-04-1` → `FR-DATA-04.1` 하나. 범위는 `docs/requirements.md`의 그 수용 기준까지.
- `fix/23-…` → `BUG-23` 하나.

1. **한 번에 ID 하나만.** 다른 ID의 코드·테스트·설정은 열어 보기만 하고 고치지 않는다.
2. **범위 밖을 발견하면 멈춘다.** 버그·리팩터링 거리·더 좋은 설계·다음 기능도 고치지 않는다.
   `docs/backlog.md`에 한 줄 적고, 사용자에게 한 줄로 보고한 뒤 원래 작업으로 돌아간다.
3. **확장 설계 금지.** 수용 기준에 없는 일반화·미래 대비 구조·추가 옵션·새 라이브러리를 넣지 않는다.
   "나중에 필요할 것 같다"는 backlog로 보낸다.
4. **지금 작업을 끝내기 전에 다른 작업을 시작하지 않는다.** 실패 중인 테스트·미완 리뷰부터 마친다.
   사용자가 다른 일을 시키면 지금 작업이 어느 단계에서 멈추는지 먼저 알린다.
5. **main·develop에서는 구현을 시작하지 않는다.** `/tdd`나 `/fix`로 작업 브랜치부터 만든다.
6. 범위를 바꿔야 할 것 같으면(수용 기준이 틀렸거나 부족하면) 넓히지 말고 「의사결정 규칙」으로 묻는다.

자동 장치: 커밋 ID가 브랜치 ID와 다르면 커밋 훅이 막고, 범위 밖 변경은 reviewer가 반려한다.

## 의사결정 규칙 (필수, 예외 없음)

사용자나 팀이 결정해야 하는 순간에는 **무조건** 아래 형식으로 제안하고, 선택을 받은 뒤 진행한다.
대상: 기술 스택·라이브러리, 설계·구조, 구현 방식(방법이 여럿일 때), 요구사항 해석·경계값,
범위 조정, 버그 해결 방법, 작업 순서 등 결정이 필요한 모든 것.

1. **대안을 최소 3개** 제시한다. 부족하면 "현 상태 유지 / 나중으로 미루기"도 넣고 그렇다고 밝힌다.
2. **각 대안의 장점과 단점**을 쓴다.
3. **추천안과 그 이유**를 쓴다. 이유는 프로젝트 기준으로 쓴다:
   MVP 범위, 2인 팀·일정, 테스트 용이성, 포트폴리오에서 설명할 가치, 공공데이터 원칙.

```
### 결정: (무엇을 정해야 하는지 한 줄)
| 대안 | 장점 | 단점 |
|---|---|---|
| A. ... | ... | ... |
| B. ... | ... | ... |
| C. ... | ... | ... |
**추천: A** — 이유
```

- AskUserQuestion도 선택지 3개 이상, 설명에 장단점, 추천안은 첫 번째에 "(추천)"으로 표시한다.
- 서브에이전트도 결정 지점에서 스스로 정하지 않고, 이 형식으로 정리해 지휘자에게 돌려준다.
- 오래 영향을 주는 결정(스택·구조·규칙)은 노션이나 `docs/decisions.md`에 대안·선택·이유와 함께 기록한다.

## 요구사항 정리 → TDD (에이전트 역할 분담)

```
기능: (팀) FR 결정 → /req FR-ID → /issue FR-ID → /tdd FR-ID.n [--fast] → /pr FR-ID.n
화면: /req → /issue → /ui FR-ID.n (체크리스트 → 구현 → 컴포넌트 테스트 → 리뷰) → /pr
버그: /fix 증상 또는 #이슈 (원인 조사 → 재현 테스트 → 수정 → 리뷰) → /pr BUG-n
보조: /sample-api (조달청 API 응답 샘플 저장) · /troubleshoot (트러블슈팅 기록)
```

| 스킬 (`.claude/commands/`) | 하는 일 | 부르는 에이전트 |
|---|---|---|
| `/req` | 팀이 정한 FR 하나 → 세부 요구사항·수용 기준 | requirements-analyst |
| `/issue` | 세부 요구사항 → GitHub 이슈 | github-manager |
| `/tdd` | 서버 로직 하나를 TDD로 구현. `--fast`면 케이스 표만 승인 | test-writer, implementer, reviewer |
| `/ui` | 화면 하나를 체크리스트로 구현 (프론트) | implementer, reviewer (프론트 모드) |
| `/pr` | 브랜치 푸시 + PR | reviewer(필요 시), github-manager |
| `/fix` | 원인 조사 → 재현 테스트 → 수정 → 리뷰 | bug-investigator, TDD 3종, github-manager |
| `/sample-api` | 조달청 API 호출 → `docs/samples/` 저장 | - |
| `/troubleshoot` | 해결한 문제를 `docs/log/troubleshooting.md`에 추가 | - |

- 조달청 API 키: 레포 루트 `.env`의 `DATA_GO_KR_SERVICE_KEY=<본인 Decoding 키>` 한 줄.
  Claude는 `.env`를 읽지 않는다. 키는 `scripts/fetch-api-sample.ps1`만 쓴다.
- ID·커밋·브랜치 형식은 `docs/conventions.md` (예: `BUG-23`, `test: 버그 재현 테스트 (BUG-23)`).

**요구사항 결정은 사람(팀)이 한다.** Claude는 요구사항을 새로 만들지 않는다.
- 상위 FR(`FR-영역-번호`, 우선순위·차수·담당)은 팀이 노션 「작업 현황」 DB에 정한다.
- `/req <FR-ID>`: 사용자와 대화하며 세부 요구사항(`FR-MATCH-01.1` …)으로 쪼개고 수용 기준을 확정한다.
  세부 하나 = TDD 한 사이클.
- 수용 기준은 테스트로 옮길 수 있게 쓴다. 정해지지 않은 것은 스스로 정하지 않고 묻는다.
- **원본은 하나씩만** 둔다:
  - 상위 FR(팀 결정) → 노션 「작업 현황」 DB (종류: 기능 요구사항)
  - 세부 요구사항·수용 기준 → 레포 `docs/requirements.md` (에이전트가 읽는 곳)
  - 작업 단위·진행 상태 → GitHub 이슈 (`docs/requirements.md`에는 이슈 번호만 적는다)
  - 노션 상위 FR 행에는 "세부 n개 · 이슈 링크 · docs 링크" 요약만 단다.

**GitHub (`/issue`, `/pr`)**: `github-manager`가 `gh` CLI로 처리한다.
- 세부 요구사항 1개 = 이슈 1개, 상위 요구사항 = 부모 이슈. PR 본문에 `Closes #번호`.
- 이슈·PR은 **초안을 보여 주고 승인받은 뒤에만** 올린다. 머지·이슈 닫기·삭제는 사람이 한다.
- 템플릿: `.github/ISSUE_TEMPLATE/requirement.md`, `.github/pull_request_template.md`.

### TDD
`/tdd <세부 FR-ID>`. 서버 로직(수집·정제·upsert, 검색 필터, 맞춤 매칭, 마감일 계산)은 TDD로 개발한다.

| 단계 | 에이전트 (`.claude/agents/`) | 하는 일 |
|---|---|---|
| 세분화 | `requirements-analyst` | FR 하나 → 세부 요구사항·수용 기준 초안, 점검 (`/req`) |
| 0. 케이스 표 | (지휘자 직접) | 수용 기준 → 테스트 케이스 표 (✋ 사용자 승인) |
| 1. Red | `test-writer` | 실패하는 테스트만 작성 (✋ 승인 → 테스트+빈 껍데기 커밋) |
| 2. Green | `implementer` | 통과시키는 최소 구현. 테스트 수정 금지 |
| 3. 리뷰 | `reviewer` | Red 이후 테스트 변조 검사 + 요구사항·규칙 판정 + 리팩터링 제안 |
| (선택) Refactor | `refactorer` | 사용자가 리뷰 제안을 적용하기로 했을 때만. 동작 유지 |
| GitHub | `github-manager` | 이슈 생성 (`/issue`, `/fix`), 브랜치 푸시·PR 생성 (`/pr`) |
| 버그 조사 | `bug-investigator` | 원인 조사, 재현 테스트·수정 방향 제안 (`/fix`). 코드 수정 금지 |

- **테스트를 통과시키려고 테스트를 수정·삭제·skip하지 않는다.** 틀렸으면 멈추고 사람에게 묻는다.
- 외부 API(조달청)는 테스트에서 실제로 부르지 않고 `docs/samples/` 실제 응답 샘플을 쓴다.
- 현재 시각에 의존하는 로직은 시계를 주입받아 고정 시각(KST)으로 테스트한다.
- 화면(프론트)은 TDD 대신 컴포넌트·API 연동 단위 테스트를 가볍게 둔다.
- 다음 단계: ① Red 이후 테스트 변경 차단 훅 ② 파일 수정 후 테스트·린트 자동 실행 훅.
  (main·develop push 차단 훅은 `.claude/hooks/guard-push.sh`로 완료)

테스트 위치·실행 명령 (프로젝트 셋업 후 채운다. 도구: 백 JUnit 5·AssertJ·Mockito, 프론트 Vitest):
- 테스트 경로: (확정 후, 예: `backend/src/test/**`, `frontend/**/*.test.*`)
- 실행 명령: (확정 후, 예: `./gradlew test`, `npm test`)

## 코드 규칙

이 파일이 원본이다. 스택·구조는 2026-11-24 결정 (대안·이유는 노션 「회의록·의사결정」).
- 백엔드: Spring Boot (JDK 17) + MyBatis + MySQL + Spring Security(JWT). API 문서는 Swagger.
- 프론트: Vue 3 + Vue Router + Pinia + Axios. 레포는 모노레포 `backend/` · `frontend/`.
- 백엔드 패키지: 도메인별(`bid/`, `user/`, `match/` …) 안에 controller·service·mapper.
  공통(응답·예외·설정·조달청 Client)은 `global/`.
- 계층: Controller → Service → Mapper. 외부 API(조달청) 호출은 별도 Client로 분리한다.
- 공통 응답 형식 `{ success, data, error }`.
- API 날짜·시간: ISO 8601 + 시간대 (`2026-11-24T09:00:00+09:00`). 날짜만이면 `2026-11-24`.
- 인증 토큰: Access는 프론트 메모리(Pinia), Refresh는 HttpOnly 쿠키 (JWT 필수 여부 확인 대기).
- 금액은 정수(원 단위). 계산 로직에는 단위 테스트 필수.
- 실시간이 아닌 데이터는 기준 시각을 함께 내려준다. 시간은 KST 기준.
- 수집은 upsert, 실패 재시도, 수집 로그 기록.
- 포맷·린트: 백 Spotless, 프론트 Prettier + ESLint, 공통 `.editorconfig` (셋업 때 추가).
- CI: GitHub Actions로 PR마다 백 테스트 + 프론트 빌드·린트 (셋업 때 추가).
- 새 라이브러리 추가는 먼저 묻는다 (「의사결정 규칙」 형식).

## Git 규칙

- 관리(이슈·PR·리뷰)는 GitHub https://github.com/SarahBang0/ssafy_project (원격 `origin`).
  **최종 제출만 SSAFY GitLab.** 제출 시점에 원격을 따로 추가해 push한다.
- **커밋·브랜치·이슈·PR·라벨·기록 위치 규칙은 `docs/conventions.md`가 원본이다.** 만들기 전에 따른다.
- 요약: 커밋 `타입: 내용 (ID)` (feat/fix/test/refactor는 ID 필수) · 이슈·PR 제목 `[FR-MATCH-01.1] …`
- 브랜치: `feature/<이슈>-fr-match-01-1`, `fix/<이슈>-설명`. `develop`에서 만들고 PR도 `develop`으로.
- main·develop에 직접 커밋·push하지 않는다. 차수 끝 릴리스만 `develop → main`.
  머지는 PR 리뷰 후 사람이 merge commit으로 한다.
- 커밋 메시지는 `.githooks/commit-msg`가 검사한다. 막히면 고쳐서 다시 커밋한다. `--no-verify` 금지.
- **push는 절대 혼자 하지 않는다.** 브랜치·커밋 목록을 보여 주고 명시적 승인을 받은 뒤에만 한다.
  승인은 그 push 한 번에만 해당한다. 모든 `git push`는 확인 창이 뜬다(`.claude/settings.json`).
- main·develop 대상 push, 강제 push, main/develop 브랜치에서의 push는 `guard-push.sh` 훅이 막는다.
  막히면 우회하지 말고 작업 브랜치로 옮긴다.

## 프로젝트 기준 (요약, 원본은 「지침·컨텍스트」)

- 핵심 데이터는 공공데이터 API, 크롤링 금지. API 사실은 실제 응답으로 확인하고, 전에는 "(확인 필요)" 표시.
- 실시간이 아닌 데이터는 화면에 기준일 표시.
- AI 기능: 계산은 서버, AI는 설명·요약·추천만.
- 범위는 작게, 깊이는 깊게. 비밀키(API 키 등)는 커밋하지 않는다.

## 아직 정해지지 않은 것

- 셋업 후 확정: 빌드 도구(Gradle/Maven), backend/frontend별 `CLAUDE.md`, 테스트 실행 명령, 자동 훅.
- 하네스는 첫 FR 하나를 `/req` → `/pr`까지 시범 운행한 뒤, 막힌 단계를 근거로 줄인다 (2026-11-24).
