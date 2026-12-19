import { isSameOrChildRoute, normalizeEmsRoutePath } from './routePath'

/**
 * 权限菜单通用工具。
 *
 * 菜单数据（路径、标题、图标、分组）由各应用维护；这里只提供按权限过滤、
 * 活动菜单解析等通用逻辑，并兼容应用自定义的路由别名或权限候选路径。
 */

export interface EmsPermissionMenuItem {
  path?: string
  children?: readonly EmsPermissionMenuItem[]
}

export type EmsMenuAccess = (path: string) => boolean

export interface EmsMenuOptions {
  /**
   * 路由别名，key 为实际页面路由，value 为对应菜单叶子路径。
   * 如果菜单自身路径无权限，但某个别名来源有权限，菜单项会改用该来源路径。
   */
  aliases?: Readonly<Record<string, string>>
  /**
   * 菜单叶子路径 → 额外权限候选路径。
   * 任一候选路径有权限即显示菜单，但保持菜单自身的导航路径不变。
   */
  permissionPaths?: Readonly<Record<string, readonly string[]>>
  /** 始终显示的菜单路径（如应用首页），默认不特殊处理。 */
  alwaysVisiblePaths?: readonly string[]
}

interface ResolvedMenuOptions {
  aliasSources: Map<string, string[]>
  permissionPaths: Map<string, readonly string[]>
  alwaysVisible: Set<string>
}

function resolveMenuOptions(options: EmsMenuOptions): ResolvedMenuOptions {
  const aliasSources = new Map<string, string[]>()
  for (const [source, target] of Object.entries(options.aliases ?? {})) {
    const key = normalizeEmsRoutePath(target)
    const sources = aliasSources.get(key) ?? []
    sources.push(source)
    aliasSources.set(key, sources)
  }

  const permissionPaths = new Map<string, readonly string[]>()
  for (const [path, candidates] of Object.entries(options.permissionPaths ?? {})) {
    permissionPaths.set(normalizeEmsRoutePath(path), candidates)
  }

  return {
    aliasSources,
    permissionPaths,
    alwaysVisible: new Set((options.alwaysVisiblePaths ?? []).map(normalizeEmsRoutePath)),
  }
}

function filterItems<T extends EmsPermissionMenuItem>(
  menus: readonly T[],
  canAccess: EmsMenuAccess,
  options: ResolvedMenuOptions,
): T[] {
  const visible: T[] = []
  for (const item of menus) {
    if (item.children && item.children.length > 0) {
      const children = filterItems(item.children as readonly T[], canAccess, options)
      if (children.length > 0) visible.push({ ...item, children } as T)
      continue
    }

    const rawPath = item.path?.trim()
    if (!rawPath) continue
    const normalized = normalizeEmsRoutePath(rawPath)
    if (options.alwaysVisible.has(normalized)) {
      visible.push({ ...item } as T)
      continue
    }

    const permissionCandidates = options.permissionPaths.get(normalized)
    if (permissionCandidates?.some((candidate) => canAccess(candidate))) {
      visible.push({ ...item } as T)
      continue
    }

    if (canAccess(rawPath)) {
      visible.push({ ...item } as T)
      continue
    }

    const aliasSource = options.aliasSources.get(normalized)?.find((source) => canAccess(source))
    if (aliasSource) visible.push({ ...item, path: aliasSource } as T)
  }
  return visible
}

/** 按权限过滤菜单；分组在没有任何可见子项时一并隐藏。 */
export function filterEmsMenus<T extends EmsPermissionMenuItem>(
  menus: readonly T[],
  canAccess: EmsMenuAccess,
  options: EmsMenuOptions = {},
): T[] {
  return filterItems(menus, canAccess, resolveMenuOptions(options))
}

/** 收集菜单树中的所有叶子项。 */
export function collectEmsMenuLeaves<T extends EmsPermissionMenuItem>(menus: readonly T[]): T[] {
  const leaves: T[] = []
  for (const item of menus) {
    if (item.children && item.children.length > 0) {
      leaves.push(...collectEmsMenuLeaves(item.children as readonly T[]))
    } else if (item.path) {
      leaves.push(item)
    }
  }
  return leaves
}

/** 根据当前路由解析应高亮的菜单叶子路径。 */
export function resolveEmsActiveMenuPath<T extends EmsPermissionMenuItem>(
  menus: readonly T[],
  routePath: string,
  options: Pick<EmsMenuOptions, 'aliases' | 'permissionPaths'> = {},
): string {
  const normalized = normalizeEmsRoutePath(routePath)
  const leafPaths = collectEmsMenuLeaves(menus)
    .map((item) => normalizeEmsRoutePath(item.path as string))
  const leafPathSet = new Set(leafPaths)
  if (leafPathSet.has(normalized)) return normalized

  let aliasMatch = ''
  let aliasLength = -1
  for (const [source, target] of Object.entries(options.aliases ?? {})) {
    const sourcePath = normalizeEmsRoutePath(source)
    const targetPath = normalizeEmsRoutePath(target)
    if (
      sourcePath.length > aliasLength
      && isSameOrChildRoute(normalized, sourcePath)
      && leafPathSet.has(targetPath)
    ) {
      aliasMatch = targetPath
      aliasLength = sourcePath.length
    }
  }
  if (aliasMatch) return aliasMatch

  let permissionMatch = ''
  let permissionLength = -1
  for (const [menuPath, candidates] of Object.entries(options.permissionPaths ?? {})) {
    const menuLeaf = normalizeEmsRoutePath(menuPath)
    if (!leafPathSet.has(menuLeaf)) continue
    for (const candidate of candidates) {
      const candidatePath = normalizeEmsRoutePath(candidate)
      if (candidatePath.length > permissionLength && isSameOrChildRoute(normalized, candidatePath)) {
        permissionMatch = menuLeaf
        permissionLength = candidatePath.length
      }
    }
  }
  if (permissionMatch) return permissionMatch

  const matched = leafPaths
    .filter((leaf) => isSameOrChildRoute(normalized, leaf))
    .sort((left, right) => right.length - left.length)[0]
  return matched ?? normalized
}
