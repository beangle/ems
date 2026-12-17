import { EMS_URL_PARAMS } from '../contract'

const AUTH_QUERY_KEYS: readonly string[] = [
  EMS_URL_PARAMS.sid,
  EMS_URL_PARAMS.sidName,
  EMS_URL_PARAMS.token,
  EMS_URL_PARAMS.userName,
  EMS_URL_PARAMS.userCode,
]

function normalizeAppBasePath(path: string): string {
  const prefixed = path.startsWith('/') ? path : `/${path}`
  return prefixed.endsWith('/') ? prefixed : `${prefixed}/`
}

/** CAS 登录回跳地址：优先保留当前应用内页面（含业务查询串），并清理登录态参数。 */
export function buildEmsLoginServiceUrl(currentHref: string, appBasePath: string): string {
  const current = new URL(currentHref)
  const basePath = normalizeAppBasePath(appBasePath)
  const baseWithoutSlash = basePath.length > 1 ? basePath.slice(0, -1) : basePath
  const isAppRoot = current.pathname === basePath || current.pathname === baseWithoutSlash
  const inApp = isAppRoot || current.pathname.startsWith(basePath)
  const target = new URL(isAppRoot ? basePath : inApp ? current.pathname : basePath, current.origin)

  if (inApp) {
    current.searchParams.forEach((value, key) => {
      if (!AUTH_QUERY_KEYS.includes(key)) target.searchParams.append(key, value)
    })
  }

  return target.toString()
}

/** 清理当前地址中的登录态参数，保留业务查询参数与 hash。 */
export function clearEmsAuthQueryParams(): void {
  if (typeof window === 'undefined') return
  const current = new URL(window.location.href)
  AUTH_QUERY_KEYS.forEach((key) => current.searchParams.delete(key))
  const next = `${current.pathname}${current.search}${current.hash}`
  window.history.replaceState(window.history.state, '', next)
}
