"""短信 Webhook 接收与查询服务。

- POST /webhook/sms          接收安卓端自定义 Webhook 推送
- GET  /api/sms/latest       按关键字查询最近 5 分钟内最新的一条短信
- GET  /health               健康检查

统一响应体：{"code": 0, "message": "ok", "data": ...}；
错误同样的结构，code 为 HTTP 状态码，data 为 null。仅内存缓存，重启即清空。
"""

from __future__ import annotations

import asyncio
import os
import time
import uuid
from typing import Annotated

from fastapi import FastAPI, Header, Query, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field

TTL_SECONDS = int(os.getenv("SMS_TTL_SECONDS", "300"))
MAX_ITEMS = int(os.getenv("SMS_MAX_ITEMS", "1000"))
TOKEN = os.getenv("WEBHOOK_TOKEN", "").strip()

app = FastAPI(title="SMS Webhook Receiver", version="1.0")


class ApiError(Exception):
    def __init__(self, status: int, message: str):
        self.status = status
        self.message = message


def ok(data: object) -> dict:
    return {"code": 0, "message": "ok", "data": data}


def fail(status: int, message: str) -> JSONResponse:
    return JSONResponse(
        status_code=status,
        content={"code": status, "message": message, "data": None},
    )


@app.exception_handler(ApiError)
async def api_error_handler(_: Request, exc: ApiError) -> JSONResponse:
    return fail(exc.status, exc.message)


class SmsPayload(BaseModel):
    """与安卓端 custom webhook 的 JSON 字段保持一致。"""

    model_config = ConfigDict(populate_by_name=True)

    type: str = "sms"
    slot: str | None = None
    sim_slot: int | None = Field(default=None, alias="simSlot")
    sender: str | None = Field(default=None, alias="from")
    content: str = ""
    timestamp: int | None = None
    text: str | None = None


class StoredSms(BaseModel):
    id: str
    slot: str | None
    sender: str | None
    content: str
    text: str | None
    timestamp: int
    received_at: float


_cache: list[StoredSms] = []
_lock = asyncio.Lock()


def _check_token(provided: str | None) -> None:
    if TOKEN and provided != TOKEN:
        raise ApiError(401, "invalid token")


def _prune(now: float) -> None:
    """移除过期记录。调用前需持有 _lock。"""
    expired = now - TTL_SECONDS
    _cache[:] = [item for item in _cache if item.received_at > expired]


@app.get("/health")
async def health() -> dict:
    return ok({"status": "ok", "ttl_seconds": TTL_SECONDS, "cached": len(_cache)})


@app.post("/webhook/sms")
async def receive_sms(
    payload: SmsPayload,
    token: Annotated[str | None, Query(description="WEBHOOK_TOKEN")] = None,
) -> dict:
    """接收短信。安卓端把 token 直接拼在 Webhook URL 查询参数里即可。"""
    _check_token(token)
    now = time.time()
    record = StoredSms(
        id=uuid.uuid4().hex[:12],
        slot=payload.slot,
        sender=payload.sender,
        content=payload.content,
        text=payload.text,
        timestamp=payload.timestamp or int(now * 1000),
        received_at=now,
    )
    async with _lock:
        _prune(now)
        if len(_cache) >= MAX_ITEMS:
            _cache.pop(0)
        _cache.append(record)
    return ok({"id": record.id})


@app.get("/api/sms/latest")
async def latest_sms(
    keyword: Annotated[str, Query(description="关键字，留空返回最新一条")] = "",
    token: Annotated[str | None, Query()] = None,
    x_token: Annotated[str | None, Header(alias="X-Token")] = None,
) -> dict:
    """返回最近 5 分钟内最新的一条命中短信；每次最多一条。"""
    _check_token(token or x_token)
    now = time.time()
    needle = keyword.strip().lower()
    async with _lock:
        _prune(now)
        for item in reversed(_cache):
            haystack = f"{item.content}\n{item.text or ''}".lower()
            if needle and needle not in haystack:
                continue
            return ok({
                "id": item.id,
                "sender": item.sender,
                "slot": item.slot,
                "content": item.content,
                "timestamp": item.timestamp,
                "age_seconds": round(now - item.received_at, 1),
            })
    raise ApiError(404, "no matching sms in the last 5 minutes")
