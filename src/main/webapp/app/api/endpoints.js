/**
 * API 端点封装，路径与字段严格对齐 src/main/webapp/openapi.yaml。
 */

import { request } from './client.js';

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

  /** GET /api/tickets/{id}/audit */
  getTicketAudit(id) {
    return request(`/tickets/${id}/audit`);
  },

  /** GET /api/notifications */
  listNotifications() {
    return request('/notifications');
  },

  /** POST /api/notifications/{id}/read */
  markNotificationRead(id) {
    return request(`/notifications/${id}/read`, { method: 'POST' });
  },
};
