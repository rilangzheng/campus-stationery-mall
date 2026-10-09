// AI辅助：集中处理HTTP错误，不把代理HTML或异常堆栈显示给用户。
export class ApiError extends Error {
  constructor(status, code, message) { super(message); this.status = status; this.code = code }
}
export async function request(url, { signal, fetcher = fetch } = {}) {
  let response
  try { response = await fetcher(url, {signal, credentials:'same-origin', headers:{Accept:'application/json'}}) }
  catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'NETWORK_ERROR', '连接失败，请检查网络后重试。')
  }
  let body
  try { body = await response.json() } catch { throw new ApiError(response.status, 'SERVICE_ERROR', '服务暂时不可用，请稍后重试。') }
  if (!response.ok) throw new ApiError(response.status, body.code, body.message || '请求失败，请稍后重试。')
  return body
}
