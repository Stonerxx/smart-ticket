/**
 * API 端点封装，路径与字段严格对齐 src/main/webapp/openapi.yaml。
 * 已实现的接口直接走真实请求；审计与通知接口传入 mock 工厂，
 * 在后端尚未实现（404/501）或网络不可用时自动回退演示数据。
 */

import { request } from './client.js';
import {
  markMockNotificationRead,
  mockAuditForTicket,
  mockNotifications,
} from '../mocks/data.js';

export const api = {
  /** POST /api/auth/login */
  login(username, password) {
    return request('/auth/login', {
      method: 'POST',
      body: { username, password },
      skipAuthEvent: true,
    });
  },

  /** POST /api/auth/logout */
  logout() {
    return request('/auth/logout', { method: 'POST' });
  },

  /** GET /api/auth/me */
  me() {
    return request('/auth/me');
  },

  /** POST /api/tickets */
  createTicket(payload) {
    return request('/tickets', { method: 'POST', body: payload });
  },

  /** GET /api/tickets?status= */
  listTickets(status) {
    return request(`/tickets${status ? `?status=${encodeURIComponent(status)}` : ''}`);
  },

  /** GET /api/tickets/{id} */
  getTicket(id) {
    return request(`/tickets/${id}`);
  },

  /** POST /api/tickets/{id}/decision */
  decideTicket(id, decision, comment) {
    return request(`/tickets/${id}/decision`, {
      method: 'POST',
      body: { decision, comment },
    });
  },

  /** GET /api/tickets/{id}/audit（后端未实现时回退 mock） */
  getTicketAudit(ticket) {
    return request(`/tickets/${ticket.id}/audit`, {
      mock: () => mockAuditForTicket(ticket),
    });
  },

  /** GET /api/notifications（后端未实现时回退 mock） */
  listNotifications() {
    return request('/notifications', { mock: () => mockNotifications() });
  },

  /** POST /api/notifications/{id}/read（后端未实现时回退 mock） */
  markNotificationRead(id) {
    return request(`/notifications/${id}/read`, {
      method: 'POST',
      mock: () => markMockNotificationRead(id),
    });
  },
};
