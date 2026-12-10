"""4단계 근거 검색·답변·근거 표시 테스트 (API 키 불필요).

가짜 임베딩(의미 없음) + 키워드 검색 + 가짜 LLM.
원본 RAG_PJT `tests/test_answer.py`에서 옮김 (FR-AI-01.4). 공통 규정을 쓰는 TestRetriever는 빼고 옮겼다 (AI.md 정한 것 37).
"""
import unittest

from langchain_core.language_models.fake_chat_models import FakeListChatModel

from bid_rag import glossary
from bid_rag.keywords import query_terms, strip_ending, vector_query
from bid_rag.notices import CONCLUSION, NOT_FOUND_NOTICE, UNVERIFIED_ANSWER
from bid_rag.citations import NO_CITATION, cited_evidence, cited_numbers, format_evidence, is_unknown, ungrounded_numbers
from bid_rag.graph import ANSWER_FAILED, build_graph
from bid_rag.retriever import Evidence, bm25_scores, rrf

CFG = {"bid_doc_k": 3, "common_doc_k": 2, "search_type": "hybrid", "hybrid_fetch_k": 20, "rrf_k": 60,
       "mmr_fetch_k": 20, "mmr_lambda": 0.5}

# 공고 BID1의 청크 10개 중 하나만 정답 (공동계약 불허). 나머지는 공동수급 관련 단어가 없다
FILLER = ["입찰보증금은 입찰금액의 5% 이상", "제안서 제출은 나라장터 전자제출", "청렴계약 이행 서약",
          "평가위원은 수요기관이 구성", "입찰참가자격 등록은 마감 전일까지", "가격 입찰서는 전자입찰로 제출",
          "사업 기간은 계약 후 125일", "검사 기관은 수요기관", "문의처: 정보기술계약과"]
ANSWER = "○공동계약 및 구성방식: 불허\n○세부품명: 정보시스템개발서비스"


def meta(bid, page, scope="bid", source_type="공고서", gov=""):
    return {"scope": scope, "bid_no": bid, "doc_id": "doc000000001", "doc_title": "공고서.pdf",
            "source_type": source_type, "source_url": "u/1", "page": page, "query": "", "collected_at": "t",
            "gov_level": gov}


class TestKeywords(unittest.TestCase):
    def test_strip_and_expand(self):
        self.assertEqual(strip_ending("공동수급으로"), "공동수급")
        self.assertEqual(strip_ending("공고야?"), "공고")
        terms = query_terms("공동수급으로 참여할 수 있어?")
        self.assertIn("공동계약", terms)   # 동의어 확장
        self.assertNotIn("있어", terms)    # 불용어
        self.assertIn("하도급", query_terms("하도급 가능해?"))

    def test_vector_query(self):
        # 짧은 질문에는 동의어 묶음 대표어를 덧붙이고, 이미 있으면 안 붙인다
        self.assertEqual(vector_query("자격 뭐 필요해?"), "자격 뭐 필요해? 참가자격")
        self.assertEqual(vector_query("참가자격 뭐 필요해?"), "참가자격 뭐 필요해?")
        self.assertEqual(vector_query("안녕"), "안녕")

    def test_bm25(self):
        texts = ["공동계약및구성방식:불허", "입찰보증금", "공동계약공동계약공동계약"]
        s = bm25_scores(["공동계약"], texts)
        self.assertEqual(s[1], 0)
        self.assertGreater(s[0], 0)
        self.assertGreater(s[2], s[0])  # 많이 나올수록 높다
        self.assertEqual(bm25_scores([], texts), [0.0, 0.0, 0.0])

    def test_rrf(self):
        self.assertEqual(rrf([["a", "b", "c"], ["c", "a"]]), ["a", "c", "b"])


class TestGlossary(unittest.TestCase):
    def test_load(self):
        categories, terms = glossary.load()
        self.assertGreaterEqual(len(terms), 30)
        self.assertTrue(all(t.category in categories for t in terms))
        self.assertEqual(len({t.term for t in terms}), len(terms))                 # 용어 중복 없음
        for t in terms:                                                            # 사전 문장이 답변 점검에 걸리지 않게
            self.assertIsNone(CONCLUSION.search(t.short + "\n" + t.body), t.term)

    def test_find_terms(self):
        # 긴 이름부터: "공동수급체"는 공동수급 하나, 나온 순서대로
        self.assertEqual([t.term for t in glossary.find_terms("공동수급체로 들어가면 하도급은?")], ["공동수급", "하도급"])
        self.assertEqual([t.term for t in glossary.find_terms("공동이행방식이랑 분담이행 차이")], ["공동이행방식", "분담이행방식"])
        self.assertEqual(glossary.find_terms("마감은 언제야?"), [])

    def test_definition_question(self):
        self.assertEqual([t.term for t in glossary.definition_terms("공동수급이 뭐야?")], ["공동수급"])
        self.assertEqual([t.term for t in glossary.definition_terms("추정가격 뜻")], ["추정가격"])
        self.assertEqual(glossary.definition_terms("공동수급으로 참여할 수 있어?"), [])   # 공고 조건 질문은 사전 안 씀
        self.assertEqual(glossary.definition_terms("마감이 뭐야?"), [])                  # 사전에 없는 말



class TestCitations(unittest.TestCase):
    def test_parse(self):
        a = "불허입니다 [근거 2]. 하도급도 불허 [근거 2, 3]. 잘못된 번호 [근거 9][근거4]"
        self.assertEqual(cited_numbers(a, 4), [2, 3, 4])
        self.assertEqual(cited_numbers("근거 없음", 4), [])
        self.assertEqual(cited_numbers("70점 이상 [근거 4, 근거 2]", 4), [4, 2])  # gpt-4.1 형식

    def test_is_unknown(self):
        self.assertTrue(is_unknown("**제공된 문서에서 확인되지 않습니다**\n공고서 원문을 보세요"))
        self.assertTrue(is_unknown("**제공된 문서에서 작년 낙찰 금액은 확인되지 않습니다.** [근거 1]"))   # 사이에 말을 넣는 모델
        self.assertFalse(is_unknown("**공동계약은 불허입니다 [근거 2]**\n- 제공된 문서에서 확인되지 않습니다"))  # 첫 줄만 본다
        self.assertFalse(is_unknown("**하도급은 불허입니다. 재하도급은 확인되지 않습니다 [근거 3]**"))
        self.assertTrue(is_unknown("- \"제공된 문서에서 확인되지 않습니다\""))  # 앞의 목록 기호·따옴표는 무시
        # 일부만 모르는 답: 첫 줄 중간에 문구가 있어도 답 없음이 아니다 (상호 점검 사례)
        self.assertFalse(is_unknown("계약보증금은 시행령 제○조에 따라 납부하며, 지체상금 규정은 제공된 문서에서 확인되지 않습니다 [근거 2, 3]"))

    def test_cited_evidence_and_format(self):
        ev = [Evidence("META:B", "메타", "meta", "공고 메타데이터"),
              Evidence("B:d:0", "본문", "bid", "공고서", "공고서.pdf", 3, "u"),
              Evidence("COMMON:r:0", "예규", "common", "계약예규", "협상기준.pdf", 12, "u2")]
        self.assertEqual([n for n, _ in cited_evidence("[근거 3] 그리고 [근거 2]", ev)], [2, 3])
        text = format_evidence(ev)
        self.assertIn("[근거 1] (공고 메타데이터)", text)
        self.assertIn("[근거 2] (공고서 3쪽 · 공고서.pdf)", text)
        self.assertIn("[근거 3] (공통 규정 · 계약예규 12쪽 · 협상기준.pdf)", text)


class StubRetriever:
    def __init__(self, ev):
        self.ev = ev

    def retrieve(self, bid_no, question, search_type=None):
        return self.ev


class BrokenLLM:
    def invoke(self, prompt):
        raise RuntimeError("연결 실패")


class TestGraph(unittest.TestCase):
    EV = [Evidence("META:B", "[공고] 가상", "meta", "공고 메타데이터"),
          Evidence("B:d:0", ANSWER, "bid", "공고서", "공고서.pdf", 2, "u")]

    def run_graph(self, llm, ev=None):
        return build_graph(StubRetriever(self.EV if ev is None else ev), llm).invoke(
            {"bid_no": "B", "question": "공동수급 가능해?"})

    def test_answer_with_citation(self):
        out = self.run_graph(FakeListChatModel(responses=["공동계약은 불허로 적혀 있습니다 [근거 2]."]))
        self.assertEqual([n for n, _ in out["citations"]], [2])
        self.assertEqual(out["notice"], "")

    def test_no_citation_notice(self):
        out = self.run_graph(FakeListChatModel(responses=["불허입니다."]))
        self.assertEqual(out["citations"], [])
        self.assertEqual(out["notice"], NO_CITATION)
        self.assertEqual(out["answer"], UNVERIFIED_ANSWER)  # 다시 써도 인용 없으면 답을 보여 주지 않는다

    def test_no_citation_rewritten(self):
        llm = FakeListChatModel(responses=["불허입니다.", "공동계약은 불허로 적혀 있습니다 [근거 2]."])
        out = self.run_graph(llm)
        self.assertEqual([n for n, _ in out["citations"]], [2])

    def test_not_found_hides_citations(self):
        # "확인되지 않습니다" 답변에 붙은 인용은 화면에 근거처럼 보이면 안 된다
        answer = "**제공된 문서에서 확인되지 않습니다**\n\n설명\n- 언급 없음 [근거 1, 2]"
        out = self.run_graph(FakeListChatModel(responses=[answer]))
        self.assertEqual(out["citations"], [])
        self.assertEqual(out["notice"], NOT_FOUND_NOTICE)

    def test_ungrounded_number_rewritten(self):
        llm = FakeListChatModel(responses=["품명번호는 81111506입니다 [근거 2].",
                                           "세부품명은 정보시스템개발서비스입니다 [근거 2]."])
        out = self.run_graph(llm)
        self.assertNotIn("81111506", out["answer"])
        self.assertEqual(out["notice"], "")

    def test_ungrounded_number_notice(self):
        out = self.run_graph(FakeListChatModel(responses=["품명번호는 81111506입니다 [근거 2]."]))
        self.assertIn("81111506", out["notice"])

    def test_ungrounded_numbers(self):
        ev = [Evidence("B:d:0", "사업금액: 490,000,000원, 마감 2026/11/03 10:00", "bid", "공고서", "a.pdf", 31, "u")]
        self.assertEqual(ungrounded_numbers("490000000원, 11월 3일 10:00, 31쪽 [근거 12]", ev), [])
        self.assertEqual(ungrounded_numbers("5억원 2027년", ev), ["2027"])

    def test_conclusion_rewritten_once(self):
        # 첫 답이 참가 가능 여부를 단정하면 한 번 다시 쓰게 한다
        llm = FakeListChatModel(responses=["공동수급으로 참여할 수 없습니다 [근거 2].",
                                           "공동계약이 \"불허\"로 적혀 있습니다 [근거 2]."])
        out = self.run_graph(llm)
        self.assertEqual(out["answer"], "공동계약이 \"불허\"로 적혀 있습니다 [근거 2].")
        self.assertEqual(out["notice"], "")

    def test_conclusion_kept_gets_notice(self):
        llm = FakeListChatModel(responses=["참여할 수 없습니다 [근거 2]."] * 2)
        out = self.run_graph(llm)
        self.assertIn("공고 원문과 발주기관에 확인하세요", out["notice"])

    def test_llm_failure_raises(self):
        # LLM 호출 실패를 정상 답(ANSWER_FAILED)으로 숨기지 않고 올린다 (BUG-989, AI.md 정한 것 44)
        with self.assertRaises(Exception):
            self.run_graph(BrokenLLM())

    def test_no_evidence(self):
        out = self.run_graph(FakeListChatModel(responses=["x"]), ev=[])
        self.assertIn("관련 문서를 찾지 못했습니다", out["answer"])


if __name__ == "__main__":
    unittest.main()
