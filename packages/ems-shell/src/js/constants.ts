/** sessionStorage 键：嵌入工作台 iframe/wujie 多标签快照 */
export const NAV_TABS_SESSION_KEY = 'beangle.ems.nav_tabs';

/** 契约前缀：Wujie 子应用权限会话缓存（@beangle/ems-app createEmsPermissions 写入；变更需两端同步） */
export const EMS_PERMISSIONS_SESSION_KEY_PREFIX = 'beangle.ems.session.permissions';

/** localStorage 键：导航栏与外观偏好 */
export const NAV_STICKY_HEADER_STORAGE_KEY = 'beangle.ems.nav_sticky_header';
/** localStorage：工作台多标签（true）/ 单槽（false）；缺省为多标签 */
export const NAV_MULTI_TAB_STORAGE_KEY = 'beangle.ems.multi_tab';
/** localStorage 前缀：跨应用 UI 偏好（退出登录时保留） */
export const BEANGLE_UI_STORAGE_PREFIX = 'beangle.ui.';
/** localStorage：门户主题色板（JSON：primaryColor 等） */
export const THEME_STORAGE_KEY = 'beangle.ui.theme';
/** localStorage：与 @beangle/bui-vue / 微应用共享的 light|dark */
export const THEME_MODE_STORAGE_KEY = 'beangle.ui.theme-mode';
/** localStorage：与 @beangle/bui-vue / 微应用共享的 zh-CN|en-US */
export const LOCALE_STORAGE_KEY = 'beangle.ui.locale';
/** localStorage：与微应用共享的根字号档位 small|medium|large */
export const FONT_SIZE_STORAGE_KEY = 'beangle.ui.font-size';
/** 同页通知：镜像 bui-vue CustomEvent 名 */
export const THEME_MODE_CHANGE_EVENT = 'beangle.ui.themechange';
export const LOCALE_CHANGE_EVENT = 'beangle.ui.localechange';
export const FONT_SIZE_CHANGE_EVENT = 'beangle.ui.fontsizechange';

/** localStorage 前缀：业务 context 查询条件等（切换 profile 时清除） */
export const EMS_CONTEXT_STORAGE_PREFIX = 'beangle.ems.context.';

/** 菜单 data-open-mode / 工作台快照 tab.openMode */
export const NAV_OPENMODE_AJAX = 'ajax';
export const NAV_OPENMODE_IFRAME = 'iframe';
export const NAV_OPENMODE_WUJIE = 'wujie';

/** 多标签工作台：常驻首页标签 id */
export const NAV_WORKSPACE_HOME_TAB_ID = 'ems_tab_home';

/** 布局断点：与 ems-shell.css、pushmenu 一致，<992px 为滑出式侧栏 */
export const EMS_LAYOUT_MOBILE_MAX_WIDTH = 991.98;
