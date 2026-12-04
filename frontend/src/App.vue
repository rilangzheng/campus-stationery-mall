<script setup>
import { onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from './stores/auth.js'
const router=useRouter(), logoutError=ref('')
const icpRecord=import.meta.env?.VITE_ICP_RECORD || ''
watch(()=>auth.state.user,()=>{logoutError.value=''})
watch(()=>auth.state.user?.id,(id,previous)=>{
  if(previous&&previous!==id){try{window.sessionStorage.removeItem('stationery.checkout.'+previous)}catch{}}
})
async function logout() {
  logoutError.value=''
  try {await auth.logout();await router.replace('/products')}
  catch(e) {logoutError.value=e.code==='CSRF_INVALID'?'请求校验已刷新，请再次点击退出。':e.message}
}
function refreshIdentity() {
  logoutError.value=''
  return auth.initialize()
}
onMounted(()=>{auth.initialize();window.addEventListener('focus',refreshIdentity)})
onBeforeUnmount(()=>window.removeEventListener('focus',refreshIdentity))
</script>
<template>
  <header class="site-header"><div class="shell header-inner"><RouterLink class="brand" to="/products"><span class="brand-mark">青</span><span>青禾<span class="brand-sub">校园文具与学习用品商城</span></span></RouterLink><nav class="account-nav" aria-label="账户"><span v-if="auth.state.loading" role="status">正在恢复登录状态…</span><template v-else-if="auth.state.user"><span>你好，{{ auth.state.user.username }}<small class="role-label">{{ auth.state.user.role==='ADMIN'?'管理员':'顾客' }}</small></span><button :disabled="auth.state.pending" @click="logout">{{ auth.state.pending?'处理中…':'退出登录' }}</button></template><template v-else-if="!auth.state.error"><RouterLink to="/login">登录</RouterLink><RouterLink class="register-link" to="/register">注册</RouterLink></template><button v-else @click="refreshIdentity">刷新登录状态</button></nav></div></header>
  <div v-if="auth.state.error || logoutError" class="shell auth-warning" role="alert">{{ logoutError || auth.state.error }} <button class="text-button" @click="refreshIdentity">刷新登录状态</button></div>
  <nav class="shell shop-nav" aria-label="商城导航"><RouterLink to="/products">商品目录</RouterLink><template v-if="!auth.state.user || auth.state.user.role==='CUSTOMER'"><RouterLink to="/cart">我的购物车</RouterLink><RouterLink to="/orders">我的订单</RouterLink></template><template v-if="auth.state.user?.role==='ADMIN'"><RouterLink to="/admin/categories">分类管理</RouterLink><RouterLink to="/admin/products">商品管理</RouterLink><RouterLink to="/admin/orders">订单管理</RouterLink><RouterLink to="/admin/statistics">销售统计</RouterLink><RouterLink to="/admin/customers">客户管理</RouterLink></template></nav>
  <main class="shell"><RouterView /></main>
  <footer class="site-footer"><div class="shell footer-inner"><span class="footer-brand">青禾 <span>校园文具与学习用品</span></span><span>把灵感，写进日常。</span></div><div v-if="icpRecord" class="shell footer-legal"><a href="https://beian.miit.gov.cn/" target="_blank" rel="noopener noreferrer">{{icpRecord}}</a></div></footer>
</template>
