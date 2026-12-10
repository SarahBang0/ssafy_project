# AI 서버

공공입찰 알리미의 AI 기능을 맡는 내부용 Python(FastAPI) 서버다. 백엔드만 `X-Internal-Key`로 호출한다.

## 준비

```
py -3.12 -m venv .venv
.venv/Scripts/python -m pip install -r requirements-dev.txt
```

macOS·Linux는 `python3.12 -m venv .venv`로 만들고, 아래 명령의 `.venv/Scripts/python`을 `.venv/bin/python`으로 바꾼다.

## 테스트

GMS·네트워크·DB 없이 돈다.

```
.venv/Scripts/python -m pytest -q
```

## 로컬 실행

필수 환경변수를 설정한 뒤 실행한다. 하나라도 비어 있으면 서버가 켜지지 않고 빠진 이름만 로그에 남긴다.

```
.venv/Scripts/python -m uvicorn app.main:create_app --factory
```

## 필수 환경변수

`AI_INTERNAL_KEY`, `GMS_KEY`, `GMS_BASE_URL`, `AI_DB_HOST`, `AI_DB_PORT`, `AI_DB_NAME`, `AI_DB_USER`, `AI_DB_PASSWORD`

## 질문 흐름

- `/ask`의 `targetType: PRE_SPEC` → `app/prespec_adapter.py` → `prespec_rag/` ([README](prespec_rag/README.md))
- `/ask`의 `targetType: BID` → `app/bid_adapter.py` → `bid_rag/` ([README](bid_rag/README.md)). 저장 폴더는 `AI_DATA_DIR/bid`
