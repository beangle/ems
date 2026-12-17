import { EMS_CONTEXT_STORAGE_KEYS, EMS_CONTEXT_STORAGE_PREFIX, EMS_URL_PARAMS } from '../contract'

/** 业务场景（门户里的“当前项目/业务场景”）描述。 */
export interface EmsContextProfile {
  id: string
  name: string
  properties?: Record<string, unknown>
}

export interface EmsProfilesPayload {
  profileId: string
  profiles: EmsContextProfile[]
}

/** 切换业务场景时必须清理的本地缓存前缀：EMS 上下文 + SDK 的基础数据缓存。 */
export const EMS_CONTEXT_CACHE_PREFIXES = [
  EMS_CONTEXT_STORAGE_PREFIX,
  'openurp.cache.context.',
] as const

/** 读取门户约定的 `?contextProfileId=`（兼容直接粘链接和宿主重载）。 */
export function readContextProfileIdFromUrl(search?: string): string | null {
  if (typeof location === 'undefined' && search === undefined) return null
  let value: string | null
  try {
    value = new URLSearchParams(search ?? location.search).get(EMS_URL_PARAMS.contextProfileId)
  } catch {
    return null
  }
  return value != null && value.trim() !== '' && value !== 'null' ? value.trim() : null
}

/** 清掉 URL 上的一次性 `contextProfileId`，保留其余查询参数和 hash。 */
export function clearContextProfileIdFromUrl(): void {
  if (typeof location === 'undefined' || typeof history === 'undefined') return
  try {
    const url = new URL(location.href)
    if (!url.searchParams.has(EMS_URL_PARAMS.contextProfileId)) return
    url.searchParams.delete(EMS_URL_PARAMS.contextProfileId)
    history.replaceState(history.state, '', url)
  } catch {
    /* ignore */
  }
}

/** 将 `profiles.json` 的响应规整成稳定结构，过滤缺 id 的脏数据。 */
export function parseContextProfiles(payload: unknown): EmsProfilesPayload {
  const record = payload && typeof payload === 'object' ? payload as Record<string, unknown> : {}
  const rawList = Array.isArray(record.profiles) ? record.profiles : []
  const profiles = rawList
    .filter((item): item is Record<string, unknown> => item != null && typeof item === 'object' && item.id != null)
    .map((item) => ({
      id: String(item.id),
      name: item.name == null ? '' : String(item.name),
      properties: item.properties && typeof item.properties === 'object'
        ? item.properties as Record<string, unknown>
        : {},
    }))
  const apiProfileId = record.profileId != null && String(record.profileId).trim() !== ''
    ? String(record.profileId)
    : profiles[0]?.id || ''
  return { profileId: apiProfileId, profiles }
}

/** 当前业务场景优先级：URL `contextProfileId` → 接口 `profileId` → 第一个场景。 */
export function resolveContextProfileId(
  profiles: readonly EmsContextProfile[],
  apiProfileId?: string | null,
  urlProfileId?: string | null,
): string {
  const candidates = [urlProfileId, apiProfileId].filter(
    (id): id is string => id != null && String(id).trim() !== '' && String(id) !== 'null',
  )
  for (const candidate of candidates) {
    if (profiles.some((profile) => profile.id === String(candidate))) return String(candidate)
  }
  return profiles[0]?.id || ''
}

/** 从业务场景的 `properties.project` 取项目 id；`*` 表示不限项目，不能写入缓存。 */
export function contextProfileProjectId(profile?: EmsContextProfile | null): string | null {
  const project = profile?.properties?.project
  if (project == null) return null
  const projectId = String(project).trim()
  return projectId !== '' && projectId !== '*' ? projectId : null
}

/** 把业务场景对应的项目写入 SDK 使用的 `beangle.ems.context.project_id`。 */
export function applyContextProfileProjectId(profile?: EmsContextProfile | null): string | null {
  const projectId = contextProfileProjectId(profile)
  if (!projectId || typeof localStorage === 'undefined') return projectId
  try {
    localStorage.setItem(EMS_CONTEXT_STORAGE_KEYS.projectId, projectId)
  } catch {
    /* ignore quota / private mode */
  }
  return projectId
}

/** 按当前 profile id 同步项目缓存，供初始化后立即生效。 */
export function syncContextProfileProjectId(
  profiles: readonly EmsContextProfile[],
  profileId?: string | null,
): string | null {
  const profile = profiles.find((item) => item.id === String(profileId || ''))
    || profiles.find((item) => item.id === String(profiles[0]?.id || ''))
  return applyContextProfileProjectId(profile)
}

/** 清理业务场景相关缓存；默认覆盖 EMS 与 SDK 两个前缀。 */
export function clearContextStorage(prefixes: readonly string[] = EMS_CONTEXT_CACHE_PREFIXES): void {
  if (typeof localStorage === 'undefined') return
  try {
    const keys: string[] = []
    for (let i = 0; i < localStorage.length; i += 1) {
      const key = localStorage.key(i)
      if (key && prefixes.some((prefix) => key.startsWith(prefix))) keys.push(key)
    }
    for (const key of keys) localStorage.removeItem(key)
  } catch {
    /* ignore */
  }
}

export interface SwitchContextProfileOptions {
  /** 当前场景；与目标相同或目标为空时不跳转。 */
  currentProfileId?: string | number | null
  /** 自定义导航，便于测试或宿主接管；默认 `location.assign`。 */
  navigate?: (url: string, profileId: string) => void
  /** 覆盖当前 URL（默认 `location.href`），用于测试或宿主内嵌路由。 */
  url?: string
  /** 默认清理 EMS 与 SDK 上下文缓存。 */
  clearPrefixes?: readonly string[]
}

/**
 * 切换业务场景：清理上下文缓存，带 `contextProfileId` 重新加载当前页面。
 * 返回是否实际发起跳转。
 */
export function switchContextProfile(
  profileId: string | number,
  options: SwitchContextProfileOptions = {},
): boolean {
  const nextId = String(profileId)
  const currentId = options.currentProfileId == null ? '' : String(options.currentProfileId)
  if (!nextId || nextId === currentId) return false
  if (typeof location === 'undefined' && options.url === undefined) return false

  clearContextStorage(options.clearPrefixes)
  const url = new URL(options.url ?? location.href)
  url.searchParams.set(EMS_URL_PARAMS.contextProfileId, nextId)
  const target = url.toString()
  if (options.navigate) {
    options.navigate(target, nextId)
  } else {
    location.assign(target)
  }
  return true
}
