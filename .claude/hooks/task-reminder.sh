#!/bin/sh
# UserPromptSubmit 훅: 메시지마다 "지금 작업"을 Claude에게 알려 준다.
# 현재 작업은 브랜치 이름에서 읽는다 (상태 파일 없음 → 기록·삭제를 잊어 틀린 작업을 알려 주는 일이 없다).
#   feature/12-fr-data-04-1 → FR-DATA-04.1 (이슈 #12)   ·   fix/23-deadline-today → BUG-23
#   chore/100-common-layout → 이슈 #100 (D-53)   ·   chore/commit-hook → 하네스·설정
# 규칙 원본: CLAUDE.md 「작업 범위 규칙」. 출력(stdout)이 Claude의 맥락에 추가된다. 실패해도 대화는 막지 않는다.

input=$(cat)
dir=$(printf '%s' "$input" | sed -n -E 's/.*"cwd"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p' | sed 's/\\\\/\\/g')
[ -n "$dir" ] && [ -d "$dir" ] || dir="${CLAUDE_PROJECT_DIR:-.}"
branch=$(git -C "$dir" symbolic-ref --quiet --short HEAD 2>/dev/null) || exit 0

id=$(printf '%s' "$branch" | sed -n -E 's#^feature/[0-9]+-fr-([a-z]+)-([0-9]+)-([0-9]+)$#FR-\1-\2.\3#p; s#^feature/[0-9]+-fr-([a-z]+)-([0-9]+)$#FR-\1-\2#p' | tr 'a-z' 'A-Z')
[ -z "$id" ] && id=$(printf '%s' "$branch" | sed -n -E 's#^fix/([0-9]+)-.*#BUG-\1#p')
area=$(printf '%s' "$id" | sed -n -E 's#^FR-([A-Z]+)-.*#\1#p')
req="docs/requirements/${area:-<영역>}.md"
issue=$(printf '%s' "$branch" | sed -n -E 's#^(feature|fix)/([0-9]+)-.*#\2#p')
# 버그(BUG-xx)의 수용 기준은 요구사항 파일이 아니라 그 이슈에 있다 (#52 리뷰 5번)
scope="${req}의 $id 수용 기준"
[ -z "$area" ] && scope="이슈 #${issue}의 수용 기준"

if [ -n "$id" ]; then
  echo "작업 범위 알림: 지금 작업은 $id 하나다 (브랜치 $branch, 이슈 #$issue). 범위는 ${scope}까지. 다른 ID의 코드·테스트를 고치거나 수용 기준에 없는 확장 설계를 하지 않는다. 범위 밖을 발견하면 docs/backlog.md의 내 절 맨 아래에 한 줄 적고 보고만 한다. 사용자가 다른 일을 시키면 ${id}가 어느 단계에서 멈추는지 먼저 알린다. (CLAUDE.md 「작업 범위 규칙」)"
else
  case "$branch" in
    main|develop)
      echo "작업 범위 알림: $branch 브랜치다. 여기서는 코드 구현(feat/fix/test/refactor)을 시작하지 않는다. 구현은 /tdd 또는 /fix로 작업 브랜치를 만든 뒤에 한다. (CLAUDE.md 「작업 범위 규칙」)" ;;
    chore/*)
      # 이슈가 있는 chore(chore/<이슈번호>-…)는 FR 없는 공통 코드도 짠다 (D-53, #113 리뷰 1번)
      chore_issue=$(printf '%s' "$branch" | sed -n -E 's#^chore/([0-9]+)-.*#\1#p')
      if [ -n "$chore_issue" ]; then
        echo "작업 범위 알림: 이슈 #$chore_issue 작업 브랜치($branch)다. 범위는 이슈 #${chore_issue}의 끝난 기준까지. 다른 이슈·ID의 코드·테스트는 고치지 않는다. 범위 밖을 발견하면 docs/backlog.md의 내 절 맨 아래에 한 줄 적고 보고만 한다. (CLAUDE.md 「작업 범위 규칙」, D-53)"
      else
        echo "작업 범위 알림: 하네스·설정 작업 브랜치($branch)다. 기능 코드는 고치지 않는다. (CLAUDE.md 「작업 범위 규칙」)"
      fi ;;
  esac
fi
exit 0
