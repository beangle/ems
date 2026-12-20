import { computed, ref, type Ref } from 'vue'
import {
  emsSessionCacheKey,
  readEmsSessionCache,
  removeEmsSessionCache,
  writeEmsSessionCache,
} from './sessionCache'

/**
 * 前端权限集成（通用）。
 *
 * 权限数据由 EMS 平台提供，应用按自身约定配置接口路径。OpenURP 应用无需自己实现该接口：
 * `openurp-starter-web` 的 `PermissionWS` 已经把平台数据转发到 `GET /api/{app}/permissions.json`
 * （`?channel=pc|mobile` 区分端），下同。
 *
 * 接口支持两种返回结构：
 *
 * 扁平资源数组（推荐，每项是相对 `api_base` 的路径，拼接 `api_base` 即后端调用地址；
 * 本应用形如 `/{studentId}/{ws}`）：
 *
 * ```json
 * ["/{studentId}/progresses", "/{studentId}/alternatives", "/{studentId}/course-type-changes", "/{studentId}/courses", "/{studentId}/grades", "/{studentId}/programs", "/{studentId}/exams"]
 * ```
 *
 * 或与项目 `permissions.json` 相同的路由结构：
 *
 * ```json
 * [{ "route": "/exams", "resources": ["exams", "..."] }]
 * ```
 *
 * - `route` 是前端路由（如 `/courses`、`/exams`），不在列表里的路由不显示对应菜单/入口。
 * - `resources` 是该路由下可访问的 API 资源；匹配时统一去掉 `resourcePrefix`
 *   （如 `/api/edu/learning`）前缀，因此两端都可以不带该前缀声明。
 * - 扁平数组中的每一项都是已授权的 API 资源（相对 `api_base` 的路径）。识别采用路径
 *   尾部匹配，不依赖应用特有的 URL 形状（如 learning 的 `{studentId}` 前缀）：
 *   `/{studentId}/courses` 尾部命中 `courses`，即视为路由 `/courses` 与资源 key `courses`
 *   可访问（`canRoute`/`can` 均生效），无需后端为子功能页单独下发 route。
 *
 * 容错策略：权限接口尚未部署、请求失败或返回空数组时 fail-open（不隐藏任何功能），
 * 避免权限服务抖动导致整个前端不可用；后端始终是最终访问控制方。
 * 权限结果缓存与当前会话 token 绑定；token 变化或退出登录后不会复用旧权限。
 */

export interface EmsRoutePermission {
  route: string
  resources?: string[]
}

/** 扁平资源数组中的一项：已授权的 API 资源（相对 `api_base` 的路径，如 `/{studentId}/courses`）。 */
export type EmsPermissionResource = string

export interface EmsPermissionSession {
  getToken(): string | null
  getAuthHeaders(): Record<string, string>
  requireLogin(redirectUrl?: string): void
}

export interface EmsPermissionsOptions {
  /** 权限接口路径（相对 API 根的路径，如 `/api/edu/learning/permissions.json`）。 */
  permissionsPath: string
  /**
   * API 资源前缀（如 `/api/edu/learning`）。
   * 仅作防御性清理：resources 若带完整前缀时先去掉；识别本身按路径尾部匹配，不依赖该前缀。
   */
  resourcePrefix?: string
  /** 路由别名/子路由归一到权限声明的路由。 */
  routeAliases?: Array<[string | RegExp, string]>
  /** 直接放行（mock/调试模式），默认 false。 */
  grantAll?: boolean | (() => boolean)
  /** 由应用提供：把相对路径拼成完整请求 URL（可带 token/URP_SID）。 */
  getApiUrl?: (path: string, token?: string | null) => string
  /** 判断 URL 是否跨域，跨域时不携带应用鉴权头。 */
  isCrossOriginUrl?: (url: string) => boolean
  getToken?: () => string | null
  getAuthHeaders?: () => Record<string, string>
  /** 401 时触发登录跳转。 */
  requireLogin?: (redirectUrl?: string) => void
  /** 直接复用应用认证会话；显式的 getToken/getAuthHeaders/requireLogin 优先。 */
  session?: EmsPermissionSession
  fetcher?: typeof fetch
  warn?: (message: string, error: unknown) => void
  /** 是否将权限结果缓存到当前顶层 Tab 共享的 sessionStorage；默认 true，仅在有会话 token 时生效。 */
  sessionCache?: boolean
  /** 自定义缓存键（可带前缀）；默认由 permissionsPath 生成。 */
  sessionCacheKey?: string | (() => string | null | undefined)
}

export interface EmsPermissions {
  /**
   * 当前用户是否拥有该路由（菜单、入口、路由守卫都基于它）。
   * 权限声明的 route 或任一 route 下授权的资源名（资源即路由）命中时均视为可访问。
   */
  canRoute(path: string): boolean
  /** 当前用户在该路由下是否可访问指定 API 资源（按钮、链接基于它）。 */
  can(route: string, resource: string): boolean
  /** 拉取权限数据；幂等，失败时 fail-open。 */
  initialize(): Promise<void>
  /** 供路由守卫使用：确保权限已加载完成。 */
  ensureLoaded(): Promise<void>
  /** 是否已尝试加载（成功或失败）。 */
  readonly loaded: Ref<boolean>
}

interface CachedPermissions {
  token: string
  data: unknown[]
}

/**
 * 创建前端权限服务。
 *
 * 资源匹配对两端写法都比较宽容：后端可以给完整 URL、带 `{studentId}` 占位符的路径、
 * 相对 `resourcePrefix` 的路径或资源短名，前端声明的 key 只要与最后一段或后缀一致即可。
 */
export function createEmsPermissions(options: EmsPermissionsOptions): EmsPermissions {
  const fetcher = options.fetcher ?? ((input, init) => globalThis.fetch(input, init))
  const rawPermissions = ref<EmsRoutePermission[]>([])
  const rawResourceList = ref<EmsPermissionResource[]>([])
  const loaded = ref(false)
  const failed = ref(false)
  let initPromise: Promise<void> | null = null

  const resolveSessionCacheKey = (): string | null => {
    if (options.sessionCache === false) return null
    const custom = typeof options.sessionCacheKey === 'function'
      ? options.sessionCacheKey()
      : options.sessionCacheKey
    const key = custom?.trim()
    if (key) return key

    const cacheKey = permissionsCacheKey(options.permissionsPath)
    removeEmsSessionCache(emsSessionCacheKey('permissions', options.permissionsPath))
    return cacheKey
  }

  const getSessionToken = (): string | null => {
    const token = options.getToken ? options.getToken() : (options.session?.getToken() ?? null)
    return token?.trim() ? token : null
  }

  const applyPayload = (data: unknown): void => {
    if (Array.isArray(data) && typeof data[0] === 'string') {
      rawResourceList.value = data as EmsPermissionResource[]
      rawPermissions.value = []
    } else {
      rawPermissions.value = Array.isArray(data) ? (data as EmsRoutePermission[]) : []
      rawResourceList.value = []
    }
  }

  const isGrantAll = (): boolean =>
    typeof options.grantAll === 'function' ? options.grantAll() : !!options.grantAll

  const isEmpty = computed(() => rawPermissions.value.length === 0 && rawResourceList.value.length === 0)

  /** 后端未给数据或加载失败时，前端全部放行（仅用于显示，非安全边界）。 */
  const grantAll = computed(() => isGrantAll() || failed.value || !loaded.value || isEmpty.value)

  const routeAliases: Array<[RegExp, string]> = (options.routeAliases || []).map(
    ([pattern, target]) => [typeof pattern === 'string' ? new RegExp(pattern) : pattern, target],
  )

  /** 规范化路由：去掉 query/hash、尾部斜杠，别名归一到权限路由。 */
  const routeKey = (path: string): string => {
    let clean = path.split(/[?#]/)[0].replace(/\/+$/, '') || '/'
    if (!clean.startsWith('/')) clean = `/${clean}`
    for (const [pattern, key] of routeAliases) {
      if (pattern.test(clean)) return key
    }
    return clean
  }

  /** 规范化资源：去掉来源、`resourcePrefix` 前缀、query/hash 和首尾斜杠（保留应用特有占位段，识别走尾部匹配）。 */
  const normalizeResource = (value: string): string => {
    const path = value.trim().split(/[?#]/)[0].replace(/^https?:\/\/[^/]+/i, '')
    const prefix = (options.resourcePrefix || '').trim().replace(/^\/+/, '')
    const stripped = path.replace(/^\/+/, '')
    const base = prefix && stripped.startsWith(prefix) ? stripped.slice(prefix.length) : stripped
    return base.replace(/^\/+/, '').replace(/\/+$/, '')
  }

  /** 路由结构下的 路由 → 资源集合（仅权限声明的 route）。 */
  const byRoute = computed(() => {
    const map = new Map<string, Set<string>>()
    for (const item of rawPermissions.value) {
      const route = routeKey(item.route || '')
      if (!route) continue
      const resources = new Set((item.resources || []).map(normalizeResource).filter(Boolean))
      map.set(route, resources)
    }
    return map
  })

  /** 全部已授权资源集合（两种返回结构归一后），识别按路径尾部匹配。 */
  const grantedResources = computed(() => {
    const set = new Set<string>()
    for (const item of rawPermissions.value) {
      for (const resource of item.resources || []) {
        const key = normalizeResource(resource)
        if (key) set.add(key)
      }
    }
    for (const resource of rawResourceList.value) {
      const key = normalizeResource(resource)
      if (key) set.add(key)
    }
    return set
  })

  /** 资源路径是否命中 key：相等、以 `/key` 结尾、末段相等或以 `/末段` 结尾。 */
  const matchesResource = (item: string, key: string): boolean => {
    if (item === key || item.endsWith(`/${key}`)) return true
    const lastSegment = key.split('/').pop() as string
    return item === lastSegment || item.endsWith(`/${lastSegment}`)
  }

  const canRoute = (path: string): boolean => {
    if (grantAll.value) return true
    const key = routeKey(path)
    if (byRoute.value.has(key)) return true
    const routePath = key.replace(/^\/+/, '')
    for (const item of grantedResources.value) {
      if (item === routePath || item.endsWith(`/${routePath}`)) return true
    }
    return false
  }

  const can = (route: string, resource: string): boolean => {
    if (grantAll.value) return true
    const key = normalizeResource(resource)
    if (!key) return false
    // 扁平资源数组：资源为全局授权，按路径尾部识别（如 /exams 页面的缓考按钮依赖 exam-defers 资源）。
    if (rawResourceList.value.length > 0) {
      for (const item of grantedResources.value) {
        if (matchesResource(item, key)) return true
      }
    }
    const resources = byRoute.value.get(routeKey(route))
    if (!resources) return false
    for (const item of resources) {
      if (matchesResource(item, key)) return true
    }
    return false
  }

  const doInitialize = async (): Promise<void> => {
    if (isGrantAll()) {
      loaded.value = true
      return
    }

    const token = getSessionToken()
    const cacheKey = resolveSessionCacheKey()
    const usableCacheKey = token ? cacheKey : null
    if (cacheKey && !token) removeEmsSessionCache(cacheKey)

    const cached = usableCacheKey ? readEmsSessionCache<CachedPermissions>(usableCacheKey, isCachedPermissions) : null
    if (cached && cached.token === token) {
      applyPayload(cached.data)
      loaded.value = true
      return
    }
    if (cached && usableCacheKey) removeEmsSessionCache(usableCacheKey)

    try {
      const url = options.getApiUrl
        ? options.getApiUrl(options.permissionsPath, token)
        : options.permissionsPath
      const headers = options.isCrossOriginUrl?.(url)
        ? { Accept: 'application/json' }
        : (options.getAuthHeaders?.() ?? options.session?.getAuthHeaders() ?? {})
      const response = await fetcher(url, {
        method: 'GET',
        credentials: 'include',
        headers,
        cache: 'no-store',
      })
      if (response.status === 401) {
        if (options.requireLogin) options.requireLogin()
        else options.session?.requireLogin()
      }
      if (!response.ok) throw new Error(`permissions (${response.status})`)
      const data = (await response.json()) as unknown
      applyPayload(data)
      if (usableCacheKey && token && Array.isArray(data)) {
        writeEmsSessionCache<CachedPermissions>(usableCacheKey, { token, data })
      }
    } catch (error) {
      ;(options.warn ?? ((message, e) => console.warn(message, e)))(
        '[permissions] 权限接口加载失败，前台暂不隐藏功能',
        error,
      )
      failed.value = true
    } finally {
      loaded.value = true
    }
  }

  const initialize = (): Promise<void> => {
    if (loaded.value) return Promise.resolve()
    if (!initPromise) {
      initPromise = doInitialize().finally(() => {
        initPromise = null
      })
    }
    return initPromise
  }

  const ensureLoaded = async (): Promise<void> => {
    if (!loaded.value) await initialize()
  }

  return { canRoute, can, initialize, ensureLoaded, loaded }
}

function isCachedPermissions(value: unknown): value is CachedPermissions {
  return typeof value === 'object'
    && value !== null
    && !Array.isArray(value)
    && typeof (value as { token?: unknown }).token === 'string'
    && Array.isArray((value as { data?: unknown }).data)
}

function permissionsCacheKey(path: string): string {
  const baseUrl = typeof window === 'undefined' ? 'http://localhost' : window.location.origin
  const url = new URL(path, baseUrl)
  const segments = url.pathname.replace(/\.json$/i, '').split('/').filter(Boolean)
  const apiIndex = segments.indexOf('api')
  const scope = apiIndex >= 0 ? segments.slice(apiIndex + 1) : segments
  if (scope.at(-1) === 'permissions') scope.pop()

  const channel = url.searchParams.get('channel')?.trim()
  return emsSessionCacheKey('permissions', scope.join('.'), channel)
}
