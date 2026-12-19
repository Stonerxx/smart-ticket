/**
 * 同源 fetch 封装。
 * - 统一携带 Session Cookie（credentials: 'include'），不做 CORS 配置；
 * - 统一解析后端 ApiError 结构 { code, message, fieldErrors }；
 * - 对尚未由后端实现的接口，在 404/501 或网络不可用时按调用方配置回退 mock 数据，
 *   保证页面不会因接口缺失而白屏，并在控制台明确标注 [mock]。
 */

const API_BASE = '/api';

/** 记录本次会话中实际回退过 mock 的接口路径，供视图提示使用。 */
const mockedPaths = new Set();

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
 * 判断某个接口路径是否已经回退到了 mock 数据。
 * @param {string} path 以 / 开头的 API 路径
 * @returns {boolean}
 */
export function isMocked(path) {
  return mockedPaths.has(path);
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
 * @param {() => any} [options.mock] mock 工厂，仅在接口 404/501 或网络不可用时调用
 * @param {boolean} [options.skipAuthEvent] 为 true 时 401 不触发全局登录失效事件
 * @returns {Promise<any>} 解析后的响应体；204 返回 null
 */
export async function request(path, options = {}) {
  const { method = 'GET', body, mock, skipAuthEvent = false } = options;

  let response;
  try {
    response = await fetch(API_BASE + path, {
      method,
      credentials: 'include',
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (cause) {
    if (mock) {
      return useMock(path, '网络不可用', mock);
    }
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      message: '无法连接后端服务，请确认应用已启动。',
    });
  }

  // 后端尚未实现的接口：按约定自动回退 mock，而不是把 404 抛给页面。
  if (mock && (response.status === 404 || response.status === 501)) {
    return useMock(path, `HTTP ${response.status}`, mock);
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

/**
 * 执行 mock 回退并打印明确日志，便于演示时区分真实数据与演示数据。
 */
function useMock(path, reason, factory) {
  mockedPaths.add(path);
  console.warn(`[mock] ${path} 回退到演示数据（原因：${reason}）。后端接口就绪后会自动使用真实数据。`);
  return factory();
}
