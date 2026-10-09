// AI辅助：验证真实请求契约与路由参数，不依赖数据库替身。
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFilters, productQuery } from '../src/api/catalog.js'
import { request, ApiError } from '../src/api/request.js'

test('分页、空搜索及大整数分类ID按接口约定处理', () => {
  assert.deepEqual(readFilters({page:'-1', keyword:'  笔记本  ', categoryId:'9007199254740993'}), {page:1, keyword:'笔记本', categoryId:'9007199254740993'})
  assert.equal(productQuery({page:2, keyword:'', categoryId:''}), 'page=2&size=10')
  assert.equal(new URLSearchParams(productQuery({page:1, keyword:'%_ &', categoryId:'2'})).get('keyword'), '%_ &')
  assert.equal(readFilters({page:['2','3'], categoryId:'abc'}).page, 1)
})
test('请求保留ID和金额字符串并发送同源Cookie', async () => {
  let options
  const data = await request('/api/products/105', { fetcher: async (url, init) => {
    options = init
    assert.equal(url, '/api/products/105')
    return new Response(JSON.stringify({id:'9007199254740993', price:'12.50'}))
  }})
  assert.equal(data.id, '9007199254740993')
  assert.equal(data.price, '12.50')
  assert.equal(options.credentials, 'same-origin')
})
test('后端404和代理非JSON错误提供可展示提示', async () => {
  await assert.rejects(request('/api/products/104', {fetcher: async () => new Response(JSON.stringify({code:'RESOURCE_NOT_FOUND',message:'商品不存在或已下架'}), {status:404})}), e => e instanceof ApiError && e.status === 404 && e.message.includes('下架'))
  await assert.rejects(request('/api/products', {fetcher: async () => new Response('Bad gateway', {status:502})}), /服务暂时不可用/)
})
