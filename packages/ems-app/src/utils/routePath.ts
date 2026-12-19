/** 规范化前端路由：去掉 query/hash 与尾部斜杠，并保证以 `/` 开头。 */
export function normalizeEmsRoutePath(rawPath: string): string {
  const pathOnly = rawPath.split(/[?#]/, 1)[0]?.trim() ?? ''
  if (!pathOnly) return '/'
  const prefixed = pathOnly.startsWith('/') ? pathOnly : `/${pathOnly}`
  return prefixed.length > 1 ? prefixed.replace(/\/+$/, '') : prefixed
}

export function isSameOrChildRoute(path: string, parent: string): boolean {
  return path === parent || path.startsWith(`${parent}/`)
}
