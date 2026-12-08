"""공고 RAG 설정. 값은 코드에 고정하고, 환경변수는 데이터 폴더(AI_DATA_DIR)와 GMS 키·주소만 읽는다 (AI.md 정한 것 43)."""
from collections.abc import Mapping
from pathlib import Path

CHAT_MODEL = "gpt-4.1-mini"
EMBED_MODEL = "text-embedding-3-small"
LLM_TEMPERATURE = 0
LLM_TIMEOUT_SEC = 12   # GMS가 가끔 한 요청을 25초쯤 붙잡아서, 넘으면 끊고 다시 보낸다
LLM_RETRIES = 2

CHUNK_CFG = {"size": 1000, "overlap": 200, "split_by_page": True}
RETRIEVE_CFG = {"bid_doc_k": 5, "search_type": "hybrid", "hybrid_fetch_k": 20, "rrf_k": 60,
                "mmr_fetch_k": 20, "mmr_lambda": 0.5}

QUALIFICATION_QUERY = "입찰참가자격 기업 규모 중소기업 직접생산확인 참가 자격 요건"
DOWNLOAD_TIMEOUT_SEC = 60
DOWNLOAD_RETRIES = 3
DOWNLOAD_MIN_INTERVAL_SEC = 0.3

# ai/server/data/bid (AI_DATA_DIR이 없을 때)
DEFAULT_DATA_DIR = Path(__file__).resolve().parent.parent / "data" / "bid"


def data_dir(env: Mapping[str, str]) -> Path:
    """AI_DATA_DIR/bid. 없으면 ai/server/data/bid."""
    base = (env.get("AI_DATA_DIR") or "").strip()
    return Path(base) / "bid" if base else DEFAULT_DATA_DIR
