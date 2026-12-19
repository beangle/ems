import {
  createMemoryHistory,
  createRouter,
  type RouteLocationNormalized,
  type RouteLocationResolved,
  type RouteRecordNormalized,
  type RouteRecordRaw,
  type Router,
} from 'vue-router'
import { normalizeEmsRoutePath } from './routePath'

export type EmsPermissionGuardResult = true | { path: string; replace?: boolean }

export interface EmsPermissionGuardContext {
  to: RouteLocationNormalized
  canRoute: (path: string) => boolean
}

export interface EmsPermissionGuardOptions {
  /** 确保权限数据已加载完成。 */
  ensurePermissions: () => Promise<void>
  /** 当前用户是否拥有指定路由。 */
  canRoute: (path: string) => boolean
  /** 始终可访问的首页/工作台路径，默认 `['/']`。 */
  homePaths?: readonly string[]
  /** 未授权时按顺序尝试的候选页，选择首个有权限且不等于当前路径的页面。 */
  fallbackPaths?: readonly string[]
  /** 无候选命中时的最终落地页；默认为 `homePaths` 的第一项。 */
  fallbackPath?: string
  /** 回退跳转时是否替换当前历史记录，默认 false。 */
  replaceFallback?: boolean
  /** 额外跳过权限判断的路由条件；`meta.contentOnly` 始终跳过。 */
  skip?: (to: RouteLocationNormalized) => boolean
  /** 自定义回退策略，优先于 `fallbackPaths`；返回 undefined 时继续走默认逻辑。 */
  resolveFallback?: (context: EmsPermissionGuardContext) => string | undefined
  /** 未授权并决定回退时触发，可用于提示或告警。 */
  onDenied?: (context: EmsPermissionGuardContext & { targetPath: string }) => void
}

export type EmsPermissionGuard = (to: RouteLocationNormalized) => Promise<EmsPermissionGuardResult>

/** 创建可单测的权限路由守卫核心。 */
export function createEmsPermissionGuard(options: EmsPermissionGuardOptions): EmsPermissionGuard {
  const homePaths = new Set((options.homePaths ?? ['/']).map(normalizeEmsRoutePath))
  const defaultFallback = normalizeEmsRoutePath(options.fallbackPath ?? [...homePaths][0] ?? '/')

  return async (to) => {
    if (to.meta.contentOnly === true || options.skip?.(to)) return true
    await options.ensurePermissions()

    const current = normalizeEmsRoutePath(to.path)
    if (homePaths.has(current) || options.canRoute(to.path)) return true

    const context: EmsPermissionGuardContext = { to, canRoute: options.canRoute }
    const redirect = (targetPath: string): EmsPermissionGuardResult => {
      if (normalizeEmsRoutePath(targetPath) === current) return true
      options.onDenied?.({ ...context, targetPath })
      return options.replaceFallback ? { path: targetPath, replace: true } : { path: targetPath }
    }

    const custom = options.resolveFallback?.(context)
    if (custom && normalizeEmsRoutePath(custom) !== current) return redirect(custom)

    for (const candidate of options.fallbackPaths ?? []) {
      if (normalizeEmsRoutePath(candidate) === current) continue
      if (options.canRoute(candidate)) return redirect(candidate)
    }

    if (defaultFallback === current) return true
    return redirect(defaultFallback)
  }
}

/** 将通用权限守卫安装到 Vue Router，并返回卸载函数。 */
export function installEmsPermissionGuard(
  router: Router,
  options: EmsPermissionGuardOptions,
): () => void {
  return router.beforeEach(createEmsPermissionGuard(options))
}

export interface EmsLocationResolver {
  /** 解析当前浏览器地址对应的路由。 */
  resolveCurrent(): RouteLocationResolved
  /** 当前地址是否命中 `meta.contentOnly` 页面。 */
  isContentOnlyLocation(): boolean
  /** 当前地址匹配的路由记录中是否存在满足条件的记录。 */
  matches(predicate: (record: RouteRecordNormalized) => boolean): boolean
}

/** 根据路由表和应用部署前缀解析当前地址，供 contentOnly 等启动判断复用。 */
export function createEmsLocationResolver(
  routes: readonly RouteRecordRaw[],
  appBasePath = '',
): EmsLocationResolver {
  const routeResolver = createRouter({
    history: createMemoryHistory(),
    routes: [...routes],
  })
  const base = normalizeEmsRoutePath(appBasePath)
  const basePath = base === '/' ? '' : base

  const resolveCurrent = (): RouteLocationResolved => {
    let path = typeof window === 'undefined' ? '/' : window.location.pathname
    if (basePath && (path === basePath || path.startsWith(`${basePath}/`))) {
      path = path.slice(basePath.length) || '/'
    }
    const search = typeof window === 'undefined' ? '' : window.location.search
    return routeResolver.resolve(`${path}${search}`)
  }

  return {
    resolveCurrent,
    isContentOnlyLocation: () => resolveCurrent().meta.contentOnly === true,
    matches: (predicate) => resolveCurrent().matched.some(predicate),
  }
}
