/**
 * 极简全局状态：当前登录用户、通知列表与未读数量。
 * 视图和布局通过 subscribe 订阅变化，避免手动同步 DOM。
 */

const state = {
  user: null,
  notifications: [],
  unreadCount: 0,
  backendOnline: null,
};

const listeners = new Set();

/** 读取当前状态快照（只读使用，不要直接修改字段）。 */
export function getState() {
  return state;
}

/**
 * 订阅状态变化。
 * @param {(state: object) => void} listener 变化回调
 * @returns {() => void} 取消订阅函数
 */
export function subscribe(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** 通知所有订阅者；单个回调异常不影响其他订阅者。 */
function emit() {
  listeners.forEach((listener) => {
    try {
      listener(state);
    } catch (error) {
      console.error('状态订阅回调执行失败', error);
    }
  });
}

/** 设置当前登录用户（登出时传 null）。 */
export function setUser(user) {
  state.user = user;
  emit();
}

/** 设置通知列表，并同步计算未读数量。 */
export function setNotifications(list) {
  state.notifications = Array.isArray(list) ? list : [];
  state.unreadCount = state.notifications.filter((item) => !item.read).length;
  emit();
}

/** 记录后端可用性，用于提示离线/演示状态。 */
export function setBackendOnline(value) {
  state.backendOnline = value;
  emit();
}
