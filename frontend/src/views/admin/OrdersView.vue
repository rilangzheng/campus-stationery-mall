<script setup>
import {computed,reactive,ref,watch,onBeforeUnmount} from 'vue'
import {auth} from '../../stores/auth.js'
import {getAdminOrders} from '../../api/adminOrders.js'
import {orderStatuses} from '../order/lifecycle.js'
import '../../admin.css'
const filters=reactive({page:1,status:'',orderNo:'',startDate:'',endDate:''}),rows=ref([]),total=ref(0),loading=ref(false),error=ref('')
const admin=computed(()=>auth.state.user?.role==='ADMIN'),pages=computed(()=>Math.max(1,Math.ceil(total.value/10)))
let controller,serial=0
async function load(){controller?.abort();const seq=++serial;rows.value=[];total.value=0;error.value='';if(!admin.value){loading.value=false;return}controller=new AbortController();loading.value=true
 try{const data=await getAdminOrders(filters,controller.signal);if(seq===serial){rows.value=data.items;total.value=data.total}}
 catch(e){if(seq===serial&&e.name!=='AbortError')error.value=e.message}finally{if(seq===serial)loading.value=false}}
function search(){filters.page=1;load()}
function page(delta){filters.page+=delta;load()}
watch([()=>auth.state.ready,()=>auth.state.user?.id,()=>auth.state.user?.role],()=>{filters.page=1;load()},{immediate:true})
onBeforeUnmount(()=>{serial++;controller?.abort()})
const time=v=>new Date(v).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})
</script>
<template><section class="admin-panel"><span class="eyebrow">管理员工作台</span><h1>订单管理</h1><p>查询订单，核对付款与收货信息后安排发货。</p>
 <p v-if="!auth.state.ready||auth.state.loading" role="status">正在恢复登录状态…</p>
 <div v-else-if="!auth.state.user" class="state"><p>请使用管理员账号登录。</p><RouterLink :to="{path:'/login',query:{next:'/admin/orders'}}">前往登录</RouterLink></div>
 <p v-else-if="!admin" role="alert">当前账号没有订单管理权限。</p>
 <template v-else><form class="admin-filters" @submit.prevent="search"><label>订单状态<select v-model="filters.status" :disabled="loading"><option value="">全部状态</option><option v-for="(label,value) in orderStatuses" :key="value" :value="value">{{label}}</option></select></label><label>订单编号<input v-model="filters.orderNo" maxlength="32" placeholder="完整订单编号" :disabled="loading"></label><label>开始日期<input v-model="filters.startDate" type="date" :disabled="loading"></label><label>结束日期<input v-model="filters.endDate" type="date" :disabled="loading"></label><button :disabled="loading">查询订单</button></form>
 <p v-if="error" class="form-error" role="alert">{{error}} <button @click="load">重试查询</button></p><p v-if="loading" role="status">正在加载订单…</p>
 <template v-else><h2>订单列表（{{total}}）</h2><p v-if="!rows.length&&!error">暂无符合条件的订单。</p><article v-for="order in rows" :key="order.id" class="admin-order-row"><div><span class="status-pill">{{orderStatuses[order.status]}}</span><h3 class="order-number">{{order.orderNo}}</h3><p>¥{{order.totalAmount}} · {{time(order.createdAt)}}</p></div><RouterLink :to="'/admin/orders/'+order.id">查看订单</RouterLink></article><div class="admin-pagination"><button :disabled="filters.page===1" @click="page(-1)">上一页</button><span>第 {{filters.page}} 页 / 共 {{pages}} 页</span><button :disabled="filters.page>=pages" @click="page(1)">下一页</button></div></template></template></section></template>
