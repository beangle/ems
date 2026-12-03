[#ftl]
[@b.head/]
[@b.toolbar title="开启二次验证"]bar.addBack();[/@]
[@b.messages slash="3"/]
<div class="container-fluid" style="max-width:880px;margin-top:1rem">
  <div class="card">
    <div class="card-body">
      <h5 class="mb-1">绑定动态验证码</h5>
      <p class="text-muted">使用身份验证器扫描二维码，然后输入验证器当前显示的 6 位验证码。</p>

      [#if error??]
      <div class="alert alert-danger">${error?html}</div>
      [/#if]

      <div class="row g-4 align-items-center">
        <div class="col-md-5 text-center">
          <img src="${qrSrc?html}" alt="动态验证码绑定二维码"
               style="width:240px;height:240px;max-width:100%;border:1px solid #dee2e6;border-radius:12px;padding:8px;background:#fff"/>
        </div>
        <div class="col-md-7">
          <p class="mb-2">无法扫码时，可手动输入以下密钥：</p>
          <p><code style="word-break:break-all">${secretText?html}</code></p>
          <p class="text-muted small">密钥仅在本次绑定过程中展示，请勿转发给他人。</p>
          [@b.form name="mfaBindForm" action="!confirm"]
            <input type="hidden" name="pending" value="${pending?html}"/>
            <div class="mb-3" style="max-width:320px">
              <label class="form-label" for="code">6 位验证码</label>
              <input id="code" name="code" type="text" class="form-control" inputmode="numeric"
                     autocomplete="one-time-code" maxlength="6" pattern="[0-9]{6}"
                     placeholder="000000" required="required" autofocus="autofocus"/>
            </div>
            <button type="submit" class="btn btn-primary">完成开启</button>
            [@b.a href="!index" class="btn btn-link"]取消[/@]
          [/@]
        </div>
      </div>
    </div>
  </div>
</div>
[@b.foot/]
