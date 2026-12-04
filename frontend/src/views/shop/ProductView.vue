<script setup>
import { ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getProduct } from '../../api/catalog.js'
import ProductImage from '../../components/ProductImage.vue'
import {auth} from '../../stores/auth.js'
import {addCart} from '../../api/cart.js'
import {validQuantity} from '../cart/cartSummary.js'
const route = useRoute(), product = ref(null), loading = ref(false), error = ref(''), missing = ref(false)
const router=useRouter(), quantity=ref('1'), adding=ref(false),cartMessage=ref(''),cartError=ref('')
async function add(){
  cartMessage.value='';cartError.value=''
  if(!auth.state.user){await router.push({path:'/login',query:{next:'/products/'+route.params.id}});return}
  if(!validQuantity(quantity.value)){cartError.value='数量须为1至99的整数。';return}
  adding.value=true
  try{const item=await addCart(product.value.id,Number(quantity.value));cartMessage.value='已加入购物车，当前数量 '+item.quantity+' 件。'+(!item.available?' '+item.unavailableReason:'')}
  catch(e){cartError.value=e.code==='CSRF_INVALID'?'请求校验已刷新，请再次操作。':e.message}
  finally{adding.value=false}
}
watch(()=>route.params.id,()=>{quantity.value='1';cartMessage.value='';cartError.value=''})
let current
async function load() {
  current?.abort(); const controller = current = new AbortController()
  loading.value = true; error.value = ''; missing.value = false; product.value = null
  try {const data = await getProduct(route.params.id, controller.signal); if (!controller.signal.aborted) product.value = data}
  catch(e) {if (!controller.signal.aborted) {error.value = e.message; missing.value = e.status === 404}}
  finally {if (!controller.signal.aborted) loading.value = false}
}
watch(()=>route.params.id, load, {immediate:true})

let recordedProduct, recordedCustomer
watch([product, () => auth.state.user?.id, () => auth.state.user?.role], ([detail, customerId, role]) => {
  if (!detail || role !== 'CUSTOMER' || !customerId) return
  if (detail === recordedProduct && customerId === recordedCustomer) return
  recordedProduct = detail
  recordedCustomer = customerId
  // 商品详情已成功展示。活动请求失败时不影响浏览，也不自动重复提交。
  auth.recordProductView(detail.id).catch(() => {})
})
onBeforeUnmount(()=>current?.abort())
</script>
<template>
  <RouterLink class="back-link" :to="{path:'/products',query:route.query}">← 返回商品列表</RouterLink>
  <div v-if="loading" class="state" role="status">正在加载商品详情…</div>
  <div v-else-if="error" class="state" role="alert"><h1>{{ missing ? '商品不存在或已下架' : '详情加载失败' }}</h1><p>{{ error }}</p><button v-if="!missing" @click="load">重新加载</button></div>
  <article v-else-if="product" class="detail"><ProductImage :product="product"/><div class="detail-info"><span class="category-label">{{ product.categoryName }}</span><h1>{{ product.name }}</h1><p class="specification">{{ product.specification }}</p><strong class="detail-price">¥{{ product.price }}</strong><p :class="{'stock-empty':product.stock===0}">{{ product.stock===0 ? '暂时缺货' : '现货 · 库存 '+product.stock+' 件' }}</p><hr><h2>商品介绍</h2><p class="description">{{ product.description }}</p></div></article>
  <section v-if="product" class="add-cart-panel"><p v-if="auth.state.user?.role==='ADMIN'">购物车仅供顾客账号使用。</p><template v-else><label for="add-quantity">购买数量</label><input id="add-quantity" v-model="quantity" type="number" min="1" max="99" step="1" :disabled="adding"><button class="register-link" :disabled="adding||auth.state.loading||auth.state.pending" @click="add">{{adding?'正在添加…':auth.state.user?'加入购物车':'登录后加入购物车'}}</button><RouterLink to="/cart">查看购物车 →</RouterLink><p v-if="cartMessage" class="success-message" role="status">{{cartMessage}}</p><p v-if="cartError" class="form-error" role="alert">{{cartError}}</p></template></section>
</template>
