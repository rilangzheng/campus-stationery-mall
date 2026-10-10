<script setup>
import {computed,onBeforeUnmount,reactive,ref,watch} from 'vue'
import {auth} from '../../stores/auth.js'
import {getCategories} from '../../api/catalog.js'
import {getAdminProducts,getAdminProduct,saveProduct,deleteProduct} from '../../api/adminProducts.js'
import {productInput} from './productForm.js'
import {uploadProductImage} from '../../api/productImages.js'
import '../../admin.css'
const rows=ref([]),categories=ref([]),total=ref(0),loading=ref(false),busy=ref(false),error=ref(''),notice=ref('')
const deleteTarget=ref(null),original=ref(null),uncertain=ref(false),filters=reactive({page:1,keyword:'',categoryId:'',status:''})
const form=reactive({categoryId:'',name:'',specification:'',description:'',price:'',stock:'0',status:'OFF_SALE',imagePath:null})
const admin=computed(()=>auth.state.user?.role==='ADMIN'),blocked=computed(()=>loading.value || busy.value || auth.state.pending || auth.state.loading)
const pages=computed(()=>Math.max(1,Math.ceil(total.value/10)))
let controller,serial=0,disposed=false
let formVersion=0
function reset(){deleteTarget.value=null;formVersion++;original.value=null;uncertain.value=false;Object.assign(form,{categoryId:'',name:'',specification:'',description:'',price:'',stock:'0',status:'OFF_SALE',imagePath:null})}
function fill(product){formVersion++;original.value=product;uncertain.value=false;Object.assign(form,{categoryId:product.categoryId,name:product.name,specification:product.specification,description:product.description,price:product.price,stock:String(product.stock),status:product.status,imagePath:product.imagePath})}
async function upload(event){
  const file=event.target.files?.[0];event.target.value=''
  if(!file || blocked.value || !admin.value)return
  const owner=auth.state.user.id,version=formVersion;busy.value=true;error.value='';notice.value=''
  try{const result=await uploadProductImage(file);if(!disposed && auth.state.user?.id===owner && formVersion===version){form.imagePath=result.imagePath;notice.value='图片已上传，请保存商品以应用图片。'}}
  catch(e){if(!disposed && auth.state.user?.id===owner && formVersion===version)error.value=e.status===0?'上传结果尚未确认，请重新选择图片上传。':e.message}
  finally{busy.value=false}
}
async function load(){
  controller?.abort();const current=++serial
  if(!admin.value || disposed){rows.value=[];categories.value=[];total.value=0;loading.value=false;return}
  controller=new AbortController();loading.value=true
  try{
    const [result,categoryList]=await Promise.all([getAdminProducts(filters,controller.signal),getCategories(controller.signal)])
    if(current===serial){rows.value=result.items;total.value=result.total;categories.value=categoryList.items}
  }catch(e){if(current===serial && e.name!=='AbortError'){rows.value=[];error.value=e.message}}
  finally{if(current===serial)loading.value=false}
}
async function edit(id){
  if(blocked.value || !admin.value)return
  const owner=auth.state.user.id;busy.value=true;error.value='';notice.value=''
  try{const product=await getAdminProduct(id);if(!disposed && auth.state.user?.id===owner)fill(product)}
  catch(e){if(!disposed && auth.state.user?.id===owner)error.value=e.message}
  finally{busy.value=false}
}
async function write(id,body){
  if(blocked.value || !admin.value || uncertain.value)return
  const owner=auth.state.user.id;busy.value=true;error.value='';notice.value=''
  try{
    const product=await saveProduct(id,body)
    if(!disposed && auth.state.user?.id===owner){if(original.value?.id===id)fill(product);else reset();notice.value=id?'商品已更新。':'商品已新增。'}
  }catch(e){
    if(!disposed && auth.state.user?.id===owner){
      error.value=e.message
      if(e.code==='STOCK_CHANGED' || e.status===0){uncertain.value=true;error.value+=' 请先核对列表，再重新读取商品或开始新建。'}
    }
  }finally{if(!disposed && auth.state.user?.id===owner)await load();busy.value=false}
}
function save(){let body;try{body=productInput(form,original.value)}catch(e){error.value=e.message;return}return write(original.value?.id || '',body)}
function toggle(row){return write(row.id,{status:row.status==='ON_SALE'?'OFF_SALE':'ON_SALE'})}
async function remove(){
  if(blocked.value||!admin.value||!deleteTarget.value)return
  const id=deleteTarget.value.id,owner=auth.state.user.id;busy.value=true;error.value='';notice.value=''
  try{await deleteProduct(id);if(auth.state.user?.id===owner&&!disposed){reset();notice.value='商品已删除，相关购物车项已清理。'}}
  catch(e){if(auth.state.user?.id===owner&&!disposed){error.value=e.message;deleteTarget.value=null;try{await getAdminProduct(id);error.value+=' 商品仍存在，请核对后再操作。'}catch(readError){if(readError.status===404){reset();notice.value='已核对：商品已不存在。'}else error.value+=' 删除结果尚未确认，请重新查询。'}}}
  finally{if(auth.state.user?.id===owner&&!disposed)await load();busy.value=false}
}
function search(){if(blocked.value)return;filters.page=1;error.value='';load()}
function page(delta){if(blocked.value)return;filters.page+=delta;error.value='';load()}
watch([()=>auth.state.ready,()=>auth.state.user?.id,()=>auth.state.user?.role],()=>{reset();error.value='';notice.value='';filters.page=1;load()},{immediate:true})
onBeforeUnmount(()=>{disposed=true;serial++;controller?.abort()})
</script>
<template>
  <section class="admin-panel"><span class="eyebrow">管理员工作台</span><h1>商品管理</h1><p>维护学习用品与可售库存。下架商品保留在后台，顾客目录仅展示上架商品。</p>
    <p v-if="!auth.state.ready || auth.state.loading" role="status">正在核对登录状态…</p>
    <div v-else-if="!auth.state.user" class="state"><p>请使用管理员账号登录。</p><RouterLink class="primary-button" :to="{path:'/login',query:{next:'/admin/products'}}">前往登录</RouterLink></div>
    <p v-else-if="!admin" role="alert">当前账号为顾客，没有商品管理权限。</p>
    <template v-else>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p><p v-if="notice" class="success-message" role="status">{{ notice }}</p>
      <form class="admin-filters" @submit.prevent="search"><label>搜索商品<input v-model="filters.keyword" maxlength="100" placeholder="名称或规格" :disabled="blocked"></label><label>分类<select v-model="filters.categoryId" :disabled="blocked"><option value="">全部分类</option><option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option></select></label><label>商品状态<select v-model="filters.status" :disabled="blocked"><option value="">全部状态</option><option value="ON_SALE">上架</option><option value="OFF_SALE">下架</option></select></label><button :disabled="blocked">查询</button></form>
      <div v-if="deleteTarget" class="cancel-confirm"><p>确认删除“{{deleteTarget.name}}”？相关购物车项会清理；有订单引用的商品只能下架。</p><button :disabled="blocked" @click="remove">确认删除商品</button><button :disabled="blocked" @click="deleteTarget=null">保留商品</button></div><div class="admin-layout product-management"><form class="admin-form" novalidate @submit.prevent="save"><h2>{{ original?'编辑商品':'新增商品' }}</h2>
        <label for="product-category">商品分类</label><select id="product-category" v-model="form.categoryId" :disabled="blocked"><option value="">请选择</option><option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option></select>
        <label for="product-name">商品名称</label><input id="product-name" v-model="form.name" :disabled="blocked" maxlength="100">
        <label for="product-spec">规格</label><input id="product-spec" v-model="form.specification" :disabled="blocked" maxlength="100" placeholder="例如：A5 / 80页">
        <label for="product-price">价格（元）</label><input id="product-price" v-model="form.price" inputmode="decimal" :disabled="blocked" placeholder="例如：12.50">
        <label for="product-stock">可售库存</label><input id="product-stock" v-model="form.stock" type="number" min="0" max="1000000" step="1" :disabled="blocked"><small v-if="original">读取时库存：{{ original.stock }}。库存变化后需重新读取再调整。</small>
        <label for="product-status">上架状态</label><select id="product-status" v-model="form.status" :disabled="blocked"><option value="OFF_SALE">下架</option><option value="ON_SALE">上架</option></select>
        <label for="product-desc">商品描述</label><textarea id="product-desc" v-model="form.description" maxlength="5000" rows="3" :disabled="blocked"></textarea>
        <label for="product-image">商品图片</label><input id="product-image" type="file" accept="image/jpeg,image/png,image/webp" :disabled="blocked" @change="upload"><small>JPEG、PNG、WebP，最大2MB；上传后需保存商品。</small>
        <div v-if="form.imagePath" class="admin-image-preview"><img :src="form.imagePath" alt="商品图片预览"><button type="button" :disabled="blocked" @click="form.imagePath=null;notice='图片已从表单移除，请保存商品。'">移除商品图片</button></div>
        <div class="admin-actions"><button class="primary-button" :disabled="blocked || uncertain">{{ busy?'处理中…':original?'保存商品':'新增商品' }}</button><button v-if="original" type="button" :disabled="blocked" @click="edit(original.id)">重新读取商品</button><button type="button" :disabled="blocked" @click="reset">{{ original?'取消编辑':'清空表单' }}</button></div>
      </form><div class="admin-list"><div class="admin-list-head"><h2>商品列表（{{ total }}）</h2><button :disabled="blocked" @click="load">刷新列表</button></div>
        <p v-if="loading" role="status">正在加载商品…</p><p v-else-if="!rows.length">没有符合条件的商品。</p>
        <article v-for="row in rows" :key="row.id" class="admin-row"><div><strong>{{ row.name }}</strong><small>{{ row.categoryName }} · {{ row.specification }}</small><span>¥{{ row.price }} · 库存 {{ row.stock }} · {{ row.status==='ON_SALE'?'上架':'下架' }}</span></div><div class="admin-actions"><button :disabled="blocked" @click="edit(row.id)">编辑商品</button><button :disabled="blocked || uncertain" @click="toggle(row)">{{ row.status==='ON_SALE'?'下架商品':'上架商品' }}</button><button :disabled="blocked" @click="deleteTarget=row">删除商品</button></div></article>
        <div class="admin-pagination"><button :disabled="blocked || filters.page<=1" @click="page(-1)">上一页</button><span>第 {{ filters.page }} 页 / 共 {{ pages }} 页</span><button :disabled="blocked || filters.page>=pages" @click="page(1)">下一页</button></div>
      </div></div>
    </template>
  </section>
</template>
