// AI辅助：请求顺序、会话状态与错误恢复契约测试。
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createAuthStore } from '../src/stores/auth.js'
import { request, ApiError } from '../src/api/request.js'
import { validateAccount } from '../src/views/auth/validation.js'
const user = {id:'1',username:'student01',email:'student01@example.com',role:'CUSTOMER'}
test('写请求发送JSON和CSRF，204不解析JSON', async () => {
  let init
  const result=await request('/api/auth/logout',{method:'POST',body:{},token:'token',fetcher:async(url,options)=>{init=options; return new Response(null,{status:204})}})
  assert.equal(result,null); assert.equal(init.headers['X-CSRF-TOKEN'],'token'); assert.equal(init.body,'{}'); assert.equal(init.credentials,'same-origin')
})
test('初始化恢复用户；登录退出后重新获取CSRF', async () => {
  const calls=[]; let authenticated=false, count=0
  const auth=createAuthStore(async(path,options={})=>{
    calls.push(path)
    if(path.endsWith('csrf')) return {token:'token'+(++count)}
    if(path.endsWith('me')) {if(!authenticated) throw new ApiError(401,'UNAUTHENTICATED','请先登录');return user}
    assert.equal(options.method,'POST'); assert.ok(options.token)
    if(path.endsWith('login')){authenticated=true;return user}
    if(path.endsWith('logout')){authenticated=false;return null}
  })
  await auth.initialize(); assert.equal(auth.state.user,null)
  await auth.login({username:'student01',password:'DemoPass123!'}); assert.equal(auth.state.user.id,'1')
  await auth.initialize(); assert.equal(auth.state.user.id,'1')
  await auth.logout(); assert.equal(auth.state.user,null)
  assert.ok(calls.indexOf('/api/auth/csrf',calls.indexOf('/api/auth/login'))>calls.indexOf('/api/auth/login'))
  assert.equal(calls.at(-1),'/api/auth/csrf')
})
test('注册不自动登录；CSRF失效只刷新token，不自动重放写请求', async () => {
  let posts=0
  const auth=createAuthStore(async(path)=>{
    if(path.endsWith('csrf')) return {token:'new-token'}
    posts++; throw new ApiError(403,'CSRF_INVALID','请重试')
  })
  await assert.rejects(auth.register({}),/请重试/); assert.equal(posts,1); assert.equal(auth.state.user,null); assert.equal(auth.state.pending,false)
  const good=createAuthStore(async(path)=>path.endsWith('csrf')?{token:'t'}:user)
  await good.register({}); assert.equal(good.state.user,null)
})
test('失败退出保留身份；401退出视为会话已结束', async () => {
  let status=500
  const auth=createAuthStore(async(path)=>{
    if(path.endsWith('csrf')) return {token:'t'}
    if(path.endsWith('me')) return user
    throw new ApiError(status,'ERROR','失败')
  })
  await auth.initialize(); await assert.rejects(auth.logout()); assert.equal(auth.state.user.id,'1')
  status=401; await auth.logout(); assert.equal(auth.state.user,null)
})
test('密码不裁剪，最短8位；确认密码、邮箱、用户名校验', () => {
  assert.ok(validateAccount({username:'student01',email:'a@example.com',password:'1234567',confirmPassword:'1234567'},true).password)
  assert.ok(validateAccount({username:'student01',email:'a@example.com',password:' password123 ',confirmPassword:' password123 '},true).password)
  assert.ok(validateAccount({username:'student01',email:'bad',password:'Password123!',confirmPassword:'different'},true).confirmPassword)
  assert.deepEqual(validateAccount({username:' STUDENT01 ',email:' a@example.com ',password:'Password123!',confirmPassword:'Password123!'},true),{})
})
