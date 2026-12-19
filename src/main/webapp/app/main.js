/**
 * SPA 启动入口：恢复会话 -> 初始化路由 -> 注册全局会话失效处理。
 * 页面没有构建链，浏览器直接以 ES Modules 加载。
 */

import { restoreSession } from './state/session.js';
import { setUser } from './state/store.js';
import { initRouter, rerender } from './router/router.js';
import { toast } from './components/ui.js';

async function bootstrap() {
  const root = document.getElementById('app');
  root.classList.remove('app-loading');

  // 尝试用已有 Session Cookie 恢复登录态；后端不可达时仍渲染登录页。
  const online = await restoreSession();
  initRouter(root);

  if (!online) {
    toast('无法连接后端服务，登录与工单功能暂不可用。', 'warn');
  }

  // 任意受保护接口返回 401：清理本地会话并回到登录页。
  window.addEventListener('auth:expired', () => {
    setUser(null);
    toast('登录状态已失效，请重新登录。', 'warn');
    if (!window.location.hash.startsWith('#/login')) {
      window.history.replaceState(null, '', '#/login');
    }
    rerender();
  });
}

bootstrap();
