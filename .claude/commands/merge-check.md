---
description: 내 PR을 머지해도 되는지 본다 ("머지해도 돼?", "내 PR 리뷰 확인해줘"). 리뷰 의견별 처리 상태와, 열린 PR의 충돌·결정 번호 겹침·추천 머지 순서를 보여 준다 (읽기 전용)
argument-hint: (선택) PR 번호. 비우면 열린 PR 전부
---
대상: $ARGUMENTS

**읽기 전용이다.** 브랜치·PR·파일을 바꾸지 않는다. 고칠 게 보이면 제안만 한다.
- 언제: PR을 올리기 전, 리뷰·머지 전, 결정 번호를 정하기 전 (`/decide` 3장).
- 왜: GitHub 머지 버튼은 `.gitattributes`의 `merge=union`을 무시한다. 로컬에서 풀리는 기록 파일도
  GitHub에서는 충돌한다 (`docs/log/troubleshooting.md` 11/25). 그래서 GitHub와 같은 조건으로 시험한다.

## 1. 모으기
- `git fetch -q --prune`
- 열린 PR: `gh pr list --state open --base develop --json number,title,author,headRefName`
- 아직 안 올린 브랜치: 로컬 브랜치 중 `origin/<같은 이름>`이 없고 `origin/develop`보다 앞선 것.
  이름 앞에 `(로컬)`을 붙여 같이 본다. upstream이 `origin/develop`으로 잡혀 있을 수 있어 upstream으로 판단하지 않는다.
- 내 PR 브랜치에 안 올린 커밋이 있으면 로컬 기준으로 보고, 그렇다고 표시한다.
- 인자로 PR 번호가 오면 그 PR과 develop·다른 PR 사이만 본다.

## 2. 시험 머지 (GitHub와 같은 조건)
- 빈 트리로 union을 끈다: `E=$(git hash-object -t tree /dev/null)`
- develop과: `git --attr-source=$E merge-tree --write-tree --name-only origin/develop <브랜치>`
  - 종료 코드 0 = 충돌 없음, 1 = 충돌. 충돌이면 첫 줄(트리 ID) 다음부터 빈 줄 전까지가 충돌 파일이다.
  - `--attr-source`를 모른다는 오류가 나면 git 버전을 올려야 한다고 알리고 멈춘다.
- PR끼리 (A를 먼저 머지한 뒤 B): A가 develop에 들어간 상태를 만들어 B를 시험한다. 참조는 안 바꾸고 개체만 만든다.
  `T=$(git --attr-source=$E merge-tree --write-tree origin/develop <A> | head -1)` →
  `C=$(git commit-tree $T -p origin/develop -p <A> -m sim)` → `git --attr-source=$E merge-tree --write-tree --name-only $C <B>`
  (`merge-tree <A> <B>`는 둘의 공통 조상 기준이라 실제 순서와 다를 수 있다.) A가 develop과 충돌하면 "A를 푼 뒤 다시"로 표시한다.
- 충돌이면 `--attr-source` 없이 한 번 더 돌려, develop을 받아 로컬 merge하면(union) 풀리는지 표시한다.

## 3. 결정 번호
- develop의 마지막 번호: `docs/decisions/D-*.md` 파일 이름에서 가장 큰 `D-xx` (목록 표는 D-43 줄에서 멈춤, D-43).
- 브랜치마다 새로 추가한 결정: `git diff --name-only --diff-filter=A origin/develop...<브랜치> -- docs/decisions`
- 두 브랜치가 같은 번호를 쓰거나 develop에 이미 있는 번호를 쓰면 🔴 겹침.
- 다음 빈 번호 = develop 파일 이름·열린 PR·안 올린 브랜치가 쓰는 번호 중 가장 큰 것 + 1.
- 겹치면 어느 쪽을 바꿀지 상대와 먼저 정하고 **한쪽만** 바꾼다. 번호를 따라 바꿀 파일이 적은 쪽을 추천한다.
  (11/26 #36·#37이 서로 동시에 바꿔 두 번 엇갈렸다.)

## 4. 내 PR의 리뷰 의견 (D-60·D-67)
승인과 CI만 보고 「머지해도 된다」고 하지 않는다 (12/02 #422). 내가 올린 열린 PR마다 (`gh pr list --author @me`, 다른 PR 위에 쌓은 것도):
- 리뷰 본문·댓글·줄 댓글을 **모두** 읽는다: `gh pr view <번호> --json reviews,comments`, `gh api --paginate repos/{owner}/{repo}/pulls/<번호>/comments`
- 작성자 본인과 봇이 쓴 글, 「참고: 없음」·「참고 (고칠 필요 없음)」은 세지 않는다 (`.github/scripts/review_reply.py`와 같게).
- 「고쳐 주세요」뿐 아니라 「참고」와 본문 중간의 제안·질문도 하나씩 센다.
- 의견마다 처리를 코드와 답글에서 확인한다: `고침(커밋)` / `다음 작업(번호)` / `backlog` / `안 하기로 답함` / **`남음`**.
- `남음`이 하나라도 있으면 승인·CI가 ✅여도 「반영할 것 n개」다. 답글만 없는 것은 「답글 필요」다.

## 5. 보여 주기 (표 4개 이하)
0. 💬 **내 PR 의견**: PR · 의견 한 줄 · 처리 · 남은 일 (의견이 없으면 「의견 없음」)
1. 🔀 **충돌**: PR(브랜치) · 작성자 · develop과 · 겹치는 PR · 충돌 파일 · 로컬 merge로 풀림?
2. 🔢 **결정 번호**: 번호 · 쓰는 PR(브랜치) · 상태 · 다음 빈 번호
3. ➡️ **추천 머지 순서**: 순서 · PR · 이유
   - 승인됐고 4장에서 남은 의견이 없고 `gh pr checks <번호>`가 모두 ✅인 것만 「지금 머지 가능」으로 쓴다. 「리뷰 의견 답글」이 ❌면 「답글 필요」로 쓰고 순서에서 뒤로 보낸다 (D-67).
   - 충돌 없는 것 먼저. 다른 PR이 가리키는 결정(D-xx)을 가진 PR을 먼저.
   - 기록 파일(`docs/log/*`·`docs/backlog.md`)만 겹치면 결정 번호 순서로.
   - 나중에 머지되는 PR이 할 일: develop을 받아 merge하면 union이 풀지만 내 줄이 위에 온다.
     develop 줄 다음에 내 줄이 오게 손으로 맞춘다.
- 충돌·겹침이 없으면 "충돌 없음" 한 줄만 쓴다.

## 6. 다음 행동
마지막 줄에 하나만: `▶ 다음 추천: <행동> — <이유 한 줄>`
