import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createEmsPermissions } from '../src/api/permissions'
import { emsSessionCacheKey } from '../src/api/sessionCache'

const F = (body: unknown) =>
  vi.fn(async () => new Response(JSON.stringify(body), { status: 200, headers: { 'Content-Type': 'application/json' } }))

describe('createEmsPermissions', () => {
  beforeEach(() => sessionStorage.clear())

  it('扁平资源数组：/{studentId}/{ws} 按路径尾部识别路由与资源', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      fetcher: F([
        '/{studentId}/course-type-changes',
        '/{studentId}/courses',
        '/{studentId}/exams',
        '/{studentId}/exam-defers',
      ]),
    })
    await permissions.initialize()

    expect(permissions.canRoute('/courses')).toBe(true)
    expect(permissions.canRoute('/course-type-changes')).toBe(true)
    expect(permissions.canRoute('/exams')).toBe(true)
    expect(permissions.canRoute('/transcripts')).toBe(false)
    // 资源为全局授权：/exams 页面上的缓考按钮依赖独立资源 exam-defers
    expect(permissions.can('/exams', 'exam-defers')).toBe(true)
    expect(permissions.can('/exams', 'exams')).toBe(true)
    expect(permissions.can('/courses', 'courses')).toBe(true)
  })

  it('路由结构：can 按 route 资源集合判定，resources 同名可推导路由', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      fetcher: F([
        { route: '/programs', resources: ['/course-type-changes', '/programs', '/alternatives'] },
        { route: '/exams', resources: ['exams'] },
      ]),
    })
    await permissions.initialize()

    expect(permissions.canRoute('/programs')).toBe(true)
    expect(permissions.canRoute('/alternatives')).toBe(true)
    expect(permissions.canRoute('/course-type-changes')).toBe(true)
    expect(permissions.can('/programs', 'alternatives')).toBe(true)
    expect(permissions.can('/exams', 'exams')).toBe(true)
    expect(permissions.can('/exams', 'alternatives')).toBe(false)
  })

  it('resourcePrefix 作为防御性清理：带完整前缀的资源仍可匹配', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      resourcePrefix: '/api/edu/learning',
      getApiUrl: (path) => path,
      fetcher: F(['/api/edu/learning/{studentId}/courses']),
    })
    await permissions.initialize()
    expect(permissions.canRoute('/courses')).toBe(true)
  })

  it('routeAliases 把子路由归一到权限路由', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      routeAliases: [[/^\/clazz\//, '/courses']],
      getApiUrl: (path) => path,
      fetcher: F(['/{studentId}/courses']),
    })
    await permissions.initialize()
    expect(permissions.canRoute('/clazz/593811')).toBe(true)
  })

  it('grantAll（mock/调试）直接放行', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      grantAll: true,
      getApiUrl: (path) => path,
    })
    await permissions.initialize()
    expect(permissions.canRoute('/anything')).toBe(true)
    expect(permissions.can('/anything', 'whatever')).toBe(true)
  })

  it('请求失败时 fail-open，不隐藏功能', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      fetcher: vi.fn(async () => new Response('', { status: 500 })),
    })
    await permissions.initialize()
    expect(permissions.canRoute('/courses')).toBe(true)
    expect(permissions.can('/exams', 'exams')).toBe(true)
  })

  it('权限为空数组时 fail-open，不隐藏功能', async () => {
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      fetcher: F([]),
    })
    await permissions.initialize()
    expect(permissions.canRoute('/courses')).toBe(true)
    expect(permissions.can('/exams', 'exams')).toBe(true)
  })

  it('缓存空权限数组时仍 fail-open，且不重复请求', async () => {
    const firstFetcher = F([])
    const first = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-1',
      fetcher: firstFetcher,
    })
    await first.initialize()

    const secondFetcher = F(['/{studentId}/courses'])
    const second = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-1',
      fetcher: secondFetcher,
    })
    await second.initialize()

    expect(secondFetcher).not.toHaveBeenCalled()
    expect(second.canRoute('/courses')).toBe(true)
    expect(second.can('/exams', 'exams')).toBe(true)
  })

  it('401 时触发 requireLogin', async () => {
    const requireLogin = vi.fn()
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      requireLogin,
      fetcher: vi.fn(async () => new Response('', { status: 401 })),
    })
    await permissions.initialize()
    expect(requireLogin).toHaveBeenCalled()
    expect(permissions.canRoute('/courses')).toBe(true) // fail-open
  })

  it('session 直接提供 token、认证头与 401 跳登录', async () => {
    const requireLogin = vi.fn()
    const session = {
      getToken: () => 'tok-1',
      getAuthHeaders: () => ({ Authorization: 'Bearer tok-1' }),
      requireLogin,
    }
    const getApiUrl = vi.fn((path: string, token?: string | null) => `${path}?sid=${token ?? ''}`)
    const fetcher = vi.fn(async () => new Response('', { status: 401 }))
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl,
      session,
      fetcher,
    })

    await permissions.initialize()

    expect(getApiUrl).toHaveBeenCalledWith('/permissions.json', 'tok-1')
    expect((fetcher.mock.calls[0][1] as RequestInit).headers).toMatchObject({
      Authorization: 'Bearer tok-1',
    })
    expect(requireLogin).toHaveBeenCalled()
  })

  it('ensureLoaded 幂等，只加载一次', async () => {
    const fetcher = F(['/{studentId}/courses'])
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      fetcher,
    })
    await permissions.ensureLoaded()
    await permissions.ensureLoaded()
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('同一应用的两个实例共享 sessionStorage，第二个实例不再请求权限 JSON', async () => {
    const fetcher = F(['/{studentId}/courses'])
    const first = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-1',
      fetcher,
    })
    const second = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-1',
      fetcher,
    })

    await first.ensureLoaded()
    await second.ensureLoaded()

    expect(fetcher).toHaveBeenCalledTimes(1)
    expect(second.canRoute('/courses')).toBe(true)
    expect(sessionStorage.getItem('beangle.ems.session.permissions')).not.toBeNull()
  })

  it('token 变化时不复用旧账号的权限缓存', async () => {
    const firstFetcher = F(['/{studentId}/courses'])
    const first = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-a',
      fetcher: firstFetcher,
    })
    await first.initialize()
    expect(first.canRoute('/courses')).toBe(true)

    const secondFetcher = F(['/{studentId}/exams'])
    const second = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-b',
      fetcher: secondFetcher,
    })
    await second.initialize()

    expect(secondFetcher).toHaveBeenCalledTimes(1)
    expect(second.canRoute('/exams')).toBe(true)
    expect(second.canRoute('/courses')).toBe(false)
  })

  it('无会话 token 时不读写权限缓存', async () => {
    const fetcher = F(['/{studentId}/courses'])
    const options = {
      permissionsPath: '/permissions.json',
      getApiUrl: (path: string) => path,
      fetcher,
    }

    await createEmsPermissions(options).initialize()
    await createEmsPermissions(options).initialize()

    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(sessionStorage.length).toBe(0)
  })

  it('旧版裸数组权限缓存会被丢弃并重新请求', async () => {
    sessionStorage.setItem(
      'beangle.ems.session.permissions',
      JSON.stringify(['/public/course-stats']),
    )
    const fetcher = F(['/{studentId}/courses'])
    const permissions = createEmsPermissions({
      permissionsPath: '/permissions.json',
      getApiUrl: (path) => path,
      getToken: () => 'token-1',
      fetcher,
    })

    await permissions.initialize()

    expect(fetcher).toHaveBeenCalledTimes(1)
    expect(permissions.canRoute('/courses')).toBe(true)
    expect(permissions.canRoute('/public/course-stat')).toBe(false)
  })

  it('权限缓存键使用可读的应用路径，并区分 channel', async () => {
    const fetcher = F(['/{studentId}/courses'])
    const path = '/api/edu/learning/permissions.json?channel=pc'
    const permissions = createEmsPermissions({
      permissionsPath: path,
      getApiUrl: (permissionPath) => permissionPath,
      getToken: () => 'token-1',
      fetcher,
    })

    await permissions.ensureLoaded()

    expect(sessionStorage.getItem('beangle.ems.session.permissions.edu.learning.pc')).not.toBeNull()
    expect(sessionStorage.getItem(emsSessionCacheKey('permissions', path))).toBeNull()
  })

  it('可关闭权限 sessionStorage 缓存', async () => {
    const fetcher = F(['/{studentId}/courses'])
    const options = {
      permissionsPath: '/permissions.json',
      getApiUrl: (path: string) => path,
      fetcher,
      sessionCache: false,
    }

    await createEmsPermissions(options).ensureLoaded()
    await createEmsPermissions(options).ensureLoaded()

    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(sessionStorage.length).toBe(0)
  })
})
