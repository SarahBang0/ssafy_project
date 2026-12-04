"""
NF2005 [외부 문서 수집 영역] 색인 후보 문서를 모으고 본문을 읽는다 (F2004)

출처마다 Source 클래스를 하나씩 둔다.
  - SpecFileSource: 선택한 사전규격의 규격서 첨부파일 (나라장터)
  - LawSource     : 계약 법령 (국가법령정보센터) – 아직 비어 있음, 나중에 붙인다

Source가 지켜야 할 약속
  source_type            근거 출처 유형 표시 (F2007): "규격서" / "법령"
  candidates(item, queries, skip_ids) -> list[Candidate]   후보 목록 (파일명·제목만 있으면 됨)
                         skip_ids: 이미 처리한 문서ID – 내려받지 말고 빼야 한다
  load(candidate) -> [{"text", "loc"}, ...]       본문 (doc_loader 형식과 같음)
"""
import re
from dataclasses import dataclass
from pathlib import Path

import config
import doc_loader
import http_client
import prespec_data as pd
from check_spec_files import get_filename


@dataclass
class Candidate:
    item_id: str
    doc_id: str          # 항목 안에서 문서를 구분하는 ID (청크 ID 가운데 부분)
    title: str           # 파일명 또는 문서 제목 (프롬프트2가 보는 값)
    source_type: str
    url: str = ""
    path: Path | None = None
    error: str = ""      # 내려받기 실패 등


def is_core_doc(title: str) -> bool:
    """F2004 핵심 문서 판단: 제안요청서·과업지시서·과업내용서·규격서는 항상 색인한다 (config.CORE_DOC_KEYWORDS)"""
    name = re.sub(r"\s+", "", title)
    return any(k in name for k in config.CORE_DOC_KEYWORDS)


# ---------- 규격서 ----------
class SpecFileSource:
    """F2004 규격서 출처: 선택한 사전규격의 규격서 첨부파일(나라장터) 후보 목록과 본문을 돌려준다"""
    source_type = "규격서"

    def candidates(self, item: dict, queries: list[str], skip_ids=frozenset()) -> list[Candidate]:
        """F2004 규격서 후보: 규격서는 검색어와 상관없이 그 사전규격의 첨부파일 전부가 후보다 (이미 처리한 문서는 제외)."""
        item_id = item["bfSpecRgstNo"]
        result = []
        for idx, url in enumerate(pd.spec_doc_urls(item), 1):
            if f"spec{idx}" in skip_ids:
                continue
            cand = Candidate(item_id, f"spec{idx}", "", self.source_type, url=url)
            try:
                cand.path = self._download(item_id, idx, url)
                cand.title = cand.path.name.split("_", 2)[2]
            except Exception as e:  # 한 파일이 실패해도 나머지는 계속
                cand.title = f"첨부파일 {idx}"
                cand.error = f"내려받기 실패: {type(e).__name__}"
            result.append(cand)
        return result

    def load(self, cand: Candidate) -> list[dict]:
        return doc_loader.load_document(cand.path)

    @staticmethod
    def _download(item_id: str, idx: int, url: str) -> Path:
        """NF2002, NF2006 규격서 내려받기: 이미 받은 파일은 다시 받지 않는다. 저장 이름: {항목ID}_{순번}_{원래 파일명}"""
        config.SPEC_FILES_DIR.mkdir(parents=True, exist_ok=True)
        cached = sorted(config.SPEC_FILES_DIR.glob(f"{item_id}_{idx}_*"))
        if cached:
            return cached[0]

        # 재시도·간격·User-Agent는 공통 함수가 맡는다 (NF2006)
        res = http_client.get(url, label="규격서 내려받기", interval=config.DOWNLOAD_SLEEP_SEC)
        name = re.sub(r'[\\/:*?"<>|]', "_", get_filename(res, f"file{idx}"))
        path = config.SPEC_FILES_DIR / f"{item_id}_{idx}_{name}"
        path.write_bytes(res.content)
        return path


# ---------- 법령 (나중에 구현) ----------
class LawSource:
    """F2007 법령 출처(틀): 국가법령정보센터에서 검색어로 관련 조문을 찾아 후보로 돌려줄 자리.
    구현할 때: candidates()에서 법령 API로 조문 목록을 받아
      Candidate(item_id, f"law-{법령ID}-{조문번호}", "국가계약법 시행령 제12조", "법령", url=원문링크)
    를 만들고, load()에서 조문 본문을 [{"text": 본문, "loc": "제12조"}]로 돌려주면 된다.
    """
    source_type = "법령"

    def candidates(self, item: dict, queries: list[str], skip_ids=frozenset()) -> list[Candidate]:
        return []

    def load(self, cand: Candidate) -> list[dict]:
        return []


SOURCES = [SpecFileSource(), LawSource()]
SOURCE_BY_TYPE = {s.source_type: s for s in SOURCES}
