/**
 * 应用外壳：登录页独立布局，登录后为“顶栏 + 侧边导航 + 内容区”。
 * 布局订阅全局状态，实时更新未读通知徽标。
 */

import { getState, subscribe } from '../state/store.js';
import { logout } from '../state/session.js';
import { ROLE_LABEL } from '../constants.js';
import { escapeHtml, toast } from './ui.js';

let unsubscribeStore = null;

/**
 * 挂载未登录布局（左侧品牌介绍 + 右侧登录表单）。
 * @param {HTMLElement} root #app 容器
 * @returns {HTMLElement} 视图容器
 */
export function mountAuthLayout(root) {
  teardown();
  root.innerHTML = `
    <div class="auth-layout">
      <aside class="auth-aside">
        <div>
          <p class="eyebrow">CST3492 · Assignment B</p>
          <h1>SmartTicket</h1>
          <p class="auth-lead">AI 辅助的智能工单与审批协同平台：员工提交工单，AI 给出分类与风险提示，管理员人工复核决策。</p>
        </div>
        <ul class="auth-points">
          <li>同源 SPA，基于 Session Cookie 鉴权</li>
          <li>AI 结果仅作辅助，需人工复核</li>
          <li>审批动作写入审计时间线与站内通知</li>
        </ul>
      </aside>
      <section class="auth-panel" id="view-root"></section>
    </div>`;
  return root.querySelector('#view-root');
}

/**
 * 挂载登录后布局。
 * @param {HTMLElement} root #app 容器
 * @returns {HTMLElement} 视图容器
 */
export function mountShell(root) {
  teardown();
  const { user } = getState();

  root.innerHTML = `
    <div class="shell">
      <header class="topbar">
        <div class="brand">
          <span class="brand-mark">ST</span>
          <span class="brand-name">SmartTicket</span>
        </div>
        <div class="topbar-actions">
          <a class="btn btn-ghost" href="/swagger-ui/" target="_blank" rel="noopener">API 文档</a>
          <a class="notice-link" href="#/notifications" data-nav="/notifications">
            通知
            <span class="badge badge-danger" id="unread-badge" hidden>0</span>
          </a>
          <div class="user-chip">
            <span class="avatar">${escapeHtml((user?.displayName || '?').slice(0, 1))}</span>
            <span class="user-meta">
              <strong>${escapeHtml(user?.displayName || '')}</strong>
              <small>${escapeHtml(ROLE_LABEL[user?.role] || '')}</small>
            </span>
          </div>
          <button class="btn btn-ghost" type="button" id="logout-btn">退出</button>
        </div>
      </header>
      <aside class="sidebar" id="sidebar"></aside>
      <main class="content" id="view-root"></main>
    </div>`;

  renderSidebar(user);
  bindLogout();
  updateUnreadBadge(getState().unreadCount);
  unsubscribeStore = subscribe((state) => updateUnreadBadge(state.unreadCount));

  return root.querySelector('#view-root');
}

/**
 * 根据当前路径高亮侧边导航。
 * @param {string} path 例如 /tickets/1
 */
export function markActiveNav(path) {
  document.querySelectorAll('[data-nav]').forEach((link) => {
    const target = link.getAttribute('data-nav');
    const active = target === '/tickets'
      ? (path === '/tickets' || path.startsWith('/tickets/'))
      : path === target;
    link.classList.toggle('is-active', active);
  });
}

/** 解除布局订阅，避免重复挂载时回调叠加。 */
export function teardown() {
  if (unsubscribeStore) {
    unsubscribeStore();
    unsubscribeStore = null;
  }
}

/** 按角色渲染侧边导航。 */
function renderSidebar(user) {
  const links = user?.role === 'ADMIN'
    ? [['/admin', '待审批队列'], ['/tickets', '全部工单']]
    : [['/employee', '员工工作台'], ['/tickets', '我的工单']];
  links.push(['/notifications', '通知中心']);

  const sidebar = document.getElementById('sidebar');
  if (!sidebar) {
    return;
  }
  sidebar.innerHTML = links
    .map(([path, label]) => `<a class="nav-link" data-nav="${path}" href="#${path}">${label}</a>`)
    .join('');
}

/** 绑定退出登录。 */
function bindLogout() {
  const button = document.getElementById('logout-btn');
  if (!button) {
    return;
  }
  button.addEventListener('click', async () => {
    button.disabled = true;
    await logout();
    toast('已退出登录。', 'success');
    window.location.hash = '#/login';
  });
}

/** 更新顶栏未读徽标。 */
function updateUnreadBadge(count) {
  const badgeEl = document.getElementById('unread-badge');
  if (!badgeEl) {
    return;
  }
  if (count > 0) {
    badgeEl.hidden = false;
    badgeEl.textContent = String(count);
  } else {
    badgeEl.hidden = true;
  }
}
