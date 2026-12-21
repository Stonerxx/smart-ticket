/**
 * 同源 fetch 封装。
 * - 统一携带 Session Cookie（credentials: 'include'），不做 CORS 配置；
 * - 统一解析后端 ApiError 结构 { code, message, fieldErrors }；
 */

const API_BASE = '/api';

/**
 * 统一的 API 错误类型，保留 HTTP 状态、业务错误码与字段级错误。
 */
export class ApiError extends Error {
  constructor({ status, code, message, fieldErrors = {} }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

/**
 * 根据状态码给出兜底提示文案（后端未返回 message 时使用）。
 */
function defaultMessage(status) {
  switch (status) {
    case 400:
      return '请求参数有误，请检查后重试。';
    case 401:
      return '登录状态已失效，请重新登录。';
    case 403:
      return '当前账号没有执行该操作的权限。';
    case 404:
      return '请求的资源不存在。';
    case 409:
      return '当前工单状态不允许该操作。';
    default:
      return `请求失败（HTTP ${status}）。`;
  }
}

/**
 * 发起一次同源 API 请求。
 * @param {string} path 以 / 开头的路径，例如 /tickets/1
 * @param {object} [options]
 * @param {string} [options.method] HTTP 方法，默认 GET
 * @param {object} [options.body] JSON 请求体
 * @param {boolean} [options.skipAuthEvent] 为 true 时 401 不触发全局登录失效事件
 * @returns {Promise<any>} 解析后的响应体；204 返回 null
 */
export async function request(path, options = {}) {
  const { method = 'GET', body, skipAuthEvent = false } = options;

  let response;
  try {
    response = await fetch(API_BASE + path, {
      method,
      credentials: 'include',
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      message: '无法连接后端服务，请确认应用已启动。',
    });
  }

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('Content-Type') || '';
  const data = contentType.includes('application/json')
    ? await response.json().catch(() => null)
    : null;

  if (!response.ok) {
    const error = new ApiError({
      status: response.status,
      code: data?.code || `HTTP_${response.status}`,
      message: data?.message || defaultMessage(response.status),
      fieldErrors: data?.fieldErrors || {},
    });

    // 401 统一交给全局处理：清理会话并跳转登录页。登录接口本身除外。
    if (response.status === 401 && !skipAuthEvent) {
      window.dispatchEvent(new CustomEvent('auth:expired'));
    }
    throw error;
  }

  return data;
}
