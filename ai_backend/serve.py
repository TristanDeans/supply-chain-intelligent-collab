"""Windows 本机启动入口。

uvicorn 0.58 的 loop factory 会忽略事件循环策略，而 psycopg（LangGraph 检查点）
不能用 ProactorEventLoop，所以这里自己用 SelectorEventLoop 跑 Server.serve()。
"""

import asyncio
import sys

import uvicorn

from config.settings import settings


def main() -> None:
    config = uvicorn.Config("main:app", host="127.0.0.1", port=settings.server_port, loop="asyncio")
    server = uvicorn.Server(config)
    if sys.platform == "win32":
        asyncio.run(server.serve(), loop_factory=asyncio.SelectorEventLoop)
    else:
        asyncio.run(server.serve())


if __name__ == "__main__":
    main()
