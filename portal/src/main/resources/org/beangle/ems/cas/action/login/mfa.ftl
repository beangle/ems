[#ftl]
[#assign binding = false]
[#list mfa.methods as m]
  [#if m.hasQr][#assign binding = true][/#if]
[/#list]
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8"/>
  <meta name="viewport" content="width=device-width, initial-scale=1"/>
  <meta name="robots" content="noindex"/>
  <title>[#if binding]绑定动态验证码[#else]二次验证[/#if]</title>
  <style>
    :root {
      color-scheme: light;
      --ink: #1c2733;
      --muted: #667586;
      --line: #dce5ee;
      --brand: #4f46e5;
      --brand-dark: #3730a3;
      --paper: #ffffff;
      --soft: #f5f8fb;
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
      min-height: 100svh;
      display: grid;
      place-items: center;
      padding: 32px 20px;
      color: var(--ink);
      background:
        radial-gradient(circle at 8% 0%, rgba(99, 102, 241, 0.12), transparent 26rem),
        radial-gradient(circle at 92% 100%, rgba(14, 165, 233, 0.09), transparent 24rem),
        #f5f7fa;
      font-family: system-ui, -apple-system, "Segoe UI", Roboto, "Noto Sans", "PingFang SC",
        "Microsoft YaHei", sans-serif;
      font-size: 15px;
      line-height: 1.55;
      -webkit-font-smoothing: antialiased;
    }

    a {
      color: var(--brand);
      text-decoration: none;
    }

    a:hover,
    a:focus {
      text-decoration: underline;
    }

    .mfa-shell {
      width: min(100%, 980px);
    }

    .mfa-brand {
      display: flex;
      align-items: center;
      gap: 12px;
      margin: 0 4px 18px;
    }

    .brand-mark {
      width: 42px;
      height: 42px;
      display: grid;
      place-items: center;
      flex: 0 0 auto;
      color: #fff;
      border-radius: 13px;
      background: linear-gradient(135deg, #6366f1, #4338ca);
      box-shadow: 0 8px 22px rgba(79, 70, 229, 0.28);
    }

    .brand-mark svg {
      width: 22px;
      height: 22px;
    }

    .brand-name {
      font-size: 15px;
      font-weight: 700;
      letter-spacing: 0.02em;
    }

    .brand-subtitle {
      margin-top: 1px;
      color: var(--muted);
      font-size: 12px;
    }

    .back-link {
      margin-left: auto;
      color: var(--muted);
      font-size: 13px;
    }

    .mfa-card {
      overflow: hidden;
      border: 1px solid rgba(79, 70, 229, 0.12);
      border-radius: 24px;
      background: var(--paper);
      box-shadow: 0 24px 68px rgba(49, 46, 129, 0.12);
    }

    .mfa-grid {
      display: grid;
      grid-template-columns: minmax(0, 0.95fr) minmax(340px, 1.05fr);
    }

    .mfa-intro {
      display: flex;
      flex-direction: column;
      padding: clamp(30px, 4vw, 48px);
      background:
        linear-gradient(145deg, rgba(255, 255, 255, 0.94), rgba(245, 247, 255, 0.98)),
        var(--soft);
      border-right: 1px solid #e7eef5;
    }

    .eyebrow {
      align-self: flex-start;
      padding: 5px 10px;
      color: var(--brand-dark);
      border: 1px solid rgba(79, 70, 229, 0.18);
      border-radius: 999px;
      background: rgba(79, 70, 229, 0.06);
      font-size: 12px;
      font-weight: 650;
      letter-spacing: 0.08em;
    }

    .mfa-intro h1 {
      margin: 18px 0 10px;
      color: #14212d;
      font-size: clamp(25px, 3vw, 34px);
      line-height: 1.2;
      letter-spacing: -0.03em;
    }

    .lede {
      max-width: 34em;
      margin: 0;
      color: var(--muted);
      font-size: 14px;
    }

    .steps {
      display: grid;
      gap: 18px;
      margin: 30px 0 0;
      padding: 0;
      list-style: none;
      counter-reset: setup-step;
    }

    .steps li {
      display: grid;
      grid-template-columns: 30px minmax(0, 1fr);
      gap: 12px;
      align-items: start;
      counter-increment: setup-step;
    }

    .steps li::before {
      content: counter(setup-step);
      width: 30px;
      height: 30px;
      display: grid;
      place-items: center;
      color: var(--brand-dark);
      border: 1px solid rgba(79, 70, 229, 0.18);
      border-radius: 50%;
      background: #fff;
      font-size: 12px;
      font-weight: 700;
    }

    .steps strong {
      display: block;
      margin-bottom: 2px;
      color: #273747;
      font-size: 14px;
    }

    .steps span {
      display: block;
      color: var(--muted);
      font-size: 13px;
    }

    .tip-card {
      margin-top: 30px;
      padding: 16px 18px;
      color: #365069;
      border: 1px solid rgba(79, 70, 229, 0.12);
      border-radius: 14px;
      background: rgba(255, 255, 255, 0.72);
      font-size: 13px;
    }

    .intro-foot {
      margin-top: auto;
      padding-top: 32px;
      color: #7a8897;
      font-size: 12px;
    }

    .mfa-panel {
      padding: clamp(30px, 4vw, 46px);
    }

    .panel-title {
      margin: 0 0 6px;
      font-size: 20px;
      line-height: 1.3;
    }

    .panel-subtitle {
      margin: 0 0 24px;
      color: var(--muted);
      font-size: 13px;
    }

    .alert {
      display: flex;
      gap: 10px;
      align-items: flex-start;
      margin: 0 0 18px;
      padding: 12px 14px;
      color: #a12828;
      border: 1px solid #f0caca;
      border-radius: 12px;
      background: #fff5f5;
      font-size: 13px;
    }

    .alert svg {
      width: 18px;
      height: 18px;
      flex: 0 0 auto;
      margin-top: 1px;
    }

    .field {
      margin: 0;
    }

    .field-label {
      display: block;
      margin-bottom: 8px;
      color: #263746;
      font-size: 13px;
      font-weight: 650;
    }

    .code-input {
      width: 100%;
      height: 54px;
      padding: 0 16px;
      color: var(--ink);
      border: 1px solid #ccd8e4;
      border-radius: 12px;
      background: #fff;
      font: inherit;
      font-size: 24px;
      font-weight: 650;
      letter-spacing: 0.24em;
      text-align: center;
      transition: border-color 0.15s ease, box-shadow 0.15s ease;
    }

    .code-input::placeholder {
      color: #a8b4c1;
      font-size: 16px;
      font-weight: 400;
      letter-spacing: 0;
    }

    .code-input:focus {
      border-color: #a5b4fc;
      outline: 0;
      box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.12);
    }

    .field-hint {
      display: block;
      margin-top: 8px;
      color: #7a8897;
      font-size: 12px;
    }

    .btn {
      appearance: none;
      border: 1px solid transparent;
      border-radius: 11px;
      font: inherit;
      font-size: 14px;
      font-weight: 650;
      cursor: pointer;
      transition: transform 0.15s ease, background-color 0.15s ease, border-color 0.15s ease,
        box-shadow 0.15s ease;
    }

    .btn:active {
      transform: translateY(1px);
    }

    .btn:focus-visible {
      outline: 0;
      box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.16);
    }

    .btn-primary {
      color: #fff;
      background: linear-gradient(135deg, #6366f1, #4338ca);
      box-shadow: 0 8px 18px rgba(79, 70, 229, 0.22);
    }

    .btn-primary:hover {
      background: linear-gradient(135deg, #4f46e5, #3730a3);
    }

    .btn-secondary {
      color: var(--brand-dark);
      border-color: #c7d2fe;
      background: #f5f7ff;
    }

    .btn-secondary:hover {
      border-color: #a5b4fc;
      background: #eef2ff;
    }

    .btn-block {
      width: 100%;
      min-height: 46px;
      margin-top: 18px;
    }

    .method-picker {
      margin: 0 0 22px;
      padding: 0;
      border: 0;
    }

    .method-picker legend {
      margin-bottom: 9px;
      padding: 0;
      color: #526475;
      font-size: 12px;
      font-weight: 650;
    }

    .method-options {
      display: flex;
      gap: 9px;
      flex-wrap: wrap;
    }

    .method-option {
      position: relative;
      cursor: pointer;
    }

    .method-option input {
      position: absolute;
      width: 1px;
      height: 1px;
      opacity: 0;
    }

    .method-option span {
      display: block;
      padding: 9px 13px;
      color: #536577;
      border: 1px solid var(--line);
      border-radius: 10px;
      background: #fff;
      font-size: 13px;
      transition: border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease;
    }

    .method-option input:checked + span {
      color: var(--brand-dark);
      border-color: #a5b4fc;
      background: #eef2ff;
      box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.07);
    }

    .method-panel + .method-panel {
      margin-top: 16px;
    }

    .qr-layout {
      display: grid;
      grid-template-columns: 190px minmax(0, 1fr);
      gap: 18px;
      align-items: center;
      padding: 18px;
      border: 1px solid #e4e7f5;
      border-radius: 16px;
      background: #fbfcff;
    }

    .qr-frame {
      width: 190px;
      height: 190px;
      display: grid;
      place-items: center;
      padding: 10px;
      border: 1px solid #dce7f0;
      border-radius: 14px;
      background: #fff;
    }

    .qr-frame img {
      width: 100%;
      height: 100%;
      display: block;
      object-fit: contain;
    }

    .qr-copy strong,
    .sms-summary strong {
      display: block;
      margin-bottom: 6px;
      color: #253747;
      font-size: 14px;
    }

    .qr-copy p,
    .sms-summary p {
      margin: 0;
      color: var(--muted);
      font-size: 13px;
    }

    .sms-summary {
      padding: 18px;
      border: 1px solid #e4e7f5;
      border-radius: 16px;
      background: #fbfcff;
    }

    .code-block {
      margin-top: 22px;
    }

    .page-foot {
      margin: 16px 4px 0;
      color: #84909d;
      font-size: 12px;
      text-align: center;
    }

    @media (max-width: 780px) {
      body {
        display: block;
        min-height: 100svh;
        padding: 22px 14px 30px;
      }

      .mfa-shell {
        margin: 0 auto;
      }

      .mfa-grid {
        grid-template-columns: 1fr;
      }

      .mfa-intro {
        padding: 28px 26px;
        border-right: 0;
        border-bottom: 1px solid #e7eef5;
      }

      .steps {
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 14px;
        margin-top: 22px;
      }

      .steps li {
        grid-template-columns: 1fr;
        gap: 8px;
      }

      .steps span {
        font-size: 12px;
      }

      .intro-foot {
        display: none;
      }

      .mfa-panel {
        padding: 26px;
      }
    }

    @media (max-width: 540px) {
      .steps {
        grid-template-columns: 1fr;
      }

      .qr-layout {
        grid-template-columns: 1fr;
        justify-items: center;
        text-align: center;
      }
    }
  </style>
</head>
<body data-page="[#if binding]绑定动态验证码[#else]二次验证[/#if]">
<main class="mfa-shell" aria-labelledby="mfa-title">
  <div class="mfa-brand">
    <div class="brand-mark" aria-hidden="true">
      <svg id="mfa_brand_icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
        <path d="M12 3 5 6v5c0 4.5 2.9 8.1 7 10 4.1-1.9 7-5.5 7-10V6l-7-3Z"/>
        <path d="m9.3 12.1 1.8 1.8 3.8-4"/>
      </svg>
    </div>
    <div>
      <div class="brand-name" id="mfa_system_name">认证入口</div>
      <div class="brand-subtitle" id="mfa_org_name">身份验证</div>
    </div>
    <a class="back-link" href="${b.base}/cas/login">返回登录</a>
  </div>

  <section class="mfa-card">
    <div class="mfa-grid">
      <aside class="mfa-intro">
        <span class="eyebrow">[#if binding]首次绑定[#else]安全验证[/#if]</span>
        <h1 id="mfa-title">[#if binding]绑定动态验证码[#else]完成二次验证[/#if]</h1>
        [#if binding]
        <p class="lede">绑定后，每次登录都需要输入身份验证器生成的动态验证码，用于保护账户安全。</p>
        <ol class="steps">
          <li>
            <div>
              <strong>打开身份验证器</strong>
              <span>可使用支持 TOTP 的验证器应用。</span>
            </div>
          </li>
          <li>
            <div>
              <strong>扫描二维码</strong>
              <span>扫描右侧二维码，应用会自动添加账户。</span>
            </div>
          </li>
          <li>
            <div>
              <strong>输入验证码</strong>
              <span>填写应用中显示的 6 位验证码完成绑定。</span>
            </div>
          </li>
        </ol>
        [#else]
        <p class="lede">请输入身份验证器当前显示的动态验证码，完成本次登录。</p>
        <div class="tip-card">动态验证码会定时更新。如果验证失败，请等待验证器刷新后重试。</div>
        [/#if]
        <div class="intro-foot">如无法完成验证，请联系系统管理员。</div>
      </aside>

      <div class="mfa-panel">
        <h2 class="panel-title">[#if binding]设置动态验证码[#else]输入验证码[/#if]</h2>
        <p class="panel-subtitle">[#if binding]完成绑定后立即生效[#else]验证通过后将进入系统[/#if]</p>

        [#if mfa.hasError]
        <div class="alert" role="alert">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <circle cx="12" cy="12" r="9"/>
            <path d="M12 7v6"/>
            <path d="M12 17h.01"/>
          </svg>
          <span>${mfa.errorMessage?html}</span>
        </div>
        [/#if]
        <div class="alert" role="alert" id="mfaClientError" hidden="hidden">
          <span id="mfaClientErrorText"></span>
        </div>

        <form name="mfaForm" action="${b.base}/cas/login/mfa" method="post">
          <input type="hidden" name="challenge" value="${mfa.challengeId?html}"/>
          <input type="hidden" name="credential" id="credential"/>

          [#if (mfa.methods?size > 1)]
          <fieldset class="method-picker">
            <legend>验证方式</legend>
            <div class="method-options">
              [#list mfa.methods as m]
              <label class="method-option">
                <input type="radio" name="method" value="${m.text?html}" [#if m?index == 0]checked="checked"[/#if]/>
                <span>${m.label?html}</span>
              </label>
              [/#list]
            </div>
          </fieldset>
          [#else]
          <input type="hidden" name="method" value="${mfa.methods?first.text?html}"/>
          [/#if]

          [#list mfa.methods as m]
          <div class="method-panel" data-method-panel="${m.text?html}" [#if m?index != 0]hidden[/#if]>
            [#if m.webAuthn]
            <div class="sms-summary" data-webauthn-options="${m.webAuthnOptionsJson?html}"
                 data-webauthn-registration="${m.webAuthnRegistration?c}">
              <strong>[#if m.webAuthnRegistration]绑定安全密钥[#else]使用指纹或安全密钥[/#if]</strong>
              [#if m.hasWebAuthn]
              <p>[#if m.webAuthnRegistration]点击下方按钮后，按浏览器提示确认指纹、面容或插入安全密钥。[#else]这里只能使用已经绑定到当前设备的指纹或硬件安全密钥。更换设备时，请先用其他验证方式登录，并在账户设置中为新设备绑定。[/#if]</p>
              [#else]
              <p>当前无法发起安全密钥验证，请选择其他验证方式。</p>
              [/#if]
            </div>
            [#elseif m.hasQr]
            <div class="qr-layout">
              <div class="qr-frame">
                <img src="${m.qrSrc?html}" alt="动态验证码绑定二维码"/>
              </div>
              <div class="qr-copy">
                <strong>使用身份验证器扫码</strong>
                <p>扫码后，应用会生成每 30 秒更新一次的 6 位验证码。</p>
              </div>
            </div>
            [#elseif m.hasMobile]
            <div class="sms-summary">
              <strong>短信验证码</strong>
              <p>验证码将发送到 ${m.maskedMobileText?html}</p>
            </div>
            [#else]
            <div class="sms-summary">
              <strong>${m.label?html}</strong>
              <p>请输入身份验证器当前显示的 6 位验证码。</p>
            </div>
            [/#if]

            [#if m.hasMobile && mfa.smsChannelAvailable]
            <button type="button" class="btn btn-secondary btn-block" onclick="sendSms(this.form)">
              [#if m.smsSent]重新发送短信验证码[#else]发送短信验证码[/#if]
            </button>
            [/#if]
          </div>
          [/#list]

          <div class="field code-block" id="mfaCodeBlock">
            <label class="field-label" for="code">6 位验证码</label>
            <input name="code" id="code" class="code-input" type="text" inputmode="numeric"
                   autocomplete="one-time-code" maxlength="6" pattern="[0-9]{6}"
                   placeholder="000000" required="required"[#if !binding] autofocus="autofocus"[/#if]/>
            <span class="field-hint">输入验证器或短信中的 6 位数字</span>
          </div>

          <button type="submit" class="btn btn-primary btn-block">
            [#if binding]完成绑定[#else]验证并登录[/#if]
          </button>
        </form>
      </div>
    </div>
  </section>

  <p class="page-foot">验证过程仅用于确认本次登录身份。</p>
</main>

<script>
  (function () {
    window.sendSms = function (form) {
      form.action = "${b.base}/cas/login/mfa/sms";
      form.submit();
    };

    var codeBlock = document.getElementById("mfaCodeBlock");
    var codeInput = document.getElementById("code");
    var credentialInput = document.getElementById("credential");
    var clientError = document.getElementById("mfaClientError");
    var clientErrorText = document.getElementById("mfaClientErrorText");
    var submittingWebAuthn = false;
    var webauthnPanel = document.querySelector('[data-method-panel="webauthn"]');

    function transportName(item) {
      return typeof item === "string" ? item : (item && (item.value || item.name)) || "";
    }

    function hasRoamingCredential() {
      if (!webauthnPanel) return false;
      try {
        var raw = webauthnPanel.getAttribute("data-webauthn-options") || "";
        var options = raw ? JSON.parse(raw) : null;
        var descriptors = (options && (options.allowCredentials || options.excludeCredentials)) || [];
        return descriptors.some(function (descriptor) {
          return (descriptor.transports || []).some(function (transport) {
            return ["usb", "nfc", "ble", "hybrid", "smart-card"].indexOf(transportName(transport)) >= 0;
          });
        });
      } catch (ignore) {
        return false;
      }
    }

    function detectWebAuthnSupport() {
      if (!window.PublicKeyCredential || !navigator.credentials || !window.isSecureContext) {
        return Promise.resolve(false);
      }
      if (hasRoamingCredential()) return Promise.resolve(true);
      if (PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable) {
        return PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable().catch(function () {
          return false;
        });
      }
      return Promise.resolve(false);
    }

    function disableSubmit() {
      var submit = document.querySelector('form button[type="submit"]');
      if (submit) submit.disabled = true;
    }

    function hideWebAuthnMethod() {
      var message = window.isSecureContext
        ? "当前浏览器不支持安全密钥验证，请改用 Chrome 或 Edge 打开。"
        : "安全密钥只能在 HTTPS 页面中使用。";
      var input = document.querySelector('input[name="method"][value="webauthn"]');
      var label = input ? input.closest("label") : null;
      if (label) {
        label.hidden = true;
        label.style.display = "none";
      }
      if (webauthnPanel) webauthnPanel.hidden = true;
      if (!input) return;
      if (input.type === "hidden") {
        showClientError(message);
        disableSubmit();
        return;
      }
      input.disabled = true;
      if (!input.checked) return;
      var next = Array.prototype.filter.call(
        document.querySelectorAll('input[name="method"][type="radio"]'),
        function (item) { return !item.disabled; })[0];
      if (next) {
        next.checked = true;
        selectMethod(next.value);
      } else {
        showClientError(message);
        disableSubmit();
      }
    }

    detectWebAuthnSupport().then(function (supported) {
      if (!supported) hideWebAuthnMethod();
    });

    function selectedMethod() {
      var checked = document.querySelector('input[name="method"]:checked');
      if (checked) return checked.value;
      var input = document.querySelector('input[name="method"]');
      return input ? input.value : "";
    }

    function showClientError(message) {
      if (!clientError || !clientErrorText) return;
      clientErrorText.textContent = message || "";
      clientError.hidden = !message;
    }

    function webAuthnErrorMessage(error) {
      switch (error && error.name) {
        case "NotReadableError":
          return "系统凭据管理器未能提供指纹或安全密钥。请确认设备已设置锁屏/指纹，更新浏览器和系统组件后重启重试，或改用其他浏览器。";
        case "NotAllowedError":
          return "此设备没有已绑定的安全密钥或指纹，或操作已取消/超时。请换用已绑定的设备，或先用其他验证方式登录后在此设备绑定指纹。";
        case "SecurityError":
          return "浏览器因 HTTPS 或域名配置拒绝了安全密钥操作，请检查部署地址。";
        case "NotSupportedError":
          return "当前浏览器或设备不支持这种安全密钥方式，请换用系统浏览器。";
        case "ConstraintError":
          return "当前认证器不满足指纹或用户验证要求。";
        default:
          return "浏览器与系统凭据管理器通信失败（" + ((error && error.name) || "未知错误")
            + "），请更新浏览器或系统后重试，或换用其他浏览器。";
      }
    }

    function selectMethod(method) {
      document.querySelectorAll("[data-method-panel]").forEach(function (panel) {
        var active = panel.getAttribute("data-method-panel") === method;
        panel.hidden = !active;
      });
      var webAuthn = method === "webauthn";
      if (codeBlock) codeBlock.hidden = webAuthn;
      if (codeInput) {
        codeInput.disabled = webAuthn;
        codeInput.required = !webAuthn;
      }
      showClientError("");
    }

    document.querySelectorAll('input[name="method"]').forEach(function (input) {
      input.addEventListener("change", function () {
        if (input.checked) selectMethod(input.value);
      });
    });

    var initialMethod = selectedMethod();
    if (initialMethod) selectMethod(initialMethod);

    function base64UrlToBuffer(value) {
      var base64 = value.replace(/-/g, "+").replace(/_/g, "/");
      var padding = base64.length % 4;
      if (padding) base64 += "===".slice(0, 4 - padding);
      var binary = atob(base64);
      var bytes = new Uint8Array(binary.length);
      for (var i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
      return bytes.buffer;
    }

    function prepareOptions(options, registration) {
      options.challenge = base64UrlToBuffer(options.challenge);
      if (registration && options.user && options.user.id) {
        options.user.id = base64UrlToBuffer(options.user.id);
      }
      var descriptors = registration ? options.excludeCredentials : options.allowCredentials;
      (descriptors || []).forEach(function (item) {
        if (item.id) item.id = base64UrlToBuffer(item.id);
      });
      return options;
    }

    function bufferToBase64Url(value) {
      if (!value) return null;
      var bytes = new Uint8Array(value);
      var binary = "";
      for (var i = 0; i < bytes.length; i += 1) binary += String.fromCharCode(bytes[i]);
      return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
    }

    function credentialJson(credential) {
      if (credential.toJSON) return JSON.stringify(credential.toJSON());
      var response = credential.response;
      var json = {
        id: credential.id,
        rawId: credential.id,
        type: credential.type,
        response: {
          clientDataJSON: bufferToBase64Url(response.clientDataJSON)
        }
      };
      if (response.attestationObject) {
        json.response.attestationObject = bufferToBase64Url(response.attestationObject);
      } else {
        json.response.authenticatorData = bufferToBase64Url(response.authenticatorData);
        json.response.signature = bufferToBase64Url(response.signature);
        if (response.userHandle) json.response.userHandle = bufferToBase64Url(response.userHandle);
      }
      if (credential.response && credential.response.getTransports && json.response) {
        json.response.transports = credential.response.getTransports();
      }
      return JSON.stringify(json);
    }

    function runWebAuthn(form) {
      var panel = document.querySelector('[data-method-panel="webauthn"] [data-webauthn-options]');
      if (!panel) throw new Error("当前页面没有安全密钥验证参数");
      var rawOptions = panel.getAttribute("data-webauthn-options") || "";
      if (!rawOptions) throw new Error("安全密钥验证参数不可用，请选择其他方式");
      if (!window.PublicKeyCredential || !navigator.credentials) {
        throw new Error("当前浏览器不支持安全密钥或指纹验证");
      }
      if (!window.isSecureContext) {
        throw new Error("安全密钥只能在 HTTPS 页面中使用");
      }
      var registration = panel.getAttribute("data-webauthn-registration") === "true";
      var publicKey = prepareOptions(JSON.parse(rawOptions), registration);
      var operation = registration ? navigator.credentials.create({publicKey: publicKey})
                                   : navigator.credentials.get({publicKey: publicKey});
      showClientError("");
      return operation.then(function (credential) {
        credentialInput.value = credentialJson(credential);
        submittingWebAuthn = true;
        form.submit();
      });
    }

    var form = document.forms.mfaForm;
    if (form) {
      form.addEventListener("submit", function (event) {
        if (selectedMethod() !== "webauthn" || submittingWebAuthn) return;
        event.preventDefault();
        try {
          runWebAuthn(form).catch(function (error) {
            if (window.console && console.warn) console.warn("[WebAuthn]", error && error.name, error && error.message);
            showClientError(webAuthnErrorMessage(error));
          });
        } catch (error) {
          if (window.console && console.warn) console.warn("[WebAuthn]", error && error.name, error && error.message);
          showClientError(error.message || "安全密钥验证失败");
        }
      });
    }

    var settingsUrl = "${b.base}/api/platform/login/settings?format=json";

    function text(id, value) {
      var element = document.getElementById(id);
      if (!element) return;
      var content = typeof value === "string" ? value.trim() : "";
      element.textContent = content;
      element.hidden = !content;
    }

    fetch(settingsUrl, {
      credentials: "same-origin",
      headers: {"Accept": "application/json"}
    })
      .then(function (response) {
        if (!response.ok) throw new Error("login settings unavailable");
        return response.json();
      })
      .then(function (data) {
        var org = data.org || {};
        var systemName = (data.systemName || "").trim() || "认证入口";
        var orgName = (org.name || "").trim() || (org.shortName || "").trim();

        text("mfa_system_name", systemName);
        text("mfa_org_name", orgName || "身份验证");
        document.title = systemName + " - " + (document.body.getAttribute("data-page") || "二次验证");

      })
      .catch(function () {
      });
  })();
</script>
</body>
</html>
