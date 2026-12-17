import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  clearContextProfileIdFromUrl,
  clearContextStorage,
  parseContextProfiles,
  readContextProfileIdFromUrl,
  resolveContextProfileId,
  syncContextProfileProjectId,
  switchContextProfile,
} from '../src/index'

describe('业务场景上下文', () => {
  beforeEach(() => {
    localStorage.clear()
    window.history.replaceState({}, '', '/')
  })

  it('解析 profiles.json 并过滤无 id 项', () => {
    const payload = parseContextProfiles({
      profileId: 5,
      profiles: [
        { id: 5, name: '立信会计金融本专科', properties: { project: 5 } },
        { id: 9, name: '微专业', properties: { project: '9' } },
        { name: '缺少 id' },
      ],
    })

    expect(payload.profileId).toBe('5')
    expect(payload.profiles).toHaveLength(2)
    expect(payload.profiles[1]).toEqual({
      id: '9',
      name: '微专业',
      properties: { project: '9' },
    })
  })

  it('优先采用 URL 中的业务场景，其次接口值，最后第一个', () => {
    const profiles = [
      { id: '1', name: '金融本专科' },
      { id: '9', name: '微专业' },
    ]

    expect(resolveContextProfileId(profiles, '1', '9')).toBe('9')
    expect(resolveContextProfileId(profiles, '1', '不存在')).toBe('1')
    expect(resolveContextProfileId(profiles)).toBe('1')
  })

  it('读取并清理 URL 的一次性 contextProfileId', () => {
    expect(readContextProfileIdFromUrl('?contextProfileId=9&x=1')).toBe('9')
    expect(readContextProfileIdFromUrl('?contextProfileId=null')).toBeNull()
    expect(readContextProfileIdFromUrl('?x=1')).toBeNull()

    window.history.replaceState({}, '', '/edu/grade/course/std?contextProfileId=9&stdCode=001#top')
    clearContextProfileIdFromUrl()
    expect(window.location.search).toBe('?stdCode=001')
    expect(window.location.hash).toBe('#top')
  })

  it('同步业务场景对应的 project_id，并忽略不限项目的 *', () => {
    expect(syncContextProfileProjectId([
      { id: '5', name: '立信', properties: { project: 5 } },
    ], '5')).toBe('5')
    expect(localStorage.getItem('beangle.ems.context.project_id')).toBe('5')

    expect(syncContextProfileProjectId([
      { id: '9', name: '全部', properties: { project: '*' } },
    ], '9')).toBeNull()
    expect(localStorage.getItem('beangle.ems.context.project_id')).toBe('5')
  })

  it('清理 EMS 与 SDK 的上下文缓存', () => {
    localStorage.setItem('beangle.ems.context.project_id', '5')
    localStorage.setItem('openurp.cache.context.projects', '[]')
    localStorage.setItem('unrelated', 'keep')

    clearContextStorage()

    expect(localStorage.getItem('beangle.ems.context.project_id')).toBeNull()
    expect(localStorage.getItem('openurp.cache.context.projects')).toBeNull()
    expect(localStorage.getItem('unrelated')).toBe('keep')
  })

  it('切换业务场景时清理缓存并保留原路径', () => {
    localStorage.setItem('beangle.ems.context.project_id', '5')
    const navigate = vi.fn()

    const switched = switchContextProfile(9, {
      currentProfileId: '5',
      url: 'https://example.com/edu/grade/course/std?stdCode=001#top',
      navigate,
    })

    expect(switched).toBe(true)
    expect(localStorage.getItem('beangle.ems.context.project_id')).toBeNull()
    const target = new URL(navigate.mock.calls[0][0])
    expect(target.pathname).toBe('/edu/grade/course/std')
    expect(target.searchParams.get('stdCode')).toBe('001')
    expect(target.searchParams.get('contextProfileId')).toBe('9')
    expect(target.hash).toBe('#top')
  })

  it('目标为空或与当前场景相同时不跳转', () => {
    const navigate = vi.fn()
    expect(switchContextProfile('', { currentProfileId: '5', navigate })).toBe(false)
    expect(switchContextProfile(5, { currentProfileId: '5', navigate })).toBe(false)
    expect(navigate).not.toHaveBeenCalled()
  })
})
