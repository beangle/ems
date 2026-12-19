import { describe, expect, it } from 'vitest'
import {
  collectEmsMenuLeaves,
  filterEmsMenus,
  resolveEmsActiveMenuPath,
  type EmsPermissionMenuItem,
} from '../src/utils/menu'

interface TestMenu extends EmsPermissionMenuItem {
  path: string
  title: string
  icon?: string
  children?: TestMenu[]
}

const menus: TestMenu[] = [
  { path: '/', title: '首页', icon: 'home' },
  {
    path: '/admin',
    title: '教学评价',
    children: [
      { path: '/admin/course-stat', title: '评教结果', icon: 'chart' },
      { path: '/admin/feedback', title: '文字评教' },
    ],
  },
  { path: '/setting/questionnaire', title: '问卷设置' },
  { path: '/exam', title: '考试' },
]

describe('filterEmsMenus', () => {
  it('按权限递归过滤菜单，隐藏空分组且不修改原数组', () => {
    const allowed = new Set(['/admin/course-stat'])
    const filtered = filterEmsMenus(menus, (path) => allowed.has(path), {
      alwaysVisiblePaths: ['/'],
    })

    expect(filtered).toEqual([
      { path: '/', title: '首页', icon: 'home' },
      {
        path: '/admin',
        title: '教学评价',
        children: [{ path: '/admin/course-stat', title: '评教结果', icon: 'chart' }],
      },
    ])
    expect(menus[1].children).toHaveLength(2)
  })

  it('permissionPaths 只负责显示菜单，不改变菜单导航路径', () => {
    const menu = [{ path: '/exam', title: '考试' }]
    const filtered = filterEmsMenus(menu, (path) => path === '/exam-archive', {
      permissionPaths: { '/exam': ['/exam-status', '/exam-archive'] },
    })

    expect(filtered).toEqual([{ path: '/exam', title: '考试' }])
  })

  it('菜单自身无权限时可落到第一个有权限的别名来源', () => {
    const filtered = filterEmsMenus(menus, (path) => path === '/admin/final-comment', {
      aliases: { '/admin/final-comment': '/admin/feedback' },
    })

    expect(filtered).toEqual([
      {
        path: '/admin',
        title: '教学评价',
        children: [{ path: '/admin/final-comment', title: '文字评教' }],
      },
    ])
  })

  it('菜单自身有权限时优先保留原路径', () => {
    const filtered = filterEmsMenus(menus, (path) => ['/admin/feedback', '/admin/final-comment'].includes(path), {
      aliases: { '/admin/final-comment': '/admin/feedback' },
    })

    expect(filtered[0].children?.[0].path).toBe('/admin/feedback')
  })
})

describe('resolveEmsActiveMenuPath', () => {
  it('按菜单叶子、别名、权限候选和最长子路由前缀解析高亮项', () => {
    const options = {
      aliases: { '/admin/final-comment': '/admin/feedback' },
      permissionPaths: { '/exam': ['/exam-status', '/exam-archive'] },
    }

    expect(resolveEmsActiveMenuPath(menus, '/admin/course-stat')).toBe('/admin/course-stat')
    expect(resolveEmsActiveMenuPath(menus, '/admin/course-stat/info?x=1')).toBe('/admin/course-stat')
    expect(resolveEmsActiveMenuPath(menus, '/admin/final-comment', options)).toBe('/admin/feedback')
    expect(resolveEmsActiveMenuPath(menus, '/exam-archive/123', options)).toBe('/exam')
    expect(resolveEmsActiveMenuPath(menus, '/unknown')).toBe('/unknown')
  })

  it('别名支持子路由前缀归并', () => {
    const courseMenu = [{ path: '/courses', title: '课表' }]
    expect(
      resolveEmsActiveMenuPath(courseMenu, '/clazz/123', {
        aliases: { '/clazz': '/courses', '/course': '/courses' },
      }),
    ).toBe('/courses')
  })

  it('收集菜单叶子时只包含实际可导航项', () => {
    expect(collectEmsMenuLeaves(menus).map((item) => item.path)).toEqual([
      '/',
      '/admin/course-stat',
      '/admin/feedback',
      '/setting/questionnaire',
      '/exam',
    ])
  })
})
