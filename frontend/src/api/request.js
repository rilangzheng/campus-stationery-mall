// AI辅助：集中处理HTTP错误，不把代理HTML或异常堆栈显示给用户。
export class ApiError extends Error {
  constructor(status, code, message, fieldErrors = {}) { super(message); this.status = status; this.code = code; this.fieldErrors = fieldErrors }
}
export async function request(url, { signal, method = 'GET', body, token, fetcher = fetch } = {}) {
  let response
  const headers = {Accept:'application/json'}
  const multipart=body instanceof FormData
  if (body !== undefined && !multipart) headers['Content-Type'] = 'application/json'
  if (token) headers['X-CSRF-TOKEN'] = token
  try { response = await fetcher(url, {signal, method, credentials:'same-origin', headers, body:body === undefined ? undefined : multipart ? body : JSON.stringify(body)}) }
  catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'NETWORK_ERROR', '连接失败，请检查网络后重试。')
  }
  if (response.status === 204) return null
  let data
  try { data = await response.json() } catch { throw new ApiError(response.status, 'SERVICE_ERROR', '服务暂时不可用，请稍后重试。') }
  if (!response.ok) throw new ApiError(response.status, data.code, data.message || '请求失败，请稍后重试。', data.fieldErrors)
  return data
}
