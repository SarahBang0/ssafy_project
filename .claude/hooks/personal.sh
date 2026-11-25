#!/bin/sh
# SessionStart 훅: 이 PC의 git user.name으로 사람을 알아보고, 그 사람의 개인 설정 파일만 Claude에게 넣어 준다 (D-17).
# 개인 설정: .claude/people/<GitHub ID>.md. 첫 줄에 그 사람이 PC마다 쓰는 git user.name을 모두 적는다.
#   <!-- names: yejinina, Yejin -->  → 어느 PC든 user.name이 둘 중 하나면 이 파일을 넣는다.
# 세션 시작·재개·/clear·대화 요약 뒤마다 실행된다. 출력(stdout)이 Claude의 맥락에 추가된다. 실패해도 세션은 막지 않는다.

input=$(cat)
dir=$(printf '%s' "$input" | sed -n -E 's/.*"cwd"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p' | sed 's/\\\\/\\/g')
[ -n "$dir" ] && [ -d "$dir" ] || dir="${CLAUDE_PROJECT_DIR:-.}"
root=$(git -C "$dir" rev-parse --show-toplevel 2>/dev/null) || exit 0
name=$(git -C "$root" config user.name 2>/dev/null)
[ -n "$name" ] || exit 0

for f in "$root"/.claude/people/*.md; do
  [ -f "$f" ] || continue
  names=$(head -n 1 "$f" | tr -d '\r' | sed -n -E 's/^<!--[[:space:]]*names:(.*)-->.*$/\1/p')
  old_ifs=$IFS
  IFS=','
  for n in $names; do
    n=$(printf '%s' "$n" | sed -E 's/^[[:space:]]+//; s/[[:space:]]+$//')
    if [ -n "$n" ] && [ "$n" = "$name" ]; then
      IFS=$old_ifs
      echo "개인 설정 ($(basename "$f"), git user.name: $name): 아래는 이 사람에게만 적용한다. 팀 규칙(CLAUDE.md)과 부딪히면 팀 규칙을 따른다."
      tail -n +2 "$f" | tr -d '\r'
      exit 0
    fi
  done
  IFS=$old_ifs
done

echo "개인 설정 없음 (git user.name: $name): .claude/people/*.md 첫 줄 names 목록에 이 이름이 없다. 사용자가 개인 설정이 적용되지 않는다고 하면, 자기 파일 첫 줄 목록에 이 이름을 추가하라고 안내한다 (D-17)."
exit 0
