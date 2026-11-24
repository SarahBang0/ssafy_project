# 트러블슈팅 기록

`/troubleshoot`가 해결한 문제를 아래 형식으로 **맨 아래에 추가**한다. 사실만 쓰고, 없는 수치를 만들지 않는다.
포트폴리오·발표·면접의 핵심 재료다. 기존 기록은 고치지 않는다 (`merge=union`).

```
## [제목: 결과가 드러나게] (YYYY-MM-DD, 작성자, ID)
- 문제 상황: 언제, 무엇이, 어떤 영향
- 원인: 근거와 함께 (코드, API 응답 특성 등)
- 시도한 방법: 안 된 것도 이유와 함께
- 해결: 무엇을 어떻게 바꿨는지 (커밋·PR 링크)
- 배운 점 / 수치 변화: Before → After (측정 없으면 "측정 없음")
```

---

## GitHub가 `merge=union`을 무시해 backlog 줄 추가가 충돌한 문제 → 작업 브랜치에서 develop을 로컬 머지해 해결 (2026-11-24, 김예진, -)
- 문제 상황: 2026-11-24 17:38에 PR #6(`docs/backlog.md`에 1줄 추가)을 develop에 머지하자,
  같은 파일 표 맨 아래에 2줄을 추가한 PR #4가 GitHub에서 충돌(CONFLICTING)로 바뀌어 머지 버튼이 막혔다.
  두 사람이 줄을 "추가만" 하는 파일이라 충돌하지 않을 거라고 여긴 곳이었다.
- 원인: `.gitattributes`의 `docs/backlog.md merge=union`은 로컬 git이 머지할 때만 쓰는 설정이다.
  GitHub의 머지 판정과 머지 버튼은 이 설정을 적용하지 않아, 양쪽이 같은 위치(표 마지막 줄 뒤)에 줄을 넣으면 일반 충돌로 본다.
  근거: 같은 두 커밋을 로컬 `git merge-tree --write-tree origin/develop origin/chore/harness-stage2`로 시험 머지하면 충돌 없음,
  GitHub `gh pr view 4 --json mergeable`은 `CONFLICTING`.
- 시도한 방법: 로컬 시험 머지(`git merge-tree`)로 먼저 확인했지만 union 설정 때문에 "충돌 없음"으로 나와 GitHub 상태와 달랐다.
  로컬 시험 머지로는 GitHub 충돌을 미리 알 수 없다. union 설정이 GitHub에서도 동작하는지는 확인하지 않은 상태였다.
- 해결: PR #4 작업 브랜치에서 develop을 로컬로 머지(`git merge origin/develop`, 커밋 f0a4328, 방지은)하고 push했다.
  로컬 git이 union으로 양쪽 줄을 모두 남겨 충돌 없이 머지됐고, PR #4는 `MERGEABLE`로 바뀌어 18:06에 merge commit(2f88689)으로 머지됐다.
- 배운 점 / 수치 변화:
  - GitHub 상태 CONFLICTING → MERGEABLE. backlog 3줄(#4의 2줄 + #6의 1줄) 모두 보존, 충돌 표시 0개.
    충돌 발생(17:38)부터 해결 커밋(17:46)까지 약 8분.
  - `merge=union`은 GitHub에서 충돌을 막지 못하고, 로컬에서 풀 때만 손을 덜어 준다.
    같은 설정을 쓰는 `docs/log/*.md`(작업 로그·트러블슈팅)도 두 PR이 동시에 줄을 추가하면 똑같이 충돌한다.
  - 충돌 여부는 로컬 시험 머지가 아니라 GitHub PR 상태(`gh pr view --json mergeable`)로 확인한다.
  - 같은 이유로 작업 로그를 PR당 한 행 → 작업자마다 하루 한 행으로 바꿔 충돌을 줄였다.
    같은 날 둘이 각자 마지막 PR에 행을 넣으면 여전히 날 수 있어, 없앤 것은 아니다.
- 면접 꼬리 질문:
  - union 머지가 뭐고 왜 GitHub에서는 안 됐나? → 충돌 나는 줄을 양쪽 다 남기는 git 내장 머지 방식이다.
    `.gitattributes`를 읽는 로컬 git 머지에서만 적용되고, GitHub 서버의 머지 판정은 일반 3-way 머지를 한다.
  - 같은 파일에 둘이 줄을 추가하는 구조를 피할 수는 없었나? → 사람별·PR별로 파일을 나누는 대안이 있다.
    모아 보기 쉬운 것과 충돌 사이의 균형이고, 해결 절차(로컬 머지)가 짧아서 유지했다.
  - 충돌을 미리 알 방법은? → PR이 열려 있는 동안 GitHub mergeable 상태를 보고, 오래 열린 PR에는 develop을 주기적으로 머지한다.
