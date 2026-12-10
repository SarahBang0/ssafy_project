"""공공입찰 용어 사전 (domain/glossary.yaml).

- 화면 「입찰 용어」 구역과 답변 속 용어 설명(툴팁)에 쓴다
- "공동수급이 뭐야?" 같은 뜻 묻는 질문이면 사전 항목을 근거로 넣는다 (rag/retriever.py)
모든 비교는 공백을 지우고 소문자로 한다 (domain/keywords.norm).
"""
import re
from dataclasses import dataclass, field
from functools import lru_cache
from pathlib import Path

import yaml

from bid_rag.keywords import norm

GLOSSARY_FILE = Path(__file__).resolve().parent / "glossary.yaml"
SOURCE_TYPE = "용어 설명"

# 뜻·개념을 묻는 말 ("공동수급이 뭐야?", "추정가격 뜻", "협상적격자란?", "공동이행이랑 분담이행 차이")
DEFINITION_Q = re.compile(r"뭐야|뭔가요|뭐예요|뭐에요|뭔데|뭐지|무엇|뜻|의미|개념|설명해|란\?|란$|이란|차이")


@dataclass(frozen=True)
class Term:
    term: str
    category: str
    short: str
    body: str
    source: str
    ask: str = ""
    aliases: tuple = field(default_factory=tuple)

    def names(self):
        return (self.term, *self.aliases)

    def evidence_text(self):
        return f"{self.term}: {self.body} (출처: {self.source})"

    def to_dict(self):
        return {"term": self.term, "category": self.category, "short": self.short, "body": self.body,
                "source": self.source, "ask": self.ask, "aliases": list(self.aliases)}


@lru_cache(maxsize=1)
def load(path=GLOSSARY_FILE):
    """(분류 목록, 용어 목록)."""
    data = yaml.safe_load(Path(path).read_text(encoding="utf-8"))
    terms = tuple(Term(term=t["term"], category=t["category"], short=t["short"], body=" ".join(t["body"].split()),
                       source=t["source"], ask=t.get("ask", ""), aliases=tuple(t.get("aliases") or ()))
                  for t in data["terms"])
    return tuple(data["categories"]), terms


def find_terms(text, terms=None):
    """글에 나온 용어 (긴 이름부터 맞추고, 겹친 자리는 한 번만). 나온 순서대로."""
    terms = terms if terms is not None else load()[1]
    s = norm(text)
    names = sorted(((norm(n), t) for t in terms for n in t.names() if norm(n)), key=lambda x: -len(x[0]))
    taken, found = [False] * len(s), {}
    for name, t in names:
        start = s.find(name)
        while start >= 0:
            if not any(taken[start:start + len(name)]):
                taken[start:start + len(name)] = [True] * len(name)
                found.setdefault(t.term, (start, t))
            start = s.find(name, start + 1)
    return [t for _, t in sorted(found.values(), key=lambda x: x[0])]


def is_definition_question(question):
    return bool(DEFINITION_Q.search(question or ""))


def definition_terms(question, limit=2):
    """뜻을 묻는 질문이면 물어본 용어 (최대 limit개), 아니면 []."""
    if not is_definition_question(question):
        return []
    return find_terms(question)[:limit]
