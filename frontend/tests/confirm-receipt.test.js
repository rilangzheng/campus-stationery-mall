import test from 'node:test'
import assert from 'node:assert/strict'
import {confirmReceiptOrder} from '../src/api/orders.js'
import {auth} from '../src/stores/auth.js'
import {runOrderAction} from '../src/views/order/lifecycle.js'
test('确认收货通过认证写请求发送空对象，编码订单ID',async()=>{
 const previous=auth.mutate;let sent
 try{auth.mutate=async(path,body)=>{sent={path,body};return {status:'COMPLETED'}};assert.equal((await confirmReceiptOrder('123')).status,'COMPLETED');assert.deepEqual(sent,{path:'/api/orders/123/confirm-receipt',body:{}})}finally{auth.mutate=previous}
})
test('确认收货响应丢失时核对已完成状态，不重复提交',async()=>{
 let attempts=0;const completed={status:'COMPLETED',completedAt:'2026-10-10T12:00:00+08:00',allowedActions:[]}
 const result=await runOrderAction(async()=>{attempts++;throw new Error('网络连接失败')},async()=>completed)
 assert.equal(attempts,1);assert.equal(result.order,completed);assert.equal(result.uncertain,false)
})
