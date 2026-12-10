# EMS 登录密码传输与普通 HTTP 部署安全方案

> 状态：方案，尚未实现。任务契约见 `/home/chaostone/workspace/tasks/T-015-ems-login-http-password-protection/SPEC.md`。
> 最后更新：2026-12-10。

本文解决的是“系统必须允许普通 HTTP 部署，但登录密码不应以可推导密钥直接裸传”的问题。结论先说清楚：**HTTPS 仍是完整解决方案；普通 HTTP 下的 challenge + RSA 只能作为可选的密码传输增强，不能保护登录后的会话 cookie 和页面内容，也不能防主动中间人。**

---

## 1. 现状与问题

当前登录和改密都使用同一套浏览器端 AES：

- 登录页 `portal/src/main/resources/org/beangle/ems/cas/action/login/index.ftl` 从 `location.hostname` 取前 16 个字符（不足补 `0`）作为 AES key，用 AES-ECB + PKCS#7 加密密码，提交 `?` 前缀的密文。
- `LoginAction` 和 `EditAction` 用 `request.getServerName()` 按同样规则派生 key，再对 `?` 前缀密文解密。
- `login.key` 并不参与这里的密码加密；它用于 CSRF、MFA 等内部用途。此前 `ems-cas-impl.md` 中“密码 AES 密钥取自 `login.key`”的说法与代码不符，应以本文和修正后的实现要点为准。

这套做法的安全性很弱：

1. **密钥不是秘密**：域名或 Host 对任何能访问页面的人都是公开信息，攻击者可直接推导出同一个 AES key。
2. **ECB 是确定性加密**：相同明文得到相同密文，会暴露重复密码或相同密码块，也没有完整性保护。
3. **没有防重放**：截获一次登录表单提交后，可以在服务端再次提交同一份密文。

因此现有 AES 更接近“避免密码直接出现在日志/肉眼可见位置”的兼容层，不能当成真正的传输加密。

---

## 2. 安全边界

### 2.1 继续支持普通 HTTP

`login.forceHttps` 当前默认 `false`，只有部署显式设为 `true` 才会把登录 GET 跳转到 HTTPS。本方案不改变这个默认值，也不把 `challenge-rsa` 和 HTTPS 自动绑定：

- 开发机可以继续使用 HTTP。
- 内网或暂时无法上 TLS 的部署可以继续使用 HTTP。
- 生产环境仍建议通过 HTTPS 访问，必要时设置 `login.forceHttps=true`。

来源判断不能只看 `X-Forwarded-Proto` 等可伪造请求头；是否强制 HTTPS 是部署策略，不是密码传输模式的一部分。

### 2.2 challenge + RSA 能防什么

| 攻击/风险 | `challenge-rsa` 的效果 |
|---|---|
| 被动抓包看到密码 | 密码被 RSA-OAEP 加密，无法直接读取 |
| 原请求成功后再次重放同一登录请求 | challenge 已消费，后续重放失败；不能防与合法请求并发的抢跑重放 |
| 截获页面后主动篡改 JS 或替换公钥 | **不能防**；普通 HTTP 下攻击者仍可做中间人 |
| 登录后窃取会话 cookie | **不能防**；HTTP 下 cookie 仍明文传输 |
| XSS 读取输入框密码 | **不能防**；浏览器内输入仍可被恶意脚本读取 |
| 服务端被攻破 | **不能防**；服务端本来就要拿到明文密码做校验 |

所以普通 HTTP 的目标应表述为“降低密码在网络上被旁观和简单重放的暴露”，而不是“普通 HTTP 已经安全”。

### 2.3 HSTS 是什么

HSTS（HTTP Strict Transport Security）是只能通过 HTTPS 响应返回的浏览器安全策略，例如：

```http
Strict-Transport-Security: max-age=31536000; includeSubDomains
```

它在有效期内告诉浏览器：该站点后续必须走 HTTPS，用户不能轻易点击“继续访问 HTTP”。可选 `includeSubDomains` 和 `preload` 会扩大范围，启用前必须确认所有子域都支持 HTTPS。

HSTS 的边界：

- 只在 HTTPS 响应头中生效；普通 HTTP 响应里加它没有意义，也不应该用 HTTP 重定向来“模拟”HTTPS。
- 不能保护第一次访问；彻底解决首次访问降级需要预加载或其它可信分发机制。
- 不替代证书校验、TLS 配置或应用自身的密码保护。
- 开发机不支持 HTTPS 时不配置 HSTS，也不强制跳转；生产由 HTTPS 反向代理统一返回 HSTS。

---

## 3. 建议协议：一次性 challenge + RSA-OAEP

增强模式命名为 `challenge-rsa`，默认仍为 `legacy-aes`。只有部署显式开启时才启用，未开启时行为与当前一致。

### 3.1 配置

在应用配置的 `config/login` 节点中增加属性，例如：

```xml
<config>
  <login passwordMode="challenge-rsa"
         passwordKeyId="2026-01"
         passwordKeyDir="conf/login-keys"
         passwordChallengeTtlSeconds="120"/>
</config>
```

对应内部配置键：

| 键 | 说明 | 默认 |
|---|---|---|
| `login.passwordMode` | `legacy-aes` 或 `challenge-rsa` | `legacy-aes` |
| `login.passwordKeyId` | 当前签发 challenge 使用的 key 标识 | 无；`challenge-rsa` 时必填 |
| `login.passwordKeyDir` | 相对 `ems.home` 的私钥目录；目录内放 `<keyId>.pem` | `conf/login-keys` |
| `login.passwordChallengeTtlSeconds` | challenge 有效期，单位秒 | `120` |

启动时必须完成校验：

- `passwordMode` 只接受上述两个值，未知值直接失败。
- `challenge-rsa` 下必须存在 active key；缺文件、格式错误、权限不安全都失败关闭。
- key 目录使用受限权限（POSIX 下目录 `0700`、文件 `0600`），且不能通过 `..` 或符号链接逃出 `ems.home`。
- 私钥文件使用未加密 PKCS#8 PEM（`BEGIN PRIVATE KEY`），不进入源码仓库、日志或构建产物。

私钥生成示例：

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:4096 -out 2026-01.pem
chmod 600 2026-01.pem
```

多节点部署时每个节点使用相同 key 文件和相同 `passwordKeyId`；challenge 存在 Redis，任意节点都能消费。轮换时先把新 key 文件铺到所有节点，再滚动修改 active `passwordKeyId`。服务端加载目录内全部合法 key，签发只用 active key，这样滚动发布期间旧 challenge 仍能被新节点解密。

### 3.2 challenge 端点

登录与改密分别使用：

```text
GET /cas/login/challenge?format=json
GET /cas/edit/challenge?format=json
```

登录端点匿名可达；改密端点要求当前会话已登录。两者都返回 `Cache-Control: no-store`、`Pragma: no-cache`，响应体示例：

```json
{
  "version": 1,
  "purpose": "login",
  "algorithm": "RSA-OAEP-SHA256",
  "keyId": "2026-01",
  "publicKeyPem": "-----BEGIN PUBLIC KEY-----\n...\n-----END PUBLIC KEY-----\n",
  "challenge": "base64url-32-random-bytes",
  "expiresAt": 1760000000000
}
```

`challenge` 使用 `SecureRandom` 生成，服务端在 Redis 中保存 `purpose + SHA-256(challenge)` 到 `expiresAt` 的映射，TTL 为 120 秒。对签发接口按客户端 IP 限速（建议每分钟 20 次），超限返回 429 和 `Retry-After`。

### 3.3 加密载荷

浏览器使用 RSA-OAEP-SHA256 加密以下 JSON（UTF-8，明文上限 400 字节）：

```json
{
  "v": 1,
  "purpose": "login",
  "challenge": "base64url-32-random-bytes",
  "expiresAt": 1760000000000,
  "username": "123456",
  "password": "用户输入的密码"
}
```

提交时保留现有表单字段和 CSRF：

```text
username=123456
password=rsa:<base64(RSA-OAEP ciphertext)>
passwordKeyId=2026-01
csrfToken=...
```

RSA 参数固定为：

- 算法：RSA-OAEP；
- 摘要：SHA-256；
- MGF1：SHA-256；
- 密钥长度：4096 bit；
- 禁止 PKCS#1 v1.5。

浏览器端优先使用 Web Crypto 的场景也要保持同一参数；普通 HTTP 非安全上下文通常无法使用 `crypto.subtle`，因此页面使用 `node-forge` 1.3.1 WebJar 的纯 JS 实现，调用 `forge.pki.publicKeyFromPem` 和 `pkey.encrypt(..., 'RSA-OAEP', {md: sha256, mgf1: {md: sha256}})`。这不是为了在 HTTPS 下重复造轮子，而是为了满足普通 HTTP 页面。

### 3.4 服务端校验顺序

登录和改密共用同一个传输服务，但 purpose 分别为 `login` 和 `credential-edit`：

1. 校验 `passwordKeyId` 和 `rsa:` 前缀，拒绝超长密文、非 Base64、未知 key。
2. 用对应私钥执行 RSA-OAEP-SHA256 解密；解密失败直接拒绝。
3. 解析 JSON，限制字段长度和明文总字节数，再检查 `v=1`、`purpose` 与当前端点一致。
4. 检查载荷中的 `username` 等于登录表单用户名或当前登录用户。
5. 从 Redis **原子取出并删除** challenge（`GETDEL`），记录不存在即视为过期或重放。
6. 比较载荷中的 `challenge`、`expiresAt` 与 Redis 记录；不一致直接拒绝。
7. 只有以上全部通过，才把明文密码交给现有 `UsernamePasswordToken` 认证或 `credentialStore.updatePassword`。

challenge 在认证结果出来前就消费；密码错误、账号锁定、MFA 流程失败都要求用户重新获取 challenge。这样重试成本略高，但不会留下可重放的凭据。

失败时统一显示“登录请求已失效，请重试”或等价文案，不区分“challenge 不存在/过期/重放/解密失败”，避免泄露协议状态。

### 3.5 challenge-rsa 模式必须失败关闭

开启 `challenge-rsa` 后：

- 只接受 `rsa:` 前缀的密文；`?` 前缀的旧 AES 密文、裸密码都拒绝。
- 前端请求 challenge 失败、node-forge 加载失败、加密异常时，不提交登录，不回退 AES。
- 不把明文密码、密文、私钥或 challenge 写入日志。
- `legacy-aes` 模式仍保留现有行为，供旧客户端和逐步迁移使用；它的安全限制已在第 1 节说明。

---

## 4. 页面改造

登录页 `index.ftl` 和改密页 `edit/index.ftl` 按 `login.passwordMode` 分成两个分支：

- `legacy-aes`：保留原 CryptoJS AES-ECB 逻辑，避免影响现有部署。
- `challenge-rsa`：加载 node-forge，调用对应 challenge 端点，取公钥和 challenge，构造载荷并加密；提交前禁用明文密码输入框，设置隐藏字段 `password` 和 `passwordKeyId`。

challenge 获取使用同源请求：

```js
fetch('/cas/login/challenge?format=json', {
  credentials: 'same-origin',
  cache: 'no-store'
})
```

表单提交函数需要异步化，并加提交中标志，避免重复点击。任何一步失败都保持页面不提交，并提示用户重试。

---

## 5. 兼容、上线与回滚

| 阶段 | 操作 | 结果 |
|---|---|---|
| 1 | 部署代码，保持 `passwordMode=legacy-aes` | 现有 HTTP/HTTPS 页面和旧客户端不受影响 |
| 2 | 在 `ems.home` 下放好 key 目录和私钥，验证启动 | 服务端具备解密能力，但仍未启用 |
| 3 | 改配置为 `passwordMode=challenge-rsa`，滚动重启 | 新页面走 RSA；旧 `?` 密文被拒绝 |
| 4 | 回滚 | 改回 `legacy-aes` 并重启；私钥文件可保留，不影响 legacy |

注意：回滚只恢复密码传输方式，不恢复已经被 challenge-rsa 拒绝的旧客户端请求。开启前应先确认没有非页面客户端直接向 `/cas/login` 提交 `?` 密文。

---

## 6. 测试清单

实现任务至少覆盖：

- 默认 `legacy-aes` 时，现有登录/改密行为不变。
- challenge 响应带 `Cache-Control: no-store`，公钥可解析，challenge 为随机值。
- 正确密文可解密，并只消费一次；第二次提交因重放失败。
- 过期 challenge、错误 keyId、purpose 不匹配、用户名不匹配均失败。
- `challenge-rsa` 下拒绝 `?` 密文和裸密码，不回退 AES。
- 私钥缺失、格式错误、权限异常时启动失败。
- RSA 参数为 OAEP-SHA256/MGF1-SHA256，不存在 PKCS#1 v1.5。
- 登录页和改密页都包含 RSA 分支与 legacy 分支；challenge 获取失败时不提交。
- `git diff --check` 通过。

---

## 7. 结论

- 生产首选 HTTPS；HTTPS 部署可在反向代理开启 HSTS。
- 系统继续允许普通 HTTP，`login.forceHttps` 不强制、不自动改默认值。
- 普通 HTTP 下如需降低密码泄露风险，可显式启用 `challenge-rsa`：一次性 challenge + RSA-OAEP-SHA256 + 4096-bit key + 原子消费。
- 该增强不能替代 HTTPS，也不能保护登录后的会话 cookie；这一限制必须向部署方说明。
