// AI辅助：Session由浏览器Cookie管理；仅保留内存身份/CSRF，不把凭据写入localStorage。
import { reactive, readonly } from 'vue'
import { request } from '../api/request.js'
export function createAuthStore(send = request) {
  const state = reactive({user:null, ready:false, loading:false, pending:false, error:''})
  let token = '', initializing
  async function refreshCsrf() { token = ''; token = (await send('/api/auth/csrf')).token }
  async function initialize() {
    if (initializing) return initializing
    if (state.pending) return
    state.loading = true; state.error = ''
    initializing = (async()=>{
      try {
        await refreshCsrf()
        try { state.user = await send('/api/auth/me') }
        catch(e) {if (e.status === 401) state.user = null; else throw e}
      } catch(e) {state.error = '登录状态加载失败：'+e.message}
      finally {state.ready = true; state.loading = false; initializing = null}
    })()
    return initializing
  }
  async function refreshAfterChange() {
    try {await refreshCsrf()}
    catch {state.error = '会话已更新，但请求校验加载失败，请点击刷新登录状态。'}
  }
  async function write(path, body, method = 'POST') {
    if (initializing) await initializing
    if (state.pending) throw new Error('请求正在处理中，请稍候。')
    state.pending = true; state.error = ''
    try {
      if (!token) await refreshCsrf()
      return await send(path,{method,body,token})
    } catch(e) {
      if (e.code === 'CSRF_INVALID') {try {await refreshCsrf()} catch {token = ''}}
      if (e.status === 401 && !path.startsWith('/api/auth/')) state.user = null
      throw e // 不自动重放注册/登录/退出请求
    } finally {state.pending = false}
  }
  async function register(input) {return write('/api/auth/register',input)}
  async function login(input) {
    const user = await write('/api/auth/login',input)
    state.user = user; await refreshAfterChange(); return user
  }
  async function logout() {
    try {await write('/api/auth/logout',{})}
    catch(e) {if (e.status !== 401) throw e}
    state.user = null; await refreshAfterChange()
  }
  async function recordProductView(productId) {
    const customerId = state.user?.id
    if (initializing) await initializing
    if (!token || state.user?.role !== 'CUSTOMER' || state.user.id !== customerId) return
    // 浏览记录与购物车等交互独立，后台请求不占用提交锁。
    await send('/api/customer-activity/product-views/' + encodeURIComponent(productId), { method: 'POST', token })
  }
  return {state:readonly(state), initialize, register, login, logout, mutate:write, recordProductView}
}
export const auth = createAuthStore()
