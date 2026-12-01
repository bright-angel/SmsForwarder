import time

from fastapi.testclient import TestClient

import app as module

client = TestClient(module.app)
module._cache.clear()


def reset():
    module._cache.clear()
    module.TOKEN = ""


def test_response_envelope():
    reset()
    r = client.post("/webhook/sms", json={"content": "统一响应体"})
    body = r.json()
    assert body["code"] == 0
    assert body["message"] == "ok"
    assert "id" in body["data"]

    r = client.get("/api/sms/latest", params={"keyword": "不存在的关键字"})
    assert r.status_code == 404
    body = r.json()
    assert body["code"] == 404
    assert body["data"] is None
    assert body["message"] == "no matching sms in the last 5 minutes"


def test_receive_and_query_one():
    reset()
    r = client.post(
        "/webhook/sms",
        json={"from": "138****8000", "content": "您的验证码是 123456", "simSlot": 0},
    )
    assert r.json()["code"] == 0

    body = client.get("/api/sms/latest", params={"keyword": "验证码"}).json()
    assert body["code"] == 0
    assert body["data"]["content"] == "您的验证码是 123456"
    assert body["data"]["sender"] == "138****8000"


def test_query_returns_only_latest_match():
    reset()
    for content in ["取件码 A", "验证码 B", "验证码 C"]:
        client.post("/webhook/sms", json={"content": content, "timestamp": 1})
    body = client.get("/api/sms/latest", params={"keyword": "验证码"}).json()
    assert body["data"]["content"] == "验证码 C"


def test_expired_message_is_ignored():
    reset()
    client.post("/webhook/sms", json={"content": "过期内容"})
    module._cache[0].received_at = time.time() - module.TTL_SECONDS - 1
    r = client.get("/api/sms/latest")
    assert r.status_code == 404
    assert r.json()["code"] == 404


def test_token_required():
    reset()
    module.TOKEN = "secret"
    r = client.post("/webhook/sms", json={"content": "带令牌"})
    assert r.status_code == 401
    assert r.json() == {"code": 401, "message": "invalid token", "data": None}

    assert client.post(
        "/webhook/sms", params={"token": "secret"}, json={"content": "带令牌"}
    ).json()["code"] == 0
    assert client.get("/api/sms/latest").status_code == 401
    assert client.get("/api/sms/latest", params={"token": "secret"}).json()["code"] == 0
