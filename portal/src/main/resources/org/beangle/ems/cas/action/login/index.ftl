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
      --brand-panel-start: #354a7a;
      --brand-panel-mid: #40589a;
      --brand-panel-end: #566dbb;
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

    html {
      background: #e9effb;
    }

    body {
      margin: 0;
      min-height: 100vh;
      min-height: 100svh;
      display: grid;
      place-items: center;
      padding: 34px 20px;
      color: var(--ink);
      overflow-x: hidden;
      background: #e9effb;
      isolation: isolate;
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
      z-index: 1;
      pointer-events: none;
      background-image: radial-gradient(rgba(15, 23, 42, 0.06) 1px, transparent 1px);
      background-size: 24px 24px;
      mask-image: radial-gradient(circle at center, rgba(0, 0, 0, 0.55), transparent 75%);
    }

    .login-backdrop {
      position: fixed;
      inset: 0;
      z-index: 0;
      width: 100%;
      height: 100%;
      pointer-events: none;
    }

    .login-photo {
      position: fixed;
      inset: 0;
      z-index: 0;
      width: 100%;
      height: 100%;
      object-fit: cover;
      object-position: center;
      pointer-events: none;
      opacity: 0;
      transition: opacity 0.45s ease;
    }

    body.has-login-background {
      background-color: #0b1220;
      --brand-panel-start: rgba(31, 46, 82, 0.72);
      --brand-panel-mid: rgba(45, 65, 118, 0.62);
      --brand-panel-end: rgba(69, 91, 160, 0.62);
    }

    body.has-login-background .login-photo {
      opacity: 1;
    }

    body.has-login-background .login-backdrop {
      display: none;
    }

    body.has-login-background::before {
      background-image:
        linear-gradient(180deg, rgba(8, 15, 32, 0.22), rgba(8, 15, 32, 0.52)),
        radial-gradient(circle at 50% 42%, rgba(255, 255, 255, 0.08), transparent 68%);
      background-size: auto;
      mask-image: none;
    }

    body.has-login-background .auth-card {
      border-color: rgba(255, 255, 255, 0.56);
      background: transparent;
      backdrop-filter: none;
    }

    body.has-login-background .brand-panel {
      text-shadow: 0 1px 3px rgba(0, 0, 0, 0.45);
    }

    body.has-login-background .form-panel {
      background: rgba(255, 255, 255, 0.34);
    }

    body.has-login-background .form-kicker {
      color: #c7d2fe;
    }

    body.has-login-background .form-panel h2 {
      color: #fff;
    }

    body.has-login-background .form-subtitle {
      color: rgba(255, 255, 255, 0.78);
    }

    body.has-login-background .form-bottom {
      border-top-color: rgba(255, 255, 255, 0.18);
    }

    body.has-login-background .alt-login-label {
      color: rgba(255, 255, 255, 0.72);
    }

    body.has-login-background .alt-login-link {
      color: rgba(255, 255, 255, 0.9);
    }

    body.has-login-background .alt-login-link:hover {
      color: #fff;
    }

    body.has-login-background .alt-login-link:focus-visible {
      box-shadow: 0 0 0 3px rgba(255, 255, 255, 0.28);
    }

    body.has-login-background .card-foot {
      color: rgba(255, 255, 255, 0.72);
    }

    body.has-login-background .card-foot a {
      color: rgba(255, 255, 255, 0.92);
    }

    body.has-login-background .card-foot a:hover {
      color: #fff;
    }

    body.has-login-background .form-kicker,
    body.has-login-background .form-panel h2,
    body.has-login-background .form-subtitle,
    body.has-login-background .alt-login-label,
    body.has-login-background .alt-login-link,
    body.has-login-background .card-foot {
      text-shadow: 0 1px 2px rgba(0, 0, 0, 0.55);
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
      z-index: 2;
      width: min(100%, 1000px);
      min-height: 550px;
      display: grid;
      grid-template-columns: minmax(0, 1.06fr) minmax(380px, 0.94fr);
      overflow: hidden;
      border: 1px solid rgba(255, 255, 255, 0.72);
      border-radius: 32px;
      background: rgba(255, 255, 255, 0.92);
      box-shadow:
        0 48px 120px rgba(24, 38, 84, 0.24),
        0 16px 42px rgba(52, 75, 145, 0.15),
        0 1px 0 rgba(255, 255, 255, 0.94) inset;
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
      padding: 36px;
      overflow: hidden;
      color: #fff;
      background:
        radial-gradient(circle at 8% 12%, rgba(165, 180, 252, 0.34), transparent 28rem),
        radial-gradient(circle at 92% 84%, rgba(125, 211, 252, 0.2), transparent 26rem),
        linear-gradient(145deg, var(--brand-panel-start) 0%, var(--brand-panel-mid) 52%, var(--brand-panel-end) 100%);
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
      color: rgba(255, 255, 255, 0.74);
      font-size: 11px;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .brand-main {
      margin-top: auto;
      padding: 42px 0 8px;
    }

    .brand-kicker {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      color: rgba(224, 231, 255, 0.96);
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
      margin: 14px 0 12px;
      font-size: clamp(32px, 3.6vw, 46px);
      font-weight: 760;
      line-height: 1.08;
      letter-spacing: -0.035em;
      text-wrap: balance;
    }

    .brand-main p {
      max-width: 25em;
      margin: 0;
      color: rgba(239, 244, 255, 0.82);
      font-size: 13px;
      line-height: 1.65;
    }

    .feature-list {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin: 24px 0 0;
      padding: 0;
      list-style: none;
    }

    .feature-list li {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      padding: 7px 11px;
      color: rgba(244, 247, 255, 0.9);
      border: 1px solid rgba(255, 255, 255, 0.16);
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.09);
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
      margin-top: 32px;
      color: rgba(226, 232, 255, 0.66);
      font-size: 11px;
      letter-spacing: 0.08em;
      text-transform: uppercase;
    }

    .form-panel {
      display: flex;
      flex-direction: column;
      padding: 38px 40px 26px;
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
      margin: 8px 0 0;
      color: var(--ink);
      font-size: 29px;
      font-weight: 740;
      line-height: 1.2;
      letter-spacing: -0.03em;
    }

    .form-subtitle {
      margin: 8px 0 0;
      color: var(--muted);
      font-size: 13px;
    }

    .login-form {
      margin-top: 24px;
    }

    .form-message {
      position: fixed;
      top: 24px;
      left: 50%;
      z-index: 20;
      display: none;
      width: max-content;
      max-width: min(420px, calc(100vw - 40px));
      margin: 0;
      padding: 10px 16px;
      border: 1px solid rgba(15, 23, 42, 0.12);
      border-radius: 12px;
      background: rgba(255, 255, 255, 0.96);
      box-shadow: 0 14px 36px rgba(24, 38, 84, 0.2);
      color: #b42318;
      font-size: 13px;
      line-height: 1.4;
      text-align: center;
      pointer-events: none;
      transform: translateX(-50%);
    }

    .form-message:not(:empty) {
      display: block;
      animation: form-message-in 0.16s ease both;
    }

    @keyframes form-message-in {
      from {
        opacity: 0;
        transform: translate(-50%, -6px);
      }
      to {
        opacity: 1;
        transform: translate(-50%, 0);
      }
    }

    .field {
      margin-bottom: 14px;
    }

    .input-shell {
      display: flex;
      align-items: center;
      gap: 9px;
      height: 48px;
      padding: 0 14px;
      overflow: hidden;
      border: 1px solid var(--line);
      border-radius: 13px;
      background: #fbfcfd;
      transition: border-color 0.16s ease, background-color 0.16s ease, box-shadow 0.16s ease;
    }

    .input-shell:focus-within {
      border-color: #a5b4fc;
      background: #fff;
      box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.1);
    }

    .field-icon {
      width: 17px;
      height: 17px;
      flex: 0 0 auto;
      color: #98a2b3;
    }

    .field-input {
      flex: 1 1 auto;
      min-width: 0;
      width: 100%;
      height: 100%;
      margin: 0;
      padding: 0;
      color: var(--ink);
      border: 0;
      border-radius: inherit;
      outline: 0;
      background: transparent;
      box-shadow: none;
      font: inherit;
      font-size: 16px;
      -webkit-appearance: none;
      appearance: none;
      -webkit-tap-highlight-color: transparent;
    }

    .field-input::placeholder {
      color: #98a2b3;
    }

    .field-input:hover,
    .field-input:focus,
    .field-input:active {
      border: 0;
      outline: 0;
      background: transparent;
      box-shadow: none;
    }

    .field-input:-webkit-autofill,
    .field-input:-webkit-autofill:hover,
    .field-input:-webkit-autofill:focus {
      -webkit-text-fill-color: var(--ink);
      caret-color: var(--ink);
      -webkit-box-shadow: 0 0 0 1000px #fbfcfd inset;
      transition: background-color 9999s ease-out 0s;
    }

    .input-shell:focus-within .field-input:-webkit-autofill {
      -webkit-box-shadow: 0 0 0 1000px #fff inset;
    }

    .captcha-row {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 10px;
      align-items: center;
    }

    .captcha-image {
      width: 150px;
      height: 48px;
      padding: 2px;
      object-fit: cover;
      border: 1px solid var(--line);
      border-radius: 13px;
      background: #fff;
      cursor: pointer;
    }

    .login-btn {
      width: 100%;
      height: 48px;
      margin-top: 6px;
      color: #fff;
      border: 1px solid rgba(67, 56, 202, 0.3);
      border-radius: 13px;
      background: linear-gradient(135deg, #6366f1, #4f46e5 52%, #4338ca);
      box-shadow:
        0 14px 30px rgba(79, 70, 229, 0.24),
        0 1px 0 rgba(255, 255, 255, 0.22) inset;
      font: inherit;
      font-size: 14px;
      font-weight: 700;
      letter-spacing: 0.14em;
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

    .form-bottom {
      margin-top: auto;
      padding-top: 18px;
      border-top: 1px solid #f2f4f7;
    }

    .alt-login {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 14px;
    }

    .alt-login-label {
      flex: 0 0 auto;
      color: #98a2b3;
      font-size: 12px;
      line-height: 1;
    }

    .alt-login-list {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: flex-end;
      gap: 14px;
      margin-left: auto;
    }

    .alt-login-link {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      padding: 4px 0;
      color: #475467;
      font-size: 12px;
      line-height: 1;
      white-space: nowrap;
      transition: color 0.15s ease;
    }

    .alt-login-link svg {
      width: 14px;
      height: 14px;
      flex: 0 0 auto;
    }

    .alt-login-link:hover {
      color: var(--brand-dark);
      text-decoration: none;
    }

    .alt-login-link:focus-visible {
      outline: 0;
      border-radius: 4px;
      box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.12);
    }

    .card-foot {
      display: flex;
      align-items: center;
      justify-content: flex-end;
      gap: 16px;
      margin: 0;
      padding: 0;
      color: #98a2b3;
      font-size: 11px;
      letter-spacing: 0.02em;
    }

    .card-foot a {
      color: #667085;
      font-weight: 550;
    }

    @media (max-width: 900px) {
      body {
        place-items: start center;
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

      .alt-login {
        flex-direction: column;
        align-items: flex-start;
        gap: 8px;
      }

      .alt-login-list {
        align-items: center;
        justify-content: flex-start;
        margin-left: 0;
      }

      .card-foot {
        align-items: flex-end;
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .auth-card {
        animation: none;
      }

      .login-photo {
        transition: none;
      }
    }
  </style>
</head>
<body>
<svg class="login-backdrop" viewBox="0 0 1600 1000" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
  <defs>
    <linearGradient id="login-scene-base" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#edf3ff"/>
      <stop offset="0.48" stop-color="#dde8ff"/>
      <stop offset="1" stop-color="#f4efff"/>
    </linearGradient>
    <radialGradient id="login-scene-indigo" cx="50%" cy="50%" r="50%">
      <stop offset="0" stop-color="#6d8fff" stop-opacity="0.46"/>
      <stop offset="0.58" stop-color="#6d8fff" stop-opacity="0.12"/>
      <stop offset="1" stop-color="#6d8fff" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="login-scene-cyan" cx="50%" cy="50%" r="50%">
      <stop offset="0" stop-color="#57d1e5" stop-opacity="0.34"/>
      <stop offset="0.6" stop-color="#57d1e5" stop-opacity="0.09"/>
      <stop offset="1" stop-color="#57d1e5" stop-opacity="0"/>
    </radialGradient>
    <linearGradient id="login-scene-ribbon" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#4f6fff" stop-opacity="0.25"/>
      <stop offset="0.5" stop-color="#3fbfd8" stop-opacity="0.13"/>
      <stop offset="1" stop-color="#9d7bff" stop-opacity="0.2"/>
    </linearGradient>
    <pattern id="login-scene-grid" width="48" height="48" patternUnits="userSpaceOnUse">
      <path d="M48 0H0V48" fill="none" stroke="#ffffff" stroke-opacity="0.32"/>
    </pattern>
    <filter id="login-scene-blur" x="-20%" y="-20%" width="140%" height="140%">
      <feGaussianBlur stdDeviation="64"/>
    </filter>
  </defs>
  <rect width="1600" height="1000" fill="url(#login-scene-base)"/>
  <rect width="1600" height="1000" fill="url(#login-scene-grid)"/>
  <ellipse cx="140" cy="60" rx="920" ry="700" fill="url(#login-scene-indigo)"/>
  <ellipse cx="1490" cy="930" rx="900" ry="720" fill="url(#login-scene-cyan)"/>
  <g filter="url(#login-scene-blur)">
    <circle cx="1350" cy="120" r="250" fill="#7083ff" opacity="0.24"/>
    <circle cx="210" cy="900" r="290" fill="#51cce1" opacity="0.17"/>
  </g>
  <path d="M-240 930C80 620 380 790 690 470S1230 70 1830 230V1080H-240Z" fill="url(#login-scene-ribbon)"/>
  <path d="M-180 300C230 60 500 220 780 10S1300 -80 1760 170" fill="none" stroke="#ffffff" stroke-width="78" stroke-opacity="0.18" filter="url(#login-scene-blur)"/>
  <g fill="none" stroke="#ffffff" stroke-opacity="0.4">
    <ellipse cx="800" cy="500" rx="690" ry="390" transform="rotate(-9 800 500)"/>
    <ellipse cx="800" cy="500" rx="555" ry="300" transform="rotate(-9 800 500)"/>
    <ellipse cx="800" cy="500" rx="425" ry="218" transform="rotate(-9 800 500)"/>
  </g>
  <path d="M-20 812C310 760 520 590 770 400S1250 190 1630 80" fill="none" stroke="#ffffff" stroke-width="2" stroke-opacity="0.44"/>
  <g fill="#ffffff" opacity="0.55">
    <circle cx="230" cy="280" r="4"/>
    <circle cx="1420" cy="220" r="3"/>
    <circle cx="1320" cy="780" r="5"/>
    <circle cx="390" cy="760" r="3"/>
    <circle cx="1040" cy="930" r="4"/>
  </g>
</svg>
[#assign altService = ""]
[#if Parameters['service']??]
  [#assign altService = "&service=" + (Parameters['service']?url('UTF-8'))]
[/#if]
[#assign altSid = ""]
[#if Parameters['sid_name']??]
  [#assign altSid = "&sid_name=" + (Parameters['sid_name']?url('UTF-8'))]
[/#if]
[#assign unifiedAuthPassword = (setting.remoteLoginUrl?? && setting.passwordReadOnly)]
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

      <div class="field">
        <div class="input-shell">
          <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
            <path d="M8 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6m2-3a2 2 0 1 1-4 0 2 2 0 0 1 4 0m4 8c0 1-1 1-1 1H3s-1 0-1-1 1-4 6-4 6 3 6 4m-1-.004c-.001-.246-.154-.986-.832-1.664C11.516 10.68 10.289 10 8 10s-3.516.68-4.168 1.332c-.678.678-.83 1.418-.832 1.664z"/>
          </svg>
          <input name="username" id="username" tabindex="1" class="field-input"
                 placeholder="用户名" type="text" value="" aria-label="用户名"
                 autocomplete="username" autocapitalize="none" spellcheck="false"/>
        </div>
      </div>

      <div class="field">
        <div class="input-shell">
          <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
            <path d="M0 8a4 4 0 0 1 7.465-2H14a.5.5 0 0 1 .354.146l1.5 1.5a.5.5 0 0 1 0 .708l-1.5 1.5a.5.5 0 0 1-.708 0L13 9.207l-.646.647a.5.5 0 0 1-.708 0L11 9.207l-.646.647a.5.5 0 0 1-.708 0L9 9.207l-.646.647A.5.5 0 0 1 8 10h-.535A4 4 0 0 1 0 8m4-3a3 3 0 1 0 2.712 4.285A.5.5 0 0 1 7.163 9h.63l.853-.854a.5.5 0 0 1 .708 0l.646.647.646-.647a.5.5 0 0 1 .708 0l.646.647.646-.647a.5.5 0 0 1 .708 0l.646.647.793-.793-1-1h-6.63a.5.5 0 0 1-.451-.285A3 3 0 0 0 4 5"/>
            <path d="M4 8a1 1 0 1 1-2 0 1 1 0 0 1 2 0"/>
          </svg>
          <input name="password_text" id="password_text" tabindex="2" autocomplete="current-password"
                 class="field-input"
                 placeholder="[#if unifiedAuthPassword]统一身份认证密码[#else]密码[/#if]"
                 type="password" value="" aria-label="[#if unifiedAuthPassword]统一身份认证密码[#else]密码[/#if]"/>
          <input name="password" type="hidden"/>
        </div>
      </div>

      [#if setting.enableCaptcha]
      <div class="field">
        <div class="captcha-row">
          <div class="input-shell">
            <svg class="field-icon" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
              <path d="M12.258 3h-8.51l-.083 2.46h.479c.26-1.544.758-1.783 2.693-1.845l.424-.013v7.827c0 .663-.144.82-1.3.923v.52h4.082v-.52c-1.162-.103-1.306-.26-1.306-.923V3.602l.431.013c1.934.062 2.434.301 2.693 1.846h.479z"/>
            </svg>
            <input name="captcha_response" id="captcha_response" tabindex="3" class="field-input" type="text"
                   value="" placeholder="图片验证码" aria-label="图片验证码" autocomplete="off" onblur="validate_captcha(this.value)"/>
          </div>
          <img src="${captcha_url}?t=${current_timestamp}" id="captcha_image" class="captcha-image"
               title="点击更换" alt="图片验证码" onclick="change_captcha()"/>
        </div>
      </div>
      [/#if]

      <button type="submit" name="submitBtn" tabindex="6" class="login-btn"
              onclick="return checkLogin(this.form)">登录</button>
    </form>

    [#assign hasAltLogin = setting.enableSmsLogin || (setting.remoteLoginUrl?? && (setting.displayLoginSwitch!false))]
    <div class="form-bottom">
      [#if hasAltLogin]
      <div class="alt-login">
        <span class="alt-login-label">其他登录方式</span>
        <div class="alt-login-list">
          [#if setting.remoteLoginUrl?? && (setting.displayLoginSwitch!false)]
          <a class="alt-login-link" href="${b.base}/cas/login?remote=1${altService?html}${altSid?html}">
            <svg viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
              <path d="M8 .5 1.5 3v4.5c0 3.6 2.6 6.8 6.5 8 3.9-1.2 6.5-4.4 6.5-8V3zm3.1 5.3a.75.75 0 0 0-1.1-1.1L6.9 7.8 5.9 6.8a.75.75 0 0 0-1.1 1.1l1.6 1.6a.75.75 0 0 0 1.1 0z"/>
            </svg>
            统一身份认证
          </a>
          [/#if]
          [#if setting.enableSmsLogin]
          <a class="alt-login-link" href="${b.base}/cas/sms-login?local=1${altService?html}${altSid?html}">
            <svg viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
              <path d="M2.5 2A1.5 1.5 0 0 0 1 3.5v7A1.5 1.5 0 0 0 2.5 12H5v2.3c0 .6.7.9 1.1.5L9.2 12h4.3a1.5 1.5 0 0 0 1.5-1.5v-7A1.5 1.5 0 0 0 13.5 2zM4 5.75a.75.75 0 1 1 1.5 0 .75.75 0 0 1-1.5 0m3.25 0a.75.75 0 1 1 1.5 0 .75.75 0 0 1-1.5 0m3.25 0a.75.75 0 1 1 1.5 0 .75.75 0 0 1-1.5 0"/>
            </svg>
            短信登录
          </a>
          [/#if]
        </div>
      </div>
      [/#if]
      <footer class="card-foot">
        <a href="${b.base}/cas/safety.html" target="_blank">隐私安全</a>
      </footer>
    </div>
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

  (function () {
    var backgroundUrl = "${b.static_url('local', 'images/login_bg.png')?js_string}";
    if (!backgroundUrl) return;

    var image = document.createElement("img");
    image.className = "login-photo";
    image.alt = "";
    image.setAttribute("aria-hidden", "true");
    image.referrerPolicy = "no-referrer";
    image.onload = function () {
      document.body.classList.add("has-login-background");
    };
    image.onerror = function () {
      image.remove();
    };
    image.src = backgroundUrl;
    document.body.insertBefore(image, document.body.firstChild);
  })();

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

  function displayError(msg) {
    document.getElementById("error_msg").innerHTML = msg;
    document.getElementById("error_msg").style.color = "red";
  }

  function displayInfo(msg) {
    document.getElementById("error_msg").innerHTML = msg;
    document.getElementById("error_msg").style.color = "green";
  }

  if (window.matchMedia("(min-width: 901px)").matches) {
    document.getElementById("username").focus();
  }

  (function () {
    var settingsUrl = "${b.base}/api/platform/login/settings?format=json";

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
