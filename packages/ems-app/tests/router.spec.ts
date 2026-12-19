import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { RouteLocationNormalized, RouteRecordRaw, Router } from 'vue-router'
import {
  createEmsLocationResolver,
  createEmsPermissionGuard,
  installEmsPermissionGuard,
} from '../src/utils/router'

function to(path: string, meta: Record<string, unknown> = {}): RouteLocationNormalized {
  return { path, meta } as unknown as RouteLocationNormalized
}

describe('createEmsPermissionGuard', () => {
  it('等权限加载完成后放行首页和已授权路由', async () => {
    let loaded = false
    const ensurePermissions = vi.fn(async () => {
      loaded = true
    })
    const guard = createEmsPermissionGuard({
      ensurePermissions,
      canRoute: (path) => loaded && path === '/admin/course-stat',
      homePaths: ['/', '/admin'],
    })

    await expect(guard(to('/admin/course-stat'))).resolves.toBe(true)
    await expect(guard(to('/admin'))).resolves.toBe(true)
    expect(ensurePermissions).toHaveBeenCalledTimes(2)
  })

  it('contentOnly 与自定义 skip 路由不拉取权限', async () => {
    const ensurePermissions = vi.fn(async () => {})
    const guard = createEmsPermissionGuard({
      ensurePermissions,
      canRoute: () => false,
      skip: (route) => route.meta.standalone === true,
    })

    await expect(guard(to('/admin/course-detail', { contentOnly: true }))).resolves.toBe(true)
    await expect(guard(to('/print', { standalone: true }))).resolves.toBe(true)
    expect(ensurePermissions).not.toHaveBeenCalled()
  })

  it('未授权时依次尝试自定义回退、候选页和最终安全页', async () => {
    const onDenied = vi.fn()
    const guard = createEmsPermissionGuard({
      ensurePermissions: async () => {},
      canRoute: (path) => ['/admin/course-stat', '/admin/final-comment'].includes(path),
      homePaths: ['/', '/admin'],
      fallbackPaths: ['/admin/course-stat', '/admin/feedback', '/admin/final-comment'],
      fallbackPath: '/admin',
      resolveFallback: ({ to: route, canRoute }) =>
        route.path === '/admin/feedback' && canRoute('/admin/final-comment')
          ? '/admin/final-comment'
          : undefined,
      onDenied,
    })

    await expect(guard(to('/admin/feedback'))).resolves.toEqual({ path: '/admin/final-comment' })
    await expect(guard(to('/unknown'))).resolves.toEqual({ path: '/admin/course-stat' })
    expect(onDenied).toHaveBeenLastCalledWith(expect.objectContaining({ targetPath: '/admin/course-stat' }))
  })

  it('无候选授权时回安全页，且不回退到自身造成循环', async () => {
    const guard = createEmsPermissionGuard({
      ensurePermissions: async () => {},
      canRoute: () => false,
      homePaths: ['/', '/admin'],
      fallbackPaths: ['/admin/course-stat'],
      fallbackPath: '/admin',
    })
    await expect(guard(to('/setting/question'))).resolves.toEqual({ path: '/admin' })

    const loopGuard = createEmsPermissionGuard({
      ensurePermissions: async () => {},
      canRoute: () => false,
      fallbackPath: '/admin',
    })
    await expect(loopGuard(to('/admin'))).resolves.toBe(true)
  })

  it('replaceFallback 回退时替换历史记录', async () => {
    const guard = createEmsPermissionGuard({
      ensurePermissions: async () => {},
      canRoute: () => false,
      homePaths: ['/'],
      fallbackPath: '/',
      replaceFallback: true,
    })
    await expect(guard(to('/private'))).resolves.toEqual({ path: '/', replace: true })
  })

  it('installEmsPermissionGuard 注册守卫并返回卸载函数', () => {
    const unregister = vi.fn()
    const beforeEach = vi.fn(() => unregister)
    const router = { beforeEach } as unknown as Router

    const result = installEmsPermissionGuard(router, {
      ensurePermissions: async () => {},
      canRoute: () => true,
    })

    expect(beforeEach).toHaveBeenCalledTimes(1)
    expect(result).toBe(unregister)
  })
})

describe('createEmsLocationResolver', () => {
  const Stub = { template: '<div />' }
  const routes: RouteRecordRaw[] = [
    { path: '/admin/course-detail', component: Stub, meta: { contentOnly: true } },
    { path: '/kiosk', component: Stub },
    { path: '/admin/course-stat', component: Stub },
  ]

  beforeEach(() => {
    window.history.replaceState(null, '', '/')
  })

  it('去掉部署前缀后解析 contentOnly 与其他路由条件', () => {
    window.history.replaceState(null, '', '/qos/evaluation/admin/course-detail?id=23547')
    const resolver = createEmsLocationResolver(routes, '/qos/evaluation/')

    expect(resolver.isContentOnlyLocation()).toBe(true)
    expect(resolver.resolveCurrent().path).toBe('/admin/course-detail')
    expect(resolver.resolveCurrent().query.id).toBe('23547')
    expect(resolver.matches((record) => record.path === '/kiosk')).toBe(false)

    window.history.replaceState(null, '', '/qos/evaluation/kiosk')
    expect(resolver.isContentOnlyLocation()).toBe(false)
    expect(resolver.matches((record) => record.path === '/kiosk')).toBe(true)
  })
})
