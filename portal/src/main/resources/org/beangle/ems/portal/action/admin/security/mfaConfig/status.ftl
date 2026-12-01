[#ftl]
[#if !b.ajax]
[@b.head/]
[@b.toolbar title="二次验证状态"]bar.addBack();[/@]
[/#if]
[@b.messages slash="3"/]
<div class="card" style="margin:1rem 0.5rem">
  <div class="card-body">
    <h5>系统策略</h5>
    <ul class="list-group">
      <li class="list-group-item">状态: [#if mfaEnabled]已启用[#else]未启用[/#if]</li>
      <li class="list-group-item">
        验证方式:
        [#if mfaEnabled && mfaMethods?size>0]
          [#list mfaMethods as method]${method}[#sep]、[/#list]
        [#else]
          --
        [/#if]
      </li>
    </ul>
    <p class="text-muted mt-2 mb-0">策略由部署配置统一控制，用户绑定可在用户修改页查看和解除。</p>
  </div>
</div>
[#if !b.ajax]
[@b.foot/]
[/#if]
