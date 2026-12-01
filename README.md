# 短信转发器（Android）

一个精简的安卓短信转发器：按「卡槽 + 关键字」匹配短信，并推送到钉钉机器人或自定义 Webhook。规则与渠道持久化保存，支持前台常驻服务与开机自启。

参考实现：<https://github.com/pppscn/SmsForwarder>，本项目只取核心短信转发链路，代码与界面尽量保持最小。

## 功能

- **转发规则**：名称、适用卡槽（任意卡 / SIM1 / SIM2）、关键字（逗号分隔，任一命中；留空表示全部）、绑定渠道、启停、增删改。
- **通知渠道**：钉钉群自定义机器人（支持 token 或完整 Webhook 地址、可选加签密钥）或自定义 Webhook；启停、增删改、一键测试。
- **常驻服务**：前台通知保活、开机自动恢复；静态广播 + 前台服务动态注册双通道接收，兼容小米/澎湃 OS 等国产 ROM。
- **持久化**：Room 数据库，规则与渠道多对多关联，最近 50 条收发记录可查。
- **隐私脱敏**：转发内容与日志中的手机号统一掩码（如 `138****8000`），关键字匹配仍使用原始内容。
- **配套接收端**：`webhook-server/` 提供 FastAPI 接收平台，缓存最近 5 分钟短信，支持按关键字查询最新一条，可用 Docker Compose 最小部署。

## 目录结构

```
app/src/main/kotlin/com/example/smsforwarder/
├── MainActivity.kt          # 页面入口与权限申请
├── SmsForwarderApp.kt       # 全局 Repository 入口
├── data/                    # Room 实体、DAO、Repository（匹配逻辑）
├── sms/                     # 短信接收、卡槽识别、Webhook 发送
├── service/                 # 前台服务、开机启动
├── ui/                      # Compose 页面与 ViewModel
└── util/                    # SharedPreferences、权限工具
webhook-server/              # FastAPI 接收端 + Dockerfile + docker-compose.yml
```

## 构建

使用 Android Studio（Hedgehog 及以上）打开本目录，JDK 17，Gradle Wrapper 已包含。或使用命令行：

```bash
./gradlew assembleDebug
```

`compileSdk 34 / minSdk 23 / targetSdk 34`，Kotlin 1.9.24 + KSP + Jetpack Compose + Room。插件与依赖仓库已统一配置为阿里云镜像（`gradle-plugin` / `google` / `central` / `public`）。

已在本机验证：JDK 21 + Gradle Wrapper 8.7 + Android SDK 34，`./gradlew :app:assembleDebug` 编译成功，产出 `app/build/outputs/apk/debug/app-debug.apk`。首次在其它环境打开时需要用本机 SDK 路径更新 `local.properties`。

## 使用

1. 首次进入「服务」页，点击「授予短信与通知权限」（需同时允许「接收短信」「读取短信」「通知」），再打开「常驻转发服务」开关。服务页底部「最近记录」可确认是否真的收到短信。
2. 「渠道」页新建渠道：
   - 钉钉机器人：填入 Webhook 完整地址或仅 `access_token`；若机器人启用了加签，填入密钥。
   - 自定义 Webhook：填入完整 URL，服务端会收到 JSON：`type / slot / simSlot / from / content / timestamp / text`。
3. 「规则」页新建规则，选择卡槽、填写关键字、勾选渠道，保存即可。
4. 渠道卡片的「测试」按钮可验证网络与格式是否正确。
5. 若使用自建接收端，见 `webhook-server/README.md`：把渠道地址填为 `http://<主机>:8000/webhook/sms?token=...`，之后用 `/api/sms/latest?keyword=...` 取最近一条命中短信。

## 小米 / 澎湃 OS 专项说明

国产 ROM 经常不向非默认短信应用发送静态注册的 `SMS_RECEIVED`，因此本项目有三重接收通道：清单静态广播、前台服务动态广播、短信库 `ContentObserver` 变化监听（需 `READ_SMS`）。三路内容会去重，不会重复转发。若仍无法转发，请按顺序检查：

1. 系统设置 → 应用设置 → 应用管理 → 本应用 → 权限：允许「接收短信」「读取短信」「通知」。
2. 自启动：开启；省电策略选择「无限制」；最近任务中锁定应用，避免后台被清理。
3. 联网控制 / 网络助手：允许本应用使用 WLAN 和移动数据（含后台）。
4. 关闭系统「短信验证码安全防护 / 智能识别验证码」后重试。
5. 发一条短信后查看应用「服务」页的「最近记录」：若出现「收到短信」说明接收正常，接下来排查规则或 Webhook；若没有记录，说明系统仍未下发广播，需要在上述系统设置里继续放行。
6. **不要**把本应用设为默认短信应用：它不是完整短信客户端，接管后系统短信可能无法正常写入与提醒。

## 说明与限制

- 卡槽识别优先使用广播中的 `slot` 字段，其次用 `subscription` 通过 `SubscriptionManager` 反查；部分机型不提供这些字段，会回退为 SIM1。可在「服务」页查看当前检测到的 SIM 信息。
- `SMS_DELIVER` 只有默认短信应用能收到；本项目刻意不申请默认短信角色，主要依赖动态注册的 `SMS_RECEIVED`。
- 转发出去的 `from`、`content` 以及本地记录中的手机号都会脱敏；如服务端需要原号，请自行调整 `util/Privacy.kt`。
- 前台服务在 Android 14 使用 `specialUse` 类型并声明了用途；若上架应用商店需按商店政策调整服务类型。
- 网络请求为同步 HTTP POST（8 秒超时），在 IO 协程中执行；自定义 Webhook 若使用 HTTP 明文，已开启 `usesCleartextTraffic`。生产环境建议使用 HTTPS。
