# 기록 컨벤션

커밋·브랜치·이슈·PR·라벨·기록 위치 규칙의 **원본**이다. Claude와 팀원 모두 이 파일을 따른다.
바꿀 때는 이 파일을 고치는 PR을 올리고 서로 확인한다.

## 1. ID

| 종류 | 형식 | 예 | 정하는 곳 |
|---|---|---|---|
| 상위 요구사항 | `FR-영역-번호` | `FR-MATCH-01` | 팀 → `docs/features.md` |
| 세부 요구사항 | `FR-영역-번호.n` | `FR-MATCH-01.1` | `/req` → `docs/requirements/<영역>.md` |
| 비기능 요구사항 | `NFR-번호` | `NFR-02` | 팀 → `docs/features.md` |
| 버그 | `BUG-이슈번호` | `BUG-23` | `/fix` → GitHub 이슈 |

영역 코드는 `docs/features.md`의 FR 행이 원본이다 (v2 기준: `DATA` 수집 · `ADMIN` 관리 · `BID` 공고 조회 · `USER` 회원·프로필·내 조건 · `MATCH` 맞춤 · `WATCH` 찜·메모 · `PLAN` 입찰 준비 보드 · `BOARD` 게시판 · `FOLLOW` 팔로우 · `REVIEW` 기관 리뷰 · `NOTI` 알림 · `AI`).
영역은 **라벨로 만들지 않는다.** 이슈·PR 제목의 ID로 거른다 (예: GitHub 검색 `FR-WATCH in:title`). 새 영역이 생겨도 이 파일과 라벨을 고칠 필요가 없다.

## 2. 커밋 메시지

```
타입: 무엇을 했는지 (ID)
```
- 예: `feat: 제외 키워드 우선 매칭 (FR-MATCH-01.1)` · `test: 실패 테스트 작성 (FR-MATCH-01.1)` · `fix: 마감 당일 공고 누락 수정 (BUG-23)` · `docs: 세부 요구사항 정리 (FR-MATCH-01)` · `chore: 커밋 훅 추가`

| 타입 | 언제 | ID |
|---|---|---|
| `feat` | 기능 추가 | **필수** |
| `fix` | 버그 수정 | **필수** |
| `test` | 테스트만 추가·수정 (Red 커밋 포함) | **필수** |
| `refactor` | 동작 변화 없는 구조 개선 | **필수** |
| `docs` | 문서 | 선택 |
| `chore` | 설정·하네스·빌드 등 기타 | 선택 |
| `style` | 포맷만 변경 | 선택 |

- 제목은 한국어, 72자 이내, 끝에 마침표 없음. "~함/~추가/~수정"처럼 짧게.
- 본문(선택): 한 줄 띄우고 **왜** 바꿨는지. 무엇을 바꿨는지는 diff로 보인다.
- TDD 고정 형식: Red 커밋 `test: 실패 테스트 작성 (FR-…)`, 버그 재현 `test: 버그 재현 테스트 (BUG-…)`. 리뷰어가 이 형식으로 Red 커밋을 찾는다.
- Claude가 만든 커밋은 마지막 줄에 `Co-Authored-By: Claude …`를 남긴다.
- **자동 검사**: `.githooks/commit-msg`가 형식을 검사해서 틀리면 커밋을 막는다 (설정: 아래 7장).

## 3. 브랜치

| 브랜치 | 용도 |
|---|---|
| `main` | 제출·배포용. 차수가 끝날 때 `develop → main` PR로만 올리고 태그(`v1.0`, `v2.0`)를 단다. 직접 커밋·push 금지 |
| `develop` | 통합 브랜치. 작업 브랜치는 `develop`에서 만들고 PR도 `develop`으로 보낸다. 직접 커밋·push 금지 |
| `feature/<이슈번호>-<세부 ID 소문자, 점은 하이픈>` | 기능. 예: `feature/12-fr-match-01-1` |
| `fix/<이슈번호>-<짧은-설명>` | 버그. 예: `fix/23-deadline-today` |
| `chore/<짧은-설명>` | 설정·하네스. 예: `chore/commit-hook` |
| `chore/<이슈번호>-<짧은-설명>` | 이슈가 있는 chore (FR 없는 공통 코드 등). 예: `chore/100-common-layout`. 커밋은 `chore: … (#100)` (D-53) |

- 한 브랜치 = 이슈 하나 = PR 하나.
- 머지되면 GitHub 브랜치는 자동 삭제된다 (2026-11-24 설정). 로컬은 `git switch develop` → `git pull` → `git fetch --prune` → `git branch -d <브랜치>`로 정리한다.
- 브랜치 보호: GitHub 보호 규칙은 쓰지 않는다. main·develop 직접 push 금지는 팀 약속과 Claude 훅(`guard-push.sh`)으로 지킨다 (2026-11-24 결정).
- **push는 확인 후에만.** Claude는 push 전에 브랜치·커밋 목록을 보여 주고 승인을 받는다 (`git push`마다 확인 창이 뜬다).

## 4. 이슈

| 종류 | 제목 | 템플릿 | 라벨 |
|---|---|---|---|
| 상위 요구사항 (부모) | `[FR-MATCH-01] 요구사항명` | `requirement.md` | `차수: …` |
| 세부 요구사항 | `[FR-MATCH-01.1] 세부 요구사항명` | `requirement.md` | `담당: …` `차수: …` `종류: TDD` |
| 버그 | `[BUG] 증상 한 줄` | `bug.md` | `종류: 버그` `담당: …` |
| 기능이 아닌 할 일 (셋업·CI·결정·문서) | `[chore] 할 일 한 줄 (~MM/DD)` | 없음 (왜 · 할 일 · 끝난 기준) | `담당: …` (`차수: …`는 해당할 때) |

- 부모 이슈 본문에 세부 이슈 체크리스트(`- [ ] #13`)를 둔다.
- 담당자(assignee)는 실제로 작업할 사람 한 명.
- 기능이 아닌 할 일도 이슈로 올린다 (D-21). 기한은 제목 끝 `(~MM/DD)`에 쓴다 (`/now`는 본문을 읽지 않고 제목의 기한을 읽는다).
- 이슈는 PR의 `Closes #번호`로만 닫는다. 직접 닫을 때는 사유를 댓글로 남긴다.

## 5. PR

- 제목: `[FR-MATCH-01.1] 세부 요구사항명` / `[BUG-23] 증상 한 줄`
- 본문: `.github/pull_request_template.md` (연결 이슈 `Closes #번호` · 변경 요약 · 수용 기준 체크 · 테스트 결과 · 리뷰 에이전트 판정)
- **어사이니·리뷰어는 PR을 올릴 때 반드시 둘 다 지정한다.** 비어 있는 PR은 올리지 않는다.
  - 어사이니(assignee): 작업한 사람 = PR을 올리는 본인 (`gh pr create --assignee @me`)
  - 리뷰어(reviewer): 상대 팀원 1명. 방지은 `SarahBang0` ↔ 김예진 `yejinina`
- **머지는 리뷰 승인 후 사람이** 한다. 방식은 **Merge commit**이다 (squash·rebase 쓰지 않음). TDD의 Red → Green 커밋을 이력에 남기기 위해서다 (2026-11-24 결정).
- 대상 브랜치: `develop`. 차수 끝 릴리스 PR만 `develop → main`.

## 6. 라벨

이름은 `묶음: 값` 한글 형식이다. 이름순으로 정렬하면 같은 묶음끼리 모인다. GitHub 기본 라벨은 쓰지 않는다 (2026-10-20 삭제).

| 묶음 (색) | 라벨 | 대응 ID |
|---|---|---|
| 담당 | `담당: 백엔드` (초록) · `담당: 프론트` (보라) | |
| 차수 (노랑→빨강) | `차수: 1차 MVP` (11/30~12/4) · `차수: 2차 깊이·AI` (12/7~12/11) | |
| 종류 | `종류: TDD` (회색) · `종류: 버그` (빨강) | BUG-n |

- **영역 라벨은 쓰지 않는다** (2026-11-06 결정). 영역은 제목의 ID로 이미 구분되고, 상위 FR은 부모 이슈로 묶인다. 라벨까지 두면 같은 정보를 두 곳에서 관리하게 되고, 요구사항 v2에서 영역이 6개 → 12개로 늘 때 라벨이 따라가지 못해 `/issue`가 멈췄다.
- GitHub에 남아 있는 `영역: …` 라벨 6개는 쓰지 않는다. 삭제는 사람이 확인하고 한다.

## 7. 자동 검사 설정 (클론 후 한 번)

```
git config core.hooksPath .githooks
git config commit.template .gitmessage
```
- `core.hooksPath`: 커밋 메시지 형식 검사 훅을 켠다.
- `commit.template`: `git commit` 할 때 형식 안내가 미리 채워진다.

## 8. 어디에 기록하나

| 무엇 | 어디 (원본) | 누가·언제 |
|---|---|---|
| 상위 요구사항 FR·차수·일정 | `docs/features.md` | 팀 |
| 세부 요구사항·수용 기준 | `docs/requirements/<영역>.md` | `/req` |
| 세부별 TDD 과정 (빈틈 질문·케이스 표·결과 한 줄) | `docs/tdd/<상위 FR>/<세부 ID>.md` (D-46, 수용 기준·코드는 링크만) | `/tdd` (그 작업 브랜치에서) |
| 프로젝트 기준 | `docs/project-guide.md` | 팀 |
| 조달청 API 사실 (호출 정보·실측·필드) | `docs/api-notes.md` (실측은 날짜와 함께 추가) · 샘플 `docs/samples/` | `/sample-api` |
| 작업 단위·진행 상태 | GitHub 이슈 | `/issue`, `/fix` |
| WBS 상태 칸 (머지된 결과만: 진행 중·완료. 진행률은 `/now`가 이슈로 계산) | `docs/산출물/04-WBS.md` (D-29·D-59) | `/pr` (그 PR 안에서) |
| 코드 변경 이유 | 커밋·PR | 모두 |
| 규칙·컨벤션·하네스 | 레포 (`CLAUDE.md`, 이 파일, `.claude/`) | PR로 변경 |
| 하네스 변경 이유 | `docs/log/harness-changelog.md` (행 추가만) | 김예진 (하네스 담당, D-43) |
| AI 작업 로그 | `docs/log/work-log.md` (작업자마다 하루 한 행, 그날 마지막 PR에) | `/pr` |
| 트러블슈팅 | `docs/log/troubleshooting.md` | `/troubleshoot` |
| 범위 밖 발견 (지금 안 하는 일) | `docs/backlog.md` (한 파일 안 사람별 절, 내 절 맨 아래에 줄 추가만 D-43) | 발견한 사람·`/tdd`·`/fix`·`/ui` |
| 조사 자료 (시장·레퍼런스, 결정 전 근거) | `docs/research/YYYY-MM-DD-주제.md` (맨 위에 상태·조사자, 출처 링크, D-50) | 조사한 사람 |
| 오래 가는 결정 (범위·스택·구조·규칙) | `docs/decisions/D-xx-짧은-제목.md` (같은 주제는 파일 하나 D-25, 이름·번호 D-34·D-43. 목록 `README.md`는 D-43 줄에서 멈춤, 파일 이름이 목록. 추가만) | 결정한 사람·`/decide` |
| 개인 취향 (답변 형식 등, 팀 규칙 아님) | `.claude/people/<GitHub ID>.md` (첫 줄 git 이름 목록, D-17) | 각자 자기 파일만 |

- 같은 내용을 두 곳에 복사하지 않는다. 다른 곳에서는 **링크**만 건다.
