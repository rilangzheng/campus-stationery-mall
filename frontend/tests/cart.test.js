// AI辅助：购物车金额使用整数分计算，写请求共享身份/CSRF。
import {test} from 'node:test'
import assert from 'node:assert/strict'
import {summarizeCart, validQuantity} from '../src/views/cart/cartSummary.js'
import {createAuthStore} from '../src/stores/auth.js'
import {safeNext} from '../src/views/auth/navigation.js'
test('只合计可用项，金额精确保留两位',()=>{
  assert.deepEqual(summarizeCart([{quantity:2,available:true,lineTotal:'0.20'},{quantity:1,available:true,lineTotal:'0.10'},{quantity:3,available:false,lineTotal:'999.00'}]),{quantity:3,total:'0.30'})
  assert.deepEqual(summarizeCart([]),{quantity:0,total:'0.00'})
})
test('数量须为1到99整数，不接受空值、小数或超过上限',()=>{
  for(const input of ['', '0','100','1.5','abc','-1']) assert.equal(validQuantity(input),false)
  assert.equal(validQuantity('99'),true)
})
test('PATCH/DELETE携带CSRF且401清除过期身份',async()=>{
  const calls=[];const user={id:'7',role:'CUSTOMER'}
  const auth=createAuthStore(async(path,options)=>{
    if(path.endsWith('csrf')) return {token:'t'}
    if(path.endsWith('me')) return user
    calls.push(options)
    if(options.method==='DELETE') {const error=new Error('请先登录');error.status=401;throw error}
    return {quantity:3}
  })
  await auth.initialize();await auth.mutate('/api/cart/items/1',{quantity:3},'PATCH')
  assert.equal(calls[0].method,'PATCH');assert.equal(calls[0].token,'t')
  await assert.rejects(auth.mutate('/api/cart/items/1',undefined,'DELETE'))
  assert.equal(auth.state.user,null);assert.equal(calls[1].method,'DELETE')
})
test('登录返回仅接受已实现商城路径',()=>{
  assert.equal(safeNext('/cart'),'/cart');assert.equal(safeNext('/products/105'),'/products/105')
  for(const path of ['https://example.com','//example.com','/admin','/products/105/other',null]) assert.equal(safeNext(path),'/products')
})
