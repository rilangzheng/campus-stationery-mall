// AI辅助：ID始终保留字符串；路由仅采纳已实现的筛选参数。
import { request } from './request.js'
export function readFilters(query) {
  const page = typeof query.page === 'string' && /^[1-9]\d*$/.test(query.page) && Number(query.page) <= 2147483647 ? Number(query.page) : 1
  const keyword = typeof query.keyword === 'string' ? query.keyword.trim() : ''
  const categoryId = typeof query.categoryId === 'string' && /^[1-9]\d{0,18}$/.test(query.categoryId) && BigInt(query.categoryId) <= 9223372036854775807n ? query.categoryId : ''
  return {page, keyword, categoryId}
}
export function productQuery({page, keyword, categoryId}) {
  const query = new URLSearchParams({page:String(page), size:'10'})
  if (keyword) query.set('keyword', keyword)
  if (categoryId) query.set('categoryId', categoryId)
  return query.toString()
}
export const getCategories = (signal) => request('/api/categories', {signal})
export const getProducts = (filters, signal) => request('/api/products?' + productQuery(filters), {signal})
export const getProduct = (id, signal) => request('/api/products/' + encodeURIComponent(id), {signal})
