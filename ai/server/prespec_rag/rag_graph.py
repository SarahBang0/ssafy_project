"""
[생성 영역] LangGraph RAG: retrieve → generate 두 노드

  retrieve : 질문마다 검색어를 뽑아 새 검색어만 수집·색인 → 근거 검색
  generate : 프롬프트3으로 근거만 사용해 답변 → 실제로 인용된 근거만 추리고 번호를 1, 2, 3…으로 다시 매김

task로 같은 그래프를 다른 용도에 쓴다
  chat      : 일반 질문 (프롬프트3)
  briefing  : 브리핑 카드,  checklist : 준비 체크리스트
              → retrieve는 search_queries 주제별로 근거를 넓게 모으고, generate는 작업별 프롬프트를 쓴다

진행 상태는 config["configurable"]["on_status"]로 알린다 (화면 표시용).
"""
from typing import Callable, TypedDict

from langchain_core.runnables import RunnableConfig
from langgraph.graph import END, START, StateGraph

from . import prespec_data as pd
from .amounts import compare_budget
from .citations import NO_CITATION_NOTICE, format_context, renumber_citations
from .doc_index import FAILED, collect, fixed_query, unreadable_notice
from .prompts import ANSWER_PROMPT, BRIEFING_PROMPT, CHECKLIST_PROMPT, NOT_FOUND
from .providers import get_chat
from .retriever import retrieve, retrieve_many

PARTIAL_NOTICE = "규격서 {m}개를 읽지 못해 일부만 반영했어요. 잠시 후 다시 시도해 주세요."
PROMPTS = {"chat": ANSWER_PROMPT, "briefing": BRIEFING_PROMPT, "checklist": CHECKLIST_PROMPT}


class RAGState(TypedDict, total=False):
    """그래프 상태: LangGraph 노드 사이에 오가는 값 (질문·근거·답변·인용·안내)"""
    item_id: str
    question: str
    task: str                # chat | briefing | checklist (없으면 chat)
    search_queries: list[str]  # briefing/checklist에서 주제별 검색어
    collected: dict          # 이번 질문의 검색어·수집 결과 (doc_index.collect 반환값)
    evidence: list[dict]     # [근거 n] 번호가 붙은 검색 결과
    answer: str
    citations: list[dict]    # 답변에서 실제로 인용된 근거
    notice: str              # 인용이 없을 때 안내
    doc_notice: str          # 읽을 수 있는 규격서가 없어 사전규격 정보만으로 답할 때 안내


def _status(config: RunnableConfig) -> Callable[[str], None]:
    return (config.get("configurable") or {}).get("on_status") or (lambda s: None)


# ---------- 노드 ----------
def retrieve_node(state: RAGState, config: RunnableConfig) -> dict:
    """retrieve 노드: 새 검색어만 수집·색인한 뒤 근거를 검색한다. 규격서 청크가 없으면 이유를 담은 안내를 만든다"""
    on_status = _status(config)
    item_id, question = state["item_id"], state["question"]
    # 이미 수집한 (항목, 검색어)는 collect 안에서 건너뛴다
    item = pd.get_item(item_id)
    queries = state.get("search_queries")
    collected = collect(item, question, on_status=on_status, queries=queries or None)
    on_status("근거를 찾는 중…")
    if queries:
        evidence = retrieve_many(item_id, queries)
    else:
        # multi_query·multi_query_mmr 검색은 프롬프트1 검색어를 함께 쓴다 (고정 검색어 '{사업명} 규격서'는 수집용이라 뺀다)
        llm_queries = [q for q in collected.get("queries", []) if q != fixed_query(item)]
        evidence = retrieve(item_id, question, queries=llm_queries)
    # 규격서 청크가 하나도 없으면(스캔본·지원 안 하는 형식·내려받기 실패) 메타 청크만으로 답하고 이유를 알린다
    doc_notice = "" if any(e["source_type"] != pd.SOURCE_META for e in evidence) else unreadable_notice(item, collected)
    if not doc_notice:  # 규격서 청크는 있는데 일부 문서를 못 읽었으면 알린다
        failed = {d["doc_id"] for d in collected.get("docs", []) if d.get("error") or d.get("status") == FAILED}
        if failed:
            doc_notice = PARTIAL_NOTICE.format(m=len(failed))
    return {"collected": collected, "evidence": evidence, "doc_notice": doc_notice}


def generate_node(state: RAGState, config: RunnableConfig) -> dict:
    """generate 노드: task별 프롬프트로 근거만 사용해 답하고, 인용된 근거만 남겨 번호를 다시 매긴다"""
    _status(config)("답변을 만드는 중…")
    prompt = PROMPTS[state.get("task") or "chat"]
    context = format_context(state["evidence"])
    # 금액 단위가 달라도 같은 금액인지는 코드로 판단해서 알려준다 (LLM이 단위 차이를 금액 차이로 착각하지 않게)
    budget = pd.build_metadata(pd.get_item(state["item_id"]))["budget"]
    amount_check = compare_budget(state["evidence"], budget)
    if amount_check:
        context += f"\n\n[금액 비교] (코드로 원 단위 환산해 계산한 결과)\n{amount_check}"
    msg = (prompt | get_chat()).invoke({
        "context": context,
        "question": state["question"],
    })
    answer = msg.text.strip() or NOT_FOUND
    answer, citations = renumber_citations(answer, state["evidence"])
    return {"answer": answer, "citations": citations, "notice": "" if citations else NO_CITATION_NOTICE}


# ---------- 그래프 ----------
def build_graph():
    """그래프 구성: START → retrieve → generate → END"""
    graph = StateGraph(RAGState)
    graph.add_node("retrieve", retrieve_node)
    graph.add_node("generate", generate_node)
    graph.add_edge(START, "retrieve")
    graph.add_edge("retrieve", "generate")
    graph.add_edge("generate", END)
    return graph.compile()


_GRAPH = None


def ask(item_id: str, question: str, on_status: Callable[[str], None] | None = None,
        task: str = "chat", search_queries: list[str] | None = None) -> RAGState:
    """질문 처리: 질문 1개를 그래프로 처리한다 (응답 시간 측정도 이 흐름으로 한다)"""
    global _GRAPH
    if pd.get_item(item_id) is None:
        raise ValueError(f"사전규격 {item_id}을(를) 찾을 수 없습니다.")
    _GRAPH = _GRAPH or build_graph()
    return _GRAPH.invoke(
        {"item_id": item_id, "question": question, "task": task, "search_queries": search_queries or []},
        config={"configurable": {"on_status": on_status}},
    )
