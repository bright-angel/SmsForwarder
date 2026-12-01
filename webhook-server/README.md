# 短信 Webhook 接收平台（FastAPI）

配合安卓端的「自定义 Webhook」渠道使用：接收短信、在内存中保留最近 5 分钟，提供按关键字查询最新一条短信的接口。每次查询最多返回一条。

## 启动

Docker Compose（最小部署）：

```bash
cd webhook-server
WEBHOOK_TOKEN=your-token docker compose up -d --build
```

本地开发：

```bash
pip install -r requirements.txt
WEBHOOK_TOKEN=your-token uvicorn app:app --host 0.0.0.0 --port 8000 --reload
```

环境变量（可选）：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `WEBHOOK_TOKEN` | 空 | 非空时，写入和查询都必须携带该令牌 |
| `SMS_TTL_SECONDS` | `300` | 短信缓存时长（秒），固定为最近 5 分钟 |
| `SMS_MAX_ITEMS` | `1000` | 内存最多保留条数，超出丢弃最旧的 |

## 安卓端配置

「渠道」页新建「自定义 Webhook」，地址填：

```
http://<服务器IP>:8000/webhook/sms?token=your-token
```

安卓端会 POST 如下 JSON（手机号已由客户端脱敏）：

```json
{
  "type": "sms",
  "slot": "SIM1",
  "simSlot": 0,
  "from": "138****8000",
  "content": "您的验证码是 123456",
  "timestamp": 1733011200000,
  "text": "短信转发 · SIM1\n号码：138****8000\n内容：您的验证码是 123456"
}
```

## 查询接口

```bash
# 按关键字取最新一条（推荐用 Header 传 token）
curl -H "X-Token: your-token" \
  "http://<服务器IP>:8000/api/sms/latest?keyword=验证码"

# 也可以用查询参数传 token
curl "http://<服务器IP>:8000/api/sms/latest?keyword=验证码&token=your-token"
```

所有接口统一使用 JSON 响应体：`{"code": 0, "message": "ok", "data": ...}`；出错时 `code` 等于 HTTP 状态码，`data` 为 `null`。

成功响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": "a1b2c3d4e5f6",
    "sender": "138****8000",
    "slot": "SIM1",
    "content": "您的验证码是 123456",
    "timestamp": 1733011200000,
    "age_seconds": 12.4
  }
}
```

命中不到时返回 HTTP `404`，响应体同样是 JSON：

```json
{
  "code": 404,
  "message": "no matching sms in the last 5 minutes",
  "data": null
}
```

令牌错误返回 HTTP `401`，结构相同（`message` 为 `invalid token`）。
- `keyword` 留空时返回最新一条短信。
- 匹配范围包括 `content` 和 `text`，大小写不敏感。
- 每次调用只返回一条；不会删除缓存，重复查询会得到同一条，直到有更新短信或被 5 分钟过期清理。

健康检查：`GET /health`。

## 测试

```bash
python -m pytest -q tests/test_app.py
```
