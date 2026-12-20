/**
 * 员工工作台：提交工单 + 最近工单列表。
 * 提交成功后跳转详情页；AI 降级时给出明确提示。
 */

import { api } from '../api/endpoints.js';
import {
  applyFieldErrors,
  clearFieldErrors,
  fieldError,
  showEmpty,
  showError,
  showLoading,
  ticketCard,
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
          <h1>员工工作台</h1>
          <p class="muted">提交工单后，系统会生成 AI 分类、摘要与风险提示，并进入管理员审批队列。</p>
        </div>
      </div>

      <section class="card">
        <h2>提交新工单</h2>
        <form id="ticket-form" class="form" novalidate>
          <label class="field">
            <span>标题</span>
            <input name="title" maxlength="120" required placeholder="一句话说明你的需求，例如：VPN 无法连接">
          </label>
          <p class="field-error" data-error="title" hidden></p>

          <label class="field">
            <span>描述</span>
            <textarea name="description" rows="5" maxlength="4000" required placeholder="补充背景、影响范围与期望结果"></textarea>
          </label>
          <p class="field-error" data-error="description" hidden></p>

          <div class="form-actions">
            <span class="muted small" id="char-hint">0 / 4000</span>
            <button class="btn btn-primary" type="submit">提交工单</button>
          </div>
        </form>
      </section>

      <section class="card">
        <div class="card-head">
          <h2>我的工单</h2>
          <a class="small" href="#/tickets">查看全部</a>
        </div>
        <div id="recent-tickets"></div>
      </section>`;

    const form = root.querySelector('#ticket-form');
    const description = form.description;
    const charHint = root.querySelector('#char-hint');

    description.addEventListener('input', () => {
      charHint.textContent = `${description.value.length} / 4000`;
    });

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearFieldErrors(form);

      const title = form.title.value.trim();
      const text = form.description.value.trim();

      if (!title) {
        fieldError(form, 'title', '标题不能为空。');
        return;
      }
      if (title.length > 120) {
        fieldError(form, 'title', '标题不能超过 120 个字符。');
        return;
      }
      if (!text) {
        fieldError(form, 'description', '描述不能为空。');
        return;
      }
      if (text.length > 4000) {
        fieldError(form, 'description', '描述不能超过 4000 个字符。');
        return;
      }

      const submitButton = form.querySelector('button[type="submit"]');
      submitButton.disabled = true;
      submitButton.textContent = '提交中…';

      try {
        const ticket = await api.createTicket({ title, description: text });
        toast(
          ticket.aiMode === 'FALLBACK'
            ? '工单已提交；AI 服务不可用，已使用规则降级结果。'
            : '工单已提交，AI 评估完成。',
          'success',
        );
        window.location.hash = `#/tickets/${ticket.id}`;
      } catch (error) {
        if (error?.fieldErrors && Object.keys(error.fieldErrors).length > 0) {
          applyFieldErrors(form, error.fieldErrors);
          toast('请检查表单中的错误提示。', 'warn');
        } else {
          toast(error?.message || '提交失败，请稍后重试。', 'error');
        }
        submitButton.disabled = false;
        submitButton.textContent = '提交工单';
      }
    });

    loadRecent(root);
  },
};

/** 加载最近 5 张工单。 */
async function loadRecent(root) {
  const container = root.querySelector('#recent-tickets');
  showLoading(container, '正在加载工单…');

  try {
    const tickets = await api.listTickets();
    if (!tickets.length) {
      showEmpty(container, '还没有工单', '提交第一张工单后，这里会显示它的审批进度。');
      return;
    }
    container.innerHTML = `
      <div class="ticket-list">
        ${tickets.slice(0, 5).map((ticket) => ticketCard(ticket, { showSubmitter: false })).join('')}
      </div>`;
  } catch (error) {
    showError(container, error, () => loadRecent(root));
  }
}
