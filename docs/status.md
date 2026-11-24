# 지금 상황 · 다음 할 일

> 이 파일은 **매번 새로 쓴다** (추가만 하는 기록이 아님). 날짜별 기록은 `docs/log/daily/`.
> 다른 PC·다른 세션에서 이어 갈 때 이 파일부터 읽는다. 마지막 갱신: **2026-11-24 (월) 23시, 방지은**

## 1. 어디까지 왔나

| 영역 | 상태 |
|---|---|
| 코드 | **없음.** `backend/`·`frontend/`에는 `CLAUDE.md`만 있다 |
| 기능·범위 | `docs/features.md` 확정 (1차 11/30~12/4 메인 흐름, 2차 12/7~12/11). 결정 D-01~D-14 |
| 하네스 | 1단계(뼈대) 완료. 스킬 11·에이전트 7·훅 3. **노션 없이 레포 md만 보고 동작** (D-12) |
| 하네스 2단계 | 대기: 테스트 실행 명령, 테스트·린트 자동 훅, Red 이후 테스트 변경 차단 훅 (스택 셋업 뒤) |
| 하네스 3단계 | 대기: 첫 기능을 `/req` → `/pr`까지 시범 운행 (한 번도 안 해 봄) |
| 없는 문서 | `docs/requirements.md`(`/req`가 만듦), `docs/samples/`(`/sample-api`가 만듦) |
| GitHub | PR #1~#9 모두 머지. 열린 PR·이슈 없음 |

## 2. 다음 할 일 (순서대로)

| # | 할 일 | 브랜치 | 담당 |
|---|---|---|---|
| 1 | **`/daily` 스킬 만들기**: 이 파일과 `docs/log/daily/`를 쓰는 스킬 + 세션 끝에 "오늘 일지 없음"을 알려 주는 훅. 일지는 작업 브랜치에 같이 커밋 (11/24 결정). 클라우드 커밋 문제(아래 4장)를 함께 반영 | `chore/daily-log` (**이 브랜치**, 오늘 일지까지 커밋됨) | 지은 |
| 2 | **머지 규칙 작은 PR**: `CLAUDE.md`에 "Claude는 PR·develop·main 머지를 하지 않는다", `conventions.md`에 "backlog·log 충돌은 작업 브랜치에서 develop을 로컬 머지해 푼다", `OPS` 영역 코드 정리, 아래 3장 1번 반영 | `chore/merge-rules` | 지은 |
| 3 | 사람별 설정 파일: `.claude/people/<GitHub ID>.md` + 세션 시작 훅이 `git config user.name`으로 자기 파일만 넣어 줌 (「정할 것」 답변 형식 같은 개인 취향) | 예진 PR | 예진 |
| 4 | 예진 PC에서 `/now` 실행 확인 | - | 예진 |
| 5 | **1차 준비**: 백엔드 빌드 도구(Gradle/Maven) 결정 → 셋업 → `backend/CLAUDE.md` 「테스트」 채우기 → `/sample-api`(용역 공고·사전규격) → 첫 기능 `/req FR-DATA-01` | `feature/…` | 지은 |
| 6 | 화면 설계·API 명세 위치 결정 (기획 확정 11/27 뒤) | - | 예진·지은 |

## 3. 결정 대기

### 1) backlog에서 "처리된 줄"을 어떻게 알아볼지 (2번 PR에서 정함)
backlog는 추가만 하므로, 처리한 항목도 원래 줄의 `처리` 칸이 비어 있고 아래 `(처리) "원래 내용"` 줄만 붙는다.
그래서 `/now`·`/decide`가 이미 끝난 항목(노션 워크스페이스, 360px, JWT)도 결정 대기로 보여 준다.

| 대안 | 장점 | 단점 |
|---|---|---|
| A. `/now`·`/decide`가 `(처리) "…"` 줄이 있으면 원래 줄을 처리된 것으로 봄 | 추가만 규칙 유지, 충돌 없음 | 스킬이 줄끼리 짝을 맞춰야 함 |
| B. 원래 줄의 `처리` 칸만 고쳐도 되게 규칙 변경 | 표만 봐도 보임 | 두 사람이 같은 줄을 고치면 충돌 (PR #8 문제) |
| C. 처리된 항목을 가끔 `docs/log/`로 옮기는 정리 PR | backlog가 짧음 | 정리마다 PR 필요 |

Claude 추천: **A** (추가만 규칙은 충돌 때문에 다듬은 것이라 유지).

### 2) Orca로 Claude·Codex를 함께 쓸지 (지은: "정해야 하는 일로 남겨 둠")
| 대안 | 장점 | 단점 |
|---|---|---|
| A. 단계적 전환: `AGENTS.md`를 규칙 원본으로(`CLAUDE.md`는 `@AGENTS.md`로 가져옴), push 차단을 git `pre-push` 훅으로, Codex는 Orca worktree에서 구현만 | 바꿀 양이 적음. 테스트(Claude)·구현(Codex)·리뷰(Claude) 모델 분리가 발표 근거 | 당분간 스킬은 Claude 전용 |
| B. 스킬·에이전트·훅까지 한 번에 Codex용으로도 만듦 | 두 도구가 대등 | 써 보지 않은 하네스가 두 벌, 1차 전에 못 끝냄 |
| C. 1차 끝(12/4) 뒤 검토 | 1차에 집중 | 1차 동안 Codex 경험이 안 쌓임 |

Claude 추천: **C**. 참고: Orca 조율 기능은 실험 기능이고, worktree마다 `.env`가 없어 `.worktreeinclude`가 필요하며, 기준 브랜치를 `origin/develop`으로 바꿔야 한다.

### 3) 예진과 정할 것
- 화면 설계·API 명세를 레포 어디에 둘지 (`docs/features.md` 8장)
- D-14 반응형을 고른 **이유** 채우기 (`docs/decisions.md` D-14 "정리 필요")
- `features.md` 8장의 나머지 `- [ ]` (사전규격 세부, 보드 단계, 일정, 강사님 확인, API 명세·ERD 맞추기, 배포 환경)

## 4. 알아 둘 함정
- **GitHub는 `merge=union`을 무시한다.** 같은 표에 둘이 줄을 넣으면 PR이 충돌 → 작업 브랜치에서 `git fetch && git merge origin/develop`로 풀고 push.
- 결정 번호(D-xx)는 PR 두 개가 동시에 같은 번호를 쓸 수 있다. 먼저 머지된 쪽이 번호를 갖는다. 지금 마지막은 **D-14**.
- 클라우드 세션 커밋은 작성자 `Claude`, 시간 UTC로 찍힌다. "그날 한 일"은 `git log --author` 대신 `gh pr list --author @me --state all --json createdAt`(KST 날짜)로 본다 (예진 제안, `/daily`에 반영할 것).
- **Claude는 PR 머지를 하지 않는다** (지은 강조, 2번 PR에서 규칙으로 넣을 것). push는 명시적 승인 뒤에만.

## 5. 다른 PC에서 이어 가기
```bash
git fetch origin
git switch chore/daily-log          # 처음이면: git switch -c chore/daily-log origin/chore/daily-log
git pull
claude                              # 레포 루트에서. 하네스(훅)는 시작할 때 읽는다
```
- 처음 클론한 PC면 README 「처음 클론했다면」(훅 경로·커밋 양식·gh 로그인·`.env`)부터. 점검은 `/doctor`.
- Claude에게 "docs/status.md 읽고 이어서 하자"라고 하면 된다.
