# 배포용 AI 서버 이미지 (FR-AI-01.11). 테스트는 GitHub CI(ai.yml)가 돌리므로 여기서는 실행할 것만 넣는다.
# 금액 정규식이 원자 그룹 (?>…)을 써서 Python 3.11 이상이 필요하다. README 기준 3.12 (정한 것 56).
FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
RUN useradd --system --create-home ai
WORKDIR /app
# 라이브러리를 먼저 받아 둔다. 코드만 바뀌면 이 단계는 다시 하지 않는다.
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app app
COPY bid_rag bid_rag
COPY prespec_rag prespec_rag
# 색인·내려받은 문서는 이름 있는 볼륨(/data)에 둔다
RUN mkdir /data && chown ai /data
ENV AI_DATA_DIR=/data
USER ai
EXPOSE 8000
CMD ["uvicorn", "app.main:create_app", "--factory", "--host", "0.0.0.0", "--port", "8000"]
