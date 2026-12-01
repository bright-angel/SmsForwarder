import time

from fastapi.testclient import TestClient

import app as module

client = TestClient(module.app)
module._cache.clear()


def reset():
    module._cache.clear()
    module.TOKEN = ""


def test_receive_and_query_one():
    reset()
    r = client.post(
        "/webhook/sms",
        json={"from": "138****8000", "content": "您的验证码是 123456", "simSlot": 0},
    )
    assert r.status_code == 200
    assert r.json()["ok"] is True

    r = client.get("/api/sms/latest", params={"keyword": "验证码"})
    assert r.status_code == 200
    body = r.json()
    assert body["found"] is True
    assert body["content"] == "您的验证码是 123456"


def test_query_returns_only_latest_match():
    reset()
    for content in ["取件码 A", "验证码 B", "验证码 C"]:
        client.post("/webhook/sms", json={"content": content, "timestamp": 1})
    body = client.get("/api/sms/latest", params={"keyword": "验证码"}).json()
    assert body["content"] == "验证码 C"


def test_expired_message_is_ignored():
    reset()
    client.post("/webhook/sms", json={"content": "过期内容"})
    module._cache[0].received_at = time.time() - module.TTL_SECONDS - 1
    r = client.get("/api/sms/latest")
    assert r.status_code == 404


def test_token_required():
    reset()
    module.TOKEN = "secret"
    assert client.post("/webhook/sms", json={"content": "带令牌"}).status_code == 401
    assert client.post(
        "/webhook/sms", params={"token": "secret"}, json={"content": "带令牌"}
    ).status_code == 200
    assert client.get("/api/sms/latest").status_code == 401
    assert client.get(
        "/api/sms/latest", params={"token": "secret"}
    ).status_code == 200
