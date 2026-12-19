/**
 * 会话生命周期：恢复登录态、登录、登出与通知刷新。
 * 所有鉴权都依赖同源 Session Cookie，前端不保存 token。
 */

import { api } from '../api/endpoints.js';
import { setNotifications, setUser } from './store.js';

/**
 * 启动时恢复会话。
 * @returns {Promise<boolean>} 后端是否可达（false 表示网络不可用，401 也算可达）
 */
export async function restoreSession() {
  try {
    setUser(await api.me());
    return true;
  } catch (error) {
    setUser(null);
    return error?.status !== 0;
  }
}

/**
 * 登录并加载通知。
 * @param {string} username
 * @param {string} password
 * @returns {Promise<object>} 当前用户 UserView
 */
export async function login(username, password) {
  const user = await api.login(username, password);
  setUser(user);
  await refreshNotifications();
  return user;
}

/** 登出：清除服务端会话与本地状态。 */
export async function logout() {
  try {
    await api.logout();
  } catch {
    // 会话可能已经失效，忽略登出失败，避免阻断用户操作。
  }
  setUser(null);
  setNotifications([]);
}

/** 刷新当前用户通知（后端未实现时自动使用 mock 数据）。 */
export async function refreshNotifications() {
  try {
    setNotifications(await api.listNotifications());
  } catch {
    setNotifications([]);
  }
}
