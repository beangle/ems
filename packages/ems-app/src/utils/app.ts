import type { App as VueApp } from 'vue'
import type { Router } from 'vue-router'
import { EMS_URL_PARAMS } from '../contract'
import { readContextProfileIdFromUrl } from './contextProfile'
import type { WujieAppLifecycles } from './microApp'

export interface EmsAppOptions {
  /** 加载运行时配置（EMS/CAS 地址等）。 */
  loadRuntimeConfig?: () => Promise<void>
  /** 初始化登录态；未登录并正在跳转时返回 null。 */
  initializeAuth?: () => Promise<unknown | null>
  /** 未登录且未跳转时仍挂载应用（移动端匿名浏览）；默认 false。 */
  allowAnonymous?: boolean
  /** 当前地址无条件跳过认证预检（如扫码登录页）；默认 false。 */
  skipAuthLocation?: () => boolean
  /** 判断当前浏览器地址是否命中独立内容页（按路由表 meta）。 */
  isContentOnlyLocation?: () => boolean
  /** 在认证完成、地址栏清理后创建真实 Router。 */
  createRouter: () => Router
  createApp: () => VueApp<Element>
  configureApp?: (app: VueApp<Element>) => void | Promise<void>
  initializeContext?: (contextProfileId: string | null) => Promise<void>
  initializePermissions?: () => Promise<void>
  bindPortalUi?: () => (() => void) | void
  mountTarget?: string
}

/** 统一访客应用启动流程：配置 → 认证 → Router → 上下文/权限 → 挂载。 */
export function createEmsApp(options: EmsAppOptions): WujieAppLifecycles {
  let app: VueApp<Element> | null = null
  let unbindPortalUi: (() => void) | null = null

  async function mount(): Promise<void> {
    if (app) return

    const contentOnlyLocation = options.isContentOnlyLocation?.() ?? false
    const contextProfileId = readContextProfileIdFromUrl()
    await options.loadRuntimeConfig?.()
    if (
      !options.skipAuthLocation?.()
      && (!contentOnlyLocation || hasEmsAuthHandoff())
      && options.initializeAuth
    ) {
      if ((await options.initializeAuth()) === null && !options.allowAnonymous) return
    }

    const router = options.createRouter()
    const instance = options.createApp()
    await options.configureApp?.(instance)
    instance.use(router)
    await router.isReady()

    const contentOnly = router.currentRoute.value.meta.contentOnly === true && contentOnlyLocation
    if (!contentOnly) {
      const tasks: Promise<void>[] = []
      if (options.initializeContext) tasks.push(options.initializeContext(contextProfileId))
      if (options.initializePermissions) tasks.push(options.initializePermissions())
      await Promise.all(tasks)
    }

    const unbind = options.bindPortalUi?.()
    unbindPortalUi = typeof unbind === 'function' ? unbind : null
    app = instance
    instance.mount(options.mountTarget ?? '#app')
  }

  function unmount(): void {
    unbindPortalUi?.()
    unbindPortalUi = null
    app?.unmount()
    app = null
  }

  return { mount, unmount }
}

function hasEmsAuthHandoff(): boolean {
  if (typeof window === 'undefined') return false
  const params = new URLSearchParams(window.location.search)
  return [
    EMS_URL_PARAMS.sid,
    EMS_URL_PARAMS.token,
    EMS_URL_PARAMS.userName,
    EMS_URL_PARAMS.userCode,
  ].some((name) => params.has(name))
}
