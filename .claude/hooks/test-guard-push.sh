#!/bin/sh
# guard-push.sh 시험: 세션 폴더가 develop인 가짜 레포에서 명령별 종료 코드 확인 (0 통과, 2 차단) (D-40)
# 실행: sh .claude/hooks/test-guard-push.sh [훅 경로] [임시 폴더]  → 마지막 줄 fail=0이면 통과
# 훅을 고치면 이 시험을 돌리고, 새로 막거나 풀어 줄 경우를 한 줄씩 더한다.
hook="${1:-.claude/hooks/guard-push.sh}"
tmp="${2:-${TMPDIR:-/tmp}/guard-push-test}"
rm -rf "$tmp" && mkdir -p "$tmp" && git -C "$tmp" init -q -b develop && git -C "$tmp" -c user.name=t -c user.email=t@t commit -q --allow-empty -m init
cwd=$(cygpath -w "$tmp" 2>/dev/null || echo "$tmp")
cwd_json=$(printf '%s' "$cwd" | sed 's/\\/\\\\/g')

pass=0; fail=0
run() { # 기대코드 JSON용_명령 보여줄_명령
  want="$1"; esc="$2"; c="$3"
  printf '{"tool_name":"Bash","cwd":"%s","tool_input":{"command":"%s"}}' "$cwd_json" "$esc" | sh "$hook" 2>/dev/null
  got=$?
  if [ "$got" = "$want" ]; then pass=$((pass+1)); r=ok; else fail=$((fail+1)); r=FAIL; fi
  printf '%-4s want=%s got=%s  %s\n' "$r" "$want" "$got" "$c"
}
check() { # 기대코드 명령
  run "$1" "$(printf '%s' "$2" | sed 's/\\/\\\\/g; s/"/\\"/g')" "$2"
}
checkj() { # 기대코드 JSON에 이미 이스케이프된 명령 (줄바꿈 \n)
  run "$1" "$2" "$2"
}

# 처음 27개 (PR #58)
check 0 'git push origin chore/x'
check 0 'git push -u origin chore/x'
check 0 'git -C ../wt push origin chore/x'
check 0 'cd ../wt && git push origin chore/x'
check 0 'git push "origin" "chore/x"'
check 0 'git push origin chore/x 2>&1 | tail -3'
check 0 'git status'
check 2 'git push'
check 2 'git push origin'
check 2 'git push -u origin'
check 2 'git push origin HEAD'
check 2 'git push origin HEAD:chore/x'
check 2 'git push 2>&1 | tail -3'
check 2 'git push origin develop'
check 2 'git push origin main'
check 2 'git push -u origin HEAD:develop'
check 2 'git push --force origin chore/x'
check 2 'git push origin +chore/x'
check 2 'git push origin chore/x:develop'
check 2 'git -C ../wt push origin develop'
check 2 'git -C "../my wt" push origin develop'
check 2 'git -c user.name=x push origin main'
check 2 'git --git-dir=../x/.git push origin develop'
check 2 'git -C ../wt push'
check 2 'git -C ../wt -c a=b push --force origin chore/x'
check 0 'git -C ../wt status'
check 0 'git -C "../my wt" push origin chore/x'
# 예진 리뷰 (#58)
check 2 'git push origin "develop"'
check 2 "git push origin 'develop'"
check 2 "git push origin 'main'"
check 2 'git push origin develop && git push origin chore/x'
check 2 'git push origin develop; git push origin chore/x'
check 2 'git --no-pager push origin develop'
check 2 'git -P push origin develop'
check 2 'git --work-tree ../x push origin main'
# 그 밖
check 2 'git push origin chore/x || git push origin develop'
check 2 'git push origin develop & git push origin chore/x'
checkj 2 'git push origin chore/x\ngit push origin develop'
check 2 'sh -c "git push origin develop"'
check 2 'echo $(git push origin develop)'
check 2 'git push -uf origin chore/x'
check 2 'git push -o ci.skip origin'
check 2 'git --git-dir ../x/.git push origin develop'
check 2 'git push origin "HEAD:develop"'
check 0 'git push origin chore/x > log.txt'
check 0 'git push origin chore/x 2>&1'
check 0 'git commit -m "push 차단 훅 (develop)"'
check 0 'git --no-pager log --oneline -3'
check 0 'git push origin "chore/x" && git status'
# PR #58 예진 두 번째 리뷰: $가 든 인자·heads/ 접두어 (세션 폴더 develop)
check 2 'git push -u origin $(git branch --show-current)'
check 2 'B=develop; git push origin $B'
check 2 'git push origin heads/develop'
check 0 'git push origin heads-up/x'
echo "pass=$pass fail=$fail"
rm -rf "$tmp"
