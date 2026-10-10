import test from 'node:test'
import assert from 'node:assert/strict'
import {request} from '../src/api/request.js'
import {productInput} from '../src/views/admin/productForm.js'
test('multipart请求由浏览器设置boundary，携带CSRF和Cookie',async()=>{
 const data=new FormData();data.append('file',new Blob(['abc'],{type:'image/png'}),'a.png');let sent
 await request('/api/admin/uploads/images',{method:'POST',body:data,token:'csrf',fetcher:async(url,options)=>{sent=options;return Response.json({imagePath:'/media/products/test.png'},{status:201})}})
 assert.equal(sent.body,data);assert.equal(sent.headers['Content-Type'],undefined);assert.equal(sent.headers['X-CSRF-TOKEN'],'csrf');assert.equal(sent.credentials,'same-origin')
})
test('商品保存带已上传路径，明确清除传null',()=>{
 const form={categoryId:'1',name:'商品',specification:'单件',description:'',price:'1.00',stock:'1',status:'ON_SALE',imagePath:'/media/products/'+ 'a'.repeat(32)+'.png'}
 assert.equal(productInput(form).imagePath,form.imagePath)
 assert.equal(productInput({...form,imagePath:null}).imagePath,null)
})
