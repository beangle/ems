import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  EMS_SESSION_STORAGE_PREFIX,
  clearEmsSessionCache,
  emsSessionCacheKey,
  loadEmsSessionCache,
  readEmsSessionCache,
  removeEmsSessionCache,
  writeEmsSessionCache,
} from '../src'

describe('EMS sessionStorage 缓存', () => {
  beforeEach(() => sessionStorage.clear())

  it('统一使用 beangle.ems.session. 前缀，且不带版本段', () => {
    const key = emsSessionCacheKey('permissions', '/api/edu/learning/permissions.json')
    writeEmsSessionCache(key, ['courses'])

    expect(key.startsWith(EMS_SESSION_STORAGE_PREFIX)).toBe(true)
    expect(key).not.toContain('.v1.')
    expect(sessionStorage.getItem(key)).toBe('["courses"]')
    expect(readEmsSessionCache<string[]>(key)).toEqual(['courses'])
  })

  it('未命中时才执行 loader，并把结果写回缓存', async () => {
    const key = emsSessionCacheKey('students', 'user-1')
    const loader = vi.fn(async () => [{ id: '1' }])

    await expect(loadEmsSessionCache(key, loader)).resolves.toEqual([{ id: '1' }])
    await expect(loadEmsSessionCache(key, loader)).resolves.toEqual([{ id: '1' }])
    expect(loader).toHaveBeenCalledTimes(1)
  })

  it('损坏或校验失败的缓存会被丢弃', () => {
    const key = emsSessionCacheKey('permissions', '/broken')
    sessionStorage.setItem(key, '{bad json')
    expect(readEmsSessionCache(key, Array.isArray)).toBeNull()
    expect(sessionStorage.getItem(key)).toBeNull()

    writeEmsSessionCache(key, { invalid: true })
    expect(readEmsSessionCache(key, Array.isArray)).toBeNull()
    expect(sessionStorage.getItem(key)).toBeNull()
  })

  it('可删除单个缓存项，不影响其他数据', () => {
    const key = emsSessionCacheKey('students', 'user-1')
    writeEmsSessionCache(key, [])
    sessionStorage.setItem('other', 'value')

    removeEmsSessionCache(key)
    expect(sessionStorage.getItem(key)).toBeNull()
    expect(sessionStorage.getItem('other')).toBe('value')
  })

  it('可清理所有 EMS 会话缓存，不影响其他 sessionStorage 数据', () => {
    writeEmsSessionCache(emsSessionCacheKey('permissions', 'qos.evaluation'), ['/clazz'])
    writeEmsSessionCache(emsSessionCacheKey('configs'), { app_name: 'demo' })
    sessionStorage.setItem('other', 'value')

    clearEmsSessionCache()

    expect(sessionStorage.length).toBe(1)
    expect(sessionStorage.getItem('other')).toBe('value')
  })
})
