"""LangGraph 답변 파이프라인: retrieve → generate 두 노드 (F2006, F2007, F2008).

retrieve: 선택 공고 메타 1건 + 공고 문서 + 공통 규정 (rag/retriever.py)
generate: 프롬프트3으로 [근거 n]을 붙인 답변, 인용된 근거만 골라 둔다
"""
import logging
from typing import TypedDict

from langgraph.graph import END, START, StateGraph

from bid_rag.notices import (CONCLUSION, CONCLUSION_NOTICE, NOT_FOUND_NOTICE, NUMBER_NOTICE, REWRITE,
                            UNVERIFIED_ANSWER)
from bid_rag.citations import (NO_CITATION, cited_evidence, format_evidence, is_unknown,
                           ungrounded_numbers)
from bid_rag.llm import load_prompt, render

log = logging.getLogger(__name__)
ANSWER_FAILED = "답변을 만들지 못했습니다. 잠시 후 다시 시도하세요"
NO_EVIDENCE = "관련 문서를 찾지 못했습니다. 질문을 바꾸거나 원문을 확인하세요"


class AnswerState(TypedDict, total=False):
    bid_no: str
    question: str
    search_type: str
    evidence: list        # [Evidence]
    answer: str
    citations: list       # [(번호, Evidence)]
    notice: str           # 화면 안내 (인용 0개, 검색 결과 없음 등)


def build_graph(retriever, llm):
    def retrieve(state: AnswerState):
        ev = retriever.retrieve(state["bid_no"], state["question"], state.get("search_type"))
        return {"evidence": ev}

    def generate(state: AnswerState):
        ev = state["evidence"]
        if not ev:
            return {"answer": NO_EVIDENCE, "citations": [], "notice": NO_EVIDENCE}
        prompt = render(load_prompt("p3_answer.txt"), question=state["question"], evidence=format_evidence(ev))
        try:
            answer = llm.invoke(prompt).content
            hit = CONCLUSION.search(answer)
            if hit:  # 참가 가능 여부 단정 → 한 번 다시 쓰게 한다 (프롬프트3 규칙 5)
                log.info("단정 문장 다시 쓰기: %s", hit.group(0).strip())
                answer = llm.invoke(prompt + REWRITE.format(sentence=hit.group(0).strip())).content
            bad = ungrounded_numbers(answer, ev)
            if bad:  # 근거에 없는 숫자 → 한 번 다시 쓰게 한다 (지어낸 금액·날짜·코드 차단)
                log.info("근거에 없는 숫자 다시 쓰기: %s", bad)
                answer = llm.invoke(prompt + render(load_prompt("p3_fix_numbers.txt"), numbers=", ".join(bad))).content
            if not is_unknown(answer) and not cited_evidence(answer, ev):  # 인용 없음 → 한 번 다시 쓰게 한다
                log.info("인용 없는 답변 다시 쓰기")
                answer = llm.invoke(prompt + load_prompt("p3_fix_citations.txt")).content
        except Exception:
            log.exception("p3_answer 호출 실패")  # 상세는 로그에만 (NF2004)
            return {"answer": ANSWER_FAILED, "citations": [], "notice": ANSWER_FAILED}
        if is_unknown(answer):  # 답 없음: 관련 없는 근거를 답의 근거처럼 보이지 않게 인용을 비운다
            return {"answer": answer, "citations": [], "notice": NOT_FOUND_NOTICE}
        cites = cited_evidence(answer, ev)
        if not cites:  # 다시 써도 인용이 없으면 확인할 수 없는 답이므로 보여 주지 않는다
            log.info("인용 없는 답변 차단: %s", answer[:200])
            return {"answer": UNVERIFIED_ANSWER, "citations": [], "notice": NO_CITATION}
        notices = []
        bad = ungrounded_numbers(answer, ev)
        if bad:  # 다시 써도 남으면 안내를 붙인다
            notices.append(NUMBER_NOTICE.format(numbers=", ".join(bad)))
        if CONCLUSION.search(answer):  # 다시 써도 남으면 안내를 붙인다
            notices.append(CONCLUSION_NOTICE)
        return {"answer": answer, "citations": cites, "notice": " / ".join(notices)}

    g = StateGraph(AnswerState)
    g.add_node("retrieve", retrieve)
    g.add_node("generate", generate)
    g.add_edge(START, "retrieve")
    g.add_edge("retrieve", "generate")
    g.add_edge("generate", END)
    return g.compile()
