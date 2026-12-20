/**
 * 通用 UI 工具：HTML 转义、时间格式化、徽标、加载/空/错误状态、Toast 与工单卡片。
 */

import {
  AI_MODE_LABEL,
  AI_MODE_TONE,
  CATEGORY_LABEL,
  PRIORITY_LABEL,
  RISK_LABEL,
  STATUS_LABEL,
  STATUS_TONE,
} from '../constants.js';

/**
 * 转义用户输入，所有插入 HTML 的动态文本都必须经过它。
 * @param {*} value 任意值
 * @returns {string} 安全字符串
 */
export function escapeHtml(value) {
  if (value === null || value === undefined) {
    return '';
  }
  return String(value).replace(/[&<>"']/g, (char) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;',
  }[char]));
}

/**
 * 将 ISO 时间格式化为本地可读时间。
 * @param {string} value ISO 8601 字符串
 * @returns {string} 格式化时间或占位符
 */
export function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return '—';
  }
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

/** 渲染一个带色调的徽标。 */
export function badge(label, tone = 'neutral') {
  return `<span class="badge badge-${tone}">${escapeHtml(label)}</span>`;
}

/** 工单状态徽标。 */
export function statusBadge(status) {
  if (!status) {
    return '';
  }
  return badge(STATUS_LABEL[status] || status, STATUS_TONE[status] || 'neutral');
}

/** AI 模式徽标（LLM / MOCK / FALLBACK）。 */
export function aiModeBadge(mode) {
  if (!mode) {
    return '';
  }
  return badge(AI_MODE_LABEL[mode] || mode, AI_MODE_TONE[mode] || 'neutral');
}

/** 渲染加载状态。 */
export function showLoading(container, text = '加载中…') {
  container.innerHTML = `
    <div class="state-block">
      <span class="spinner"></span>
      <p>${escapeHtml(text)}</p>
    </div>`;
}

/** 渲染空状态。 */
export function showEmpty(container, title, description = '') {
  container.innerHTML = `
    <div class="state-block">
      <p class="state-title">${escapeHtml(title)}</p>
      ${description ? `<p class="muted">${escapeHtml(description)}</p>` : ''}
    </div>`;
}

/**
 * 渲染错误状态，可选重试回调。
 * @param {HTMLElement} container
 * @param {Error} error
 * @param {() => void} [onRetry]
 */
export function showError(container, error, onRetry) {
  const message = error?.message || '发生未知错误，请稍后重试。';
  container.innerHTML = `
    <div class="state-block state-error">
      <p class="state-title">操作失败</p>
      <p class="muted">${escapeHtml(message)}</p>
      <button class="btn btn-primary" type="button" data-retry>重试</button>
    </div>`;

  const retryButton = container.querySelector('[data-retry]');
  if (retryButton) {
    retryButton.addEventListener('click', () => {
      if (typeof onRetry === 'function') {
        onRetry();
      } else {
        window.location.reload();
      }
    });
  }
}

/** 全局 Toast 容器（单例）。 */
let toastStack = null;

/**
 * 弹出轻提示。
 * @param {string} message 文案
 * @param {'info'|'success'|'warn'|'error'} [tone] 色调
 */
export function toast(message, tone = 'info') {
  if (!toastStack) {
    toastStack = document.createElement('div');
    toastStack.className = 'toast-stack';
    document.body.appendChild(toastStack);
  }

  const item = document.createElement('div');
  item.className = `toast toast-${tone}`;
  item.textContent = message;
  toastStack.appendChild(item);

  window.setTimeout(() => {
    item.classList.add('toast-out');
    window.setTimeout(() => item.remove(), 220);
  }, 3600);
}

/** 设置单个字段的错误提示。 */
export function fieldError(form, name, message) {
  const target = form.querySelector(`[data-error="${name}"]`);
  if (!target) {
    return;
  }
  target.textContent = message || '';
  target.hidden = !message;
}

/** 清空表单内所有字段错误。 */
export function clearFieldErrors(form) {
  form.querySelectorAll('[data-error]').forEach((node) => {
    node.hidden = true;
    node.textContent = '';
  });
}

/**
 * 将后端 fieldErrors 映射到表单字段提示。
 * @param {HTMLFormElement} form
 * @param {Record<string, string>} fieldErrors
 */
export function applyFieldErrors(form, fieldErrors = {}) {
  clearFieldErrors(form);
  Object.entries(fieldErrors || {}).forEach(([name, message]) => {
    fieldError(form, name, message);
  });
}

/**
 * 渲染工单摘要卡片（链接到详情页）。
 * @param {object} ticket TicketSummary / TicketDetail
 * @param {{showSubmitter?: boolean}} [options]
 */
export function ticketCard(ticket, { showSubmitter = true } = {}) {
  const meta = [
    statusBadge(ticket.status),
    ticket.category ? badge(CATEGORY_LABEL[ticket.category] || ticket.category, 'neutral') : '',
    ticket.priority ? badge(`优先级 ${PRIORITY_LABEL[ticket.priority] || ticket.priority}`, 'neutral') : '',
    ticket.riskLevel ? badge(`风险 ${RISK_LABEL[ticket.riskLevel] || ticket.riskLevel}`, 'neutral') : '',
    aiModeBadge(ticket.aiMode),
  ].filter(Boolean).join('');

  return `
    <a class="ticket-card" href="#/tickets/${ticket.id}">
      <div class="ticket-card-main">
        <p class="ticket-title">${escapeHtml(ticket.title)}</p>
        <div class="badge-row">${meta}</div>
      </div>
      <div class="ticket-card-side">
        ${showSubmitter && ticket.submittedBy ? `<span class="muted small">${escapeHtml(ticket.submittedBy.displayName)}</span>` : ''}
        <span class="muted small">${formatDateTime(ticket.createdAt)}</span>
      </div>
    </a>`;
}
