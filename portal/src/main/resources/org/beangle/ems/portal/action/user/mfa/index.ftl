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
          <p class="text-muted mb-0">开启后，下次登录需要提供动态验证码或短信验证码。</p>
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
      [#if !capabilityEnabled]
      <div class="alert alert-warning mt-3 mb-0">系统当前未开通二次验证能力，已绑定凭证暂不生效。</div>
      [#else]
      <div class="text-muted small mt-3">
        登录时可用方式：
        [#list methods as method]${method.label}[#sep]、[/#list]
      </div>
      [/#if]
      [#if totpEnabled || (userEnabled && !required)]
      <div class="d-flex flex-wrap gap-2 mt-3">
        [#if totpEnabled]
        [@b.a href="!bind" class="btn btn-outline-primary"][#if totpBinding??]重新绑定[#else]绑定动态验证码[/#if][/@]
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
      </div>
      [#elseif capabilityEnabled]
      <div class="alert alert-warning mt-3 mb-0">系统已开通二次验证，但当前账户没有可用的验证方式，暂时无法自助开启。</div>
      [/#if]
    </div>
  </div>
</div>
[@b.foot/]
