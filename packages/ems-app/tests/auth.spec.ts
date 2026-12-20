import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createEmsAuth, type EmsCurrentUser } from '../src/api/auth'
import { emsSessionCacheKey } from '../src/api/sessionCache'

/** CAS 会话接口固定返回 401（未登录）。 */
const unauthorizedFetcher = vi.fn(async () => new Response('{}', { status: 401 }))
const loginCacheKey = emsSessionCacheKey('login')

function createAuth(options: { requireLoginOnInit?: boolean; fetcher?: typeof fetch } = {}) {
  return createEmsAuth<EmsCurrentUser>({
    appBasePath: '/std/spa/m/',
    casAuthLoginUrl: '/cas/auth/login.json',
    casLoginUrl: '/cas/login',
    casLogoutUrl: '/cas/logout',
    fetcher: options.fetcher ?? unauthorizedFetcher,
    requireLoginOnInit: options.requireLoginOnInit,
  })
}

describe('createEmsAuth 初始化', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    vi.clearAllMocks()
    vi.restoreAllMocks()
    window.history.replaceState(null, '', '/')
  })

  it('默认未登录时跳转登录页', async () => {
    const auth = createAuth()
    const requireLogin = vi.spyOn(auth.sessionService, 'requireLogin').mockImplementation(() => {})

    expect(await auth.initializeAuth()).toBeNull()
    expect(requireLogin).toHaveBeenCalled()
    expect(auth.authReady.value).toBe(true)
  })

  it('requireLoginOnInit=false 时只清空会话、不跳转', async () => {
    localStorage.setItem('beangle.ems.auth_token', 'stale-token')
    localStorage.setItem('beangle.ems.user_info', JSON.stringify({ name: '过期用户', code: 'xh0001' }))

    const auth = createAuth({ requireLoginOnInit: false })
    const requireLogin = vi.spyOn(auth.sessionService, 'requireLogin').mockImplementation(() => {})

    expect(await auth.initializeAuth()).toBeNull()
    expect(requireLogin).not.toHaveBeenCalled()
    expect(auth.sessionService.getToken()).toBeNull()
    expect(auth.currentUser.value).toBeNull()
  })

  it('成功认证写入 sessionStorage，后续实例直接复用且不再请求 CAS', async () => {
    const user = { name: '张三', code: '2024001' }
    const fetcher = vi.fn(async () => new Response(JSON.stringify({
      authenticated: true,
      user,
      token: 'token-1',
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }))

    expect(await createAuth({ fetcher }).initializeAuth()).toEqual(user)
    expect(JSON.parse(sessionStorage.getItem(loginCacheKey) as string)).toEqual({ token: 'token-1', user })

    expect(await createAuth({ fetcher }).initializeAuth()).toEqual(user)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('401 清理认证 sessionStorage 与本地登录态', async () => {
    localStorage.setItem('beangle.ems.auth_token', 'stale-token')
    localStorage.setItem('beangle.ems.user_info', JSON.stringify({ name: '过期用户', code: 'xh0001' }))
    sessionStorage.setItem(loginCacheKey, JSON.stringify({
      token: 'stale-token',
      user: { name: '过期用户', code: 'xh0001' },
    }))

    const auth = createAuth({
      requireLoginOnInit: false,
      fetcher: vi.fn(async () => new Response('{}', { status: 401 })),
    })
    expect(await auth.sessionService.fetchCasUser({}, { requireLogin: false })).toBeNull()
    expect(auth.sessionService.getToken()).toBeNull()
    expect(sessionStorage.getItem(loginCacheKey)).toBeNull()
  })

  it('token 与缓存不一致时不使用旧登录结果', async () => {
    const localUser = { name: '本地用户', code: '2024002' }
    localStorage.setItem('beangle.ems.auth_token', 'new-token')
    localStorage.setItem('beangle.ems.user_info', JSON.stringify(localUser))
    sessionStorage.setItem(loginCacheKey, JSON.stringify({
      token: 'old-token',
      user: { name: '旧用户', code: '2024000' },
    }))

    const fetcher = vi.fn(async () => new Response('', { status: 500 }))
    const auth = createAuth({ fetcher, requireLoginOnInit: false })

    expect(await auth.initializeAuth()).toEqual(localUser)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('clearAuth 清理 EMS 会话缓存，但保留其他 sessionStorage 数据', () => {
    sessionStorage.setItem(loginCacheKey, JSON.stringify({
      token: 'token-1',
      user: { name: '张三', code: '2024001' },
    }))
    sessionStorage.setItem(
      emsSessionCacheKey('permissions', 'qos.evaluation'),
      JSON.stringify(['/public/course-stats']),
    )
    sessionStorage.setItem(emsSessionCacheKey('configs'), '{"app_name":"demo"}')
    sessionStorage.setItem('other', 'value')

    createAuth().sessionService.clearAuth()
    expect(sessionStorage.getItem(loginCacheKey)).toBeNull()
    expect(sessionStorage.getItem(emsSessionCacheKey('permissions', 'qos.evaluation'))).toBeNull()
    expect(sessionStorage.getItem(emsSessionCacheKey('configs'))).toBeNull()
    expect(sessionStorage.getItem('other')).toBe('value')
  })

  it('URP_SID 登录成功后只清理认证参数，保留业务查询串', async () => {
    window.history.replaceState(
      null,
      '',
      '/qos/evaluation/admin/course-stat/info?id=23547&URP_SID=sid-1&micro=1',
    )
    const user = { name: '张三', code: '2024001' }
    const fetcher = vi.fn(async () => new Response(JSON.stringify({
      authenticated: true,
      user,
      token: 'token-1',
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }))
    const auth = createEmsAuth<EmsCurrentUser>({
      appBasePath: '/qos/evaluation/',
      casAuthLoginUrl: '/cas/auth/login.json',
      casLoginUrl: '/cas/login',
      casLogoutUrl: '/cas/logout',
      fetcher,
    })

    expect(await auth.initializeAuth()).toEqual(user)
    expect(window.location.pathname).toBe('/qos/evaluation/admin/course-stat/info')
    expect(window.location.search).toBe('?id=23547&micro=1')
  })
})
