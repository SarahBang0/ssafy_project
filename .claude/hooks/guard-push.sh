#!/bin/sh
# PreToolUse 훅: main/develop으로 가는 git push, 강제 push를 막는다.
# settings.json의 deny 패턴(`git push origin main*`)은 `git push`(인자 없음),
# `git push -u origin main`, `git push origin HEAD:main`을 못 잡아서 이 훅으로 보완한다.
# 규칙 원본: CLAUDE.md 「Git 규칙」. jq 없이 동작한다 (Windows Git Bash, macOS 모두).
# 종료 코드 2 = 도구 호출 차단, stderr가 Claude에게 사유로 전달된다.

input=$(cat)

# tool_input.command 값만 꺼낸다 (JSON 이스케이프된 문자열)
cmd=$(printf '%s' "$input" | sed -n -E 's/.*"command"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p')

# `git -C 경로 push`·`git -c 키=값 push`·`git --git-dir=… push`도 push로 보게, git 바로 뒤 전역 옵션을 지운다 (D-40).
# 경로는 따옴표(JSON 안이라 \")로 감쌀 수 있다.
cmd=$(printf '%s' "$cmd" | sed -E 's/(^|[^[:alnum:]_-])git(([[:space:]]+-[Cc][[:space:]]+(\\"[^"]*\\"|'\''[^'\'']*'\''|[^[:space:]]+))|([[:space:]]+--(git-dir|work-tree|namespace)=[^[:space:]]+))+/\1git/g')

# git push가 아니면 통과
printf '%s' "$cmd" | grep -Eq '(^|[^[:alnum:]_-])git[[:space:]]+push([[:space:]]|$)' || exit 0

block() {
  echo "⛔ push 차단: $1" >&2
  echo "   main/develop에는 직접 push하지 않는다. feature/·fix/·chore/ 브랜치에서 push하고 PR로 머지한다 (CLAUDE.md 「Git 규칙」)." >&2
  exit 2
}

# 'git push' 뒤의 인자만 본다 (&&, ;, || 이후는 다른 명령)
args=$(printf '%s' "$cmd" | sed -E 's/.*git[[:space:]]+push//; s/(&&|;|\|\|).*//')

# 1) 강제·전체·삭제 push
printf '%s' "$args" | grep -Eq '(^|[[:space:]])(-f|--force|--force-with-lease(=[^[:space:]]*)?|--force-if-includes|--mirror|--all|--delete|-d)([[:space:]]|$)' \
  && block "강제·전체·삭제 push 옵션 (git push$args)"
printf '%s' "$args" | grep -Eq '(^|[[:space:]])\+[^[:space:]]+' \
  && block "+refspec 강제 push (git push$args)"

# 2) 대상 브랜치가 main/develop (origin main, -u origin main, HEAD:main, refs/heads/main)
printf '%s' "$args" | grep -Eq '(^|[[:space:]:])(refs/heads/)?(main|develop)([[:space:]]|$)' \
  && block "대상 브랜치가 main/develop (git push$args)"

# 3) 올릴 브랜치를 적지 않은 push(`git push`, `git push origin`, `HEAD`)는 지금 브랜치가 main/develop이면 막는다.
#    `git push origin chore/x`처럼 브랜치를 적었으면 건너뛴다. 세션 폴더가 develop이어도 worktree 브랜치를 올릴 수 있게 (D-40).
#    적은 브랜치가 main/develop이면 위 2)가 이미 막았다.
set -f
named=0
n=0
for a in $args; do
  a=$(printf '%s' "$a" | tr -d "\"'\\\\")
  case "$a" in
    *'|'*|*'>'*|*'<'*|*'&'*) break ;;   # 파이프·리다이렉트부터는 push 인자가 아니다
    -*) continue ;;                    # 옵션 (-u, --set-upstream 등)
  esac
  n=$((n + 1))
  [ "$n" -ge 2 ] || continue           # 첫 위치 인자는 원격 이름
  case "$a" in
    *HEAD*|@) named=0; break ;;        # HEAD는 지금 브랜치라 적은 것으로 보지 않는다
  esac
  named=1
done
set +f

if [ "$named" -eq 0 ]; then
  dir=$(printf '%s' "$input" | sed -n -E 's/.*"cwd"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p' | sed 's/\\\\/\\/g')
  [ -n "$dir" ] && [ -d "$dir" ] || dir="${CLAUDE_PROJECT_DIR:-.}"
  branch=$(git -C "$dir" rev-parse --abbrev-ref HEAD 2>/dev/null)
  case "$branch" in
    main|develop) block "현재 브랜치가 $branch (올릴 브랜치를 적지 않은 push)" ;;
  esac
fi

exit 0
