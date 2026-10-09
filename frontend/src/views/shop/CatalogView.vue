<script setup>
// AI辅助：取消过期请求，避免快速切换筛选后旧结果覆盖新结果。
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { readFilters, getCategories, getProducts } from '../../api/catalog.js'
import ProductCard from '../../components/ProductCard.vue'
const route = useRoute(), router = useRouter()
const categories = ref([]), categoryError = ref(''), draft = ref(''), products = ref([]), total = ref(0), loading = ref(false), error = ref('')
const filters = computed(()=>readFilters(route.query))
const pages = computed(()=>Math.max(1, Math.ceil(total.value/10)))
let current, categoryRequest
function navigate(changes) {
  const next = {...filters.value, ...changes}
  const query = {page:String(next.page)}
  if (next.keyword) query.keyword = next.keyword
  if (next.categoryId) query.categoryId = next.categoryId
  router.push({path:'/products', query})
}
async function loadProducts() {
  current?.abort()
  const controller = current = new AbortController()
  loading.value = true; error.value = ''; products.value = []; total.value = 0
  try {
    const data = await getProducts(filters.value, controller.signal)
    if (!controller.signal.aborted) {products.value = data.items; total.value = data.total}
  } catch(e) {if (!controller.signal.aborted) error.value = e.message}
  finally {if (!controller.signal.aborted) loading.value = false}
}
async function loadCategories() {
  categoryRequest?.abort(); const controller = categoryRequest = new AbortController(); categoryError.value = ''
  try {const data = await getCategories(controller.signal); if (!controller.signal.aborted) categories.value = data.items}
  catch(e) {if (!controller.signal.aborted) categoryError.value = e.message}
}
watch(()=>route.query, ()=>{draft.value = filters.value.keyword; loadProducts()}, {immediate:true})
onMounted(loadCategories)
onBeforeUnmount(()=>{current?.abort(); categoryRequest?.abort()})
</script>
<template>
  <section class="hero"><div><span class="eyebrow">CAMPUS ESSENTIALS / 学习日常</span><h1>把灵感，写进日常。</h1><p>从课堂笔记到创作练习，找到适合你的学习用品。</p></div><div class="hero-art" aria-hidden="true"><span>NOTE<br>BOOK</span><i>✎</i></div></section>
  <section class="catalog" aria-label="商品目录">
    <div class="catalog-heading"><div><h2>发现学习好物</h2><p>认真挑选，轻松开始</p></div><form class="search" @submit.prevent="navigate({keyword:draft.trim(),page:1})"><label class="sr-only" for="keyword">搜索商品名称或规格</label><input id="keyword" v-model="draft" maxlength="200" placeholder="搜索商品名称或规格"><button type="submit">搜索</button></form></div>
    <nav class="categories" aria-label="商品分类"><button :class="{active:!filters.categoryId}" :aria-pressed="!filters.categoryId" @click="navigate({categoryId:'',page:1})">全部商品</button><button v-for="category in categories" :key="category.id" :class="{active:filters.categoryId===category.id}" :aria-pressed="filters.categoryId===category.id" @click="navigate({categoryId:category.id,page:1})">{{ category.name }}</button></nav>
    <p v-if="categoryError" role="alert">分类加载失败：{{ categoryError }} <button class="text-button" @click="loadCategories">重试分类</button></p>
    <div class="result-meta"><span v-if="!loading && !error">共 {{ total }} 件商品<span v-if="filters.keyword"> · 搜索“{{ filters.keyword }}”</span></span><span v-else>商品目录</span><button v-if="filters.keyword || filters.categoryId" class="text-button" @click="navigate({keyword:'',categoryId:'',page:1})">清除筛选</button></div>
    <div v-if="loading" class="state" role="status">正在加载商品…</div>
    <div v-else-if="error" class="state" role="alert"><h3>商品加载失败</h3><p>{{ error }}</p><button @click="loadProducts">重新加载</button></div>
    <div v-else-if="!products.length" class="state"><h3>没有找到商品</h3><p>{{ filters.page > pages ? '当前页超出范围，请返回第一页。' : '试试其他关键词或分类。' }}</p><button v-if="filters.page > 1" @click="navigate({page:1})">返回第一页</button></div>
    <div v-else class="product-grid"><ProductCard v-for="product in products" :key="product.id" :product="product" :return-query="route.query" /></div>
    <nav v-if="!loading && !error && total" class="pagination" aria-label="商品分页"><button :disabled="filters.page<=1" @click="navigate({page:filters.page-1})">上一页</button><span>第 {{ filters.page }} 页 / 共 {{ pages }} 页</span><button :disabled="filters.page>=pages" @click="navigate({page:filters.page+1})">下一页</button></nav>
  </section>
</template>
