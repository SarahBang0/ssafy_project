"""이슈·PR 제목의 FR 영역을 보고 `영역: …` 라벨을 단다 (D-67, 워크플로 area-label.yml).

한 개:  python .github/scripts/area_label.py <번호>
전부:   python .github/scripts/area_label.py --all            (무엇이 바뀔지만 보여 준다)
        python .github/scripts/area_label.py --all --apply    (실제로 단다)
gh 로그인(또는 GH_TOKEN)이 필요하다. 규칙을 고치면 test_scripts.py를 돌린다.
"""

import json
import os
import re
import subprocess
import sys
import urllib.parse

PREFIX = "영역: "
COLOR = "1D76DB"
# 영역 코드의 원본은 docs/features.md의 FR 행. 여기 없는 코드는 코드 그대로 라벨이 된다 (실패하지 않는다).
NAMES = {
    "DATA": "공고 수집",
    "ADMIN": "관리",
    "BID": "공고 조회",
    "USER": "회원",
    "MATCH": "맞춤 공고",
    "WATCH": "찜·메모",
    "PLAN": "입찰 준비 보드",
    "MYPAGE": "마이페이지",
    "BOARD": "게시판",
    "FOLLOW": "팔로우",
    "REVIEW": "기관 리뷰",
    "NOTI": "알림",
    "AI": "AI",
    "PRESPEC": "사전규격",
}


def labels_for(title):
    """제목에 든 FR 영역마다 라벨 이름 (이름순). FR이 없으면 빈 목록."""
    codes = set(re.findall(r"(?<![A-Za-z])FR-([A-Z]{2,12})-\d", title))
    return sorted(PREFIX + NAMES.get(code, code) for code in codes)


def plan(title, current):
    """(더할 라벨, 뗄 라벨). 제목에 FR이 없으면 손으로 단 라벨을 건드리지 않는다."""
    want = labels_for(title)
    if not want:
        return [], []
    return (
        [name for name in want if name not in current],
        [name for name in current if name.startswith(PREFIX) and name not in want],
    )


def gh(*args, body=None):
    done = subprocess.run(
        ["gh", "api", *args] + (["--input", "-"] if body is not None else []),
        input=None if body is None else json.dumps(body),
        capture_output=True,
        encoding="utf-8",
    )
    if done.returncode:
        raise RuntimeError(f"gh api {' '.join(args)}: {done.stderr.strip()}")
    return done.stdout


def ensure_label(repo, name):
    """라벨이 없으면 만든다. 이미 있으면 그대로 둔다."""
    try:
        gh(f"repos/{repo}/labels/{urllib.parse.quote(name)}")
    except RuntimeError as e:
        if "404" not in str(e):
            raise
        gh(f"repos/{repo}/labels", "-X", "POST", body={"name": name, "color": COLOR})


def apply(repo, number, add, remove):
    for name in add:
        ensure_label(repo, name)
    if add:
        gh(f"repos/{repo}/issues/{number}/labels", "-X", "POST", body={"labels": add})
    for name in remove:
        gh(f"repos/{repo}/issues/{number}/labels/{urllib.parse.quote(name)}", "-X", "DELETE")


def main(args):
    repo = os.environ.get("GITHUB_REPOSITORY") or json.loads(gh("repos/{owner}/{repo}"))["full_name"]
    query = ".[] | {number, title, labels: [.labels[].name]} | tojson"
    if "--all" in args:
        # issues API는 PR도 같이 준다
        lines = gh("--paginate", f"repos/{repo}/issues?state=all&per_page=100", "-q", query)
        items = [json.loads(line) for line in lines.splitlines()]
        write = "--apply" in args
    else:
        items = [json.loads(gh(f"repos/{repo}/issues/{int(args[0])}", "-q", query.replace(".[] | ", "")))]
        write = True
    changed = 0
    for item in items:
        add, remove = plan(item["title"], item["labels"])
        if not add and not remove:
            continue
        changed += 1
        if write:
            apply(repo, item["number"], add, remove)
        print(f"#{item['number']} +{add} -{remove} {item['title']}", flush=True)
    print(f"{len(items)}개 중 {changed}개 {'바꿈' if write else '바뀔 예정'}")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main(sys.argv[1:])
