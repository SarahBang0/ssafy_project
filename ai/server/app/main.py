import hmac
import logging
import os
from collections.abc import Mapping

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.rag import NO_CITATION_NOTICE, RagFn  # noqa: F401

logger = logging.getLogger(__name__)

REQUIRED_ENV = (
    "AI_INTERNAL_KEY",
    "GMS_KEY",
    "GMS_BASE_URL",
    "AI_DB_HOST",
    "AI_DB_PORT",
    "AI_DB_NAME",
    "AI_DB_USER",
    "AI_DB_PASSWORD",
)


class MissingEnvError(Exception):
    pass


def create_app(
    env: Mapping[str, str] | None = None,
    *,
    bid_rag: RagFn | None = None,
    prespec_rag: RagFn | None = None,
) -> FastAPI:
    if env is None:
        env = os.environ
    missing = [n for n in REQUIRED_ENV if not (env.get(n) or "").strip()]
    if missing:
        message = "필수 환경변수 누락: " + ", ".join(missing)
        logger.error(message)
        raise MissingEnvError(message)

    internal_key = env["AI_INTERNAL_KEY"].encode("utf-8")
    app = FastAPI()

    @app.middleware("http")
    async def check_internal_key(request: Request, call_next):
        if request.url.path != "/health":
            sent = request.headers.get("X-Internal-Key", "").encode("utf-8")
            if not hmac.compare_digest(sent, internal_key):
                return JSONResponse({"code": "UNAUTHORIZED"}, status_code=401)
        return await call_next(request)

    @app.get("/health")
    def health():
        return {"status": "ok"}

    return app
