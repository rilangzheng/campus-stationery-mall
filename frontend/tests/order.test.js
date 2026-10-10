// AI辅助：验证不确定结果重试、刷新恢复、身份隔离和重复点击。
import {test} from 'node:test'
import assert from 'node:assert/strict'
import {createCheckoutAttempt,validateReceiver,parseSelection} from '../src/views/order/checkout.js'
import {safeNext} from '../src/views/auth/navigation.js'
import {reactive} from 'vue'
const key='f4102a0e-7f1a-4ab7-b038-0f69afda91cb'
const items=[{productId:'105',quantity:2}]
const receiver={name:' 演示顾客 ',phone:'00000000000',address:' 校园A栋 '}
function storage(){const values=new Map();return {getItem:k=>values.get(k)??null,setItem:(k,v)=>values.set(k,v),removeItem:k=>values.delete(k)}}
test('收货校验及商品勾选限制',()=>{
  assert.deepEqual(validateReceiver(receiver),{})
  assert.ok(validateReceiver({...receiver,phone:'abc'}).phone)
  assert.ok(validateReceiver({...receiver,name:' '.repeat(3)}).name)
  assert.ok(validateReceiver({...receiver,address:'a'.repeat(201)}).address)
  assert.deepEqual(parseSelection('105,101,105'),['105','101'])
  for(const value of ['',null,'0','105,-1','1,2,' ,Array.from({length:21},(_,i)=>String(i+1)).join(',')]) assert.deepEqual(parseSelection(value),[])
})
test('网络失败后刷新仍使用相同请求和UUID，成功清理',async()=>{
  const saved=storage();let first
  const attempt=createCheckoutAttempt({storage:saved,uuid:()=>key,send:async body=>{first=body;throw Object.assign(new Error('连接失败'),{status:0})}})
  await assert.rejects(attempt.submit('7',items,receiver,[]))
  const restored=createCheckoutAttempt({storage:saved,uuid:()=>{throw new Error('不能生成新标识')},send:async body=>{assert.deepEqual(body,first);return {id:'9'}}})
  assert.equal(restored.restore('7').request.requestKey,key)
  assert.deepEqual(await restored.submit('7',[],{name:'改动'},[]),{id:'9'})
  assert.equal(restored.restore('7'),null)
})
test('409清理旧请求，调整后产生新标识；其他账号不能恢复',async()=>{
  const saved=storage();let count=0
  const attempt=createCheckoutAttempt({storage:saved,uuid:()=>key,send:async()=>{count++;throw Object.assign(new Error('变化'),{status:409})}})
  await assert.rejects(attempt.submit('7',items,receiver,[]));assert.equal(attempt.restore('7'),null)
  const retry=createCheckoutAttempt({storage:saved,uuid:()=>key,send:async()=>{throw Object.assign(new Error('忙'),{status:503})}})
  await assert.rejects(retry.submit('7',items,receiver,[]))
  assert.equal(retry.restore('8'),null);assert.equal(retry.restore('7').userId,'7')
  retry.clear('7');assert.equal(retry.restore('7'),null);assert.equal(count,1)
})
test('并发点击只发送一次；无法持久化时不发送',async()=>{
  let resolve,count=0
  const attempt=createCheckoutAttempt({storage:storage(),uuid:()=>key,send:()=>{count++;return new Promise(r=>resolve=r)}})
  const first=attempt.submit('7',items,receiver,[])
  await assert.rejects(attempt.submit('7',items,receiver,[]),/正在提交/)
  assert.equal(count,1);resolve({id:'9'});await first
  const unavailable=createCheckoutAttempt({storage:{getItem:()=>null,setItem:()=>{throw new Error('blocked')},removeItem:()=>{}},uuid:()=>key,send:async()=>count++})
  await assert.rejects(unavailable.submit('7',items,receiver,[]),/会话存储/);assert.equal(count,1)
})
test('登录返回仅接受结算和订单详情的商城路径',()=>{
  assert.equal(safeNext('/checkout?products=105,101'),'/checkout?products=105,101')
  assert.equal(safeNext('/orders/9'),'/orders/9')
  assert.equal(safeNext('/checkout?products=105%2C101'),'/checkout?products=105%2C101')
  for(const path of ['/checkout?products=105&next=https://example.com','/orders/0','/orders/9/delete','//example.com','/checkout?products=0']) assert.equal(safeNext(path),'/products')
})
test('Vue响应式商品预览可保存，不因Proxy阻断提交',async()=>{
  const preview=reactive([{id:'1',quantity:2,available:true,lineTotal:'25.00',product:{id:'105',name:'笔记本',price:'12.50'}}])
  const attempt=createCheckoutAttempt({storage:storage(),uuid:()=>key,send:async()=>({id:'9'})})
  assert.deepEqual(await attempt.submit('7',items,receiver,preview),{id:'9'})
})
