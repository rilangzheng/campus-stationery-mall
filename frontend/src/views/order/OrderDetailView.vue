<script setup>
import {ref,watch,onBeforeUnmount} from 'vue'
import {useRoute} from 'vue-router'
import {auth} from '../../stores/auth.js'
import {getOrder,mockPayOrder,cancelOrder,confirmReceiptOrder} from '../../api/orders.js'
import {orderStatuses as statuses,runOrderAction} from './lifecycle.js'
const route=useRoute(),order=ref(null),loading=ref(false),error=ref(''),busy=ref(false),confirmCancel=ref(false),confirmReceipt=ref(false),uncertain=ref(false)
const time=value=>new Date(value).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})
let controller
async function load(){
  controller?.abort();const current=controller=new AbortController();const owner=auth.state.user?.id
  order.value=null;error.value='';confirmReceipt.value=false;confirmCancel.value=false;loading.value=true
  try{const data=await getOrder(route.params.id,current.signal);if(!current.signal.aborted && auth.state.user?.id===owner){order.value=data;uncertain.value=false}}
  catch(e){if(!current.signal.aborted)error.value=e.status===404?'订单不存在，或你没有权限查看此订单。':e.message}
  finally{if(!current.signal.aborted)loading.value=false}
}
watch([()=>auth.state.user?.id,()=>route.params.id],()=>{
  controller?.abort();order.value=null;error.value='';loading.value=false;confirmCancel.value=false;confirmReceipt.value=false;uncertain.value=false
  if(auth.state.user?.role==='CUSTOMER')load()
},{immediate:true})
onBeforeUnmount(()=>controller?.abort())
async function act(action){
  if(busy.value||loading.value||auth.state.pending||uncertain.value)return
  const id=route.params.id,owner=auth.state.user?.id;busy.value=true;error.value='';confirmCancel.value=false;confirmReceipt.value=false
  try{
    const result=await runOrderAction(()=>action==='receipt'?confirmReceiptOrder(id):action?mockPayOrder(id):cancelOrder(id),()=>getOrder(id))
    if(route.params.id===id&&auth.state.user?.id===owner){if(result.order)order.value=result.order;error.value=result.message;uncertain.value=result.uncertain}
  }finally{busy.value=false}
}
</script>
<template>
<section class="order-page"><div class="cart-heading"><div><h1>订单详情</h1><p>查看本次购买的商品与收货信息。</p></div><RouterLink to="/products">继续选购 →</RouterLink></div>
  <div v-if="!auth.state.ready||auth.state.loading" class="state" role="status">正在恢复登录状态…</div>
  <div v-else-if="!auth.state.user" class="state"><h2>登录后查看本人订单</h2><RouterLink class="register-link" :to="{path:'/login',query:{next:route.fullPath}}">前往登录</RouterLink></div>
  <div v-else-if="auth.state.user.role!=='CUSTOMER'" class="state">该页面仅供顾客查看本人订单。</div>
  <template v-else>
    <p v-if="error" class="form-error" role="alert">{{error}} <button class="text-button" :disabled="busy" @click="load">重新加载</button></p>
    <div v-if="loading" class="state" role="status">正在加载订单…</div>
    <template v-else-if="order"><div class="order-status"><span class="status-pill">{{statuses[order.status]||order.status}}</span><h2>{{order.status==='PAID'?'模拟支付已完成':order.status==='CANCELLED'?'订单已取消':order.status==='SHIPPED'?'商品已发货':order.status==='COMPLETED'?'订单已完成':'订单已保存'}}</h2><p>订单号：<span class="order-number">{{order.orderNo}}</span></p><p>创建时间：{{time(order.createdAt)}}</p><p v-if="order.paidAt">模拟付款时间：{{time(order.paidAt)}}</p><p v-if="order.shippedAt">发货时间：{{time(order.shippedAt)}}</p><p v-if="order.completedAt">收货时间：{{time(order.completedAt)}}</p><p v-if="order.cancelledAt">取消时间：{{time(order.cancelledAt)}}</p><p v-if="order.allowedActions.includes('MOCK_PAYMENT')||order.paymentMethod==='MOCK'" class="order-note">模拟支付，无真实扣款。</p><p v-if="order.status==='CANCELLED'" class="order-note">订单库存已恢复，商品不会自动放回购物车。</p><div class="order-actions"><button v-if="order.allowedActions.includes('MOCK_PAYMENT')" class="register-link" :disabled="busy||auth.state.pending||uncertain" @click="act(true)">{{busy?'处理中…':'确认模拟支付'}}</button><button v-if="order.allowedActions.includes('CANCEL')" :disabled="busy||auth.state.pending||uncertain" @click="confirmCancel=true">取消订单</button><button v-if="order.allowedActions.includes('CONFIRM_RECEIPT')" class="register-link" :disabled="busy||auth.state.pending||uncertain" @click="confirmReceipt=true">确认收货</button><RouterLink to="/orders">返回我的订单 →</RouterLink></div><div v-if="confirmReceipt" class="cancel-confirm"><p>请确认已收到并核对本订单商品。确认后订单将标记为已完成。</p><button :disabled="busy||auth.state.pending" @click="act('receipt')">已收到，确认完成</button><button :disabled="busy" @click="confirmReceipt=false">暂不确认</button></div><div v-if="confirmCancel" class="cancel-confirm"><p>取消后恢复商品库存。确认取消这笔待付款订单？</p><button :disabled="busy" @click="act(false)">确认取消</button><button :disabled="busy" @click="confirmCancel=false">保留订单</button></div></div>
      <div class="order-layout"><section class="receiver-panel"><h2>收货信息</h2><p>{{order.receiver.name}} · {{order.receiver.phone}}</p><p>{{order.receiver.address}}</p><p class="order-note">通知邮箱：{{order.notificationEmail}}</p><RouterLink to="/cart">返回购物车 →</RouterLink></section>
      <section class="order-preview"><h2>订单商品快照</h2><article v-for="item in order.items" :key="item.id" class="order-line"><div><h3>{{item.productName}}</h3><p>{{item.specification}}</p><p>¥{{item.unitPrice}} × {{item.quantity}}</p></div><strong>¥{{item.lineTotal}}</strong></article><div class="order-total"><span>订单总额</span><strong>¥{{order.totalAmount}}</strong></div></section></div>
    </template>
  </template>
</section>
</template>
