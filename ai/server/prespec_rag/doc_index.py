"""
[문서 수집·색인 영역] 질문 → 검색어 → 문서 선별 → 청킹 → prespec_docs 색인

collect(item, question)은 질문마다 호출되며, 한 번이 아래 순서로 진행된다.
  1) 프롬프트1로 검색어 추출 – 항상 실행. 맨 앞에는 고정 검색어 '{사업명} 규격서'를 코드로 넣는다
  2) (항목ID, 검색어)가 이미 수집 기록에 있으면 그 검색어는 건너뛴다. 새 검색어가 없으면 여기서 끝 (캐시)
  3) 새 검색어로 출처별 후보 문서를 모은다. 이미 색인한 문서는 내려받지도 않고 후보에서 뺀다
  4) 제안요청서·과업지시서·과업내용서·규격서는 항상 포함, 나머지는 프롬프트2가 포함 여부와 이유를 판단
     이번에 버린 문서는 기록하지 않으므로, 다른 주제의 새 검색어가 오면 프롬프트2가 다시 판단한다
  5) 본문 추출 → 청킹 → 색인. 청크 ID = 항목ID:문서ID:순번
"""
import json
import logging
import re
from typing import Callable

from langchain_text_splitters import RecursiveCharacterTextSplitter

from . import config
from . import doc_loader
from . import prespec_data as pd
from . import vector_store as vs
from .doc_sources import SOURCE_BY_TYPE, SOURCES, Candidate, is_core_doc
from .prompts import QUERY_PROMPT, SELECT_PROMPT
from .providers import MissingKeyError, get_chat

logger = logging.getLogger("prespec_index")

# 문서 처리 결과 (수집 기록에 남는 값)
INDEXED, EMPTY, UNSUPPORTED, FAILED = "색인 완료", "텍스트 없음", "지원 안 하는 형식", "실패"


# ---------- 수집 기록 (캐시) ----------
class CollectLog:
    """수집 기록: {항목ID: {"queries": [...], "docs": {문서ID: {"title", "source_type", "status", "chunks"}}}}"""

    def __init__(self, path=config.COLLECT_LOG_PATH):
        self.path = path
        self.data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}

    def entry(self, item_id: str) -> dict:
        return self.data.setdefault(item_id, {"queries": [], "docs": {}})

    def save(self):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.path.write_text(json.dumps(self.data, ensure_ascii=False, indent=2), encoding="utf-8")


def _norm(query: str) -> str:
    """'입찰 참가 자격'과 '입찰참가자격'을 같은 검색어로 본다"""
    return re.sub(r"\s+", "", query).lower()


# ---------- LLM 호출 ----------
QUERY_ATTEMPTS = 2  # 프롬프트1: 첫 호출 + 재시도 1번. 그래도 실패하면 고정 검색어만으로 진행


def parse_queries(text: str) -> tuple[list[str] | None, str]:
    """검색어 응답 검사: 프롬프트1 응답이 JSON 문자열 배열이면 (검색어 목록, ""), 아니면 (None, 실패 이유).
    코드블록(```json … ```)으로 감싸 와도 안의 배열을 읽는다. 빈 배열, 문자열이 아닌 원소가 있는 배열은 실패로 본다.
    """
    body = re.sub(r"^\s*```(?:json)?\s*|\s*```\s*$", "", text or "", flags=re.I)
    m = re.search(r"\[.*\]", body, re.S)
    if not m:
        return None, "JSON 배열이 아님"
    try:
        values = json.loads(m.group())
    except json.JSONDecodeError:
        return None, "JSON 배열이 아님"
    if not isinstance(values, list) or not values:
        return None, "빈 배열"
    if not all(isinstance(v, str) for v in values):
        return None, "문자열 배열이 아님"
    queries = [v.strip() for v in values if v.strip()]
    return (queries, "") if queries else (None, "빈 배열")


def fixed_query(item: dict) -> str:
    """고정 검색어: 선택한 사업 자체 문서를 찾는 고정 검색어 (예: '2027년 OO 유지관리 규격서')"""
    return config.FIXED_QUERY_TEMPLATE.format(name=str(item.get("prdctClsfcNoNm", "")).strip()).strip()


def extract_queries(item: dict, question: str) -> list[str]:
    """검색어 추출: 프롬프트1로 검색어를 뽑고, 맨 앞에는 결과와 상관없이 고정 검색어를 코드로 넣는다.
    그래서 LLM이 사업 자체 문서 검색어를 빠뜨려도, 그 사업의 첫 질문에서는 자체 문서 수집이 반드시 일어난다.
    응답이 JSON 문자열 배열이 아니거나(빈 배열·다른 형식) 호출이 실패하면 한 번 더 부른다.
    그래도 안 되면 고정 검색어만으로 진행한다 (키 누락은 화면 안내를 위해 그대로 올린다).
    """
    llm_queries = []
    for attempt in range(1, QUERY_ATTEMPTS + 1):
        try:
            msg = (QUERY_PROMPT | get_chat()).invoke({"item_text": pd.build_text(item), "question": question})
        except MissingKeyError:
            raise
        except Exception as e:  # GMS 오류·타임아웃 등
            reason = f"호출 실패({type(e).__name__})"
        else:
            parsed, reason = parse_queries(msg.text)
            if parsed:
                llm_queries = parsed
                break
        next_step = "다시 시도" if attempt < QUERY_ATTEMPTS else "고정 검색어만으로 진행"
        logger.warning("프롬프트1 %d/%d회: %s → %s", attempt, QUERY_ATTEMPTS, reason, next_step)
    queries, seen = [], set()
    for q in [fixed_query(item)] + llm_queries:  # 순서 유지 중복 제거 (띄어쓰기 차이는 같은 검색어)
        if q and _norm(q) not in seen:
            seen.add(_norm(q))
            queries.append(q)
    return queries


def select_docs(item: dict, question: str, queries: list[str], cands: list[Candidate]) -> dict[str, tuple[bool, str]]:
    """문서 선별(프롬프트2): 후보 문서마다 {문서ID: (포함 여부, 이유)}를 돌려준다 (후보에 없는 ID는 버린다)
    LLM이 판단을 빠뜨린 문서는 제외로 보고 이유를 그렇게 적는다.
    """
    lines = "\n".join(f"{c.doc_id} | {c.source_type} | {c.title}" for c in cands)
    msg = (SELECT_PROMPT | get_chat()).invoke({
        "item_name": item.get("prdctClsfcNoNm", ""),
        "question": question,
        "queries": ", ".join(queries),
        "candidates": lines,
    })
    valid = {c.doc_id for c in cands}
    m = re.search(r"\[.*\]", msg.text or "", re.S)
    try:
        rows = json.loads(m.group()) if m else []
    except json.JSONDecodeError:
        rows = []
    result = {}
    for row in rows:
        if isinstance(row, str):  # 예전 형식 ["spec3"] → 포함
            row = {"id": row, "include": True, "reason": ""}
        if not isinstance(row, dict) or str(row.get("id", "")).strip() not in valid:
            continue
        include = row.get("include") is True or str(row.get("include")).lower() == "true"
        result[str(row["id"]).strip()] = (include, str(row.get("reason", "")).strip())
    for doc_id in valid - set(result):
        result[doc_id] = (False, "프롬프트2가 판단하지 않아 제외")
    return result


# ---------- 청킹 ----------
def chunk_document(cand: Candidate, parts: list[dict]) -> list[tuple[str, str, dict]]:
    """청킹: 본문 → (청크ID, 텍스트, 메타데이터) 목록
    loc: PDF는 쪽(p.N), HWP/HWPX는 청크 시작 부분에서 가장 가까운 목차 제목
         (요구사항 표 안이면 '목차 제목 › 요구사항 ID 이름')
    """
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=config.CHUNK_SIZE, chunk_overlap=config.CHUNK_OVERLAP, add_start_index=True,
    )
    kind = doc_loader.file_kind(cand.path) if cand.path else ""
    use_headings = kind in ("hwp", "hwpx")
    rows, no = [], 0
    last_heading = "문서 앞부분"  # 첫 제목 이전(표지 등). 섹션이 바뀌면 앞 섹션의 마지막 제목을 이어받는다
    toc_info = doc_loader.document_toc([part["text"] for part in parts]) if use_headings else None
    for part in parts:
        headings = doc_loader.find_headings(part["text"], toc_info) if use_headings else []
        reqs = doc_loader.find_requirements(part["text"]) if use_headings else []
        for doc in splitter.create_documents([part["text"]]):
            no += 1
            start = doc.metadata["start_index"]
            # 앞 청크와 겹치는 부분(overlap)을 건너뛴 지점을 기준으로 제목을 찾는다
            anchor = start + min(config.CHUNK_OVERLAP, len(doc.page_content) // 4) if start else 0
            if use_headings:
                # 청크가 두 구간에 걸치면 '시작 위치 ~ 끝 위치'로 표시한다
                loc = _span(
                    doc_loader.location_at(headings, reqs, anchor, default=last_heading),
                    doc_loader.location_at(headings, reqs, start + len(doc.page_content) - 1, default=last_heading),
                )
            else:
                loc = part["loc"]
            rows.append((
                f"{cand.item_id}:{cand.doc_id}:{no:04d}",
                _with_header(doc.page_content, loc, headings, anchor, start) if use_headings
                else doc.page_content,
                {
                    "item_id": cand.item_id,
                    "doc_id": cand.doc_id,
                    "source_type": cand.source_type,
                    "title": cand.title,
                    "loc": loc,
                    "url": cand.url,
                    "chunk_no": no,
                    "file_kind": kind,
                },
            ))
        if headings:
            last_heading = headings[-1][1]
    return rows


def _span(first: str, last: str) -> str:
    """'Ⅱ. 과업내용 > 제3조 …', 'Ⅱ. 과업내용 > 제5조 …' → 'Ⅱ. 과업내용 > 제3조 … ~ 제5조 …' (같은 상위 제목은 생략)"""
    if first == last:
        return first
    a, b = re.split(r"( > | › )", first), re.split(r"( > | › )", last)
    same = 0
    while same + 2 < min(len(a), len(b)) and a[same:same + 2] == b[same:same + 2]:
        same += 2  # 제목 + 구분자 한 쌍씩 비교
    return f"{first} ~ {''.join(b[same:])}"


def _with_header(content: str, loc: str, headings, anchor: int, start: int) -> str:
    """
    청크 앞에 위치 제목을 붙여 함께 임베딩한다.
    서식·서약서처럼 같은 단어가 많이 나오는 부분보다, 제목이 질문과 맞는 본문이 먼저 검색되게 하려는 것.
    청크 안에서 새로 시작하는 제목도 덧붙인다 (loc에는 청크 앞부분의 제목만 남기 때문).
    """
    inner = [t.split(" > ")[-1] for p, t in headings if anchor < p < start + len(content) and t != "목차"]
    inner = [t for t in dict.fromkeys(inner) if t not in loc][:3]
    header = f"[{loc}]" + (f" [이어서: {', '.join(inner)}]" if inner else "")
    return f"{header}\n{content}"


def _index_one(store, cand: Candidate) -> tuple[str, int]:
    """문서 1개 색인: 본문 추출 → 청킹 → prespec_docs 색인. 실패해도 그 문서만 실패로 두고 질문은 계속한다"""
    if cand.error:
        return FAILED, 0
    if cand.path and doc_loader.file_kind(cand.path) == "unsupported":
        return UNSUPPORTED, 0
    try:
        parts = SOURCE_BY_TYPE[cand.source_type].load(cand)
    except Exception as e:  # 배포용 HWP, 깨진 파일 등
        cand.error = f"본문 추출 실패: {type(e).__name__}"
        return FAILED, 0
    rows = chunk_document(cand, parts)
    if not rows:
        return EMPTY, 0  # 스캔 이미지 PDF 등
    try:
        vs.upsert(store, rows)
    except Exception as e:  # 임베딩·저장 실패: 이 문서만 실패로 두고 질문은 계속 처리 (다음 질문 때 다시 시도)
        logger.exception("색인 실패: %s %s", cand.item_id, cand.title)
        cand.error = f"색인 실패: {type(e).__name__}"
        return FAILED, 0
    return INDEXED, len(rows)


# ---------- 읽을 수 있는 규격서가 없을 때 안내 ----------
_STATUS_WORDS = {EMPTY: "스캔본(글자 0자)", UNSUPPORTED: "지원하지 않는 형식"}


def unreadable_notice(item: dict, collected: dict) -> str:
    """규격서 없음 안내: 이 사업의 규격서 청크가 하나도 없을 때 화면에 보여줄 안내. 청크가 있으면 빈 문자열.
    수집 기록(스캔본·지원 안 함)과 이번 질문의 실패(내려받기·추출·색인 실패)를 이유로 적는다.
    """
    item_id = item["bfSpecRgstNo"]
    if vs.count(config.DOCS_COLLECTION) and vs.get_store(config.DOCS_COLLECTION).get(
            where={"item_id": item_id}, limit=1, include=[])["ids"]:
        return ""
    if not pd.spec_doc_urls(item):
        return "이 사업에는 첨부된 규격서 파일이 없어요. 사전규격 정보만으로 답합니다."
    reasons = [_STATUS_WORDS[d["status"]] for d in CollectLog().entry(item_id)["docs"].values()
               if d["status"] in _STATUS_WORDS]
    # 내려받기에 실패한 문서는 후보 단계에서 '제외'로 분류되므로 상태와 상관없이 오류가 있으면 이유로 센다
    reasons += [d["error"].split(":")[0] for d in collected.get("docs", []) if d.get("error")]
    counts = {r: reasons.count(r) for r in dict.fromkeys(reasons)}
    detail = ", ".join(f"{r} {n}개" for r, n in counts.items()) or "스캔본 또는 지원하지 않는 형식"
    return f"이 사업의 규격서에서 읽을 수 있는 글자를 찾지 못했어요({detail}). 사전규격 정보만으로 답합니다."


# ---------- 전체 흐름 ----------
def collect(item: dict, question: str, on_status: Callable[[str], None] = print,
            queries: list[str] | None = None) -> dict:
    """문서 수집·색인: 질문 1개에 대한 문서 수집·색인. 화면에 진행 상태를 보여줄 수 있게 on_status로 알린다
    반환: {"queries", "new_queries", "cached_queries", "skipped", "already_indexed",
           "docs": [{doc_id, title, source_type, selected_by, reason, status, chunks}]}
    """
    item_id = item["bfSpecRgstNo"]
    log = CollectLog()
    entry = log.entry(item_id)

    on_status("검색어를 뽑는 중…")
    if queries is None:
        queries = extract_queries(item, question)
    seen = {_norm(q) for q in entry["queries"]}
    new_queries = [q for q in queries if _norm(q) not in seen]
    done = entry["docs"]
    finished = {d for d, info in done.items() if info["status"] in (INDEXED, EMPTY, UNSUPPORTED)}
    report = {
        "queries": queries,
        "new_queries": new_queries,
        "cached_queries": [q for q in queries if q not in new_queries],
        "skipped": False,
        "already_indexed": [done[d]["title"] for d in sorted(finished) if done[d]["status"] == INDEXED],
        "docs": [],
    }
    if not new_queries:
        on_status("이미 수집한 검색어라 문서 수집을 건너뜁니다.")
        report["skipped"] = True
        return report

    on_status("후보 문서를 모으는 중…")
    # 이미 처리한 문서는 내려받기·임베딩을 다시 하지 않도록 후보 단계에서 뺀다
    cands = [c for src in SOURCES for c in src.candidates(item, new_queries, skip_ids=finished)]

    if any(not is_core_doc(c.title) or not config.CORE_DOC_ALWAYS for c in cands if not c.error):
        on_status("색인할 문서를 고르는 중…")
    selected, judged = decide_docs(item, question, new_queries, cands)
    selected_ids = {c.doc_id for c, _, _ in selected}

    store = vs.get_store(config.DOCS_COLLECTION) if selected else None
    for cand, by, reason in selected:
        on_status(f"색인 중: {cand.title}")
        status, n = _index_one(store, cand)
        report["docs"].append({**_doc_info(cand), "selected_by": by, "reason": reason, "status": status,
                               "chunks": n, "error": cand.error})
        if status != FAILED:  # 실패한 문서는 다음 질문 때 다시 시도
            done[cand.doc_id] = {**_doc_info(cand), "status": status, "chunks": n}
    for cand in cands:
        if cand.doc_id not in selected_ids:  # 이번에 안 고른 문서는 기록하지 않아 다음 질문 때 다시 후보가 된다
            reason = cand.error or judged.get(cand.doc_id, (False, ""))[1]
            report["docs"].append({**_doc_info(cand), "selected_by": "제외", "reason": reason, "status": "-",
                                   "chunks": 0, "error": cand.error})

    # 실패한 문서가 있으면 검색어를 적지 않아, 같은 검색어로 다시 수집할 때 그 문서를 다시 받는다
    if not any(d["status"] == FAILED or d.get("error") for d in report["docs"]):
        entry["queries"].extend(new_queries)
    log.save()
    return report


def decide_docs(item: dict, question: str, queries: list[str], cands: list[Candidate],
                core_always: bool | None = None) -> tuple[list[tuple[Candidate, str, str]], dict]:
    """문서 선별 규칙: 색인할 문서를 고른다. 반환: ([(문서, 고른 주체, 이유)], 프롬프트2 판단 {문서ID: (포함 여부, 이유)})
    core_always(기본 config.CORE_DOC_ALWAYS)가 켜져 있으면 항목 자체 핵심 문서는 프롬프트2를 거치지 않고 항상 포함한다
    (어떤 제외 규칙보다 우선). 끄면 핵심 문서도 프롬프트2가 판단한다.
    """
    core_always = config.CORE_DOC_ALWAYS if core_always is None else core_always
    core = [c for c in cands if core_always and is_core_doc(c.title)]
    core_ids = {c.doc_id for c in core}
    others = [c for c in cands if c.doc_id not in core_ids and not c.error]
    judged = select_docs(item, question, queries, others) if others else {}  # 고를 것이 있을 때만 LLM을 부른다
    selected = [(c, "필수 문서", f"항목 자체 핵심 문서 (파일명에 '{_core_word(c.title)}' 포함) → 항상 색인")
                for c in core]
    selected += [(c, "프롬프트2", judged[c.doc_id][1]) for c in others if judged.get(c.doc_id, (False,))[0]]
    return selected, judged


def _core_word(title: str) -> str:
    name = re.sub(r"\s+", "", title)
    return next((w for w in config.CORE_DOC_KEYWORDS if w in name), "")


def _doc_info(cand: Candidate) -> dict:
    return {"doc_id": cand.doc_id, "title": cand.title, "source_type": cand.source_type}
