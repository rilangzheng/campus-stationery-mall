import { request } from './request.js'

const customersPath = '/api/admin/customers'
const customerPath = id => customersPath + '/' + encodeURIComponent(id)

export function getCustomers(page, keyword, signal, send = request) {
  const params = new URLSearchParams({ page: String(page) })
  if (keyword) params.set('keyword', keyword)
  return send(customersPath + '?' + params, { signal })
}

export function getCustomer(id, signal, send = request) {
  return send(customerPath(id), { signal })
}

export function getProductViews(id, page, signal, send = request) {
  return history(id, 'product-views', page, signal, send)
}

export function getPurchases(id, page, signal, send = request) {
  return history(id, 'purchases', page, signal, send)
}

function history(id, resource, page, signal, send) {
  const params = new URLSearchParams({ page: String(page) })
  return send(customerPath(id) + '/' + resource + '?' + params, { signal })
}
