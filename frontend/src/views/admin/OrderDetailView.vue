<script setup>
import {ref,watch,onBeforeUnmount,computed} from 'vue'
import {useRoute} from 'vue-router'
import {auth} from '../../stores/auth.js'
import {getAdminOrder,shipOrder,cancelAdminOrder} from '../../api/adminOrders.js'
import {orderStatuses,runOrderAction} from '../order/lifecycle.js'
const route=useRoute(),order=ref(null),loading=ref(false),busy=ref(false),error=ref(''),confirm=ref(false),confirmCancel=ref(false),uncertain=ref(false)
const admin=computed(()=>auth.state.user?.role==='ADMIN'),blocked=computed(()=>busy.value||loading.value||auth.state.pending||auth.state.loading)
let controller,serial=0,disposed=false
async function load(){controller?.abort();const seq=++serial;order.value=null;error.value='';confirm.value=false;confirmCancel.value=false;if(!admin.value){loading.value=false;return}controller=new AbortController();loading.value=true
 try{const data=await getAdminOrder(route.params.id,controller.signal);if(seq===serial){order.value=data;uncertain.value=false}}
 catch(e){if(seq===serial&&e.name!=='AbortError')error.value=e.message}finally{if(seq===serial)loading.value=false}}
async function ship(cancel=false){if(blocked.value||uncertain.value||!admin.value)return;const owner=auth.state.user.id,id=route.params.id;busy.value=true;confirm.value=false;confirmCancel.value=false;error.value=''
 try{const result=await runOrderAction(()=>cancel?cancelAdminOrder(id):shipOrder(id),()=>getAdminOrder(id));if(!disposed&&owner===auth.state.user?.id&&id===route.params.id){if(result.order)order.value=result.order;uncertain.value=result.uncertain;error.value=result.message}}
 finally{busy.value=false}}
watch([()=>auth.state.ready,()=>auth.state.user?.id,()=>auth.state.user?.role,()=>route.params.id],load,{immediate:true})
onBeforeUnmount(()=>{disposed=true;serial++;controller?.abort()})
const time=v=>new Date(v).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})
const notificationStates={PENDING:'待发送',PROCESSING:'发送中',SENT:'已发送',FAILED:'发送失败'}
</script>
<template><section class="order-page"><div class="cart-heading"><h1>管理订单详情</h1><RouterLink to="/admin/orders">返回订单管理 →</RouterLink></div>
 <p v-if="!auth.state.ready||auth.state.loading" role="status">正在恢复登录状态…</p><div v-else-if="!auth.state.user" class="state"><p>请使用管理员账号登录。</p><RouterLink :to="{path:'/login',query:{next:route.fullPath}}">前往登录</RouterLink></div><p v-else-if="!admin" role="alert">当前账号没有订单管理权限。</p>
 <template v-else><p v-if="error" role="alert" class="form-error">{{error}}</p><button :disabled="blocked" @click="load">重新读取订单</button><p v-if="loading" role="status">正在加载订单…</p>
 <template v-else-if="order"><div class="order-status"><span class="status-pill">{{orderStatuses[order.status]}}</span><h2 class="order-number">{{order.orderNo}}</h2><p>顾客：{{order.customer.username}}</p><p>创建时间：{{time(order.createdAt)}}</p><p v-if="order.paidAt">付款时间：{{time(order.paidAt)}}</p><p v-if="order.completedAt">收货时间：{{time(order.completedAt)}}</p><p v-if="order.shippedAt">发货时间：{{time(order.shippedAt)}}</p><p v-if="order.paymentMethod==='MOCK'" class="order-note">模拟支付，无真实扣款。</p><button v-if="order.allowedActions.includes('SHIP')" class="register-link" :disabled="blocked||uncertain" @click="confirm=true">安排发货</button>
 <button v-if="order.allowedActions.includes('CANCEL')" :disabled="blocked||uncertain" @click="confirmCancel=true">取消待付款订单</button><div v-if="confirmCancel" class="cancel-confirm"><p>取消后将恢复库存，确认取消这笔待付款订单？</p><button :disabled="blocked" @click="ship(true)">确认取消订单</button><button :disabled="blocked" @click="confirmCancel=false">保留订单</button></div><div v-if="confirm" class="cancel-confirm"><p>已核对收货信息并准备发出商品？确认后订单将标记为已发货。</p><button :disabled="blocked" @click="ship(false)">确认发货</button><button :disabled="blocked" @click="confirm=false">暂不发货</button></div></div>
 <div class="order-layout"><section class="receiver-panel"><h2>收货信息</h2><p>{{order.receiver.name}} · {{order.receiver.phone}}</p><p>{{order.receiver.address}}</p><p>下单通知邮箱：{{order.notificationEmail}}</p><h2>发货通知</h2><p v-if="!order.notification">尚未创建通知任务。</p><template v-else><p>通知状态：{{notificationStates[order.notification.status]}}</p><p>发送尝试：{{order.notification.attempts}} 次</p><p>收件人：{{order.notification.recipient}}</p></template><p class="order-note">当前仅记录通知任务，邮件发送功能尚未接入。</p></section><section class="order-preview"><h2>订单商品快照</h2><article v-for="item in order.items" :key="item.id" class="order-line"><div><h3>{{item.productName}}</h3><p>{{item.specification}}</p><p>¥{{item.unitPrice}} × {{item.quantity}}</p></div><strong>¥{{item.lineTotal}}</strong></article><div class="order-total"><span>订单总额</span><strong>¥{{order.totalAmount}}</strong></div></section></div></template></template></section></template>
