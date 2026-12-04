# 관통 프로젝트: 입찰떡

SSAFY 관통 프로젝트 (2인 팀: 방지은 백엔드, 김예진 프론트엔드).
나라장터(조달청) 공공데이터 API로 입찰 공고를 모아, 회사 조건에 맞는 공고만 보여 주는 웹 서비스.
- 구현·기록·결정·문서는 모두 이 레포에 둔다. 노션은 2026-11-24부터 쓰지 않는다 (D-01).

## 문서 지도 (작업 근거는 레포 md만 본다)

| 무엇 | 파일 |
|---|---|
| 프로젝트 기준 (강사님 조건·데이터·설계 원칙) | `docs/project-guide.md` |
| 기능·차수·우선순위·일정 (상위 FR 원본) | `docs/features.md` |
| 세부 요구사항·수용 기준 | `docs/requirements/<영역>.md` (예: `FR-DATA-01` → `DATA.md`) |
| 세부별 TDD 기록 (빈틈 질문·케이스 표·결과) | `docs/tdd/<상위 FR>/<세부 ID>.md` (D-46) |
| 결정 (대안·선택·이유) · 회의록 | `docs/decisions/` (결정 파일, 같은 주제는 묶음 D-25, 파일 이름이 목록 D-43) · 회의록 `docs/meetings/YYYY-MM-DD-주제.md` |
| 조달청 API 호출 정보·실측 결과·필드 | `docs/api-notes.md` · 응답 샘플 `docs/samples/` |
| 커밋·브랜치·이슈·PR·기록 위치 규칙 | `docs/conventions.md` |
| 제출 산출물 (WBS·ERD·화면 설계·API 명세 등) | `docs/산출물/` (화면 `06`, API `07`, 목록 `README.md`) |
| 로컬 실행·초기 적재 리허설 절차 (MySQL·환경변수·오류별 해결) · 배포 절차 (서버 만들기·다시 올리기·끄기) | `docs/runbook/로컬-실행-초기-적재.md` · `docs/runbook/배포.md` |

- **노션은 보지 않는다.** 필요한 내용은 위 파일로 옮겼다 (D-01). 노션에 쓰지도 않는다.
- 화면 설계·API 명세는 `docs/산출물/` 06·07이다 (D-23). 화면·API 응답 모양이 비어 있으면
  추측하지 않고 **사람에게 받는다** (노션 보관함: https://app.notion.com/p/3fe8db061a0581998b71f9936c8d0f53).
- 노션을 보라는 지시가 남아 있으면 따르지 말고 `docs/backlog.md`의 내 절에 적는다.

## 작업 방식

1. **작업 전**: 「문서 지도」에서 관련 파일을 먼저 읽는다. 문서에 없는 사실은 추측하지 않고 묻는다.
2. **구현**: 요구사항 ID 하나 단위로 작게 작업한다.
3. **작업 후 기록** (끄라고 하지 않는 한 기본). 모두 레포에 남긴다:
   - 작업 로그 `docs/log/work-log.md`: 작업자마다 하루 한 행. `/pr`이 그날 마지막 PR에 넣는다.
   - 하네스 변경 이유 `docs/log/harness-changelog.md` (하네스는 두 사람 다 고치고 상대가 리뷰, D-60) · 트러블슈팅 `docs/log/troubleshooting.md`.
   - 결정(범위·스택·구조·규칙) `docs/decisions/` · 기능·차수·일정 `docs/features.md`.
   - 진행 상태는 GitHub 이슈·PR. WBS 상태 칸은 `/pr`이 같은 PR에서 고친다 (진행 중·완료만, 진행률은 `/now`가 이슈로 계산, D-29·D-59). 범위 밖 발견은 `docs/backlog.md`의 내 절 (D-43).
4. 기록 파일(`docs/log/`·`backlog.md`·`docs/decisions/`)은 **추가만** 한다. 기존 기록(표의 행·결정 항목)은 고치지 않는다.
5. **규칙·하네스의 원본은 레포**(`CLAUDE.md`, `docs/conventions.md`, `.claude/`)다.
   무엇을 어디에 기록하는지는 `docs/conventions.md` 8장.
   개인 취향(답변 형식 등)은 팀 규칙에 넣지 않고 `.claude/people/<GitHub ID>.md`에 둔다.
   세션 시작 훅이 git user.name으로 자기 파일만 넣어 준다. 첫 줄은 `<!-- names: PC별 git 이름들 -->` (D-17).
6. **지침 파일은 각각 200줄 이하**로 유지한다.
   대상: `CLAUDE.md`(하위 포함), `docs/conventions.md`, `.claude/agents/*.md`, `.claude/commands/*.md`.
   200줄을 넘을 것 같으면 덧붙이지 말고, 줄이거나 나누는 방법을 「의사결정 규칙」으로 묻는다.

## 작업 범위 규칙 (필수, 예외 없음)

**지금 작업은 브랜치 이름이 정한다.** 메시지마다 훅이 현재 작업을 알려 준다.
- `feature/12-fr-data-04-1` → `FR-DATA-04.1` 하나. 범위는 `docs/requirements/<영역>.md`의 그 수용 기준까지.
- `fix/23-…` → `BUG-23` 하나.

1. **한 번에 ID 하나만.** 다른 ID의 코드·테스트·설정은 열어 보기만 하고 고치지 않는다.
2. **범위 밖을 발견하면 멈춘다.** 버그·리팩터링 거리·더 좋은 설계·다음 기능도 고치지 않는다.
   `docs/backlog.md`의 내 절 맨 아래에 한 줄 적고 (D-43), 사용자에게 한 줄로 보고한 뒤 원래 작업으로 돌아간다.
3. **확장 설계 금지.** 수용 기준에 없는 일반화·미래 대비 구조·추가 옵션·새 라이브러리를 넣지 않는다.
   "나중에 필요할 것 같다"는 backlog로 보낸다.
4. **지금 작업을 끝내기 전에 다른 작업을 시작하지 않는다.** 실패 중인 테스트·미완 리뷰부터 마친다.
   사용자가 다른 일을 시키면 지금 작업이 어느 단계에서 멈추는지 먼저 알린다.
5. **main·develop에서는 구현을 시작하지 않는다.** `/tdd`나 `/fix`로 작업 브랜치부터 만든다.
6. 범위를 바꿔야 할 것 같으면(수용 기준이 틀렸거나 부족하면) 넓히지 말고 「의사결정 규칙」으로 묻는다.

자동 장치: 커밋 ID가 브랜치 ID와 다르면 커밋 훅이 막고, 범위 밖 변경은 reviewer가 반려한다.

## 의사결정 규칙 (필수)

**오래 영향을 주는 결정**은 아래 형식으로 제안하고, 선택을 받은 뒤 진행한다 (D-19).
대상: 기술 스택·라이브러리, 설계·구조(테이블·API 모양·패키지), 요구사항 해석·경계값, 범위 조정, 팀 규칙.
그 밖의 작은 구현 선택(변수 이름, 파일 안 배치, 문구, 작업 순서 등)은 추천대로 진행하고,
보고에 "정한 것: … (다르게 하려면 말해 주세요)" 한 줄로 알린다. 애매하면 오래 가는 결정으로 본다.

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
- 오래 영향을 주는 결정(스택·구조·규칙)은 `docs/decisions/`에 파일 하나로 대안·선택·이유와 함께 기록한다.

## 요구사항 정리 → TDD (에이전트 역할 분담)

```
기능: (팀) FR 결정 → /req FR-ID → /issue FR-ID → /tdd FR-ID.n [--fast] → /pr FR-ID.n
화면: /req → /issue → /ui FR-ID.n (체크리스트 → 구현 → 컴포넌트 테스트 → 리뷰) → /pr
버그: /fix 증상 또는 #이슈 (원인 조사 → 재현 테스트 → 수정 → 리뷰) → /pr BUG-n
리뷰: /review-pr 번호 (상대 PR) · /merge-check (내 PR을 머지해도 되는지)
보조: /sample-api (조달청 API 응답 샘플 저장) · /troubleshoot (트러블슈팅 기록)
관리: /now (진행 상황·할 일·다음 행동) · /decide (결정 대기 처리) · /doctor (환경 점검)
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
| `/now` | 백·프론트 진행 표·할 일·기한 지남·결정 대기·PR 상태 요약 + 다음 행동 (읽기 전용) | - |
| `/decide` | 결정 대기를 4개씩 대안표로 묻고 기록 | - |
| `/doctor` | git·훅·gh·.env·브랜치 환경 점검 | - |
| `/review-pr` | 상대 PR 리뷰. 위험한 PR만 직접 돌리고 근거 표가 든 초안을 승인받아 올린다 (D-70·D-83) | - |
| `/merge-check` | 내 PR의 리뷰 의견별 처리, 열린 PR 시험 머지 → 충돌·결정 번호 겹침·추천 머지 순서 (읽기 전용) | - |

- 조달청 API 키: 레포 루트 `.env`의 `DATA_GO_KR_SERVICE_KEY=<본인 Decoding 키>` 한 줄.
  Claude는 `.env`를 읽지 않는다. 키는 `scripts/fetch-api-sample.ps1`만 쓴다.
- ID·커밋·브랜치 형식은 `docs/conventions.md` (예: `BUG-23`, `test: 버그 재현 테스트 (BUG-23)`).

**요구사항 결정은 사람(팀)이 한다.** Claude는 요구사항을 새로 만들지 않는다.
- 상위 FR(`FR-영역-번호`, 우선순위·차수·담당)은 팀이 `docs/features.md`에 정한다 (D-07).
- `/req <FR-ID>`: 사용자와 대화하며 세부 요구사항(`FR-MATCH-01.1` …)으로 쪼개고 수용 기준을 확정한다.
  세부 하나 = TDD 한 사이클.
- 수용 기준은 테스트로 옮길 수 있게 쓴다. 정해지지 않은 것은 스스로 정하지 않고 묻는다.
- `/req`·`/tdd`는 표를 한 번에 내밀지 않고 빈틈(경계·빈 값·시간대·형식·실패)을 질문하며 구체화한다. 정할 것은 그 자리에서 고를 선택지로 묻는다 (D-44).
- **원본은 하나씩만** 둔다:
  - 상위 FR(팀 결정)·차수·우선순위 → `docs/features.md`
  - 세부 요구사항·수용 기준 → 레포 `docs/requirements/<영역>.md` (에이전트가 읽는 곳)
  - 작업 단위·진행 상태 → GitHub 이슈 (`docs/requirements/<영역>.md`에는 이슈 번호만 적는다)
  - 결정 이유 → `docs/decisions/`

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

테스트 위치·실행 명령: `backend/CLAUDE.md`·`frontend/CLAUDE.md` 「테스트」.

## 코드 규칙

이 파일은 **공통만** 둔다. 스택별 규칙은 `backend/CLAUDE.md`, `frontend/CLAUDE.md`에 있고,
그 폴더를 작업할 때 함께 따른다. 스택·구조는 2026-11-24 결정
(그 전 대안·이유는 노션 보관함 「회의록·의사결정」).
- 스택: 백 Spring Boot (JDK 17) + MyBatis + MySQL / 프론트 Vue 3 + Pinia. 모노레포 `backend/` · `frontend/`.
- 백·프론트 약속: 응답 `{ success, data, error }` · 날짜 ISO 8601 + `+09:00` · 토큰은 Access 메모리 +
  Refresh HttpOnly 쿠키 (JWT). 바꾸려면 두 사람이 합의하고 양쪽 파일을 함께 고친다.
  백엔드는 CORS `allowCredentials`를 켜고, Refresh 쿠키의 Path·SameSite를 프론트와 맞춘다.
- 실시간이 아닌 데이터는 기준 시각을 함께 내려주고 화면에 표시한다. 시간은 KST.
- CI: `.github/workflows/ci.yml`이 PR마다 백(테스트·포맷)과 프론트(린트·포맷 검사·테스트·빌드)를 돌린다.
  ❌이면 머지하지 않는다. 공통 에디터 설정은 루트 `.editorconfig`.
- PR 알림: `.github/workflows/mm-notify.yml`이 PR 열림·리뷰·머지·상대 댓글·충돌을, `mm-re-review.yml`이 변경 요청 뒤 고친 push(다시 승인 요청)를 MM 팀 채널로 보낸다. 그 일을 한 사람의 웹훅으로 (Secret `JIEUN_`·`YEJIN_MM_WEBHOOK_URL`, 없으면 `MM_WEBHOOK_URL`, D-41·D-42). 영역 라벨은 자동이고, 리뷰 의견에 답글이 없으면 PR에 ❌가 뜬다. ❌이면 머지하지 않는다 (D-67).
- 새 라이브러리 추가는 먼저 묻는다 (「의사결정 규칙」 형식).

## Git 규칙

- 관리(이슈·PR·리뷰)는 GitHub https://github.com/SarahBang0/ssafy_project (원격 `origin`).
  **최종 제출만 SSAFY GitLab.** 제출 시점에 원격을 따로 추가해 push한다.
- **커밋·브랜치·이슈·PR·라벨·기록 위치 규칙은 `docs/conventions.md`가 원본이다.** 만들기 전에 따른다.
- 요약: 커밋 `타입: 내용 (ID)` (feat/fix/test/refactor는 ID 필수) · 이슈·PR 제목 `[FR-MATCH-01.1] …`
- 브랜치: `feature/<이슈>-fr-match-01-1`, `fix/<이슈>-설명`. `develop`에서 만들고 PR도 `develop`으로.
- main·develop에 직접 커밋·push하지 않는다. 차수 끝 릴리스와 배포한 사이트를 고칠 때만 `develop → main` PR (D-82).
  머지는 PR 리뷰 후 사람이 merge commit으로 한다.
- 커밋 메시지는 `.githooks/commit-msg`가 검사한다. 막히면 고쳐서 다시 커밋한다. `--no-verify` 금지.
- **push는 절대 혼자 하지 않는다.** 브랜치·커밋 목록을 보여 주고 명시적 승인을 받은 뒤에만 한다.
  승인은 그 push 한 번에만 해당한다. 모든 `git push`는 확인 창이 뜬다(`.claude/settings.json`).
- main·develop 대상 push, 강제 push, main/develop 브랜치에서 올릴 브랜치를 적지 않은 push는 `guard-push.sh` 훅이 막는다 (`git -C` 포함, D-40).
  막히면 우회하지 말고 작업 브랜치로 옮긴다.

## 프로젝트 기준 (요약, 전문은 `docs/project-guide.md`)

- 핵심 데이터는 공공데이터 API, 크롤링 금지. API 사실은 실제 응답으로 확인하고, 전에는 "(확인 필요)" 표시.
- 실시간이 아닌 데이터는 화면에 기준일 표시.
- AI 기능: 계산은 서버, AI는 설명·요약·추천만.
- 범위는 작게, 깊이는 깊게. 비밀키(API 키 등)는 커밋하지 않는다.

## 아직 정해지지 않은 것

- 자동 훅: Red 이후 테스트 변경 차단, 파일 수정 후 테스트·린트 자동 실행 (「TDD」 다음 단계). 셋업은 끝남 (D-18·D-20).
- 하네스는 첫 FR 하나를 `/req` → `/pr`까지 시범 운행한 뒤, 막힌 단계를 근거로 줄인다 (2026-11-24).
