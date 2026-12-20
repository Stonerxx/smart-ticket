/**
 * 审计与通知接口尚未由后端实现（属于 AI/质量工作包）。
 * 这里提供与 openapi.yaml 契约一致的演示数据，仅在真实接口返回 404/501
 * 或网络不可用时由 api/client.js 调用，调用处会在控制台打印 [mock] 日志。
 */

const BASE_TIME = Date.now();

/** 生成相对当前时间的 ISO 时间字符串。 */
function iso(offsetMs = 0) {
  return new Date(BASE_TIME + offsetMs).toISOString();
}

/** 深拷贝，避免视图修改共享的 mock 状态。 */
function clone(value) {
  return JSON.parse(JSON.stringify(value));
}

const notifications = [
  {
    id: 1,
    ticketId: 0,
    message: '【演示数据】新工单《VPN 无法连接》等待审批。',
    read: false,
    createdAt: iso(-5 * 60 * 1000),
  },
  {
    id: 2,
    ticketId: 0,
    message: '【演示数据】您的工单《差旅报销单提交》已通过审批。',
    read: false,
    createdAt: iso(-60 * 60 * 1000),
  },
  {
    id: 3,
    ticketId: 0,
    message: '【演示数据】AI 评估服务不可用，已降级为规则模式。',
    read: true,
    createdAt: iso(-26 * 60 * 60 * 1000),
  },
];

/**
 * 返回通知列表（按创建时间倒序），与 GET /api/notifications 的结构一致。
 */
export function mockNotifications() {
  return clone(notifications).sort((a, b) => b.createdAt.localeCompare(a.createdAt));
}

/**
 * 模拟标记通知已读，对应 POST /api/notifications/{id}/read。
 * @param {number|string} id 通知 ID
 * @returns {null} 契约返回 204，无响应体
 */
export function markMockNotificationRead(id) {
  const target = notifications.find((item) => item.id === Number(id));
  if (target) {
    target.read = true;
  }
  return null;
}

/**
 * 根据真实工单详情推导审计时间线，对应 GET /api/tickets/{id}/audit。
 * 使用已获取的工单数据合成事件，保证演示时时间线内容与工单状态一致。
 * @param {object} ticket TicketDetail
 * @returns {Array<object>} AuditLogEntry 列表（时间正序）
 */
export function mockAuditForTicket(ticket) {
  if (!ticket) {
    return [];
  }

  const submitter = ticket.submittedBy || {
    id: 0,
    username: 'employee',
    displayName: '提交人',
    role: 'EMPLOYEE',
  };

  const entries = [
    {
      id: 1,
      ticketId: ticket.id,
      action: 'TICKET_SUBMITTED',
      actor: submitter,
      detail: `提交工单《${ticket.title}》。`,
      createdAt: ticket.createdAt,
    },
    {
      id: 2,
      ticketId: ticket.id,
      action: ticket.aiMode === 'FALLBACK' ? 'AI_FALLBACK' : 'AI_ASSESSED',
      actor: submitter,
      detail:
        ticket.aiMode === 'FALLBACK'
          ? 'AI 评估不可用，已使用规则降级结果，工单继续进入审批队列。'
          : 'AI 已生成分类、优先级、风险等级、摘要与处理建议。',
      createdAt: ticket.updatedAt || ticket.createdAt,
    },
  ];

  if (ticket.approval) {
    entries.push({
      id: 3,
      ticketId: ticket.id,
      action: ticket.approval.decision === 'APPROVE' ? 'APPROVED' : 'REJECTED',
      actor: ticket.approval.reviewer,
      detail: ticket.approval.comment
        ? `审批意见：${ticket.approval.comment}`
        : ticket.approval.decision === 'APPROVE'
          ? '管理员通过审批。'
          : '管理员驳回工单。',
      createdAt: ticket.approval.createdAt,
    });
  }

  return entries;
}
