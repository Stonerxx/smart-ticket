/**
 * 轻量 hash 路由。
 * 使用 hash 而非 history，避免 WildFly 静态资源需要额外配置服务端 fallback；
 * 刷新任何 #/xxx 都会回到 index.html 并由前端重新渲染。
 */

import { getState } from '../state/store.js';
import { homePath } from '../constants.js';
import {
  markActiveNav,
  mountAuthLayout,
  mountShell,
  teardown,
} from '../components/layout.js';
import { showError, toast } from '../components/ui.js';
import LoginView from '../views/login.js';
import EmployeeView from '../views/employee.js';
import TicketsView from '../views/tickets.js';
import TicketDetailView from '../views/ticket-detail.js';
import AdminView from '../views/admin.js';
import NotificationsView from '../views/notifications.js';

const routes = [
  { path: '/employee', title: '员工工作台', roles: ['EMPLOYEE'], view: EmployeeView },
  { path: '/tickets', title: '工单列表', roles: ['EMPLOYEE', 'ADMIN'], view: TicketsView },
  { path: '/tickets/:id', title: '工单详情', roles: ['EMPLOYEE', 'ADMIN'], view: TicketDetailView },
  { path: '/admin', title: '待审批队列', roles: ['ADMIN'], view: AdminView },
  { path: '/notifications', title: '通知中心', roles: ['EMPLOYEE', 'ADMIN'], view: NotificationsView },
];

let appRoot = null;
let shellReady = false;

/**
 * 初始化路由并渲染当前地址。
 * @param {HTMLElement} root #app 容器
 */
export function initRouter(root) {
  appRoot = root;
  window.addEventListener('hashchange', renderCurrent);
  renderCurrent();
}

/** 主动重新渲染当前地址（会话失效等场景使用）。 */
export function rerender() {
  renderCurrent();
}

/** 读取当前 hash 路径，例如 '#/tickets/1' -> '/tickets/1'。 */
export function currentPath() {
  const raw = window.location.hash.replace(/^#/, '');
  return raw || '/';
}

/** 修改地址：replace=true 时使用 replaceState，避免污染浏览器历史。 */
function navigate(path, replace = false) {
  if (replace) {
    window.history.replaceState(null, '', `#${path}`);
  } else {
    window.location.hash = `#${path}`;
  }
}

/** 渲染当前地址对应的页面。 */
function renderCurrent() {
  if (!appRoot) {
    return;
  }

  const path = currentPath();
  const user = getState().user;

  // 根路径/空 hash：按登录状态分流。
  if (path === '/') {
    navigate(user ? homePath(user.role) : '/login', true);
    renderCurrent();
    return;
  }

  // 登录页：已登录用户直接回到自己的工作台。
  if (path === '/login') {
    if (user) {
      navigate(homePath(user.role), true);
      renderCurrent();
      return;
    }
    shellReady = false;
    const viewRoot = mountAuthLayout(appRoot);
    document.title = '登录 · SmartTicket';
    runView(LoginView, viewRoot, {});
    return;
  }

  // 未登录访问受保护页面：跳转登录页。
  if (!user) {
    navigate('/login', true);
    renderCurrent();
    return;
  }

  const matched = matchRoute(path);
  if (!matched) {
    navigate(homePath(user.role), true);
    renderCurrent();
    return;
  }

  const { route, params } = matched;
  if (route.roles && !route.roles.includes(user.role)) {
    toast('当前角色无权访问该页面。', 'warn');
    navigate(homePath(user.role), true);
    renderCurrent();
    return;
  }

  const viewRoot = ensureShell();
  document.title = `${route.title} · SmartTicket`;
  markActiveNav(path);
  window.scrollTo({ top: 0 });
  runView(route.view, viewRoot, { params });
}

/** 确保应用外壳已挂载，返回视图容器。 */
function ensureShell() {
  if (!shellReady) {
    teardown();
    mountShell(appRoot);
    shellReady = true;
  }
  const viewRoot = document.getElementById('view-root');
  return viewRoot;
}

/** 执行视图渲染，捕获异步异常并展示错误状态。 */
function runView(view, container, context) {
  container.innerHTML = '';
  Promise.resolve()
    .then(() => view.render(container, context))
    .catch((error) => {
      console.error('视图渲染失败', error);
      showError(container, error);
    });
}

/** 按模式匹配路由，支持 /tickets/:id 形式的动态段。 */
function matchRoute(path) {
  for (const route of routes) {
    const params = matchPattern(route.path, path);
    if (params) {
      return { route, params };
    }
  }
  return null;
}

function matchPattern(pattern, path) {
  const patternParts = pattern.split('/').filter(Boolean);
  const pathParts = path.split('/').filter(Boolean);
  if (patternParts.length !== pathParts.length) {
    return null;
  }
  const params = {};
  for (let index = 0; index < patternParts.length; index += 1) {
    const part = patternParts[index];
    if (part.startsWith(':')) {
      params[part.slice(1)] = decodeURIComponent(pathParts[index]);
    } else if (part !== pathParts[index]) {
      return null;
    }
  }
  return params;
}
