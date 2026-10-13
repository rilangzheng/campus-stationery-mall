import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { createRenderer, nextTick } from 'vue'
import { parse, compileScript } from '@vue/compiler-sfc'
import { createRouter, createMemoryHistory } from 'vue-router'
import { auth, createAuthStore } from '../src/stores/auth.js'

const { descriptor } = parse(await readFile(new URL('../src/App.vue', import.meta.url), 'utf8'))
let source = compileScript(descriptor, { id: 'auth-warning-test', inlineTemplate: true }).content
source = source.replace(/from ["'](vue|vue-router)["']/g, (_, name) => `from "${import.meta.resolve(name)}"`)
source = source.replace(/from ['"]\.\/stores\/auth.js['"]/, `from "${new URL('../src/stores/auth.js', import.meta.url)}"`)
const App = (await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'))).default
const node = (type, text = '') => ({type, text, children: [], props: {}, parent: null})
const remove = el => { const i = el.parent?.children.indexOf(el); if (i >= 0) el.parent.children.splice(i, 1); el.parent = null }
const renderer = createRenderer({
  createElement: node, createText: text => node('#text', text), createComment: text => node('#comment', text),
  setText: (el, text) => {el.text = text}, setElementText: (el, text) => {el.text = text; el.children = []},
  patchProp: (el, key, previous, value) => {el.props[key] = value},
  insert(el, parent, anchor) { if (el.parent) remove(el); el.parent = parent; const i = parent.children.indexOf(anchor); parent.children.splice(i < 0 ? parent.children.length : i, 0, el) },
  remove, parentNode: el => el.parent, nextSibling: el => el.parent?.children[el.parent.children.indexOf(el) + 1]
})
const flatten = el => [el, ...el.children.flatMap(flatten)]
const textOf = el => el.text + el.children.map(textOf).join('')
const settle = async () => {for (let i = 0; i < 20; i++) await Promise.resolve(); await nextTick()}

for (const recovery of ['refresh', 'login', 'refresh-failure']) {
  test(`退出请求失败后 ${recovery} 展示当前身份恢复结果`, async () => {
    const saved = {...auth}, previousWindow = globalThis.window
    let refreshFails = false
    const user = {id: 'test-user', username: 'test-customer', role: 'CUSTOMER'}
    Object.assign(auth, createAuthStore(async path => {
      if (path.endsWith('/csrf') && refreshFails) throw new Error('新的身份查询失败')
      if (path.endsWith('/csrf')) return {token: 'test-token'}
      if (path.endsWith('/me') || path.endsWith('/login')) return {...user}
      if (path.endsWith('/logout')) throw new Error('测试断线')
      throw new Error('Unexpected request')
    }))
    globalThis.window = {addEventListener() {}, removeEventListener() {}, sessionStorage: {removeItem() {}}}
    const router = createRouter({history: createMemoryHistory(), routes: [{path: '/:pathMatch(.*)*', component: {render: () => null}}]})
    await router.push('/products'); await router.isReady()
    const root = node('root'), app = renderer.createApp(App)
    app.use(router); app.mount(root)
    try {
      await settle()
      await flatten(root).find(el => el.type === 'button' && textOf(el) === '退出登录').props.onClick()
      await settle()
      assert.ok(flatten(root).some(el => el.props.role === 'alert' && textOf(el).includes('测试断线')))
      refreshFails = recovery === 'refresh-failure'
      if (recovery.startsWith('refresh')) await flatten(root).find(el => el.type === 'button' && textOf(el) === '刷新登录状态').props.onClick()
      else await auth.login({username: 'test-customer', password: 'test-only-password'})
      await settle()
      assert.equal(auth.state.user.id, 'test-user')
      const alerts = flatten(root).filter(el => el.props.role === 'alert')
      if (refreshFails) {
        assert.equal(alerts.length, 1)
        assert.ok(textOf(alerts[0]).includes('新的身份查询失败'))
        assert.ok(!textOf(alerts[0]).includes('测试断线'))
      } else assert.equal(alerts.length, 0)
    } finally {app.unmount(); Object.assign(auth, saved); globalThis.window = previousWindow}
  })
}
