<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getCustomer, getCustomers, getProductViews, getPurchases } from '../../api/customers.js'
import { auth } from '../../stores/auth.js'
import { orderStatuses } from '../order/lifecycle.js'
import '../../admin.css'

const route = useRoute()
const id = computed(() => route.params.id)
const admin = computed(() => auth.state.user?.role === 'ADMIN')
const keyword = ref('')
const appliedKeyword = ref('')
const activity = ref('views')
const page = ref(1)
const refresh = ref(0)
const customer = ref(null)
const rows = ref([])
const total = ref(0)
const size = ref(10)
const loading = ref(false)
const error = ref('')
const pages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

watch(id, () => {
  page.value = 1
  activity.value = 'views'
}, { flush: 'sync' })

watch(
  [id, () => admin.value ? auth.state.user?.id : undefined, activity, page, appliedKeyword, refresh],
  async ([customerId, adminId, type, targetPage, search], _, onCleanup) => {
    customer.value = null
    rows.value = []
    total.value = 0
    error.value = ''
    loading.value = Boolean(adminId)
    if (!adminId) return

    const controller = new AbortController()
    const { signal } = controller
    onCleanup(() => controller.abort())
    try {
      if (customerId) {
        const getHistory = type === 'views' ? getProductViews : getPurchases
        const [profile, result] = await Promise.all([
          getCustomer(customerId, signal),
          getHistory(customerId, targetPage, signal)
        ])
        if (signal.aborted) return
        customer.value = profile
        apply(result)
      } else {
        const result = await getCustomers(targetPage, search, signal)
        if (!signal.aborted) apply(result)
      }
    } catch (cause) {
      if (!signal.aborted) error.value = cause.message
    } finally {
      if (!signal.aborted) loading.value = false
    }
  },
  { immediate: true }
)

function apply(result) {
  rows.value = result.items
  total.value = result.total
  size.value = result.size
  if (page.value > pages.value) page.value = pages.value
}

function search() {
  page.value = 1
  appliedKeyword.value = keyword.value.trim()
  refresh.value++
}

function chooseActivity(type) {
  if (activity.value === type) return
  page.value = 1
  activity.value = type
}

const time = value => new Date(value).toLocaleString('zh-CN', { timeZone: 'Asia/Shanghai', hour12: false })
</script>

<template>
  <section class="admin-panel">
    <RouterLink v-if="id && admin" class="back-link" to="/admin/customers">← 返回客户列表</RouterLink>
    <h1>{{ id ? '客户详情' : '客户管理' }}</h1>
    <p v-if="!auth.state.ready || auth.state.loading" role="status">正在恢复登录状态…</p>
    <div v-else-if="!auth.state.user" class="state">
      <p>请使用管理员账号登录。</p>
      <RouterLink :to="{ path: '/login', query: { next: route.path } }">前往登录</RouterLink>
    </div>
    <p v-else-if="!admin" role="alert">当前账号没有客户管理权限。</p>
    <template v-else>
      <form v-if="!id" class="admin-filters" @submit.prevent="search">
        <label>用户名<input v-model="keyword" maxlength="20" placeholder="输入用户名"></label>
        <button :disabled="loading">查询</button>
      </form>
      <div v-else>
        <div v-if="customer">
          <h2>{{ customer.username }}</h2>
          <p>注册时间 {{ time(customer.createdAt) }}</p>
        </div>
        <div class="admin-pagination" role="group" aria-label="客户记录类型">
          <button :aria-pressed="activity === 'views'" @click="chooseActivity('views')">浏览记录</button>
          <button :aria-pressed="activity === 'purchases'" @click="chooseActivity('purchases')">购买记录</button>
        </div>
      </div>
      <p v-if="error" class="form-error" role="alert">
        {{ error }} <button @click="refresh++">重试</button>
      </p>
      <p v-else-if="loading" role="status">正在加载客户数据…</p>
      <template v-else>
        <h2>{{ !id ? '客户列表' : activity === 'views' ? '浏览记录' : '购买记录' }}（{{ total }}）</h2>
        <p v-if="!rows.length">暂无记录。</p>
        <template v-else>
          <article v-for="row in rows" :key="row.id || row.orderId" class="admin-order-row">
            <template v-if="!id">
              <div><h3>{{ row.username }}</h3><p>注册时间 {{ time(row.createdAt) }}</p></div>
              <RouterLink :to="'/admin/customers/' + row.id">查看客户</RouterLink>
            </template>
            <div v-else-if="activity === 'views'">
              <h3>{{ row.productName }}</h3>
              <p>商品编号 {{ row.productId }} · {{ time(row.viewedAt) }}</p>
            </div>
            <template v-else>
              <div>
                <span class="status-pill">{{ orderStatuses[row.status] }}</span>
                <h3 class="order-number">{{ row.orderNo }}</h3>
                <p>¥{{ row.totalAmount }} · 付款时间 {{ time(row.paidAt) }}</p>
              </div>
              <RouterLink :to="'/admin/orders/' + row.orderId">查看订单</RouterLink>
            </template>
          </article>
          <div class="admin-pagination">
            <button :disabled="page === 1" @click="page--">上一页</button>
            <span>第 {{ page }} 页 / 共 {{ pages }} 页</span>
            <button :disabled="page >= pages" @click="page++">下一页</button>
          </div>
        </template>
      </template>
    </template>
  </section>
</template>
