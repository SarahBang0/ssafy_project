import hmac
import logging
import os
import re
import time
from collections.abc import Callable, Mapping

from fastapi import FastAPI, Request
from fastapi.concurrency import run_in_threadpool
from fastapi.responses import JSONResponse

from app.bid_adapter import BidAdapter, DocUnavailable
from app.db import TargetReader, connect_from_env
from app.prespec_adapter import PrespecAdapter
from app.rag import NO_CITATION_NOTICE, Citation, RagFn, RagResult, TargetNotFound

logger = logging.getLogger(__name__)

TARGET_TYPES = ("BID", "PRE_SPEC")
SUMMARY_CONTENT_FIELDS = ("qualification", "amount", "evaluation", "schedule")
SUMMARY_FIELDS = SUMMARY_CONTENT_FIELDS + ("amountText", "closeText")


def _parse_ask(body) -> tuple[str, str, str] | None:
    if not isinstance(body, dict):
        return None
    target_type = body.get("targetType")
    target_no = body.get("targetNo")
    question = body.get("question")
    if target_type not in TARGET_TYPES:
        return None
    if not isinstance(target_no, str) or not 1 <= len(target_no) <= 40:
        return None
    if not isinstance(question, str) or not 1 <= len(question.strip()) <= 500:
        return None
    return target_type, target_no, question.strip()


def _build_response(result) -> dict:
    if not isinstance(result, RagResult):
        raise TypeError("invalid rag result")
    if not isinstance(result.answer, str):
        raise TypeError("invalid answer")
    if result.doc_notice is not None and not isinstance(result.doc_notice, str):
        raise TypeError("invalid doc_notice")
    if not isinstance(result.citations, list) or not all(
        isinstance(c, Citation) for c in result.citations
    ):
        raise TypeError("invalid citations")
    citations = [
        {"n": i, "title": c.title, "location": c.location, "url": c.url}
        for i, c in enumerate(result.citations, start=1)
    ]
    return {
        "answer": result.answer,
        "citations": citations,
        "notice": None if citations else NO_CITATION_NOTICE,
        "docNotice": result.doc_notice,
    }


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


def _enable_app_logs() -> None:
    # uvicorn은 자기 로거만 설정해서, 그대로 두면 app.* 의 INFO(요청 로그)가 버려진다
    app_logger = logging.getLogger("app")
    app_logger.setLevel(logging.INFO)
    if not logging.getLogger().handlers and not app_logger.handlers:
        handler = logging.StreamHandler()
        handler.setFormatter(logging.Formatter("%(asctime)s %(levelname)s %(name)s: %(message)s"))
        app_logger.addHandler(handler)


def create_app(
    env: Mapping[str, str] | None = None,
    *,
    bid_rag: RagFn | None = None,
    prespec_rag: RagFn | None = None,
    prespec_checklist: Callable[[str], dict] | None = None,
    bid_qualification: Callable[[str, dict, dict], dict] | None = None,
    bid_summary: Callable[[str, str, dict], dict] | None = None,
    bid_change_note: Callable[[str, str, list, list], dict] | None = None,
) -> FastAPI:
    _enable_app_logs()
    if env is None:
        env = os.environ
    missing = [n for n in REQUIRED_ENV if not (env.get(n) or "").strip()]
    if missing:
        message = "필수 환경변수 누락: " + ", ".join(missing)
        logger.error(message)
        raise MissingEnvError(message)

    internal_key = env["AI_INTERNAL_KEY"].encode("utf-8")
    app = FastAPI()
    if bid_rag is None:
        from bid_rag import config as bid_config

        bid_rag = BidAdapter(TargetReader(connect_from_env(env)), data_dir=bid_config.data_dir(env), env=env)
    app.state.bid_rag = bid_rag
    if prespec_rag is None:
        prespec_rag = PrespecAdapter(TargetReader(connect_from_env(env)))
    app.state.prespec_rag = prespec_rag
    if prespec_checklist is None:
        prespec_checklist = getattr(prespec_rag, "checklist", None)
    app.state.prespec_checklist = prespec_checklist
    if bid_qualification is None:
        bid_qualification = getattr(bid_rag, "qualify", None)
    app.state.bid_qualification = bid_qualification
    if bid_summary is None:
        bid_summary = getattr(bid_rag, "summarize", None)
    app.state.bid_summary = bid_summary
    if bid_change_note is None:
        bid_change_note = getattr(bid_rag, "change_note", None)
    app.state.bid_change_note = bid_change_note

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

    @app.post("/ask")
    async def ask(request: Request):
        started = time.monotonic()
        target_type = target_no = "-"

        def finish(code: str, status: int, content: dict):
            ms = int((time.monotonic() - started) * 1000)
            logger.info(
                "ask targetType=%s targetNo=%s result=%s elapsedMs=%d",
                target_type,
                target_no,
                code,
                ms,
            )
            return JSONResponse(content, status_code=status)

        try:
            body = await request.json()
        except Exception:
            body = None
        parsed = _parse_ask(body)
        if parsed is None:
            return finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})
        target_type, target_no, question = parsed

        rag = app.state.bid_rag if target_type == "BID" else app.state.prespec_rag
        try:
            if rag is None:
                raise RuntimeError("rag not configured")
            result = await run_in_threadpool(rag, target_no, question)
            content = _build_response(result)
        except TargetNotFound:
            return finish("TARGET_NOT_FOUND", 404, {"code": "TARGET_NOT_FOUND"})
        except Exception as e:
            logger.error("ask failed: %s", type(e).__name__)
            return finish("AI_FAILED", 500, {"code": "AI_FAILED"})

        return finish("OK", 200, content)

    @app.post("/checklist")
    async def checklist(request: Request):
        started = time.monotonic()
        pre_spec_no = "-"

        def finish(code: str, status: int, content: dict):
            ms = int((time.monotonic() - started) * 1000)
            logger.info("checklist preSpecNo=%s result=%s elapsedMs=%d", pre_spec_no, code, ms)
            return JSONResponse(content, status_code=status)

        try:
            body = await request.json()
        except Exception:
            body = None
        no = body.get("preSpecNo") if isinstance(body, dict) else None
        if not isinstance(no, str) or not 1 <= len(no) <= 40:
            return finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})
        pre_spec_no = no

        try:
            if app.state.prespec_checklist is None:
                raise RuntimeError("checklist not configured")
            content = await run_in_threadpool(app.state.prespec_checklist, pre_spec_no)
        except TargetNotFound:
            return finish("TARGET_NOT_FOUND", 404, {"code": "TARGET_NOT_FOUND"})
        except Exception as e:
            logger.error("checklist failed: %s", type(e).__name__)
            return finish("AI_FAILED", 500, {"code": "AI_FAILED"})

        return finish("OK", 200, content)

    @app.post("/qualification")
    async def qualification(request: Request):
        started = time.monotonic()
        bid_no = "-"

        def finish(code: str, status: int, content: dict):
            ms = int((time.monotonic() - started) * 1000)
            logger.info("qualification bidNo=%s result=%s elapsedMs=%d", bid_no, code, ms)
            return JSONResponse(content, status_code=status)

        try:
            body = await request.json()
        except Exception:
            body = None
        if not isinstance(body, dict):
            return finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})
        no, profile, judgement = body.get("bidNo"), body.get("profile"), body.get("serverJudgement")
        if (not isinstance(no, str) or not 1 <= len(no) <= 40
                or not isinstance(profile, dict) or not isinstance(judgement, dict)):
            return finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})
        bid_no = no

        try:
            if app.state.bid_qualification is None:
                raise RuntimeError("qualification not configured")
            content = await run_in_threadpool(app.state.bid_qualification, bid_no, profile, judgement)
        except TargetNotFound:
            return finish("TARGET_NOT_FOUND", 404, {"code": "TARGET_NOT_FOUND"})
        except Exception as e:
            logger.error("qualification failed: %s", type(e).__name__)
            return finish("AI_FAILED", 500, {"code": "AI_FAILED"})

        return finish("OK", 200, content)

    @app.post("/summary")
    async def summary(request: Request):
        started = time.monotonic()
        bid_no = "-"

        def finish(code: str, status: int, content: dict):
            ms = int((time.monotonic() - started) * 1000)
            logger.info("summary bidNo=%s result=%s elapsedMs=%d", bid_no, code, ms)
            return JSONResponse(content, status_code=status)

        try:
            body = await request.json()
        except Exception:
            body = None
        invalid = lambda: finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})  # noqa: E731
        if not isinstance(body, dict):
            return invalid()
        no, ord_, fields = body.get("bidNo"), body.get("bidOrd"), body.get("fields")
        if (not isinstance(no, str) or not 1 <= len(no) <= 40
                or not isinstance(ord_, str) or not re.fullmatch(r"\d{1,3}", ord_)
                or not isinstance(fields, dict)):
            return invalid()
        normalized = {k: fields.get(k) for k in SUMMARY_FIELDS}
        if not all(v is None or isinstance(v, str) for v in normalized.values()):
            return invalid()
        if not any((normalized[k] or "").strip() for k in SUMMARY_CONTENT_FIELDS):
            return invalid()
        bid_no = no

        try:
            if app.state.bid_summary is None:
                raise RuntimeError("summary not configured")
            content = await run_in_threadpool(app.state.bid_summary, bid_no, ord_, normalized)
        except TargetNotFound:
            return finish("TARGET_NOT_FOUND", 404, {"code": "TARGET_NOT_FOUND"})
        except DocUnavailable:
            return finish("DOC_UNAVAILABLE", 500, {"code": "DOC_UNAVAILABLE"})
        except Exception as e:
            logger.error("summary failed: %s", type(e).__name__)
            return finish("AI_FAILED", 500, {"code": "AI_FAILED"})

        return finish("OK", 200, content)

    @app.post("/change-note")
    async def change_note(request: Request):
        started = time.monotonic()
        bid_no = "-"

        def finish(code: str, status: int, content: dict):
            ms = int((time.monotonic() - started) * 1000)
            logger.info("change-note bidNo=%s result=%s elapsedMs=%d", bid_no, code, ms)
            return JSONResponse(content, status_code=status)

        try:
            body = await request.json()
        except Exception:
            body = None
        invalid = lambda: finish("INVALID_INPUT", 400, {"code": "INVALID_INPUT"})  # noqa: E731
        if not isinstance(body, dict):
            return invalid()
        no, ord_, facts = body.get("bidNo"), body.get("bidOrd"), body.get("facts")
        added = body.get("addedFiles")
        if added is None:
            added = []
        if (not isinstance(no, str) or not 1 <= len(no) <= 40
                or not isinstance(ord_, str) or not re.fullmatch(r"\d{1,3}", ord_)
                or not isinstance(facts, list) or not 1 <= len(facts) <= 30
                or not all(isinstance(f, str) and 1 <= len(f.strip()) and len(f) <= 300 for f in facts)
                or not isinstance(added, list) or len(added) > 10
                or not all(isinstance(f, str) and len(f) <= 200 for f in added)):
            return invalid()
        bid_no = no

        try:
            if app.state.bid_change_note is None:
                raise RuntimeError("change note not configured")
            content = await run_in_threadpool(app.state.bid_change_note, bid_no, ord_, facts, added)
        except TargetNotFound:
            return finish("TARGET_NOT_FOUND", 404, {"code": "TARGET_NOT_FOUND"})
        except DocUnavailable:
            return finish("DOC_UNAVAILABLE", 500, {"code": "DOC_UNAVAILABLE"})
        except Exception as e:
            logger.error("change-note failed: %s", type(e).__name__)
            return finish("AI_FAILED", 500, {"code": "AI_FAILED"})

        return finish("OK", 200, content)

    return app
