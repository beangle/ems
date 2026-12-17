import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { App as VueApp } from 'vue'
import type { Router } from 'vue-router'
import { createEmsApp } from '../src/utils/app'

function fakeApp() {
  return {
    use: vi.fn(),
    mount: vi.fn(),
    unmount: vi.fn(),
  }
}

function fakeRouter(contentOnly = false) {
  return {
    currentRoute: { value: { meta: contentOnly ? { contentOnly: true } : {} } },
    isReady: vi.fn(async () => {}),
  }
}

describe('createEmsApp', () => {
  beforeEach(() => {
    window.history.replaceState(null, '', '/')
  })

  it('按配置、认证、路由、上下文权限、挂载的顺序启动', async () => {
    window.history.replaceState(null, '', '/qos/evaluation/admin/course-stat/info?id=23547&contextProfileId=7')
    const order: string[] = []
    const app = fakeApp()
    const router = fakeRouter()
    let searchAtRouter = ''
    const unbind = vi.fn()
    const initializeAuth = vi.fn(async () => {
      order.push('auth')
      window.history.replaceState(null, '', '/qos/evaluation/admin/course-stat/info?id=23547')
      return { name: '系统管理员', code: 'root' }
    })
    const initializeContext = vi.fn(async (profileId: string | null) => {
      order.push(`context:${profileId}`)
    })
    const initializePermissions = vi.fn(async () => {
      order.push('permissions')
    })

    const lifecycle = createEmsApp({
      loadRuntimeConfig: async () => {
        order.push('config')
      },
      initializeAuth,
      isContentOnlyLocation: () => false,
      createRouter: () => {
        order.push('router')
        searchAtRouter = window.location.search
        return router as unknown as Router
      },
      createApp: () => {
        order.push('app')
        return app as unknown as VueApp<Element>
      },
      configureApp: async (instance) => {
        order.push('configure')
        instance.use({ install: () => {} })
      },
      initializeContext,
      initializePermissions,
      bindPortalUi: () => unbind,
    })

    await lifecycle.mount()

    expect(order).toEqual([
      'config',
      'auth',
      'router',
      'app',
      'configure',
      'context:7',
      'permissions',
    ])
    expect(searchAtRouter).toBe('?id=23547')
    expect(app.use).toHaveBeenCalledWith(router)
    expect(router.isReady).toHaveBeenCalled()
    expect(app.mount).toHaveBeenCalledWith('#app')

    lifecycle.unmount()
    expect(unbind).toHaveBeenCalledTimes(1)
    expect(app.unmount).toHaveBeenCalledTimes(1)
  })

  it('独立内容页无登录交接参数时跳过认证和上下文权限', async () => {
    window.history.replaceState(null, '', '/qos/evaluation/teacher/evaluation')
    const app = fakeApp()
    const initializeAuth = vi.fn(async () => null)
    const initializeContext = vi.fn(async () => {})
    const initializePermissions = vi.fn(async () => {})

    const lifecycle = createEmsApp({
      initializeAuth,
      isContentOnlyLocation: () => true,
      createRouter: () => fakeRouter(true) as unknown as Router,
      createApp: () => app as unknown as VueApp<Element>,
      initializeContext,
      initializePermissions,
    })

    await lifecycle.mount()

    expect(initializeAuth).not.toHaveBeenCalled()
    expect(initializeContext).not.toHaveBeenCalled()
    expect(initializePermissions).not.toHaveBeenCalled()
    expect(app.mount).toHaveBeenCalledWith('#app')
  })

  it('独立内容页带登录交接参数时仍先初始化认证', async () => {
    window.history.replaceState(null, '', '/qos/evaluation/teacher/evaluation?URP_SID=sid-1')
    const initializeAuth = vi.fn(async () => ({ name: '系统管理员', code: 'root' }))

    const lifecycle = createEmsApp({
      initializeAuth,
      isContentOnlyLocation: () => true,
      createRouter: () => fakeRouter(true) as unknown as Router,
      createApp: () => fakeApp() as unknown as VueApp<Element>,
    })

    await lifecycle.mount()
    expect(initializeAuth).toHaveBeenCalledTimes(1)
  })

  it('allowAnonymous 在未登录时继续挂载', async () => {
    const app = fakeApp()
    const lifecycle = createEmsApp({
      initializeAuth: async () => null,
      allowAnonymous: true,
      createRouter: () => fakeRouter() as unknown as Router,
      createApp: () => app as unknown as VueApp<Element>,
    })

    await lifecycle.mount()
    expect(app.mount).toHaveBeenCalledWith('#app')
  })

  it('skipAuthLocation 无条件跳过认证预检', async () => {
    const initializeAuth = vi.fn(async () => null)
    const lifecycle = createEmsApp({
      initializeAuth,
      skipAuthLocation: () => true,
      createRouter: () => fakeRouter() as unknown as Router,
      createApp: () => fakeApp() as unknown as VueApp<Element>,
    })

    await lifecycle.mount()
    expect(initializeAuth).not.toHaveBeenCalled()
  })

  it('认证正在跳转时不创建路由和应用', async () => {
    const createRouter = vi.fn(() => fakeRouter() as unknown as Router)
    const createApp = vi.fn(() => fakeApp() as unknown as VueApp<Element>)
    const lifecycle = createEmsApp({
      initializeAuth: async () => null,
      createRouter,
      createApp,
    })

    await lifecycle.mount()

    expect(createRouter).not.toHaveBeenCalled()
    expect(createApp).not.toHaveBeenCalled()
  })
})
