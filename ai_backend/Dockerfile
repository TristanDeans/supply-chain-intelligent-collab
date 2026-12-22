# AI 服务：FastAPI + LangGraph，监听 8300
FROM python:3.11-slim

WORKDIR /app

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    TZ=Asia/Shanghai

COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

EXPOSE 8300
CMD ["python", "-m", "uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8300", "--loop", "asyncio"]
