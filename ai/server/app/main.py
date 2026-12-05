from collections.abc import Mapping

from fastapi import FastAPI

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


def create_app(env: Mapping[str, str] | None = None) -> FastAPI:
    raise NotImplementedError
