import {test} from 'node:test'
import assert from 'node:assert/strict'
import {orderQuery,runOrderAction} from '../src/views/order/lifecycle.js'
import {safeNext} from '../src/views/auth/navigation.js'
test('订单列表筛选和页码规范化，金额不由客户端提交',()=>{
  assert.equal(orderQuery({page:'2',status:'PAID'}),'/api/orders?page=2&size=10&status=PAID')
  assert.equal(orderQuery({page:'0',status:'BAD'}),'/api/orders?page=1&size=10')
  assert.equal(safeNext('/orders'),'/orders')
})
test('支付响应丢失后重新读取实际状态，不凭点击判断成功',async()=>{
  let reads=0
  const result=await runOrderAction(async()=>{throw new Error('连接失败')},async()=>{reads++;return {status:'PAID'}})
  assert.equal(reads,1);assert.equal(result.order.status,'PAID');assert.equal(result.uncertain,false);assert.match(result.message,/已重新读取/)
})
test('操作和结果查询均失败时禁止继续状态操作',async()=>{
  const result=await runOrderAction(async()=>{throw new Error('失败')},async()=>{throw new Error('网络失败')})
  assert.equal(result.order,null);assert.equal(result.uncertain,true);assert.match(result.message,/重新加载/)
})
