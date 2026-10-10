import test from 'node:test'
import assert from 'node:assert/strict'
import {categoryInput} from '../src/views/admin/categoryForm.js'
import {safeNext} from '../src/views/auth/navigation.js'

test('分类表单裁剪名称，要求名称及0到9999的整数排序',()=>{
  assert.deepEqual(categoryInput({name:'  新分类  ',sortOrder:'0'}),{name:'新分类',sortOrder:0})
  for(const input of [{name:' ',sortOrder:'1'},{name:'字'.repeat(51),sortOrder:'1'},...['','1.5','-1','10000','abc'].map(sortOrder=>({name:'分类',sortOrder}))])
    assert.throws(()=>categoryInput(input))
})
test('允许分类管理登录回跳，拒绝任意管理路径和外部地址',()=>{
  assert.equal(safeNext('/admin/categories'),'/admin/categories')
  for(const path of ['/admin/users','//evil.test','https://evil.test'])assert.equal(safeNext(path),'/products')
})
