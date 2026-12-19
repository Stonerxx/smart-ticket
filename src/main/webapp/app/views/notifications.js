/**
 * 通知中心：展示当前用户通知，支持标记已读。
 * 通知接口尚未实现时自动回退 mock，并在页面上明确标注。
 */

import { api } from '../api/endpoints.js';
import { isMocked } from '../api/client.js';
import { refreshNotifications } from '../state/session.js';
import {
  escapeHtml,
  formatDateTime,
  showEmpty,
  showError,
  showLoading,
  toast,
} from '../components/ui.js';

export default {
  /**
   * @param {HTMLElement} root 视图容器
   */
  async render(root) {
    root.innerHTML = `
      <div class="page-head">
        <div>
          <h1>通知中心</h1>
          <p class="muted">新工单提醒与审批结果会显示在这里。</p>
        </div>
      </div>
      <div id="notice-list"></div>`;

    await load(root);
  },
};

/** 加载通知列表。 */
async function load(root) {
  const container = root.querySelector('#notice-list');
  showLoading(container, '正在加载通知…');

  try {
    const items = await api.listNotifications();
    const mocked = isMocked('/notifications');

    if (!items.length) {
      showEmpty(container, '暂无通知', '提交或审批工单后会产生通知。');
      return;
    }

    container.innerHTML = `
      ${mocked ? '<p class="notice notice-mock">通知接口尚未由后端实现，当前展示演示数据（已标注 mock）。</p>' : ''}
      <ul class="notice-list">
        ${items.map((item) => noticeItem(item)).join('')}
      </ul>`;

    container.querySelectorAll('[data-read]').forEach((button) => {
      button.addEventListener('click', async () => {
        const id = button.getAttribute('data-read');
        button.disabled = true;
        try {
          await api.markNotificationRead(id);
          await refreshNotifications();
          toast('已标记为已读。', 'success');
          await load(root);
        } catch (error) {
          button.disabled = false;
          toast(error?.message || '操作失败，请稍后重试。', 'error');
        }
      });
    });
  } catch (error) {
    showError(container, error, () => load(root));
  }
}

/** 单条通知。 */
function noticeItem(item) {
  return `
    <li class="notice-item${item.read ? '' : ' is-unread'}">
      <div>
        <p class="notice-message">${escapeHtml(item.message)}</p>
        <p class="muted small">${formatDateTime(item.createdAt)}</p>
      </div>
      ${item.read
        ? '<span class="muted small">已读</span>'
        : `<button class="btn btn-ghost" type="button" data-read="${item.id}">标记已读</button>`}
    </li>`;
}
