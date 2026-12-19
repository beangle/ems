import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import type { App as VueApp } from 'vue'
import type { RouteLocationNormalized, Router } from 'vue-router'
import {
  createEmsMobileApp,
  createEmsMobileAuth,
  createEmsMobilePermissions,
  installEmsMobilePermissionGuard,
  useEmsAccess,
} from '../src/mobile'
import type { EmsAuth, EmsCurrentUser } from '../src/api/auth'
import type { EmsPermissions } from '../src/api/permissions'

const unauthorizedFetcher = vi.fn(async () => new Response('{}', { status: 401 }))

describe('createEmsMobileAuth', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    vi.clearAllMocks()
  })

  it('未登录初始化时清空本地会话但不跳转 CAS', async () => {
    localStorage.setItem('beangle.ems.auth_token', 'stale-token')
    const auth = createEmsMobileAuth({
      appBasePath: '/m/example/',
      casAuthLoginUrl: '/cas/auth/login.json',
      casLoginUrl: '/cas/login',
      casLogoutUrl: '/cas/logout',
      fetcher: unauthorizedFetcher,
    })
    const requireLogin = vi.spyOn(auth.sessionService, 'requireLogin').mockImplementation(() => {})

    expect(await auth.initializeAuth()).toBeNull()
    expect(requireLogin).not.toHaveBeenCalled()
    expect(auth.sessionService.getToken()).toBeNull()
  })
})

describe('createEmsMobilePermissions', () => {
  beforeEach(() => sessionStorage.clear())

  it('自动补 channel=mobile 并按资源匹配路由', async () => {
    const fetcher = vi.fn(async () =>
      new Response(JSON.stringify(['/{projectId}/clazz']), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    const permissions = createEmsMobilePermissions({
      permissionsPath: '/api/edu/teaching/permissions.json',
      resourcePrefix: '/api/edu/teaching',
      routeAliases: [[/^\/teacher\/courses\/?$/, '/clazz']],
      getApiUrl: (path) => path,
      fetcher,
    })

    await permissions.initialize()

    expect(fetcher.mock.calls[0][0]).toBe('/api/edu/teaching/permissions.json?channel=mobile')
    expect(permissions.canRoute('/teacher/courses')).toBe(true)
    expect(permissions.canRoute('/teacher/evaluations')).toBe(false)
  })

  it('默认不缓存权限结果，重复创建实例会重新请求', async () => {
    const fetcher = vi.fn(async () =>
      new Response(JSON.stringify(['/{projectId}/clazz']), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    const options = {
      permissionsPath: '/api/edu/teaching/permissions.json',
      getApiUrl: (path: string) => path,
      fetcher,
    }

    await createEmsMobilePermissions(options).initialize()
    await createEmsMobilePermissions(options).initialize()

    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(sessionStorage.length).toBe(0)
  })

  it('保留已有查询参数，已显式指定 channel 时不覆盖', async () => {
    const fetcher = vi.fn(async () =>
      new Response(JSON.stringify(['/{projectId}/clazz']), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )

    await createEmsMobilePermissions({
      permissionsPath: '/api/edu/teaching/permissions.json?foo=1',
      getApiUrl: (path) => path,
      fetcher,
    }).initialize()
    await createEmsMobilePermissions({
      permissionsPath: '/api/edu/teaching/permissions.json?channel=pc',
      getApiUrl: (path) => path,
      fetcher,
    }).initialize()

    expect(fetcher.mock.calls[0][0]).toBe('/api/edu/teaching/permissions.json?foo=1&channel=mobile')
    expect(fetcher.mock.calls[1][0]).toBe('/api/edu/teaching/permissions.json?channel=pc')
  })
})

describe('createEmsMobileApp', () => {
  function fakeApp() {
    return { use: vi.fn(), mount: vi.fn(), unmount: vi.fn() }
  }

  function fakeRouter() {
    return {
      currentRoute: { value: { meta: {} } },
      isReady: vi.fn(async () => {}),
    }
  }

  it('默认允许匿名挂载，未登录时不加载权限', async () => {
    const app = fakeApp()
    const auth = {
      authReady: ref(false),
      currentUser: ref<EmsCurrentUser | null>(null),
      initializeAuth: vi.fn(async () => null),
    } as unknown as EmsAuth
    const permissions = {
      loaded: ref(false),
      initialize: vi.fn(async () => {}),
    } as unknown as EmsPermissions

    const lifecycle = createEmsMobileApp({
      auth,
      permissions,
      createRouter: () => fakeRouter() as unknown as Router,
      createApp: () => app as unknown as VueApp<Element>,
    })
    await lifecycle.mount()

    expect(auth.initializeAuth).toHaveBeenCalledTimes(1)
    expect(permissions.initialize).not.toHaveBeenCalled()
    expect(app.mount).toHaveBeenCalledWith('#app')
  })

  it('已登录时在挂载前加载权限', async () => {
    const app = fakeApp()
    const order: string[] = []
    const auth = {
      currentUser: ref<EmsCurrentUser | null>({ name: '老师', code: 't1' }),
      initializeAuth: vi.fn(async () => ({ name: '老师', code: 't1' })),
    } as unknown as EmsAuth
    const permissions = {
      loaded: ref(false),
      initialize: vi.fn(async () => {
        order.push('permissions')
      }),
    } as unknown as EmsPermissions

    const lifecycle = createEmsMobileApp({
      auth,
      permissions,
      loadRuntimeConfig: async () => {
        order.push('config')
      },
      createRouter: () => {
        order.push('router')
        return fakeRouter() as unknown as Router
      },
      createApp: () => {
        order.push('app')
        return app as unknown as VueApp<Element>
      },
    })
    await lifecycle.mount()

    expect(permissions.initialize).toHaveBeenCalledTimes(1)
    expect(order).toEqual(['config', 'router', 'app', 'permissions'])
  })
})

describe('installEmsMobilePermissionGuard', () => {
  function route(path: string): RouteLocationNormalized {
    return { path, meta: {} } as unknown as RouteLocationNormalized
  }

  it('未登录跳过权限加载，登录后按权限拦截', async () => {
    let registered: ((to: RouteLocationNormalized) => Promise<unknown>) | undefined
    const router = {
      beforeEach: vi.fn((handler) => {
        registered = handler
        return () => {}
      }),
    } as unknown as Router
    const currentUser = ref<EmsCurrentUser | null>(null)
    const ensureLoaded = vi.fn(async () => {})
    const canRoute = vi.fn(() => false)

    installEmsMobilePermissionGuard(router, {
      auth: { currentUser },
      permissions: { ensureLoaded, canRoute },
      homePaths: ['/'],
      fallbackPath: '/',
      replaceFallback: true,
    })
    const guard = registered as (to: RouteLocationNormalized) => Promise<unknown>

    expect(await guard(route('/teacher/evaluations'))).toBe(true)
    expect(ensureLoaded).not.toHaveBeenCalled()

    currentUser.value = { name: '老师', code: 't1' }
    expect(await guard(route('/teacher/evaluations'))).toEqual({ path: '/', replace: true })
    expect(ensureLoaded).toHaveBeenCalledTimes(1)
  })
})

describe('useEmsAccess', () => {
  it('登录且权限加载完成前隐藏入口，完成后按 canRoute 过滤', () => {
    const authReady = ref(false)
    const currentUser = ref<EmsCurrentUser | null>(null)
    const loaded = ref(false)
    const permissions = {
      loaded,
      canRoute: vi.fn((path: string) => path === '/teacher/courses'),
      can: vi.fn((_route: string, resource: string) => resource === 'clazz'),
    } as unknown as EmsPermissions
    const entries = [
      { path: '/teacher/courses', title: '课程安排' },
      { path: '/teacher/evaluations', title: '教学评价' },
    ]

    const access = useEmsAccess({ auth: { authReady, currentUser }, permissions })
    expect(access.ready.value).toBe(false)
    expect(access.canRoute('/teacher/courses')).toBe(false)
    expect(access.filterMenus(entries)).toEqual([])

    authReady.value = true
    currentUser.value = { name: '老师', code: 't1' }
    loaded.value = true

    expect(access.ready.value).toBe(true)
    expect(access.canRoute('/teacher/courses')).toBe(true)
    expect(access.canRoute('/teacher/evaluations')).toBe(false)
    expect(access.can('/teacher/courses', 'clazz')).toBe(true)
    expect(access.filterMenus(entries)).toEqual([{ path: '/teacher/courses', title: '课程安排' }])
  })
})
