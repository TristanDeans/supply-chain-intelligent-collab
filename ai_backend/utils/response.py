from typing import Any


def ok(data: Any = None, message: str = "ok") -> dict[str, Any]:
    """统一成功返回：Java 侧按 code == 0 判定成功，从 data 取数据。"""
    return {"code": 0, "message": message, "data": data}


def fail(message: str, code: int = 500, data: Any = None) -> dict[str, Any]:
    return {"code": code, "message": message, "data": data}
