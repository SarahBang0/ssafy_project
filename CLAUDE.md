# 관통 프로젝트: 공공입찰 알리미

SSAFY 관통 프로젝트(2인 팀: 방지은 백엔드, 김예진 프론트엔드).
나라장터(조달청) 공공데이터 API로 입찰 공고를 모아 회사 조건에 맞는 공고만 보여 주는 웹 서비스.

- 이 폴더(`C:\ssafy_project`)에서 **구현**한다.
- **기록·결정·문서**는 노션 "관통 프로젝트 팀 공유 페이지"에 남긴다.

## 노션 연결

| 용도 | 페이지 |
|---|---|
| 🏠 메인 (팀 공유 페이지) | https://app.notion.com/p/3fe8db061a0581998b71f9936c8d0f53 |
| 🗃️ 전체 문서 DB "관통 PJT 문서" | https://app.notion.com/p/64f2eb265c47446f830ee92e739dc831 (data source `collection://65f820c4-f5cc-475d-ab41-bd8b09889ba8`) |
| 📌 지침·컨텍스트 (프로젝트 기준) | https://app.notion.com/p/3fe8db061a0581bc8f07df0c5e152a0c |
| 🤖 바이브 코딩·하네스 | https://app.notion.com/p/3fe8db061a05814e80e6f54925c2b03f |
| ㄴ 하네스 설계 | https://app.notion.com/p/3fe8db061a05817e9bd9d2900c8f8aed |
| ㄴ 작업 워크플로·프롬프트 템플릿 | https://app.notion.com/p/3fe8db061a0581d19217ca7fc6dba908 |
| ㄴ 🧪 에이전트 개발 워크플로 가이드 (팀원용) | https://app.notion.com/p/3ff8db061a0581888bb3d993640b8d63 |
| ㄴ AI 작업 로그 | https://app.notion.com/p/3fe8db061a05818bad46d758b9687914 |
| 📋 기획·요구사항 (FR 표 원본) | https://app.notion.com/p/3fe8db061a05815495dcc1626238cf29 |
| 📄 기획서(MVP) | https://app.notion.com/p/3fe8db061a0581c48217f67e1126a8e3 |
| 🔑 API 확인 기록 | https://app.notion.com/p/3fe8db061a058107a028d003f2ead2b5 |
| ⑤ 개발 단계 문서 (트러블슈팅 기록) | https://app.notion.com/p/3fe8db061a058190a312e45c9a17afbb |

문서 DB 속성: `문서`(제목), `유형`(단계 문서/가이드/기록), `단계`(0. 기준 ~ 7. 발표, 공통), `상태`(진행 전/진행 중/작성 필요/완료), `순서`, `설명`.

## 작업 방식

1. **작업 전**: 관련 노션 문서(기획서, 요구사항, ERD, API 명세)를 먼저 읽고 그 기준대로 구현한다. 레포 `docs/`에 옮겨진 문서가 있으면 그것을 우선한다.
2. **구현**: 요구사항 ID 하나 단위로 작게 작업한다. 이 폴더에서 코드를 작성·실행한다.
3. **작업 후 노션 기록** (사용자가 끄라고 하지 않는 한 기본으로 한다):
   - 의미 있는 작업 단위가 끝나면 **AI 작업 로그**에 날짜 · 요구사항 ID · 한 일 · 결과를 추가한다.
   - 결정된 사항(기술 스택, 구조, 규칙 변경)은 해당 단계 문서에 반영한다.
   - 버그·막힌 지점을 해결하면 **개발 단계 문서**에 트러블슈팅(문제 → 원인 → 해결)으로 남긴다.
   - 새 문서는 "관통 PJT 문서" DB에 `유형`·`단계`·`상태`를 채워서 만든다.
4. 노션은 팀 공유 공간이다. **기존 내용(특히 팀원이 쓴 내용)은 지우거나 덮어쓰지 말고 추가**한다. 구조를 바꾸거나 삭제가 필요하면 먼저 물어본다.

## 의사결정 규칙 (필수, 예외 없음)

사용자나 팀이 결정해야 하는 순간에는 **무조건** 아래 형식으로 제안하고, 선택을 받은 뒤에 진행한다.
대상: 기술 스택·라이브러리, 설계·구조, 요구사항 해석·경계값, 범위 조정, 버그 해결 방법, 작업 순서 등 결정이 필요한 모든 것.

1. **대안을 최소 3개** 제시한다. 현실적인 대안이 부족하면 "현 상태 유지 / 나중으로 미루기"도 대안으로 넣고 그렇다고 밝힌다.
2. **각 대안의 장점과 단점**을 쓴다.
3. **추천안과 그 이유**를 쓴다. 이유는 이 프로젝트 기준으로 쓴다: MVP 범위, 2인 팀·일정, 테스트 용이성, 포트폴리오에서 설명할 가치, 공공데이터 원칙.

```
### 결정: (무엇을 정해야 하는지 한 줄)
| 대안 | 장점 | 단점 |
|---|---|---|
| A. ... | ... | ... |
| B. ... | ... | ... |
| C. ... | ... | ... |
**추천: A** — 이유
```

- AskUserQuestion으로 물을 때도 선택지를 3개 이상 두고, 각 선택지 설명에 장단점을 넣고, 추천안을 첫 번째에 "(추천)"으로 표시한다.
- 서브에이전트도 결정이 필요한 지점을 만나면 스스로 정하지 않고, 이 형식으로 대안을 정리해 지휘자에게 돌려준다.
- 사용자가 선택한 결정 중 오래 영향을 주는 것(기술 스택, 구조, 규칙)은 노션 해당 문서나 `docs/decisions.md`에 대안·선택·이유를 함께 기록한다.

## 요구사항 정리 → TDD (에이전트 역할 분담)

전체 흐름:
```
기능: (팀) 큰 틀·기능 결정 → /req FR-ID (세분화) → /issue FR-ID (GitHub 이슈) → /tdd FR-ID.n (구현) → /pr FR-ID.n (PR)
버그: /fix 증상 또는 #이슈 (원인 조사 → 재현 테스트 → 수정 → 리뷰) → /pr BUG-n
보조: /sample-api (조달청 API 응답 샘플 저장) · /troubleshoot (트러블슈팅 노션 기록)
```

| 스킬 (`.claude/commands/`) | 하는 일 | 부르는 에이전트 |
|---|---|---|
| `/req` | 팀이 정한 FR 하나 → 세부 요구사항·수용 기준 | requirements-analyst |
| `/issue` | 세부 요구사항 → GitHub 이슈 | github-manager |
| `/tdd` | 세부 요구사항 하나를 TDD로 구현 | spec-planner, test-writer, implementer, refactorer, reviewer |
| `/pr` | 브랜치 푸시 + PR | reviewer(필요 시), github-manager |
| `/fix` | 버그 원인 조사 → 재현 테스트 → 수정 → 리뷰 | bug-investigator, test-writer, implementer, reviewer, github-manager |
| `/sample-api` | 조달청 API 호출 → `docs/samples/` 저장 (`scripts/fetch-api-sample.ps1`) | - |
| `/troubleshoot` | 해결한 문제를 노션 「개발」 트러블슈팅 기록에 추가 | - |

- 조달청 API 키는 레포 루트 `.env`의 `DATA_GO_KR_SERVICE_KEY`(Decoding 키). Claude는 `.env`를 읽지 않고, 키는 `scripts/fetch-api-sample.ps1`만 쓴다. `.env` 형식: `DATA_GO_KR_SERVICE_KEY=<본인 Decoding 키>` 한 줄.
- 버그 ID는 `BUG-<이슈번호>`. 브랜치 `fix/<이슈번호>-<설명>`, Red 커밋 `test: 버그 재현 테스트 (BUG-n)`.

**요구사항 결정은 사람(팀)이 한다.** Claude는 요구사항을 새로 만들지 않는다.
- 상위 요구사항(`FR-영역-번호`, 우선순위·차수·담당)은 팀이 노션 「기획·요구사항」(https://app.notion.com/p/3fe8db061a05815495dcc1626238cf29)에 정한다.
- `/req <FR-ID>`: 그 요구사항 하나를 사용자와 대화하며 세부 요구사항(`FR-MATCH-01.1`, `.2` …)으로 쪼개고 수용 기준을 확정한다. 세부 하나 = TDD 한 사이클.
- 수용 기준은 테스트로 옮길 수 있게 쓴다. 정해지지 않은 것은 스스로 정하지 않고 질문한다.
- 원본은 노션, 사본은 `docs/requirements.md`.

**GitHub (`/issue`, `/pr`)**: `github-manager`가 `gh` CLI로 처리한다.
- 세부 요구사항 1개 = 이슈 1개, 상위 요구사항 = 부모 이슈. 브랜치 `feature/<이슈번호>-fr-match-01-1`, PR 본문에 `Closes #번호`.
- 이슈·PR은 **초안을 보여 주고 승인받은 뒤에만** 올린다. 머지·이슈 닫기·삭제는 하지 않는다 (사람이 한다).
- 템플릿: `.github/ISSUE_TEMPLATE/requirement.md`, `.github/pull_request_template.md`.

### TDD
`/tdd <세부 FR-ID>` (예: `/tdd FR-MATCH-01.1`). 서버 로직(수집·정제·upsert, 검색 필터, 맞춤 매칭, 마감일 계산)은 TDD로 개발한다.

| 단계 | 에이전트 (`.claude/agents/`) | 하는 일 |
|---|---|---|
| 세분화 | `requirements-analyst` | 팀이 정한 FR 하나 → 세부 요구사항·수용 기준 초안, 점검 (`/req`) |
| 0. 계획 | `spec-planner` | 완료 기준 + 테스트 케이스 목록 (✋ 사용자 승인) |
| 1. Red | `test-writer` | 실패하는 테스트만 작성 (✋ 사용자 승인 → 테스트만 커밋) |
| 2. Green | `implementer` | 통과시키는 최소 구현. 테스트 수정 금지 |
| 3. Refactor | `refactorer` | 동작 유지한 채 구조 개선 |
| 4. 리뷰 | `reviewer` | Red 커밋 이후 테스트 변조 검사 + 요구사항·규칙 판정 |
| GitHub | `github-manager` | 이슈 생성 (`/issue`, `/fix`), 브랜치 푸시·PR 생성 (`/pr`) |
| 버그 조사 | `bug-investigator` | 버그 원인 조사, 재현 테스트·수정 방향 제안 (`/fix`). 코드 수정 금지 |

- **테스트를 통과시키려고 테스트를 수정·삭제·skip하지 않는다.** 테스트가 틀렸으면 멈추고 사람에게 묻는다.
- 외부 API(조달청)는 테스트에서 실제 호출하지 않고 `docs/samples/` 실제 응답 샘플을 쓴다.
- 현재 시각에 의존하는 로직은 시계를 주입받아 고정 시각으로 테스트한다 (KST 기준).
- 화면(프론트)은 TDD 대신 컴포넌트·API 연동 단위 테스트를 가볍게 둔다.

테스트 위치·실행 명령 (기술 스택 확정 후 채운다):
- 백엔드 테스트 경로: (확정 후, 예: `backend/src/test/**`)
- 프론트 테스트 경로: (확정 후, 예: `frontend/**/*.test.*`)
- 실행 명령: (확정 후, 예: `./gradlew test`, `npm test`)

## 코드 규칙 (안, 기술 스택 확정 시 확정)

원본: 노션 「하네스 설계」의 루트 CLAUDE.md 템플릿. 스택이 정해지면 구체화하고 "(안)"을 뗀다.
- 계층: Controller → Service → Repository. 외부 API(조달청) 호출은 별도 Client로 분리한다.
- 공통 응답 형식 `{ success, data, error }`.
- 금액은 정수(원 단위). 계산 로직에는 단위 테스트 필수.
- 실시간이 아닌 데이터는 기준 시각을 함께 내려준다. 시간은 KST 기준.
- 수집은 upsert, 실패 재시도, 수집 로그 기록.
- 새 라이브러리 추가는 먼저 물어본다 (「의사결정 규칙」 형식으로).

## Git 규칙

- **레포**: 관리(이슈·PR·리뷰)는 GitHub https://github.com/SarahBang0/ssafy_project (원격 `origin`), **최종 제출만 SSAFY GitLab**에 올린다. GitLab은 제출 시점에 원격을 따로 추가해 push한다 (이슈·PR 이력은 GitHub에 남는다).

- 브랜치: `feature/<이슈번호>-<세부 ID 소문자, 점은 하이픈>` (예: `feature/12-fr-match-01-1`), 버그는 `fix/<이슈번호>-<설명>`.
- 커밋: `타입: 내용 (FR-ID 또는 BUG-n)` · 타입은 feat, fix, refactor, docs, test, chore. Red 단계 커밋은 `test: 실패 테스트 작성 (FR-ID)` / `test: 버그 재현 테스트 (BUG-n)`.
- main/develop에 직접 커밋·푸시하지 않는다. 머지는 PR 리뷰 후 사람이 한다.

## 프로젝트 기준 (요약, 원본은 「지침·컨텍스트」)

- 핵심 데이터는 공공데이터 API. 크롤링 금지. API 사실은 실제 응답·출처로 확인하고, 확인 전에는 "(확인 필요)"로 표시.
- 실시간이 아닌 데이터는 화면에 기준일 표시.
- AI 기능: 계산은 서버, AI는 설명·요약·추천만.
- 범위는 작게, 깊이는 깊게. 비밀키(API 키 등)는 커밋하지 않는다.

## 아직 정해지지 않은 것

기술 스택, 레포 구조, backend/frontend별 `CLAUDE.md`, 테스트 위치·실행 명령, 포맷터·린트 훅, 기본 브랜치 전략(develop 사용 여부)은 「하네스 설계」 단계에서 확정 후 이 파일을 갱신한다.
