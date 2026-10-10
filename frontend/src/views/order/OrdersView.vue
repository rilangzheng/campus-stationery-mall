<script setup>
import {ref,watch,onBeforeUnmount,computed} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {auth} from '../../stores/auth.js'
import {getOrders} from '../../api/orders.js'
import {orderStatuses,orderQuery} from './lifecycle.js'
const route=useRoute(),router=useRouter(),data=ref(null),loading=ref(false),error=ref('')
const status=computed(()=>Object.hasOwn(orderStatuses,route.query.status)?route.query.status:'')
let controller
async function load(){
  controller?.abort();const current=controller=new AbortController(),owner=auth.state.user?.id
  data.value=null;error.value='';loading.value=true
  try{const result=await getOrders(orderQuery(route.query),current.signal);if(!current.signal.aborted&&auth.state.user?.id===owner)data.value=result}
  catch(e){if(!current.signal.aborted)error.value=e.message}
  finally{if(!current.signal.aborted)loading.value=false}
}
watch([()=>auth.state.user?.id,()=>route.fullPath],()=>{
  controller?.abort();data.value=null;loading.value=false;error.value=''
  if(auth.state.user?.role==='CUSTOMER')load()
},{immediate:true})
onBeforeUnmount(()=>controller?.abort())
function filter(event){router.push({path:'/orders',query:event.target.value?{status:event.target.value}:{}})}
function page(value){router.push({path:'/orders',query:{...(status.value?{status:status.value}:{}),page:String(value)}})}
</script>
<template>
<section class="order-page"><div class="cart-heading"><div><h1>我的订单</h1><p>按状态查看购买记录，进入详情继续处理。</p></div><RouterLink to="/products">继续选购 →</RouterLink></div>
  <div v-if="!auth.state.ready||auth.state.loading" class="state" role="status">正在恢复登录状态…</div>
  <div v-else-if="!auth.state.user" class="state"><h2>登录后查看本人订单</h2><RouterLink class="register-link" :to="{path:'/login',query:{next:'/orders'}}">前往登录</RouterLink></div>
  <div v-else-if="auth.state.user.role!=='CUSTOMER'" class="state">我的订单仅供顾客账号使用。</div>
  <template v-else>
    <label class="order-filter">订单状态 <select :value="status" :disabled="loading" @change="filter"><option value="">全部订单</option><option v-for="(label,code) in orderStatuses" :key="code" :value="code">{{label}}</option></select></label>
    <p v-if="error" class="form-error" role="alert">{{error}} <button class="text-button" @click="load">重新加载</button></p>
    <div v-if="loading" class="state" role="status">正在加载订单…</div>
    <template v-else-if="data"><div v-if="!data.items.length" class="state"><h2>当前筛选下暂无订单</h2><RouterLink to="/cart">去购物车结算 →</RouterLink></div>
      <div v-else class="orders-list"><article v-for="order in data.items" :key="order.id" class="order-card"><div><span class="status-pill">{{orderStatuses[order.status]||order.status}}</span><p class="order-number">订单号：{{order.orderNo}}</p><p class="order-note">{{new Date(order.createdAt).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})}}</p></div><div class="order-card-action"><strong>¥{{order.totalAmount}}</strong><RouterLink class="register-link" :to="'/orders/'+order.id">查看详情</RouterLink></div></article></div>
      <div class="pagination"><button :disabled="data.page<=1" @click="page(data.page-1)">上一页</button><span>第 {{data.page}} 页 · 共 {{data.total}} 笔</span><button :disabled="data.page*data.size>=data.total" @click="page(data.page+1)">下一页</button></div>
    </template>
  </template>
</section>
</template>
