import { test } from 'node:test'
import assert from 'node:assert/strict'
import { getCustomers, getCustomer, getProductViews, getPurchases } from '../src/api/customers.js'
import { createAuthStore } from '../src/stores/auth.js'
import { safeNext } from '../src/views/auth/navigation.js'

test('customer requests encode search and keep separate history pagination', async () => {
  const paths = []
  const send = async path => { paths.push(path) }
  await getCustomers(2, 'a+b_%', undefined, send)
  await getCustomer('9223372036854775807', undefined, send)
  await getProductViews('42', 3, undefined, send)
  await getPurchases('42', 1, undefined, send)
  assert.deepEqual(paths, [
    '/api/admin/customers?page=2&keyword=a%2Bb_%25',
    '/api/admin/customers/9223372036854775807',
    '/api/admin/customers/42/product-views?page=3',
    '/api/admin/customers/42/purchases?page=1'
  ])
})

test('only an authenticated customer submits a product view with the session CSRF token', async () => {
  for (const role of ['CUSTOMER', 'ADMIN', null]) {
    const events = []
    const auth = createAuthStore(async (path, options) => {
      if (path.endsWith('/csrf')) return { token: 'fixture-csrf' }
      if (path.endsWith('/me')) {
        if (role) return { role }
        throw Object.assign(new Error('login required'), { status: 401 })
      }
      events.push({ path, ...options })
    })
    await auth.initialize()
    await auth.recordProductView('105')
    assert.deepEqual(events, role === 'CUSTOMER' ? [{
      path: '/api/customer-activity/product-views/105', method: 'POST', token: 'fixture-csrf'
    }] : [])
    assert.equal(auth.state.pending, false)
  }
})

test('login returns to known customer administration pages', () => {
  assert.equal(safeNext('/admin/customers'), '/admin/customers')
  assert.equal(safeNext('/admin/customers/123'), '/admin/customers/123')
  assert.equal(safeNext('/admin/customers/123/escape'), '/products')
})
