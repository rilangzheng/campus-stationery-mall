import test from 'node:test'
import assert from 'node:assert/strict'
import {productInput,adminProductQuery} from '../src/views/admin/productForm.js'
import {safeNext} from '../src/views/auth/navigation.js'
const form={categoryId:'1',name:' 实验商品 ',specification:' 单支 ',description:'说明',price:'12.50',stock:'30',status:'OFF_SALE'}
test('编辑无库存变化时不提交库存，变化时携带原库存',()=>{
  const made=productInput(form);assert.equal(made.name,'实验商品');assert.equal(made.stock,30)
  const unchanged=productInput(form,{stock:30});assert.equal('stock' in unchanged,false);assert.equal('expectedStock' in unchanged,false)
  const changed=productInput({...form,stock:'40'},{stock:30});assert.equal(changed.stock,40);assert.equal(changed.expectedStock,30)
})
test('商品表单拒绝非法价格、库存及空规格',()=>{
  for(const price of ['0','1.001','100000000.00','1e2','abc'])assert.throws(()=>productInput({...form,price}))
  for(const stock of ['','-1','1.5','1000001'])assert.throws(()=>productInput({...form,stock}))
  assert.throws(()=>productInput({...form,specification:' '}))
  assert.equal(productInput({...form,price:'0.01'}).price,'0.01')
})
test('商品后台查询支持状态且登录回跳仅开放已实现页面',()=>{
  const query=new URLSearchParams(adminProductQuery({page:2,keyword:'笔',categoryId:'1',status:'OFF_SALE'}));assert.equal(query.get('status'),'OFF_SALE');assert.equal(query.get('page'),'2')
  assert.equal(safeNext('/admin/products'),'/admin/products');assert.equal(safeNext('/admin/orders'),'/products')
})
