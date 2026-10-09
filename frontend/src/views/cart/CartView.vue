<script setup>
import {ref,computed,watch,onBeforeUnmount} from 'vue'
import {auth} from '../../stores/auth.js'
import {getCart,updateCart,deleteCart} from '../../api/cart.js'
import {summarizeCart,validQuantity} from './cartSummary.js'
import ProductImage from '../../components/ProductImage.vue'
const items=ref([]), drafts=ref({}), loading=ref(false), busy=ref(false),error=ref(''),message=ref('')
const summary=computed(()=>summarizeCart(items.value))
const disabled=computed(()=>busy.value||loading.value||auth.state.pending)
let current
async function load() {
  current?.abort();const controller=current=new AbortController()
  loading.value=true;error.value=''
  try {
    const data=await getCart(controller.signal)
    if(!controller.signal.aborted){items.value=data.items;drafts.value=Object.fromEntries(data.items.map(i=>[i.id,String(i.quantity)]))}
  }catch(e){if(!controller.signal.aborted)error.value=e.message}
  finally{if(!controller.signal.aborted)loading.value=false}
}
watch(()=>auth.state.user?.id,()=>{
  current?.abort();items.value=[];drafts.value={};error.value='';message.value='';loading.value=false
  if(auth.state.user?.role==='CUSTOMER')load()
},{immediate:true})
onBeforeUnmount(()=>current?.abort())
async function change(item,remove=false){
  error.value='';message.value=''
  if(!remove && !validQuantity(drafts.value[item.id])){error.value='数量须为1至99的整数，删除请点击移除。';return}
  busy.value=true
  try {
    if(remove)await deleteCart(item.id);else await updateCart(item.id,Number(drafts.value[item.id]))
    await load();message.value=remove?'已移除商品。':'数量已更新。'
  }catch(e){error.value=e.code==='CSRF_INVALID'?'请求校验已刷新，请再次操作。':e.message}
  finally{busy.value=false}
}
</script>
<template>
  <section class="cart-page"><div class="cart-heading"><div><h1>我的购物车</h1><p>保存学习好物，数量和价格以当前商品信息为准。</p></div><RouterLink to="/products">继续选购 →</RouterLink></div>
  <div v-if="!auth.state.ready || auth.state.loading" class="state" role="status">正在恢复登录状态…</div>
  <div v-else-if="!auth.state.user" class="state"><h2>登录后查看购物车</h2><p>购物车会保存在你的账号中。</p><RouterLink class="register-link" :to="{path:'/login',query:{next:'/cart'}}">前往登录</RouterLink></div>
  <div v-else-if="auth.state.user.role!=='CUSTOMER'" class="state">购物车仅供顾客账号使用。</div>
  <template v-else>
    <p v-if="error" class="form-error" role="alert">{{ error }} <button class="text-button" :disabled="disabled" @click="load">重新加载</button></p><p v-if="message" class="success-message" role="status">{{ message }}</p>
    <div v-if="loading" class="state" role="status">正在加载购物车…</div>
    <div v-else-if="!items.length && !error" class="state"><h2>购物车还是空的</h2><p>到商品详情页，添加需要的学习用品。</p><RouterLink to="/products">去选购 →</RouterLink></div>
    <div v-else-if="items.length" class="cart-layout"><div class="cart-items"><article v-for="item in items" :key="item.id" class="cart-item">
      <ProductImage :product="item.product"/><div class="cart-item-info"><RouterLink v-if="item.product.status==='ON_SALE'" :to="'/products/'+item.product.id"><h2>{{item.product.name}}</h2></RouterLink><h2 v-else>{{item.product.name}}</h2><p>{{item.product.specification}}</p><span class="price">¥{{item.product.price}}</span><p v-if="!item.available" class="stock-empty">{{item.unavailableReason}}</p><p v-else class="cart-stock">库存 {{item.product.stock}} 件</p></div>
      <div class="cart-controls"><label :for="'quantity-'+item.id">数量</label><div class="quantity-controls"><input :id="'quantity-'+item.id" v-model="drafts[item.id]" type="number" min="1" max="99" step="1" :disabled="disabled"><button :disabled="disabled" @click="change(item)">更新</button></div><strong>小计 ¥{{item.lineTotal}}</strong><button class="text-button remove-button" :disabled="disabled" @click="change(item,true)">移除</button></div>
    </article></div><aside class="cart-summary"><h2>购物车预览</h2><p>可用商品共 {{summary.quantity}} 件</p><strong>¥{{summary.total}}</strong><p>缺货或下架商品未计入合计。加入购物车不预留库存，实际购买以提交订单时校验为准。</p></aside></div>
  </template></section>
</template>
