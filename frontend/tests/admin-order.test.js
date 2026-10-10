import test from 'node:test'
import assert from 'node:assert/strict'
import {adminOrderQuery} from '../src/views/admin/adminOrderQuery.js'
import {runOrderAction} from '../src/views/order/lifecycle.js'
test('管理订单过滤编码精确编号和完整日期范围',()=>{
 const query=adminOrderQuery({page:2,status:'PAID',orderNo:'a'.repeat(32),startDate:'2026-10-10',endDate:'2026-10-10'})
 const p=new URL(query,'http://localhost').searchParams
 assert.equal(p.get('page'),'2');assert.equal(p.get('status'),'PAID');assert.equal(p.get('orderNo'),'a'.repeat(32));assert.equal(p.get('startDate'),'2026-10-10')
 for(const filters of [{orderNo:'abc'},{startDate:'2026-10-10'},{startDate:'2026-10-11',endDate:'2026-10-10'},{startDate:'2026-02-30',endDate:'2026-03-01'}])assert.throws(()=>adminOrderQuery(filters))
})
test('发货网络失败后读取服务器状态，不自动重复写请求',async()=>{
 let sends=0;const result=await runOrderAction(async()=>{sends++;throw new Error('连接失败')},async()=>({status:'SHIPPED',notification:{status:'PENDING'}}))
 assert.equal(sends,1);assert.equal(result.order.status,'SHIPPED');assert.equal(result.uncertain,false)
 const unknown=await runOrderAction(async()=>{throw new Error('连接失败')},async()=>{throw new Error('连接失败')});assert.equal(unknown.uncertain,true)
})
