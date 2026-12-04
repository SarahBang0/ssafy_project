"""
NF2005 [특화 기능 영역] 사전규격 브리핑 카드 · 준비 체크리스트 (F2010)

- 같은 RAG 파이프라인(rag_graph.ask)을 task만 바꿔 쓴다 → 근거 번호·근거 표시가 채팅과 같다
- 결과는 사업별로 chroma_db/briefing_cache.json에 저장해서, 다시 누르거나 새로고침해도 재생성하지 않는다
"""
import json
import re
from datetime import datetime
from typing import Callable

import config
from prompts import NOT_IN_SPEC
from rag_graph import ask

CACHE_PATH = config.CHROMA_DIR / "briefing_cache.json"

TASKS = {
    "briefing": {
        "label": "📋 브리핑 보기",
        "question": "이 사업을 사업 개요, 핵심 과업, 평가 방식, 일정, 주의할 조건으로 나눠 브리핑해 줘.",
        "search_queries": [
            "사업 개요 사업 목적 사업 범위 사업 기간 사업비",
            "핵심 과업 주요 과업 내용 유지관리 수행 요구사항",
            "제안서 평가 방식 기술평가 가격평가 배점 낙찰자 결정",
            "일정 사업 기간 납품기한 의견 등록 마감",
            "특정 제품 인증 요구 제한 조건 공동수급 하도급 보안",
        ],
        "sections": ["사업 개요", "핵심 과업", "평가 방식", "일정", "주의할 조건"],
    },
    "checklist": {
        "label": "✅ 준비 체크리스트",
        "question": "이 사업 제안 준비에 필요한 제출 서류, 투입 인력, 수행 실적을 체크리스트로 정리해 줘.",
        "search_queries": [
            "입찰 참가자격 제출 서류 증명서 확인서",
            "제안서 제출 서류 서식 제출 방법",
            "투입 인력 사업관리자 PM 자격 기술등급 경력",
            "유사 사업 수행 실적 평가 기준",
        ],
        "sections": ["제출 서류", "투입 인력", "수행 실적"],
    },
}


# ---------- 캐시 ----------
def _load() -> dict:
    try:
        return json.loads(CACHE_PATH.read_text(encoding="utf-8"))
    except (FileNotFoundError, json.JSONDecodeError):
        return {}


def get_cached(item_id: str, task: str) -> dict | None:
    return _load().get(item_id, {}).get(task)


def clear(item_id: str, task: str | None = None) -> bool:
    """F2010 결과 지우기: 저장된 결과를 지운다 (프롬프트·색인이 바뀌어 다시 만들 때). task가 없으면 그 사업의 결과 전부. 지운 게 있으면 True"""
    data = _load()
    entry = data.get(item_id, {})
    removed = entry.pop(task, None) is not None if task else bool(data.pop(item_id, None))
    if task and not entry:
        data.pop(item_id, None)
    if removed:
        CACHE_PATH.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    return removed


def make(item_id: str, task: str, on_status: Callable[[str], None] | None = None) -> dict:
    """F2010, NF2001 브리핑·체크리스트 만들기: 캐시에 있으면 그대로, 없으면 RAG로 만들어 저장한다."""
    cached = get_cached(item_id, task)
    if cached:
        return cached
    spec = TASKS[task]
    state = ask(item_id, spec["question"], on_status=on_status,
                task=task, search_queries=spec["search_queries"])
    result = {
        "answer": state["answer"],
        "citations": state["citations"],
        "notice": state["notice"],
        "doc_notice": state.get("doc_notice", ""),
        "collected": state.get("collected") or {},
        "made_at": datetime.now().strftime("%Y-%m-%d %H:%M"),
    }
    data = _load()
    data.setdefault(item_id, {})[task] = result
    CACHE_PATH.parent.mkdir(parents=True, exist_ok=True)
    CACHE_PATH.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    return result


# ---------- 결과 나누기 (화면 표시용) ----------
def split_sections(answer: str, expected: list[str]) -> list[tuple[str, str]]:
    """F2010 카드 나누기: '## 제목' 단위로 나눈다. LLM이 빠뜨린 제목은 '규격서에서 확인되지 않음'으로 채운다."""
    found = {}
    for block in re.split(r"(?m)^##\s+", answer):
        if not block.strip():
            continue
        title, _, body = block.partition("\n")
        found[title.strip()] = body.strip()
    sections = []
    for name in expected:
        body = next((b for t, b in found.items() if name.replace(" ", "") in t.replace(" ", "")), "")
        sections.append((name, body or f"- {NOT_IN_SPEC}"))
    return sections


def checklist_items(body: str) -> list[str]:
    """F2010 체크리스트 항목: '- [ ] 항목' 줄만 꺼낸다. 체크박스 형식이 아니면 '- 항목' 줄을 쓴다."""
    lines = [l.strip() for l in body.splitlines() if l.strip().startswith(("-", "*"))]
    return [re.sub(r"^[-*]\s*(\[[ xX]?\]\s*)?", "", l) for l in lines]
