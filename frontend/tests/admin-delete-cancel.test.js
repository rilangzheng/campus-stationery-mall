import test from 'node:test'
import assert from 'node:assert/strict'
import {auth} from '../src/stores/auth.js'
import {deleteProduct} from '../src/api/adminProducts.js'
import {cancelAdminOrder} from '../src/api/adminOrders.js'
test('商品删除与管理员取消使用不同HTTP方法和空输入',async()=>{
 const previous=auth.mutate,requests=[]
 try{auth.mutate=async(...args)=>requests.push(args);await deleteProduct('123');await cancelAdminOrder('456');assert.deepEqual(requests,[['/api/admin/products/123',undefined,'DELETE'],['/api/admin/orders/456/cancel',{}]])}finally{auth.mutate=previous}
})
