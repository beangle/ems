[#ftl]
[@b.head/]
[@b.toolbar title="二次验证"]bar.addBack();[/@]
[@b.messages slash="3"/]
<div class="container-fluid" style="max-width:880px;margin-top:1rem">
  <div class="card">
    <div class="card-body">
      <div class="d-flex justify-content-between align-items-start gap-3">
        <div>
          <h5 class="mb-1">二次验证</h5>
          [#if required]
          <p class="text-muted mb-0">系统要求所有用户使用二次验证，开启后不能关闭。</p>
          [#else]
          <p class="text-muted mb-0">开启后，下次登录需要提供动态验证码、短信验证码或安全密钥。</p>
          [/#if]
        </div>
        [#if required]
        <span class="badge bg-danger">系统强制</span>
        [#elseif userEnabled]
        <span class="badge bg-success">已开启</span>
        [#else]
        <span class="badge bg-secondary">未开启</span>
        [/#if]
      </div>

      [#if !capabilityEnabled]
      <div class="alert alert-secondary mt-3 mb-0">系统尚未开通二次验证能力。</div>
      [#elseif required]
      <div class="alert alert-warning mt-3 mb-0">系统已强制启用二次验证，用户不能关闭。</div>
      [/#if]

      [#if userEnabled || required]
      <hr/>
      [#if totpBinding??]
      <div class="row g-3">
        <div class="col-md-7">
          <div class="text-muted small">验证方式</div>
          <div class="mt-1">动态验证码</div>
        </div>
        <div class="col-md-5">
          <div class="text-muted small">绑定时间</div>
          <div class="mt-1">${totpBinding.confirmedAt?string("yyyy-MM-dd HH:mm")}</div>
        </div>
      </div>
      [#elseif totpEnabled]
      <p class="mb-0">尚未绑定动态验证码，绑定后每次登录需要输入身份验证器中的 6 位验证码。</p>
      [/#if]
      [#if smsAvailable]
      <p class="text-muted small mt-3 mb-0">
        也可使用短信验证码完成登录[#if smsMobile??]，验证码发送至 ${smsMobile}[/#if]。
      </p>
      [/#if]
      [#if webauthnBindings?size > 0]
      <div class="mt-3">
        <div class="text-muted small mb-1">安全密钥/指纹</div>
        [#list webauthnBindings as binding]
        <div class="d-flex justify-content-between border-bottom py-1">
          <span>${binding.label?html}</span>
          <span class="text-muted small">${binding.confirmedAt?string("yyyy-MM-dd HH:mm")}</span>
        </div>
        [/#list]
      </div>
      [/#if]
      [#if !capabilityEnabled]
      <div class="alert alert-warning mt-3 mb-0">系统当前未开通二次验证能力，已绑定凭证暂不生效。</div>
      [#else]
      <div class="text-muted small mt-3">
        登录时可用方式：
        [#list methods as method]${method.label}[#sep]、[/#list]
      </div>
      [/#if]
      [#if totpEnabled || webauthnEnabled || (userEnabled && !required)]
      <div class="d-flex flex-wrap gap-2 mt-3">
        [#if totpEnabled]
        [@b.a href="!bind" class="btn btn-outline-primary"][#if totpBinding??]重新绑定[#else]绑定动态验证码[/#if][/@]
        [/#if]
        [#if webauthnEnabled]
        <button type="button" class="btn btn-outline-primary" id="mfaWebauthnAdd">
          [#if webauthnBindings?size > 0]添加安全密钥/指纹[#else]绑定安全密钥/指纹[/#if]
        </button>
        [/#if]
        [#if userEnabled && !required]
        [@b.form name="mfaDisableForm" action="!disable" onsubmit="return confirm('关闭后，下次登录将不再要求二次验证。确定关闭？');"]
          <button type="submit" class="btn btn-outline-danger">关闭二次验证</button>
        [/@]
        [/#if]
      </div>
      [/#if]
      [#elseif canEnable]
      <hr/>
      <p class="mb-2">选择一种方式开启后，每次登录会要求完成二次验证。</p>
      <p class="text-muted small mb-3">
        登录时可用方式：
        [#list methods as method]${method.label}[#sep]、[/#list]
      </p>
      <div class="d-flex flex-wrap gap-2">
        [#if totpEnabled]
        [@b.a href="!bind" class="btn btn-primary"]绑定动态验证码[/@]
        [/#if]
        [#if smsAvailable]
        [@b.form name="mfaSmsEnableForm" action="!enable"]
          <button type="submit" class="btn btn-outline-primary">使用短信验证码开启</button>
        [/@]
        [#if smsMobile??]
        <span class="align-self-center text-muted small">验证码发送至 ${smsMobile}</span>
        [/#if]
        [/#if]
        [#if webauthnEnabled]
        <button type="button" class="btn btn-primary" id="mfaWebauthnAdd">绑定安全密钥/指纹</button>
        [/#if]
      </div>
      [#elseif capabilityEnabled]
      <div class="alert alert-warning mt-3 mb-0">系统已开通二次验证，但当前账户没有可用的验证方式，暂时无法自助开启。</div>
      [/#if]
      <div id="mfaWebauthnStatus" class="small mt-2" hidden="hidden"></div>
    </div>
  </div>
</div>
<script>
  (function () {
    var button = document.getElementById("mfaWebauthnAdd");
    if (!button) return;

    var status = document.getElementById("mfaWebauthnStatus");
    var optionsUrl = "${b.url('!webauthnOptions')}?format=json";
    var confirmUrl = "${b.url('!confirmWebAuthn')}?format=json";
    var pending = null;
    var rawOptions = null;
    var optionsLoading = false;
    var optionsError = null;

    function showStatus(message, failed) {
      if (!status) return;
      status.textContent = message || "";
      status.hidden = !message;
      status.className = "small mt-2 " + (failed ? "text-danger" : "text-muted");
    }

    function base64UrlToBuffer(value) {
      var base64 = value.replace(/-/g, "+").replace(/_/g, "/");
      var padding = base64.length % 4;
      if (padding) base64 += "===".slice(0, 4 - padding);
      var binary = atob(base64);
      var bytes = new Uint8Array(binary.length);
      for (var i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
      return bytes.buffer;
    }

    function prepareCreationOptions(options) {
      options.challenge = base64UrlToBuffer(options.challenge);
      if (options.user && options.user.id) options.user.id = base64UrlToBuffer(options.user.id);
      (options.excludeCredentials || []).forEach(function (item) {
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
          clientDataJSON: bufferToBase64Url(response.clientDataJSON),
          attestationObject: bufferToBase64Url(response.attestationObject)
        }
      };
      if (credential.response && credential.response.getTransports && json.response) {
        json.response.transports = credential.response.getTransports();
      }
      return JSON.stringify(json);
    }

    function postForm(url, values) {
      return fetch(url, {
        method: "POST",
        credentials: "same-origin",
        headers: {
          "Accept": "application/json",
          "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
        },
        body: new URLSearchParams(values)
      }).then(function (response) {
        if (!response.ok) throw new Error("请求失败，请稍后重试");
        return response.json();
      });
    }

    function loadOptions() {
      if (optionsLoading) return;
      optionsLoading = true;
      optionsError = null;
      postForm(optionsUrl, {})
        .then(function (data) {
          if (!data.ok) throw new Error(data.message || "无法开始绑定");
          pending = data.pending;
          rawOptions = data.options;
        })
        .catch(function (error) {
          pending = null;
          rawOptions = null;
          optionsError = error.message || "无法获取安全密钥绑定参数，请稍后重试。";
        })
        .then(function () {
          optionsLoading = false;
        });
    }

    button.addEventListener("click", function () {
      if (!window.PublicKeyCredential || !navigator.credentials || !navigator.credentials.create) {
        showStatus("当前浏览器不支持安全密钥或指纹验证。", true);
        return;
      }

      if (!rawOptions || !pending) {
        showStatus(optionsLoading ? "正在准备绑定参数，请稍后重试…" : (optionsError || "绑定参数尚未准备好，请稍后重试。"), true);
        loadOptions();
        return;
      }

      var name = window.prompt("给这个安全密钥起个名称", "我的指纹/安全密钥");
      if (name === null) return;
      button.disabled = true;
      showStatus("正在等待浏览器确认…", false);

      navigator.credentials.create({publicKey: prepareCreationOptions(JSON.parse(rawOptions))})
        .then(function (credential) {
          return postForm(confirmUrl, {
            pending: pending,
            name: (name || "").trim() || "安全密钥",
            credential: credentialJson(credential)
          });
        })
        .then(function (data) {
          if (!data.ok) throw new Error(data.message || "安全密钥绑定失败");
          showStatus("绑定成功，正在刷新页面…", false);
          window.setTimeout(function () { window.location.reload(); }, 500);
        })
        .catch(function (error) {
          button.disabled = false;
          var message = error && error.name === "NotAllowedError" ? "操作已取消或超时" : (error.message || "安全密钥绑定失败");
          showStatus(message, true);
          pending = null;
          rawOptions = null;
          loadOptions();
        });
    });

    if (window.PublicKeyCredential && navigator.credentials && navigator.credentials.create) {
      loadOptions();
    }
  })();
</script>
[@b.foot/]
