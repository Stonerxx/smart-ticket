/**
 * 管理员待审批队列：只展示 PENDING_APPROVAL 工单，点击进入详情完成审批。
 */

import { api } from '../api/endpoints.js';
import {
  showEmpty,
  showError,
  showLoading,
  ticketCard,
} from '../components/ui.js';

export default {
  /**
   * @param {HTMLElement} root 视图容器
   */
  async render(root) {
    root.innerHTML = `
      <div class="page-head">
        <div>
          <h1>待审批队列</h1>
          <p class="muted">仅待审批（PENDING_APPROVAL）状态可处理；审批决定会写入审计时间线并通知提交人。</p>
        </div>
      </div>
      <div id="queue"></div>`;

    const container = root.querySelector('#queue');
    showLoading(container, '正在加载待审批工单…');

    try {
      const tickets = await api.listTickets('PENDING_APPROVAL');
      if (!tickets.length) {
        showEmpty(container, '暂无待审批工单', '员工提交工单后会自动出现在这里。');
        return;
      }
      container.innerHTML = `
        <p class="muted small">共 ${tickets.length} 张待审批工单</p>
        <div class="ticket-list">
          ${tickets.map((ticket) => ticketCard(ticket)).join('')}
        </div>`;
    } catch (error) {
      showError(container, error, () => this.render(root));
    }
  },
};
