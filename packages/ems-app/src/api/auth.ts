import { onMounted, ref, type Ref } from 'vue'
import { EMS_STORAGE_KEYS, EMS_URL_PARAMS } from '../contract'
import { setEmsUrpSid } from './request'
import {
  clearEmsSessionCache,
  emsSessionCacheKey,
  readEmsSessionCache,
  removeEmsSessionCache,
  writeEmsSessionCache,
} from './sessionCache'
import { buildEmsLoginServiceUrl, clearEmsAuthQueryParams } from './authNavigation'

export interface EmsCurrentUser {
  name: string
  code: string
}

export interface CasUserResponse<TUser extends EmsCurrentUser = EmsCurrentUser> {
  authenticated?: boolean
  success?: boolean
  user?: TUser
  token?: string
  redirectUrl?: string
  error?: string
}

export interface AuthRedirectPayload {
  redirectUrl?: string
  errors?: Array<{ meta?: { redirectUrl?: string } }>
}

export interface EmsAuthOptions {
  appBasePath: string | (() => string)
  casAuthLoginUrl: string | (() => string)
  casLoginUrl: string | (() => string)
  casLogoutUrl: string | (() => string)
  tokenKey?: string
  userInfoKey?: string
  clearLocalStorageOnLogout?: boolean
  /**
   * 初始化登录态时未登录是否跳转 CAS 登录页，默认 true。
   * 置 false 时只清空本地会话，供允许匿名访问、由页面自行引导登录的应用（如移动端自助服务）。
   */
  requireLoginOnInit?: boolean
  sidName?: string
  logoutUrl?: string | (() => string)
  fetcher?: typeof fetch
}

export interface EmsSessionService<TUser extends EmsCurrentUser = EmsCurrentUser> {
  setToken(token: string): void
  getToken(): string | null
  setUserInfo(userInfo: TUser): void
  getUserInfo(): TUser | null
  clearAuth(): void
  getAuthHeaders(contentType?: string): Record<string, string>
  login(redirectUrl?: string): void
  requireLogin(redirectUrl?: string): void
  logout(service?: string): Promise<void>
  getUserInfoBySid(sid: string): Promise<TUser | null>
  fetchCasUser(params?: Record<string, string>, options?: EmsFetchCasUserOptions): Promise<TUser | null>
}

export interface EmsFetchCasUserOptions {
  /** 未登录时是否跳转 CAS 登录页，默认 true。 */
  requireLogin?: boolean
}

interface CachedLogin<TUser extends EmsCurrentUser> {
  token: string
  user: TUser
}

export interface EmsAuth<TUser extends EmsCurrentUser = EmsCurrentUser> {
  currentUser: Ref<TUser | null>
  authReady: Ref<boolean>
  sessionService: EmsSessionService<TUser>
  initializeAuth(): Promise<TUser | null>
  useAuth(): {
    currentUser: Ref<TUser | null>
    authReady: Ref<boolean>
    handleLogin: () => void
    handleLogout: (service?: string) => Promise<void>
  }
}

const defaultTokenKey = EMS_STORAGE_KEYS.authToken
const defaultUserInfoKey = EMS_STORAGE_KEYS.userInfo
const defaultSidName = EMS_URL_PARAMS.sid

export function createEmsAuth<TUser extends EmsCurrentUser = EmsCurrentUser>(options: EmsAuthOptions): EmsAuth<TUser> {
  const fetcher = options.fetcher ?? ((input, init) => globalThis.fetch(input, init))
  const sidName = options.sidName || defaultSidName
  const requireLoginOnInit = options.requireLoginOnInit !== false
  const loginCacheKey = emsSessionCacheKey('login')

  const normalizePath = (path: string): string => {
    if (!path) return '/'
    const prefixed = path.startsWith('/') ? path : `/${path}`
    return prefixed.endsWith('/') ? prefixed : `${prefixed}/`
  }

  const getAppRootUrl = (): string => `${window.location.origin}${normalizePath(readValue(options.appBasePath))}`

  const getLoginServiceUrl = (): string => typeof window === 'undefined'
    ? normalizePath(readValue(options.appBasePath))
    : buildEmsLoginServiceUrl(window.location.href, readValue(options.appBasePath))

  const appendServiceParams = (url: string): string => {
    const nextUrl = new URL(url, window.location.origin)
    nextUrl.searchParams.set('service', getLoginServiceUrl())
    nextUrl.searchParams.set('sid_name', sidName)
    return nextUrl.toString()
  }

  const sessionService: EmsSessionService<TUser> = {
    setToken(token: string): void {
      if (typeof localStorage === 'undefined') return
      localStorage.setItem(options.tokenKey || defaultTokenKey, token)
    },

    getToken(): string | null {
      if (typeof localStorage === 'undefined') return null
      return localStorage.getItem(options.tokenKey || defaultTokenKey)
    },

    setUserInfo(userInfo: TUser): void {
      if (typeof localStorage === 'undefined') return
      localStorage.setItem(options.userInfoKey || defaultUserInfoKey, JSON.stringify(userInfo))
    },

    getUserInfo(): TUser | null {
      const key = options.userInfoKey || defaultUserInfoKey
      if (typeof localStorage === 'undefined') return null
      try {
        const userInfo = localStorage.getItem(key)
        return userInfo ? JSON.parse(userInfo) as TUser : null
      } catch {
        // 共享 key（beangle.ems.user_info）可能被其他应用/旧版本写入非法 JSON，
        // 解析失败时清理并视为未登录，避免应用启动崩溃。
        try {
          localStorage.removeItem(key)
        } catch {
          /* ignore */
        }
        return null
      }
    },

    clearAuth(): void {
      clearEmsSessionCache()
      if (typeof localStorage === 'undefined') return
      if (options.clearLocalStorageOnLogout) {
        localStorage.clear()
        return
      }
      localStorage.removeItem(options.tokenKey || defaultTokenKey)
      localStorage.removeItem(options.userInfoKey || defaultUserInfoKey)
    },

    getAuthHeaders(contentType = 'application/vnd.api+json'): Record<string, string> {
      const token = this.getToken()
      const headers: Record<string, string> = {
        Accept: 'application/vnd.api+json',
      }
      if (contentType) headers['Content-Type'] = contentType
      if (token) headers.Authorization = `Bearer ${token}`
      return headers
    },

    login(redirectUrl?: string): void {
      window.location.href = appendServiceParams(redirectUrl || readValue(options.casLoginUrl))
    },

    requireLogin(redirectUrl?: string): void {
      this.clearAuth()
      this.login(redirectUrl)
    },

    async logout(service?: string): Promise<void> {
      try {
        const logoutUrl = options.logoutUrl ? readValue(options.logoutUrl) : ''
        if (logoutUrl) {
          const token = this.getToken()
          const headers: Record<string, string> = { 'Content-Type': 'application/json' }
          if (token) headers.Authorization = `Bearer ${token}`

          await fetcher(logoutUrl, {
            method: 'POST',
            credentials: 'include',
            headers,
            cache: 'no-store',
          })
        }
      } catch {
        // Ignore logout transport errors and continue local cleanup.
      } finally {
        this.clearAuth()
        const redirectUrl = encodeURIComponent(service || getAppRootUrl())
        window.location.href = `${readValue(options.casLogoutUrl)}?service=${redirectUrl}`
      }
    },

    async getUserInfoBySid(sid: string): Promise<TUser | null> {
      return this.fetchCasUser({ [sidName]: sid }, { requireLogin: requireLoginOnInit })
    },

    async fetchCasUser(
      params: Record<string, string> = {},
      fetchOptions: EmsFetchCasUserOptions = {},
    ): Promise<TUser | null> {
      const needLogin = fetchOptions.requireLogin ?? true
      const refuseLogin = (): null => {
        if (needLogin) this.requireLogin()
        else this.clearAuth()
        return null
      }
      try {
        const query = new URLSearchParams(params)
        const token = this.getToken()
        const loginUrl = readValue(options.casAuthLoginUrl)
        if (token && isCrossOriginUrl(loginUrl) && !query.has(sidName)) query.set(sidName, token)
        const queryString = query.toString()

        const response = await fetcher(`${loginUrl}${queryString ? `?${queryString}` : ''}`, {
          method: 'GET',
          credentials: 'include',
          redirect: 'manual',
          headers: { Accept: 'application/vnd.api+json' },
          cache: 'no-store',
        })

        if (response.status === 0 || response.status === 302 || response.status === 401) {
          return refuseLogin()
        }

        if (!response.ok) return this.getUserInfo()

        const data = (await response.json()) as CasUserResponse<TUser>
        if ((data.authenticated || data.success) && data.user) {
          if (data.token) this.setToken(data.token)
          this.setUserInfo(data.user)
          writeCachedLogin(data.user)
          return data.user
        }

        return refuseLogin()
      } catch {
        return this.getUserInfo()
      }
    },
  }

  function writeCachedLogin(user: TUser): void {
    const token = sessionService.getToken()
    if (!token) {
      removeEmsSessionCache(loginCacheKey)
      return
    }
    writeEmsSessionCache<CachedLogin<TUser>>(loginCacheKey, { token, user })
  }

  function readCachedLogin(): TUser | null {
    const cached = readEmsSessionCache<CachedLogin<TUser>>(loginCacheKey, isCachedLogin<TUser>)
    if (!cached) return null

    const token = sessionService.getToken()
    if (!token || cached.token !== token) {
      removeEmsSessionCache(loginCacheKey)
      return null
    }

    sessionService.setUserInfo(cached.user)
    return cached.user
  }

  setEmsUrpSid(() => sessionService.getToken())

  const currentUser = ref<TUser | null>(sessionService.getUserInfo()) as Ref<TUser | null>
  const authReady = ref(false)
  let authInitPromise: Promise<TUser | null> | null = null

  async function doInitializeAuth(): Promise<TUser | null> {
    const urlParams = new URLSearchParams(window.location.search)
    const urpSid = urlParams.get(sidName)
    const token = urlParams.get(EMS_URL_PARAMS.token)
    const userName = urlParams.get(EMS_URL_PARAMS.userName)
    const userCode = urlParams.get(EMS_URL_PARAMS.userCode)

    if (urpSid) {
      currentUser.value = await sessionService.getUserInfoBySid(urpSid)
      clearEmsAuthQueryParams()
      return currentUser.value
    }

    if (token && userName && userCode) {
      sessionService.setToken(token)
      currentUser.value = { name: userName, code: userCode } as TUser
      sessionService.setUserInfo(currentUser.value)
      writeCachedLogin(currentUser.value)
      clearEmsAuthQueryParams()
      return currentUser.value
    }

    const cachedUser = readCachedLogin()
    if (cachedUser) {
      currentUser.value = cachedUser
      return cachedUser
    }

    currentUser.value = await sessionService.fetchCasUser({}, { requireLogin: requireLoginOnInit })
    return currentUser.value
  }

  async function initializeAuth(): Promise<TUser | null> {
    if (authReady.value) return currentUser.value
    if (!authInitPromise) {
      authInitPromise = doInitializeAuth().finally(() => {
        authReady.value = true
      })
    }
    return authInitPromise
  }

  function useAuth() {
    const initAuth = async () => {
      await initializeAuth()
      authReady.value = true
    }

    const handleLogin = () => {
      sessionService.login()
    }

    const handleLogout = async (service?: string) => {
      await sessionService.logout(service)
    }

    onMounted(() => {
      if (!authReady.value) initAuth()
    })

    return {
      currentUser,
      authReady,
      handleLogin,
      handleLogout,
    }
  }

  return {
    currentUser,
    authReady,
    sessionService,
    initializeAuth,
    useAuth,
  }
}

export function resolveAuthRedirectUrl(payload: AuthRedirectPayload, response: Response): string | undefined {
  return payload.redirectUrl || payload.errors?.find((error) => error.meta?.redirectUrl)?.meta?.redirectUrl || response.headers.get('Location') || undefined
}

function readValue(value: string | (() => string)): string {
  return typeof value === 'function' ? value() : value
}

function isCrossOriginUrl(url: string): boolean {
  if (typeof window === 'undefined') return false
  return new URL(url, window.location.origin).origin !== window.location.origin
}

function isCachedLogin<TUser extends EmsCurrentUser>(value: unknown): value is CachedLogin<TUser> {
  if (!isRecord(value) || !isRecord(value.user)) return false
  return typeof value.token === 'string'
    && value.token.length > 0
    && typeof value.user.name === 'string'
    && typeof value.user.code === 'string'
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}
