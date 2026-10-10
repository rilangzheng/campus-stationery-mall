<script setup>
import {computed,reactive,ref,watch,onBeforeUnmount} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {auth} from '../../stores/auth.js'
import {getCart} from '../../api/cart.js'
import {createOrder} from '../../api/orders.js'
import {createCheckoutAttempt,parseSelection,validateReceiver} from './checkout.js'
import {summarizeCart} from '../cart/cartSummary.js'
const route=useRoute(),router=useRouter(),items=ref([]),loading=ref(false),busy=ref(false),error=ref(''),errors=ref({}),pending=ref(null),valid=ref(false)
const form=reactive({name:'',phone:'',address:''})
// 访问被禁用的sessionStorage时，仅提交动作显示实际错误，页面仍可读取购物车。
const storage={getItem:key=>window.sessionStorage.getItem(key),setItem:(key,value)=>window.sessionStorage.setItem(key,value),removeItem:key=>window.sessionStorage.removeItem(key)}
const attempt=createCheckoutAttempt({storage,uuid:()=>crypto.randomUUID(),send:createOrder})
const summary=computed(()=>summarizeCart(items.value))
const disabled=computed(()=>busy.value||loading.value||auth.state.pending)
let controller
function resume(userId) {
  pending.value=attempt.restore(userId)
  if(!pending.value)return false
  Object.assign(form,pending.value.request.receiver);items.value=pending.value.preview;valid.value=true;return true
}
async function load() {
  controller?.abort();const current=controller=new AbortController(),owner=auth.state.user?.id
  error.value='';valid.value=false;items.value=[]
  if(resume(owner)){loading.value=false;return}
  const selected=parseSelection(route.query.products)
  if(!selected.length){error.value='请先在购物车勾选1至20种可结算商品。';return}
  loading.value=true
  try{
    const cart=await getCart(current.signal)
    if(current.signal.aborted || auth.state.user?.id!==owner)return
    items.value=cart.items.filter(i=>selected.includes(i.product.id))
    if(items.value.length!==selected.length || items.value.some(i=>!i.available))error.value='所选商品已变化、缺货或下架，请返回购物车调整。'
    else valid.value=true
  }catch(e){if(!current.signal.aborted)error.value=e.message}
  finally{if(!current.signal.aborted)loading.value=false}
}
watch([()=>auth.state.user?.id,()=>route.query.products],([id],[oldId]=[])=>{
  controller?.abort();items.value=[];pending.value=null;valid.value=false;errors.value={};error.value='';loading.value=false
  Object.assign(form,{name:'',phone:'',address:''})
  if(oldId && oldId!==id)attempt.clear(oldId)
  if(auth.state.user?.role==='CUSTOMER')load()
},{immediate:true})
onBeforeUnmount(()=>controller?.abort())
async function submit() {
  if(disabled.value || !valid.value)return
  errors.value=validateReceiver(form);error.value=''
  if(Object.keys(errors.value).length)return
  const owner=auth.state.user.id;busy.value=true
  try{
    const order=await attempt.submit(owner,items.value.map(i=>({productId:i.product.id,quantity:i.quantity})),form,items.value)
    if(auth.state.user?.id===owner)await router.replace('/orders/'+order.id)
  }catch(e){
    if(auth.state.user?.id!==owner)return
    pending.value=attempt.restore(owner)
    error.value=e.code==='CSRF_INVALID'?'请求校验已刷新，请使用原订单信息重试。':e.message
    if([400,409].includes(e.status)){valid.value=false;error.value+=' 请返回购物车调整后重新确认订单。'}
    errors.value=Object.fromEntries(Object.entries(e.fieldErrors||{}).map(([key,value])=>[key.replace('receiver.',''),value]))
  }finally{busy.value=false}
}
</script>
<template>
<section class="order-page"><div class="cart-heading"><div><h1>确认订单</h1><p>核对学习用品与校园收货信息。</p></div><RouterLink to="/cart">返回购物车 →</RouterLink></div>
  <div v-if="!auth.state.ready||auth.state.loading" class="state" role="status">正在恢复登录状态…</div>
  <div v-else-if="!auth.state.user" class="state"><h2>登录后确认订单</h2><RouterLink class="register-link" :to="{path:'/login',query:{next:route.fullPath}}">前往登录</RouterLink></div>
  <div v-else-if="auth.state.user.role!=='CUSTOMER'" class="state">订单仅供顾客账号使用。</div>
  <template v-else>
    <p v-if="error" class="form-error" role="alert">{{error}}</p>
    <p v-if="pending" class="success-message" role="status">订单结果尚待确认，已保留原订单信息。请重试确认结果，勿重复选购下单。</p>
    <div v-if="loading" class="state" role="status">正在核对购物车…</div>
    <div v-else class="order-layout"><form class="receiver-panel" novalidate @submit.prevent="submit"><h2>校园收货信息</h2>
      <label for="receiver-name">收货人</label><input id="receiver-name" v-model="form.name" autocomplete="name" maxlength="30" :disabled="disabled||!!pending" :aria-invalid="!!errors.name" aria-describedby="name-error"><small id="name-error" class="field-error">{{errors.name}}</small>
      <label for="receiver-phone">手机号</label><input id="receiver-phone" v-model="form.phone" type="tel" autocomplete="tel" maxlength="11" :disabled="disabled||!!pending" :aria-invalid="!!errors.phone" aria-describedby="phone-error"><small id="phone-error" class="field-error">{{errors.phone}}</small>
      <label for="receiver-address">校园收货地址</label><textarea id="receiver-address" v-model="form.address" autocomplete="street-address" maxlength="200" rows="3" :disabled="disabled||!!pending" :aria-invalid="!!errors.address" aria-describedby="address-error" placeholder="例如：校区、宿舍楼、收货地点"></textarea><small id="address-error" class="field-error">{{errors.address}}</small>
      <p class="order-note">通知邮箱：{{auth.state.user.email}}。下单时保存邮箱与商品快照；当前金额为预览，实际金额以下单结果为准。</p>
      <button class="auth-submit" :disabled="disabled||!valid" type="submit">{{busy?'正在提交…':pending?'重试确认订单结果':'提交订单'}}</button>
    </form><aside class="order-preview"><h2>本次结算商品</h2><article v-for="item in items" :key="item.product.id" class="order-line"><div><h3>{{item.product.name}}</h3><p>{{item.product.specification}}</p><p>¥{{item.product.price}} × {{item.quantity}}</p></div><strong>¥{{item.lineTotal}}</strong></article><div class="order-total"><span>共 {{summary.quantity}} 件</span><strong>¥{{summary.total}}</strong></div><p class="order-note">下单成功后清理本次勾选项，其他购物车商品保留。</p></aside></div>
  </template>
</section>
</template>
