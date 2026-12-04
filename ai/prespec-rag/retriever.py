"""
NF2005 [검색 영역] 선택한 사전규격의 근거를 모은다 (F2006)
  1) 메타 청크(prespec_meta, ID = 사전규격등록번호)는 항상 포함 – 임베딩 검색 없이 ID로 가져온다
  2) 규격서 청크(prespec_docs)는 item_id로 범위를 좁혀 Top-k 유사도 검색
  3) 병합 → 중복 제거 → [근거 n] 번호 부여 (메타 청크가 항상 [근거 1])

검색 방식 (F2014 MMR 검색 적용, config.SEARCH_TYPE)
  similarity      : 질문 하나로 유사도 검색 (서식 구간 벌점 적용)
  mmr             : 질문 하나로 MMR 검색 (후보 MMR_FETCH_K개 중 서로 덜 비슷한 k개 → 비슷한 청크끼리 몰리지 않게)
  multi_query     : 질문 + 프롬프트1 검색어 각각으로 유사도 검색 → 순위별로 번갈아 섞어 병합·중복 제거
  multi_query_mmr : 질문 + 프롬프트1 검색어 각각으로 MMR 검색 → 순위별로 번갈아 섞어 병합·중복 제거 (기본값)
                    (검색어는 수집 단계에서 이미 뽑은 것을 쓰므로 LLM 호출이 늘지 않는다)
"""
import re

import config
import vector_store as vs


def _evidence(chunk_id: str, text: str, meta: dict, score: float | None = None) -> dict:
    return {
        "chunk_id": chunk_id,
        "text": text,
        "source_type": meta.get("source_type", ""),
        "title": meta.get("title", ""),
        "loc": meta.get("loc", ""),
        "url": meta.get("url", ""),
        "score": score,
    }


def _meta_chunk(item_id: str) -> list[dict]:
    """F2006 메타 청크: 선택한 사업의 메타 청크를 ID로 가져온다 (임베딩 검색 없이 항상 [근거 1])"""
    got = vs.get_store(config.META_COLLECTION).get(ids=[item_id], include=["documents", "metadatas"])
    return [_evidence(i, d, m) for i, d, m in zip(got["ids"], got["documents"], got["metadatas"])]


SEARCH_TYPES = ("similarity", "mmr", "multi_query", "multi_query_mmr")


def _doc_chunks(item_id: str, query: str, k: int, search_type: str = "similarity") -> list[dict]:
    """F2006, F2014 규격서 청크 검색: item_id로 범위를 좁혀 similarity(서식 감점) 또는 MMR로 k개를 찾는다"""
    store = vs.get_store(config.DOCS_COLLECTION)
    where = {"item_id": item_id}
    if search_type == "mmr":
        docs = store.max_marginal_relevance_search(query, k=k, fetch_k=config.MMR_FETCH_K, filter=where)
        return [_evidence(d.id, d.page_content, d.metadata) for d in docs]

    pairs = store.similarity_search_with_score(query, k=max(k, config.MMR_FETCH_K), filter=where)
    found = [_evidence(d.id, d.page_content, d.metadata, s) for d, s in pairs]
    if not re.search(config.FORM_QUESTION_PATTERN, query):
        for ev in found:
            if re.search(config.FORM_SECTION_PATTERN, ev["loc"]):
                ev["score"] += config.FORM_PENALTY  # 거리라서 클수록 뒤로 간다
        found.sort(key=lambda ev: ev["score"])
    return found[:k]


def _dedup_key(text: str) -> str:
    # HWPX는 같은 표가 두 번(붙은 글자/줄바꿈) 추출되기도 해서, 공백을 빼고 앞부분으로 비교한다
    return re.sub(r"\s+", "", text)[:150]


def _merge(evidence: list[dict], limit: int) -> list[dict]:
    """F2006 병합·중복 제거: 순서를 유지하며 중복을 빼고 limit개까지 자른 뒤 [근거 n] 번호를 붙인다."""
    seen_ids, seen_text, result = set(), set(), []
    for ev in evidence:
        key = _dedup_key(ev["text"])
        if ev["chunk_id"] in seen_ids or key in seen_text:
            continue
        seen_ids.add(ev["chunk_id"])
        seen_text.add(key)
        result.append(ev)
    result = result[:limit]
    for n, ev in enumerate(result, 1):
        ev["n"] = n
    return result


def _interleave(lists: list[list[dict]]) -> list[dict]:
    """F2006, F2014 검색어별 결과 섞기: [[a1, a2], [b1, b2]] → [a1, b1, a2, b2] (한 검색어가 근거를 독차지하지 않게)"""
    width = max((len(x) for x in lists), default=0)
    return [x[rank] for rank in range(width) for x in lists if rank < len(x)]


def retrieve(item_id: str, question: str, k: int = config.TOP_K, search_type: str | None = None,
             queries: list[str] | None = None) -> list[dict]:
    """F2006, F2014 근거 검색: 근거 목록. 각 근거에 n(번호)이 붙는다.
    search_type: similarity | mmr | multi_query | multi_query_mmr (없으면 config.SEARCH_TYPE)
    queries: multi_query·multi_query_mmr에서 질문과 함께 쓸 검색어 (프롬프트1 결과)
    """
    search_type = search_type or config.SEARCH_TYPE
    if search_type not in SEARCH_TYPES:
        raise ValueError(f"SEARCH_TYPE은 {SEARCH_TYPES} 중 하나여야 합니다: {search_type}")
    meta = _meta_chunk(item_id)
    docs = []
    if vs.count(config.DOCS_COLLECTION):
        if search_type in ("multi_query", "multi_query_mmr"):
            extra = [q for q in dict.fromkeys(queries or []) if q.strip() and q.strip() != question.strip()]
            # 질문 결과를 맨 앞에 두고, 검색어마다 k개씩 찾아 순위별로 번갈아 섞는다
            each = "mmr" if search_type == "multi_query_mmr" else "similarity"
            docs = _interleave([_doc_chunks(item_id, q, k, each) for q in [question, *extra]])
        else:
            # 중복을 뺀 뒤에도 k개가 남도록 조금 넉넉히 가져온다
            docs = _doc_chunks(item_id, question, k * 2, search_type)
    return _merge(meta + docs, len(meta) + k)


def retrieve_many(item_id: str, queries: list[str], k_each: int = config.TASK_K_EACH,
                  k_total: int = config.TASK_TOP_K) -> list[dict]:
    """F2006, F2010 주제별 근거 검색: 브리핑·체크리스트처럼 여러 주제를 한 번에 다룰 때
    주제(검색어)마다 k_each개씩 찾아 번갈아 섞는다 → 한 주제가 근거를 독차지하지 않게.
    """
    meta = _meta_chunk(item_id)
    if not vs.count(config.DOCS_COLLECTION):
        return _merge(meta, len(meta))
    # 이미 주제별 여러 검색어라 multi_query(_mmr)와 같은 방식이다. MMR을 쓰는 설정이면 주제마다 MMR로 찾는다
    search_type = "mmr" if config.SEARCH_TYPE in ("mmr", "multi_query_mmr") else "similarity"
    mixed = _interleave([_doc_chunks(item_id, q, k_each, search_type) for q in queries])
    return _merge(meta + mixed, len(meta) + k_total)
