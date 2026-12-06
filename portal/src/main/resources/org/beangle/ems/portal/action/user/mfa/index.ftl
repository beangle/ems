[#ftl]
[@b.head/]
[@b.toolbar title="账户设置"]bar.addBack();[/@]
[@b.messages slash="3"/]
<style>
  .account-settings {
    --as-border: var(--bs-border-color, #dee2e6);
    --as-muted: var(--bs-secondary-color, #6c757d);
    max-width: 1120px;
    margin: .75rem auto 2rem;
    padding: 0 1rem;
    color: var(--bs-body-color, #212529);
  }
  .account-settings-hero {
    display: flex;
    align-items: center;
    gap: .8rem;
    padding: .75rem .95rem;
    margin-bottom: .85rem;
    border: 1px solid var(--as-border);
    border-radius: .7rem;
    background: var(--bs-body-bg, #fff);
  }
  .account-settings-avatar {
    width: 56px;
    height: 56px;
    flex: 0 0 auto;
    border-radius: 50%;
    border: 1px solid var(--as-border);
    object-fit: cover;
  }
  .account-settings-identity { min-width: 0; }
  .account-settings-name-row {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: .4rem;
  }
  .account-settings-name-row h1 {
    margin: 0;
    font-size: 1.25rem;
    line-height: 1.25;
  }
  .account-settings-subtitle {
    margin-top: .12rem;
    color: var(--as-muted);
    font-size: .84rem;
    word-break: break-word;
  }
  .account-settings-meta {
    display: flex;
    flex-wrap: wrap;
    gap: .2rem .8rem;
    margin-top: .28rem;
    color: var(--as-muted);
    font-size: .8rem;
  }
  .account-settings-meta i { margin-right: .3rem; }
  .account-settings-layout {
    display: grid;
    grid-template-columns: 210px minmax(0, 1fr);
    gap: .9rem;
    align-items: start;
  }
  .account-settings-nav {
    position: sticky;
    top: 1rem;
    display: flex;
    flex-direction: column;
    gap: .15rem;
    padding: .4rem;
    border: 1px solid var(--as-border);
    border-radius: .9rem;
    background: var(--bs-body-bg, #fff);
  }
  .account-settings-nav-title {
    padding: .45rem .7rem .35rem;
    color: var(--as-muted);
    font-size: .75rem;
    font-weight: 600;
    letter-spacing: .04em;
    text-transform: uppercase;
  }
  .account-settings-nav a {
    display: flex;
    align-items: center;
    gap: .55rem;
    padding: .55rem .7rem;
    border-radius: .55rem;
    color: var(--bs-body-color, #212529);
    font-size: .9rem;
    text-decoration: none;
  }
  .account-settings-nav a i { width: 1rem; text-align: center; color: var(--as-muted); }
  .account-settings-nav a:hover { background: rgba(13, 110, 253, .07); }
  .account-settings-nav a.is-active {
    color: var(--bs-primary, #0d6efd);
    background: rgba(13, 110, 253, .1);
    font-weight: 600;
  }
  .account-settings-nav a.is-active i { color: inherit; }
  .account-settings-content {
    display: flex;
    min-width: 0;
    flex-direction: column;
    gap: .85rem;
  }
  .account-settings-section {
    overflow: hidden;
    border: 1px solid var(--as-border);
    border-radius: .7rem;
    background: var(--bs-body-bg, #fff);
    scroll-margin-top: 1rem;
  }
  .account-settings-section-head {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 1rem;
    padding: .75rem .95rem;
    border-bottom: 1px solid var(--as-border);
  }
  .account-settings-section-head h2 {
    margin: 0;
    font-size: 1rem;
    line-height: 1.4;
  }
  .account-settings-section-head p {
    margin: .12rem 0 0;
    color: var(--as-muted);
    font-size: .82rem;
  }
  .account-settings-section-body { padding: .1rem .95rem .85rem; }
  .account-settings-facts {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: .4rem;
    margin: 0;
    padding-top: .55rem;
  }
  .account-settings-fact {
    min-width: 0;
    padding: .45rem .55rem;
    border-radius: .45rem;
    background: rgba(108, 117, 125, .045);
  }
  .account-settings-fact.is-wide { grid-column: 1 / -1; }
  .account-settings-fact-label {
    color: var(--as-muted);
    font-size: .72rem;
    font-weight: 600;
    letter-spacing: .02em;
  }
  .account-settings-fact-value {
    margin: .15rem 0 0;
    font-size: .88rem;
    line-height: 1.4;
    word-break: break-word;
  }
  .account-settings-row {
    display: grid;
    grid-template-columns: 9.5rem minmax(0, 1fr);
    gap: .75rem;
    padding: .7rem 0;
    border-bottom: 1px solid var(--as-border);
  }
  .account-settings-row:last-child { border-bottom: 0; }
  .account-settings-label {
    color: var(--as-muted);
    font-size: .86rem;
  }
  .account-settings-value {
    min-width: 0;
    word-break: break-word;
  }
  .account-settings-value .btn { margin-right: .25rem; }
  .account-settings-subhead {
    margin: 1.2rem 0 .45rem;
    font-size: .9rem;
    font-weight: 700;
  }
  .account-settings-subhead:first-child { margin-top: .35rem; }
  .account-settings-tags {
    display: flex;
    flex-wrap: wrap;
    gap: .35rem;
  }
  .account-settings-tag {
    display: inline-flex;
    align-items: center;
    padding: .12rem .45rem;
    border: 1px solid var(--as-border);
    border-radius: 999px;
    background: rgba(108, 117, 125, .06);
    font-size: .78rem;
  }
  .account-settings-method {
    display: grid;
    grid-template-columns: 2rem minmax(0, 1fr) auto;
    gap: .85rem;
    align-items: start;
    padding: 1rem 0;
    border-bottom: 1px solid var(--as-border);
  }
  .account-settings-method:last-child { border-bottom: 0; }
  .account-settings-method-icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 2rem;
    height: 2rem;
    border-radius: .55rem;
    color: var(--bs-primary, #0d6efd);
    background: rgba(13, 110, 253, .1);
  }
  .account-settings-method-title {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: .45rem;
    font-weight: 600;
  }
  .account-settings-method-desc {
    margin: .2rem 0 0;
    color: var(--as-muted);
    font-size: .85rem;
  }
  .account-settings-method-action {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: .4rem;
  }
  .account-settings-credentials {
    margin: .55rem 0 0;
    padding: 0;
    list-style: none;
  }
  .account-settings-credentials li {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: .75rem;
    padding: .4rem 0;
    border-top: 1px dashed var(--as-border);
    font-size: .84rem;
  }
  .account-settings-danger {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 1rem;
    margin-top: 1rem;
    padding: .9rem 1rem;
    border: 1px solid rgba(220, 53, 69, .3);
    border-radius: .65rem;
    background: rgba(220, 53, 69, .04);
  }
  .account-settings-danger strong { color: var(--bs-danger, #dc3545); }
  .account-settings-danger p {
    margin: .2rem 0 0;
    color: var(--as-muted);
    font-size: .84rem;
  }
  .account-settings-permission {
    padding: .75rem 0;
    border-bottom: 1px solid var(--as-border);
  }
  .account-settings-permission:last-child { border-bottom: 0; }
  .account-settings-permission-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: .4rem .8rem;
  }
  .account-settings-permission-title { font-weight: 600; }
  .account-settings-permission-meta {
    color: var(--as-muted);
    font-size: .82rem;
  }
  .account-settings-filter {
    display: grid;
    grid-template-columns: 5rem minmax(0, 1fr);
    gap: .75rem;
    margin-top: .5rem;
    font-size: .84rem;
  }
  .account-settings-filter code {
    display: block;
    padding: .4rem .55rem;
    border-radius: .4rem;
    color: inherit;
    background: rgba(108, 117, 125, .09);
    white-space: pre-wrap;
    word-break: break-word;
  }
  .account-settings-profile-range {
    padding: .65rem 0;
    border-bottom: 1px dashed var(--as-border);
  }
  .account-settings-profile-range:last-child { border-bottom: 0; }
  .account-settings-range-title {
    margin-bottom: .35rem;
    font-weight: 600;
  }
  .account-settings-range-row {
    display: grid;
    grid-template-columns: 7rem minmax(0, 1fr);
    gap: .5rem;
    padding: .18rem 0;
    font-size: .84rem;
  }
  .account-settings-range-label { color: var(--as-muted); }
  @media (max-width: 767.98px) {
    .account-settings { margin-top: .55rem; padding: 0 .6rem; }
    .account-settings-hero { align-items: flex-start; padding: .7rem .75rem; }
    .account-settings-avatar { width: 46px; height: 46px; }
    .account-settings-layout { grid-template-columns: minmax(0, 1fr); gap: .65rem; }
    .account-settings-nav {
      position: static;
      flex-direction: row;
      overflow-x: auto;
      padding: .3rem;
    }
    .account-settings-nav-title { display: none; }
    .account-settings-nav a { flex: 0 0 auto; white-space: nowrap; }
    .account-settings-section-head { padding: .7rem .8rem; }
    .account-settings-section-body { padding: .1rem .8rem .75rem; }
    .account-settings-facts { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .35rem; }
    .account-settings-fact.is-wide { grid-column: auto; }
    .account-settings-row { grid-template-columns: minmax(0, 1fr); gap: .15rem; }
    .account-settings-method { grid-template-columns: 2rem minmax(0, 1fr); }
    .account-settings-method-action {
      grid-column: 2;
      justify-content: flex-start;
    }
    .account-settings-danger { align-items: flex-start; flex-direction: column; }
    .account-settings-filter { grid-template-columns: minmax(0, 1fr); gap: .25rem; }
    .account-settings-range-row { grid-template-columns: 5.5rem minmax(0, 1fr); }
  }
</style>

<div class="account-settings">
  <div class="account-settings-hero">
    <img src="${avatarUrl}" class="account-settings-avatar" alt="${user.name?html}">
    <div class="account-settings-identity">
      <div class="account-settings-name-row">
        <h1>${user.name?html}</h1>
        [#if isRoot]<span class="badge bg-primary">超级管理员</span>[/#if]
        [#if user.locked]
        <span class="badge bg-warning text-dark">已锁定</span>
        [#elseif !user.enabled]
        <span class="badge bg-secondary">已停用</span>
        [#else]
        <span class="badge bg-success">正常</span>
        [/#if]
      </div>
      <div class="account-settings-subtitle">${user.description?html}</div>
      <div class="account-settings-meta">
        <span><i class="fas fa-id-badge"></i>${user.code?html}</span>
        <span><i class="fas fa-building"></i>${domain.title?html}</span>
        <span><i class="fas fa-globe"></i>${(user.org.name)!'未设置'}</span>
      </div>
    </div>
  </div>

  [#assign settingsUrl = b.requestURI /]
  <div class="account-settings-layout">
    <nav class="account-settings-nav" aria-label="账户设置导航">
      <div class="account-settings-nav-title">设置</div>
      <a href="${settingsUrl}#overview" class="is-active"><i class="far fa-id-card"></i>概览</a>
      <a href="${settingsUrl}#security"><i class="fas fa-shield-halved"></i>登录与安全</a>
      [#if capabilityEnabled]
      <a href="${settingsUrl}#mfa"><i class="fas fa-key"></i>二次认证</a>
      [/#if]
      <a href="${settingsUrl}#roles"><i class="fas fa-users"></i>角色与用户组</a>
      <a href="${settingsUrl}#permissions"><i class="fas fa-lock"></i>功能权限</a>
      <a href="${settingsUrl}#data-permissions"><i class="fas fa-database"></i>业务场景与数据范围</a>
    </nav>

    <div class="account-settings-content">
      <section id="overview" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>账户信息</h2>
            <p>当前业务系统中的个人资料。</p>
          </div>
        </div>
        <div class="account-settings-section-body">
          <dl class="account-settings-facts">
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">账号</dt>
            <dd class="account-settings-fact-value">${user.code?html}</dd>
          </div>
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">姓名</dt>
            <dd class="account-settings-fact-value">${user.name?html}</dd>
          </div>
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">部门</dt>
            <dd class="account-settings-fact-value">
              [#if user.depart??]
                [#if user.depart.shortName??]${user.depart.shortName?html}[#else]${user.depart.name?html}[/#if]
              [#else]
              未设置
              [/#if]
            </dd>
          </div>
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">身份</dt>
            <dd class="account-settings-fact-value">${user.category.name?html}</dd>
          </div>
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">手机</dt>
            <dd class="account-settings-fact-value">
              [#if user.mobile?? && user.mobile?length > 10]
              <span title="${user.mobile}">${(user.mobile[0..2])!}****${(user.mobile[7..10])!}</span>
              [#else]
              ${user.mobile!'未设置'}
              [/#if]
            </dd>
          </div>
          <div class="account-settings-fact">
            <dt class="account-settings-fact-label">邮箱</dt>
            <dd class="account-settings-fact-value">${user.email!'未设置'}</dd>
          </div>
          </dl>
        </div>
      </section>

      <section id="security" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>登录与安全</h2>
            <p>登录凭据和安全入口。</p>
          </div>
        </div>
        <div class="account-settings-section-body">
          <div class="account-settings-row">
            <div class="account-settings-label">登录方式</div>
            <div class="account-settings-value">[#if remoteLogin]统一身份认证[#else]本地账号登录[/#if]</div>
          </div>
          <div class="account-settings-row">
            <div class="account-settings-label">密码</div>
            <div class="account-settings-value">
              [#if !passwordChangeable]
              <span class="text-muted">由统一身份平台管理</span>
              [#else]
              <a href="/cas/edit" class="btn btn-sm btn-outline-primary">修改密码</a>
              [/#if]
            </div>
          </div>
          <div class="account-settings-row">
            <div class="account-settings-label">头像</div>
            <div class="account-settings-value">
              <a href="${portalUrl}/user/avatar" class="btn btn-sm btn-outline-secondary">更新个人照片</a>
            </div>
          </div>
          [#if capabilityEnabled]
          <div class="account-settings-row">
            <div class="account-settings-label">二次认证</div>
            <div class="account-settings-value">
              [#if required]
              <span class="badge bg-danger">系统要求</span>
              [#elseif userEnabled]
              <span class="badge bg-success">已开启</span>
              [#else]
              <span class="badge bg-secondary">未开启</span>
              [/#if]
              <a href="${settingsUrl}#mfa" class="ms-2">管理</a>
            </div>
          </div>
          [/#if]
        </div>
      </section>

      [#if capabilityEnabled]
      <section id="mfa" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>二次认证</h2>
            <p>为账号增加动态验证码、短信或安全密钥验证。</p>
          </div>
          [#if required]
          <span class="badge bg-danger">系统强制</span>
          [#elseif userEnabled]
          <span class="badge bg-success">已开启</span>
          [#else]
          <span class="badge bg-secondary">未开启</span>
          [/#if]
        </div>
        <div class="account-settings-section-body">
          [#if bindings?size > 0]
          <div class="account-settings-subhead">已绑定</div>
          <div class="account-settings-tags">
            [#list bindings as binding]
            <span class="account-settings-tag">${binding.label?html}</span>
            [/#list]
          </div>
          [/#if]

          <div class="mt-2">
            [#if totpEnabled]
            <div class="account-settings-method">
              <div class="account-settings-method-icon"><i class="fas fa-mobile-screen-button"></i></div>
              <div>
                <div class="account-settings-method-title">
                  动态验证码
                  [#if totpBinding??]
                  <span class="badge bg-success">已绑定</span>
                  [#else]
                  <span class="badge bg-secondary">未绑定</span>
                  [/#if]
                </div>
                <p class="account-settings-method-desc">
                  [#if totpBinding??]
                  绑定于 ${totpBinding.confirmedAt?string("yyyy-MM-dd HH:mm")}
                  [#else]
                  使用身份验证器生成 6 位验证码。
                  [/#if]
                </p>
              </div>
              <div class="account-settings-method-action">
                [@b.a href="!bind" class="btn btn-sm btn-outline-primary"][#if totpBinding??]重新绑定[#else]绑定[/#if][/@]
              </div>
            </div>
            [/#if]

            [#if smsAvailable]
            <div class="account-settings-method">
              <div class="account-settings-method-icon"><i class="fas fa-comment-sms"></i></div>
              <div>
                <div class="account-settings-method-title">
                  短信验证码
                  [#if userEnabled]
                  <span class="badge bg-success">可用</span>
                  [#else]
                  <span class="badge bg-secondary">可开启</span>
                  [/#if]
                </div>
                <p class="account-settings-method-desc">
                  验证码发送至 ${smsMobile!'当前账号手机号'}。
                </p>
              </div>
              <div class="account-settings-method-action">
                [#if !required && !userEnabled]
                [@b.form name="mfaSmsEnableForm" action="!enable"]
                <button type="submit" class="btn btn-sm btn-outline-primary">开启</button>
                [/@]
                [/#if]
              </div>
            </div>
            [/#if]

            [#if webauthnEnabled]
            <div class="account-settings-method">
              <div class="account-settings-method-icon"><i class="fas fa-fingerprint"></i></div>
              <div>
                <div class="account-settings-method-title">
                  安全密钥 / 指纹
                  [#if webauthnBindings?size > 0]
                  <span class="badge bg-success">${webauthnBindings?size} 个</span>
                  [#else]
                  <span class="badge bg-secondary">未绑定</span>
                  [/#if]
                </div>
                <p class="account-settings-method-desc">
                  [#if webauthnBindings?size > 0]
                  已为 ${webauthnBindings?size} 个设备绑定凭证。新增手机或电脑时，请先在该设备用 TOTP/短信等方式登录，再点“为当前设备添加”。
                  [#else]
                  使用本机指纹、面容或硬件安全密钥完成验证。
                  [/#if]
                </p>
                [#if webauthnBindings?size > 0]
                <ul class="account-settings-credentials">
                  [#list webauthnBindings as binding]
                  <li>
                    <span>${binding.label?html}</span>
                    <span class="account-settings-permission-meta">${binding.confirmedAt?string("yyyy-MM-dd HH:mm")}</span>
                  </li>
                  [/#list]
                </ul>
                [/#if]
              </div>
              <div class="account-settings-method-action">
                <button type="button" class="btn btn-sm btn-outline-primary" id="mfaWebauthnAdd">
                  [#if webauthnBindings?size > 0]为当前设备添加[#else]绑定当前设备[/#if]
                </button>
                <p class="small text-muted mt-2 mb-0" id="mfaWebauthnUnsupported" hidden>当前浏览器无法完成安全密钥绑定，请改用 Chrome 或 Edge。</p>
              </div>
            </div>
            [/#if]
          </div>

          [#if !canEnable && !userEnabled]
          <div class="alert alert-warning mt-3 mb-0">当前账户没有可用的验证方式，暂时无法自助开启。</div>
          [/#if]
          [#if userEnabled && !required]
          <div class="account-settings-danger">
            <div>
              <strong>关闭二次认证</strong>
              <p>关闭时会移除动态验证码、安全密钥/指纹等已绑定凭证。</p>
            </div>
            [@b.form name="mfaDisableForm" action="!disable" onsubmit="return confirm('关闭后会清除所有已绑定的二次验证凭证，下次登录将不再要求二次验证。确定关闭？');"]
            <button type="submit" class="btn btn-sm btn-outline-danger">关闭并清除绑定</button>
            [/@]
          </div>
          [#elseif required]
          <div class="alert alert-warning mt-3 mb-0">系统已强制启用二次认证，当前账号不能关闭。</div>
          [/#if]
          <div id="mfaWebauthnStatus" class="small mt-2" hidden="hidden"></div>
        </div>
      </section>
      [/#if]

      <section id="roles" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>角色与用户组</h2>
            <p>当前业务系统下的角色和用户组归属。</p>
          </div>
        </div>
        <div class="account-settings-section-body">
          [#if isRoot]
          <div class="alert alert-primary mt-3">当前账号为超级管理员，不需要角色授权。</div>
          [/#if]
          <div class="account-settings-subhead">角色</div>
          [#if roles?size == 0]
          <p class="text-muted mb-0">[#if isRoot]超级管理员不需要角色授权。[#else]当前业务系统下没有分配角色。[/#if]</p>
          [#else]
          [#list roles as role]
          <div class="account-settings-permission">
            <div class="account-settings-permission-head">
              <span class="account-settings-permission-title">${role.name?html}</span>
              <span class="account-settings-permission-meta">
                [#list roleEnvNames[role.id?c]! as envName]${envName?html}[#sep]、[/#list]
              </span>
            </div>
          </div>
          [/#list]
          [/#if]

          <div class="account-settings-subhead">用户组</div>
          [#if user.group?? || user.groups?size > 0]
          <div class="account-settings-tags">
            [#if user.group??]<span class="account-settings-tag">${user.group.name?html}</span>[/#if]
            [#list user.groups as membership]<span class="account-settings-tag">${membership.group.name?html}</span>[/#list]
          </div>
          [#else]
          <p class="text-muted mb-0">当前没有加入用户组。</p>
          [/#if]
        </div>
      </section>

      <section id="permissions" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>功能权限</h2>
            <p>当前业务系统下生效的功能权限。</p>
          </div>
        </div>
        <div class="account-settings-section-body">
          [#if permissionsByApp?size == 0]
          <p class="text-muted mb-0">[#if isRoot]可访问全部功能资源。[#else]没有可见的功能资源授权。[/#if]</p>
          [#else]
          [#list permissionsByApp as appName, resources]
          <div class="account-settings-permission">
            <div class="account-settings-permission-title">${appName?html}</div>
            <div class="account-settings-tags mt-2">
              [#list resources as resourceName]
              <span class="account-settings-tag">${resourceName?html}</span>
              [/#list]
            </div>
          </div>
          [/#list]
          [/#if]
        </div>
      </section>

      <section id="data-permissions" class="account-settings-section">
        <div class="account-settings-section-head">
          <div>
            <h2>业务场景与数据范围</h2>
            <p>当前账号适用的业务场景、数据范围和数据过滤规则。</p>
          </div>
        </div>
        <div class="account-settings-section-body">
          <div class="account-settings-subhead">业务场景与数据范围</div>
          [#if profiles?size == 0]
          <p class="text-muted mb-0">没有配置业务场景数据范围。</p>
          [#else]
          [#list profiles as profile]
          <div class="account-settings-profile-range">
            <div class="account-settings-range-title">${profile.env.name?html}</div>
            [#if profile.properties?size == 0]
            <div class="account-settings-permission-meta">未限制数据维度。</div>
            [#else]
            [#list profile.properties?keys as fieldName]
            [#if dimensionMap[fieldName]??]
            [#assign field = dimensionMap[fieldName]/]
            [#assign fieldValue = fieldMaps[profile.id?string][field.name]!/]
            <div class="account-settings-range-row">
              <span class="account-settings-range-label">${field.title?html}</span>
              <span>
                [#if !field.valueType && field.properties?? && profile.properties.get(fieldName)!='*']
                  [#list fieldValue as value]
                    [#list field.properties?split(",") as pName]${value[pName]!}[/#list]
                    [#if value_has_next]、[/#if]
                  [/#list]
                [#else]
                  [#if fieldValue?is_collection]
                    [#list fieldValue as value]${value}[#sep]、[/#list]
                  [#else]
                    ${fieldValue}
                  [/#if]
                [/#if]
              </span>
            </div>
            [/#if]
            [/#list]
            [/#if]
          </div>
          [/#list]
          [/#if]

          <div class="account-settings-subhead">数据过滤规则</div>
          [#if dataPermissions?size == 0]
          <p class="text-muted mb-0">[#if isRoot]不受数据过滤规则限制。[#else]当前没有与账号角色关联的数据过滤规则。[/#if]</p>
          [#else]
          [#list dataPermissions as permission]
          <div class="account-settings-permission">
            <div class="account-settings-permission-head">
              <span class="account-settings-permission-title">${permission.resource.title!'数据资源'}</span>
              <span class="account-settings-permission-meta">
                ${(permission.app.title)!'全部应用'} · ${(permission.role.name)!'所有用户'}
              </span>
            </div>
            [#if permission.description?has_content]
            <div class="account-settings-permission-meta mt-1">${permission.description?html}</div>
            [/#if]
            <div class="account-settings-filter">
              <span class="account-settings-label">过滤条件</span>
              <code>${permission.filters?html}</code>
            </div>
            [#if permission.restrictions?? && permission.restrictions?has_content]
            <div class="account-settings-filter">
              <span class="account-settings-label">其他约束</span>
              <code>${permission.restrictions?html}</code>
            </div>
            [/#if]
            <div class="account-settings-permission-meta mt-2">
              生效：${(permission.beginAt?string("yyyy-MM-dd"))!"-"}
              [#if permission.endAt??]
              至 ${(permission.endAt?string("yyyy-MM-dd"))!"-"}
              [#else]
              起长期有效
              [/#if]
            </div>
          </div>
          [/#list]
          [/#if]
        </div>
      </section>
    </div>
  </div>
</div>

<script>
  (function () {
    var links = Array.prototype.slice.call(document.querySelectorAll(".account-settings-nav a[href^='#']"));
    if (!links.length || !window.IntersectionObserver) return;
    var byId = {};
    links.forEach(function (link) {
      var section = document.getElementById(link.getAttribute("href").substring(1));
      if (section) byId[section.id] = link;
    });
    var observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        links.forEach(function (link) { link.classList.remove("is-active"); });
        var link = byId[entry.target.id];
        if (link) link.classList.add("is-active");
      });
    }, { rootMargin: "-15% 0px -70% 0px", threshold: 0 });
    Object.keys(byId).forEach(function (id) { observer.observe(document.getElementById(id)); });
  })();
</script>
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

    if (!window.PublicKeyCredential || !navigator.credentials || !window.isSecureContext) {
      button.hidden = true;
      var unsupported = document.getElementById("mfaWebauthnUnsupported");
      if (unsupported) {
        unsupported.textContent = window.isSecureContext
          ? "当前浏览器无法完成安全密钥绑定，请改用 Chrome 或 Edge。"
          : "安全密钥只能在 HTTPS 页面中使用。";
        unsupported.hidden = false;
      }
      return;
    }

    function showStatus(message, failed) {
      if (!status) return;
      status.textContent = message || "";
      status.hidden = !message;
      status.className = "small mt-2 " + (failed ? "text-danger" : "text-muted");
    }

    function webAuthnErrorMessage(error) {
      switch (error && error.name) {
        case "NotReadableError":
          return "系统凭据管理器未能提供指纹或安全密钥。请确认设备已设置锁屏/指纹，更新浏览器和系统组件后重启重试，或改用其他浏览器。";
        case "NotAllowedError":
          return "操作已取消或超时，或当前浏览器/设备没有可用的指纹认证器。请使用 Chrome/Edge 等系统浏览器，确认页面为 HTTPS，并已设置手机指纹或锁屏。";
        case "SecurityError":
          return "浏览器因 HTTPS 或域名配置拒绝了安全密钥操作，请检查部署地址。";
        case "NotSupportedError":
          return "当前浏览器或设备不支持这种安全密钥方式，请换用系统浏览器。";
        case "InvalidStateError":
          return "这个安全密钥已经绑定过了。";
        case "ConstraintError":
          return "当前认证器不满足指纹或用户验证要求。";
        default:
          return "浏览器与系统凭据管理器通信失败（" + ((error && error.name) || "未知错误")
            + "），请更新浏览器或系统后重试，或换用其他浏览器。";
      }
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
      if (!window.isSecureContext) {
        showStatus("安全密钥只能在 HTTPS 页面中使用。", true);
        return;
      }

      if (!rawOptions || !pending) {
        showStatus(optionsLoading ? "正在准备绑定参数，请稍后重试…" : (optionsError || "绑定参数尚未准备好，请稍后重试。"), true);
        loadOptions();
        return;
      }

      button.disabled = true;
      showStatus("正在等待浏览器确认…", false);

      navigator.credentials.create({publicKey: prepareCreationOptions(JSON.parse(rawOptions))})
        .then(function (credential) {
          var mobile = /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent);
          var defaultName = mobile ? "手机指纹/安全密钥" : "电脑指纹/安全密钥";
          var name = window.prompt("给这个安全密钥起个名称", defaultName);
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
          if (window.console && console.warn) console.warn("[WebAuthn]", error && error.name, error && error.message);
          showStatus(webAuthnErrorMessage(error), true);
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
