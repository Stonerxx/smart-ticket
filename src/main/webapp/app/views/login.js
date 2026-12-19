/**
 * 登录页：演示账号一键填充、错误映射（401/400/网络不可用）。
 */

import { login } from '../state/session.js';
import { homePath } from '../constants.js';
import { toast } from '../components/ui.js';

export default {
  /**
   * @param {HTMLElement} root 登录布局的视图容器
   */
  async render(root) {
    root.innerHTML = `
      <div class="auth-card">
        <p class="eyebrow">CST3492 · Assignment B</p>
        <h1>登录 SmartTicket</h1>
        <p class="muted">使用演示账号体验员工提交与管理员审批流程。</p>
        <form id="login-form" class="form" novalidate>
          <label class="field">
            <span>用户名</span>
            <input name="username" autocomplete="username" maxlength="64" required placeholder="例如 employee">
          </label>
          <label class="field">
            <span>密码</span>
            <input name="password" type="password" autocomplete="current-password" maxlength="200" required placeholder="请输入密码">
          </label>
          <p class="form-error" id="login-error" hidden></p>
          <button class="btn btn-primary btn-block" type="submit">登录</button>
        </form>
        <div class="demo-accounts">
          <p class="muted small">演示账号（点击自动填充）</p>
          <div class="chip-row">
            <button class="chip" type="button" data-user="employee" data-pass="employee123">员工 employee</button>
            <button class="chip" type="button" data-user="admin" data-pass="admin123">管理员 admin</button>
          </div>
        </div>
      </div>`;

    const form = root.querySelector('#login-form');
    const errorBox = root.querySelector('#login-error');
    const submitButton = form.querySelector('button[type="submit"]');
    let submitting = false;

    root.querySelectorAll('[data-user]').forEach((chip) => {
      chip.addEventListener('click', () => {
        form.username.value = chip.getAttribute('data-user');
        form.password.value = chip.getAttribute('data-pass');
        form.username.focus();
      });
    });

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (submitting) {
        return;
      }

      const username = form.username.value.trim();
      const password = form.password.value;
      if (!username || !password) {
        errorBox.hidden = false;
        errorBox.textContent = '请输入用户名和密码。';
        return;
      }

      errorBox.hidden = true;
      submitting = true;
      submitButton.disabled = true;
      submitButton.textContent = '登录中…';

      try {
        const user = await login(username, password);
        toast(`欢迎，${user.displayName}。`, 'success');
        window.location.hash = `#${homePath(user.role)}`;
      } catch (error) {
        errorBox.hidden = false;
        errorBox.textContent = describeLoginError(error);
        submitting = false;
        submitButton.disabled = false;
        submitButton.textContent = '登录';
      }
    });
  },
};

/** 将登录失败转换为用户可理解的提示。 */
function describeLoginError(error) {
  if (error?.status === 0) {
    return '无法连接后端服务，请确认 WildFly 与应用已启动。';
  }
  if (error?.code === 'INVALID_CREDENTIALS') {
    return '用户名或密码错误。';
  }
  if (error?.fieldErrors && Object.keys(error.fieldErrors).length > 0) {
    return Object.values(error.fieldErrors).join('；');
  }
  return error?.message || '登录失败，请稍后重试。';
}
