import re

SECTION_NAMES = ["제출 서류", "투입 인력", "수행 실적"]

NOT_IN_SPEC = "규격서에서 확인되지 않음"

_BULLET_PREFIXES = ("- [ ] ", "- [x] ", "- [X] ", "- ", "* ")


def _blocks(answer: str) -> list[tuple[str, list[str]]]:
    blocks: list[tuple[str, list[str]]] = []
    for line in answer.splitlines():
        m = re.match(r"^##\s+(.*)$", line)
        if m:
            blocks.append((m.group(1), []))
        elif blocks:
            blocks[-1][1].append(line)
    return blocks


def _items(lines: list[str]) -> list[str]:
    items = []
    for line in lines:
        stripped = line.lstrip()
        for prefix in _BULLET_PREFIXES:
            if stripped.startswith(prefix):
                item = stripped[len(prefix):].strip()
                if item and item != NOT_IN_SPEC:
                    items.append(item)
                break
    return items


def to_checklist(result: dict) -> dict:
    blocks = _blocks(result.get("answer") or "")
    sections = []
    for name in SECTION_NAMES:
        key = name.replace(" ", "")
        items: list[str] = []
        for title, lines in blocks:
            if key in title.replace(" ", ""):
                items = _items(lines)
                break
        sections.append({"name": name, "items": items})
    citations = [
        {
            "n": c["n"],
            "title": c["title"],
            "location": c.get("loc") or "",
            "url": c.get("url") or None,
        }
        for c in result.get("citations") or []
    ]
    return {
        "sections": sections,
        "citations": citations,
        "notice": result.get("notice") or None,
        "docNotice": result.get("doc_notice") or None,
    }
