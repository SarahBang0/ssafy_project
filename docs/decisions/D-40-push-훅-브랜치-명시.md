# D-40 push 차단 훅: 브랜치를 적은 push는 세션 폴더 브랜치를 보지 않는다 · `git -C` 우회를 막는다 (2026-11-27)

`guard-push.sh` 3번 규칙("지금 브랜치가 main/develop이면 push 차단")은 push가 실제로 올리는 브랜치가 아니라 세션 폴더의 브랜치를 본다. 그래서 메인 폴더가 develop이면 worktree의 chore 브랜치를 `git push origin chore/x`처럼 이름까지 적어 올려도 막혔다. 이때는 사람이 `!`로 push하거나 메인 폴더에서 브랜치를 바꿔야 했다 (11/26 backlog). 결정: 방지은 (11/27).

## 1. 3번 규칙 범위
- 대안: **A. 올릴 브랜치를 적은 push는 3번 규칙을 건너뜀** / B. 명령 안 `cd`·`git -C` 폴더를 읽어 그 브랜치를 확인 / C. 그대로 두기 / D. 1차 끝난 뒤 정하기
- 선택: **A**.
- 이유: 몇 줄만 바꾸면 된다. 적은 브랜치가 main/develop이면 2번 규칙이 이미 막는다. B는 셸 명령을 해석해야 해서(따옴표·Windows 경로·여러 명령 잇기) 차단 훅이 틀리기 쉽다.
- 정한 것: 인자 없는 `git push`, `git push origin`, `HEAD`가 들어간 refspec(`HEAD`, `HEAD:chore/x`)은 지금처럼 세션 폴더 브랜치를 본다. 파이프·리다이렉트(`2>&1 | tail`) 뒤는 push 인자로 보지 않는다.
- 대가: worktree에서 push할 때는 브랜치 이름을 꼭 적어야 한다.

## 2. `git -C` 우회 (같이 발견)
- 대안: **A. 이번에 같이 막음** / B. backlog에 적고 따로 / C. 그대로 두기
- 선택: **A**.
- 이유: 훅이 `git` 바로 뒤의 `push`만 찾아서 `git -C ../폴더 push origin develop`·`git -c 키=값 push origin main`이 통과했다 (이전 훅도 같음). D-40 1번으로 worktree push를 쉽게 하면서 이 구멍을 남기면 오히려 위험해진다.
- 정한 것: 검사 전에 `git` 바로 뒤의 `-C 경로`·`-c 키=값`·`--git-dir=`·`--work-tree=`·`--namespace=`를 지운다 (경로는 따옴표로 감싸도 된다).

## 확인
메인 폴더가 develop인 가짜 레포에서 27개 경우를 돌렸다. 새 훅은 27개 모두 기대대로 동작했다 (통과 9 · 차단 18). 이전 훅은 10개가 어긋났다: 브랜치를 적은 push 5개를 막았고, `git -C`·`git -c` 우회 5개를 통과시켰다.

## 영향
`.claude/hooks/guard-push.sh`, 루트 `CLAUDE.md` 「Git 규칙」 한 줄. push마다 뜨는 확인 창(`settings.json` ask)은 그대로다.
