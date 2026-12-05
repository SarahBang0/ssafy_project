#!/bin/sh
# PreToolUse 훅: main/develop으로 가는 git push, 강제 push를 막는다.
# settings.json의 deny 패턴(`git push origin main*`)은 `git push`(인자 없음),
# `git push -u origin main`, `git push origin HEAD:main`을 못 잡아서 이 훅으로 보완한다.
# 규칙 원본: CLAUDE.md 「Git 규칙」. jq 없이 동작한다 (Windows Git Bash, macOS 모두).
# 종료 코드 2 = 도구 호출 차단, stderr가 Claude에게 사유로 전달된다.

input=$(cat)

# tool_input.command 값만 꺼낸다 (JSON 이스케이프된 문자열)
cmd=$(printf '%s' "$input" | sed -n -E 's/.*"command"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p')

# git과 push가 둘 다 없으면 통과
case "$cmd" in *git*push*) ;; *) exit 0 ;; esac

block() {
  echo "⛔ push 차단: $1" >&2
  echo "   main/develop에는 직접 push하지 않는다. feature/·fix/·chore/ 브랜치에서 push하고 PR로 머지한다 (CLAUDE.md 「Git 규칙」)." >&2
  exit 2
}

# 명령을 조각으로 나눈다: JSON 이스케이프를 풀고 &&·||·;·|·&·줄바꿈·()·`에서 끊는다 (D-40).
# 따옴표 안이어도 끊는다 (`sh -c "cd x && git push origin develop"`의 push도 보게).
# `2>&1`·`&>`의 &는 리다이렉트라 끊지 않는다.
segs=$(printf '%s\n' "$cmd" | awk '{
  s = $0; out = ""
  for (i = 1; i <= length(s); i++) {
    c = substr(s, i, 1)
    if (c == "\\") { i++; d = substr(s, i, 1); out = out (d == "n" || d == "r" ? "\n" : (d == "t" ? " " : d)) }
    else out = out c
  }
  gsub(/&&|\|\|/, "\n", out); gsub(/>&/, ">", out); gsub(/&>/, ">", out)
  gsub(/[;|&()`]/, "\n", out)
  print out
}')

# 따옴표를 지키며 낱말로 나눈다 (한 줄에 하나). `-C "../my wt"`의 경로가 한 낱말이 되게.
words_quoted() {
  printf '%s\n' "$1" | awk '{
    s = $0; t = ""; have = 0; q = ""
    for (i = 1; i <= length(s); i++) {
      c = substr(s, i, 1)
      if (q == "") {
        if (c == "\047" || c == "\"") { q = c; have = 1 }
        else if (c == "\\") { i++; t = t substr(s, i, 1); have = 1 }
        else if (c == " " || c == "\t") { if (have) print t; t = ""; have = 0 }
        else { t = t c; have = 1 }
      } else if (c == q) q = ""
      else if (q == "\"" && c == "\\") { i++; t = t substr(s, i, 1) }
      else t = t c
    }
    if (have) print t
  }'
}

# 따옴표를 모두 지우고 공백으로 나눈다 (`sh -c "git push origin develop"`처럼 따옴표 안의 push도 보게)
words_plain() {
  printf '%s' "$1" | tr -d "\"'\\\\" | tr -s ' \t' '\n\n'
}

# push 인자 검사 (1~3번 규칙). 인자는 따옴표를 푼 낱말들.
check_args() {
  shown="git push"
  for a in "$@"; do shown="$shown $a"; done
  named=0; head=0; n=0; skip=0
  for a in "$@"; do
    if [ "$skip" -eq 1 ]; then skip=0; continue; fi
    case "$a" in
      *'>'|*'<') skip=1; continue ;;   # `> 파일` 리다이렉트: 다음 낱말은 파일 이름
      *'>'*|*'<'*) continue ;;          # `2>&1`·`>/dev/null`
    esac
    # 1) 강제·전체·삭제 push
    case "$a" in
      -f|-d|--force|--force-with-lease|--force-with-lease=*|--force-if-includes|--mirror|--all|--delete)
        block "강제·전체·삭제 push 옵션 ($shown)" ;;
      -o|--push-option|--repo|--receive-pack|--exec) skip=1; continue ;;   # 값을 따로 받는 옵션
      --*) continue ;;
      -*[fd]*) block "강제·삭제 push 옵션 ($shown)" ;;                     # -uf 처럼 붙여 쓴 것
      -*) continue ;;
      +*) block "+refspec 강제 push ($shown)" ;;
    esac
    # 2) 대상 브랜치가 main/develop (origin main, HEAD:main, refs/heads/main, heads/main: git은 heads/x를 refs/heads/x로 읽는다)
    dst=${a##*:}; dst=${dst#refs/}; dst=${dst#heads/}
    case "$dst" in
      main|develop) block "대상 브랜치가 main/develop ($shown)" ;;
    esac
    # 3) 올릴 브랜치를 적었는지 (첫 위치 인자는 원격 이름, HEAD는 지금 브랜치라 적은 것으로 보지 않는다)
    n=$((n + 1))
    [ "$n" -ge 2 ] || continue
    case "$a" in
      *HEAD*|@|*'$'*) head=1 ;;   # HEAD·$( )·$변수는 실제 브랜치를 몰라 지금 브랜치로 본다
      *) named=1 ;;
    esac
  done
  # 3) 올릴 브랜치를 적지 않은 push(`git push`, `git push origin`, `HEAD`)는 지금 브랜치가 main/develop이면 막는다.
  #    `git push origin chore/x`처럼 브랜치를 적었으면 세션 폴더 브랜치를 보지 않는다 (worktree 브랜치를 올릴 수 있게, D-40).
  if [ "$named" -eq 0 ] || [ "$head" -eq 1 ]; then
    dir=$(printf '%s' "$input" | sed -n -E 's/.*"cwd"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p' | sed 's/\\\\/\\/g')
    [ -n "$dir" ] && [ -d "$dir" ] || dir="${CLAUDE_PROJECT_DIR:-.}"
    branch=$(git -C "$dir" rev-parse --abbrev-ref HEAD 2>/dev/null)
    case "$branch" in
      main|develop) block "현재 브랜치가 $branch (올릴 브랜치를 적지 않은 push: $shown)" ;;
    esac
  fi
}

# 낱말 목록에서 `git [전역 옵션…] push 인자…`를 찾아 인자를 검사한다.
# git과 push 사이의 `-`로 시작하는 낱말은 모두 건너뛰고(`--no-pager`, `-P` 등),
# 값을 따로 받는 옵션(-C·-c·--git-dir·--work-tree·--namespace·--config-env)은 다음 낱말까지 건너뛴다 (D-40).
scan() {
  while [ $# -gt 0 ]; do
    t=$1; shift
    case "$t" in
      git|*/git|*\\git|git.exe|*/git.exe|*\\git.exe) ;;
      *) continue ;;
    esac
    while [ $# -gt 0 ]; do
      case "$1" in
        -C|-c|--git-dir|--work-tree|--namespace|--config-env) shift; [ $# -gt 0 ] && shift ;;
        -*) shift ;;
        *) break ;;
      esac
    done
    if [ "${1:-}" = push ]; then
      shift
      check_args "$@"
      return
    fi
  done
}

set -f
nl='
'
IFS=$nl
for seg in $segs; do
  case "$seg" in *git*push*) ;; *) continue ;; esac
  # 두 방식으로 나눠 둘 다 검사한다: 따옴표를 지킨 것(경로에 공백) · 따옴표를 지운 것(따옴표 안의 명령)
  # shellcheck disable=SC2046
  scan $(words_quoted "$seg")
  # shellcheck disable=SC2046
  scan $(words_plain "$seg")
done

exit 0
