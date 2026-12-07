"""근거 검색·병합 (F2006, 설계 2.5).

근거 = 선택 공고 메타 1건(항상) + 공고 문서 bid_doc_k개(bid_no 필터) + 공통 규정 common_doc_k개.
뜻을 묻는 질문("공동수급이 뭐야?")이면 용어 사전 항목을 메타 바로 뒤에 넣는다 (domain/glossary).
검색 방식(search_type)
- hybrid (기본): 벡터 검색과 키워드(BM25) 검색을 각각 hybrid_fetch_k개 뽑아 RRF로 합친다
- similarity: 벡터만 / mmr: 벡터 + 다양성 (F2014 비교용)
청크 ID로 중복을 없앤다.
공통 규정은 공고의 국가/지방 구분(gov_level)과 같은 것만 쓴다.
"""
import math
from dataclasses import dataclass

import json

from bid_rag import glossary
from bid_rag.gov_level import bid_gov_level
from bid_rag.keywords import norm, query_terms, vector_query

COMMON = "COMMON"


@dataclass
class Evidence:
    id: str
    text: str
    scope: str            # meta | glossary | bid | common
    source_type: str      # 공고 메타데이터 | 용어 설명 | 공고서 | 제안요청서 | 과업지시서 | 계약예규 | 기타 첨부
    doc_title: str = ""
    page: int = 0
    source_url: str = ""

    def label(self):
        """프롬프트·화면에 쓰는 출처 표시."""
        if self.scope == "meta":
            return "공고 메타데이터"
        if self.scope == "glossary":
            return f"{self.source_type} · {self.doc_title}"
        where = f"{self.source_type} {self.page}쪽 · {self.doc_title}"
        return f"공통 규정 · {where}" if self.scope == "common" else where


def _evidence(cid, text, meta):
    return Evidence(id=cid, text=text, scope=meta.get("scope", "bid"), source_type=meta.get("source_type", ""),
                    doc_title=meta.get("doc_title", ""), page=int(meta.get("page", 0) or 0),
                    source_url=meta.get("source_url", ""))


def glossary_evidence(question):
    """뜻을 묻는 질문이면 물어본 용어의 사전 항목 (일반 설명, 공고 조건은 공고 문서가 우선)."""
    return [Evidence(id=f"GLOSSARY:{t.term}", text=t.evidence_text(), scope="glossary",
                     source_type=glossary.SOURCE_TYPE, doc_title=t.source)
            for t in glossary.definition_terms(question)]


def bm25_scores(terms, texts, k1=1.5, b=0.75):
    """용어(부분 문자열) 기준 BM25. texts는 norm() 된 문자열."""
    if not texts or not terms:
        return [0.0] * len(texts)
    n = len(texts)
    avg_len = sum(len(t) for t in texts) / n or 1
    df = {t: sum(1 for x in texts if t in x) for t in terms}
    scores = []
    for x in texts:
        s = 0.0
        for t in terms:
            tf = x.count(t)
            if not tf:
                continue
            idf = math.log(1 + (n - df[t] + 0.5) / (df[t] + 0.5))
            s += idf * tf * (k1 + 1) / (tf + k1 * (1 - b + b * len(x) / avg_len))
        scores.append(s)
    return scores


def rrf(rank_lists, k=60):
    """여러 순위 목록(ID 리스트)을 RRF 점수 순으로 합친다."""
    score = {}
    for ranks in rank_lists:
        for r, cid in enumerate(ranks, 1):
            score[cid] = score.get(cid, 0.0) + 1.0 / (k + r)
    return sorted(score, key=lambda c: -score[c])


class Retriever:
    def __init__(self, meta_store, docs_store, cfg):
        self.meta_store = meta_store
        self.docs_store = docs_store
        self.cfg = cfg

    def meta(self, bid_no):
        """(메타 근거, 국가/지방). 색인에 없으면 (None, None)."""
        got = self.meta_store._collection.get(ids=[bid_no], include=["documents", "metadatas"])
        if not got["ids"]:
            return None, None
        m = got["metadatas"][0]
        names = [a["name"] for a in json.loads(m.get("attachments") or "[]")]
        level = bid_gov_level(m.get("demand_agency"), m.get("notice_agency"), names)
        return Evidence(id=f"META:{bid_no}", text=got["documents"][0], scope="meta",
                        source_type="공고 메타데이터"), level

    def first_chunks(self, bid_no, source_type, per_doc=3, max_docs=2):
        """이 공고의 source_type 문서마다 앞쪽 청크 per_doc개 (예: 공고서 입찰개요)."""
        got = self.docs_store._collection.get(
            where={"$and": [{"bid_no": bid_no}, {"source_type": source_type}]}, include=["documents", "metadatas"])
        docs = {}
        for cid, text, m in zip(got["ids"], got["documents"], got["metadatas"]):
            docs.setdefault(m["doc_id"], []).append((int(cid.rsplit(":", 1)[-1]), cid, text, m))
        out = []
        for doc_id in sorted(docs)[:max_docs]:
            for _, cid, text, m in sorted(docs[doc_id])[:per_doc]:
                out.append(_evidence(cid, text, m))
        return out

    def keyword_scores(self, where, question, top):
        """범위(where) 안 청크를 키워드(BM25) 점수 순으로 [(id, 점수)]. 점수 0은 뺀다."""
        got = self.docs_store._collection.get(where=where, include=["documents"])
        if not got["ids"]:
            return []
        scores = bm25_scores(query_terms(question), [norm(d) for d in got["documents"]])
        order = sorted((i for i, s in enumerate(scores) if s > 0), key=lambda i: -scores[i])
        return [(got["ids"][i], scores[i]) for i in order[:top]]

    def keyword_ranks(self, where, question, top):
        """범위(where) 안 청크 ID를 키워드 점수 순으로."""
        return [cid for cid, _ in self.keyword_scores(where, question, top)]

    def search_scored(self, where, question, k, search_type=None, require_keyword=False):
        """search()와 같은 결과에 점수를 붙여 [(Evidence, 점수 dict)] (검증·결과표용).

        점수 dict: rrf(하이브리드 결합 점수), vec_rank·vec_dist(벡터 순위·코사인 거리, 작을수록 가까움),
        kw_rank·kw_score(키워드 순위·BM25 점수). 해당 검색에 없으면 None.
        """
        search_type = search_type or self.cfg.get("search_type", "hybrid")
        store, c = self.docs_store, self.cfg
        if search_type == "mmr":
            docs = store.max_marginal_relevance_search(vector_query(question), k=k, fetch_k=c["mmr_fetch_k"],
                                                       lambda_mult=c["mmr_lambda"], filter=where)
            return [(_evidence(d.id, d.page_content, d.metadata), {"mmr_rank": r}) for r, d in enumerate(docs, 1)]
        fetch = c.get("hybrid_fetch_k", 20) if search_type == "hybrid" else k
        vec = store.similarity_search_with_score(vector_query(question), k=fetch, filter=where)
        vec_info = {d.id: (r, dist) for r, (d, dist) in enumerate(vec, 1)}
        if search_type != "hybrid":
            return [(_evidence(d.id, d.page_content, d.metadata), {"vec_rank": r, "vec_dist": dist})
                    for r, (d, dist) in enumerate(vec[:k], 1)]
        kw = self.keyword_scores(where, question, fetch)
        kw_info = {cid: (r, s) for r, (cid, s) in enumerate(kw, 1)}
        rrf_k = c.get("rrf_k", 60)
        ids = rrf([[d.id for d, _ in vec], [cid for cid, _ in kw]], k=rrf_k)
        if require_keyword:
            ids = [i for i in ids if i in kw_info]
        ids = ids[:k]
        if not ids:  # 아직 수집된 문서가 없는 공고
            return []
        got = store._collection.get(ids=ids, include=["documents", "metadatas"])
        by_id = {i: (doc, m) for i, doc, m in zip(got["ids"], got["documents"], got["metadatas"])}
        out = []
        for i in ids:
            if i not in by_id:
                continue
            vr, vd = vec_info.get(i, (None, None))
            kr, ks = kw_info.get(i, (None, None))
            score = sum(1.0 / (rrf_k + r) for r in (vr, kr) if r)
            out.append((_evidence(i, *by_id[i]),
                        {"rrf": score, "vec_rank": vr, "vec_dist": vd, "kw_rank": kr, "kw_score": ks}))
        return out

    def search(self, where, question, k, search_type=None, require_keyword=False):
        """범위 안에서 k개 청크 → [Evidence].

        require_keyword: 하이브리드에서 키워드가 하나도 안 맞는 청크는 뺀다 (공통 규정용).
        공통 규정은 수백 쪽이라 벡터만 비슷한 무관한 조항이 근거에 끼기 쉽다
        (2026-10-21 공동수급 질문에 '검측업무' 조항이 끼었음).
        """
        return [ev for ev, _ in self.search_scored(where, question, k, search_type, require_keyword)]

    def retrieve(self, bid_no, question, search_type=None):
        """메타 1 + 공고 문서 + 공통 규정, 청크 ID로 중복 제거."""
        out, seen = [], set()
        meta, level = self.meta(bid_no)
        common_where = {"$and": [{"bid_no": COMMON}, {"gov_level": level}]} if level else {"bid_no": COMMON}
        groups = [[meta] if meta else [], glossary_evidence(question),
                  self.search({"bid_no": bid_no}, question, self.cfg["bid_doc_k"], search_type),
                  self.search(common_where, question, self.cfg["common_doc_k"], search_type,
                              require_keyword=True)]
        for ev in (e for g in groups for e in g):
            if ev.id not in seen:
                seen.add(ev.id)
                out.append(ev)
        return out
