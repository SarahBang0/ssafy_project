"""
NF2005 [외부 호출 영역] HTTP GET 공통 함수 (NF2006)

공공데이터포털 API와 나라장터 규격서 내려받기는 모두 get()을 거친다. GMS(LLM·임베딩)는 OpenAI SDK가
직접 호출하므로 providers.py에서 같은 config 값(타임아웃·재시도·User-Agent)을 넘긴다.

  - User-Agent: config.HTTP_USER_AGENT (서비스 이름 + 저장소 주소, 개인 연락처는 넣지 않음)
  - 타임아웃: config.HTTP_TIMEOUT_SEC
  - 재시도: 연결 실패·타임아웃·429·5xx·응답 형식 오류일 때 config.HTTP_RETRIES번까지,
           간격은 config.HTTP_BACKOFF_SEC에서 시작해 config.HTTP_BACKOFF_FACTOR배씩 늘린다 (1 → 2 → 4초)
  - 그 밖의 4xx(404 등)는 다시 해도 같으므로 바로 실패
  - 호출 간격: 성공한 뒤 interval초 쉰다 (API 0.5초, 내려받기 1초)

로그·예외 메시지에는 주소의 쿼리(ServiceKey 등)와 원래 예외 메시지(주소가 들어 있음)를 넣지 않는다 (NF2003).
"""
import logging
import time
from typing import Callable
from urllib.parse import urlsplit

import requests

import config

log = logging.getLogger("prespec_http")
if not log.handlers:  # 스크립트·streamlit 어디서 실행해도 터미널에 보이게
    _handler = logging.StreamHandler()
    _handler.setFormatter(logging.Formatter("%(asctime)s [외부 호출] %(message)s", "%H:%M:%S"))
    log.addHandler(_handler)
    log.setLevel(logging.INFO)
    log.propagate = False

RETRY_STATUS = {429, 500, 502, 503, 504}
HEADERS = {"User-Agent": config.HTTP_USER_AGENT}


class HttpError(RuntimeError):
    """NF2006 호출 실패: 재시도해도 실패했거나, 다시 해도 소용없는 응답(404 등)"""


def safe_url(url: str) -> str:
    """NF2003, NF2006 주소 가리기: 'https://host/path?ServiceKey=…' → 'https://host/path' (키가 로그에 남지 않게)"""
    p = urlsplit(url)
    return f"{p.scheme}://{p.netloc}{p.path}"


def get(url: str, *, params: dict | None = None, label: str = "외부 호출", interval: float = 0.0,
        check: Callable[[requests.Response], object] | None = None) -> requests.Response:
    """NF2006 외부 호출 공통 함수: GET 요청. 성공하면 Response, 끝내 실패하면 HttpError.
    check: 응답 내용 검사 (예: lambda r: r.json()). ValueError를 내면 응답 형식 오류로 보고 재시도한다.
    """
    wait = config.HTTP_BACKOFF_SEC
    for attempt in range(config.HTTP_RETRIES + 1):
        try:
            res = requests.get(url, params=params, headers=HEADERS, timeout=config.HTTP_TIMEOUT_SEC)
        except requests.RequestException as e:
            reason = type(e).__name__  # 메시지에는 쿼리가 붙은 주소가 들어 있어 이름만 쓴다
        else:
            if res.status_code < 400:
                try:
                    if check:
                        check(res)
                except ValueError:
                    reason = "응답 형식 오류"
                else:
                    if interval:
                        time.sleep(interval)
                    return res
            elif res.status_code in RETRY_STATUS:
                reason = f"HTTP {res.status_code}"
            else:
                raise HttpError(f"{label} 실패: HTTP {res.status_code}, 다시 시도하지 않음 ({safe_url(url)})")
        if attempt == config.HTTP_RETRIES:
            raise HttpError(f"{label} 실패: {reason}, {attempt + 1}회 시도 ({safe_url(url)})")
        log.warning("%s 재시도 %d/%d: %s → %.1f초 뒤 다시 시도 (%s)",
                    label, attempt + 1, config.HTTP_RETRIES, reason, wait, safe_url(url))
        time.sleep(wait)
        wait *= config.HTTP_BACKOFF_FACTOR
