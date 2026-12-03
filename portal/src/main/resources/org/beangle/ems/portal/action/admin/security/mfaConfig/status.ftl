[#ftl]
[#if !b.ajax]
[@b.head/]
[@b.toolbar title="二次验证能力"]bar.addBack();[/@]
[/#if]
[@b.messages slash="3"/]
<div class="card" style="margin:1rem 0.5rem">
  <div class="card-body">
    <h5>系统能力</h5>
    <ul class="list-group">
      <li class="list-group-item">状态: [#if mfaEnabled]已启用[#else]未启用[/#if]</li>
      <li class="list-group-item">
        使用方式:
        [#if !mfaEnabled]
          --
        [#elseif mfaRequired]
          系统强制（所有用户）
        [#else]
          用户自愿开启
        [/#if]
      </li>
      <li class="list-group-item">
        验证方式:
        [#if mfaEnabled && mfaMethods?size>0]
          [#list mfaMethods as method]${method}[#sep]、[/#list]
        [#else]
          --
        [/#if]
      </li>
      [#if webauthnIgnoredReason??]
      <li class="list-group-item text-warning">
        WebAuthn 已忽略: ${webauthnIgnoredReason?html}
      </li>
      [#elseif webauthnSupported]
      <li class="list-group-item">WebAuthn: 已启用（安全密钥/指纹）</li>
      [/#if]
    </ul>
    [#if mfaRequired]
    <p class="text-muted mt-2 mb-0">部署配置已强制所有用户使用二次验证。用户仍可绑定或重新绑定验证方式，但不能关闭。</p>
    [#else]
    <p class="text-muted mt-2 mb-0">部署配置只决定系统是否提供二次验证能力。用户可在头像菜单的“二次验证”中自行开启、重新绑定或关闭。</p>
    [/#if]
  </div>
</div>
[#if !b.ajax]
[@b.foot/]
[/#if]
