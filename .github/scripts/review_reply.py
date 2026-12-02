"""리뷰 의견에 작성자 답글이 없으면 PR에 ❌를 단다 (D-60 2번·D-67, 워크플로 review-reply.yml).

python .github/scripts/review_reply.py <PR 번호>            (판정만 보여 준다)
python .github/scripts/review_reply.py <PR 번호> --apply    (PR의 마지막 커밋에 상태를 단다)

답글이 필요한 것: 변경 요청, 「참고」 제목이 있는 리뷰, 새로 시작한 줄 댓글 (상대가 쓴 것만).
「참고 (고칠 필요 없음)」·「참고: 없음」은 답글이 없어도 된다.
그중 가장 늦은 것 뒤에 작성자의 댓글·줄 답글·리뷰 글이 하나라도 있으면 통과다.
답글 내용이 의견을 다 다뤘는지는 보지 않는다. 그건 사람이 본다.
규칙을 고치면 test_scripts.py를 돌린다.
"""

import json
import os
import re
import subprocess
import sys

CONTEXT = "리뷰 의견 답글"
# 「**참고 (머지 막지 않음)**」「## 참고」처럼 줄 맨 앞에 오는 제목. 「참고로 …」 같은 문장은 아니다.
NOTE = re.compile(r"^[\s#>*\-]*참고(?=[\s(:*]|$)(.*)$", re.MULTILINE)
NOTHING = re.compile(r"없음|없어요|고칠 필요 없")


def has_note(body):
    body = (body or "").replace("\r\n", "\n")
    return any(not NOTHING.search(m.group(1)) for m in NOTE.finditer(body))


def judge(author, reviews, comments, line_comments):
    """(상태, 설명). 각 항목은 {user, at(ISO 시각)}, 리뷰는 state·body, 줄 댓글은 reply(이어 단 댓글인지)도 있다."""

    def other(item):
        return item["user"] != author and not item["user"].endswith("[bot]")

    need = [
        r["at"]
        for r in reviews
        if other(r) and (r["state"] == "CHANGES_REQUESTED" or has_note(r["body"]))
    ] + [c["at"] for c in line_comments if other(c) and not c.get("reply")]
    if not need:
        return "success", "답글이 필요한 리뷰 의견이 없어요"
    replies = [x["at"] for x in [*reviews, *comments, *line_comments] if x["user"] == author]
    if replies and max(replies) > max(need):
        return "success", "리뷰 의견에 답글을 달았어요"
    return "failure", "리뷰 의견마다 어떻게 했는지 답글을 달고 머지해 주세요 (D-60)"


def gh(*args):
    done = subprocess.run(["gh", "api", *args], capture_output=True, encoding="utf-8")
    if done.returncode:
        raise RuntimeError(f"gh api {' '.join(args)}: {done.stderr.strip()}")
    return done.stdout


def fetch(path, fields):
    out = gh("--paginate", f"{path}?per_page=100", "-q", f".[] | {fields} | tojson")
    return [json.loads(line) for line in out.splitlines()]


def main(number, write):
    repo = os.environ.get("GITHUB_REPOSITORY") or json.loads(gh("repos/{owner}/{repo}"))["full_name"]
    pr = json.loads(gh(f"repos/{repo}/pulls/{number}"))
    who = "user: (.user.login // \"ghost\")"
    state, text = judge(
        pr["user"]["login"],
        [
            r
            for r in fetch(f"repos/{repo}/pulls/{number}/reviews", f"{{{who}, at: .submitted_at, state, body}}")
            if r["at"]  # 아직 올리지 않은 리뷰는 시각이 없다
        ],
        fetch(f"repos/{repo}/issues/{number}/comments", f"{{{who}, at: .created_at}}"),
        fetch(
            f"repos/{repo}/pulls/{number}/comments",
            f"{{{who}, at: .created_at, reply: (.in_reply_to_id != null)}}",
        ),
    )
    print(f"#{number} {state}: {text}")
    if write:
        gh(
            f"repos/{repo}/statuses/{pr['head']['sha']}",
            "-X", "POST",
            "-f", f"state={state}",
            "-f", f"context={CONTEXT}",
            "-f", f"description={text}",
            "-f", f"target_url={pr['html_url']}",
        )


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main(int(sys.argv[1]), "--apply" in sys.argv)
