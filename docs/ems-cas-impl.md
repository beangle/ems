# EMS CAS 实现要点（内部开发参考）

本文面向 **EMS / beangle-ids 的维护与二次开发人员**，说明统一认证（CAS）在代码层面的实现方式、模块划分、配置项与页面定制机制。对接方（业务应用、第三方系统）请参阅 [ems-cas.md](ems-cas.md)。

---

## 1. 整体架构

EMS 的认证能力由 **beangle-ids** 提供 CAS 协议与领域服务，EMS 侧完成 Web 端点、账号存储、策略配置与页面呈现：

- **beangle-ids**：CAS 协议与领域层，提供票据、OAuth 授权码、扫码记录、MFA 挑战等核心服务；不包含 Web Action 和页面模板。
- **EMS portal**：承载 `/cas` 下的登录、退出、授权、扫码、票据校验等 Web Action 与 **FreeMarker 模板**，并绑定 ids 核心服务、账号存储和策略配置。
- **数据层**：Redis 承载 TGT / OAuth 授权码 / 扫码记录等会话态数据；DB 承载用户、第三方应用、OAuthToken 等持久数据。

```
浏览器 / 移动端 / 第三方应用
        │
        ▼
  ┌─────────────┐      调用 CAS 核心服务       ┌──────────────┐
  │  EMS portal  │ ────────────────────────▶  │  beangle-ids │
  │  (/cas 路径)  │    Action/模板/账号/策略    │  票据/OAuth  │
  └─────────────┘                            └──────────────┘
        │
        ▼
   Redis（TGT/授权码/扫码记录缓存） · DB（用户/第三方应用）
```

---

## 2. 模块与绑定

EMS 侧通过 cdi `BindModule` 装配 CAS 能力，四个核心模块：

| 模块 | 职责 |
|------|------|
| `core/cas/DefaultModule.scala` | CAS 入口配置：远程 CAS/LTPA/OpenID 切换、SecurityInterceptor、`CasSetting`、service 白名单、`OAuthServiceImpl` |
| `core/cas/TicketModule.scala` | 票据服务：`DefaultTicketCacheService`、`DefaultTicketRegistry`、`CasServiceImpl`、ST id 生成器、`DefaultQrcodeService`、`EmsCasAppInfoProvider` |
| `core/cas/SeurityModule.scala` | 会话与认证：`DBSessionRegistry`、会话 ID 策略、`DefaultAccountRealm`、`RealmAuthenticator`、`DefaultSecurityContextBuilder`、定时清理器 |
| `core/cas/CredentialModule.scala` | 凭据校验：`DefaultDBCredentialStore` / `DBLdapCredentialChecker` |

CAS Action 位于 `cas/action`，由 `cas/action/DefaultModule.scala` 绑定（LoginAction、SmsLoginAction、LogoutAction、AuthAction、OAuthAction、QrcodeAction、EditAction 等）；票据校验与会话查询 WS 位于 `cas/ws`。

**路由 profile**：`beangle.xml` 中 `org.beangle.ems.cas.action` 映射 `/cas`（`style="seo"`），挂 `web.Interceptor.cas`（SecurityInterceptor）与 `web.Interceptor.hibernate`。`org.beangle.ems.cas.ws`（`ServiceValidateAction`、`SessionAction`）**刻意不挂** SecurityInterceptor：业务应用服务端需匿名调用 `/cas/serviceValidate` 校验 ticket，挂拦截器会使匿名请求被跳转登录/返回 401。`serviceValidate` 的安全性由票据本身保证（一次性、绑定 service）；会话接口使用 `Ems.key` 做 HMAC-SHA256 请求签名。

---

## 3. 密码登录实现要点

- **前端密码封装**：登录页与改密页当前用 CryptoJS AES-ECB 加密密码，key 由 `location.hostname` 取前 16 个字符（不足补 `0`）派生；服务端用 `request.getServerName()` 按同样规则派生后解密，提交 `username` + `?` 前缀密文。`login.key` 不参与这里的密码加密。该做法不能作为真正的传输加密，普通 HTTP 下的可选增强方案见 [ems-login-password-transport.md](ems-login-password-transport.md)。
- **账号校验**：`DefaultDBCredentialStore` 校验 DB 账号；配置 LDAP 时 `DBLdapCredentialChecker` 走外部密码库（同时强制 `passwordReadOnly=true`）。
- **失败锁定**：`LoginRetryService` 按用户名/IP 计数，超过 `maxAuthTries` 锁定 15 分钟。
- **图形验证码**：`login.enableCaptcha` 开启，`CaptchaHelper` 生成/校验。
- **远程统一认证**：`app.xml` 的 `remote/cas|ltpa|openid` 节点决定是否挂 `CasPreauthFilter` / `LtpaPreauthFilter` / `OpenidPreauthFilter`；登录页 `displayLoginSwitch` 控制切换开关。
- **登录成功统一出口**：`LoginHelper.forwardService` 对 service 白名单内目标签发 ST 并 302 回跳；同域成员直接回跳，跨域合法 client 追加 `sessionId` 参数。

---

## 4. 会话与票据实现

- **会话建立**：`WebSecurityManager.login(request, response, token)` 写 TGT cookie（`CookieSessionIdPolicy`，EMS 可定制 `DefaultEmsSessionIdPolicy`）。
- **会话存储**：`DBSessionRegistry`（表 `ems.se_session_infoes`），protobuf 序列化会话/账号/Agent/Profile。
- **会话 WS**：`/cas/session/{id}` 查询、`/{id}/access` 更新访问时间。两者都必须携带 `time` 和 `digest`，签名覆盖操作、会话 id 与时间；服务端拒绝未来时间，并在验签前不访问会话仓库。
- **服务票据**：`DefaultTicketRegistry` 生成一次性 ST（Redis 缓存 `ticket_registry`），`serviceValidate` 校验后即 evict。
- **service 白名单**：`CasSetting.clients`（含 `Ems.base` 与 `app.xml` 注册的 `client/base`），`CasService.isValidClient` 校验。
- **注销**：`/cas/logout` 注销 TGT，`LogoutEvent` 触发 `DefaultTicketRegistry.onEvent` 清除该会话的服务缓存。

---

## 5. OAuth2 授权码实现

采用授权码 + 强制 PKCE（RFC 7636）模式，分层实现：

- **`AbstractOAuthService`（ids）** — 通用逻辑：
  - `generateAuthCode`：校验 `code_challenge` 必传，生成 UUID 授权码，JSON 序列化后存 Redis 缓存 `oauth2_code`（TTL = `codeTTL`，默认 5 分钟）；
  - `exchangeCode`：参数校验 → 取码并 **evict**（一次性）→ 过期/客户端不匹配/PKCE S256 校验 → 委托 `onCodeValidated`；
  - `buildAccessToken`：JWT 签发（`user_id`、`client_id`、`scope`、`jti=sessionId`，TTL = `tokenTTL`）；
  - `verifyPkceS256`：SHA-256 + Base64 URL 无填充编码。
- **`OAuthServiceImpl`（ems）** — 实现抽象钩子：
  - `secret`：直接使用 `Ems.key`（`conf.properties` 的 `key`，即 `EmsEnv` 密钥）作为 JWT 签名密钥；
  - `findClient` / `getAuthResources`：按当前 Domain 查 `ThirdPartyApp` / `User` 角色；
  - `onCodeValidated`：`securityManager.login` 建立无 Cookie 会话（`CookieUtils.DisableCookie=true`）、签发 JWT、`OAuthToken` 落库。
- **令牌持久化**：`OAuthToken`（LongId 实体）记录 token/用户/客户端/scope/有效期，`OAuthTokenCleaner` 定时（每 10 分钟）清理过期记录。

**OAuthAction**（ids）提供三个端点：`authorize`（授权页）、`approve`（确认/拒绝，生成授权码回跳）、`token`（换令牌，直接返回 JSON）。`/cas/oauth` 在 `ProtectedAuthorizer` 白名单中整体放行（action 名精确匹配）：`authorize`/`approve` 是浏览器页面流程，未登录由 action 内部跳转 `/cas/login`；`token` 是业务应用**服务端匿名调用**，挂安全拦截会被跳转/401 导致无法换令牌。

---

## 6. 扫码登录实现与集成

### 6.1 ids 侧实现（已完成）

- **`QrcodeRecord`**：Externalizable 序列化，字段含 `qrcodeId`/`secret`/`service`/`appName`/`status`/`username`/`authToken`/`deviceIp`/`expireAt`；状态机 `pending → scanned → confirmed → consumed`，`pending/scanned/confirmed(未消费) → cancelled`。
- **`DefaultQrcodeService`**：Redis 缓存 `cas_qrcodes` 存放记录，全程不落库；**缓存 TTL 由 `CasSetting.qrcodeExpireSeconds` 决定**（默认 180 秒），`create` 时 `QrcodeRecord.expireAt` 使用同一配置值；`create`/`get`/`markScanned`/`confirm`（生成一次性 authToken）/`reject`（置 cancelled）/`consume`（匹配后置 consumed）。**过期判定完全依赖 Redis key 的物理 TTL**（`get` 不做逻辑过期检查，`QrcodeRecord.expireAt` 仅作展示），避免与物理 TTL 不同步导致"已失效但 key 仍在"。
- **`QrcodeAction`**：七个端点 `create`/`stream`/`status`/`scan`/`confirm`/`cancel`/`login`；依赖 `WebSecurityManager`、`TicketRegistry`（构造器）与 `casSetting`、`casService`、`qrcodeService`、`appInfoProvider`、`securityContextBuilder`（字段注入）；写操作 `confirm`/`cancel` 经 `CsrfDefender` 校验；`create`/`status` 为 JSON 接口，`stream` 为 SSE 长连接（`SseWriter`，同步阻塞轮询 Redis + 命名事件推送，工作方式见 §6.1.1）；三者均在方法内动态回显 `Origin` 并允许凭据（`addCorsHeaders`，与 `AuthAction` 一致）以支持跨域调用。
- **`CasAppInfoProvider`**：确认页应用名提供接口，由部署方实现（ems 用 `EmsCasAppInfoProvider`，按 `App.name` 精确匹配）。`appInfoProvider` 无法识别应用名时视为**非法应用**，直接渲染错误页，不做兜底；错误页同时携带 `service` 变量展示具体地址。
- **错误页 `error.ftl`**：`QrcodeAction` 在 `scan`/`confirm`/`cancel` 解析不到应用、以及 `login` 的 service 非法等分支，均 `put("service", ...)` 后 `forward("error")`；模板在 `service??` 存在时以 `<code>` 展示请求的服务地址。

### 6.1.1 SSE 订阅（stream）工作方式

`stream` 端点是扫码登录设备侧的状态订阅通道（`GET /cas/qrcode/stream?qrcodeId&secret`），以 **SSE（Server-Sent Events）** 替代轮询 `status`。实现采用与 `CetImportAction.logStream` 相同的**同步阻塞模式**，不依赖 Servlet 异步：

- **连接建立**：`ActionContext.current.response` 包一层 `SseWriter`，`start()` 写 `text/event-stream;charset=UTF-8`、`Cache-Control: no-cache`、`Connection: keep-alive` 头；入口先 `addCorsHeaders`（与 `create`/`status` 一致），使跨域 `EventSource` 可用。连接建立时**立即校验记录存在性与 secret**：记录不存在或 secret 不匹配，直接推送 `expired` 事件并 `complete()` 关闭，与 `status` 的鉴权语义一致（不泄露登录进度）。
- **推送循环**：合法连接进入 `while` 循环，**同步占用容器工作线程**（单连接占一线程，最多存活至二维码 TTL，默认 180 秒）：
  - 每轮 `qrcodeService.get(qrcodeId)` 读一次 Redis（TTL 判定天然由 Redis key 物理过期完成）；
  - 状态**与上次不同才推送**命名事件（`pending`/`scanned`/`confirmed`/`cancelled`/`expired`），避免重复事件刷屏；`confirmed` 时 payload 附 `authToken`；
  - `confirmed`/`cancelled` 为终态：推送后置 `closed`，退出循环并 `complete()` 关闭连接；
  - 无状态变化时计数空闲秒数，**每 15 秒 `sse.ping()` 一次注释行**，保持连接活跃并探测客户端断开；
  - 每轮末尾 `Thread.sleep(1000)` 控制查询频率（1 次/秒，远低于设备端 2~3 秒轮询的开销）。
- **断开检测**：`sse.onError` 置 `closed`；推送写失败抛 `IOException` 被 catch 后退出循环。连接关闭路径统一走 `sse.complete()`（幂等）。
- **与 `status` 的关系**：`status` 端点保留作降级/调试（单次查询语义，响应结构与 `stream` 事件 data 一致），二者鉴权、状态取值完全对齐，设备端可自由切换。

> **代价说明**：`stream` 采用同步阻塞，一个二维码订阅连接占用一个容器线程直到终态/断开。扫码登录是低频低并发场景（单设备一张码、TTL 短），可接受；若未来需要承载大量长连接，可改为 Servlet 异步 + 独立推送线程（需 webmvc 支持 `AsyncContext`），当前不引入该复杂度。

### 6.2 ems 集成步骤（已完成）

前置依赖：`beangle-ids` 升级到包含 Qrcode 相关类的版本（当前 `4.5.7-SNAPSHOT`，`project/Build.scala` 中 `beangle_ids` 依赖已指向该版本）。

1. **绑定二维码服务** — `core/cas/TicketModule.scala`：
   ```scala
   bind(classOf[DefaultQrcodeService]).constructor(ref("redis.Factory"))
   ```
2. **绑定扫码 Action** — `cas/action/DefaultModule.scala`：
   ```scala
   bind(classOf[QrcodeAction])
   ```
3. **实现并绑定应用信息提供者** — `EmsCasAppInfoProvider`（`portal/.../core/cas/service/EmsCasAppInfoProvider.scala`），实现 `CasAppInfoProvider`，按本域 `App.name` 精确匹配设备创建二维码时传入的 `name`，返回 `App.title`（缺省 `App.name`）、`App.logoUrl`、`App.base` 作为确认页展示信息；在 `core/cas/TicketModule.scala` 一并绑定。
4. **放行匿名端点** — `core/cas/DefaultModule.scala` 的 `ProtectedAuthorizer` 白名单加入 `/cas/qrcode`（放行整个扫码 action，与 `localLogin`、`smsLogin`、`authLogin` 合并）。注意：`ProtectedAuthorizer` 按 **action 名**精确匹配（`MvcRequestConvertor` 生成 `resource=action.name`），不能精确到方法级路径；`scan`/`confirm`/`cancel` 在 action 内部自行校验会话并跳转登录、写操作另有 CSRF 校验，整体放行安全。
5. **提供扫码页面模板** — `portal/src/main/resources/org/beangle/ems/cas/action/qrcode/` 下 `scan.ftl`（确认页，含向 `/cas/qrcode/confirm` 的确认 POST 表单与向 `/cas/qrcode/cancel` 的拒绝 POST 表单，CSRF 校验走 `CSRF_TOKEN` cookie）、`confirmed.ftl`、`cancelled.ftl`（拒绝成功提示页）、`error.ftl`。
6. **配置** — `CasSetting` 已含 `qrcodeExpireSeconds`（默认 180）与 `enableQrcodeLogin`（默认 true），一般无需额外配置。

**验证清单**：create 返回四字段 → 手机打开 scanUrl 状态变 `scanned` → 确认后轮询到 `confirmed`+`authToken` → 设备 login 302 回 service?ticket → serviceValidate 通过 → 二次消费 authToken 失败。

---

## 7. 页面与模板定制

### 7.1 模板清单

| 模板（`org/beangle/ems/cas/action/` 下） | 端点 |
|------|------|
| `login/index.ftl`、`login/success.ftl` | `/cas/login` |
| `smsLogin/index.ftl`、`smsLogin/success.ftl` | `/cas/sms-login` |
| `oAuth/authorize.ftl`、`oAuth/error.ftl` | `/cas/oauth/authorize` |
| `edit/index.ftl`、`edit/success.ftl` | `/cas/edit` 改密 |
| `qrcode/scan.ftl`、`confirmed.ftl`、`cancelled.ftl`、`error.ftl` | `/cas/qrcode/*`（ems 已提供） |

### 7.2 模板解析规则

模板按 **`HierarchicalTemplateResolver`** 加载：从 Action 类全限定名映射资源路径（FULL_VIEWPATH），并沿类继承链向上查找，因此 ems 侧以相同包路径放置模板即可覆盖 ids 内置模板。

### 7.3 客户自定义页面（template_path 覆盖）

`template_path` 配置（`ContextFreemarkerConfigurator`）是**逗号分隔的模板加载器列表**，`MultiTemplateLoader` 按声明顺序优先命中：

- `class://` — 类路径（默认，含 ids 与 ems 内置模板）；
- `file:///path/to/templates` — 文件系统目录；
- `webapp:///WEB-INF/templates` — Web 应用目录。

部署方在 `template_path` **前面追加** `file://` 路径即可覆盖同名模板（如 `login.ftl`），**无需重编译**：

```xml
<property name="template_path" value="file:///opt/ems/custom-templates,class://"/>
```

自定义模板放置到 `file:///opt/ems/custom-templates/org/beangle/ems/cas/action/login/index.ftl` 即覆盖内置登录页。

### 7.4 登录设置

登录、短信登录和二次验证页面通过公开 JSON 获取品牌信息和登录能力：

```text
GET /api/platform/login/settings?format=json
```

```json
{
  "systemName": "教学服务系统",
  "systemCode": "urp",
  "systemLogoUrl": "https://example.org/system.png",
  "org": {
    "name": "示例大学",
    "shortName": "示例",
    "logoUrl": "https://example.org/org.png",
    "wwwUrl": "https://example.org"
  },
  "login": {
    "remote": {"enabled": false, "showSwitch": false},
    "sms": {"enabled": false},
    "qrcode": {"enabled": true},
    "captcha": {"enabled": false},
    "mfa": {"enabled": false, "methods": ["totp"]}
  }
}
```

品牌数据与 `domain.json` 同源，来自 `DomainService`；登录能力来自 `CasSetting` 和 `MfaPolicyProvider`。该接口匿名可访问并按 15 秒缓存，因为它只暴露配置，不生成验证码。登录页和组织角标使用组织 logo，组织 logo 不可用时回退系统 logo。

独立前端在 `login.captcha.enabled=true` 时再请求验证码资源：

```text
GET /api/platform/login/settings/captcha?format=json
```

返回 `imageUrl` 和 `checkUrl`，同时写入当前会话的 `CAPTCHA_ID` Cookie。该接口不能缓存；验证码图片地址可用时间戳追加查询参数来刷新。

---

## 8. 配置项（CasSetting）

| 配置键 | 说明 | 默认 |
|--------|------|------|
| `login.enableCaptcha` | 启用图形验证码 | false |
| `login.forceHttps` | 强制 HTTPS | false |
| `login.displayLoginSwitch` | 显示本地/远程登录切换 | false |
| `login.key` | CSRF、MFA 等内部用途密钥；不参与密码传输加密 | Ems.base |
| `login.origin` | CSRF 允许来源 | Ems.base |
| `login.checkPasswordStrength` | 校验密码强度 | true |
| `login.passwordReadOnly` | 密码只读（走远程认证） | false |
| `login.enableSmsLogin` | 启用短信登录 | false |
| `login.mfa.enabled` | 提供二次验证能力 | 有 `<mfa>` 时为 true，否则 false |
| `login.mfa.required` | 强制所有用户使用二次验证，忽略用户偏好 | false |
| `login.mfa.methods` | 允许的第二因素，逗号分隔 | totp |
| `login.remoteLoginUrl` / `login.remoteLogoutUrl` | 远程统一认证地址 | 无 |
| `qrcodeExpireSeconds` | 扫码票据有效期 | 180 |
| `oauth.secret` | OAuth JWT 签名密钥（`OAuthServiceImpl` 直接取 `Ems.key`，即 `conf.properties` 的 `key`） | 无独立配置 |

配置来源：`core/cas/DefaultModule.scala` 从部署配置文件的 `config/login` 节点读取（`Config.Provider`），缺省用 `Ems.base`。二次验证与 `enableSmsLogin` 一样是部署级配置，不在管理后台持久化：

```xml
<config>
  <login enableSmsLogin="false">
    <mfa methods="totp,sms,webauthn" required="false"/>
  </login>
</config>
```

存在 `<mfa>` 元素即提供二次验证能力，省略 `enabled` 时默认为 `true`；需要关闭时显式写 `enabled="false"`。没有 `<mfa>` 元素则完全不提供。`methods` 接受 `totp`、`sms`、`webauthn`；启用时若没有有效方式，或配置了未知方式，启动阶段会直接报配置错误。`webauthn` 还要求 `Ems.base` 是 `https` 域名且不带端口，`cas`、`portal` 与 `base` 同源；不满足时从有效方式中移除并记录原因，若过滤后没有可用方式且 `required="true"`，启动直接失败。

`required` 区分两种模式：

- `required="false"`（默认）：系统只提供能力，用户通过头像菜单的“设置”自行开启；用户意愿保存在 `usr_users.mfa_enabled`，TOTP 绑定成功或短信开启成功后置为 true。
- `required="true"`：所有用户登录都必须完成二次验证，不再读取用户偏好。账户没有任何可用二次因素时，登录页提供首次 TOTP/WebAuthn 绑定；账户已有任一可用因素（TOTP、短信或 WebAuthn）后，登录页只允许验证该因素，新增设备必须登录后在自助页添加。用户自助页不能关闭。

`required="true"` 必须同时 `enabled="true"`，否则启动阶段报配置错误。短信没有绑定物，因此不能再用“是否存在 TOTP 凭证”代替用户意愿，统一以 `usr_users.mfa_enabled` 判断。
验证器 App 中显示的签发者固定取业务系统标题，不单独配置。

---

## 9. 安全实现要点

- **CSRF**：`CsrfDefender` 校验（token + origin），用于登录/扫码确认等写操作。
- **一次性票据**：ST、OAuth 授权码、扫码 `authToken` 均消费即失效。
- **PKCE 强制**：OAuth 流程不接收无 `code_challenge` 的授权请求。
- **service 白名单**：登录回跳目标需在 `clients` 白名单内，防止开放重定向。
- **失败锁定**：密码/短信验证码错误超过阈值锁定 15 分钟。
- **会话隔离**：扫码登录的设备会话独立建立，不携带手机端会话上下文。
- **密钥管理**：OAuth JWT 签名密钥取 `Ems.key`（`conf.properties` 的 `key`）；`login.key` 用于 CSRF/MFA 等内部用途。两者相互独立，生产环境需妥善配置。当前密码 AES key 由 Host 派生，安全性不足；增强方案见 [ems-login-password-transport.md](ems-login-password-transport.md)。

---

## 10. 关键代码位置

| 类别 | 路径 |
|------|------|
| CAS 协议 Action | `portal/.../cas/action/LoginAction.scala`、`SmsLoginAction.scala`、`LogoutAction.scala`、`AuthAction.scala` |
| OAuth Action | `portal/.../cas/action/OAuthAction.scala` |
| 扫码 Action | `portal/.../cas/action/QrcodeAction.scala` |
| 协议 WS | `portal/.../cas/ws/ServiceValidateAction.scala`、`SessionAction.scala` |
| OAuth 通用服务 | `ids/.../cas/service/AbstractOAuthService.scala`、`OAuthService.scala`、`OAuthCode.scala` |
| 扫码服务 | `ids/.../cas/service/QrcodeService.scala`、`service/impl/DefaultQrcodeService.scala`、`ticket/QrcodeRecord.scala` |
| 应用信息提供者 | `ids/.../cas/service/CasAppInfoProvider.scala`；EMS 实现 `portal/.../core/cas/service/EmsCasAppInfoProvider.scala` |
| 票据 | `ids/.../cas/ticket/TicketRegistry.scala`、`DefaultTicketRegistry.scala`、`TicketCacheService.scala` |
| 配置 | `ids/.../cas/CasSetting.scala` |
| EMS 绑定 | `portal/.../core/cas/DefaultModule.scala`、`TicketModule.scala`、`SeurityModule.scala`、`CredentialModule.scala`、`cas/action/DefaultModule.scala` |
| EMS 实现 | `portal/.../core/security/service/impl/OAuthServiceImpl.scala`、`OAuthTokenCleaner.scala` |
| 账号/凭据 | `portal/.../core/cas/service/DaoAccountStore.scala`、`DefaultDBCredentialStore.scala`、`DBLdapCredentialChecker.scala` |
| 会话策略 | `portal/.../core/cas/service/DefaultEmsSessionIdPolicy.scala`、`ids/.../cas/web/helper/DefaultCasSessionIdPolicy.scala` |
| 页面模板 | `portal/src/main/resources/org/beangle/ems/cas/action/**`、`portal/src/main/resources/org/beangle/ems/cas/ws/**` |
| 二次验证登录 Action | `portal/.../cas/action/LoginAction.scala`；模板 `portal/resources/org/beangle/ems/cas/action/login/{index,mfa}.ftl` |
| 二次验证基础原语 | `security/.../mfa/{TotpService,TotpSecretGenerator,MfaSecretCipher}.scala`；Base32 在 `commons/.../codec/binary/Base32.scala` |
| 二次验证登录编排 | `ids/.../mfa/{MfaAuthenticationService,MfaChallengeService,MfaSmsChallengeService,MfaTotpService,MfaChallenge,MfaMethod}.scala` |
| EMS 二次验证适配 | `portal/.../core/security/service/{MfaPolicyService,MfaCredentialService,MfaQrCodeRenderer}.scala` |
| 二次验证用户自助 | `portal/.../portal/action/user/MfaAction.scala`、`portal/.../core/security/service/MfaSelfService.scala`；模板 `.../user/mfa/{index,bind}.ftl` |
| 二次验证能力状态 | `portal/.../portal/action/admin/security/MfaConfigAction.scala`；模板 `.../mfaConfig/status.ftl` |
| 二次验证管理员恢复 | `portal/.../portal/action/admin/user/UserAction.scala#resetMfa`；入口 `.../admin/user/user/form.ftl` |

---

## 11. 登录二次验证（TOTP / 短信 / WebAuthn）

按基础原语、登录编排、用户自助三层沉淀：`security` 提供 TOTP 与密钥加密；`ids` 中 `org.beangle.ids.mfa` 与 `org.beangle.ids.cas` 平级，提供挑战和登录交互；`ems` 读取部署配置、存储用户偏好与凭证并渲染绑定页面。部署配置的 `enabled` 只决定是否提供能力，`required` 决定是否强制全员；非强制时由 `usr_users.mfa_enabled` 决定该账户是否挑战。没有 `<mfa>` 节点或 `enabled="false"` 时完全不提供，登录行为与原来一致。

### 11.1 登录流程

- 本地页面用户名/密码登录由 ids 的 `LoginAction` 承接；EMS 绑定 `MfaAuthenticationService`、`MfaPolicyProvider` 等实现并提供 `mfa.ftl`。系统已提供能力且（`required="true"` 或该用户 `mfa_enabled=true`）时，密码通过后才**不立即建会话**，而是重定向到 GET `/cas/login/mfa?challenge=...`，刷新页面不会丢失 challenge。
- 非强制模式下，未开启二次验证的用户按普通密码登录，不会被要求二次验证；用户可在登录后的头像菜单进入“设置”自助开启。
- 第二次请求对 TOTP/短信携带 `challenge` + `method` + `code`，对 WebAuthn 携带 `challenge` + `method=webauthn` + `credential`（浏览器 `PublicKeyCredential.toJSON()`）；只有第二因素校验成功后才调用 `securityManager.login`，因此密码正确但未完成第二因素不会产生任何会话。
- 需要二次验证的用户使用 `isService=1` 等非页面密码登录时，在密码校验前直接拒绝，不能以 API 方式跳过 TOTP/短信/WebAuthn；未开启且非强制的用户不受影响。
- 扫码登录保持现状：手机端已认证会话确认二维码后授权 PC，PC 端不再追加 TOTP。
- service 回跳地址只使用 challenge 中保存的服务端值，不接受 MFA 表单再次提交的 `service`。

### 11.2 方式选择与可用性

- 部署配置用逗号分隔的 `methods` 声明允许方式，支持 `totp`、`sms`、`webauthn`；对应 `MfaMethod` 枚举，方式解析只在 `MfaMethod` 完成。
- TOTP 在系统能力允许时可自助绑定；用户从头像菜单进入“设置”后打开 `/portal/user/profile`，展示 `otpauth://` 二维码，输入正确 6 位码后才落库，并将 `usr_users.mfa_enabled` 置为 true。
- 只配置 `sms` 时，用户可在同一页面点击“使用短信验证码开启”，只把 `usr_users.mfa_enabled` 置为 true；每次登录使用短信验证码，不落绑定凭证。
- 短信还要求应用配置了 `SmsSender` 且用户在 `usr_users.mobile` 有有效手机号；两者缺一不展示短信方式。
- WebAuthn 只作为登录第二因素，不做免密码 Passkey。用户可在自助页添加多个安全密钥/指纹，凭证保存在 `se_user_mfa_web_authn_credentials`；登录时使用断言验证，并按认证器签名计数器防重放。
- WebAuthn 的 `rpId` 取 `base` 的域名，`origin` 取 `https://<域名>`；`base` 必须是 https、真实域名、无端口，且 `cas`、`portal` 必须同源。否则该方式被忽略，管理后台展示忽略原因。
- 一个可用方式都没有时 fail closed：不建会话，回登录页提示联系管理员。

### 11.3 TOTP 与密钥

- 参数：HMAC-SHA1、6 位、30 秒步长、允许 ±1 步；密钥 20 字节随机；签发者使用业务系统标题。
- 密钥以 AES-GCM 加密入库（`v1:base64(iv):base64(ciphertext+tag)`），密钥由 `casSetting.key`（`conf.properties` 的 `key`）经 SHA-256 派生；禁止明文与日志输出。
- 同一用户同一时间步只允许成功一次，重放状态与挑战一起放缓存。
- 轮换 `login.key` 会使已绑定的 TOTP 全部失效，用户可自行进入“二次验证”重新绑定；管理员也可在用户修改页解除绑定。

### 11.4 短信边界

- MFA 短信验证码不复用短信登录的 `sms_code` 缓存，只保存在 challenge 中，绑定 `challengeId` + 用户 + 手机号。
- 6 位安全随机数字，300 秒有效；同一 challenge 60 秒内不可重发、最多发送 3 次、最多校验 3 次，验证成功即单次消费。
- 只存基于 `casSetting.key` 的 HMAC-SHA256，不落明文、不写日志；页面只展示掩码手机号，前端提交的新手机号被忽略。

### 11.5 WebAuthn 边界

- 使用 WebAuthn4J 完成注册和断言校验；验证用户存在、用户验证标志、挑战、origin、rpId 与签名，认证成功后更新签名计数器。
- 注册参数要求 `userVerification=required`、`residentKey=discouraged`，签名算法支持 ES256、RS256、EdDSA。
- WebAuthn 需要浏览器支持 `PublicKeyCredential`；手机/电脑的指纹、面容或外接安全密钥均可作为认证器。手机端应使用系统浏览器（Safari/Chrome），微信等内置 WebView 可能不支持。HTTPS 是浏览器的硬要求。
- 同一账户可绑定多个 WebAuthn 凭证。新增手机指纹时，先在手机上用 TOTP/短信等既有因素登录，再进入账户设置“为当前设备添加”；登录页不会用新增凭证替代已有二次因素。
- 自助绑定页在页面加载时预取注册参数，点击时直接调用 `navigator.credentials.create`，以满足 iOS Safari 对用户手势的要求。
- 绑定凭证只保存凭证 ID、attestation object（含公钥）、计数器、传输方式和 AAGUID，不保存私钥；私钥始终留在认证器内。
- 浏览器 `toJSON()` 不可用时，页面会退化为手工组装标准的 `rawId`/`response` JSON。
- 管理员重置会同时删除 TOTP 和全部 WebAuthn 凭证，并关闭用户偏好。

### 11.6 配置与恢复

- 能力开关、强制开关、允许方式和签发者只在部署配置文件的 `config/login/mfa` 节点中声明，管理后台不提供策略保存。
- `/portal/admin/user/password-config` 的“二次验证能力”标签进入 `/portal/admin/security/mfa-config/status`，展示系统是否提供能力、是否强制以及允许方式；策略不在后台修改。
- 短信方式在配置中允许后，仍要求应用已配置 `SmsSender` 且用户有有效手机号；任一条件不满足时登录页不展示短信选项。
- 用户自助页展示当前状态、绑定时间和登录可用方式，支持 TOTP 绑定、短信开启、WebAuthn 绑定/追加、重新绑定和关闭；开启、关闭和 WebAuthn 绑定操作记录审计日志。`required="true"` 时只允许绑定/重新绑定，不允许关闭。
- 用户修改页在用户主动开启或已有绑定记录时显示“二次验证”标签，展示状态、验证方式和绑定时间，并允许管理员解除该用户的全部二次验证绑定和主动开启状态；操作记录审计日志（操作者、目标用户、时间），审计不含密钥。
- 丢失验证器或安全密钥时：若能力允许短信且用户有手机号，可改用短信验证；否则由管理员解除绑定，用户登录后自助重新扫码或重新绑定安全密钥。
- 单 root 场景也可按部署文档直接清理数据库绑定后重新绑定。
- 4.21.0 迁移新增 `usr_users.mfa_enabled`，并根据已有 `se_user_mfa_credentials` 回填为 true，避免升级后已绑定 TOTP 的用户失去二次验证；同时新增 `se_user_mfa_web_authn_credentials` 保存 WebAuthn 凭证，与 TOTP 凭证表分离。

### 11.7 错误与失败计数

- TOTP/短信/WebAuthn 错误复用 `LoginRetryService` 的 15 分钟失败计数，并计入 challenge 自身的失败次数；达到上限后 challenge 作废，回登录页重新输入密码。
- challenge 只存缓存（默认 Redis，未配置 Redis 时退化为进程内），EMS 默认 TTL 600 秒，可用 `login.mfa.challengeTtlSeconds` 调整；成功、取消、超限即消费。
- 建会话使用 EMS 内部的受信 token，避免 `PreauthToken` 把 `credentialReadOnly` 固定为 true，保留密码强度/过期跳转语义。
