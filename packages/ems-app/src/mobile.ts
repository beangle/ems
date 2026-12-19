import { computed, type ComputedRef } from 'vue'
import type { RouteLocationNormalized, Router } from 'vue-router'
import {
  createEmsAuth,
  type EmsAuth,
  type EmsAuthOptions,
  type EmsCurrentUser,
} from './api/auth'
import {
  createEmsPermissions,
  type EmsPermissions,
  type EmsPermissionsOptions,
} from './api/permissions'
import { createEmsApp, type EmsAppOptions } from './utils/app'
import type { WujieAppLifecycles } from './utils/microApp'
import { filterEmsMenus, type EmsPermissionMenuItem } from './utils/menu'
import { installEmsPermissionGuard, type EmsPermissionGuardOptions } from './utils/router'

/** 未显式指定 channel 时，移动端权限接口默认使用 `channel=mobile`。 */
function withMobileChannel(path: string): string {
  const queryIndex = path.indexOf('?')
  const base = queryIndex >= 0 ? path.slice(0, queryIndex) : path
  const query = queryIndex >= 0 ? path.slice(queryIndex + 1) : ''
  const params = new URLSearchParams(query)
  if (!params.has('channel')) params.set('channel', 'mobile')
  const nextQuery = params.toString()
  return nextQuery ? `${base}?${nextQuery}` : base
}

export type EmsMobileAuthOptions = Omit<EmsAuthOptions, 'requireLoginOnInit' | 'logoutUrl'>

/**
 * 移动端认证预设：初始化未登录时不强制跳转 CAS，退出统一由 CAS 注销页处理。
 * 不使用 `logoutUrl`，避免在跳转 CAS 注销页前提前清空会话导致注销回跳登录页。
 */
export function createEmsMobileAuth<TUser extends EmsCurrentUser = EmsCurrentUser>(
  options: EmsMobileAuthOptions,
): EmsAuth<TUser> {
  return createEmsAuth<TUser>({
    ...options,
    requireLoginOnInit: false,
  })
}

export type EmsMobilePermissionsOptions = Omit<
  EmsPermissionsOptions,
  'permissionsPath' | 'sessionCache'
> & {
  permissionsPath: string
  /** 默认 false：服务箱调整资源后刷新页面即可生效，不复用旧的空数组缓存。 */
  sessionCache?: boolean
}

/** 移动端权限预设：自动补 `channel=mobile`，默认不缓存权限结果。 */
export function createEmsMobilePermissions(
  options: EmsMobilePermissionsOptions,
): EmsPermissions {
  return createEmsPermissions({
    ...options,
    permissionsPath: withMobileChannel(options.permissionsPath),
    sessionCache: options.sessionCache ?? false,
  })
}

export interface EmsMobileAppOptions<TUser extends EmsCurrentUser = EmsCurrentUser>
  extends Omit<EmsAppOptions, 'initializeAuth' | 'initializePermissions' | 'allowAnonymous'> {
  auth: EmsAuth<TUser>
  permissions: EmsPermissions
  /** 默认 true：未登录也挂载应用，由页面展示登录引导。 */
  allowAnonymous?: boolean
  /** 可选覆盖认证初始化（如 mock 登录或补充用户字段）。 */
  initializeAuth?: () => Promise<unknown | null>
  /** 可选覆盖权限初始化；默认仅在已登录时加载权限。 */
  initializePermissions?: () => Promise<void>
}

/** 移动端启动预设：允许匿名挂载，登录后才加载权限。 */
export function createEmsMobileApp<TUser extends EmsCurrentUser = EmsCurrentUser>(
  options: EmsMobileAppOptions<TUser>,
): WujieAppLifecycles {
  const {
    auth,
    permissions,
    allowAnonymous = true,
    initializeAuth,
    initializePermissions,
    ...rest
  } = options
  return createEmsApp({
    ...rest,
    allowAnonymous,
    initializeAuth: initializeAuth ?? (() => auth.initializeAuth()),
    initializePermissions:
      initializePermissions ??
      (async () => {
        if (auth.currentUser.value) await permissions.initialize()
      }),
  })
}

export interface EmsMobilePermissionGuardOptions
  extends Omit<EmsPermissionGuardOptions, 'ensurePermissions' | 'canRoute' | 'skip'> {
  auth: Pick<EmsAuth, 'currentUser'>
  permissions: Pick<EmsPermissions, 'ensureLoaded' | 'canRoute'>
  skip?: (to: RouteLocationNormalized) => boolean
}

/** 移动端权限守卫：未登录时跳过权限加载与拦截，登录后按权限守卫处理。 */
export function installEmsMobilePermissionGuard(
  router: Router,
  options: EmsMobilePermissionGuardOptions,
): () => void {
  const { auth, permissions, skip, ...rest } = options
  return installEmsPermissionGuard(router, {
    ...rest,
    ensurePermissions: permissions.ensureLoaded,
    canRoute: permissions.canRoute,
    skip: (to) => !auth.currentUser.value || Boolean(skip?.(to)),
  })
}

export interface EmsAccessOptions<TUser extends EmsCurrentUser = EmsCurrentUser> {
  auth: Pick<EmsAuth<TUser>, 'authReady' | 'currentUser'>
  permissions: EmsPermissions
  /** 是否要求已登录后才允许访问入口，默认 true。 */
  requireLogin?: boolean
}

export interface EmsAccess {
  /** 认证完成且权限已加载（含失败后的 fail-open）后为 true。 */
  readonly ready: ComputedRef<boolean>
  canRoute(path: string): boolean
  can(route: string, resource: string): boolean
  filterMenus<T extends EmsPermissionMenuItem>(items: readonly T[]): T[]
}

/** 页面入口访问控制：登录前/权限加载完成前不显示权限入口。 */
export function useEmsAccess<TUser extends EmsCurrentUser = EmsCurrentUser>(
  options: EmsAccessOptions<TUser>,
): EmsAccess {
  const requireLogin = options.requireLogin ?? true
  const ready = computed(() =>
    options.auth.authReady.value
    && (!requireLogin || Boolean(options.auth.currentUser.value))
    && options.permissions.loaded.value,
  )
  const canRoute = (path: string): boolean => ready.value && options.permissions.canRoute(path)
  const can = (route: string, resource: string): boolean =>
    ready.value && options.permissions.can(route, resource)
  return {
    ready,
    canRoute,
    can,
    filterMenus: <T extends EmsPermissionMenuItem>(items: readonly T[]): T[] =>
      ready.value ? filterEmsMenus(items, canRoute) : [],
  }
}
