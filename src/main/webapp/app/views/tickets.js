/**
 * 工单列表：员工只看自己的，管理员看全部；支持按状态筛选。
 */

import { api } from '../api/endpoints.js';
import { getState } from '../state/store.js';
import { showEmpty, showError, showLoading, ticketCard } from '../components/ui.js';

const FILTERS = [
  { value: '', label: '全部' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
];

export default {
  /**
   * @param {HTMLElement} root 视图容器
   */
  async render(root) {
    const isAdmin = getState().user?.role === 'ADMIN';

    root.innerHTML = `
      <div class="page-head">
        <div>
          <h1>${isAdmin ? '全部工单' : '我的工单'}</h1>
          <p class="muted">${isAdmin ? '管理员可查看所有员工提交的工单。' : '这里只显示由你提交的工单。'}</p>
        </div>
      </div>
      <div class="filter-row" id="status-filter">
        ${FILTERS.map((filter) => `
          <button class="filter-chip${filter.value === '' ? ' is-active' : ''}" type="button" data-status="${filter.value}">
            ${filter.label}
          </button>`).join('')}
      </div>
      <div id="ticket-list"></div>`;

    const listContainer = root.querySelector('#ticket-list');

    root.querySelectorAll('.filter-chip').forEach((chip) => {
      chip.addEventListener('click', () => {
        root.querySelectorAll('.filter-chip').forEach((item) => {
          item.classList.toggle('is-active', item === chip);
        });
        load(listContainer, chip.getAttribute('data-status'), isAdmin);
      });
    });

    load(listContainer, '', isAdmin);
  },
};

/** 按状态加载工单列表。 */
async function load(container, status, isAdmin) {
  showLoading(container, '正在加载工单…');

  try {
    const tickets = await api.listTickets(status);
    if (!tickets.length) {
      showEmpty(
        container,
        '没有符合条件的工单',
        status ? '换一个状态筛选试试。' : '提交工单后会显示在这里。',
      );
      return;
    }
    container.innerHTML = `
      <div class="ticket-list">
        ${tickets.map((ticket) => ticketCard(ticket, { showSubmitter: isAdmin })).join('')}
      </div>`;
  } catch (error) {
    showError(container, error, () => load(container, status, isAdmin));
  }
}
