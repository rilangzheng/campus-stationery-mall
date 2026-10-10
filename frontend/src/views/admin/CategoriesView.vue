<script setup>
import {computed,onBeforeUnmount,reactive,ref,watch} from 'vue'
import {auth} from '../../stores/auth.js'
import {getAdminCategories,saveCategory,deleteCategory} from '../../api/adminCategories.js'
import {categoryInput} from './categoryForm.js'
import '../../admin.css'
const rows=ref([]),loading=ref(false),busy=ref(false),error=ref(''),notice=ref(''),editing=ref(''),confirming=ref('')
const form=reactive({name:'',sortOrder:'0'})
const admin=computed(()=>auth.state.user?.role==='ADMIN'),blocked=computed(()=>busy.value || loading.value || auth.state.pending || auth.state.loading)
let controller,generation=0
function reset(){editing.value='';confirming.value='';form.name='';form.sortOrder='0'}
async function load(){
  controller?.abort();const serial=++generation
  if(!admin.value){rows.value=[];loading.value=false;return}
  controller=new AbortController();loading.value=true
  try{const result=await getAdminCategories(controller.signal);if(serial===generation)rows.value=result.items}
  catch(e){if(serial===generation && e.name!=='AbortError'){rows.value=[];error.value=e.message}}
  finally{if(serial===generation)loading.value=false}
}
function edit(row){if(blocked.value)return;editing.value=row.id;form.name=row.name;form.sortOrder=String(row.sortOrder);confirming.value='';error.value='';notice.value=''}
async function mutate(send,success){
  if(blocked.value || !admin.value)return
  const owner=auth.state.user.id;busy.value=true;error.value='';notice.value=''
  try{await send();if(auth.state.user?.id===owner){reset();notice.value=success}}
  catch(e){if(auth.state.user?.id===owner)error.value=e.status===0?'操作结果尚未确认，已重新读取分类列表；请核对后再操作。':e.message}
  finally{if(auth.state.user?.id===owner)await load();busy.value=false}
}
function save(){let body;try{body=categoryInput(form)}catch(e){error.value=e.message;return}const id=editing.value;return mutate(()=>saveCategory(id,body),id?'分类已更新。':'分类已新增。')}
function remove(row){return mutate(()=>deleteCategory(row.id),'空分类已删除。')}
watch(()=>[auth.state.ready,auth.state.user?.id,auth.state.user?.role],()=>{error.value='';notice.value='';reset();load()},{immediate:true})
onBeforeUnmount(()=>{generation++;controller?.abort()})
</script>
<template>
  <section class="admin-panel"><span class="eyebrow">管理员工作台</span><h1>分类管理</h1><p>维护商品分类名称与展示顺序。排序数字越小，展示越靠前。</p>
    <p v-if="!auth.state.ready || auth.state.loading" role="status">正在核对登录状态…</p>
    <div v-else-if="!auth.state.user" class="state"><p>请使用管理员账号登录。</p><RouterLink class="primary-button" :to="{path:'/login',query:{next:'/admin/categories'}}">前往登录</RouterLink></div>
    <p v-else-if="!admin" role="alert">当前账号为顾客，没有分类管理权限。</p>
    <template v-else>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p><p v-if="notice" class="success-message" role="status">{{ notice }}</p>
      <div class="admin-layout"><form class="admin-form" @submit.prevent="save" novalidate><h2>{{ editing?'编辑分类':'新增分类' }}</h2>
        <label for="category-name">分类名称</label><input id="category-name" v-model="form.name" maxlength="100" :disabled="blocked" placeholder="例如：绘图用品">
        <label for="category-sort">排序</label><input id="category-sort" v-model="form.sortOrder" type="number" min="0" max="9999" step="1" :disabled="blocked"><small>范围0至9999</small>
        <div class="admin-actions"><button class="primary-button" :disabled="blocked">{{ busy?'处理中…':editing?'保存修改':'新增分类' }}</button><button v-if="editing" type="button" :disabled="blocked" @click="reset">取消编辑</button></div>
      </form>
      <div class="admin-list"><div class="admin-list-head"><h2>现有分类（{{ rows.length }}）</h2><button :disabled="blocked" @click="error='';load()">刷新列表</button></div>
        <p v-if="loading" role="status">正在加载分类…</p><p v-else-if="!rows.length">暂无分类。</p>
        <article v-for="row in rows" :key="row.id" class="admin-row"><div><strong>{{ row.name }}</strong><small>排序 {{ row.sortOrder }} · ID {{ row.id }}</small></div><div class="admin-actions"><button :disabled="blocked" @click="edit(row)">编辑</button><button :disabled="blocked" @click="confirming=row.id">删除</button></div>
          <div v-if="confirming===row.id" class="admin-confirm"><p>确认删除“{{ row.name }}”？分类下有商品时无法删除。</p><button :disabled="blocked" @click="remove(row)">确认删除</button><button :disabled="blocked" @click="confirming=''">保留分类</button></div>
        </article>
      </div></div>
    </template>
  </section>
</template>
