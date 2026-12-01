[#ftl]
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8"/>
  <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
  <meta http-equiv="pragma" content="no-cache"/>
  <meta http-equiv="cache-control" content="no-cache"/>
  <meta name="viewport" content="width=device-width, initial-scale=1"/>
  <title>认证入口 - 登录</title>
  [#if Parameters['keyboard']??]
  ${b.css("virtual-keyboard","dist/css/keyboard.min.css")}
  ${b.css("virtual-keyboard","dist/css/keyboard-basic.min.css")}
  ${b.static.load(["jquery"])}
  [/#if]
  <style>
    :root {
      color-scheme: light;
      --ink: #0f172a;
      --muted: #667085;
      --line: #e4e7ec;
      --soft: #f8fafc;
      --brand: #4f46e5;
      --brand-dark: #3730a3;
      --brand-light: #eef2ff;
      --canvas: #f4f5f7;
    }

    * {
      box-sizing: border-box;
    }

    [hidden] {
      display: none !important;
    }

    html,
    body {
      min-height: 100%;
    }

    body {
      margin: 0;
      min-height: 100vh;
      display: grid;
      place-items: center;
      padding: 34px 20px;
      color: var(--ink);
      background:
        radial-gradient(circle at 12% 8%, rgba(99, 102, 241, 0.18), transparent 32rem),
        radial-gradient(circle at 92% 86%, rgba(14, 165, 233, 0.14), transparent 30rem),
        var(--canvas);
      font-family: "Inter", system-ui, -apple-system, "Segoe UI", Roboto, "Noto Sans",
        "PingFang SC", "Microsoft YaHei", sans-serif;
      font-size: 15px;
      line-height: 1.55;
      -webkit-font-smoothing: antialiased;
      text-rendering: optimizeLegibility;
    }

    body::before {
      content: "";
      position: fixed;
      inset: 0;
      pointer-events: none;
      background-image: radial-gradient(rgba(15, 23, 42, 0.06) 1px, transparent 1px);
      background-size: 24px 24px;
      mask-image: radial-gradient(circle at center, rgba(0, 0, 0, 0.55), transparent 75%);
    }

    a {
      color: var(--brand-dark);
      text-decoration: none;
    }

    a:hover,
    a:focus {
      text-decoration: underline;
    }

    .auth-card {
      position: relative;
      width: min(100%, 1080px);
      min-height: 650px;
      display: grid;
      grid-template-columns: minmax(0, 1.04fr) minmax(420px, 0.96fr);
      overflow: hidden;
      border: 1px solid rgba(255, 255, 255, 0.72);
      border-radius: 32px;
      background: rgba(255, 255, 255, 0.92);
      box-shadow:
        0 40px 100px rgba(15, 23, 42, 0.16),
        0 1px 0 rgba(255, 255, 255, 0.9) inset;
      backdrop-filter: blur(18px);
      animation: card-in 0.55s ease both;
    }

    @keyframes card-in {
      from {
        opacity: 0;
        transform: translateY(14px) scale(0.99);
      }
      to {
        opacity: 1;
        transform: translateY(0) scale(1);
      }
    }

    .brand-panel {
      position: relative;
      display: flex;
      flex-direction: column;
      padding: 42px;
      overflow: hidden;
      color: #fff;
      background:
        radial-gradient(circle at 8% 12%, rgba(99, 102, 241, 0.65), transparent 28rem),
        radial-gradient(circle at 92% 84%, rgba(14, 165, 233, 0.28), transparent 26rem),
        linear-gradient(145deg, #111827 0%, #151b33 52%, #1e1b4b 100%);
    }

    .brand-panel::before {
      content: "";
      position: absolute;
      inset: 0;
      background-image:
        linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
        linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
      background-size: 38px 38px;
      mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.72), transparent 90%);
    }

    .brand-panel::after {
      content: "";
      position: absolute;
      right: -150px;
      bottom: -170px;
      width: 420px;
      height: 420px;
      border: 1px solid rgba(255, 255, 255, 0.12);
      border-radius: 50%;
      box-shadow:
        0 0 0 42px rgba(255, 255, 255, 0.035),
        0 0 0 88px rgba(255, 255, 255, 0.025);
    }

    .brand-panel > * {
      position: relative;
      z-index: 1;
    }

    .org-badge {
      align-self: flex-start;
      display: inline-flex;
      align-items: center;
      gap: 12px;
      max-width: 100%;
      padding: 10px 14px 10px 10px;
      border: 1px solid rgba(255, 255, 255, 0.16);
      border-radius: 16px;
      background: rgba(255, 255, 255, 0.08);
      box-shadow: 0 14px 34px rgba(2, 6, 23, 0.22);
      backdrop-filter: blur(10px);
    }

    .org-logo {
      width: 38px;
      height: 38px;
      flex: 0 0 auto;
      object-fit: cover;
      border-radius: 12px;
      background: rgba(255, 255, 255, 0.94);
      box-shadow: 0 8px 18px rgba(79, 70, 229, 0.35);
    }

    .org-copy {
      min-width: 0;
      display: flex;
      flex-direction: column;
      line-height: 1.3;
    }

    .org-copy strong {
      overflow: hidden;
      color: #fff;
      font-size: 13px;
      font-weight: 650;
      letter-spacing: 0.04em;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .org-copy span {
      overflow: hidden;
      color: rgba(255, 255, 255, 0.62);
      font-size: 11px;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .brand-main {
      margin-top: auto;
      padding: 54px 0 12px;
    }

    .brand-kicker {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      color: rgba(199, 210, 254, 0.92);
      font-size: 12px;
      font-weight: 650;
      letter-spacing: 0.16em;
      text-transform: uppercase;
    }

    .brand-kicker::before {
      content: "";
      width: 20px;
      height: 1px;
      background: currentColor;
      opacity: 0.7;
    }

    .brand-main h1 {
      max-width: 12em;
      margin: 16px 0 14px;
      font-size: clamp(34px, 4vw, 52px);
      font-weight: 760;
      line-height: 1.08;
      letter-spacing: -0.035em;
      text-wrap: balance;
    }

    .brand-main p {
      max-width: 25em;
      margin: 0;
      color: rgba(226, 232, 240, 0.68);
      font-size: 14px;
      line-height: 1.7;
    }

    .feature-list {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin: 30px 0 0;
      padding: 0;
      list-style: none;
    }

    .feature-list li {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      padding: 8px 12px;
      color: rgba(238, 242, 255, 0.78);
      border: 1px solid rgba(255, 255, 255, 0.1);
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.055);
      font-size: 12px;
      letter-spacing: 0.02em;
    }

    .feature-list li::before {
      content: "";
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #818cf8;
      box-shadow: 0 0 0 4px rgba(129, 140, 248, 0.14);
    }

    .brand-foot {
      margin-top: 42px;
      color: rgba(148, 163, 184, 0.58);
      font-size: 11px;
      letter-spacing: 0.08em;
      text-transform: uppercase;
    }

    .form-panel {
      display: flex;
      flex-direction: column;
      padding: 50px 50px 32px;
      background: #fff;
    }

    .form-kicker {
      color: var(--brand);
      font-size: 11px;
      font-weight: 750;
      letter-spacing: 0.18em;
      text-transform: uppercase;
    }

    .form-panel h2 {
      margin: 10px 0 0;
      color: var(--ink);
      font-size: 31px;
      font-weight: 740;
      line-height: 1.2;
      letter-spacing: -0.03em;
    }

    .form-subtitle {
      margin: 10px 0 0;
      color: var(--muted);
      font-size: 13px;
    }

    .login-form {
      margin-top: 30px;
    }

    .form-message {
      min-height: 0;
      margin: 0;
      color: #b42318;
      font-size: 13px;
    }

    .form-message:not(:empty) {
      margin-bottom: 16px;
      padding: 10px 12px;
      border: 1px solid #fecaca;
      border-radius: 11px;
      background: #fff5f5;
    }

    .mode-switch {
      display: flex;
      gap: 4px;
      margin-bottom: 20px;
      padding: 4px;
      border-radius: 12px;
      background: #f2f4f7;
    }

    .mode-switch label {
      flex: 1;
      cursor: pointer;
    }

    .mode-switch input {
      position: absolute;
      width: 1px;
      height: 1px;
      opacity: 0;
    }

    .mode-switch span {
      display: block;
      padding: 9px 10px;
      color: #667085;
      border-radius: 9px;
      font-size: 13px;
      text-align: center;
      transition: background-color 0.16s ease, box-shadow 0.16s ease, color 0.16s ease;
    }

    .mode-switch input:checked + span {
      color: var(--ink);
      background: #fff;
      box-shadow: 0 2px 8px rgba(15, 23, 42, 0.08);
      font-weight: 650;
    }

    .field {
      margin-bottom: 17px;
    }

    .field-label {
      display: block;
      margin-bottom: 8px;
      color: #344054;
      font-size: 12px;
      font-weight: 650;
      letter-spacing: 0.02em;
    }

    .input-shell {
      display: flex;
      align-items: center;
      gap: 10px;
      height: 52px;
      padding: 0 15px;
      border: 1px solid var(--line);
      border-radius: 14px;
      background: #fbfcfd;
      transition: border-color 0.16s ease, background-color 0.16s ease, box-shadow 0.16s ease;
    }

    .input-shell:focus-within {
      border-color: #a5b4fc;
      background: #fff;
      box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.1);
    }

    .field-icon {
      width: 18px;
      height: 18px;
      flex: 0 0 auto;
      color: #98a2b3;
    }

    .field-input {
      width: 100%;
      padding: 0;
      color: var(--ink);
      border: 0;
      outline: 0;
      background: transparent;
      font: inherit;
      font-size: 16px;
    }

    .field-input::placeholder {
      color: #98a2b3;
    }

    .captcha-row {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 10px;
      align-items: center;
    }

    .captcha-image {
      width: 112px;
      height: 52px;
      padding: 2px;
      object-fit: cover;
      border: 1px solid var(--line);
      border-radius: 14px;
      background: #fff;
      cursor: pointer;
    }

    .login-btn {
      width: 100%;
      height: 52px;
      margin-top: 8px;
      color: #fff;
      border: 1px solid rgba(67, 56, 202, 0.3);
      border-radius: 14px;
      background: linear-gradient(135deg, #6366f1, #4f46e5 52%, #4338ca);
      box-shadow:
        0 14px 30px rgba(79, 70, 229, 0.24),
        0 1px 0 rgba(255, 255, 255, 0.22) inset;
      font: inherit;
      font-size: 15px;
      font-weight: 700;
      letter-spacing: 0.16em;
      cursor: pointer;
      transition: transform 0.15s ease, box-shadow 0.15s ease, filter 0.15s ease;
    }

    .login-btn:hover {
      filter: brightness(1.05);
      box-shadow:
        0 18px 36px rgba(79, 70, 229, 0.3),
        0 1px 0 rgba(255, 255, 255, 0.22) inset;
    }

    .login-btn:active {
      transform: translateY(1px);
    }

    .login-btn:focus-visible {
      outline: 0;
      box-shadow:
        0 0 0 4px rgba(79, 70, 229, 0.18),
        0 14px 30px rgba(79, 70, 229, 0.24);
    }

    .aux-links {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-top: 18px;
      font-size: 13px;
    }

    .aux-links a {
      color: var(--brand-dark);
      font-weight: 550;
    }

    .card-foot {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
      margin-top: auto;
      padding-top: 28px;
      color: #98a2b3;
      border-top: 1px solid #f2f4f7;
      font-size: 11px;
      letter-spacing: 0.02em;
    }

    @media (max-width: 900px) {
      body {
        padding: 24px 16px;
      }

      .auth-card {
        grid-template-columns: 1fr;
        min-height: 0;
        border-radius: 26px;
      }

      .brand-panel {
        min-height: 238px;
        padding: 28px;
      }

      .brand-main {
        padding: 34px 0 0;
      }

      .brand-main h1 {
        max-width: none;
        font-size: 30px;
      }

      .brand-main p,
      .brand-foot {
        display: none;
      }

      .feature-list {
        margin-top: 20px;
      }

      .form-panel {
        padding: 34px 28px 26px;
      }
    }

    @media (max-width: 520px) {
      body {
        padding: 14px 10px;
      }

      .auth-card {
        border-radius: 22px;
      }

      .brand-panel {
        min-height: 204px;
        padding: 22px;
      }

      .org-badge {
        padding: 8px 12px 8px 8px;
      }

      .org-mark {
        width: 34px;
        height: 34px;
        border-radius: 10px;
      }

      .brand-main {
        padding-top: 28px;
      }

      .brand-main h1 {
        margin-top: 12px;
        font-size: 25px;
      }

      .feature-list {
        display: none;
      }

      .form-panel {
        padding: 30px 22px 24px;
      }

      .form-panel h2 {
        font-size: 26px;
      }

      .card-foot {
        flex-direction: column;
        align-items: flex-start;
        gap: 4px;
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .auth-card {
        animation: none;
      }
    }
  </style>
</head>
<body>
<main class="auth-card">
  <section class="brand-panel" aria-label="组织与系统信息">
    <div class="org-badge">
      <img class="org-logo" id="org_logo" alt="" hidden="hidden"/>
      <span class="org-copy">
        <strong id="org_short_name">认证入口</strong>
        <span id="org_name" hidden="hidden"></span>
      </span>
    </div>

    <div class="brand-main">
      <span class="brand-kicker">认证入口</span>
      <h1 id="system_name">认证入口</h1>
      <p>使用账号安全登录，访问本系统的应用与服务。</p>
      <ul class="feature-list" aria-label="平台特性">
        <li>账号登录</li>
        <li>安全验证</li>
        <li>系统访问</li>
      </ul>
    </div>
    <div class="brand-foot">EMS Identity Platform</div>
  </section>

  <section class="form-panel">
    <header>
      <span class="form-kicker">Account Login</span>
      <h2>账号登录</h2>
      <p class="form-subtitle">请输入用户名和密码继续</p>
    </header>

    <form name="loginForm" class="login-form" action="${b.base}/cas/login" target="_top" method="post">
      [#if Parameters['sid_name']??]<input type="hidden" name="sid_name" value="${Parameters['sid_name']?html}"/>[/#if]
      [#if Parameters['service']??]<input type="hidden" name="service" value="${Parameters['service']?html}"/>[/#if]
      [#if Parameters['keyboard']??]<input type="hidden" name="keyboard" value="${Parameters['keyboard']?html}"/>[/#if]
      <input type="hidden" name="local" value="1"/>

      <div class="form-message" id="error_msg" role="alert" aria-live="polite">${error!''}</div>

      [#if setting.remoteLogoutUrl?? && (setting.displayLoginSwitch!false)]
      <div class="mode-switch" role="radiogroup" aria-label="登录方式">
        <label>
          <input type="radio" name="loginType" value="local" checked="checked" id="local_login"/>
          <span>本地登录</span>
        </label>
        <label>
          <input type="radio" name="loginType" onchange="remoteLogin(this,this.form)" value="remote" id="remote_login"/>
          <span>机构认证</span>
        </label>
      </div>
      [/#if]

      <div class="field">
        <label class="field-label" for="username">用户名</label>
        <div class="input-shell">
          <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
            <path d="M8 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6m2-3a2 2 0 1 1-4 0 2 2 0 0 1 4 0m4 8c0 1-1 1-1 1H3s-1 0-1-1 1-4 6-4 6 3 6 4m-1-.004c-.001-.246-.154-.986-.832-1.664C11.516 10.68 10.289 10 8 10s-3.516.68-4.168 1.332c-.678.678-.83 1.418-.832 1.664z"/>
          </svg>
          <input name="username" id="username" tabindex="1" class="field-input"
                 placeholder="${b.text('ui.login.username.tip')}" type="text" value=""
                 autocomplete="username" autocapitalize="none" spellcheck="false"/>
        </div>
      </div>

      <div class="field">
        <label class="field-label" for="password_text">密码</label>
        <div class="input-shell">
          <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
            <path d="M0 8a4 4 0 0 1 7.465-2H14a.5.5 0 0 1 .354.146l1.5 1.5a.5.5 0 0 1 0 .708l-1.5 1.5a.5.5 0 0 1-.708 0L13 9.207l-.646.647a.5.5 0 0 1-.708 0L11 9.207l-.646.647a.5.5 0 0 1-.708 0L9 9.207l-.646.647A.5.5 0 0 1 8 10h-.535A4 4 0 0 1 0 8m4-3a3 3 0 1 0 2.712 4.285A.5.5 0 0 1 7.163 9h.63l.853-.854a.5.5 0 0 1 .708 0l.646.647.646-.647a.5.5 0 0 1 .708 0l.646.647.646-.647a.5.5 0 0 1 .708 0l.646.647.793-.793-1-1h-6.63a.5.5 0 0 1-.451-.285A3 3 0 0 0 4 5"/>
            <path d="M4 8a1 1 0 1 1-2 0 1 1 0 0 1 2 0"/>
          </svg>
          <input name="password_text" id="password_text" tabindex="2" autocomplete="current-password"
                 class="field-input"
                 placeholder="[#if setting.passwordReadOnly && setting.remoteLogoutUrl??]机构认证密码[#else]密码[/#if]"
                 type="password" value=""/>
          <input name="password" type="hidden"/>
        </div>
      </div>

      [#if setting.enableCaptcha]
      <div class="field">
        <label class="field-label" for="captcha_response">图片验证码</label>
        <div class="captcha-row">
          <div class="input-shell">
            <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
              <path d="M12.258 3h-8.51l-.083 2.46h.479c.26-1.544.758-1.783 2.693-1.845l.424-.013v7.827c0 .663-.144.82-1.3.923v.52h4.082v-.52c-1.162-.103-1.306-.26-1.306-.923V3.602l.431.013c1.934.062 2.434.301 2.693 1.846h.479z"/>
            </svg>
            <input name="captcha_response" id="captcha_response" tabindex="3" class="field-input" type="text"
                   value="" placeholder="图片验证码" autocomplete="off" onblur="validate_captcha(this.value)"/>
          </div>
          <img src="${captcha_url}?t=${current_timestamp}" id="captcha_image" class="captcha-image"
               title="点击更换" alt="图片验证码" onclick="change_captcha()"/>
        </div>
      </div>
      [/#if]

      <button type="submit" name="submitBtn" tabindex="6" class="login-btn"
              onclick="return checkLogin(this.form)">登录</button>

      <div class="aux-links">
        [#if setting.enableSmsLogin]
        <a href="javascript:void(0)" onclick="changeLogin()">短信登录</a>
        [#else]
        <span></span>
        [/#if]
        <a href="${b.base}/cas/safety.html" target="_blank">隐私安全</a>
      </div>
    </form>

    <footer class="card-foot">
      <span>安全登录入口</span>
      <span>账号安全</span>
    </footer>
  </section>
</main>

${b.script("cryptojs","rollups/aes.js")}
${b.script("cryptojs","components/mode-ecb.js")}
[#if Parameters['keyboard']??]
${b.script("virtual-keyboard","dist/js/jquery.keyboard.min.js")}
[/#if]
<script type="text/javascript">
  var key = location.hostname;
  if (key.length >= 16) key = key.substring(0, 16);
  else key = (key + '0'.repeat(16 - key.length));
  key = CryptoJS.enc.Utf8.parse(key);

  [#if Parameters['keyboard']??]
  var keyboardOption = {usePreview: false, autoAccept: true, maxLength: 50, display: {'accept': 'OK'}};
  $('#username').keyboard(keyboardOption);
  $('#password_text').keyboard(keyboardOption);
  [#if setting.enableCaptcha]
  $('#captcha_response').keyboard(keyboardOption);
  [/#if]
  [/#if]

  var form = document.loginForm;

  function checkLogin(form) {
    if (!form['username'].value) {
      displayError("用户名称不能为空");
      return false;
    }
    if (!(/^\w+$/.test(form['username'].value))) {
      displayError("用户名中只能包含数字,字母");
      return false;
    }
    if (!form['password_text'].value) {
      displayError("密码不能为空");
      return false;
    }
    [#if setting.enableCaptcha]
    if (!form['captcha_response'].value) {
      displayError("图片验证码不能为空");
      return false;
    }
    [/#if]

    try {
      var encryptedData = CryptoJS.AES.encrypt(form['password_text'].value, key, {
        mode: CryptoJS.mode.ECB,
        padding: CryptoJS.pad.Pkcs7
      });
      form['password_text'].disabled = true;
      form['password'].value = ("?" + encryptedData.ciphertext);
    } catch (e) {
      alert(e);
      return false;
    }
    return true;
  }

  [#if setting.enableCaptcha]
  function change_captcha() {
    document.getElementById('captcha_image').src = "${captcha_url}?t=" + (new Date()).getTime();
  }

  function validate_captcha(response) {
    if (response) {
      fetch("${captcha_check_url}".replace("{response}", response))
        .then(function (response) { return response.json(); })
        .then(function (data) {
          if (data.code == 200) {
            displayInfo("验证码正确");
          } else {
            displayError("验证码不正确");
          }
        });
    }
  }
  [/#if]

  function remoteLogin(elem, form) {
    if (elem.checked) {
      addHidden(form, "remote", "1");
      form.submit();
    }
  }

  function addHidden(form, name, value) {
    if (!form[name]) {
      var input = document.createElement('input');
      input.setAttribute("name", name);
      input.setAttribute("value", value);
      input.setAttribute("type", "hidden");
      form.appendChild(input);
    } else {
      form[name].value = value;
    }
  }

  function displayError(msg) {
    document.getElementById("error_msg").innerHTML = msg;
    document.getElementById("error_msg").style.color = "red";
  }

  function displayInfo(msg) {
    document.getElementById("error_msg").innerHTML = msg;
    document.getElementById("error_msg").style.color = "green";
  }

  function changeLogin() {
    form.action = "${b.base}/cas/sms-login";
    addHidden(form, "local", "1");
    form.submit();
  }

  if (window.matchMedia("(min-width: 901px)").matches) {
    document.getElementById("username").focus();
  }

  (function () {
    var resourcesUrl = "${b.base}/api/platform/login/resources?format=json";

    function text(id, value) {
      var element = document.getElementById(id);
      if (!element) return;
      var content = typeof value === "string" ? value.trim() : "";
      element.textContent = content;
      element.hidden = !content;
    }

    function logo(id, primary, fallback) {
      var element = document.getElementById(id);
      if (!element) return;
      var first = typeof primary === "string" ? primary.trim() : "";
      var second = typeof fallback === "string" ? fallback.trim() : "";
      var source = first || second;
      var triedFallback = false;
      if (!source) {
        element.hidden = true;
        return;
      }
      element.onload = function () {
        element.hidden = false;
      };
      element.onerror = function () {
        if (!triedFallback && second && second !== source) {
          triedFallback = true;
          element.src = second;
        } else {
          element.hidden = true;
        }
      };
      element.hidden = true;
      element.src = source;
    }

    fetch(resourcesUrl, {
      credentials: "same-origin",
      headers: {"Accept": "application/json"}
    })
      .then(function (response) {
        if (!response.ok) throw new Error("login resources unavailable");
        return response.json();
      })
      .then(function (data) {
        var org = data.org || {};
        var systemName = (data.systemName || "").trim() || "认证入口";
        var orgName = (org.name || "").trim();
        var orgShortName = (org.shortName || "").trim() || orgName;
        var displayName = orgShortName || "认证入口";

        text("system_name", systemName);
        text("org_short_name", displayName);
        text("org_name", orgName && orgName !== displayName ? orgName : "");
        logo("org_logo", org.logoUrl, data.systemLogoUrl);
        document.title = systemName + " - 登录";

      })
      .catch(function () {
      });
  })();
</script>
</body>
</html>
