/**
 * 工单详情：工单信息、AI 评估结果、人工审批面板与审计时间线。
 * 审计接口未实现时自动回退 mock，并在页面上明确标注。
 */

import { api } from '../api/endpoints.js';
import { isMocked } from '../api/client.js';
import { getState } from '../state/store.js';
import {
  ACTION_LABEL,
  CATEGORY_LABEL,
  DECISION_LABEL,
  PRIORITY_LABEL,
  RISK_LABEL,
} from '../constants.js';
import {
  aiModeBadge,
  badge,
  escapeHtml,
  formatDateTime,
  showEmpty,
  showError,
  showLoading,
  statusBadge,
  toast,
} from '../components/ui.js';

export default {
  /**
   * @param {HTMLElement} root 视图容器
   * @param {{params: {id: string}}} context 路由参数
   */
  async render(root, context) {
    await loadTicket(root, context.params.id);
  },
};

/** 加载并渲染工单详情。 */
async function loadTicket(root, ticketId) {
  showLoading(root, '正在加载工单详情…');

  let ticket;
  try {
    ticket = await api.getTicket(ticketId);
  } catch (error) {
    showError(root, error, () => loadTicket(root, ticketId));
    return;
  }

  const user = getState().user;
  root.innerHTML = renderDetail(ticket, user);
  bindDecision(root, ticket);
  loadAudit(root, ticket);
}

/** 渲染详情主体。 */
function renderDetail(ticket, user) {
  const aiFieldsMissing = !ticket.category
    && !ticket.priority
    && !ticket.riskLevel
    && !ticket.summary
    && !ticket.suggestion;
  const backHref = user?.role === 'ADMIN' ? '#/admin' : '#/tickets';

  return `
    <a class="back-link" href="${backHref}">← 返回列表</a>

    <div class="page-head">
      <div>
        <h1>${escapeHtml(ticket.title)}</h1>
        <p class="muted small">
          工单 #${ticket.id} · 提交人 ${escapeHtml(ticket.submittedBy?.displayName || '—')}
          · ${formatDateTime(ticket.createdAt)}
        </p>
      </div>
      <div class="badge-row">
        ${statusBadge(ticket.status)}
        ${aiModeBadge(ticket.aiMode)}
      </div>
    </div>

    <section class="card">
      <h2>工单描述</h2>
      <p class="pre-wrap">${escapeHtml(ticket.description)}</p>
    </section>

    <section class="card ai-panel">
      <div class="card-head">
        <h2>AI 评估</h2>
        <div class="badge-row">
          ${aiModeBadge(ticket.aiMode)}
          ${ticket.aiModel ? badge(ticket.aiModel, 'neutral') : ''}
        </div>
      </div>
      <p class="notice">AI 辅助，需人工复核。最终审批结果以管理员决定为准。</p>
      ${aiFieldsMissing
        ? '<p class="notice notice-warn">本次评估未返回结构化字段，通常表示 AI 服务不可用并已降级为规则模式，请人工判断。</p>'
        : ''}
      <div class="ai-grid">
        ${aiItem('分类', ticket.category ? (CATEGORY_LABEL[ticket.category] || ticket.category) : '—')}
        ${aiItem('优先级', ticket.priority ? (PRIORITY_LABEL[ticket.priority] || ticket.priority) : '—')}
        ${aiItem('风险等级', ticket.riskLevel ? (RISK_LABEL[ticket.riskLevel] || ticket.riskLevel) : '—')}
      </div>
      <div class="ai-block">
        <span>摘要</span>
        <p>${ticket.summary ? escapeHtml(ticket.summary) : '—'}</p>
      </div>
      <div class="ai-block">
        <span>处理建议</span>
        <p>${ticket.suggestion ? escapeHtml(ticket.suggestion) : '—'}</p>
      </div>
    </section>

    ${ticket.approval ? renderApproval(ticket.approval) : ''}
    ${renderDecisionPanel(ticket, user)}

    <section class="card">
      <h2>审计时间线</h2>
      <div data-audit></div>
    </section>`;
}

/** 单个 AI 字段。 */
function aiItem(label, value) {
  return `<div class="ai-item"><span>${escapeHtml(label)}</span><strong>${escapeHtml(value)}</strong></div>`;
}

/** 已产生的审批结果。 */
function renderApproval(approval) {
  const approved = approval.decision === 'APPROVE';
  return `
    <section class="card">
      <div class="card-head">
        <h2>审批结果</h2>
        <div class="badge-row">${badge(DECISION_LABEL[approval.decision] || approval.decision, approved ? 'success' : 'danger')}</div>
      </div>
      <p class="muted small">
        审批人 ${escapeHtml(approval.reviewer?.displayName || '—')} · ${formatDateTime(approval.createdAt)}
      </p>
      <p class="pre-wrap">${approval.comment ? escapeHtml(approval.comment) : '（未填写审批意见）'}</p>
    </section>`;
}

/** 管理员审批面板：仅 PENDING_APPROVAL 工单可见。 */
function renderDecisionPanel(ticket, user) {
  if (user?.role !== 'ADMIN' || ticket.status !== 'PENDING_APPROVAL') {
    return '';
  }
  return `
    <section class="card" data-decision-panel>
      <h2>人工审批</h2>
      <p class="muted small">审批意见可选，驳回时建议填写原因（最多 1000 字）。决定提交后不可修改。</p>
      <label class="field">
        <span>审批意见</span>
        <textarea id="decision-comment" rows="3" maxlength="1000" placeholder="例如：已与 IT 服务台核实，权限已开通。"></textarea>
      </label>
      <div class="form-actions" style="margin-top: 12px;">
        <button class="btn btn-success" type="button" data-decision="APPROVE">通过</button>
        <button class="btn btn-danger" type="button" data-decision="REJECT">驳回</button>
      </div>
    </section>`;
}

/** 绑定审批按钮：提交后刷新详情；409 冲突时重新加载最新状态。 */
function bindDecision(root, ticket) {
  const panel = root.querySelector('[data-decision-panel]');
  if (!panel) {
    return;
  }

  const commentInput = panel.querySelector('#decision-comment');

  panel.querySelectorAll('[data-decision]').forEach((button) => {
    button.addEventListener('click', async () => {
      const decision = button.getAttribute('data-decision');
      const comment = commentInput.value.trim();

      if (comment.length > 1000) {
        toast('审批意见不能超过 1000 字。', 'warn');
        return;
      }
      if (decision === 'REJECT' && !window.confirm('确认驳回该工单？驳回后不可重提。')) {
        return;
      }

      panel.querySelectorAll('button').forEach((item) => {
        item.disabled = true;
      });

      try {
        await api.decideTicket(ticket.id, decision, comment);
        toast(`工单已${decision === 'APPROVE' ? '通过' : '驳回'}。`, 'success');
        await loadTicket(root, ticket.id);
      } catch (error) {
        panel.querySelectorAll('button').forEach((item) => {
          item.disabled = false;
        });
        toast(describeDecisionError(error), 'error');
        if (error?.status === 409) {
          await loadTicket(root, ticket.id);
        }
      }
    });
  });
}

/** 审批失败的提示映射。 */
function describeDecisionError(error) {
  if (error?.status === 403) {
    return '只有管理员可以审批工单。';
  }
  if (error?.status === 409) {
    return '工单状态已变化（可能已被其他管理员处理），已刷新最新状态。';
  }
  return error?.message || '审批失败，请稍后重试。';
}

/** 加载审计时间线（后端未实现时使用与契约一致的 mock 数据）。 */
async function loadAudit(root, ticket) {
  const container = root.querySelector('[data-audit]');
  if (!container) {
    return;
  }

  showLoading(container, '正在加载审计时间线…');

  try {
    const entries = await api.getTicketAudit(ticket);
    const mocked = isMocked(`/tickets/${ticket.id}/audit`);

    if (!entries.length) {
      showEmpty(container, '暂无审计记录');
      return;
    }

    container.innerHTML = `
      ${mocked ? '<p class="notice notice-mock">审计接口尚未由后端实现，当前展示与契约一致的演示数据（已标注 mock）。</p>' : ''}
      <ol class="timeline">
        ${entries.map((entry) => timelineItem(entry)).join('')}
      </ol>`;
  } catch (error) {
    showError(container, error, () => loadAudit(root, ticket));
  }
}

/** 单条审计事件。 */
function timelineItem(entry) {
  const actor = entry.actor || {};
  return `
    <li class="timeline-item">
      <div class="timeline-body">
        <p class="timeline-title">${escapeHtml(ACTION_LABEL[entry.action] || entry.action)}</p>
        <p class="muted small">${escapeHtml(actor.displayName || actor.username || '系统')} · ${formatDateTime(entry.createdAt)}</p>
        <p class="timeline-detail">${escapeHtml(entry.detail)}</p>
      </div>
    </li>`;
}
