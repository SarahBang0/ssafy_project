# 공공입찰 알리미

나라장터(조달청) 공공데이터로 입찰 공고를 모아, 회사가 저장한 조건에 맞는 공고만 보여 주는 웹 서비스.
SSAFY 관통 프로젝트 · 방지은(백엔드) · 김예진(프론트엔드)

- 기능·범위 `docs/features.md` · 결정 `docs/decisions/` · 규칙 `CLAUDE.md`, `docs/conventions.md`
- 노션 「관통 프로젝트 팀 공유 페이지」는 2026-11-24부터 읽기 전용 보관함이다 (D-01)
- 관리는 이 GitHub 레포, 최종 제출은 SSAFY GitLab

> 기술 스택(Spring Boot + MyBatis + MySQL / Vue 3)은 정해졌고, 아직 코드는 없이 Claude Code 하네스(개발 규칙·자동화)만 있다.

## 처음 클론했다면

```bash
git switch develop                        # 작업 기준 브랜치 (기본 브랜치)
git config user.name "<GitHub 아이디>"     # 커밋 작성자 (이 레포에만)
git config user.email "<GitHub 이메일>"
git config core.hooksPath .githooks       # 커밋 메시지 형식 자동 검사
git config commit.template .gitmessage    # 커밋 양식 안내
winget install --id GitHub.cli -e         # GitHub CLI 설치 (Windows). 설치 후 새 터미널에서 아래 실행
brew install gh                           # GitHub CLI 설치 (Mac)
gh auth login -h github.com -p https -w && gh auth setup-git   # 로그인 (/issue, /pr 용)
```
레포 루트에 `.env`를 만들고 `DATA_GO_KR_SERVICE_KEY=<본인 Decoding 키>` 한 줄을 넣는다 (커밋되지 않음).
그다음 레포 루트에서 `claude`를 실행한다. 처음 실행할 때 폴더 신뢰 확인에 동의해야 훅이 켜진다.

- **노션 연결은 필요 없다.** Claude와 스킬은 레포 `docs/`만 읽고 쓴다 (노션 내용은 2026-11-24에 옮김).

- **Windows**: 훅(`.githooks/`, `.claude/hooks/`)은 `sh` 스크립트라 **Git for Windows(Git Bash)**가 설치돼 있어야 한다. Claude Code도 Git Bash가 있으면 훅을 Git Bash로 실행한다.
- **하네스가 바뀐 PR을 받은 뒤에는 Claude Code를 다시 켠다.** 훅 설정(`.claude/settings.json`)은 시작할 때 읽는다.

## 작업 범위 (요약)

**지금 작업은 브랜치 이름이 정한다.** `feature/12-fr-data-04-1`이면 FR-DATA-04.1 하나만 한다. 작업 중에 다른 버그·개선·기능이 보이면 고치지 않고 `docs/backlog.md`의 내 절에 한 줄 적는다. 다른 ID로 커밋하면 커밋 훅이 막는다. 전체 규칙: `CLAUDE.md` 「작업 범위 규칙」

## 파일별 역할

### 규칙 (사람과 Claude가 함께 따르는 것)
| 파일 | 역할 |
|---|---|
| `CLAUDE.md` | Claude가 매번 자동으로 읽는 프로젝트 규칙. 작업 방식, 의사결정 규칙(대안 3개 + 추천), 워크플로, 코드·Git 규칙, 문서 지도 |
| `backend/CLAUDE.md` · `frontend/CLAUDE.md` | 스택별 규칙 (구조·코드·테스트). 그 폴더를 작업할 때 루트 규칙과 함께 읽힌다 |
| `docs/project-guide.md` | 프로젝트 기준 (강사님 조건·데이터·설계 원칙). 노션 「지침·컨텍스트」에서 옮김 |
| `docs/features.md` · `docs/decisions/` | 기능·차수·일정의 원본 · 결정 기록 (결정 파일 `D-xx.md`, 같은 주제는 파일 하나 D-25, 파일 이름이 목록 D-43) |
| `docs/api-notes.md` | 조달청 API 호출 정보·실측 결과·필드 매핑. 노션 「API 확인 기록」에서 옮김 |
| `docs/conventions.md` | 커밋·브랜치·이슈·PR·라벨·기록 위치 규칙의 원본 |
| `docs/requirements/<영역>.md` | 영역별 세부 요구사항과 수용 기준 (`/req`가 만든다. 예: `DATA.md`) |
| `docs/samples/` | 조달청 API 실제 응답 샘플. 에이전트는 API 필드를 여기서만 확인한다 (`/sample-api`가 만든다. 아직 없음) |
| `docs/backlog.md` | 작업 중 발견했지만 지금 작업 범위가 아니라 손대지 않은 것 (버그·개선·기능). 한 파일 안에서 사람별 절 맨 아래에 줄을 추가만 하고 (D-43), 팀이 보고 FR·버그 이슈로 올리거나 버린다 |
| `docs/log/` | 구현 기록: `work-log.md`(작업자마다 하루 한 행, 그날 마지막 `/pr`) · `harness-changelog.md`(하네스 변경 이유, 하네스는 두 사람 다 고치고 상대가 리뷰, D-60) · `troubleshooting.md`(`/troubleshoot`). 행 추가만 한다 |

### 스킬: `/이름`으로 실행하는 작업 순서 (`.claude/commands/`)
| 파일 | 입력 | 하는 일 |
|---|---|---|
| `req.md` | `/req FR-MATCH-01` | 팀이 정한 요구사항 하나를 대화하며 세부 요구사항으로 쪼개고 수용 기준 확정 |
| `issue.md` | `/issue FR-MATCH-01` | 세부 요구사항을 GitHub 이슈로 생성 |
| `tdd.md` | `/tdd FR-MATCH-01.1 [--fast]` | 테스트 케이스 표 → 실패 테스트 → 구현 → 리뷰 (`--fast`: 케이스 표만 승인) |
| `ui.md` | `/ui FR-BID-02.3` | 화면 체크리스트 → 구현 → 컴포넌트 테스트 → 리뷰 (프론트) |
| `pr.md` | `/pr FR-MATCH-01.1` | 테스트 재확인 → (오늘 마지막 PR이면) 작업 로그 → (승인 후) push → PR |
| `fix.md` | `/fix 증상` | 버그 원인 조사 → 재현 테스트 → 수정 → 리뷰 |
| `sample-api.md` | `/sample-api 설명` | 조달청 API를 호출해 응답 샘플 저장 |
| `troubleshoot.md` | `/troubleshoot` | 해결한 문제를 `docs/log/troubleshooting.md`에 정리 |
| `now.md` | `/now [이름]` | 오늘·이번 주 할 일, 기한 지남, 결정 대기, PR 상태 + 다음 행동 |
| `decide.md` | `/decide [주제]` | 결정 대기를 4개씩 대안표로 묻고 `docs/decisions/`에 기록 |
| `doctor.md` | `/doctor` | 이 PC 개발 환경 점검 (git·훅·gh·.env·브랜치) |

### 에이전트: 스킬 안에서 한 가지 일만 하는 별도 Claude (`.claude/agents/`)
| 파일 | 하는 일 | 못 하는 것 |
|---|---|---|
| `requirements-analyst.md` | 요구사항 하나를 TDD 크기로 쪼개고 질문 찾기 | 요구사항 새로 만들기 |
| `test-writer.md` | 실패하는 테스트만 작성 | 기능 코드 작성, 케이스 표 밖·다른 ID 테스트 작성 |
| `implementer.md` | 테스트를 통과하는 최소 구현 | 테스트 수정, 범위 밖 수정·확장 설계 (발견하면 보고만) |
| `reviewer.md` | 변경분만 보고 채점, 테스트 변조 검사, 범위 밖 변경 검사 | 코드 수정 |
| `refactorer.md` | (선택) 리뷰어 제안을 적용하기로 했을 때만 구조 정리 | 동작·테스트 변경 |
| `bug-investigator.md` | 버그 원인 조사 | 코드 수정, 추측으로 단정 |
| `github-manager.md` | 이슈·PR 초안 → 승인된 것만 올리기 | 머지, 이슈 닫기, 승인 없는 push |

### 자동 장치
| 파일 | 역할 |
|---|---|
| `.claude/settings.json` | Claude 권한: `.env` 읽기 차단, 모든 push에 확인 창, 아래 push 차단 훅 연결 |
| `.claude/hooks/guard-push.sh` | main·develop 대상 push, 강제·삭제 push, main/develop 브랜치에서의 push를 막는다 (패턴 차단이 못 잡는 `git push -u origin main`, `HEAD:main`, 인자 없는 `git push`까지) |
| `.claude/hooks/task-reminder.sh` | 메시지마다 브랜치 이름에서 지금 작업 ID를 읽어 Claude에게 범위를 알려 준다 (`feature/12-fr-data-04-1` → FR-DATA-04.1) |
| `.claude/hooks/personal.sh` | 세션 시작 때 `git config user.name`이 첫 줄 이름 목록에 있는 `.claude/people/<GitHub ID>.md`만 Claude에게 넣는다 (개인 취향, D-17) |
| `.github/workflows/ci.yml` | CI: PR마다 GitHub의 깨끗한 컴퓨터에서 백(테스트·포맷)과 프론트(린트·포맷 검사·테스트·빌드)를 돌려 PR에 ✅/❌를 붙인다 |
| `.editorconfig` | Mac·Windows 에디터의 줄바꿈·들여쓰기를 맞춘다 |
| `.githooks/commit-msg` | 커밋 메시지가 `타입: 내용 (ID)` 형식이 아니거나, `feature/`·`fix/` 브랜치에서 커밋 ID가 브랜치의 작업 ID와 다르면 커밋을 막는다 |
| `.gitmessage` | `git commit` 할 때 보이는 커밋 양식 안내 |
| `.gitignore` | `.env`, 개인 설정 파일이 커밋되지 않게 한다 |
| `.gitattributes` | 줄바꿈을 LF로 통일해 OS가 달라도 diff가 깨지지 않게 한다. 기록 파일(`docs/backlog.md`·`docs/log/`·결정 목록)은 로컬 머지에서 양쪽 줄을 모두 남긴다 (union merge). GitHub 머지 판정은 이 설정을 무시한다 (D-43) |
| `.github/ISSUE_TEMPLATE/`, `.github/pull_request_template.md` | 이슈(요구사항·버그)와 PR 양식 |
| `scripts/fetch-api-sample.ps1` | `/sample-api`가 쓰는 API 호출 스크립트. 키는 `.env`에서 읽고 화면·파일에는 가린다 |

## 하네스 상태

| 단계 | 내용 | 상태 |
|---|---|---|
| 1. 스택과 무관한 뼈대 | 위 파일 전부 | 완료 |
| 1-1. 점검·정비 (2026-11-06) | 노션 링크 수정, push 차단 훅, 커밋 훅 버그 2개(Mac에서 꺼짐, 한글 길이), 영역 라벨 제거, 작업 범위 장치(규칙·backlog·작업 알림·커밋 ID 검사·리뷰 범위 검사) | 완료 (PR #2) |
| 2. 스택 확정 후 | 테스트 실행 명령, 테스트·린트 자동 실행 훅, Red 이후 테스트 변경 차단 훅, backend/frontend `CLAUDE.md` | 대기 |
| 3. 실제 사용 검증 | 첫 기능 하나를 `/req` → `/pr`까지 실행하고, 막힌 곳을 하네스에 반영 | 대기 |

- 재검토 예정: `refactorer.md`, `.gitmessage`는 첫 기능 3개를 만든 뒤 실제로 쓰였는지 보고 유지·삭제를 정한다 (2026-10-20 결정).
- 2026-11-24 결정: PR은 `develop` 대상, merge commit으로 머지. 하네스는 첫 FR 시범 운행 후 줄인다.
