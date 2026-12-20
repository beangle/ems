import { EMS_SESSION_STORAGE_PREFIX } from '../contract'

export type EmsSessionCacheValidator<T> = (value: unknown) => value is T

/**
 * 生成共享 sessionStorage 缓存键。
 *
 * 不添加 schema 版本；同源 Wujie 子应用读取同一份数据，退出登录时统一清空。
 */
export function emsSessionCacheKey(...parts: Array<string | number | null | undefined>): string {
  const suffix = parts
    .filter((part): part is string | number => part != null && String(part).trim() !== '')
    .map((part) => encodeURIComponent(String(part).trim()))
    .join('.')
  return `${EMS_SESSION_STORAGE_PREFIX}${suffix}`
}

function resolveStorageKey(key: string): string {
  const normalized = key.trim()
  if (!normalized) return ''
  return normalized.startsWith(EMS_SESSION_STORAGE_PREFIX)
    ? normalized
    : `${EMS_SESSION_STORAGE_PREFIX}${normalized.replace(/^\.+/, '')}`
}

function getSessionStorage(): Storage | null {
  try {
    return typeof sessionStorage === 'undefined' ? null : sessionStorage
  } catch {
    return null
  }
}

/** 读取缓存；数据损坏或校验失败时删除该项并返回 null。 */
export function readEmsSessionCache<T>(
  key: string,
  validate?: EmsSessionCacheValidator<T>,
): T | null {
  const storage = getSessionStorage()
  const storageKey = resolveStorageKey(key)
  if (!storage || !storageKey) return null

  try {
    const raw = storage.getItem(storageKey)
    if (raw == null) return null
    const value = JSON.parse(raw) as unknown
    if (validate && !validate(value)) {
      storage.removeItem(storageKey)
      return null
    }
    return value as T
  } catch {
    try {
      storage.removeItem(storageKey)
    } catch {
      /* ignore */
    }
    return null
  }
}

/** 写入缓存；存储不可用、超额或 JSON 序列化失败时静默跳过。 */
export function writeEmsSessionCache<T>(key: string, value: T): void {
  const storage = getSessionStorage()
  const storageKey = resolveStorageKey(key)
  if (!storage || !storageKey) return

  try {
    storage.setItem(storageKey, JSON.stringify(value))
  } catch {
    /* ignore */
  }
}

/** 删除单个缓存项。 */
export function removeEmsSessionCache(key: string): void {
  const storage = getSessionStorage()
  const storageKey = resolveStorageKey(key)
  if (!storage || !storageKey) return
  try {
    storage.removeItem(storageKey)
  } catch {
    /* ignore */
  }
}

/** 清理所有 EMS 共享 sessionStorage 缓存，不影响同源页面的其他会话数据。 */
export function clearEmsSessionCache(): void {
  const storage = getSessionStorage()
  if (!storage) return
  try {
    for (let index = storage.length - 1; index >= 0; index -= 1) {
      const key = storage.key(index)
      if (key?.startsWith(EMS_SESSION_STORAGE_PREFIX)) storage.removeItem(key)
    }
  } catch {
    /* ignore */
  }
}

/** 缓存优先加载：命中直接返回，未命中才执行 loader 并写回。 */
export async function loadEmsSessionCache<T>(
  key: string,
  loader: () => Promise<T>,
  validate?: EmsSessionCacheValidator<T>,
): Promise<T> {
  const cached = readEmsSessionCache(key, validate)
  if (cached !== null) return cached

  const value = await loader()
  if (!validate || validate(value)) writeEmsSessionCache(key, value)
  return value
}
