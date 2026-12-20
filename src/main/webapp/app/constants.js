/**
 * 展示层常量：后端枚举值到中文标签的映射，以及按角色计算默认首页路径。
 * 枚举以 src/main/webapp/openapi.yaml 为准，改动时同步契约。
 */

export const ROLE_LABEL = Object.freeze({
  EMPLOYEE: '员工',
  ADMIN: '管理员',
});

export const STATUS_LABEL = Object.freeze({
  SUBMITTED: '已提交',
  PENDING_APPROVAL: '待审批',
  APPROVED: '已通过',
  REJECTED: '已驳回',
});

export const STATUS_TONE = Object.freeze({
  SUBMITTED: 'neutral',
  PENDING_APPROVAL: 'warn',
  APPROVED: 'success',
  REJECTED: 'danger',
});

export const AI_MODE_LABEL = Object.freeze({
  LLM: 'LLM 模型',
  MOCK: 'Mock 模式',
  FALLBACK: '规则降级',
});

export const AI_MODE_TONE = Object.freeze({
  LLM: 'info',
  MOCK: 'neutral',
  FALLBACK: 'warn',
});

export const CATEGORY_LABEL = Object.freeze({
  IT_SUPPORT: '技术支持',
  HR: '人事',
  FINANCE: '财务',
  ADMINISTRATION: '行政',
  OTHER: '其他',
});

export const PRIORITY_LABEL = Object.freeze({
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高',
});

export const RISK_LABEL = Object.freeze({
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高',
});

export const DECISION_LABEL = Object.freeze({
  APPROVE: '通过',
  REJECT: '驳回',
});

export const ACTION_LABEL = Object.freeze({
  TICKET_SUBMITTED: '提交工单',
  AI_ASSESSED: 'AI 评估完成',
  AI_FALLBACK: 'AI 降级为规则评估',
  APPROVED: '审批通过',
  REJECTED: '审批驳回',
});

/**
 * 按角色返回默认工作台路径（不含 # 前缀）。
 * @param {string} role EMPLOYEE | ADMIN
 * @returns {string} '/employee' 或 '/admin'
 */
export function homePath(role) {
  return role === 'ADMIN' ? '/admin' : '/employee';
}
