"""변경 요청을 받은 PR에 새 커밋이 올라오면 그 리뷰어에게 다시 승인을 부탁하는 글을 MM으로 보낸다 (D-41 5번, 워크플로 mm-re-review.yml).

python .github/scripts/re_review.py <브랜치> <push 전 커밋> <push 뒤 커밋>            (보낼 글만 보여 준다)
python .github/scripts/re_review.py <브랜치> <push 전 커밋> <push 뒤 커밋> --apply    (MM으로 보낸다)

받는 사람: 마지막 판정이 변경 요청인 리뷰어. 그 뒤에 승인했으면 보내지 않는다.
develop을 받기만 한 push(머지 커밋뿐)와 열린 PR이 없는 브랜치, Draft는 보내지 않는다.
규칙을 고치면 test_scripts.py를 돌린다.
"""

import json
import os
import sys
import urllib.request

from review_reply import fetch, gh

# 그 일을 한 사람의 웹훅 (D-42). mm-notify.yml의 짝과 같게 둔다
HOOKS = {"SarahBang0": "JIEUN_MM_WEBHOOK_URL", "yejinina": "YEJIN_MM_WEBHOOK_URL"}


def waiting(reviews, pusher):
    """다시 승인해야 하는 리뷰어. 코멘트만 단 리뷰는 앞의 판정을 바꾸지 않는다."""
    last = {}
    for r in sorted(reviews, key=lambda r: r["at"]):
        if r["state"] != "COMMENTED":
            last[r["user"]] = r["state"]
    return sorted(u for u, state in last.items() if state == "CHANGES_REQUESTED" and u != pusher)


def has_work(pushed, pr_commits):
    """이번 push에 작성자가 만든 커밋이 있는지. pushed가 None이면(강제 push로 비교할 수 없음) 있다고 본다.

    develop을 받으면 남의 커밋도 pushed에 들어오므로, PR의 커밋이면서 머지 커밋이 아닌 것만 센다.
    """
    return pushed is None or any(c["sha"] in pushed and c["parents"] < 2 for c in pr_commits)


def message(pr, pusher, reviewers):
    return (
        f"🔁 다시 승인 요청 · [#{pr['number']} {pr['title']}]({pr['html_url']})"
        f" · {pusher} → 리뷰어 {', '.join(reviewers)}"
    )


def main(branch, before, after, send):
    repo = os.environ.get("GITHUB_REPOSITORY") or json.loads(gh("repos/{owner}/{repo}"))["full_name"]
    head = f"head={repo.split('/')[0]}:{branch}"
    prs = json.loads(gh("-X", "GET", f"repos/{repo}/pulls", "-f", "state=open", "-f", head))
    prs = [pr for pr in prs if not pr["draft"]]
    if not prs:
        print(f"{branch} 열린 PR이 없어 보내지 않음")
        return
    pr = prs[0]  # 한 브랜치 = PR 하나 (conventions.md 3장)
    number = pr["number"]
    pusher = os.environ.get("ACTOR") or pr["user"]["login"]
    reviews = fetch(
        f"repos/{repo}/pulls/{number}/reviews",
        '{user: (.user.login // "ghost"), at: .submitted_at, state}',
    )
    reviewers = waiting([r for r in reviews if r["at"]], pusher)
    if not reviewers:
        print(f"#{number} 변경 요청이 남은 리뷰어가 없어 보내지 않음")
        return
    try:
        pushed = set(gh("--paginate", f"repos/{repo}/compare/{before}...{after}", "-q", ".commits[].sha").split())
    except RuntimeError as e:
        print(f"push 전 커밋과 비교하지 못함: {e}")
        pushed = None
    # PR의 커밋 목록은 push 직후에 아직 옛것일 수 있어 대상 브랜치와 직접 비교한다
    fields = ".commits[] | {sha, parents: (.parents | length)} | tojson"
    commits = gh("--paginate", f"repos/{repo}/compare/{pr['base']['ref']}...{after}", "-q", fields)
    if not has_work(pushed, [json.loads(line) for line in commits.splitlines()]):
        print(f"#{number} develop을 받기만 한 push라 보내지 않음")
        return
    text = message(pr, pusher, reviewers)
    print(text)
    if not send:
        return
    hook = os.environ.get(HOOKS.get(pusher, "")) or os.environ.get("MM_WEBHOOK_URL")
    if not hook:
        print("보낼 웹훅 Secret이 없어 알림을 건너뜁니다.")
        return
    req = urllib.request.Request(
        hook, data=json.dumps({"text": text}).encode(), headers={"Content-Type": "application/json"}, method="POST"
    )
    try:
        urllib.request.urlopen(req, timeout=10).read()
    except OSError as e:  # MM이 잠깐 안 돼도 PR 검사를 ❌로 만들지 않는다 (#630 예진 리뷰)
        print(f"MM으로 보내지 못함: {e}")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main(*sys.argv[1:4], "--apply" in sys.argv)
