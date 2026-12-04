"""
실행 설정 모음
- API 키와 주소는 .env에서 읽는다 (NF2003)
- 청킹·검색 값은 코드가 아니라 이 설정(또는 .env)으로 바꾼다 (F2005, F2006)
"""
import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv()


def _bool(name: str, default: bool) -> bool:
    return os.getenv(name, str(default)).strip().lower() in ("1", "true", "yes", "y")


# ---------- 외부 API ----------
DATA_GO_KR_KEY = os.getenv("DATA_GO_KR_KEY")
GMS_KEY = os.getenv("GMS_KEY")
GMS_BASE_URL = os.getenv("GMS_BASE_URL")
CHAT_MODEL = os.getenv("CHAT_MODEL", "gpt-6-luna")
EMBED_MODEL = os.getenv("EMBED_MODEL", "text-embedding-3-small")
USE_RESPONSES_API = _bool("USE_RESPONSES_API", False)

# ---------- 경로 ----------
BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "data"
PRESPEC_ITEMS_PATH = DATA_DIR / "prespec_items.json"
SPEC_FILES_DIR = DATA_DIR / "spec_files"   # 내려받은 규격서 (파일 캐시)
CHROMA_DIR = BASE_DIR / os.getenv("CHROMA_DIR", "chroma_db")
# 어떤 항목·검색어·문서를 이미 수집했는지 기록 (F2004). 색인과 함께 지워지도록 chroma_db 안에 둔다
COLLECT_LOG_PATH = CHROMA_DIR / "collect_log.json"

# ---------- 외부 호출 (NF2006): 공공데이터포털 API · 나라장터 규격서 · GMS 공통 ----------
# 서버 관리자가 누가 호출하는지 알 수 있게 서비스 이름과 저장소 주소를 넣는다 (개인 연락처는 넣지 않음)
HTTP_USER_AGENT = os.getenv(
    "HTTP_USER_AGENT", "PrespecBriefingBot/0.1 (+https://github.com/SarahBang0/ssafy_project)")
HTTP_TIMEOUT_SEC = float(os.getenv("HTTP_TIMEOUT_SEC", 30))     # API·내려받기 한 번의 제한 시간
HTTP_RETRIES = int(os.getenv("HTTP_RETRIES", 3))                # 첫 시도 뒤 다시 시도하는 횟수 (최대 4회 호출)
HTTP_BACKOFF_SEC = float(os.getenv("HTTP_BACKOFF_SEC", 1.0))    # 첫 재시도 전 대기
HTTP_BACKOFF_FACTOR = float(os.getenv("HTTP_BACKOFF_FACTOR", 2.0))  # 재시도마다 대기를 이 배수로 늘림 (1 → 2 → 4초)
API_SLEEP_SEC = float(os.getenv("API_SLEEP_SEC", 0.5))          # 공공데이터포털 API 호출 간격
DOWNLOAD_SLEEP_SEC = float(os.getenv("DOWNLOAD_SLEEP_SEC", 1.0))  # 나라장터 규격서 내려받기 간격
# GMS는 OpenAI SDK가 재시도한다 (연결 실패·408·409·429·5xx. 대기 0.5초에서 2배씩, 최대 8초, 0.75~1배 무작위)
GMS_TIMEOUT_SEC = float(os.getenv("GMS_TIMEOUT_SEC", 60))
GMS_MAX_RETRIES = int(os.getenv("GMS_MAX_RETRIES", 2))

# ---------- 외부 문서 수집 (F2004) ----------
# 파일명에 이 단어가 있으면 프롬프트2 결과와 관계없이 항상 색인한다
CORE_DOC_KEYWORDS = ["제안요청서", "과업지시서", "과업내용서", "규격서"]
# 끄면(false) 핵심 문서도 프롬프트2 판단에만 맡긴다. 규칙 전후 비교(docs/verification/4-2_문서선별.md)용, 평소에는 켠다
CORE_DOC_ALWAYS = _bool("CORE_DOC_ALWAYS", True)

# ---------- 컬렉션 ----------
META_COLLECTION = "prespec_meta"   # 사전규격 메타데이터 (항목당 1청크)
DOCS_COLLECTION = "prespec_docs"   # 규격서·법령 청크

# ---------- 문서 수집 (F2003) ----------
# 프롬프트1 결과와 상관없이 맨 앞에 넣는 고정 검색어 (선택한 사업 자체 문서를 찾는 검색어)
FIXED_QUERY_TEMPLATE = os.getenv("FIXED_QUERY_TEMPLATE", "{name} 규격서")

# ---------- 청킹 (F2005) ----------
CHUNK_SIZE = int(os.getenv("CHUNK_SIZE", 1000))
CHUNK_OVERLAP = int(os.getenv("CHUNK_OVERLAP", 200))

# ---------- 검색 (F2006, F2014) ----------
TOP_K = int(os.getenv("TOP_K", 8))  # 규격서 청크 수 (메타 청크 1개는 별도로 항상 포함)
# 브리핑·체크리스트 (F2010): 주제마다 TASK_K_EACH개씩 찾아 합쳐서 최대 TASK_TOP_K개
TASK_K_EACH = int(os.getenv("TASK_K_EACH", 4))
TASK_TOP_K = int(os.getenv("TASK_TOP_K", 16))

# ---------- 조건 탐색 (F2011) ----------
EXPLORE_CANDIDATES = int(os.getenv("EXPLORE_CANDIDATES", 20))  # 메타 필터 후 유사도 검색할 후보 수
# 조건 탐색(프롬프트4·5)은 같은 조건이면 같은 결과가 나오도록 temperature 0 + seed로 호출한다.
# 지원하지 않는 모델(예: gpt-6-luna는 기본값 1만 허용)은 자동으로 기본 temperature + seed로 호출한다. 빈 값이면 temperature를 보내지 않음
STABLE_TEMPERATURE = float(os.getenv("STABLE_TEMPERATURE", "0")) if os.getenv("STABLE_TEMPERATURE", "0") != "" else None
STABLE_SEED = int(os.getenv("STABLE_SEED", 42))
# F2014 MMR 검색 적용: similarity | mmr | multi_query | multi_query_mmr (비교는 docs/verification/F2014_검색방식비교.md)
SEARCH_TYPE = os.getenv("SEARCH_TYPE", "multi_query_mmr")
MMR_FETCH_K = int(os.getenv("MMR_FETCH_K", 30))  # MMR이 다양성을 따질 후보 수 (similarity는 서식 벌점 계산용 후보 수)
# 제안요청서 뒤쪽의 빈 제출서식(서약서·확약서 등)은 '입찰참가자격' 같은 단어가 많아 본문보다 먼저 검색된다.
# 위치(loc)가 서식 구간이면 거리에 벌점을 더해 뒤로 보낸다. 질문이 서식·제출서류를 직접 물으면 적용하지 않는다.
FORM_SECTION_PATTERN = r"서식|별지|양식"
FORM_QUESTION_PATTERN = r"서식|양식|서약서|확약서|제출\s*서류|증빙"
FORM_PENALTY = float(os.getenv("FORM_PENALTY", 0.3))
# 규격서 금액과 배정예산 차이가 이 비율 미만이면 같은 금액으로 본다 (amounts.py)
AMOUNT_TOLERANCE = float(os.getenv("AMOUNT_TOLERANCE", 0.01))

# ---------- 색인 ----------
EMBED_BATCH_SIZE = int(os.getenv("EMBED_BATCH_SIZE", 100))
